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
    personnelViewMode: "grid",
    liquidGlassOpticsJson: "",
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

async function seedApprovedAdmin(
  uid,
  email = `${uid}@example.com`,
  activationCode = "39VN-6X79-87UR-3M79",
  status = "ACTIVE"
) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore(DATABASE_ID);
    const ts = nowServerTs();
    await db
      .collection("admin_activation_codes")
      .doc(activationCode)
      .set({
        code: activationCode,
        targetEmail: email,
        assignedAdminUid: uid,
        workspaceTitle: "Test Workspace",
        paused: status === "PAUSED",
        revoked: status === "REVOKED",
        claimedAtMillis: 1732000000000,
        createdByEmail: "charfeddine23aa@gmail.com",
        createdAt: ts,
        updatedAt: ts,
      });
    await db
      .collection("approved_admins")
      .doc(uid)
      .set({
        adminUid: uid,
        email,
        displayName: uid,
        workspaceTitle: "Test Workspace",
        activationCode,
        status,
        approvedAtMillis: 1732000000000,
        lastActiveAtMillis: 1732000000000,
        createdAt: ts,
        updatedAt: ts,
      });
  });
}

test("owner can create, list, update (preserving createdAt), and delete personnel", async () => {
  await seedApprovedAdmin("uid-a");
  const userADb = testEnv.authenticatedContext("uid-a", { email: "uid-a@example.com", email_verified: true }).firestore(DATABASE_ID);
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
  await seedApprovedAdmin("uid-a");
  const userADb = testEnv.authenticatedContext("uid-a", { email: "uid-a@example.com", email_verified: true }).firestore(DATABASE_ID);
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
  await seedApprovedAdmin("uid-a");
  const userADb = testEnv.authenticatedContext("uid-a", { email: "uid-a@example.com", email_verified: true }).firestore(DATABASE_ID);
  const userBDb = testEnv.authenticatedContext("uid-b", { email: "uid-b@example.com", email_verified: true }).firestore(DATABASE_ID);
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
  await seedApprovedAdmin("uid-a");
  const userADb = testEnv.authenticatedContext("uid-a", { email: "uid-a@example.com", email_verified: true }).firestore(DATABASE_ID);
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
  await seedApprovedAdmin("uid-a");
  const userADb = testEnv.authenticatedContext("uid-a", { email: "uid-a@example.com", email_verified: true }).firestore(DATABASE_ID);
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
      personnelViewMode: "glass_executive",
      liquidGlassOpticsJson: '{"isFullAppGlassEnabled":true}',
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
      personnelViewMode: "invalid_mode",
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
  await seedApprovedAdmin("uid-a");
  const userADb = testEnv.authenticatedContext("uid-a", { email: "uid-a@example.com", email_verified: true }).firestore(DATABASE_ID);
  const userBDb = testEnv.authenticatedContext("uid-b", { email: "uid-b@example.com", email_verified: true }).firestore(DATABASE_ID);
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
  await seedApprovedAdmin("admin-1", "admin@example.com", "39VN-6X79-87UR-3M79");
  await seedApprovedAdmin("admin-2", "admin2@example.com", "44AA-55BB-66CC-77DD");
  const adminDb = testEnv.authenticatedContext("admin-1", { email: "admin@example.com", email_verified: true }).firestore(DATABASE_ID);
  const memberDb = testEnv.authenticatedContext("member-1", { email: "member1@example.com", email_verified: true }).firestore(DATABASE_ID);
  const otherAdminDb = testEnv.authenticatedContext("admin-2", { email: "admin2@example.com", email_verified: true }).firestore(DATABASE_ID);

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
  await seedApprovedAdmin("admin-1", "admin@example.com", "39VN-6X79-87UR-3M79");
  const adminDb = testEnv.authenticatedContext("admin-1", { email: "admin@example.com", email_verified: true }).firestore(DATABASE_ID);
  const m1Db = testEnv.authenticatedContext("member-1", { email: "member1@example.com", email_verified: true }).firestore(DATABASE_ID);
  const m2Db = testEnv.authenticatedContext("member-2", { email: "member2@example.com", email_verified: true }).firestore(DATABASE_ID);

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
  // AND cannot reset boundPersonnelId back to 0 on the same key to bypass the lock
  await assertSucceeds(m1Ref.update({ boundPersonnelId: 1, updatedAt: nowServerTs() }));
  await assertFails(m1Ref.update({ boundPersonnelId: 2, updatedAt: nowServerTs() }));
  await assertFails(
    m1Ref.update({
      boundPersonnelId: 0,
      lastActiveAtMillis: 1732999998000,
      updatedAt: nowServerTs(),
    })
  );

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

test("approved workspace members read shared operational data directly while pending, revoked, stale-epoch, and outsiders are denied", async () => {
  await seedApprovedAdmin("admin-1", "admin@example.com", "39VN-6X79-87UR-3M79");
  const adminDb = testEnv.authenticatedContext("admin-1", { email: "admin@example.com", email_verified: true }).firestore(DATABASE_ID);
  const memberDb = testEnv.authenticatedContext("member-1", { email: "member1@example.com", email_verified: true }).firestore(DATABASE_ID);
  const pendingDb = testEnv.authenticatedContext("member-pending", { email: "pending@example.com", email_verified: true }).firestore(DATABASE_ID);
  const outsiderDb = testEnv.authenticatedContext("outsider", { email: "outsider@example.com", email_verified: true }).firestore(DATABASE_ID);

  await assertSucceeds(
    adminDb.collection("activation_keys").doc("RP7K-9M2X").set(makeActivationKeyPayload())
  );
  await assertSucceeds(
    adminDb.collection("users").doc("admin-1").collection("workspace").doc("activation").set(makeActivationKeyPayload())
  );

  // Admin writes personnel, leaves, permanence, & settings BEFORE member joins (no allowedMemberUids)
  await assertSucceeds(
    adminDb.collection("users").doc("admin-1").collection("personnel").doc("1").set(makePersonnelPayload())
  );
  await assertSucceeds(
    adminDb.collection("users").doc("admin-1").collection("leaves").doc("1").set(makeLeavePayload())
  );
  await assertSucceeds(
    adminDb.collection("users").doc("admin-1").collection("permanence").doc("2026-11_15").set(makePermanencePayload())
  );
  await assertSucceeds(
    adminDb.collection("users").doc("admin-1").collection("preferences").doc("app_settings").set(makeSettingsPayload())
  );

  // Member joins -> approved immediately (auto-join)
  await assertSucceeds(
    memberDb.collection("users").doc("admin-1").collection("members").doc("member-1").set(makeWorkspaceMemberPayload())
  );

  // Approved member reads personnel, leaves, permanence, and app_settings directly (even when Admin is offline)
  const personnelSnap = await assertSucceeds(
    memberDb.collection("users").doc("admin-1").collection("personnel").get()
  );
  assert.equal(personnelSnap.size, 1);
  const leavesSnap = await assertSucceeds(
    memberDb.collection("users").doc("admin-1").collection("leaves").get()
  );
  assert.equal(leavesSnap.size, 1);
  const permSnap = await assertSucceeds(
    memberDb.collection("users").doc("admin-1").collection("permanence").get()
  );
  assert.equal(permSnap.size, 1);
  await assertSucceeds(
    memberDb.collection("users").doc("admin-1").collection("preferences").doc("app_settings").get()
  );

  // Member CANNOT write/delete Admin's operational collections or preferences
  await assertFails(
    memberDb.collection("users").doc("admin-1").collection("personnel").doc("1").update({
      fullName: "Tampered",
      updatedAt: nowServerTs(),
    })
  );
  await assertFails(
    memberDb.collection("users").doc("admin-1").collection("leaves").doc("2").set(makeLeavePayload({ roomId: 2 }))
  );
  await assertFails(
    memberDb.collection("users").doc("admin-1").collection("permanence").doc("2026-11_16").set(makePermanencePayload({ dayOfMonth: 16 }))
  );
  await assertFails(
    memberDb.collection("users").doc("admin-1").collection("preferences").doc("app_settings").update({
      dutyThresholdDays: 10,
      updatedAt: nowServerTs(),
    })
  );

  // Pending member is strictly denied operational reads
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore(DATABASE_ID)
      .collection("users").doc("admin-1").collection("members").doc("member-pending")
      .set(makeWorkspaceMemberPayload({ memberUid: "member-pending", email: "pending@example.com", status: "PENDING" }));
  });
  await assertFails(pendingDb.collection("users").doc("admin-1").collection("personnel").get());
  await assertFails(pendingDb.collection("users").doc("admin-1").collection("leaves").get());
  await assertFails(pendingDb.collection("users").doc("admin-1").collection("permanence").get());
  await assertFails(pendingDb.collection("users").doc("admin-1").collection("preferences").doc("app_settings").get());

  // Outsider is strictly denied operational reads even with allowedMemberUids filter queries
  await assertFails(
    outsiderDb.collection("users").doc("admin-1").collection("personnel").get()
  );
  await assertFails(
    outsiderDb.collection("users").doc("admin-1").collection("leaves").get()
  );
  await assertFails(
    outsiderDb.collection("users").doc("admin-1").collection("permanence").get()
  );
  await assertFails(
    outsiderDb.collection("users").doc("admin-1").collection("personnel")
      .where("allowedMemberUids", "array-contains", "member-1")
      .get()
  );
  await assertFails(
    outsiderDb.collection("users").doc("admin-1").collection("personnel")
      .where("allowedMemberUids", "array-contains", "outsider")
      .get()
  );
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

  // Revoking member immediately blocks shared operational reads
  await assertSucceeds(
    adminDb.collection("users").doc("admin-1").collection("members").doc("member-1").update({
      status: "REVOKED",
      updatedAt: nowServerTs(),
    })
  );
  await assertFails(memberDb.collection("users").doc("admin-1").collection("personnel").get());
  await assertFails(memberDb.collection("users").doc("admin-1").collection("leaves").get());
  await assertFails(memberDb.collection("users").doc("admin-1").collection("permanence").get());

  // Re-approve member-1 then bump minValidEpoch -> stale epoch immediately blocks reads
  await assertSucceeds(
    adminDb.collection("users").doc("admin-1").collection("members").doc("member-1").update({
      status: "APPROVED",
      joinedKeyEpoch: 1,
      updatedAt: nowServerTs(),
    })
  );
  await assertSucceeds(memberDb.collection("users").doc("admin-1").collection("personnel").get());
  await assertSucceeds(
    adminDb.collection("users").doc("admin-1").collection("workspace").doc("activation").update({
      keyEpoch: 2,
      minValidEpoch: 2,
      updatedAt: nowServerTs(),
    })
  );
  await assertFails(memberDb.collection("users").doc("admin-1").collection("personnel").get());
  await assertFails(memberDb.collection("users").doc("admin-1").collection("leaves").get());
});

test("super admin is auto-authorized via verified charfeddine23aa@gmail.com and manages sub-admin requests, codes, and revocation", async () => {
  const superDb = testEnv
    .authenticatedContext("super-uid", {
      email: "charfeddine23aa@gmail.com",
      email_verified: true,
    })
    .firestore(DATABASE_ID);
  const unverifiedSpoofDb = testEnv
    .authenticatedContext("spoof-uid", {
      email: "charfeddine23aa@gmail.com",
      email_verified: false,
    })
    .firestore(DATABASE_ID);
  const subDb = testEnv
    .authenticatedContext("sub-uid", {
      email: "subadmin@example.com",
      email_verified: true,
    })
    .firestore(DATABASE_ID);
  const wrongUserDb = testEnv
    .authenticatedContext("wrong-uid", {
      email: "wrong@example.com",
      email_verified: true,
    })
    .firestore(DATABASE_ID);

  // Super Admin can write directly to their own admin workspace without /approved_admins doc
  await assertSucceeds(
    superDb.collection("users").doc("super-uid").collection("personnel").doc("1").set(makePersonnelPayload())
  );

  // Unverified spoof of super admin email cannot read requests or bypass admin gate
  await assertFails(unverifiedSpoofDb.collection("admin_access_requests").get());
  await assertFails(
    unverifiedSpoofDb.collection("users").doc("spoof-uid").collection("personnel").doc("1").set(makePersonnelPayload())
  );

  // Unapproved sub-admin CANNOT write admin workspace or activation keys before approval
  await assertFails(
    subDb.collection("users").doc("sub-uid").collection("personnel").doc("1").set(makePersonnelPayload())
  );
  await assertFails(
    subDb.collection("activation_keys").doc("AB12-CD34").set(
      makeActivationKeyPayload({ keyCode: "AB12-CD34", adminUid: "sub-uid", adminEmail: "subadmin@example.com" })
    )
  );

  // Sub-admin submits access request (cannot self-approve or pre-assign code)
  const reqRef = subDb.collection("admin_access_requests").doc("sub-uid");
  await assertFails(
    reqRef.set({
      applicantUid: "sub-uid",
      email: "subadmin@example.com",
      displayName: "Sub Admin",
      workspaceTitle: "السرية الثانية",
      deviceInfo: "Pixel 8",
      status: "APPROVED",
      assignedCode: "39VN-6X79-87UR-3M79",
      requestedAtMillis: 1732000000000,
      reviewedAtMillis: 1732000000000,
      createdAt: nowServerTs(),
      updatedAt: nowServerTs(),
    })
  );
  await assertSucceeds(
    reqRef.set({
      applicantUid: "sub-uid",
      email: "subadmin@example.com",
      displayName: "Sub Admin",
      workspaceTitle: "السرية الثانية",
      deviceInfo: "Pixel 8",
      status: "PENDING",
      assignedCode: "",
      requestedAtMillis: 1732000000000,
      reviewedAtMillis: 0,
      createdAt: nowServerTs(),
      updatedAt: nowServerTs(),
    })
  );

  // Non-super-admin cannot list all requests or codes
  await assertFails(subDb.collection("admin_access_requests").get());
  await assertFails(subDb.collection("admin_activation_codes").get());
  await assertFails(subDb.collection("approved_admins").get());

  // Super Admin lists requests, issues 16-char activation code, and updates request
  const listSnap = await assertSucceeds(superDb.collection("admin_access_requests").get());
  assert.equal(listSnap.size, 1);

  const issuedCode = "39VN-6X79-87UR-3M79";
  await assertSucceeds(
    superDb.collection("admin_activation_codes").doc(issuedCode).set({
      code: issuedCode,
      targetEmail: "subadmin@example.com",
      assignedAdminUid: "",
      workspaceTitle: "السرية الثانية",
      paused: false,
      revoked: false,
      claimedAtMillis: 0,
      createdByEmail: "charfeddine23aa@gmail.com",
      createdAt: nowServerTs(),
      updatedAt: nowServerTs(),
    })
  );
  await assertSucceeds(
    superDb.collection("admin_access_requests").doc("sub-uid").update({
      status: "APPROVED",
      assignedCode: issuedCode,
      reviewedAtMillis: 1732000010000,
      updatedAt: nowServerTs(),
    })
  );

  // Wrong Google user cannot claim sub-admin's activation code
  await assertFails(
    wrongUserDb.collection("admin_activation_codes").doc(issuedCode).update({
      assignedAdminUid: "wrong-uid",
      claimedAtMillis: 1732000020000,
      updatedAt: nowServerTs(),
    })
  );
  await assertFails(
    wrongUserDb.collection("approved_admins").doc("wrong-uid").set({
      adminUid: "wrong-uid",
      email: "wrong@example.com",
      displayName: "Wrong",
      workspaceTitle: "Fake",
      activationCode: issuedCode,
      status: "ACTIVE",
      approvedAtMillis: 1732000020000,
      lastActiveAtMillis: 1732000020000,
      createdAt: nowServerTs(),
      updatedAt: nowServerTs(),
    })
  );

  // Intended Sub-Admin claims the 16-char activation code & creates approved_admins/sub-uid
  await assertSucceeds(
    subDb.collection("admin_activation_codes").doc(issuedCode).update({
      assignedAdminUid: "sub-uid",
      claimedAtMillis: 1732000020000,
      updatedAt: nowServerTs(),
    })
  );
  await assertSucceeds(
    subDb.collection("approved_admins").doc("sub-uid").set({
      adminUid: "sub-uid",
      email: "subadmin@example.com",
      displayName: "Sub Admin",
      workspaceTitle: "السرية الثانية",
      activationCode: issuedCode,
      status: "ACTIVE",
      approvedAtMillis: 1732000020000,
      lastActiveAtMillis: 1732000020000,
      createdAt: nowServerTs(),
      updatedAt: nowServerTs(),
    })
  );

  // Active sub-admin can now manage their own workspace & issue their own 8-char user activation keys
  await assertSucceeds(
    subDb.collection("users").doc("sub-uid").collection("personnel").doc("1").set(makePersonnelPayload())
  );
  await assertSucceeds(
    subDb.collection("activation_keys").doc("SUB1-KEY9").set(
      makeActivationKeyPayload({ keyCode: "SUB1-KEY9", adminUid: "sub-uid", adminEmail: "subadmin@example.com" })
    )
  );

  // Super Admin pauses/revokes sub-admin -> sub-admin immediately loses admin workspace permissions & cannot self-restore
  await assertSucceeds(
    superDb.collection("approved_admins").doc("sub-uid").update({
      status: "REVOKED",
      updatedAt: nowServerTs(),
    })
  );
  await assertFails(
    subDb.collection("approved_admins").doc("sub-uid").update({
      status: "ACTIVE",
      updatedAt: nowServerTs(),
    })
  );
  await assertFails(
    subDb.collection("users").doc("sub-uid").collection("personnel").doc("2").set(makePersonnelPayload({ roomId: 2 }))
  );
});

test("security PoC: unverified emails are denied, persona lock cannot reset, and paused/revoked sub-admin blocks members", async () => {
  const superDb = testEnv
    .authenticatedContext("super-uid", { email: "charfeddine23aa@gmail.com", email_verified: true })
    .firestore(DATABASE_ID);
  await seedApprovedAdmin("sub-admin-1", "subadmin1@example.com", "39VN-6X79-87UR-3M79", "ACTIVE");
  const subAdminDb = testEnv
    .authenticatedContext("sub-admin-1", { email: "subadmin1@example.com", email_verified: true })
    .firestore(DATABASE_ID);
  const unverifiedUserDb = testEnv
    .authenticatedContext("unverified-u1", { email: "unverified@example.com", email_verified: false })
    .firestore(DATABASE_ID);
  const verifiedMemberDb = testEnv
    .authenticatedContext("member-v1", { email: "memberv1@example.com", email_verified: true })
    .firestore(DATABASE_ID);

  // Set up workspace + data for sub-admin-1
  await assertSucceeds(
    subAdminDb.collection("activation_keys").doc("SUBK-8899").set(
      makeActivationKeyPayload({
        keyCode: "SUBK-8899",
        adminUid: "sub-admin-1",
        adminEmail: "subadmin1@example.com",
        maxMembers: 1,
        activeMembersCount: 0,
      })
    )
  );
  await assertSucceeds(
    subAdminDb.collection("users").doc("sub-admin-1").collection("workspace").doc("activation").set(
      makeActivationKeyPayload({
        keyCode: "SUBK-8899",
        adminUid: "sub-admin-1",
        adminEmail: "subadmin1@example.com",
        maxMembers: 1,
        activeMembersCount: 0,
      })
    )
  );
  await assertSucceeds(
    subAdminDb.collection("users").doc("sub-admin-1").collection("personnel").doc("1").set(makePersonnelPayload())
  );

  // Unverified user CANNOT submit admin request, join workspace, or claim admin code
  await assertFails(
    unverifiedUserDb.collection("admin_access_requests").doc("unverified-u1").set({
      applicantUid: "unverified-u1",
      email: "unverified@example.com",
      displayName: "Unverified",
      workspaceTitle: "Fake",
      deviceInfo: "Pixel 8",
      status: "PENDING",
      assignedCode: "",
      requestedAtMillis: 1732000000000,
      reviewedAtMillis: 0,
      createdAt: nowServerTs(),
      updatedAt: nowServerTs(),
    })
  );
  await assertFails(
    unverifiedUserDb.collection("users").doc("sub-admin-1").collection("members").doc("unverified-u1").set(
      makeWorkspaceMemberPayload({
        memberUid: "unverified-u1",
        email: "unverified@example.com",
        joinedKeyCode: "SUBK-8899",
      })
    )
  );

  // Verified member joins, fills cap (maxMembers = 1), binds persona = 1, and can rejoin without reset
  const vMemberRef = verifiedMemberDb.collection("users").doc("sub-admin-1").collection("members").doc("member-v1");
  await assertSucceeds(
    vMemberRef.set(
      makeWorkspaceMemberPayload({
        memberUid: "member-v1",
        email: "memberv1@example.com",
        joinedKeyCode: "SUBK-8899",
      })
    )
  );
  await assertSucceeds(
    subAdminDb.collection("activation_keys").doc("SUBK-8899").update({
      activeMembersCount: 1,
      updatedAt: nowServerTs(),
    })
  );
  await assertSucceeds(vMemberRef.update({ boundPersonnelId: 1, updatedAt: nowServerTs() }));
  // Rejoin keeping same key & persona succeeds even at maxMembers cap
  await assertSucceeds(
    vMemberRef.update({
      lastActiveAtMillis: 1732999999000,
      updatedAt: nowServerTs(),
    })
  );
  // Attempting to reset boundPersonnelId to 0 on same key is rejected
  await assertFails(
    vMemberRef.update({
      boundPersonnelId: 0,
      lastActiveAtMillis: 1732999999500,
      updatedAt: nowServerTs(),
    })
  );

  // Member can read sub-admin workspace while sub-admin is ACTIVE
  await assertSucceeds(
    verifiedMemberDb.collection("users").doc("sub-admin-1").collection("personnel").get()
  );

  // Super Admin pauses sub-admin-1 -> approved member immediately loses read access
  await assertSucceeds(
    superDb.collection("approved_admins").doc("sub-admin-1").update({
      status: "PAUSED",
      updatedAt: nowServerTs(),
    })
  );
  await assertFails(
    verifiedMemberDb.collection("users").doc("sub-admin-1").collection("personnel").get()
  );
  await assertFails(
    verifiedMemberDb.collection("users").doc("sub-admin-1").collection("preferences").doc("app_settings").get()
  );
});

test("security PoC: unverified member cannot read workspace even if pre-marked APPROVED, same-key rejoin preserves APPROVED with requireApproval, and unverified applicant cannot delete request", async () => {
  const adminDb = testEnv
    .authenticatedContext("admin-sec", { email: "charfeddine23aa@gmail.com", email_verified: true })
    .firestore(DATABASE_ID);
  const unverifiedMemberDb = testEnv
    .authenticatedContext("unverified-m1", { email: "unverifiedm1@example.com", email_verified: false })
    .firestore(DATABASE_ID);
  const approvedMemberDb = testEnv
    .authenticatedContext("approved-m1", { email: "approvedm1@example.com", email_verified: true })
    .firestore(DATABASE_ID);
  const unverifiedApplicantDb = testEnv
    .authenticatedContext("unverified-req1", { email: "unverifiedreq1@example.com", email_verified: false })
    .firestore(DATABASE_ID);

  // Admin creates workspace & key with requireApproval = true
  await assertSucceeds(
    adminDb.collection("activation_keys").doc("APPR-9911").set(
      makeActivationKeyPayload({
        keyCode: "APPR-9911",
        adminUid: "admin-sec",
        adminEmail: "charfeddine23aa@gmail.com",
        requireApproval: true,
        maxMembers: 5,
        activeMembersCount: 1,
      })
    )
  );
  await assertSucceeds(
    adminDb.collection("users").doc("admin-sec").collection("workspace").doc("activation").set(
      makeActivationKeyPayload({
        keyCode: "APPR-9911",
        adminUid: "admin-sec",
        adminEmail: "charfeddine23aa@gmail.com",
        requireApproval: true,
        maxMembers: 5,
        activeMembersCount: 1,
      })
    )
  );
  await assertSucceeds(
    adminDb.collection("users").doc("admin-sec").collection("personnel").doc("1").set(makePersonnelPayload())
  );

  // Admin seeds an APPROVED member doc whose account currently has email_verified = false -> reads must FAIL
  await assertSucceeds(
    adminDb.collection("users").doc("admin-sec").collection("members").doc("unverified-m1").set(
      makeWorkspaceMemberPayload({
        memberUid: "unverified-m1",
        email: "unverifiedm1@example.com",
        joinedKeyCode: "APPR-9911",
        status: "APPROVED",
      })
    )
  );
  await assertFails(
    unverifiedMemberDb.collection("users").doc("admin-sec").collection("personnel").get()
  );

  // Admin seeds an APPROVED member with verified email and checks same-key rejoin under requireApproval = true
  const mRef = approvedMemberDb.collection("users").doc("admin-sec").collection("members").doc("approved-m1");
  await assertSucceeds(
    adminDb.collection("users").doc("admin-sec").collection("members").doc("approved-m1").set(
      makeWorkspaceMemberPayload({
        memberUid: "approved-m1",
        email: "approvedm1@example.com",
        joinedKeyCode: "APPR-9911",
        joinedKeyEpoch: 1,
        joinedAtMillis: 1732000000000,
        status: "APPROVED",
      })
    )
  );

  // Rejoining on the same active key while requireApproval = true preserves APPROVED
  await assertSucceeds(
    mRef.update({
      lastActiveAtMillis: 1732000500000,
      updatedAt: nowServerTs(),
    })
  );
  // Attempting to alter joinedAtMillis on self-update fails
  await assertFails(
    mRef.update({
      joinedAtMillis: 1732000100000,
      lastActiveAtMillis: 1732000600000,
      updatedAt: nowServerTs(),
    })
  );

  // Seed a PENDING admin_access_requests doc via security-rules-disabled helper, then test unverified delete fails
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore(DATABASE_ID).collection("admin_access_requests").doc("unverified-req1").set({
      applicantUid: "unverified-req1",
      email: "unverifiedreq1@example.com",
      displayName: "Req 1",
      workspaceTitle: "Test",
      deviceInfo: "Pixel",
      status: "PENDING",
      assignedCode: "",
      requestedAtMillis: 1732000000000,
      reviewedAtMillis: 0,
      createdAt: nowServerTs(),
      updatedAt: nowServerTs(),
    });
  });
  await assertFails(
    unverifiedApplicantDb.collection("admin_access_requests").doc("unverified-req1").delete()
  );
});

test("claimed_personnel enforces unique account binding, allows member listing, and blocks hijacking or unauthorized access", async () => {
  const adminDb = testEnv
    .authenticatedContext("admin-claim", { email: "charfeddine23aa@gmail.com", email_verified: true })
    .firestore(DATABASE_ID);
  const member1Db = testEnv
    .authenticatedContext("member-c1", { email: "memberc1@example.com", email_verified: true })
    .firestore(DATABASE_ID);
  const member2Db = testEnv
    .authenticatedContext("member-c2", { email: "memberc2@example.com", email_verified: true })
    .firestore(DATABASE_ID);
  const outsiderDb = testEnv
    .authenticatedContext("outsider-c3", { email: "outsider@example.com", email_verified: true })
    .firestore(DATABASE_ID);

  await assertSucceeds(
    adminDb.collection("activation_keys").doc("CLM1-KEY2").set(
      makeActivationKeyPayload({
        keyCode: "CLM1-KEY2",
        adminUid: "admin-claim",
        adminEmail: "charfeddine23aa@gmail.com",
      })
    )
  );
  await assertSucceeds(
    adminDb.collection("users").doc("admin-claim").collection("workspace").doc("activation").set(
      makeActivationKeyPayload({
        keyCode: "CLM1-KEY2",
        adminUid: "admin-claim",
        adminEmail: "charfeddine23aa@gmail.com",
      })
    )
  );
  await assertSucceeds(
    member1Db.collection("users").doc("admin-claim").collection("members").doc("member-c1").set(
      makeWorkspaceMemberPayload({
        memberUid: "member-c1",
        email: "memberc1@example.com",
        joinedKeyCode: "CLM1-KEY2",
      })
    )
  );
  await assertSucceeds(
    member2Db.collection("users").doc("admin-claim").collection("members").doc("member-c2").set(
      makeWorkspaceMemberPayload({
        memberUid: "member-c2",
        email: "memberc2@example.com",
        joinedKeyCode: "CLM1-KEY2",
      })
    )
  );

  // Approved members can list claimed_personnel while outsiders are denied
  await assertSucceeds(member1Db.collection("users").doc("admin-claim").collection("claimed_personnel").get());
  await assertSucceeds(member2Db.collection("users").doc("admin-claim").collection("claimed_personnel").get());
  await assertFails(outsiderDb.collection("users").doc("admin-claim").collection("claimed_personnel").get());

  // Member 1 cannot spoof another user's UID or mismatched doc ID
  await assertFails(
    member1Db.collection("users").doc("admin-claim").collection("claimed_personnel").doc("10").set({
      personnelId: 10,
      claimedByUid: "member-c2",
      updatedAtMillis: 1732000000000,
      createdAt: nowServerTs(),
      updatedAt: nowServerTs(),
    })
  );
  await assertFails(
    member1Db.collection("users").doc("admin-claim").collection("claimed_personnel").doc("10").set({
      personnelId: 11,
      claimedByUid: "member-c1",
      updatedAtMillis: 1732000000000,
      createdAt: nowServerTs(),
      updatedAt: nowServerTs(),
    })
  );

  // Member 1 claims personnel 10 legitimately
  await assertSucceeds(
    member1Db.collection("users").doc("admin-claim").collection("claimed_personnel").doc("10").set({
      personnelId: 10,
      claimedByUid: "member-c1",
      updatedAtMillis: 1732000000000,
      createdAt: nowServerTs(),
      updatedAt: nowServerTs(),
    })
  );

  // Member 2 CANNOT overwrite or delete Member 1's claim on personnel 10
  await assertFails(
    member2Db.collection("users").doc("admin-claim").collection("claimed_personnel").doc("10").set({
      personnelId: 10,
      claimedByUid: "member-c2",
      updatedAtMillis: 1732000010000,
      createdAt: nowServerTs(),
      updatedAt: nowServerTs(),
    })
  );
  await assertFails(
    member2Db.collection("users").doc("admin-claim").collection("claimed_personnel").doc("10").update({
      claimedByUid: "member-c2",
      updatedAtMillis: 1732000010000,
      updatedAt: nowServerTs(),
    })
  );
  await assertFails(
    member2Db.collection("users").doc("admin-claim").collection("claimed_personnel").doc("10").delete()
  );

  // Member 2 CAN list claimed_personnel and see personnel 10 is already claimed
  const claimedSnap = await assertSucceeds(
    member2Db.collection("users").doc("admin-claim").collection("claimed_personnel").get()
  );
  assert.equal(claimedSnap.size, 1);
  assert.equal(claimedSnap.docs[0].data().personnelId, 10);

  // Admin can remove the claim when unbinding or revoking Member 1
  await assertSucceeds(
    adminDb.collection("users").doc("admin-claim").collection("claimed_personnel").doc("10").delete()
  );
});

test("error_reports is strictly write-only for verified users and readable/manageable exclusively by Super Admin", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const unverifiedDb = testEnv.authenticatedContext("unverified-err", {
    email: "unverified@example.com",
    email_verified: false,
  }).firestore();
  const userDb = testEnv.authenticatedContext("user-err-1", {
    email: "user1@example.com",
    email_verified: true,
  }).firestore();
  const superAdminDb = testEnv.authenticatedContext("super-admin-err", {
    email: "charfeddine23aa@gmail.com",
    email_verified: true,
  }).firestore();

  const reportId = "err_1732000000000_abcd1234";
  const validPayload = {
    fingerprint: "0123456789abcdef0123456789abcdef",
    severity: "ERROR",
    errorType: "IllegalStateException",
    message: "Redacted error summary",
    stackTrace: "java.lang.IllegalStateException: Redacted error summary\n\tat com.example.Test(Test.kt:12)",
    screen: "CloudSync",
    operation: "UPDATE",
    appVersion: "1.45.0",
    deviceModel: "Google Pixel 8",
    androidVersion: "Android 14",
    userRole: "USER",
    reporterUid: "user-err-1",
    occurrenceCount: 2,
    status: "OPEN",
    timestampMillis: 1732000000000,
    createdAt: nowServerTs(),
    updatedAt: nowServerTs(),
  };

  // Unauthenticated and unverified users cannot create or read
  await assertFails(unauthDb.collection("error_reports").doc(reportId).set(validPayload));
  await assertFails(unauthDb.collection("error_reports").get());
  await assertFails(unverifiedDb.collection("error_reports").doc(reportId).set({
    ...validPayload,
    reporterUid: "unverified-err",
  }));

  // Regular verified user cannot spoof UID, force RESOLVED, inject extra PII fields, or exceed bounds
  await assertFails(userDb.collection("error_reports").doc("err_spoof_1234").set({
    ...validPayload,
    reporterUid: "someone-else",
  }));
  await assertFails(userDb.collection("error_reports").doc("err_resolved_1234").set({
    ...validPayload,
    status: "RESOLVED",
  }));
  await assertFails(userDb.collection("error_reports").doc("err_pii_1234").set({
    ...validPayload,
    email: "user1@example.com",
  }));
  await assertFails(userDb.collection("error_reports").doc("err_big_1234").set({
    ...validPayload,
    stackTrace: "x".repeat(3501),
  }));
  await assertFails(userDb.collection("error_reports").doc("err_badfp_1234").set({
    ...validPayload,
    fingerprint: "NOT_HEX",
  }));

  // Valid silent submission succeeds
  await assertSucceeds(userDb.collection("error_reports").doc(reportId).set(validPayload));

  // Regular user CANNOT get, list, update, or delete (even their own report)
  await assertFails(userDb.collection("error_reports").doc(reportId).get());
  await assertFails(userDb.collection("error_reports").get());
  await assertFails(userDb.collection("error_reports").doc(reportId).update({
    status: "RESOLVED",
    updatedAt: nowServerTs(),
  }));
  await assertFails(userDb.collection("error_reports").doc(reportId).delete());

  // Super Admin CAN list, get, mark RESOLVED, and delete
  const listSnap = await assertSucceeds(superAdminDb.collection("error_reports").get());
  assert.equal(listSnap.size, 1);
  assert.equal(listSnap.docs[0].data().status, "OPEN");

  await assertSucceeds(superAdminDb.collection("error_reports").doc(reportId).get());

  // Even Super Admin cannot mutate immutable audit fields
  await assertFails(superAdminDb.collection("error_reports").doc(reportId).update({
    reporterUid: "tampered",
    updatedAt: nowServerTs(),
  }));
  await assertFails(superAdminDb.collection("error_reports").doc(reportId).update({
    fingerprint: "fedcba9876543210fedcba9876543210",
    updatedAt: nowServerTs(),
  }));

  // Super Admin resolves then deletes
  await assertSucceeds(superAdminDb.collection("error_reports").doc(reportId).update({
    status: "RESOLVED",
    updatedAt: nowServerTs(),
  }));
  await assertSucceeds(superAdminDb.collection("error_reports").doc(reportId).delete());
});




