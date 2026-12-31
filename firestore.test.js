const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_gh_01";
const BOB_UID = "bob_gh_02";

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

function validTransactionPayload(uid, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId: uid,
    entryKind: "PRINCIPAL",
    type: "DEBIT",
    status: "CONFIRMED",
    source: "SMS_LIVE",
    provider: "MTN_MOMO",
    amountPesewas: 5000,
    balanceAfterPesewas: 15228,
    currency: "GHS",
    counterparty: "Melcom Osu",
    category: "Groceries",
    reference: "Groceries",
    smsSender: "MobileMoney",
    sanitizedExcerpt: "Payment of GHS 50.00 to Melcom Osu",
    smsFingerprint: "abc123fingerprint",
    occurredAtMillis: Date.now() - 60000,
    updatedAtMillis: Date.now() - 5000,
    deletedFlag: false,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

test("Unauthenticated user cannot read or write any user subcollection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection(`users/${ALICE_UID}/transactions`).get());
  await assertFails(
    unauth.doc(`users/${ALICE_UID}/transactions/tx_1`).set(validTransactionPayload(ALICE_UID))
  );
  await assertFails(unauth.collection(`users/${ALICE_UID}/budgets`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/parserRules`).get());
  await assertFails(unauth.doc(`users/${ALICE_UID}/settings/preferences`).get());
});

test("Owner can create, list, update, and delete transactions with valid schema", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = alice.doc(`users/${ALICE_UID}/transactions/tx-001`);

  await assertSucceeds(docRef.set(validTransactionPayload(ALICE_UID)));
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/transactions`).get());
  await assertSucceeds(
    docRef.update({
      category: "Dining",
      note: "Lunch with team",
      updatedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field on create
  await assertFails(
    alice.doc(`users/${ALICE_UID}/transactions/tx-ghost`).set(
      validTransactionPayload(ALICE_UID, { id: "tx-ghost", adminOverride: true })
    )
  );

  // Reject future timestamp
  await assertFails(
    alice.doc(`users/${ALICE_UID}/transactions/tx-future`).set(
      validTransactionPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  // Reject immutable createdAt mutation
  await assertFails(
    docRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject invalid currency or negative amount
  await assertFails(
    alice.doc(`users/${ALICE_UID}/transactions/tx-bad-curr`).set(
      validTransactionPayload(ALICE_UID, { currency: "USD" })
    )
  );
  await assertFails(
    alice.doc(`users/${ALICE_UID}/transactions/tx-neg`).set(
      validTransactionPayload(ALICE_UID, { amountPesewas: -100 })
    )
  );

  await assertSucceeds(docRef.delete());
});

test("Cross-user access is strictly blocked", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/transactions/tx-alice`).set(validTransactionPayload(ALICE_UID))
  );

  await assertFails(bob.doc(`users/${ALICE_UID}/transactions/tx-alice`).get());
  await assertFails(bob.collection(`users/${ALICE_UID}/transactions`).get());
  await assertFails(
    bob.doc(`users/${ALICE_UID}/transactions/tx-alice`).update({
      note: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bob.doc(`users/${ALICE_UID}/transactions/tx-spoof`).set(validTransactionPayload(ALICE_UID))
  );
});

test("Budgets, ParserRules, and Settings follow exact ownership and schema checks", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 3000);

  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/budgets/budget-groceries-2026-12`).set({
      userId: ALICE_UID,
      category: "Groceries",
      monthKey: "2026-12",
      limitPesewas: 150000,
      alertThresholdPercent: 80,
      updatedAtMillis: Date.now() - 3000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    alice.doc(`users/${ALICE_UID}/budgets/budget-bad-month`).set({
      userId: ALICE_UID,
      category: "Groceries",
      monthKey: "Dec-2026",
      limitPesewas: 150000,
      alertThresholdPercent: 80,
      updatedAtMillis: Date.now() - 3000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/parserRules/rule-mtn-1`).set({
      userId: ALICE_UID,
      provider: "MTN_MOMO",
      senderAliases: ["MobileMoney", "MTN MoMo"],
      patternName: "MTN Cash In",
      regexPattern: "Cash In received for GHS ([\\d,.]+)",
      direction: "CREDIT",
      sampleSms: "Cash In received for GHS 200.00",
      enabled: true,
      builtIn: true,
      priority: 10,
      updatedAtMillis: Date.now() - 3000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/settings/preferences`).set({
      userId: ALICE_UID,
      ownPhoneNumbers: ["233241234567"],
      ownAccountSuffixes: ["110"],
      ownNameAliases: ["Kwame Mensah"],
      otpKeywords: ["OTP", "PIN", "code", "verification"],
      updatedAtMillis: Date.now() - 3000,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
