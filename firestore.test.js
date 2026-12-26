const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_wildtoon_123";
const BOB_UID = "bob_wildtoon_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProjectPayload(uid, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId: uid,
    title: "Jungle Treasure Hunt",
    synopsis: "A baby elephant and clever monkey discover a glowing box.",
    prompt: "A cute baby elephant and monkey in a green forest.",
    originalScript: "",
    mode: "PROMPT",
    style: "3D Cartoon",
    aspectRatio: "16:9",
    resolution: "HD",
    targetDurationSec: 60,
    language: "English",
    voiceStyle: "Playful Storyteller",
    musicMood: "Sunny Adventure",
    environmentSound: "Birds & River",
    status: "STORYBOARD_READY",
    characterNames: ["Elephant", "Monkey"],
    backgroundCategory: "NATURAL",
    backgroundName: "Green Forest",
    timeOfDay: "Day",
    weather: "Sunny",
    subtitlesEnabled: true,
    sampleArtworkKey: "img_sample_forest",
    scenes: [
      {
        sceneNumber: 1,
        title: "By the River",
        characters: ["Elephant", "Monkey"],
        background: "Green Forest",
        action: "Both friends splash happily near mossy stones.",
        dialogue: "Look! Something shiny is glowing behind the fern!",
        speaker: "Monkey",
        cameraAngle: "Wide Shot",
        expression: "Excited",
        soundEffect: "River splash",
        durationSec: 12,
        timeOfDay: "Day",
        weather: "Sunny",
        imageKey: "",
      },
    ],
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validCharacterPayload(uid, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId: uid,
    name: "Milo",
    species: "Fox",
    colorHex: "#F07124",
    outfit: "Explorer vest",
    accessory: "Leaf scarf",
    personality: "Curious and cheerful",
    voiceGender: "MALE",
    voiceStyle: "Energetic Kid",
    voicePitch: 1.25,
    appearancePrompt: "Cute 3D cartoon fox wearing explorer vest and leaf scarf",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validBackgroundPayload(uid, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId: uid,
    name: "Crystal Waterfall",
    category: "NATURAL",
    description: "Sunlit emerald waterfall with mossy stepping stones.",
    timeOfDay: "Sunrise",
    weather: "Clear",
    accentColorHex: "#1B7F5C",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validExportPayload(uid, overrides = {}) {
  return {
    userId: uid,
    projectId: "proj_1",
    projectTitle: "Jungle Treasure Hunt",
    formatLabel: "Storyboard JSON",
    aspectRatio: "16:9",
    resolution: "HD",
    durationSec: 60,
    sceneCount: 1,
    exportType: "STORYBOARD_JSON",
    createdAt: new Date(Date.now() - 2000),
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

test("Unauthenticated users are denied all access", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("projects").doc("p1").set(validProjectPayload(ALICE_UID))
  );
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("characters").doc("c1").set(validCharacterPayload(ALICE_UID))
  );
});

test("User profile CRUD respects ownership and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      preferredLanguage: "English",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "Kannada",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  // Ghost field denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Future timestamp denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Projects: owner CRUD, list, partial update, and security guards", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceProjects = aliceDb.collection("users").doc(ALICE_UID).collection("projects");

  // Empty list allowed for owner
  await assertSucceeds(aliceProjects.get());
  // Bob cannot list Alice's projects
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").get());

  // Valid create
  await assertSucceeds(aliceProjects.doc("proj_1").set(validProjectPayload(ALICE_UID)));

  // Reject @DocumentId `id` field inside document body
  await assertFails(
    aliceProjects.doc("proj_2").set(validProjectPayload(ALICE_UID, { id: "proj_2" }))
  );

  // Partial update preserves immutable fields
  await assertSucceeds(
    aliceProjects.doc("proj_1").update({
      title: "Jungle Treasure Hunt Ep 2",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceProjects.doc("proj_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid aspect ratio
  await assertFails(
    aliceProjects.doc("proj_1").update({
      aspectRatio: "4:5",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/update/delete denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").delete()
  );

  // Owner delete succeeds
  await assertSucceeds(aliceProjects.doc("proj_1").delete());
});

test("Characters, Backgrounds, and Exports enforce strict ownership & schemas", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const chars = aliceDb.collection("users").doc(ALICE_UID).collection("characters");
  await assertSucceeds(chars.doc("char_1").set(validCharacterPayload(ALICE_UID)));
  await assertSucceeds(chars.get());
  await assertFails(chars.doc("char_bad").set(validCharacterPayload(ALICE_UID, { voicePitch: 9.0 })));

  const bgs = aliceDb.collection("users").doc(ALICE_UID).collection("backgrounds");
  await assertSucceeds(bgs.doc("bg_1").set(validBackgroundPayload(ALICE_UID)));
  await assertSucceeds(bgs.get());
  await assertFails(bgs.doc("bg_bad").set(validBackgroundPayload(ALICE_UID, { category: "SPACE" })));

  const exportsCol = aliceDb.collection("users").doc(ALICE_UID).collection("exports");
  await assertSucceeds(exportsCol.doc("exp_1").set(validExportPayload(ALICE_UID)));
  // Export history is append-only (no update)
  await assertFails(exportsCol.doc("exp_1").update({ formatLabel: "Tampered" }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("exports").doc("exp_1").get());
  await assertSucceeds(exportsCol.doc("exp_1").delete());
});
