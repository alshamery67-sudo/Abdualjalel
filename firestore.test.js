const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_123";
const BOB_UID = "bob_other_456";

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

test("Unauthenticated user cannot read or write clients or transactions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("clients").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("clients")
      .doc("client_1")
      .set({
        userId: ALICE_UID,
        name: "محمد علي",
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
  );
});

test("Authenticated owner can create, list, rename, and delete a client", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const clientRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("clients")
    .doc("client_1");

  await assertSucceeds(
    clientRef.set({
      userId: ALICE_UID,
      name: "أحمد صالح",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("clients").get()
  );

  await assertSucceeds(
    clientRef.update({
      name: "أحمد صالح اليماني",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    clientRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("clients")
      .doc("client_2")
      .set({
        id: "client_2",
        userId: ALICE_UID,
        name: "خالد",
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(clientRef.delete());
});

test("Authenticated owner can batch-create client + transaction and update/delete transaction", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const clientRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("clients")
    .doc("client_1");
  const txRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("transactions")
    .doc("tx_1");

  const batch = aliceDb.batch();
  batch.set(clientRef, {
    userId: ALICE_UID,
    name: "سالم محمد",
    createdAt: created,
    updatedAt: created,
  });
  batch.set(txRef, {
    userId: ALICE_UID,
    clientId: "client_1",
    type: "debt",
    amount: 1500,
    displayDate: "الخميس 2026/12/3",
    source: "manual",
    createdAt: created,
    updatedAt: created,
  });
  await assertSucceeds(batch.commit());

  // List transactions
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );

  // Update transaction amount and note
  await assertSucceeds(
    txRef.update({
      type: "payment",
      amount: 500,
      note: "دفعة جزئية",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject orphaned transaction (missing client)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_orphan")
      .set({
        userId: ALICE_UID,
        clientId: "nonexistent_client",
        type: "debt",
        amount: 200,
        displayDate: "الخميس 2026/12/3",
        source: "manual",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject negative or zero amount
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_bad_amount")
      .set({
        userId: ALICE_UID,
        clientId: "client_1",
        type: "debt",
        amount: 0,
        displayDate: "الخميس 2026/12/3",
        source: "manual",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject invalid transaction type
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_bad_type")
      .set({
        userId: ALICE_UID,
        clientId: "client_1",
        type: "refund",
        amount: 100,
        displayDate: "الخميس 2026/12/3",
        source: "manual",
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(txRef.delete());
});

test("Cross-user access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("clients")
      .doc("bob_client")
      .set({
        userId: BOB_UID,
        name: "عميل بوب",
        createdAt: new Date(Date.now() - 10000),
        updatedAt: new Date(Date.now() - 10000),
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("clients").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("clients").doc("bob_client").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("clients")
      .doc("bob_client")
      .update({ name: "اختراق", updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("clients").doc("bob_client").delete()
  );
});
