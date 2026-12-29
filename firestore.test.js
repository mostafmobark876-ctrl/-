const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_trader_1";
const BOB_UID = "bob_trader_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "أحمد المتداول",
    cashBalance: 10000.0,
    initialBalance: 10000.0,
    maxRiskPerTradePct: 1.5,
    maxDailyLossPct: 5.0,
    defaultRiskRewardRatio: 2.0,
    atrStopMultiplier: 1.5,
    riskProfile: "BALANCED",
    watchlistIds: ["bitcoin", "ethereum", "solana"],
    createdAt: now,
    updatedAt: now,
  };
}

function validOpenPosition() {
  const now = new Date(Date.now() - 2000);
  return {
    symbol: "BTC",
    assetId: "bitcoin",
    assetName: "Bitcoin",
    side: "LONG",
    status: "OPEN",
    entryPrice: 95000.0,
    quantity: 0.05,
    notionalValue: 4750.0,
    stopLossPrice: 92000.0,
    takeProfitPrice: 101000.0,
    riskAmountUsd: 150.0,
    riskPctOfEquity: 1.5,
    riskRewardRatio: 2.0,
    volatilityPct: 3.1,
    atrValue: 2000.0,
    notes: "Volatility ATR entry",
    createdAt: now,
    updatedAt: now,
  };
}

function validAiSignal() {
  return {
    assetId: "bitcoin",
    symbol: "BTC",
    action: "BUY",
    confidence: 78,
    summary: "زخم صاعد مع تراجع في التقلبات قصيرة المدى.",
    suggestedEntry: 95000.0,
    suggestedStopLoss: 92150.0,
    suggestedTakeProfit: 100700.0,
    volatilityLevel: "MEDIUM",
    riskNote: "التزم بنسبة مخاطرة لا تتجاوز 1.5% من المحفظة.",
    createdAt: new Date(Date.now() - 2000),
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write profiles, positions, or signals", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("positions").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("ai_signals").get()
  );
});

test("Owner can create and update risk profile, while invalid bounds and shadow fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      maxRiskPerTradePct: 2.0,
      defaultRiskRewardRatio: 2.5,
      riskProfile: "AGGRESSIVE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Risk percentage above 10% rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      maxRiskPerTradePct: 25.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Shadow/unknown field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable initialBalance mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      initialBalance: 999999.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      maxRiskPerTradePct: 1.0,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user access to profile, positions, and signals is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validProfile(BOB_UID));
    await db.collection("users").doc(BOB_UID).collection("positions").doc("pos_1").set(validOpenPosition());
    await db.collection("users").doc(BOB_UID).collection("ai_signals").doc("sig_1").set(validAiSignal());
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("positions").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("positions").doc("pos_1").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("ai_signals").get());
});

test("Owner can list empty subcollections, open/adjust/close position, and closed positions are locked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const positionsCol = aliceDb.collection("users").doc(ALICE_UID).collection("positions");

  // Empty subcollection list succeeds
  await assertSucceeds(positionsCol.get());

  // Open valid position
  await assertSucceeds(positionsCol.doc("pos_1").set(validOpenPosition()));

  // DocumentId `id` field forbidden
  await assertFails(
    positionsCol.doc("pos_bad").set({ ...validOpenPosition(), id: "pos_bad" })
  );

  // Adjust SL/TP on open trade succeeds
  await assertSucceeds(
    positionsCol.doc("pos_1").update({
      stopLossPrice: 93000.0,
      takeProfitPrice: 102000.0,
      riskAmountUsd: 100.0,
      riskPctOfEquity: 1.0,
      riskRewardRatio: 3.5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Close position succeeds
  const closedTime = new Date(Date.now() - 500);
  await assertSucceeds(
    positionsCol.doc("pos_1").update({
      status: "CLOSED_TP",
      exitPrice: 101000.0,
      realizedPnl: 300.0,
      closedAt: closedTime,
      updatedAt: closedTime,
    })
  );

  // Closed position is terminally locked against further updates
  await assertFails(
    positionsCol.doc("pos_1").update({
      notes: "Tampering after close",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("AI signal creation succeeds and updates are denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const signalsCol = aliceDb.collection("users").doc(ALICE_UID).collection("ai_signals");

  await assertSucceeds(signalsCol.get());
  await assertSucceeds(signalsCol.doc("sig_1").set(validAiSignal()));
  await assertFails(
    signalsCol.doc("sig_1").update({ confidence: 99 })
  );
  await assertFails(
    signalsCol.doc("sig_bad").set({ ...validAiSignal(), confidence: 150 })
  );
});
