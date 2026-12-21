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
const TODAY = "2026-12-20";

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

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "CyberCapy",
    avatarId: "capy",
    equippedSkinId: "neon_lime",
    highScore: 0,
    bestDailyScore: 0,
    totalRuns: 0,
    totalPipes: 0,
    bestCombo: 0,
    dailyStreak: 0,
    arRunsCount: 0,
    streamRunsCount: 0,
    unlockedSkins: ["neon_lime", "cyber_cyan"],
    unlockedAchievements: [],
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("leaderboard_alltime").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("leaderboard_daily").where("visibility", "==", "public").where("challengeDate", "==", TODAY).get());
});

test("User profile: owner create/update/read succeeds; cross-user and list fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      highScore: 24,
      totalRuns: 3,
      totalPipes: 40,
      lastDailyDate: TODAY,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ highScore: 999, updatedAt: new Date(Date.now() - 500) }));

  // List blocked on /users
  await assertFails(aliceDb.collection("users").get());

  // Shadow field & immutable createdAt blocked
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({ isAdmin: true, updatedAt: new Date(Date.now() - 500) }));
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({ createdAt: new Date(Date.now() - 500), updatedAt: new Date(Date.now() - 500) }));
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({ updatedAt: new Date(Date.now() + 60000) }));
});

test("All-time leaderboard: public query works, score regression & cross-user overwrite fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("leaderboard_alltime").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      avatarId: "cat",
      skinId: "neon_lime",
      score: 42,
      bestCombo: 5,
      visibility: "public",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Higher score update succeeds
  await assertSucceeds(
    aliceDb.collection("leaderboard_alltime").doc(ALICE_UID).update({
      score: 68,
      bestCombo: 9,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Lower score regression rejected
  await assertFails(
    aliceDb.collection("leaderboard_alltime").doc(ALICE_UID).update({
      score: 12,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user hijack rejected
  await assertFails(
    bobDb.collection("leaderboard_alltime").doc(ALICE_UID).update({
      score: 9999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Filtered query matching Kotlin repo succeeds; unfiltered fails
  await assertSucceeds(
    bobDb.collection("leaderboard_alltime").where("visibility", "==", "public").get()
  );
  await assertFails(bobDb.collection("leaderboard_alltime").get());
});

test("Daily leaderboard: composite key enforced and filtered query works", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const validDocId = `${ALICE_UID}_${TODAY}`;

  // Wrong doc ID rejected
  await assertFails(
    aliceDb.collection("leaderboard_daily").doc("wrong_id").set({
      userId: ALICE_UID,
      displayName: "Alice",
      avatarId: "frog",
      skinId: "neon_lime",
      score: 18,
      challengeDate: TODAY,
      challengeModifier: "turbo_gravity",
      visibility: "public",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("leaderboard_daily").doc(validDocId).set({
      userId: ALICE_UID,
      displayName: "Alice",
      avatarId: "frog",
      skinId: "neon_lime",
      score: 18,
      challengeDate: TODAY,
      challengeModifier: "turbo_gravity",
      visibility: "public",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    bobDb.collection("leaderboard_daily")
      .where("visibility", "==", "public")
      .where("challengeDate", "==", TODAY)
      .get()
  );
  await assertFails(bobDb.collection("leaderboard_daily").get());
});
