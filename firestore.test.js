const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_123";
const WORKER_UID = "worker_phone_456";
const OTHER_UID = "stranger_789";
const VALID_HASH = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";
const CLAIM_TOKEN = "a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2";
const PORTAL_CODE = "WP1042";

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

test("Unauthenticated user: cannot read or write any portal data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("portalCodes").doc(PORTAL_CODE).get());
  await assertFails(unauthDb.collection("portals").doc(ADMIN_UID).get());
  await assertFails(unauthDb.collection("portals").doc(ADMIN_UID).collection("workerViews").doc("W_101").get());
});

test("Multi-device flow: Admin publishes portal + workerView + workerClaim; Worker on separate device claims & reads ONLY own workerView", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const workerDb = testEnv.authenticatedContext(WORKER_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Admin creates portalCode, portal, worker, claim, and published workerView
  await assertSucceeds(
    adminDb.collection("portalCodes").doc(PORTAL_CODE).set({
      portalId: ADMIN_UID,
      ownerUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("portals").doc(ADMIN_UID).set({
      ownerUid: ADMIN_UID,
      portalCode: PORTAL_CODE,
      displayName: "Site Admin",
      email: "admin@example.com",
      active: true,
      adminPasswordHash: VALID_HASH,
      contractorName: "M/S Bengal Infra",
      contractorAddress: "Durgapur",
      principalEmployer: "UTCL",
      siteOffice: "Gate 2",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("portals").doc(ADMIN_UID).collection("workers").doc("W_101").set({
      workerId: "W-101",
      name: "Subrata Mondal",
      passwordHash: VALID_HASH,
      dailyRate: 520,
      otRate: 65,
      otherAllow: 200,
      nature: "Packing Plant",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("portals").doc(ADMIN_UID).collection("workerClaims").doc(CLAIM_TOKEN).set({
      workerId: "W-101",
      workerDocId: "W_101",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("portals").doc(ADMIN_UID).collection("workerViews").doc("W_101").set({
      workerId: "W-101",
      name: "Subrata Mondal",
      passwordHash: VALID_HASH,
      dailyRate: 520,
      otRate: 65,
      otherAllow: 200,
      nature: "Packing Plant",
      contractorName: "M/S Bengal Infra",
      contractorAddress: "Durgapur",
      principalEmployer: "UTCL",
      siteOffice: "Gate 2",
      attendanceItems: [{ date: "2026-12-10", month: "2026-12", status: "P", inTime: "08:00", outTime: "17:00", otHours: 2.0 }],
      elItems: [],
      slipEditItems: [],
      allowanceRuleItems: [],
      allowanceOverrideItems: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Worker on separate phone looks up portalCode & claimToken (get works; list fails)
  await assertSucceeds(workerDb.collection("portalCodes").doc(PORTAL_CODE).get());
  await assertFails(workerDb.collection("portalCodes").get());
  await assertSucceeds(workerDb.collection("portals").doc(ADMIN_UID).collection("workerClaims").doc(CLAIM_TOKEN).get());
  await assertFails(workerDb.collection("portals").doc(ADMIN_UID).collection("workerClaims").get());

  // Forged claimToken must fail
  await assertFails(
    strangerDb.collection("portals").doc(ADMIN_UID).collection("workerMembers").doc(OTHER_UID).set({
      memberUid: OTHER_UID,
      workerId: "W-101",
      workerDocId: "W_101",
      claimToken: "f".repeat(64),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid claim registers workerMember
  await assertSucceeds(
    workerDb.collection("portals").doc(ADMIN_UID).collection("workerMembers").doc(WORKER_UID).set({
      memberUid: WORKER_UID,
      workerId: "W-101",
      workerDocId: "W_101",
      claimToken: CLAIM_TOKEN,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Linked worker can get their OWN workerView & portal info
  await assertSucceeds(workerDb.collection("portals").doc(ADMIN_UID).collection("workerViews").doc("W_101").get());
  await assertSucceeds(workerDb.collection("portals").doc(ADMIN_UID).get());

  // Linked worker CANNOT list workerViews, CANNOT read W_102, CANNOT read Admin workers/attendance, CANNOT write workerViews
  await assertFails(workerDb.collection("portals").doc(ADMIN_UID).collection("workerViews").get());
  await assertFails(workerDb.collection("portals").doc(ADMIN_UID).collection("workerViews").doc("W_102").get());
  await assertFails(workerDb.collection("portals").doc(ADMIN_UID).collection("workers").get());
  await assertFails(workerDb.collection("portals").doc(ADMIN_UID).collection("attendance").get());
  await assertFails(
    workerDb.collection("portals").doc(ADMIN_UID).collection("workerViews").doc("W_101").update({
      dailyRate: 9999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Unlinked stranger CANNOT read W_101
  await assertFails(strangerDb.collection("portals").doc(ADMIN_UID).collection("workerViews").doc("W_101").get());
});
