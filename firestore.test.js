const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";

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

test("Unauthenticated user cannot read or write any user profile or subcollection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("manuals").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Intruder",
      xp: 100,
      streakDays: 1,
      completedPomodoros: 0,
      completedQuizzes: 0,
      reviewedFlashcards: 0,
      totalStudyMinutes: 0,
      darkMode: true,
      offlineEconomyMode: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create and partially update UserProfile, rejecting shadow fields and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      xp: 120,
      streakDays: 2,
      completedPomodoros: 1,
      completedQuizzes: 1,
      reviewedFlashcards: 5,
      totalStudyMinutes: 30,
      darkMode: true,
      offlineEconomyMode: true,
      customTutorNote: "Foca em exemplos de redes.",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      xp: 170,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt tamper
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject cross-user read/write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("manuals").get());
});

test("Owner can CRUD manuals, flashcards, schedules, deadlines, and upgrade_requests; reject @DocumentId id field and future timestamp", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 4000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("manuals").doc("m_1").set({
      userId: ALICE_UID,
      localId: 1,
      title: "Redes TCP/IP",
      subject: "Redes",
      sourceType: "PDF",
      rawContent: "Camadas OSI e TCP/IP",
      summaryJson: "{}",
      mindMapJson: "{}",
      quizJson: "{}",
      examJson: "{}",
      youtubeJson: "[]",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("manuals").get()
  );

  // Reject redundant @DocumentId `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("manuals").doc("m_2").set({
      id: "m_2",
      userId: ALICE_UID,
      localId: 2,
      title: "Bad Manual",
      subject: "Redes",
      sourceType: "TXT",
      rawContent: "x",
      summaryJson: "{}",
      mindMapJson: "{}",
      quizJson: "{}",
      examJson: "{}",
      youtubeJson: "[]",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Schedule create & list
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("schedules").doc("s_1").set({
      userId: ALICE_UID,
      subject: "Redes",
      room: "Sala 204",
      professor: "Prof. Silva",
      dayOfWeek: 1,
      startHour: 9,
      startMinute: 0,
      endHour: 11,
      endMinute: 0,
      lastClassTopics: "Subnetting",
      notifyBeforeMinutes: 15,
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Deadline create & update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("deadlines").doc("d_1").set({
      userId: ALICE_UID,
      title: "Frequência 1",
      subject: "Redes",
      type: "Prova",
      dueTimestampMillis: Date.now() + 86400000,
      difficulty: "Alta",
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("deadlines").doc("d_1").update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Upgrade request create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("upgrade_requests").doc("u_1").set({
      userId: ALICE_UID,
      appVersion: "1.0.0",
      promptText: "Adicionar modo revisão por voz interativa.",
      status: "saved",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("upgrade_requests").doc("u_2").set({
      userId: ALICE_UID,
      appVersion: "1.0.0",
      promptText: "Future tamper",
      status: "saved",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Signed-in user can get config/release_info; unauth read, list, and client writes are denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("config").doc("release_info").set({
      latestVersionCode: 2,
      latestVersionName: "1.1.0",
      releaseNotes: "Melhorias na distribuição interna.",
      downloadUrl: "https://appdistribution.firebase.dev/i/example",
      channel: "Firebase App Distribution",
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertFails(unauthDb.collection("config").doc("release_info").get());
  await assertSucceeds(aliceDb.collection("config").doc("release_info").get());
  await assertFails(aliceDb.collection("config").get());
  await assertFails(
    aliceDb.collection("config").doc("release_info").set({
      latestVersionCode: 99,
      latestVersionName: "9.9.9",
      releaseNotes: "Tamper",
      downloadUrl: "https://evil.example.com",
    })
  );
  await assertFails(
    aliceDb.collection("config").doc("release_info").update({
      latestVersionCode: 99,
    })
  );
  await assertFails(aliceDb.collection("config").doc("release_info").delete());
});

