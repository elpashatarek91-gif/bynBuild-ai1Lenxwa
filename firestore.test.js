const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_001";
const BOB_UID = "bob_user_002";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validLinkPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "قناة Lenxwa الرسمية",
    platform: "TELEGRAM_CHANNEL",
    url: "https://t.me/lenxwa_official",
    handleOrTarget: "lenxwa_official",
    note: "قناة التحديثات",
    pinned: false,
    clickCount: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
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

test("Unauthenticated user cannot list, read, create, or delete links", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("links").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("links").doc("link_1").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("links").doc("link_1").set(validLinkPayload(ALICE_UID))
  );
});

test("Owner can create, list, edit, toggle pin, increment clickCount, and delete valid links", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const linksRef = aliceDb.collection("users").doc(ALICE_UID).collection("links");
  const docRef = linksRef.doc("link_tg_1");

  // Empty list query succeeds
  await assertSucceeds(linksRef.get());

  // Create Telegram channel link
  await assertSucceeds(docRef.set(validLinkPayload(ALICE_UID)));

  // List populated collection succeeds
  await assertSucceeds(linksRef.get());

  // Action 1: Edit metadata & URL
  await assertSucceeds(
    docRef.update({
      title: "جروب واتساب للدعم",
      platform: "WHATSAPP_GROUP",
      url: "https://chat.whatsapp.com/AbCdEfGhIjKlMnOpQrStUv",
      handleOrTarget: "AbCdEfGhIjKlMnOpQrStUv",
      note: "",
      pinned: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Action 2: Toggle pin only
  await assertSucceeds(
    docRef.update({
      pinned: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Action 3: Increment clickCount by +1
  await assertSucceeds(
    docRef.update({
      clickCount: 1,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Delete succeeds
  await assertSucceeds(docRef.delete());
});

test("Cross-user isolation: Alice cannot read, list, create, update, or delete Bob's links", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("links")
      .doc("bob_link_1")
      .set(validLinkPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobLinks = aliceDb.collection("users").doc(BOB_UID).collection("links");

  await assertFails(bobLinks.get());
  await assertFails(bobLinks.doc("bob_link_1").get());
  await assertFails(bobLinks.doc("bob_link_2").set(validLinkPayload(ALICE_UID)));
  await assertFails(bobLinks.doc("bob_link_1").update({ pinned: true, updatedAt: new Date(Date.now() - 500) }));
  await assertFails(bobLinks.doc("bob_link_1").delete());
});

test("Security bounds reject dangerous URL schemes, ghost fields, future timestamps, and immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const linksRef = aliceDb.collection("users").doc(ALICE_UID).collection("links");

  // Reject javascript: XSS scheme
  await assertFails(
    linksRef.doc("xss_1").set(validLinkPayload(ALICE_UID, { url: "javascript:alert(1)" }))
  );

  // Reject insecure http:// scheme
  await assertFails(
    linksRef.doc("http_1").set(validLinkPayload(ALICE_UID, { url: "http://example.com" }))
  );

  // Reject userinfo @ spoofing in authority
  await assertFails(
    linksRef.doc("spoof_at").set(validLinkPayload(ALICE_UID, { platform: "CUSTOM_HTTPS", url: "https://t.me@evil.com/login" }))
  );

  // Reject localhost / loopback IP / backslash confusion
  await assertFails(
    linksRef.doc("ssrf_local").set(validLinkPayload(ALICE_UID, { platform: "CUSTOM_HTTPS", url: "https://localhost/admin" }))
  );
  await assertFails(
    linksRef.doc("ssrf_ip").set(validLinkPayload(ALICE_UID, { platform: "CUSTOM_HTTPS", url: "https://127.0.0.1/secret" }))
  );
  await assertFails(
    linksRef.doc("backslash_url").set(validLinkPayload(ALICE_UID, { platform: "CUSTOM_HTTPS", url: "https://example.com\\evil.com" }))
  );

  // Allow legitimate @ in TikTok/YouTube paths and query strings
  await assertSucceeds(
    linksRef.doc("tiktok_at").set(validLinkPayload(ALICE_UID, {
      platform: "TIKTOK",
      url: "https://www.tiktok.com/@lenxwa",
      handleOrTarget: "lenxwa"
    }))
  );
  await assertSucceeds(
    linksRef.doc("query_direct").set(validLinkPayload(ALICE_UID, {
      platform: "CUSTOM_HTTPS",
      url: "https://example.com?utm_source=lenxwa",
      handleOrTarget: "example.com"
    }))
  );

  // Reject @DocumentId id field inside document body
  await assertFails(
    linksRef.doc("ghost_id").set(validLinkPayload(ALICE_UID, { id: "ghost_id" }))
  );

  // Reject unknown platform
  await assertFails(
    linksRef.doc("bad_platform").set(validLinkPayload(ALICE_UID, { platform: "UNKNOWN_APP" }))
  );

  // Reject future timestamp
  await assertFails(
    linksRef.doc("future_ts").set(validLinkPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Reject non-zero initial clickCount
  await assertFails(
    linksRef.doc("bad_count").set(validLinkPayload(ALICE_UID, { clickCount: 99 }))
  );

  // Create valid doc, then test immutable createdAt & arbitrary clickCount jump
  await assertSucceeds(linksRef.doc("valid_1").set(validLinkPayload(ALICE_UID)));
  await assertFails(
    linksRef.doc("valid_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    linksRef.doc("valid_1").update({
      clickCount: 5,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    linksRef.doc("valid_1").update({
      ghostField: "hacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
