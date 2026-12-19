const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_foundry";
const BOB_UID = "bob_foundry";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function sampleLogsheet(userId, now) {
  return {
    userId,
    date: "2026-12-16",
    formCode: "F-MFG-001, Rev. 1",
    liningHeatB: "B-20/99",
    liningHeatD: "D-87/41",
    priorCumulativeKg: 76618.0,
    preparedBy: "PRATIK PATIL",
    checkedBy: "",
    approvedBy: "",
    notes: "",
    createdAt: now,
    updatedAt: now,
  };
}

function sampleHeat(userId, logsheetId, now) {
  return {
    userId,
    logsheetId,
    srNo: 1,
    furnace: "B",
    grade: "HK",
    heatNo: "B-7595/95",
    bathMetalKg: 0,
    measuredTempC: 1650,
    baseCharge: { hk: 140, ingot2418: 115, crLc: 6, feSi: 3, feMnHc: 2, mixFr: 20, fr: 110, alloy8020: 4 },
    lateAddition: { alloy8020: 2 },
    totalChargeKg: 402,
    initialTimeMinutes: 630,
    finalTimeMinutes: 720,
    durationMinutes: 90,
    kgPerHr: 268,
    initialUnit: 814195,
    finalUnit: 814554,
    unitDiff: 359,
    unitsPerKg: 0.893,
    timeLossMinutes: 0,
    holdNote: "",
    castings: [{ name: "SANJEEV AUTO ISO BASKET", qty: "2" }],
    chemistry: { c: 0.377, si: 1.59, mn: 0.987, cr: 24.4, ni: 18.5, nb: 0.403, s: 0.015, p: 0.025, mo: 0.163, v: 0.064, w: 0.058 },
    createdAt: now,
    updatedAt: now,
  };
}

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

test("Unauthenticated users cannot read or write logsheets or heats", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(db.collection(`users/${ALICE_UID}/logsheets`).get());
  await assertFails(
    db.collection(`users/${ALICE_UID}/logsheets`).doc("2026-12-16").set(sampleLogsheet(ALICE_UID, now))
  );
  await assertFails(
    db.collection(`users/${ALICE_UID}/logsheets/2026-12-16/heats`).doc("h1").set(sampleHeat(ALICE_UID, "2026-12-16", now))
  );
});

test("Owner can create, list, update, and delete logsheets and heats", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    db.collection(`users/${ALICE_UID}/logsheets`).doc("2026-12-16").set(sampleLogsheet(ALICE_UID, created))
  );
  await assertSucceeds(db.collection(`users/${ALICE_UID}/logsheets`).get());
  await assertSucceeds(
    db.collection(`users/${ALICE_UID}/logsheets`).doc("2026-12-16").update({
      checkedBy: "LEAD INSPECTOR",
      updatedAt: updated,
    })
  );

  await assertSucceeds(
    db.collection(`users/${ALICE_UID}/logsheets/2026-12-16/heats`).doc("heat_1").set(sampleHeat(ALICE_UID, "2026-12-16", created))
  );
  await assertSucceeds(db.collection(`users/${ALICE_UID}/logsheets/2026-12-16/heats`).get());
  await assertSucceeds(
    db.collection(`users/${ALICE_UID}/logsheets/2026-12-16/heats`).doc("heat_1").update({
      measuredTempC: 1655,
      updatedAt: updated,
    })
  );
  await assertSucceeds(
    db.collection(`users/${ALICE_UID}/logsheets/2026-12-16/heats`).doc("heat_1").delete()
  );
});

test("Cross-user access and schema/ghost-field tampering are denied", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection(`users/${BOB_UID}/logsheets`).doc("2026-12-16").set(sampleLogsheet(BOB_UID, now));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/logsheets`).doc("2026-12-16").get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/logsheets`).get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/logsheets`).doc("2026-12-16").update({ notes: "Hijack" })
  );

  // Reject ghost `id` field
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/logsheets`).doc("2026-12-17").set({
      ...sampleLogsheet(ALICE_UID, now),
      id: "2026-12-17",
    })
  );
  // Reject future timestamp
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/logsheets`).doc("2026-12-18").set({
      ...sampleLogsheet(ALICE_UID, new Date(Date.now() + 60000)),
    })
  );
  // Accept Furnace A, C, E
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/logsheets/2026-12-16/heats`).doc("heat_e").set({
      ...sampleHeat(ALICE_UID, "2026-12-16", now),
      furnace: "E",
    })
  );
  // Reject invalid furnace enum
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/logsheets/2026-12-16/heats`).doc("bad_f").set({
      ...sampleHeat(ALICE_UID, "2026-12-16", now),
      furnace: "Z",
    })
  );
});
