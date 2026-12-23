const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { onDocumentWritten } = require("firebase-functions/v2/firestore");
const logger = require("firebase-functions/logger");

initializeApp();

const DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-c410e9f1-087e-4b10-b984-d5a026942d03";
const URGENT_CHANNEL_ID = "channel_leave_urgent_v2";
const STANDARD_CHANNEL_ID = "channel_leave_notifications_v1";

const db = getFirestore(DATABASE_ID);

const STALE_TOKEN_CODES = new Set([
  "messaging/registration-token-not-registered",
  "messaging/invalid-registration-token",
]);

function formatAlgiersDate(millis) {
  const num = Number(millis || 0);
  if (!Number.isFinite(num) || num <= 0) return "";
  try {
    return new Intl.DateTimeFormat("fr-FR", {
      timeZone: "Africa/Algiers",
      day: "2-digit",
      month: "2-digit",
      year: "numeric",
    }).format(new Date(num));
  } catch {
    return "";
  }
}

function isFutureOrToday(millis) {
  const num = Number(millis || 0);
  if (!Number.isFinite(num) || num <= 0) return false;
  const startOfYesterday = Date.now() - 24 * 60 * 60 * 1000;
  return num >= startOfYesterday;
}

async function loadWorkspaceTokens(adminUid) {
  const snap = await db
    .collection("users")
    .document(adminUid)
    .collection("fcm_tokens")
    .get();
  return snap.docs
    .map((doc) => ({ id: doc.id, ...(doc.data() || {}) }))
    .filter((entry) => typeof entry.token === "string" && entry.token.length >= 20);
}

async function sendToTokenEntries(adminUid, entries, payload) {
  if (!entries || entries.length === 0) return;

  const uniqueByToken = new Map();
  for (const entry of entries) {
    if (!uniqueByToken.has(entry.token)) {
      uniqueByToken.set(entry.token, entry);
    }
  }
  const deduped = Array.from(uniqueByToken.values());
  const channelId =
    payload.priority === "normal" ? STANDARD_CHANNEL_ID : URGENT_CHANNEL_ID;

  const message = {
    tokens: deduped.map((e) => e.token),
    notification: {
      title: payload.title,
      body: payload.body,
    },
    data: {
      title: String(payload.title || ""),
      body: String(payload.body || ""),
      personnelId: String(payload.personnelId || -1),
      openPermanence: payload.openPermanence ? "true" : "false",
      notifKey: String(payload.notifKey || ""),
      priority: payload.priority === "normal" ? "normal" : "high",
    },
    android: {
      priority: "high",
      notification: {
        channelId,
        sound: "default",
        defaultVibrateTimings: true,
        priority: "high",
      },
    },
  };

  try {
    const response = await getMessaging().sendEachForMulticast(message);
    const staleDeletes = [];
    response.responses.forEach((res, idx) => {
      if (!res.success && res.error && STALE_TOKEN_CODES.has(res.error.code)) {
        const docId = deduped[idx].id;
        staleDeletes.push(
          db
            .collection("users")
            .document(adminUid)
            .collection("fcm_tokens")
            .document(docId)
            .delete()
            .catch(() => null)
        );
      }
    });
    if (staleDeletes.length > 0) {
      await Promise.all(staleDeletes);
    }
    logger.info("FCM multicast sent", {
      adminUid,
      notifKey: payload.notifKey,
      successCount: response.successCount,
      failureCount: response.failureCount,
    });
  } catch (error) {
    logger.error("FCM multicast failed", { adminUid, error: String(error) });
  }
}

exports.onPermanenceWritten = onDocumentWritten(
  {
    document: "users/{adminUid}/permanence/{assignmentId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const adminUid = event.params.adminUid;
    const assignmentId = event.params.assignmentId;
    const before = event.data?.before?.data() || null;
    const after = event.data?.after?.data() || null;

    const targetMillis = after?.dateMillis || before?.dateMillis || 0;
    if (!isFutureOrToday(targetMillis)) return;

    const beforePid = Number(before?.personnelId || 0);
    const afterPid = Number(after?.personnelId || 0);
    const beforeLocked = Boolean(before?.isLocked);
    const afterLocked = Boolean(after?.isLocked);

    if (before && after && beforePid === afterPid && beforeLocked === afterLocked) {
      return;
    }

    const tokens = await loadWorkspaceTokens(adminUid);
    if (tokens.length === 0) return;

    const dateText = formatAlgiersDate(targetMillis) || assignmentId;
    const tasks = [];

    if (after && afterPid > 0 && afterPid !== beforePid) {
      const recipients = tokens.filter((t) => Number(t.personnelId || 0) === afterPid);
      tasks.push(
        sendToTokenEntries(adminUid, recipients, {
          title: "تحديث جدول الخفارة",
          body: `تم تعيينك في نوبة خفارة ليوم ${dateText}.`,
          personnelId: afterPid,
          openPermanence: true,
          notifKey: `FCM_PERM_ASSIGN:${assignmentId}:${afterPid}`,
          priority: "high",
        })
      );
    }

    if (before && beforePid > 0 && beforePid !== afterPid) {
      const previousRecipients = tokens.filter(
        (t) => Number(t.personnelId || 0) === beforePid
      );
      tasks.push(
        sendToTokenEntries(adminUid, previousRecipients, {
          title: "تعديل نوبة الخفارة",
          body: `تم تغيير مناوبة يوم ${dateText} وإعفاؤك من هذا الموعد.`,
          personnelId: beforePid,
          openPermanence: true,
          notifKey: `FCM_PERM_REMOVED:${assignmentId}:${beforePid}`,
          priority: "high",
        })
      );
    }

    await Promise.all(tasks);
  }
);

exports.onLeaveWritten = onDocumentWritten(
  {
    document: "users/{adminUid}/leaves/{leaveId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const adminUid = event.params.adminUid;
    const leaveId = event.params.leaveId;
    const before = event.data?.before?.data() || null;
    const after = event.data?.after?.data() || null;
    if (!after) return;

    const personnelId = Number(after.personnelId || 0);
    if (personnelId <= 0) return;

    const changed =
      !before ||
      Number(before.startDateMillis || 0) !== Number(after.startDateMillis || 0) ||
      Number(before.returnDateMillis || 0) !== Number(after.returnDateMillis || 0) ||
      String(before.statusText || "") !== String(after.statusText || "") ||
      String(before.leaveType || "") !== String(after.leaveType || "");
    if (!changed) return;

    const tokens = await loadWorkspaceTokens(adminUid);
    const recipients = tokens.filter((t) => Number(t.personnelId || 0) === personnelId);
    if (recipients.length === 0) return;

    const startText = formatAlgiersDate(after.startDateMillis);
    const returnText = formatAlgiersDate(after.returnDateMillis);
    const leaveType = String(after.leaveType || "إجازة");
    const title = !before ? "تم تسجيل إجازة جديدة" : "تم تحديث بيانات الإجازة";
    const body =
      startText && returnText
        ? `${leaveType}: من ${startText} إلى ${returnText}.`
        : `${leaveType} — تم تحديث سجل الإجازة الخاص بك.`;

    await sendToTokenEntries(adminUid, recipients, {
      title,
      body,
      personnelId,
      openPermanence: false,
      notifKey: `FCM_LEAVE:${leaveId}:${Number(after.updatedAtMillis || Date.now())}`,
      priority: "high",
    });
  }
);

exports.onPersonnelWritten = onDocumentWritten(
  {
    document: "users/{adminUid}/personnel/{personnelId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const adminUid = event.params.adminUid;
    const before = event.data?.before?.data() || null;
    const after = event.data?.after?.data() || null;
    if (!before || !after || after.isDeleted) return;

    const personnelId = Number(after.roomId || event.params.personnelId || 0);
    if (personnelId <= 0) return;

    const returnedChanged =
      Boolean(before.isReturnedToDuty) !== Boolean(after.isReturnedToDuty);
    const datesChanged =
      Number(before.startDateMillis || 0) !== Number(after.startDateMillis || 0) ||
      Number(before.returnDateMillis || 0) !== Number(after.returnDateMillis || 0);
    if (!returnedChanged && !datesChanged) return;

    const tokens = await loadWorkspaceTokens(adminUid);
    const recipients = tokens.filter((t) => Number(t.personnelId || 0) === personnelId);
    if (recipients.length === 0) return;

    const body = returnedChanged && after.isReturnedToDuty
      ? "تم تأكيد التحاقك بالخدمة."
      : `تم تحديث فترة إجازتك (${formatAlgiersDate(after.startDateMillis)} ← ${formatAlgiersDate(after.returnDateMillis)}).`;

    await sendToTokenEntries(adminUid, recipients, {
      title: "تحديث وضعيتك",
      body,
      personnelId,
      openPermanence: false,
      notifKey: `FCM_PERSONNEL:${personnelId}:${Number(after.updatedAtMillis || Date.now())}`,
      priority: "high",
    });
  }
);

exports.onMemberWritten = onDocumentWritten(
  {
    document: "users/{adminUid}/members/{memberUid}",
    database: DATABASE_ID,
  },
  async (event) => {
    const adminUid = event.params.adminUid;
    const memberUid = event.params.memberUid;
    const before = event.data?.before?.data() || null;
    const after = event.data?.after?.data() || null;
    if (!after) return;

    const prevStatus = String(before?.status || "");
    const nextStatus = String(after.status || "");
    if (prevStatus === nextStatus) return;

    const tokens = await loadWorkspaceTokens(adminUid);
    if (tokens.length === 0) return;

    if (nextStatus === "PENDING") {
      const adminTokens = tokens.filter(
        (t) => t.role === "ADMINISTRATOR" || t.uid === adminUid
      );
      const displayName = String(after.displayName || after.email || "مستخدم جديد");
      await sendToTokenEntries(adminUid, adminTokens, {
        title: "طلب انضمام جديد",
        body: `${displayName} بانتظار موافقتك للدخول إلى مساحة العمل.`,
        personnelId: -1,
        openPermanence: false,
        notifKey: `FCM_MEMBER_PENDING:${memberUid}`,
        priority: "high",
      });
      return;
    }

    if (nextStatus === "APPROVED" || nextStatus === "REVOKED") {
      const memberTokens = tokens.filter((t) => t.uid === memberUid);
      const isApproved = nextStatus === "APPROVED";
      await sendToTokenEntries(adminUid, memberTokens, {
        title: isApproved ? "تمت الموافقة على انضمامك" : "تم سحب صلاحية الوصول",
        body: isApproved
          ? "يمكنك الآن الدخول إلى مساحة العمل والاطلاع على السجلات."
          : "تم إيقاف وصول حسابك إلى مساحة العمل من قِبل المسؤول.",
        personnelId: Number(after.boundPersonnelId || -1),
        openPermanence: false,
        notifKey: `FCM_MEMBER_${nextStatus}:${memberUid}`,
        priority: "high",
      });
    }
  }
);
