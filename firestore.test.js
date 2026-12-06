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
