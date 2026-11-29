const { readFileSync } = require("node:fs");
const { describe, it, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DB_ID = "ai-studio-android-yume2-dbb69fb2-07bc-4aea-b6ff-aaef577ae9e3";
const [EMULATOR_HOST, EMULATOR_PORT_STR] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const EMULATOR_PORT = parseInt(EMULATOR_PORT_STR, 10);

let testEnv;

function pastServerTime() {
  return new Date(Date.now() - 1000);
}

function futureTamperedTime() {
  return new Date(Date.now() + 60_000);
}

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      databaseId: DB_ID,
      rules: readFileSync("firestore.rules", "utf8"),
      host: EMULATOR_HOST,
      port: EMULATOR_PORT
    }
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

describe("YumeChat User Cloud Backup Security Rules", () => {
  it("allows owner to write, read, query, and delete AI profiles, conversations, messages, macros, calendar, diaries, notebook, virtual home, and config", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
    const bobDb = testEnv.authenticatedContext("bob").firestore(DB_ID);
    const anonDb = testEnv.unauthenticatedContext().firestore(DB_ID);
    const ts = pastServerTime();
    const now = Date.now();

    // 1. preferences/config (mirrors CloudBackupManager.syncConfigAndPublicProfile)
    await assertSucceeds(
      aliceDb.collection("users").doc("alice").collection("preferences").doc("config").set({
        userName: "Alice",
        userUsername: "alice_chan",
        userAvatarPath: "/data/user/0/com.yumechat.beta/files/avatars/u.jpg",
        userBannerPath: "",
        userAboutForAi: "Amante de novelas visuales y rol.",
        email: "alice@example.com",
        displayName: "Alice",
        username: "alice_chan",
        photoUrl: "data:image/jpeg;base64,/9j/4AAQ",
        userFullBodyDataUri: "",
        userSpriteDataUri: "data:image/png;base64,iVBORw0K",
        userSpriteDnaJson: "{\"hair\":\"pink\"}",
        virtualHomeStyleId: "chibi_cozy",
        provider: "GEMINI",
        model: "gemini-3.1-flash-lite-preview",
        customBaseUrl: "https://api.openai.com/v1",
        themeMode: "DARK",
        themePalette: "PASTEL_PINK",
        bubbleShapeStyle: "CLASSIC",
        chatBackgroundStyle: "CLEAN",
        chatWallpaperDataUri: "",
        chatWallpaperOpacity: 0.85,
        chatWallpaperDim: 0.2,
        chatWallpaperBlurDp: 0.0,
        chatWallpaperScaleMode: "COVER",
        chatBubbleOpacity: 1.0,
        chatTextScale: 1.0,
        macroOnboardingShown: true,
        betaWelcomeShown: true,
        appTutorialShown: true,
        chatReminderEnabled: true,
        chatReminderIntervalHours: 6,
        offlineChatStorageMode: "INTEGRATE_BASE",
        appLanguage: "SPANISH",
        deletedBuiltInPersonaIds: ["mentora"],
        customMacroCategories: ["Estudio", "Romance"],
        unlockedAchievements: ["100", "200", "300"],
        updatedAt: now,
        cloudUpdatedAt: ts
      })
    );
    await assertSucceeds(aliceDb.collection("users").doc("alice").collection("preferences").doc("config").get());

    // Config cannot be written to any docId other than 'config'
    await assertFails(
      aliceDb.collection("users").doc("alice").collection("preferences").doc("other_doc").set({
        userName: "Alice",
        updatedAt: now,
        cloudUpdatedAt: ts
      })
    );

    // 2. AI Profile (mirrors CloudBackupManager step 2)
    await assertSucceeds(
      aliceDb.collection("users").doc("alice").collection("ai_profiles").doc("nexo").set({
        id: "nexo",
        name: "Yume",
        nickname: "Yumecita",
        tagline: "Compañera de roleplay",
        appearance: "Cabello rosa",
        personality: "Cálida",
        behaviorInstructions: "Natural",
        responseStyle: "BALANCED",
        avatarType: "ORB",
        avatarDataUri: "",
        openingPrompt: "¡Hola!",
        voiceMode: "BANK",
        voicePresetId: "sweet_soft",
        voicePrompt: "",
        relationshipStage: "friends",
        affection: 85,
        disgust: 2,
        relationshipProgress: 120,
        botUserPerception: "Confía plenamente en ti.",
        isBuiltIn: true,
        updatedAt: now,
        cloudUpdatedAt: ts
      })
    );
    const profilesSnap = await assertSucceeds(aliceDb.collection("users").doc("alice").collection("ai_profiles").get());
    assert.equal(profilesSnap.size, 1);

    // 3. Conversation + Message (mirrors CloudBackupManager step 3)
    const convId = "conv_1700000000_1";
    await assertSucceeds(
      aliceDb.collection("users").doc("alice").collection("conversations").doc(convId).set({
        localId: 1,
        title: "Yume",
        personaId: "nexo",
        personaName: "Yume",
        personaTagline: "Compañera",
        lastMessagePreview: "Hola",
        updatedAt: now,
        createdAt: 1700000000,
        isGroup: false,
        participantIds: "",
        isOfflineOnly: false,
        isVisualNovel: false,
        cloudUpdatedAt: ts
      })
    );
    await assertSucceeds(
      aliceDb.collection("users").doc("alice").collection("conversations").doc(convId)
        .collection("messages").doc("msg_1700000001_1").set({
          localId: 1,
          conversationLocalId: 1,
          role: "user",
          content: "Hola Yume, ¿cómo estás?",
          timestamp: 1700000001,
          modelUsed: "",
          isEdited: false,
          senderPersonaId: "",
          statAffectionDelta: 4,
          statDisgustDelta: 0,
          statProgressDelta: 3,
          hasStatDelta: true,
          imageDataUri: "",
          audioDataUri: "data:audio/mp4;base64,AAAA",
          audioDurationMs: 3200,
          audioWaveform: "12,35,64,80,42",
          choicesJson: "[]",
          sceneMood: "",
          sceneLocation: "",
          cloudUpdatedAt: ts
        })
    );
    const msgsSnap = await assertSucceeds(
      aliceDb.collection("users").doc("alice").collection("conversations").doc(convId).collection("messages").get()
    );
    assert.equal(msgsSnap.size, 1);

    // 4. AI Macro (mirrors CloudBackupManager step 4)
    await assertSucceeds(
      aliceDb.collection("users").doc("alice").collection("ai_macros").doc("macro_1700000000_1").set({
        localId: 1,
        personaId: "nexo",
        title: "Al abrir Discord",
        triggerType: "APP_OPENED",
        targetPackage: "com.discord",
        targetAppName: "Discord",
        triggerContext: "Saluda",
        cooldownMinutes: 10,
        isEnabled: true,
        lastTriggeredAt: 0,
        createdAt: 1700000000,
        isGlobal: false,
        category: "General",
        assignedPersonaIds: "",
        allowReply: true,
        maxReplyTurns: 2,
        cloudUpdatedAt: ts
      })
    );

    // 5. Calendar Event (mirrors CloudBackupManager step 5)
    await assertSucceeds(
      aliceDb.collection("users").doc("alice").collection("calendar_events").doc("cal_1700000000_1").set({
        localId: 1,
        personaId: "nexo",
        dateKey: "2026-11-28",
        title: "Aniversario",
        description: "Celebramos nuestro vínculo",
        authorType: "shared",
        moodTag: "Feliz",
        createdAt: 1700000000,
        cloudUpdatedAt: ts
      })
    );

    // 6. Notebook Page (mirrors CloudBackupManager step 6)
    await assertSucceeds(
      aliceDb.collection("users").doc("alice").collection("notebook_pages").doc("nb_1700000000_1").set({
        localId: 1,
        pageOrder: 0,
        title: "Bocetos",
        noteText: "Notas personales",
        coverColorId: "rose",
        paperStyle: "lined",
        strokesJson: "[]",
        stickersJson: "[]",
        updatedAt: now,
        createdAt: 1700000000,
        cloudUpdatedAt: ts
      })
    );

    // 7. AI Diary Page (mirrors CloudBackupManager step 7)
    await assertSucceeds(
      aliceDb.collection("users").doc("alice").collection("ai_diary_pages").doc("nexo__origin").set({
        localId: 1,
        personaId: "nexo",
        dateKey: "origin",
        pageNumber: 1,
        isOriginPage: true,
        title: "El día que nos conocimos",
        content: "Hoy comenzamos a hablar.",
        moodTag: "Ilusionada",
        revisionCount: 1,
        lastSyncedMsgTimestamp: now,
        createdAt: 1700000000,
        updatedAt: now,
        cloudUpdatedAt: ts
      })
    );

    // 8. Virtual Home Companion (mirrors CloudBackupManager step 8)
    await assertSucceeds(
      aliceDb.collection("users").doc("alice").collection("virtual_home_companions").doc("nexo").set({
        personaId: "nexo",
        aiFullBodyDataUri: "",
        aiSpriteDataUri: "data:image/png;base64,iVBORw0K",
        aiSpriteDnaJson: "{}",
        spriteStyleId: "chibi_cozy",
        userPosX: 0.3,
        userPosY: 0.7,
        aiPosX: 0.6,
        aiPosY: 0.6,
        hasBaby: false,
        babyName: "",
        babySpriteDataUri: "",
        babyDnaJson: "",
        babyTraitsSummary: "",
        babyArrivedAt: 0,
        totalInteractions: 3,
        updatedAt: now,
        cloudUpdatedAt: ts
      })
    );

    // Cross-user and unauthenticated access denied across user data subcollections
    await assertFails(bobDb.collection("users").doc("alice").collection("ai_profiles").get());
    await assertFails(bobDb.collection("users").doc("alice").collection("conversations").doc(convId).get());
    await assertFails(
      bobDb.collection("users").doc("alice").collection("conversations").doc(convId).collection("messages").get()
    );
    await assertFails(bobDb.collection("users").doc("alice").collection("preferences").doc("config").get());
    await assertFails(bobDb.collection("users").doc("alice").collection("ai_diary_pages").get());
    await assertFails(bobDb.collection("users").doc("alice").collection("notebook_pages").get());
    await assertFails(bobDb.collection("users").doc("alice").collection("calendar_events").get());
    await assertFails(bobDb.collection("users").doc("alice").collection("ai_macros").get());
    await assertFails(bobDb.collection("users").doc("alice").collection("virtual_home_companions").get());
    await assertFails(anonDb.collection("users").doc("alice").collection("preferences").doc("config").get());

    // Delete works for owner
    await assertSucceeds(aliceDb.collection("users").doc("alice").collection("ai_profiles").doc("nexo").delete());
    await assertSucceeds(
      aliceDb.collection("users").doc("alice").collection("conversations").doc(convId).collection("messages").doc("msg_1700000001_1").delete()
    );
    await assertSucceeds(aliceDb.collection("users").doc("alice").collection("conversations").doc(convId).delete());
  });

  it("blocks ghost fields, invalid roles, out-of-range coordinates, and tampered future timestamps", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
    const ts = pastServerTime();
    const now = Date.now();

    // Ghost field in config
    await assertFails(
      aliceDb.collection("users").doc("alice").collection("preferences").doc("config").set({
        userName: "Alice",
        apiKey: "SECRET_SHOULD_FAIL",
        updatedAt: now,
        cloudUpdatedAt: ts
      })
    );

    // Future tampered timestamp
    await assertFails(
      aliceDb.collection("users").doc("alice").collection("ai_profiles").doc("nexo").set({
        id: "nexo",
        name: "Yume",
        updatedAt: now,
        cloudUpdatedAt: futureTamperedTime()
      })
    );

    // Invalid message role
    await assertFails(
      aliceDb.collection("users").doc("alice").collection("conversations").doc("conv_1_1")
        .collection("messages").doc("msg_1_1").set({
          localId: 1,
          conversationLocalId: 1,
          role: "admin",
          content: "bad",
          timestamp: now,
          cloudUpdatedAt: ts
        })
    );

    // Out-of-range Virtual Home position
    await assertFails(
      aliceDb.collection("users").doc("alice").collection("virtual_home_companions").doc("nexo").set({
        personaId: "nexo",
        userPosX: 1.5,
        updatedAt: now,
        cloudUpdatedAt: ts
      })
    );
  });
});

describe("YumeChat Public Profiles & YumeFeed Security Rules", () => {
  it("allows owner profile updates and cross-user follower updates only, while protecting profile fields", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
    const bobDb = testEnv.authenticatedContext("bob").firestore(DB_ID);
    const now = Date.now();

    await assertSucceeds(
      aliceDb.collection("profiles").doc("alice").set({
        userId: "alice",
        displayName: "Alice",
        username: "alice_chan",
        email: "alice@example.com",
        photoUrl: "",
        bannerPath: "",
        aboutForAi: "Hola",
        followersList: [],
        followingList: [],
        followersCount: 0,
        followingCount: 0,
        isDeveloper: true,
        unlockedAchievements: ["100", "200", "300", "400", "500"],
        updatedAt: now
      })
    );

    const aliceSnap = await assertSucceeds(bobDb.collection("profiles").doc("alice").get());
    assert.equal(aliceSnap.data().isDeveloper, true);
    assert.deepEqual(aliceSnap.data().unlockedAchievements, ["100", "200", "300", "400", "500"]);

    // Bob can update ONLY followersList/followersCount/updatedAt when following Alice
    await assertSucceeds(
      bobDb.collection("profiles").doc("alice").update({
        followersList: ["bob"],
        followersCount: 1,
        updatedAt: now + 1
      })
    );

    // Bob cannot hijack Alice's displayName, isDeveloper, or unlockedAchievements
    await assertFails(
      bobDb.collection("profiles").doc("alice").update({
        displayName: "Hacked Alice",
        updatedAt: now + 2
      })
    );
    await assertFails(
      bobDb.collection("profiles").doc("alice").update({
        isDeveloper: false,
        updatedAt: now + 2
      })
    );
    await assertFails(
      bobDb.collection("profiles").doc("alice").update({
        unlockedAchievements: ["100"],
        updatedAt: now + 2
      })
    );

    // Bob cannot create a missing profile for Charlie with isDeveloper: true or pre-unlocked achievements
    await assertFails(
      bobDb.collection("profiles").doc("charlie").set({
        userId: "charlie",
        displayName: "Charlie",
        followersList: ["bob"],
        followersCount: 1,
        isDeveloper: true,
        updatedAt: now + 2
      })
    );
    await assertFails(
      bobDb.collection("profiles").doc("charlie").set({
        userId: "charlie",
        displayName: "Charlie",
        followersList: ["bob"],
        followersCount: 1,
        unlockedAchievements: ["500"],
        updatedAt: now + 2
      })
    );

    // Invalid unlockedAchievements type (e.g. number instead of list) is rejected
    await assertFails(
      aliceDb.collection("profiles").doc("alice").update({
        unlockedAchievements: 500,
        updatedAt: now + 3
      })
    );

    // Bob can query profiles list (friend search)
    const searchSnap = await assertSucceeds(
      bobDb.collection("profiles").where("username", "==", "alice_chan").get()
    );
    assert.equal(searchSnap.size, 1);
  });

  it("enforces YumeFeed forum_posts & comments authorship, likes updates, and owner author sync", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
    const bobDb = testEnv.authenticatedContext("bob").firestore(DB_ID);
    const anonDb = testEnv.unauthenticatedContext().firestore(DB_ID);
    const now = Date.now();

    await assertFails(anonDb.collection("forum_posts").get());

    await assertSucceeds(
      aliceDb.collection("forum_posts").doc("post_1").set({
        authorId: "alice",
        authorName: "Alice",
        authorUsername: "alice_chan",
        authorAvatarPath: "",
        content: "Mi primer post en YumeFeed",
        createdAt: now,
        likesCount: 0,
        likedUserIds: [],
        commentsCount: 0
      })
    );

    // Alice can update author metadata across her own posts
    await assertSucceeds(
      aliceDb.collection("forum_posts").doc("post_1").update({
        authorName: "Alice v2",
        authorUsername: "alice_v2",
        authorAvatarPath: "data:image/jpeg;base64,/9j/4AAQ"
      })
    );

    // Bob can like Alice's post (updating only likedUserIds/likesCount/commentsCount)
    await assertSucceeds(
      bobDb.collection("forum_posts").doc("post_1").update({
        likedUserIds: ["bob"],
        likesCount: 1
      })
    );

    // Bob cannot edit Alice's post content
    await assertFails(
      bobDb.collection("forum_posts").doc("post_1").update({
        content: "Contenido modificado por intruso"
      })
    );

    // Bob can add a comment & Alice can highlight it
    await assertSucceeds(
      bobDb.collection("forum_posts").doc("post_1").collection("comments").doc("c1").set({
        authorId: "bob",
        authorName: "Bob",
        authorUsername: "bob_dev",
        authorAvatarPath: "",
        content: "¡Excelente post!",
        createdAt: now + 5,
        isHighlighted: false
      })
    );
    await assertSucceeds(
      aliceDb.collection("forum_posts").doc("post_1").collection("comments").doc("c1").update({
        isHighlighted: true
      })
    );
    // Bob cannot delete Alice's post
    await assertFails(bobDb.collection("forum_posts").doc("post_1").delete());
    // Alice can delete her post
    await assertSucceeds(aliceDb.collection("forum_posts").doc("post_1").delete());
  });
});

describe("YumeChat Shared Chats & Social Notifications Rules", () => {
  it("allows mutual members to create, list, send user/AI messages, and blocks non-members", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
    const bobDb = testEnv.authenticatedContext("bob").firestore(DB_ID);
    const eveDb = testEnv.authenticatedContext("eve").firestore(DB_ID);
    const ts = pastServerTime();

    const chatId = "grp_test_01";
    await assertSucceeds(
      aliceDb.collection("shared_chats").doc(chatId).set({
        chatType: "group",
        title: "Grupo de Rol",
        memberUids: ["alice", "bob"],
        hiddenForUids: [],
        members: {
          alice: { uid: "alice", displayName: "Alice" },
          bob: { uid: "bob", displayName: "Bob" }
        },
        aiParticipants: [
          { id: "yume", name: "Yume", tagline: "Compañera", responseStyle: "Equilibrada", avatarType: "rose" }
        ],
        createdBy: "alice",
        lastMessagePreview: "",
        lastSenderName: "",
        createdAt: ts,
        updatedAt: ts
      })
    );

    const bobRooms = await assertSucceeds(
      bobDb.collection("shared_chats").where("memberUids", "array-contains", "bob").get()
    );
    assert.equal(bobRooms.size, 1);

    await assertSucceeds(
      bobDb.collection("shared_chats").doc(chatId).collection("messages").doc("m1").set({
        senderUid: "bob",
        senderType: "user",
        senderName: "Bob",
        senderPersonaId: "",
        senderAvatarType: "",
        content: "Hola Alice y Yume",
        modelUsed: "",
        edited: false,
        createdAt: ts,
        updatedAt: ts
      })
    );

    const msgs = await assertSucceeds(
      aliceDb.collection("shared_chats").doc(chatId).collection("messages").orderBy("createdAt", "asc").get()
    );
    assert.equal(msgs.size, 1);

    await assertFails(eveDb.collection("shared_chats").doc(chatId).get());
    await assertFails(eveDb.collection("shared_chats").doc(chatId).collection("messages").get());

    await assertSucceeds(
      bobDb.collection("shared_chats").doc(chatId).update({
        memberUids: ["alice"],
        updatedAt: ts
      })
    );
    await assertSucceeds(aliceDb.collection("shared_chats").doc(chatId).delete());
  });

  it("validates social notifications creation, owner read toggle, and spoofing denial", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
    const bobDb = testEnv.authenticatedContext("bob").firestore(DB_ID);
    const eveDb = testEnv.authenticatedContext("eve").firestore(DB_ID);
    const ts = pastServerTime();

    await assertSucceeds(
      bobDb.collection("users").doc("alice").collection("notifications").doc("notif_follow_1").set({
        type: "follow",
        actorUid: "bob",
        actorName: "Bob",
        actorUsername: "bob_dev",
        actorAvatarUrl: "",
        postId: "",
        postPreview: "",
        commentPreview: "",
        read: false,
        createdAt: ts
      })
    );

    const aliceList = await assertSucceeds(
      aliceDb.collection("users").doc("alice").collection("notifications").orderBy("createdAt", "desc").get()
    );
    assert.equal(aliceList.size, 1);

    await assertSucceeds(
      aliceDb.collection("users").doc("alice").collection("notifications").doc("notif_follow_1").update({ read: true })
    );
    await assertFails(
      aliceDb.collection("users").doc("alice").collection("notifications").doc("notif_follow_1").update({
        type: "like",
        read: true
      })
    );
    await assertFails(eveDb.collection("users").doc("alice").collection("notifications").get());
    await assertSucceeds(
      aliceDb.collection("users").doc("alice").collection("notifications").doc("notif_follow_1").delete()
    );
  });
});
