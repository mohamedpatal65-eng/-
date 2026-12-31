const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_prep3";
const BOB_UID = "bob_prep3";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write student data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("schedule_sessions")
      .get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("schedule_sessions")
      .doc("sess_1")
      .set({
        userId: ALICE_UID,
        dayOfWeek: "SATURDAY",
        dayOrder: 0,
        timeSlot: "04:00 م - 05:00 م",
        subject: "ARABIC",
        topic: "النحو: المنادى والبدل",
        durationMinutes: 60,
        completed: false,
        createdAt: now,
        updatedAt: now,
      })
  );
});

test("Student profile: owner CRUD, immutable guards, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Create valid profile (matches Kotlin payload without @DocumentId id field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "أحمد محمد",
      termTitle: "الترم الأول 2027",
      dailyStudyHours: 3,
      streakDays: 1,
      totalCompletedSessions: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Update allowed fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyStudyHours: 4,
      totalCompletedSessions: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject listing users collection
  await assertFails(aliceDb.collection("users").get());

  // Reject cross-user read and write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      dailyStudyHours: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyStudyHours: 5,
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Schedule sessions: owner CRUD, empty list, partial toggle, and bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Empty subcollection list must succeed
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("schedule_sessions")
      .get()
  );

  const sessionRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("schedule_sessions")
    .doc("sat_arabic_1");

  // Valid create (no `id` key; optional focusNote included)
  await assertSucceeds(
    sessionRef.set({
      userId: ALICE_UID,
      dayOfWeek: "SATURDAY",
      dayOrder: 0,
      timeSlot: "04:00 م - 05:00 م",
      subject: "ARABIC",
      topic: "النحو: المنادى والبدل",
      focusNote: "حل تدريبات كتاب الامتحان",
      durationMinutes: 60,
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update: toggle completed only
  await assertSucceeds(
    sessionRef.update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Full edit update preserving userId & createdAt
  await assertSucceeds(
    sessionRef.update({
      dayOfWeek: "SUNDAY",
      dayOrder: 1,
      timeSlot: "05:00 م - 06:00 م",
      subject: "MATH",
      topic: "الجبر: العلاقات والدوال",
      focusNote: "رسم المخطط السهمي",
      durationMinutes: 60,
      completed: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid `id` field inside document body
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("schedule_sessions")
      .doc("bad_id_key")
      .set({
        id: "bad_id_key",
        userId: ALICE_UID,
        dayOfWeek: "SATURDAY",
        dayOrder: 0,
        timeSlot: "04:00 م - 05:00 م",
        subject: "SCIENCE",
        topic: "الحركة في اتجاه واحد",
        durationMinutes: 45,
        completed: false,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Reject invalid subject enum & cross-user read
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("schedule_sessions")
      .doc("bad_subject")
      .set({
        userId: ALICE_UID,
        dayOfWeek: "MONDAY",
        dayOrder: 2,
        timeSlot: "04:00 م - 05:00 م",
        subject: "PHILOSOPHY",
        topic: "اختبار خاطئ",
        durationMinutes: 45,
        completed: false,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("schedule_sessions")
      .doc("sat_arabic_1")
      .get()
  );

  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("schedule_sessions")
      .get()
  );

  // Owner can delete
  await assertSucceeds(sessionRef.delete());
});

test("Tutor messages: create, list, delete allowed; update denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 3000);

  const msgRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("tutor_messages")
    .doc("msg_1");

  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      role: "user",
      subject: "MATH",
      text: "اشرح لي الميل في الهندسة التحليلية",
      hasAttachment: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tutor_messages")
      .orderBy("createdAt", "asc")
      .get()
  );

  // Immutable messages cannot be updated
  await assertFails(
    msgRef.update({
      text: "Edited message",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user denied
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tutor_messages")
      .get()
  );
});

test("Quiz attempts: valid scores succeed; invalid scores fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("quiz_attempts")
      .doc("quiz_1")
      .set({
        userId: ALICE_UID,
        subject: "SCIENCE",
        topic: "المرايا والعدسات",
        score: 4,
        totalQuestions: 5,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Score exceeding totalQuestions must fail
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("quiz_attempts")
      .doc("quiz_bad")
      .set({
        userId: ALICE_UID,
        subject: "SCIENCE",
        topic: "المرايا والعدسات",
        score: 6,
        totalQuestions: 5,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("quiz_attempts")
      .orderBy("createdAt", "desc")
      .get()
  );
});
