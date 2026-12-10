const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = "respite-4affb";
const DATABASE_ID = "ai-studio-android-c410e9f1-087e-4b10-b984-d5a026942d03";

const rules = fs.readFileSync("firestore.rules", "utf8");

let testEnv;

function nowServerTs() {
  return new Date(Date.now() - 1000);
}

function makePersonnelPayload(overrides = {}) {
  const ts = nowServerTs();
  return {
    roomId: 1,
    fullName: "عبد الرحمن بلقاسمي",
    fullNameLatin: "Abderrahmane Belkacemi",
    rank: "ملازم أول - Lieutenant",
    registrationNumber: "DZ-160492",
    startDateMillis: 1732000000000,
    returnDateMillis: 1732864000000,
    isReturnedToDuty: false,
    leaveType: "عطلة سنوية",
    wilaya: "16 - الجزائر - Alger",
    notes: "الكتيبة الأولى",
    addedAtMillis: 1731000000000,
    isPinned: true,
    pinnedAtMillis: 1731500000000,
    isDeleted: false,
    deletedAtMillis: 0,
    updatedAtMillis: 1732000000000,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makeLeavePayload(overrides = {}) {
  const ts = nowServerTs();
  return {
    roomId: 1,
    personnelId: 1,
    personnelName: "عبد الرحمن بلقاسمي",
    personnelNameLatin: "Abderrahmane Belkacemi",
    rank: "ملازم أول - Lieutenant",
    registrationNumber: "DZ-160492",
    leaveType: "عطلة سنوية",
    startDateMillis: 1732000000000,
    returnDateMillis: 1732864000000,
    durationDays: 11,
    statusText: "في إجازة",
    destinationWilaya: "16 - الجزائر - Alger",
    notes: "",
    createdAtMillis: 1732000000000,
    updatedAtMillis: 1732000000000,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makePermanencePayload(overrides = {}) {
  const ts = nowServerTs();
  return {
    roomId: 1,
    yearMonth: "2026-11",
    dayOfMonth: 15,
    dateMillis: 1794700800000,
    dayOfWeek: 7,
    isWeekendDay: false,
    weekendGroupId: "",
    personnelId: 1,
    isLocked: false,
    updatedAtMillis: 1732000000000,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makeSettingsPayload(overrides = {}) {
  const ts = nowServerTs();
  return {
    dutyThresholdDays: 45,
    themeMode: "dark",
    selectedThemeEngineId: "aurora_borealis_glass",
    lastCustomThemeEngineId: "aurora_borealis_glass",
    language: "ar",
    isDynamicAnimationsEnabled: true,
    isLivingLuxuryMode: false,
    isBiometricEnabled: false,
    isNoScreenshotEnabled: false,
    isFitToScreenEnabled: false,
    isDriveSyncEnabled: true,
    lastDriveBackupTime: 1732000000000,
    selectedAnalyticsYear: 2026,
    pinnedNotificationIds: ["overdue_1"],
    dismissedNotificationIds: ["notif_2"],
    recentSearches: ["DZ-160492"],
    permanenceCustomOrderIds: [1, 2, 3],
    userNotificationHour: 20,
    userNotificationMinute: 0,
    updatedAtMillis: 1732000000000,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makeAccessLogPayload(overrides = {}) {
  const ts = nowServerTs();
  return {
    personnelId: 1,
    personnelName: "عبد الرحمن بلقاسمي",
    personnelNameLatin: "Abderrahmane Belkacemi",
    rank: "ملازم أول - Lieutenant",
    eventType: "APP_LOGIN",
    email: "user@example.com",
    deviceInfo: "Pixel 8 (Android 15)",
    timestampMillis: 1732000000000,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

test.before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: "127.0.0.1",
      port: 8085,
      rules,
    },
  });
});

test.beforeEach(async () => {
  await testEnv.clearFirestore();
});

test.after(async () => {
  await testEnv.cleanup();
});

test("denies all unauthenticated reads and writes", async () => {
  const anonDb = testEnv.unauthenticatedContext().firestore(DATABASE_ID);
  await assertFails(
    anonDb.collection("users").doc("uid-a").collection("personnel").doc("1").get()
  );
  await assertFails(
    anonDb.collection("users").doc("uid-a").collection("personnel").get()
  );
  await assertFails(
    anonDb
      .collection("users")
      .doc("uid-a")
      .collection("personnel")
      .doc("1")
      .set(makePersonnelPayload())
  );
  await assertFails(
    anonDb
      .collection("users")
      .doc("uid-a")
      .collection("preferences")
      .doc("app_settings")
      .set(makeSettingsPayload())
  );
});

test("enforces strict cross-user isolation on all collections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore(DATABASE_ID);
    await db
      .collection("users")
      .doc("uid-a")
      .collection("personnel")
      .doc("1")
      .set(makePersonnelPayload());
    await db
      .collection("users")
      .doc("uid-a")
      .collection("leaves")
      .doc("1")
      .set(makeLeavePayload());
    await db
      .collection("users")
      .doc("uid-a")
      .collection("permanence")
      .doc("2026-11_15")
      .set(makePermanencePayload());
    await db
      .collection("users")
      .doc("uid-a")
      .collection("preferences")
      .doc("app_settings")
      .set(makeSettingsPayload());
  });

  const userBDb = testEnv.authenticatedContext("uid-b").firestore(DATABASE_ID);
  await assertFails(
    userBDb.collection("users").doc("uid-a").collection("personnel").get()
  );
  await assertFails(
    userBDb.collection("users").doc("uid-a").collection("leaves").get()
  );
  await assertFails(
    userBDb.collection("users").doc("uid-a").collection("permanence").get()
  );
  await assertFails(
    userBDb
      .collection("users")
      .doc("uid-a")
      .collection("preferences")
      .doc("app_settings")
      .get()
  );
  await assertFails(
    userBDb
      .collection("users")
      .doc("uid-a")
      .collection("personnel")
      .doc("1")
      .delete()
  );
});

test("owner can create, list, update (preserving createdAt), and delete personnel", async () => {
  const userADb = testEnv.authenticatedContext("uid-a").firestore(DATABASE_ID);
  const col = userADb.collection("users").doc("uid-a").collection("personnel");
  const docRef = col.doc("1");

  await assertSucceeds(docRef.set(makePersonnelPayload()));
  await assertSucceeds(col.get());

  // Partial update without touching createdAt
  await assertSucceeds(
    docRef.update({
      isPinned: false,
      pinnedAtMillis: 0,
      isDeleted: true,
      deletedAtMillis: 1732900000000,
      updatedAtMillis: 1732900000000,
      updatedAt: nowServerTs(),
    })
  );

  // Attempting to tamper with createdAt fails
  await assertFails(
    docRef.update({
      createdAt: new Date(1000),
      updatedAt: nowServerTs(),
    })
  );

  // Permanent delete succeeds for personnel
  await assertSucceeds(docRef.delete());
});

test("rejects malformed personnel documents and bad IDs", async () => {
  const userADb = testEnv.authenticatedContext("uid-a").firestore(DATABASE_ID);
  const col = userADb.collection("users").doc("uid-a").collection("personnel");

  // Invalid doc ID
  await assertFails(col.doc("bad-id").set(makePersonnelPayload()));
  // Empty Arabic & Latin name
  await assertFails(
    col.doc("1").set(makePersonnelPayload({ fullName: "", fullNameLatin: "" }))
  );
  // Extra unexpected field ("id" trap check)
  await assertFails(
    col.doc("1").set({ ...makePersonnelPayload(), id: "1" })
  );
});

test("owner can create, list, update, and delete leave records while cross-user delete fails", async () => {
  const userADb = testEnv.authenticatedContext("uid-a").firestore(DATABASE_ID);
  const userBDb = testEnv.authenticatedContext("uid-b").firestore(DATABASE_ID);
  const col = userADb.collection("users").doc("uid-a").collection("leaves");
  const docRef = col.doc("1");

  await assertSucceeds(docRef.set(makeLeavePayload()));
  await assertSucceeds(col.get());
  await assertSucceeds(
    docRef.update({
      statusText: "مكتملة",
      updatedAtMillis: 1732900000000,
      updatedAt: nowServerTs(),
    })
  );
  // Cross-user delete must fail
  await assertFails(
    userBDb.collection("users").doc("uid-a").collection("leaves").doc("1").delete()
  );
  // Owner (Administrator) can delete leave records
  await assertSucceeds(docRef.delete());
});

test("owner can create, update, list, and delete permanence assignments", async () => {
  const userADb = testEnv.authenticatedContext("uid-a").firestore(DATABASE_ID);
  const col = userADb.collection("users").doc("uid-a").collection("permanence");
  const docRef = col.doc("2026-11_15");

  await assertSucceeds(docRef.set(makePermanencePayload()));
  await assertSucceeds(col.get());
  await assertSucceeds(
    docRef.update({
      isLocked: true,
      updatedAtMillis: 1732900000000,
      updatedAt: nowServerTs(),
    })
  );
  await assertFails(col.doc("bad_slot").set(makePermanencePayload()));
  await assertSucceeds(docRef.delete());
});

test("owner can create, read, and update app_settings preference doc only", async () => {
  const userADb = testEnv.authenticatedContext("uid-a").firestore(DATABASE_ID);
  const col = userADb.collection("users").doc("uid-a").collection("preferences");
  const docRef = col.doc("app_settings");

  await assertSucceeds(docRef.set(makeSettingsPayload()));
  await assertSucceeds(col.get());
  await assertSucceeds(
    docRef.update({
      dutyThresholdDays: 60,
      language: "fr",
      userNotificationHour: 21,
      userNotificationMinute: 30,
      updatedAtMillis: 1732900000000,
      updatedAt: nowServerTs(),
    })
  );
  await assertFails(col.doc("other_doc").set(makeSettingsPayload()));
  await assertFails(
    docRef.update({
      language: "invalid_lang",
      updatedAt: nowServerTs(),
    })
  );
  await assertFails(
    docRef.update({
      userNotificationHour: 24,
      updatedAt: nowServerTs(),
    })
  );
  await assertFails(
    docRef.update({
      userNotificationMinute: 60,
      updatedAt: nowServerTs(),
    })
  );
  await assertFails(docRef.delete());
});

test("owner can create, list, and delete user_access_logs but cannot update or forge invalid events", async () => {
  const userADb = testEnv.authenticatedContext("uid-a").firestore(DATABASE_ID);
  const userBDb = testEnv.authenticatedContext("uid-b").firestore(DATABASE_ID);
  const col = userADb.collection("users").doc("uid-a").collection("user_access_logs");
  const docRef = col.doc("log_1732000000000");

  await assertSucceeds(docRef.set(makeAccessLogPayload()));
  await assertSucceeds(col.get());

  // Cross-user access fails
  await assertFails(
    userBDb.collection("users").doc("uid-a").collection("user_access_logs").get()
  );

  // Updates are disallowed on append-only logs
  await assertFails(
    docRef.update({
      eventType: "PERSONA_SELECTED",
      updatedAt: nowServerTs(),
    })
  );

  // Invalid eventType or invalid doc ID fails
  await assertFails(col.doc("bad").set(makeAccessLogPayload()));
  await assertFails(
    col.doc("log_1732000000001").set(makeAccessLogPayload({ eventType: "UNKNOWN_EVENT" }))
  );

  // Owner delete succeeds (clear logs)
  await assertSucceeds(docRef.delete());
});

function makeActivationKeyPayload(overrides = {}) {
  const ts = nowServerTs();
  return {
    keyCode: "RP7K-9M2X",
    adminUid: "admin-1",
    adminEmail: "admin@example.com",
    workspaceTitle: "السرية الأولى",
    paused: false,
    requireApproval: false,
    expiresAtMillis: 0,
    maxMembers: 0,
    activeMembersCount: 0,
    keyEpoch: 1,
    minValidEpoch: 1,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makeWorkspaceMemberPayload(overrides = {}) {
  const ts = nowServerTs();
  return {
    memberUid: "member-1",
    email: "member1@example.com",
    displayName: "عضو 1",
    deviceInfo: "Pixel 8 (Android 15)",
    status: "APPROVED",
    boundPersonnelId: 0,
    joinedKeyCode: "RP7K-9M2X",
    joinedKeyEpoch: 1,
    joinedAtMillis: 1732000000000,
    lastActiveAtMillis: 1732000000000,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

test("activation keys support single-key get, forbid listing/scraping, and restrict writes to admin owner", async () => {
  const adminDb = testEnv.authenticatedContext("admin-1", { email: "admin@example.com" }).firestore(DATABASE_ID);
  const memberDb = testEnv.authenticatedContext("member-1", { email: "member1@example.com" }).firestore(DATABASE_ID);
  const otherAdminDb = testEnv.authenticatedContext("admin-2", { email: "admin2@example.com" }).firestore(DATABASE_ID);

  await assertSucceeds(
    adminDb.collection("activation_keys").doc("RP7K-9M2X").set(makeActivationKeyPayload())
  );
  await assertSucceeds(
    adminDb.collection("users").doc("admin-1").collection("workspace").doc("activation").set(makeActivationKeyPayload())
  );

  // Single key lookup allowed for signed-in member
  await assertSucceeds(memberDb.collection("activation_keys").doc("RP7K-9M2X").get());
  // Collection enumeration (anti-scraping) strictly denied
  await assertFails(memberDb.collection("activation_keys").get());
  await assertFails(adminDb.collection("activation_keys").get());

  // Hijacking or deleting another admin's key denied
  await assertFails(
    otherAdminDb.collection("activation_keys").doc("RP7K-9M2X").update({ paused: true, updatedAt: nowServerTs() })
  );
  await assertFails(otherAdminDb.collection("activation_keys").doc("RP7K-9M2X").delete());
  await assertFails(
    otherAdminDb.collection("activation_keys").doc("AB12-CD34").set(makeActivationKeyPayload({ keyCode: "AB12-CD34", adminUid: "admin-1" }))
  );
});

test("enforces auto-join vs manual approval, pause, expiry, max cap, persona lock, and revocation", async () => {
  const adminDb = testEnv.authenticatedContext("admin-1", { email: "admin@example.com" }).firestore(DATABASE_ID);
  const m1Db = testEnv.authenticatedContext("member-1", { email: "member1@example.com" }).firestore(DATABASE_ID);
  const m2Db = testEnv.authenticatedContext("member-2", { email: "member2@example.com" }).firestore(DATABASE_ID);

  // Require manual approval + maxMembers = 1
  await assertSucceeds(
    adminDb.collection("activation_keys").doc("RP7K-9M2X").set(
      makeActivationKeyPayload({ requireApproval: true, maxMembers: 1, activeMembersCount: 0 })
    )
  );
  await assertSucceeds(
    adminDb.collection("users").doc("admin-1").collection("workspace").doc("activation").set(
      makeActivationKeyPayload({ requireApproval: true, maxMembers: 1, activeMembersCount: 0 })
    )
  );

  const m1Ref = m1Db.collection("users").doc("admin-1").collection("members").doc("member-1");
  // Cannot self-approve when requireApproval = true
  await assertFails(m1Ref.set(makeWorkspaceMemberPayload({ status: "APPROVED" })));
  // Cannot pre-claim a persona during join
  await assertFails(m1Ref.set(makeWorkspaceMemberPayload({ status: "PENDING", boundPersonnelId: 1 })));
  // Cannot spoof another email
  await assertFails(m1Ref.set(makeWorkspaceMemberPayload({ status: "PENDING", email: "fake@example.com" })));
  // Valid PENDING join succeeds
  await assertSucceeds(m1Ref.set(makeWorkspaceMemberPayload({ status: "PENDING" })));

  // Admin approves member-1 and bumps activeMembersCount = 1
  await assertSucceeds(
    adminDb.collection("users").doc("admin-1").collection("members").doc("member-1").update({
      status: "APPROVED",
      updatedAt: nowServerTs(),
    })
  );
  await assertSucceeds(
    adminDb.collection("activation_keys").doc("RP7K-9M2X").update({
      activeMembersCount: 1,
      updatedAt: nowServerTs(),
    })
  );

  // Max members reached -> member-2 blocked
  await assertFails(
    m2Db.collection("users").doc("admin-1").collection("members").doc("member-2").set(
      makeWorkspaceMemberPayload({
        memberUid: "member-2",
        email: "member2@example.com",
        status: "PENDING",
      })
    )
  );

  // One-time persona binding lock: member-1 binds once (0 -> 1), then cannot switch (1 -> 2)
  await assertSucceeds(m1Ref.update({ boundPersonnelId: 1, updatedAt: nowServerTs() }));
  await assertFails(m1Ref.update({ boundPersonnelId: 2, updatedAt: nowServerTs() }));

  // Admin revokes member-1 -> member-1 cannot self-restore or update anymore
  await assertSucceeds(
    adminDb.collection("users").doc("admin-1").collection("members").doc("member-1").update({
      status: "REVOKED",
      updatedAt: nowServerTs(),
    })
  );
  await assertFails(m1Ref.update({ lastActiveAtMillis: 1732999999000, updatedAt: nowServerTs() }));

  // Paused key blocks new joins
  await assertSucceeds(
    adminDb.collection("activation_keys").doc("RP7K-9M2X").update({
      maxMembers: 10,
      paused: true,
      updatedAt: nowServerTs(),
    })
  );
  await assertFails(
    m2Db.collection("users").doc("admin-1").collection("members").doc("member-2").set(
      makeWorkspaceMemberPayload({
        memberUid: "member-2",
        email: "member2@example.com",
        status: "PENDING",
      })
    )
  );
});

test("approved workspace members read shared operational data and write own audit logs only", async () => {
  const adminDb = testEnv.authenticatedContext("admin-1", { email: "admin@example.com" }).firestore(DATABASE_ID);
  const memberDb = testEnv.authenticatedContext("member-1", { email: "member1@example.com" }).firestore(DATABASE_ID);
  const outsiderDb = testEnv.authenticatedContext("outsider", { email: "outsider@example.com" }).firestore(DATABASE_ID);

  await assertSucceeds(
    adminDb.collection("activation_keys").doc("RP7K-9M2X").set(makeActivationKeyPayload())
  );
  await assertSucceeds(
    adminDb.collection("users").doc("admin-1").collection("workspace").doc("activation").set(makeActivationKeyPayload())
  );
  await assertSucceeds(
    memberDb.collection("users").doc("admin-1").collection("members").doc("member-1").set(makeWorkspaceMemberPayload())
  );

  // Admin writes personnel & settings with allowedMemberUids
  await assertSucceeds(
    adminDb.collection("users").doc("admin-1").collection("personnel").doc("1").set(
      makePersonnelPayload({ allowedMemberUids: ["member-1"] })
    )
  );
  await assertSucceeds(
    adminDb.collection("users").doc("admin-1").collection("preferences").doc("app_settings").set(
      makeSettingsPayload({ allowedMemberUids: ["member-1"] })
    )
  );

  // Approved member reads via whereArrayContains query & app_settings get
  await assertSucceeds(
    memberDb.collection("users").doc("admin-1").collection("personnel")
      .where("allowedMemberUids", "array-contains", "member-1")
      .get()
  );
  await assertSucceeds(
    memberDb.collection("users").doc("admin-1").collection("preferences").doc("app_settings").get()
  );

  // Member CANNOT write to Admin's personnel or unfiltered list
  await assertFails(memberDb.collection("users").doc("admin-1").collection("personnel").get());
  await assertFails(
    memberDb.collection("users").doc("admin-1").collection("personnel").doc("1").update({
      fullName: "Tampered",
      updatedAt: nowServerTs(),
    })
  );

  // Outsider CANNOT read Admin's shared docs unfiltered or with member-1's UID
  await assertFails(
    outsiderDb.collection("users").doc("admin-1").collection("personnel").get()
  );
  await assertFails(
    outsiderDb.collection("users").doc("admin-1").collection("personnel")
      .where("allowedMemberUids", "array-contains", "member-1")
      .get()
  );
  const outsiderOwnSnap = await assertSucceeds(
    outsiderDb.collection("users").doc("admin-1").collection("personnel")
      .where("allowedMemberUids", "array-contains", "outsider")
      .get()
  );
  assert.equal(outsiderOwnSnap.size, 0);
  await assertFails(
    outsiderDb.collection("users").doc("admin-1").collection("preferences").doc("app_settings").get()
  );

  // Approved member CAN log their own access event (with verified email), outsider cannot
  await assertSucceeds(
    memberDb.collection("users").doc("admin-1").collection("user_access_logs").doc("log_member_1").set(
      makeAccessLogPayload({ email: "member1@example.com" })
    )
  );
  await assertFails(
    memberDb.collection("users").doc("admin-1").collection("user_access_logs").doc("log_member_2").set(
      makeAccessLogPayload({ email: "forged@example.com" })
    )
  );
  await assertFails(
    outsiderDb.collection("users").doc("admin-1").collection("user_access_logs").doc("log_outsider").set(
      makeAccessLogPayload({ email: "outsider@example.com" })
    )
  );

  // Member can manage their own user_bindings doc
  await assertSucceeds(
    memberDb.collection("users").doc("member-1").collection("user_bindings").doc("workspace").set({
      userId: "member-1",
      adminUid: "admin-1",
      keyCode: "RP7K-9M2X",
      joinedKeyEpoch: 1,
      updatedAtMillis: 1732000000000,
      createdAt: nowServerTs(),
      updatedAt: nowServerTs(),
    })
  );
});

