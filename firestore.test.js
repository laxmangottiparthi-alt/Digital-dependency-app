const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write user data", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("dailyRecords").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("appUsage").doc("entry_1").set({
      packageName: "com.example.app",
      appName: "Example",
      dateKey: "2026-12-29",
      minutes: 30,
      launchCount: 4,
      longestSessionMinutes: 15,
      category: "EDUCATIONAL",
      manual: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create and update user profile; cross-user and extra keys fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      dailyGoalHours: 4,
      focusStartHour: 9,
      focusEndHour: 17,
      bedtimeHour: 22,
      themeMode: "SYSTEM",
      notifyFocus: true,
      notifyBreaks: false,
      notifyGoals: true,
      notifyBedtime: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      dailyGoalHours: 3,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).update({ dailyGoalHours: 8, updatedAt: now }));
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Daily records and app usage enforce schema, ownership, and timestamp bounds", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("dailyRecords").doc("2026-12-29").set({
      dateKey: "2026-12-29",
      totalMinutes: 120,
      appCount: 4,
      educationalMinutes: 40,
      productivityMinutes: 30,
      socialMediaMinutes: 20,
      entertainmentMinutes: 20,
      gamingMinutes: 10,
      otherMinutes: 0,
      wellnessScore: 78,
      longSessions: 1,
      rapidReopens: 2,
      focusWindowMinutes: 35,
      lateNightMinutes: 10,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("appUsage").doc("entry_1").set({
      packageName: "com.google.android.youtube",
      appName: "YouTube",
      dateKey: "2026-12-29",
      minutes: 45,
      launchCount: 6,
      longestSessionMinutes: 25,
      category: "ENTERTAINMENT",
      manual: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("appUsage").get()
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("appUsage").doc("entry_future").set({
      packageName: "com.example.future",
      appName: "Future",
      dateKey: "2026-12-29",
      minutes: 10,
      launchCount: 1,
      longestSessionMinutes: 10,
      category: "OTHER",
      manual: true,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject invalid category
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("appUsage").doc("entry_bad_cat").set({
      packageName: "com.example.bad",
      appName: "Bad",
      dateKey: "2026-12-29",
      minutes: 10,
      launchCount: 1,
      longestSessionMinutes: 10,
      category: "INVALID_CAT",
      manual: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject @DocumentId `id` inside payload
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("appUsage").doc("entry_with_id").set({
      id: "entry_with_id",
      packageName: "com.example.bad",
      appName: "Bad",
      dateKey: "2026-12-29",
      minutes: 10,
      launchCount: 1,
      longestSessionMinutes: 10,
      category: "OTHER",
      manual: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user isolation
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("appUsage").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("appUsage").doc("entry_1").delete());
});

test("Category overrides, feedback, reports, habits, and assessments enforce rules", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("appCategories").doc("pkg_youtube").set({
      packageName: "com.google.android.youtube",
      appName: "YouTube",
      category: "EDUCATIONAL",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("appCategories").doc("pkg_youtube").update({
      category: "ENTERTAINMENT",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("feedbackItems").doc("fb_1").set({
      title: "Take a break",
      body: "Try scheduling short entertainment breaks.",
      feedbackType: "BREAK",
      dateKey: "2026-12-29",
      createdAt: now,
    })
  );

  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("feedbackItems").doc("fb_1").update({
      title: "Tampered",
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("weeklyReports").doc("rep_1").set({
      startDate: "2026-12-23",
      endDate: "2026-12-29",
      totalMinutes: 900,
      dailyAverageMinutes: 129,
      topAppName: "Browser",
      topCategory: "Educational",
      wellnessScore: 81,
      trendPercent: -8,
      createdAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("habits").doc("2026-12-29").set({
      dateKey: "2026-12-29",
      completedIndices: [0, 2],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("assessments").doc("quiz_1").set({
      score: 18,
      level: "Moderate",
      dateKey: "2026-12-29",
      createdAt: now,
    })
  );

  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("assessments").doc("quiz_bad").set({
      score: 99,
      level: "High",
      dateKey: "2026-12-29",
      createdAt: now,
    })
  );
});
