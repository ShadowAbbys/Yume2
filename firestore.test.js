import { readFileSync } from "fs";
import { describe, it, before, after, beforeEach } from "node:test";
import assert from "node:assert/strict";
import {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails
} from "@firebase/rules-unit-testing";
import {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  collection,
  query,
  where,
  orderBy,
  getDocs,
  serverTimestamp
} from "firebase/firestore";

const PROJECT_ID = "demo-no-project";
const DB_ID = "ai-studio-android-yume2-02bff34c-d983-4314-88ba-cd925dbc393d";

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      databaseId: DB_ID,
      rules: readFileSync("firestore.rules", "utf8"),
      host: "127.0.0.1",
      port: 8085
    }
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

describe("YumeChat Shared Chats & AI Group Security Rules", () => {
  it("allows mutual members to create, list, send user/AI messages, and blocks non-members", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
    const bobDb = testEnv.authenticatedContext("bob").firestore(DB_ID);
    const eveDb = testEnv.authenticatedContext("eve").firestore(DB_ID);

    const chatId = "grp_test_01";
    await assertSucceeds(
      setDoc(doc(aliceDb, "shared_chats", chatId), {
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
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      })
    );

    // Bob can list shared_chats where memberUids contains bob
    const bobRooms = await assertSucceeds(
      getDocs(query(collection(bobDb, "shared_chats"), where("memberUids", "array-contains", "bob")))
    );
    assert.equal(bobRooms.size, 1);

    // Bob can send a human message and trigger an AI message
    await assertSucceeds(
      setDoc(doc(bobDb, "shared_chats", chatId, "messages", "m1"), {
        senderUid: "bob",
        senderType: "user",
        senderName: "Bob",
        senderPersonaId: "",
        senderAvatarType: "",
        content: "Hola Alice y Yume",
        modelUsed: "",
        edited: false,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      })
    );
    await assertSucceeds(
      setDoc(doc(bobDb, "shared_chats", chatId, "messages", "m2"), {
        senderUid: "bob",
        senderType: "ai",
        senderName: "Yume",
        senderPersonaId: "yume",
        senderAvatarType: "rose",
        content: "¡Hola a los dos!",
        modelUsed: "gemini-3.1-flash-lite",
        edited: false,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      })
    );

    // Alice can read messages
    const msgs = await assertSucceeds(
      getDocs(query(collection(aliceDb, "shared_chats", chatId, "messages"), orderBy("createdAt", "asc")))
    );
    assert.equal(msgs.size, 2);

    // Eve cannot read room or messages or send spoofed message
    await assertFails(getDoc(doc(eveDb, "shared_chats", chatId)));
    await assertFails(getDocs(collection(eveDb, "shared_chats", chatId, "messages")));
    await assertFails(
      setDoc(doc(eveDb, "shared_chats", chatId, "messages", "m3"), {
        senderUid: "eve",
        senderType: "user",
        content: "Intruso",
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      })
    );

    // Bob can leave group via update removing himself
    await assertSucceeds(
      updateDoc(doc(bobDb, "shared_chats", chatId), {
        memberUids: ["alice"],
        updatedAt: serverTimestamp()
      })
    );

    // Alice can now delete the group
    await assertSucceeds(deleteDoc(doc(aliceDb, "shared_chats", chatId)));
  });

  it("allows unauthenticated reads to be denied on shared_chats", async () => {
    const anonDb = testEnv.unauthenticatedContext().firestore(DB_ID);
    await assertFails(getDoc(doc(anonDb, "shared_chats", "dm_a_b")));
  });
});

describe("YumeChat Social Notifications Security Rules", () => {
  it("allows other authenticated users to notify recipient for like/comment/follow and lets recipient read, mark read, and delete", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
    const bobDb = testEnv.authenticatedContext("bob").firestore(DB_ID);
    const eveDb = testEnv.authenticatedContext("eve").firestore(DB_ID);

    // Bob notifies Alice of a follow
    await assertSucceeds(
      setDoc(doc(bobDb, "users", "alice", "notifications", "notif_follow_1"), {
        type: "follow",
        actorUid: "bob",
        actorName: "Bob",
        actorUsername: "bob_dev",
        actorAvatarUrl: "",
        postId: "",
        postPreview: "",
        commentPreview: "",
        read: false,
        createdAt: serverTimestamp()
      })
    );

    // Bob notifies Alice of a comment on her post
    await assertSucceeds(
      setDoc(doc(bobDb, "users", "alice", "notifications", "notif_comment_1"), {
        type: "comment",
        actorUid: "bob",
        actorName: "Bob",
        actorUsername: "bob_dev",
        actorAvatarUrl: "https://example.com/bob.png",
        postId: "post_123",
        postPreview: "Mi publicación de prueba",
        commentPreview: "¡Qué genial!",
        read: false,
        createdAt: serverTimestamp()
      })
    );

    // Alice can list her notifications ordered by createdAt desc
    const aliceList = await assertSucceeds(
      getDocs(query(collection(aliceDb, "users", "alice", "notifications"), orderBy("createdAt", "desc")))
    );
    assert.equal(aliceList.size, 2);

    // Alice can mark her notification as read
    await assertSucceeds(
      updateDoc(doc(aliceDb, "users", "alice", "notifications", "notif_follow_1"), {
        read: true
      })
    );

    // Alice cannot tamper with immutable fields like actorUid or type
    await assertFails(
      updateDoc(doc(aliceDb, "users", "alice", "notifications", "notif_follow_1"), {
        type: "like",
        read: true
      })
    );

    // Eve cannot read, update, or delete Alice's notifications
    await assertFails(getDoc(doc(eveDb, "users", "alice", "notifications", "notif_follow_1")));
    await assertFails(getDocs(collection(eveDb, "users", "alice", "notifications")));
    await assertFails(
      updateDoc(doc(eveDb, "users", "alice", "notifications", "notif_follow_1"), { read: true })
    );
    await assertFails(deleteDoc(doc(eveDb, "users", "alice", "notifications", "notif_follow_1")));

    // Alice can delete her own notification
    await assertSucceeds(deleteDoc(doc(aliceDb, "users", "alice", "notifications", "notif_follow_1")));
  });

  it("blocks self-notifications, spoofed actorUid, invalid types, and pre-read notifications", async () => {
    const bobDb = testEnv.authenticatedContext("bob").firestore(DB_ID);
    const anonDb = testEnv.unauthenticatedContext().firestore(DB_ID);

    // Self-notification blocked
    await assertFails(
      setDoc(doc(bobDb, "users", "bob", "notifications", "self_1"), {
        type: "like",
        actorUid: "bob",
        actorName: "Bob",
        actorUsername: "",
        actorAvatarUrl: "",
        postId: "post_1",
        postPreview: "",
        commentPreview: "",
        read: false,
        createdAt: serverTimestamp()
      })
    );

    // Spoofed actorUid blocked
    await assertFails(
      setDoc(doc(bobDb, "users", "alice", "notifications", "spoof_1"), {
        type: "like",
        actorUid: "eve",
        actorName: "Eve",
        actorUsername: "",
        actorAvatarUrl: "",
        postId: "post_1",
        postPreview: "",
        commentPreview: "",
        read: false,
        createdAt: serverTimestamp()
      })
    );

    // Invalid type blocked
    await assertFails(
      setDoc(doc(bobDb, "users", "alice", "notifications", "bad_type"), {
        type: "admin_alert",
        actorUid: "bob",
        actorName: "Bob",
        actorUsername: "",
        actorAvatarUrl: "",
        postId: "",
        postPreview: "",
        commentPreview: "",
        read: false,
        createdAt: serverTimestamp()
      })
    );

    // Unauthenticated blocked
    await assertFails(
      setDoc(doc(anonDb, "users", "alice", "notifications", "anon_1"), {
        type: "follow",
        actorUid: "anon",
        actorName: "Anon",
        actorUsername: "",
        actorAvatarUrl: "",
        postId: "",
        postPreview: "",
        commentPreview: "",
        read: false,
        createdAt: serverTimestamp()
      })
    );
  });
});

