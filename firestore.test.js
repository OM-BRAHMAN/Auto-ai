const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_1";
const BOB_UID = "bob_creator_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProjectPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Cyberpunk Product Launch",
    sourceType: "UPLOAD",
    sourceUriOrUrl: "content://media/picker/0/com.android.providers.media.photopicker/media/101",
    durationMs: 45000,
    sourceWidth: 1920,
    sourceHeight: 1080,
    status: "IMPORTED",
    editSummary: "",
    colorPreset: "CINEMATIC_CYAN",
    musicMood: "AMBIENT_TECH",
    removePauses: true,
    enableSubtitles: true,
    enableIntroOutro: true,
    enableAudioBoost: true,
    introTitle: "",
    outroCallToAction: "",
    export16x9Path: "",
    export9x16Path: "",
    export1x1Path: "",
    thumbnailPath: "",
    reelCoverPath: "",
    ytTitle: "",
    ytDescription: "",
    ytTags: ["AI", "VideoEditing"],
    ytHashtags: ["#OMVideoManager"],
    ytChapters: "",
    ytPinnedComment: "",
    igCaption: "",
    igHashtags: ["#Reels"],
    igShortDesc: "",
    igCoverText: "",
    igEngagementCaption: "",
    subtitlesJson: "[]",
    trimSegmentsJson: "[]",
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .set(validProjectPayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("schedules").get());
});

test("Owner can create, list, partially update, and delete VideoProject matching Kotlin schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projectRef = aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1");

  await assertSucceeds(projectRef.set(validProjectPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("projects").get());

  await assertSucceeds(
    projectRef.update({
      status: "EDITED",
      editSummary: "Removed 3 pauses, synced subtitles, applied Cinematic Cyan grade.",
      ytTitle: "How AI Video Editing Works in 2026",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    projectRef.update({
      isAdminOverride: true,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    projectRef.update({
      createdAt: new Date(Date.now() - 300),
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Reject @DocumentId `id` field in body
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_2")
      .set(validProjectPayload(ALICE_UID, { id: "proj_2" }))
  );

  await assertSucceeds(projectRef.delete());
});

test("Cross-user isolation blocks Bob from reading or modifying Alice projects and schedules", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("alice_proj")
      .set(validProjectPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("alice_proj").get());
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("alice_proj")
      .update({ title: "Hijacked", updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("alice_proj")
      .delete()
  );
});

test("Schedule creation requires existing parent VideoProject and valid approval fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1500);

  // Fails when referenced projectId does not exist
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("schedules").doc("sched_missing").set({
      userId: ALICE_UID,
      projectId: "non_existent",
      projectTitle: "Missing Project",
      platform: "YOUTUBE",
      privacyStatus: "PUBLIC",
      scheduledForEpochMs: Date.now() + 3600000,
      publishStatus: "SCHEDULED",
      remoteMediaId: "",
      remoteUrl: "",
      statusDetail: "Waiting for approval",
      approvedByCreator: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Create parent project first
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_real").set(validProjectPayload(ALICE_UID))
  );

  // Succeeds once parent project exists
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("schedules").doc("sched_1").set({
      userId: ALICE_UID,
      projectId: "proj_real",
      projectTitle: "Cyberpunk Product Launch",
      platform: "YOUTUBE",
      privacyStatus: "PUBLIC",
      scheduledForEpochMs: Date.now() + 3600000,
      publishStatus: "APPROVED",
      remoteMediaId: "",
      remoteUrl: "",
      statusDetail: "Approved by creator",
      approvedByCreator: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject future timestamp spoofing
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("yt_main").set({
      userId: ALICE_UID,
      platform: "YOUTUBE",
      handle: "@ombrahman",
      accountType: "YOUTUBE_CHANNEL",
      connectionState: "CONNECTED",
      capabilityNote: "OAuth active",
      subscribersOrFollowers: 1200,
      totalViews: 45000,
      createdAt: new Date(Date.now() + 120000),
      updatedAt: new Date(Date.now() + 120000),
    })
  );

  // Valid account and preferences succeed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("yt_main").set({
      userId: ALICE_UID,
      platform: "YOUTUBE",
      handle: "@ombrahman",
      accountType: "YOUTUBE_CHANNEL",
      connectionState: "CONNECTED",
      capabilityNote: "OAuth active",
      subscribersOrFollowers: 1200,
      totalViews: 45000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").set({
      userId: ALICE_UID,
      defaultExportResolution: "1080P",
      defaultMusicMood: "AMBIENT_TECH",
      autoGenerateSubtitles: true,
      autoGenerateThumbnails: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});
