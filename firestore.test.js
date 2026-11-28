const { initializeTestEnvironment, assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

const PROJECT_ID = "demo-no-project";
const DATABASE_ID = "ai-studio-android-d5553509-fa12-4d75-9f4a-847d4e9d392f";
const ADMIN_HASH = "7206044bcb98b26d9c2f58604b0bae7f0f9722b94859c72a388c587344208935";

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      databaseId: DATABASE_ID,
      rules: fs.readFileSync("firestore.rules", "utf8"),
      host: "127.0.0.1",
      port: 8085,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

test("admin_config denies plaintext adminKey and wrong adminKeyHash, allows SHA-256 master hash", async () => {
  const clientDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(
    clientDb.collection("admin_config").doc("master_key").set({
      adminKey: "PLAINTEXT-REJECTED",
      adminKeyHash: ADMIN_HASH,
      boundDeviceId: "dev-1",
    })
  );

  await assertFails(
    clientDb.collection("admin_config").doc("master_key").set({
      adminKeyHash: "0000000000000000000000000000000000000000000000000000000000000000",
      boundDeviceId: "dev-1",
    })
  );

  await assertSucceeds(
    clientDb.collection("admin_config").doc("master_key").set({
      adminKeyHash: ADMIN_HASH,
      boundDeviceId: "dev-1",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("app_control requires valid adminKeyHash and blocks unauthorized writes", async () => {
  const clientDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(
    clientDb.collection("app_control").doc("global_state").set({
      isWipedAndLocked: true,
      adminKeyHash: "badhash",
    })
  );

  await assertSucceeds(
    clientDb.collection("app_control").doc("global_state").set({
      isWipedAndLocked: true,
      wipeCommandVersion: 1,
      lockTitle: "SECURITY LOCK ACTIVE",
      lockMessage: "Locked",
      telegramUrl: "https://t.me/+ZXNN_ChW6YxlOTc1",
      telegramButtonText: "OPEN OFFICIAL TELEGRAM CHANNEL",
      adminKeyHash: ADMIN_HASH,
    })
  );
});

test("uidRequests validates 6-15 digit UID on create and restricts status updates to admin", async () => {
  const userDb = testEnv.unauthenticatedContext().firestore();
  const reqRef = userDb.collection("uidRequests").doc("REQ-12345678-1");

  await assertFails(
    userDb.collection("uidRequests").doc("REQ-BAD").set({
      requestId: "REQ-BAD",
      uid: "12",
      deviceId: "dev-1",
      status: "PENDING",
    })
  );

  await assertSucceeds(
    reqRef.set({
      requestId: "REQ-12345678-1",
      uid: "12345678",
      deviceId: "dev-1",
      status: "PENDING",
      createdAtMillis: Date.now(),
      updatedAtMillis: Date.now(),
    })
  );

  // Regular user cannot update status to COMPLETED without adminKeyHash
  await assertFails(
    reqRef.set({
      status: "COMPLETED",
      updatedAtMillis: Date.now(),
    }, { merge: true })
  );

  // Admin with valid adminKeyHash can update status
  await assertSucceeds(
    reqRef.set({
      status: "COMPLETED",
      updatedAtMillis: Date.now(),
      adminKeyHash: ADMIN_HASH,
    }, { merge: true })
  );
});

test("securityLogs allows create and read, denies update and delete", async () => {
  const clientDb = testEnv.unauthenticatedContext().firestore();
  const logRef = clientDb.collection("securityLogs").doc("log-1");

  await assertSucceeds(
    logRef.set({
      logId: "log-1",
      eventType: "SECURITY_LOCK_15H_EXPIRED",
      severity: "CRITICAL",
      deviceId: "dev-1",
      summary: "15-hour timer expired",
      timestampMillis: Date.now(),
    })
  );

  await assertFails(logRef.update({ severity: "INFO" }));
  await assertFails(logRef.delete());
});

test("device_presence heartbeats succeed without PERMISSION_DENIED", async () => {
  const clientDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(
    clientDb.collection("device_presence").doc("apex-dev-0079eab6-a38d-4e73-a540-e1621e444091").set({
      deviceId: "apex-dev-0079eab6-a38d-4e73-a540-e1621e444091",
      deviceName: "Pixel",
      androidVersion: "Android 14",
      isOnline: true,
    }, { merge: true })
  );
});
