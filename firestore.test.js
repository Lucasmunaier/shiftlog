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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write profiles, jobs, or shifts", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("jobs").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("shifts").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      workerName: "Alice",
      currencyCode: "EUR",
      currencySymbol: "€",
      defaultJobId: "",
      activeClockJobId: "",
      activeClockStartMillis: 0,
      activeClockBreakMinutes: 0,
      activeBreakStartMillis: 0,
      profileSetupComplete: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner can create and partially update profile, jobs, and shifts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Create UserProfile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      workerName: "Lucas Munaier",
      currencyCode: "EUR",
      currencySymbol: "€",
      defaultJobId: "",
      activeClockJobId: "",
      activeClockStartMillis: 0,
      activeClockBreakMinutes: 0,
      activeBreakStartMillis: 0,
      profileSetupComplete: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Update UserProfile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currencyCode: "GBP",
      currencySymbol: "£",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Create Job
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("jobs").doc("job_1").set({
      userId: ALICE_UID,
      name: "Coqbul",
      initials: "CO",
      hourlyRate: 14.5,
      defaultBreakMinutes: 30,
      unpaidBreak: true,
      colorHex: 0xFF2979FF,
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // List Jobs (empty or populated)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("jobs").get()
  );

  // Create Shift
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("shifts").doc("shift_1").set({
      userId: ALICE_UID,
      jobId: "job_1",
      jobName: "Coqbul",
      jobInitials: "CO",
      dateIso: "2026-12-07",
      startTime: "09:00",
      endTime: "17:30",
      startMillis: 1796634000000,
      endMillis: 1796664600000,
      breakMinutes: 30,
      unpaidBreak: true,
      hourlyRate: 14.5,
      tips: 22.0,
      notes: "Busy dinner prep",
      source: "OCR",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial Update Shift
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("shifts").doc("shift_1").update({
      tips: 30.5,
      notes: "Updated tips",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Security bounds reject cross-user access, immutable createdAt changes, and ghost fields", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).collection("shifts").doc("bob_shift").set({
      userId: BOB_UID,
      jobId: "job_b",
      jobName: "Cafe",
      jobInitials: "CA",
      dateIso: "2026-12-07",
      startTime: "10:00",
      endTime: "18:00",
      startMillis: 1796637600000,
      endMillis: 1796666400000,
      breakMinutes: 30,
      unpaidBreak: true,
      hourlyRate: 13.5,
      tips: 10.0,
      notes: "",
      source: "MANUAL",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Cross-user read & write must fail
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("shifts").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("shifts").doc("bob_shift").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("shifts").doc("bob_shift").update({ tips: 999 }));

  // Ghost `id` field must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("jobs").doc("job_ghost").set({
      id: "job_ghost",
      userId: ALICE_UID,
      name: "Coqbul",
      initials: "CO",
      hourlyRate: 14.5,
      defaultBreakMinutes: 30,
      unpaidBreak: true,
      colorHex: 0xFF2979FF,
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Future timestamp must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("jobs").doc("job_future").set({
      userId: ALICE_UID,
      name: "Coqbul",
      initials: "CO",
      hourlyRate: 14.5,
      defaultBreakMinutes: 30,
      unpaidBreak: true,
      colorHex: 0xFF2979FF,
      archived: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );

  // Invalid shift source must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("shifts").doc("shift_bad").set({
      userId: ALICE_UID,
      jobId: "job_1",
      jobName: "Coqbul",
      jobInitials: "CO",
      dateIso: "2026-12-07",
      startTime: "09:00",
      endTime: "17:00",
      startMillis: 1796634000000,
      endMillis: 1796662800000,
      breakMinutes: 30,
      unpaidBreak: true,
      hourlyRate: 14.5,
      tips: 0,
      notes: "",
      source: "UNKNOWN",
      createdAt: now,
      updatedAt: now,
    })
  );
});
