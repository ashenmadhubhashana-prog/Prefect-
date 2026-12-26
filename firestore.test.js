const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "guild_admin_1";
const OTHER_UID = "other_user_2";
const SUPER_EMAIL = "ashenmadhubhashana@gmail.com";
const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write guilds", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("guilds").get());
  await assertFails(unauth.collection("system_config").doc("global").get());
});

test("Cross-guild isolation and append-only audit logs", async () => {
  const now = new Date(Date.now() - 1000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("guilds").doc("guild_a").set({
      nameEn: "Royal Prefects",
      nameSi: "රාජකීය ශිෂ්‍ය නායක සංසදය",
      registrationNumber: "SCH-001",
      adminUid: ADMIN_UID,
      adminEmail: "admin@school.lk",
      joinCode: "JOIN-ABC123",
      status: "APPROVED",
      morningCutoffHour: 7,
      morningCutoffMinute: 30,
      approvalMode: "ADMIN_ONLY",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(ADMIN_UID).collection("memberships").doc("guild_a").set({
      guildId: "guild_a",
      guildNameEn: "Royal Prefects",
      guildNameSi: "රාජකීය ශිෂ්‍ය නායක සංසදය",
      role: "GUILD_ADMIN",
      status: "ACTIVE",
      updatedAt: now,
    });
  });

  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  await assertFails(otherDb.collection("guilds").doc("guild_a").collection("members").get());
  await assertFails(otherDb.collection("guilds").doc("guild_a").collection("safeguarding").get());

  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  await assertSucceeds(
    adminDb.collection("guilds").doc("guild_a").collection("audit_logs").doc("log_1").set({
      actorUid: ADMIN_UID,
      actorEmail: "admin@school.lk",
      action: "CREATE_MEMBER",
      entityType: "MEMBER",
      entityId: "m1",
      summary: "Added prefect",
      createdAt: now,
    })
  );
  await assertFails(
    adminDb.collection("guilds").doc("guild_a").collection("audit_logs").doc("log_1").update({
      summary: "Tampered",
    })
  );
  await assertFails(
    adminDb.collection("guilds").doc("guild_a").collection("audit_logs").doc("log_1").delete()
  );
});

test("Super Admin respects MAX_GUILDS=30 check", async () => {
  const now = new Date(Date.now() - 1000);
  const superDb = testEnv
    .authenticatedContext("super_1", { email: SUPER_EMAIL, email_verified: true })
    .firestore();

  await assertSucceeds(
    superDb.collection("system_config").doc("global").set({
      maxGuilds: 30,
      activeGuildCount: 30,
      updatedAt: now,
    })
  );
  await assertFails(
    superDb.collection("system_config").doc("global").update({
      activeGuildCount: 31,
      updatedAt: now,
    })
  );
});

test("Non-verified super admin email spoof is rejected", async () => {
  const now = new Date(Date.now() - 1000);
  const spoofDb = testEnv
    .authenticatedContext("spoof_1", { email: SUPER_EMAIL, email_verified: false })
    .firestore();
  await assertFails(
    spoofDb.collection("system_config").doc("global").set({
      maxGuilds: 30,
      activeGuildCount: 1,
      updatedAt: now,
    })
  );
});
