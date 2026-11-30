package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.local.AiProfileEntity
import com.example.data.local.AvatarStorage
import com.example.data.local.SharedAiParticipant
import com.example.data.local.SharedChatMessage
import com.example.data.local.SharedChatRoom
import com.example.data.local.SharedMemberInfo
import com.example.data.local.SocialNotification
import com.example.data.local.SocialNotificationType
import com.example.data.local.UserProfileModel
import com.example.data.preferences.ApiConfigStore
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

object FirestoreSyncManager {
    private const val TAG = "FirestoreSync"
    private const val FALLBACK_DB_ID = "ai-studio-android-yume2-dbb69fb2-07bc-4aea-b6ff-aaef577ae9e3"

    fun getDatabaseId(context: Context): String {
        return try {
            context.getString(R.string.firestore_database_id)
        } catch (e: Exception) {
            FALLBACK_DB_ID
        }
    }

    fun getFirestore(context: Context) = Firebase.firestore(getDatabaseId(context))

    private fun extractTimestampMillis(value: Any?, fallback: Long = System.currentTimeMillis()): Long {
        return when (value) {
            is Timestamp -> value.toDate().time
            is Number -> value.toLong()
            else -> fallback
        }
    }

    private fun DocumentSnapshot.toSharedChatRoom(): SharedChatRoom? {
        val data = getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val membersRaw = data["members"] as? Map<*, *> ?: emptyMap<Any, Any>()
        val parsedMembers = buildMap<String, SharedMemberInfo> {
            membersRaw.forEach { (k, v) ->
                val uid = k as? String ?: return@forEach
                val infoMap = v as? Map<*, *>
                put(
                    uid,
                    SharedMemberInfo(
                        uid = infoMap?.get("uid") as? String ?: uid,
                        displayName = infoMap?.get("displayName") as? String ?: "Usuario",
                        photoUrl = infoMap?.get("photoUrl") as? String
                    )
                )
            }
        }
        val aiListRaw = data["aiParticipants"] as? List<*> ?: emptyList<Any>()
        val parsedAis = aiListRaw.mapNotNull { item ->
            (item as? Map<*, *>)?.let { SharedAiParticipant.fromMap(it) }
        }.filter { it.id.isNotBlank() }

        return SharedChatRoom(
            chatId = id,
            chatType = data["chatType"] as? String ?: SharedChatRoom.TYPE_DIRECT,
            title = data["title"] as? String ?: "",
            memberUids = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            hiddenForUids = (data["hiddenForUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            members = parsedMembers,
            aiParticipants = parsedAis,
            createdBy = data["createdBy"] as? String ?: "",
            lastMessagePreview = data["lastMessagePreview"] as? String ?: "",
            lastSenderName = data["lastSenderName"] as? String ?: "",
            createdAt = extractTimestampMillis(data["createdAt"], 0L),
            updatedAt = extractTimestampMillis(data["updatedAt"], 0L)
        )
    }

    private fun DocumentSnapshot.toSharedChatMessage(chatId: String): SharedChatMessage? {
        val data = getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        return SharedChatMessage(
            id = id,
            chatId = chatId,
            senderUid = data["senderUid"] as? String ?: "",
            senderType = data["senderType"] as? String ?: SharedChatMessage.SENDER_USER,
            senderName = data["senderName"] as? String ?: "Usuario",
            senderPersonaId = data["senderPersonaId"] as? String ?: "",
            senderAvatarType = data["senderAvatarType"] as? String ?: "",
            senderAvatarUrl = data["senderAvatarUrl"] as? String,
            content = data["content"] as? String ?: "",
            modelUsed = data["modelUsed"] as? String ?: "",
            edited = data["edited"] as? Boolean ?: false,
            createdAt = extractTimestampMillis(data["createdAt"], System.currentTimeMillis())
        )
    }

    suspend fun syncUserData(
        context: Context,
        profileName: String,
        username: String = "",
        avatarPath: String?,
        bannerPath: String?,
        aboutForAi: String,
        isDeveloper: Boolean = false,
        unlockedAchievements: List<String> = emptyList()
    ) {
        val user = Firebase.auth.currentUser ?: return
        val uid = user.uid
        val resolvedName = profileName.trim().ifBlank {
            user.displayName?.trim()?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")
                ?: "Usuario"
        }.take(120)
        val cleanUsername = ApiConfigStore.sanitizeUsername(username).take(60)
        val cleanAbout = aboutForAi.trim().take(4000)
        val cleanEmail = (user.email ?: "").take(200)
        val cleanAchievements = com.example.data.local.ProfileAchievements.normalizeIds(unlockedAchievements)
        val (portablePhoto, portableBanner) = coroutineScope {
            val p1 = async {
                AvatarStorage.encodeAvatarForCloudDataUri(
                    path = avatarPath,
                    maxDimension = 256,
                    maxChars = 100_000
                ).orEmpty()
            }
            val p2 = async {
                AvatarStorage.encodeAvatarForCloudDataUri(
                    path = bannerPath,
                    maxDimension = 640,
                    maxChars = 140_000
                ).orEmpty()
            }
            p1.await() to p2.await()
        }
        try {
            val db = getFirestore(context)
            val userRef = db.collection("users").document(uid)
            val profileRef = db.collection("profiles").document(uid)

            val prefMap = mapOf(
                "userName" to resolvedName,
                "userUsername" to cleanUsername,
                "userAvatarPath" to (avatarPath ?: "").take(1200),
                "userBannerPath" to (bannerPath ?: "").take(1200),
                "userAboutForAi" to cleanAbout,
                "email" to cleanEmail,
                "displayName" to resolvedName,
                "username" to cleanUsername,
                "photoUrl" to portablePhoto,
                "userFullBodyDataUri" to portableBanner,
                "unlockedAchievements" to cleanAchievements,
                "updatedAt" to System.currentTimeMillis(),
                "cloudUpdatedAt" to FieldValue.serverTimestamp()
            )
            coroutineScope {
                val w1 = async {
                    userRef.collection("preferences").document("config")
                        .set(prefMap, SetOptions.merge())
                        .await()
                }
                val w2 = async {
                    db.runTransaction { transaction ->
                        val snapshot = transaction.get(profileRef)
                        val followers = (snapshot.get("followersList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                        val following = (snapshot.get("followingList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                        val remoteAchievements = (snapshot.get("unlockedAchievements") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                        val mergedAchievements = com.example.data.local.ProfileAchievements.normalizeIds(
                            remoteAchievements + cleanAchievements
                        )

                        val publicProfileMap = mapOf(
                            "userId" to uid,
                            "displayName" to resolvedName,
                            "username" to cleanUsername,
                            "email" to cleanEmail,
                            "photoUrl" to portablePhoto,
                            "bannerPath" to portableBanner,
                            "aboutForAi" to cleanAbout,
                            "followersList" to followers,
                            "followingList" to following,
                            "followersCount" to followers.size,
                            "followingCount" to following.size,
                            "isDeveloper" to isDeveloper,
                            "unlockedAchievements" to mergedAchievements,
                            "updatedAt" to System.currentTimeMillis()
                        )
                        transaction.set(profileRef, publicProfileMap, SetOptions.merge())
                    }.await()
                }
                w1.await()
                w2.await()
            }

            Log.d(TAG, "Datos de usuario y perfil social sincronizados en Firestore para UID: $uid")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error sincronizando datos con Firestore", e)
        }
    }

    suspend fun syncDeveloperBadge(
        context: Context,
        isDeveloper: Boolean,
        fallbackDisplayName: String = ""
    ) {
        val currentUser = Firebase.auth.currentUser ?: return
        val uid = currentUser.uid
        val resolvedName = fallbackDisplayName.trim().ifBlank {
            currentUser.displayName?.trim()?.takeIf { it.isNotBlank() }
                ?: currentUser.email?.substringBefore("@")
                ?: "Usuario"
        }.take(120)
        try {
            val db = getFirestore(context)
            val profileRef = db.collection("profiles").document(uid)
            db.runTransaction { transaction ->
                val snapshot = transaction.get(profileRef)
                if (snapshot.exists()) {
                    transaction.update(
                        profileRef,
                        mapOf(
                            "isDeveloper" to isDeveloper,
                            "updatedAt" to System.currentTimeMillis()
                        )
                    )
                } else {
                    transaction.set(
                        profileRef,
                        mapOf(
                            "userId" to uid,
                            "displayName" to resolvedName,
                            "email" to (currentUser.email ?: "").take(200),
                            "followersList" to emptyList<String>(),
                            "followingList" to emptyList<String>(),
                            "followersCount" to 0,
                            "followingCount" to 0,
                            "isDeveloper" to isDeveloper,
                            "updatedAt" to System.currentTimeMillis()
                        ),
                        SetOptions.merge()
                    )
                }
            }.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error sincronizando insignia developer en Firestore", e)
        }
    }

    suspend fun syncAchievements(
        context: Context,
        unlockedAchievements: List<String>,
        fallbackDisplayName: String = "",
        isDeveloper: Boolean = false
    ) {
        val currentUser = Firebase.auth.currentUser ?: return
        val uid = currentUser.uid
        val cleanAchievements = com.example.data.local.ProfileAchievements.normalizeIds(unlockedAchievements)
        val resolvedName = fallbackDisplayName.trim().ifBlank {
            currentUser.displayName?.trim()?.takeIf { it.isNotBlank() }
                ?: currentUser.email?.substringBefore("@")
                ?: "Usuario"
        }.take(120)
        try {
            val db = getFirestore(context)
            val profileRef = db.collection("profiles").document(uid)
            db.runTransaction { transaction ->
                val snapshot = transaction.get(profileRef)
                if (snapshot.exists()) {
                    val remoteAchievements = (snapshot.get("unlockedAchievements") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?: emptyList()
                    val merged = com.example.data.local.ProfileAchievements.normalizeIds(
                        remoteAchievements + cleanAchievements
                    )
                    if (merged != remoteAchievements) {
                        transaction.update(
                            profileRef,
                            mapOf(
                                "unlockedAchievements" to merged,
                                "updatedAt" to System.currentTimeMillis()
                            )
                        )
                    }
                } else {
                    transaction.set(
                        profileRef,
                        mapOf(
                            "userId" to uid,
                            "displayName" to resolvedName,
                            "email" to (currentUser.email ?: "").take(200),
                            "followersList" to emptyList<String>(),
                            "followingList" to emptyList<String>(),
                            "followersCount" to 0,
                            "followingCount" to 0,
                            "isDeveloper" to isDeveloper,
                            "unlockedAchievements" to cleanAchievements,
                            "updatedAt" to System.currentTimeMillis()
                        ),
                        SetOptions.merge()
                    )
                }
            }.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error sincronizando logros en Firestore", e)
        }
    }

    suspend fun toggleFollowUser(context: Context, targetUserId: String): Result<Boolean> {
        val currentUser = Firebase.auth.currentUser ?: return Result.failure(Exception("No autenticado"))
        val myUid = currentUser.uid
        if (myUid == targetUserId) return Result.failure(Exception("No puedes seguirte a ti mismo"))
        val path = "profiles/$targetUserId"
        return try {
            val db = getFirestore(context)
            val configStore = ApiConfigStore(context)
            val config = configStore.configFlow.first()
            val targetDoc = db.collection("profiles").document(targetUserId).get().await()
            val targetBlockedList = (targetDoc.get("blockedUserIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            if (config.blockedUserIds.contains(targetUserId) || targetBlockedList.contains(myUid)) {
                return Result.failure(Exception("No puedes seguir a este usuario debido a restricciones de bloqueo."))
            }

            val myProfileRef = db.collection("profiles").document(myUid)
            val targetProfileRef = db.collection("profiles").document(targetUserId)

            var isNowFollowing = false
            db.runTransaction { transaction ->
                val mySnapshot = transaction.get(myProfileRef)
                val targetSnapshot = transaction.get(targetProfileRef)

                val myFollowing = (mySnapshot.get("followingList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val targetFollowers = (targetSnapshot.get("followersList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

                isNowFollowing = !myFollowing.contains(targetUserId)

                val newMyFollowing = if (isNowFollowing) {
                    (myFollowing + targetUserId).distinct()
                } else {
                    myFollowing.filter { it != targetUserId }
                }
                val newTargetFollowers = if (isNowFollowing) {
                    (targetFollowers + myUid).distinct()
                } else {
                    targetFollowers.filter { it != myUid }
                }

                if (!mySnapshot.exists()) {
                    transaction.set(
                        myProfileRef,
                        mapOf(
                            "userId" to myUid,
                            "displayName" to (currentUser.displayName ?: currentUser.email?.substringBefore("@") ?: "Usuario"),
                            "email" to (currentUser.email ?: ""),
                            "photoUrl" to (currentUser.photoUrl?.toString() ?: ""),
                            "followersList" to emptyList<String>(),
                            "followingList" to newMyFollowing,
                            "followersCount" to 0,
                            "followingCount" to newMyFollowing.size,
                            "updatedAt" to System.currentTimeMillis()
                        ),
                        SetOptions.merge()
                    )
                } else {
                    transaction.update(
                        myProfileRef,
                        mapOf(
                            "followingList" to newMyFollowing,
                            "followingCount" to newMyFollowing.size,
                            "updatedAt" to System.currentTimeMillis()
                        )
                    )
                }

                if (!targetSnapshot.exists()) {
                    transaction.set(
                        targetProfileRef,
                        mapOf(
                            "userId" to targetUserId,
                            "displayName" to "Usuario",
                            "followersList" to newTargetFollowers,
                            "followingList" to emptyList<String>(),
                            "followersCount" to newTargetFollowers.size,
                            "followingCount" to 0,
                            "updatedAt" to System.currentTimeMillis()
                        ),
                        SetOptions.merge()
                    )
                } else {
                    transaction.update(
                        targetProfileRef,
                        mapOf(
                            "followersList" to newTargetFollowers,
                            "followersCount" to newTargetFollowers.size,
                            "updatedAt" to System.currentTimeMillis()
                        )
                    )
                }
            }.await()

            if (isNowFollowing) {
                createSocialNotification(
                    context = context,
                    recipientUid = targetUserId,
                    type = SocialNotificationType.FOLLOW
                )
            }

            Result.success(isNowFollowing)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.UPDATE, path)
            } catch (wrapped: Exception) {
                Result.failure(wrapped)
            }
        }
    }

    suspend fun blockUser(context: Context, targetUserId: String): Result<Unit> {
        val currentUser = Firebase.auth.currentUser ?: return Result.failure(Exception("No autenticado"))
        val myUid = currentUser.uid
        if (myUid == targetUserId) return Result.failure(Exception("No puedes bloquearte a ti mismo"))
        return try {
            val configStore = ApiConfigStore(context)
            configStore.blockUser(targetUserId)
            val config = configStore.configFlow.first()
            val db = getFirestore(context)
            val myProfileRef = db.collection("profiles").document(myUid)
            val targetProfileRef = db.collection("profiles").document(targetUserId)

            db.runTransaction { transaction ->
                val mySnapshot = transaction.get(myProfileRef)
                val targetSnapshot = transaction.get(targetProfileRef)

                val myFollowing = (mySnapshot.get("followingList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val targetFollowers = (targetSnapshot.get("followersList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val targetFollowing = (targetSnapshot.get("followingList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val myFollowers = (mySnapshot.get("followersList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

                val newMyFollowing = myFollowing.filter { it != targetUserId }
                val newTargetFollowers = targetFollowers.filter { it != myUid }
                val newTargetFollowing = targetFollowing.filter { it != myUid }
                val newMyFollowers = myFollowers.filter { it != targetUserId }

                val blockedList = config.blockedUserIds.toList()

                transaction.set(
                    myProfileRef,
                    mapOf(
                        "userId" to myUid,
                        "followingList" to newMyFollowing,
                        "followersList" to newMyFollowers,
                        "followingCount" to newMyFollowing.size,
                        "followersCount" to newMyFollowers.size,
                        "blockedUserIds" to blockedList,
                        "updatedAt" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                )

                if (targetSnapshot.exists()) {
                    transaction.update(
                        targetProfileRef,
                        mapOf(
                            "followersList" to newTargetFollowers,
                            "followingList" to newTargetFollowing,
                            "followersCount" to newTargetFollowers.size,
                            "followingCount" to newTargetFollowing.size,
                            "updatedAt" to System.currentTimeMillis()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error blocking user", e)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(context: Context, targetUserId: String): Result<Unit> {
        val currentUser = Firebase.auth.currentUser ?: return Result.failure(Exception("No autenticado"))
        val myUid = currentUser.uid
        return try {
            val configStore = ApiConfigStore(context)
            configStore.unblockUser(targetUserId)
            val config = configStore.configFlow.first()
            val db = getFirestore(context)
            val myProfileRef = db.collection("profiles").document(myUid)

            myProfileRef.set(
                mapOf("blockedUserIds" to config.blockedUserIds.toList(), "updatedAt" to System.currentTimeMillis()),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error unblocking user", e)
            Result.failure(e)
        }
    }

    suspend fun fetchProfilesByIds(context: Context, userIds: List<String>): List<UserProfileModel> {
        if (userIds.isEmpty() || Firebase.auth.currentUser == null) return emptyList()
        val db = getFirestore(context)
        return userIds.distinct().mapNotNull { uid ->
            runCatching {
                val doc = db.collection("profiles").document(uid).get().await()
                if (!doc.exists()) return@runCatching null
                val followers = (doc.get("followersList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val following = (doc.get("followingList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val achievements = com.example.data.local.ProfileAchievements.normalizeIds(
                    (doc.get("unlockedAchievements") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                )
                UserProfileModel(
                    userId = uid,
                    displayName = doc.getString("displayName")?.ifBlank { "Usuario" } ?: "Usuario",
                    username = doc.getString("username") ?: "",
                    email = doc.getString("email") ?: "",
                    photoUrl = doc.getString("photoUrl"),
                    bannerPath = doc.getString("bannerPath"),
                    aboutForAi = doc.getString("aboutForAi") ?: "",
                    followersCount = followers.size,
                    followingCount = following.size,
                    followersList = followers,
                    followingList = following,
                    isDeveloper = doc.getBoolean("isDeveloper") ?: false,
                    unlockedAchievements = achievements
                )
            }.getOrNull()
        }
    }

    fun observeMutualFriends(context: Context): Flow<List<UserProfileModel>> = callbackFlow {
        val user = Firebase.auth.currentUser
        if (user == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val myUid = user.uid
        val db = getFirestore(context)
        val myProfileRef = db.collection("profiles").document(myUid)

        val listener = myProfileRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error observing mutual friends", error)
                trySend(emptyList())
                return@addSnapshotListener
            }
            if (snapshot == null || !snapshot.exists()) {
                trySend(emptyList())
                return@addSnapshotListener
            }
            val followers = (snapshot.get("followersList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val following = (snapshot.get("followingList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val mutualUids = followers.intersect(following.toSet()).filter { it != myUid }

            if (mutualUids.isEmpty()) {
                trySend(emptyList())
                return@addSnapshotListener
            }

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val friendsList = fetchProfilesByIds(context, mutualUids)
                        .sortedBy { it.displayName.lowercase() }
                    trySend(friendsList)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Error fetching mutual friends profiles", e)
                }
            }
        }
        awaitClose { listener.remove() }
    }

    fun observeFollowingIds(context: Context): Flow<Set<String>> = callbackFlow {
        val user = Firebase.auth.currentUser
        if (user == null) {
            trySend(emptySet())
            close()
            return@callbackFlow
        }
        val myUid = user.uid
        val db = getFirestore(context)
        val listener = db.collection("profiles").document(myUid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error observing following list", error)
                    trySend(emptySet())
                    return@addSnapshotListener
                }
                val following = (snapshot?.get("followingList") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.filter { it.isNotBlank() }
                    ?.toSet()
                    ?: emptySet()
                trySend(following)
            }
        awaitClose { listener.remove() }
    }

    fun observeSharedChats(context: Context): Flow<List<SharedChatRoom>> = callbackFlow {
        val user = Firebase.auth.currentUser
        if (user == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val myUid = user.uid
        val db = getFirestore(context)
        val listener = db.collection("shared_chats")
            .whereArrayContains("memberUids", myUid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error observing shared chats", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val rooms = snapshot?.documents
                    ?.mapNotNull { it.toSharedChatRoom() }
                    ?.filter { !it.hiddenForUids.contains(myUid) }
                    ?.sortedByDescending { it.updatedAt }
                    ?: emptyList()
                trySend(rooms)
            }
        awaitClose { listener.remove() }
    }

    fun observeSharedMessages(context: Context, chatId: String): Flow<List<SharedChatMessage>> = callbackFlow {
        val user = Firebase.auth.currentUser
        if (user == null || chatId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val db = getFirestore(context)
        val listener = db.collection("shared_chats")
            .document(chatId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error observing shared messages for $chatId", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val messages = snapshot?.documents
                    ?.mapNotNull { it.toSharedChatMessage(chatId) }
                    ?: emptyList()
                trySend(messages)
            }
        awaitClose { listener.remove() }
    }

    private suspend fun resolvePortableSharedPhoto(
        context: Context,
        rawSource: String?,
        fallbackGoogleUrl: String? = null,
        maxChars: Int = 60_000
    ): String {
        val encodedPrimary = AvatarStorage.encodeAnyImageToCloudDataUri(
            context = context,
            source = rawSource,
            maxDimension = 180,
            maxChars = maxChars
        )
        if (!encodedPrimary.isNullOrBlank()) return encodedPrimary
        return AvatarStorage.encodeAnyImageToCloudDataUri(
            context = context,
            source = fallbackGoogleUrl,
            maxDimension = 180,
            maxChars = maxChars
        ).orEmpty()
    }

    private suspend fun buildMyMemberInfo(
        context: Context,
        myName: String,
        myPhotoUrl: String?
    ): Map<String, Any> {
        val user = Firebase.auth.currentUser
        val uid = user?.uid.orEmpty()
        val resolvedName = myName.trim().ifBlank {
            user?.displayName?.trim()?.takeIf { it.isNotBlank() }
                ?: user?.email?.substringBefore("@")
                ?: "Usuario"
        }
        val remotePhoto = resolvePortableSharedPhoto(
            context = context,
            rawSource = myPhotoUrl,
            fallbackGoogleUrl = user?.photoUrl?.toString(),
            maxChars = 60_000
        )
        return buildMap {
            put("uid", uid)
            put("displayName", resolvedName)
            if (remotePhoto.isNotBlank()) put("photoUrl", remotePhoto)
        }
    }

    suspend fun openOrCreateDirectFriendChat(
        context: Context,
        friend: UserProfileModel,
        myName: String,
        myPhotoUrl: String?
    ): Result<String> {
        val currentUser = Firebase.auth.currentUser ?: return Result.failure(Exception("Inicia sesión con Google"))
        val myUid = currentUser.uid
        if (friend.userId.isBlank() || friend.userId == myUid) {
            return Result.failure(Exception("Amigo inválido"))
        }
        val chatId = SharedChatRoom.directChatIdFor(myUid, friend.userId)
        val path = "shared_chats/$chatId"
        return try {
            val db = getFirestore(context)
            val docRef = db.collection("shared_chats").document(chatId)
            val existing = docRef.get().await()
            val myInfo = buildMyMemberInfo(context, myName, myPhotoUrl)
            val friendPhoto = resolvePortableSharedPhoto(
                context = context,
                rawSource = friend.photoUrl,
                maxChars = 75_000
            )
            val friendInfo = buildMap<String, Any> {
                put("uid", friend.userId)
                put("displayName", friend.displayName.ifBlank { "Amigo" })
                if (friendPhoto.isNotBlank()) {
                    put("photoUrl", friendPhoto)
                }
            }
            if (existing.exists()) {
                val hidden = (existing.get("hiddenForUids") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.filter { it != myUid }
                    ?: emptyList()
                docRef.update(
                    mapOf(
                        "hiddenForUids" to hidden,
                        "members.$myUid" to myInfo,
                        "members.${friend.userId}" to friendInfo,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val roomData = mapOf(
                    "chatType" to SharedChatRoom.TYPE_DIRECT,
                    "title" to friend.displayName.ifBlank { "Amigo" },
                    "memberUids" to listOf(myUid, friend.userId).sorted(),
                    "hiddenForUids" to emptyList<String>(),
                    "members" to mapOf(
                        myUid to myInfo,
                        friend.userId to friendInfo
                    ),
                    "aiParticipants" to emptyList<Map<String, Any>>(),
                    "createdBy" to myUid,
                    "lastMessagePreview" to "",
                    "lastSenderName" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(roomData).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.WRITE, path)
            } catch (wrapped: Exception) {
                Result.failure(wrapped)
            }
        }
    }

    suspend fun createSharedGroupChat(
        context: Context,
        title: String,
        friends: List<UserProfileModel>,
        aiParticipants: List<AiProfileEntity>,
        myName: String,
        myPhotoUrl: String?
    ): Result<String> {
        val currentUser = Firebase.auth.currentUser ?: return Result.failure(Exception("Inicia sesión con Google"))
        val myUid = currentUser.uid
        val chatId = "grp_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "shared_chats/$chatId"
        return try {
            val db = getFirestore(context)
            val distinctFriends = friends.distinctBy { it.userId }.filter { it.userId.isNotBlank() && it.userId != myUid }
            val memberUids = (listOf(myUid) + distinctFriends.map { it.userId }).distinct()
            val myInfo = buildMyMemberInfo(context, myName, myPhotoUrl)
            val perMemberMaxChars = if (distinctFriends.size > 4) 36_000 else 55_000
            val membersMap = buildMap<String, Map<String, Any>> {
                put(myUid, myInfo)
                distinctFriends.forEach { f ->
                    val fPhoto = resolvePortableSharedPhoto(
                        context = context,
                        rawSource = f.photoUrl,
                        maxChars = perMemberMaxChars
                    )
                    put(
                        f.userId,
                        buildMap {
                            put("uid", f.userId)
                            put("displayName", f.displayName.ifBlank { "Amigo" })
                            if (fPhoto.isNotBlank()) {
                                put("photoUrl", fPhoto)
                            }
                        }
                    )
                }
            }
            val aiMaps = aiParticipants.distinctBy { it.id }.map { SharedAiParticipant.fromAiProfile(it).toFirestoreMap() }
            val autoTitle = title.trim().ifBlank {
                (distinctFriends.map { it.displayName } + aiParticipants.map { it.displayName() })
                    .joinToString(", ")
                    .take(48)
                    .ifBlank { "Grupo compartido" }
            }
            val summary = (distinctFriends.map { it.displayName } + aiParticipants.map { it.displayName() })
                .joinToString(" • ")
            val roomData = mapOf(
                "chatType" to SharedChatRoom.TYPE_GROUP,
                "title" to autoTitle,
                "memberUids" to memberUids,
                "hiddenForUids" to emptyList<String>(),
                "members" to membersMap,
                "aiParticipants" to aiMaps,
                "createdBy" to myUid,
                "lastMessagePreview" to if (summary.isNotBlank()) "Grupo con $summary" else "Grupo compartido",
                "lastSenderName" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("shared_chats").document(chatId).set(roomData).await()
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.CREATE, path)
            } catch (wrapped: Exception) {
                Result.failure(wrapped)
            }
        }
    }

    suspend fun updateSharedGroupChat(
        context: Context,
        chatId: String,
        title: String,
        friends: List<UserProfileModel>,
        aiParticipants: List<AiProfileEntity>,
        myName: String,
        myPhotoUrl: String?
    ): Result<Unit> {
        val currentUser = Firebase.auth.currentUser ?: return Result.failure(Exception("Inicia sesión con Google"))
        val myUid = currentUser.uid
        val path = "shared_chats/$chatId"
        return try {
            val db = getFirestore(context)
            val docRef = db.collection("shared_chats").document(chatId)
            val distinctFriends = friends.distinctBy { it.userId }.filter { it.userId.isNotBlank() && it.userId != myUid }
            val memberUids = (listOf(myUid) + distinctFriends.map { it.userId }).distinct()
            val myInfo = buildMyMemberInfo(context, myName, myPhotoUrl)
            val perMemberMaxChars = if (distinctFriends.size > 4) 36_000 else 55_000
            val membersMap = buildMap<String, Map<String, Any>> {
                put(myUid, myInfo)
                distinctFriends.forEach { f ->
                    val fPhoto = resolvePortableSharedPhoto(
                        context = context,
                        rawSource = f.photoUrl,
                        maxChars = perMemberMaxChars
                    )
                    put(
                        f.userId,
                        buildMap {
                            put("uid", f.userId)
                            put("displayName", f.displayName.ifBlank { "Amigo" })
                            if (fPhoto.isNotBlank()) {
                                put("photoUrl", fPhoto)
                            }
                        }
                    )
                }
            }
            val aiMaps = aiParticipants.distinctBy { it.id }.map { SharedAiParticipant.fromAiProfile(it).toFirestoreMap() }
            val autoTitle = title.trim().ifBlank {
                (distinctFriends.map { it.displayName } + aiParticipants.map { it.displayName() })
                    .joinToString(", ")
                    .take(48)
                    .ifBlank { "Grupo compartido" }
            }
            docRef.update(
                mapOf(
                    "title" to autoTitle,
                    "memberUids" to memberUids,
                    "members" to membersMap,
                    "aiParticipants" to aiMaps,
                    "hiddenForUids" to emptyList<String>(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.UPDATE, path)
            } catch (wrapped: Exception) {
                Result.failure(wrapped)
            }
        }
    }

    suspend fun sendSharedUserMessage(
        context: Context,
        chatId: String,
        content: String,
        myName: String,
        myPhotoUrl: String?
    ): Result<Unit> {
        val currentUser = Firebase.auth.currentUser ?: return Result.failure(Exception("No autenticado"))
        val trimmed = content.trim()
        if (trimmed.isBlank()) return Result.success(Unit)
        val senderName = myName.trim().ifBlank {
            currentUser.displayName?.trim()?.takeIf { it.isNotBlank() }
                ?: currentUser.email?.substringBefore("@")
                ?: "Usuario"
        }
        val senderPhoto = resolvePortableSharedPhoto(
            context = context,
            rawSource = myPhotoUrl,
            fallbackGoogleUrl = currentUser.photoUrl?.toString(),
            maxChars = 55_000
        )
        val myInfo = buildMap<String, Any> {
            put("uid", currentUser.uid)
            put("displayName", senderName)
            if (senderPhoto.isNotBlank()) put("photoUrl", senderPhoto)
        }
        val path = "shared_chats/$chatId/messages"
        return try {
            val db = getFirestore(context)
            val roomRef = db.collection("shared_chats").document(chatId)
            val msgRef = roomRef.collection("messages").document()
            val msgMap = buildMap<String, Any> {
                put("senderUid", currentUser.uid)
                put("senderType", SharedChatMessage.SENDER_USER)
                put("senderName", senderName)
                put("senderPersonaId", "")
                put("senderAvatarType", "")
                if (senderPhoto.isNotBlank()) put("senderAvatarUrl", senderPhoto)
                put("content", trimmed)
                put("modelUsed", "")
                put("edited", false)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            msgRef.set(msgMap).await()
            roomRef.update(
                mapOf(
                    "hiddenForUids" to emptyList<String>(),
                    "members.${currentUser.uid}" to myInfo,
                    "lastMessagePreview" to "$senderName: ${trimmed.replace('\n', ' ').take(120)}",
                    "lastSenderName" to senderName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.CREATE, path)
            } catch (wrapped: Exception) {
                Result.failure(wrapped)
            }
        }
    }

    suspend fun sendSharedAiMessage(
        context: Context,
        chatId: String,
        aiProfile: AiProfileEntity,
        content: String,
        modelUsed: String
    ): Result<Unit> {
        val currentUser = Firebase.auth.currentUser ?: return Result.failure(Exception("No autenticado"))
        val trimmed = content.trim()
        if (trimmed.isBlank()) return Result.success(Unit)
        val path = "shared_chats/$chatId/messages"
        return try {
            val db = getFirestore(context)
            val roomRef = db.collection("shared_chats").document(chatId)
            val msgRef = roomRef.collection("messages").document()
            val aiName = aiProfile.displayName()
            val remoteAvatar = resolvePortableSharedPhoto(
                context = context,
                rawSource = aiProfile.avatarPath,
                maxChars = 55_000
            )
            val msgMap = buildMap<String, Any> {
                put("senderUid", currentUser.uid)
                put("senderType", SharedChatMessage.SENDER_AI)
                put("senderName", aiName)
                put("senderPersonaId", aiProfile.id)
                put("senderAvatarType", aiProfile.avatarType)
                if (remoteAvatar.isNotBlank()) put("senderAvatarUrl", remoteAvatar)
                put("content", trimmed)
                put("modelUsed", modelUsed)
                put("edited", false)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            msgRef.set(msgMap).await()
            roomRef.update(
                mapOf(
                    "hiddenForUids" to emptyList<String>(),
                    "lastMessagePreview" to "$aiName: ${trimmed.replace('\n', ' ').take(120)}",
                    "lastSenderName" to aiName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.CREATE, path)
            } catch (wrapped: Exception) {
                Result.failure(wrapped)
            }
        }
    }

    suspend fun editSharedMessage(
        context: Context,
        chatId: String,
        messageId: String,
        newContent: String
    ): Result<Unit> {
        val trimmed = newContent.trim()
        if (trimmed.isBlank()) return Result.success(Unit)
        val path = "shared_chats/$chatId/messages/$messageId"
        return try {
            val db = getFirestore(context)
            db.collection("shared_chats").document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "content" to trimmed,
                        "edited" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.UPDATE, path)
            } catch (wrapped: Exception) {
                Result.failure(wrapped)
            }
        }
    }

    suspend fun deleteSharedMessage(
        context: Context,
        chatId: String,
        messageId: String
    ): Result<Unit> {
        val path = "shared_chats/$chatId/messages/$messageId"
        return try {
            val db = getFirestore(context)
            db.collection("shared_chats").document(chatId)
                .collection("messages").document(messageId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.DELETE, path)
            } catch (wrapped: Exception) {
                Result.failure(wrapped)
            }
        }
    }

    suspend fun deleteOrLeaveSharedChat(context: Context, chatId: String): Result<Unit> {
        val currentUser = Firebase.auth.currentUser ?: return Result.failure(Exception("No autenticado"))
        val myUid = currentUser.uid
        val path = "shared_chats/$chatId"
        return try {
            val db = getFirestore(context)
            val docRef = db.collection("shared_chats").document(chatId)
            val snap = docRef.get().await()
            if (!snap.exists()) return Result.success(Unit)
            val chatType = snap.getString("chatType") ?: SharedChatRoom.TYPE_DIRECT
            val memberUids = (snap.get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val hidden = (snap.get("hiddenForUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

            if (chatType == SharedChatRoom.TYPE_GROUP) {
                val remaining = memberUids.filter { it != myUid }
                if (remaining.isEmpty()) {
                    docRef.delete().await()
                } else {
                    docRef.update(
                        mapOf(
                            "memberUids" to remaining,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                val newHidden = (hidden + myUid).distinct()
                if (memberUids.all { newHidden.contains(it) } &&
                    snap.getString("createdBy") == myUid
                ) {
                    docRef.delete().await()
                } else {
                    docRef.update(
                        mapOf(
                            "hiddenForUids" to newHidden,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.DELETE, path)
            } catch (wrapped: Exception) {
                Result.failure(wrapped)
            }
        }
    }

    suspend fun fetchSharedChatsOnce(context: Context): List<SharedChatRoom> = withContext(Dispatchers.IO) {
        val user = Firebase.auth.currentUser ?: return@withContext emptyList()
        val myUid = user.uid
        withTimeoutOrNull(8_000L) {
            runCatching {
                val db = getFirestore(context)
                val snap = db.collection("shared_chats")
                    .whereArrayContains("memberUids", myUid)
                    .get()
                    .await()
                snap.documents
                    .mapNotNull { it.toSharedChatRoom() }
                    .filter { !it.hiddenForUids.contains(myUid) }
                    .sortedByDescending { it.updatedAt }
            }.onFailure { e ->
                if (e is CancellationException) throw e
                Log.e(TAG, "Error fetching shared chats once", e)
            }.getOrNull()
        } ?: emptyList()
    }

    suspend fun fetchSharedAiMessagesOnce(
        context: Context,
        chatId: String,
        limit: Long = 100L
    ): List<SharedChatMessage> = withContext(Dispatchers.IO) {
        if (Firebase.auth.currentUser == null || chatId.isBlank()) return@withContext emptyList()
        withTimeoutOrNull(8_000L) {
            runCatching {
                val db = getFirestore(context)
                val snap = db.collection("shared_chats")
                    .document(chatId)
                    .collection("messages")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(limit)
                    .get()
                    .await()
                snap.documents
                    .mapNotNull { it.toSharedChatMessage(chatId) }
                    .filter { it.isAi && it.content.isNotBlank() }
            }.onFailure { e ->
                if (e is CancellationException) throw e
                Log.e(TAG, "Error fetching shared AI messages for $chatId", e)
            }.getOrNull()
        } ?: emptyList()
    }

    suspend fun fetchAllSearchableProfiles(
        context: Context,
        maxScan: Long = 400L
    ): List<UserProfileModel> = withContext(Dispatchers.IO) {
        if (Firebase.auth.currentUser == null) return@withContext emptyList()
        withTimeoutOrNull(8_000L) {
            runCatching {
                val db = getFirestore(context)
                val snap = db.collection("profiles")
                    .limit(maxScan)
                    .get()
                    .await()
                snap.documents.mapNotNull { doc ->
                    val uid = doc.id.ifBlank { doc.getString("userId").orEmpty() }
                    if (uid.isBlank()) return@mapNotNull null
                    val followers = (doc.get("followersList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    val following = (doc.get("followingList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    val achievements = com.example.data.local.ProfileAchievements.normalizeIds(
                        (doc.get("unlockedAchievements") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    )
                    UserProfileModel(
                        userId = uid,
                        displayName = doc.getString("displayName")?.ifBlank { "Usuario" } ?: "Usuario",
                        username = doc.getString("username").orEmpty(),
                        email = doc.getString("email").orEmpty(),
                        photoUrl = doc.getString("photoUrl"),
                        bannerPath = doc.getString("bannerPath"),
                        aboutForAi = doc.getString("aboutForAi").orEmpty(),
                        followersCount = followers.size,
                        followingCount = following.size,
                        followersList = followers,
                        followingList = following,
                        isDeveloper = doc.getBoolean("isDeveloper") ?: false,
                        unlockedAchievements = achievements
                    )
                }
            }.onFailure { e ->
                if (e is CancellationException) throw e
                Log.e(TAG, "Error fetching searchable profiles", e)
            }.getOrNull()
        } ?: emptyList()
    }

    suspend fun searchProfilesByQuery(
        context: Context,
        queryText: String,
        limit: Int = 25
    ): List<UserProfileModel> {
        val allProfiles = fetchAllSearchableProfiles(context)
        return com.example.data.local.ProfileSearchMatcher.filterAndSort(
            profiles = allProfiles,
            rawQuery = queryText,
            limit = limit
        )
    }

    suspend fun createSocialNotification(
        context: Context,
        recipientUid: String,
        type: String,
        postId: String = "",
        postPreview: String = "",
        commentPreview: String = "",
        actorNameOverride: String? = null,
        actorUsernameOverride: String? = null,
        actorAvatarOverride: String? = null
    ) = withContext(Dispatchers.IO) {
        val currentUser = Firebase.auth.currentUser ?: return@withContext
        val myUid = currentUser.uid
        if (recipientUid.isBlank() || recipientUid == myUid) return@withContext
        if (type !in setOf(SocialNotificationType.LIKE, SocialNotificationType.COMMENT, SocialNotificationType.FOLLOW)) {
            return@withContext
        }
        withTimeoutOrNull(8_000L) {
            runCatching {
                val config = ApiConfigStore(context).configFlow.first()
                val actorName = (actorNameOverride?.takeIf { it.isNotBlank() }
                    ?: config.userName.trim().ifBlank {
                        currentUser.displayName?.trim()?.takeIf { it.isNotBlank() }
                            ?: currentUser.email?.substringBefore("@")
                            ?: "Usuario"
                    }).take(120).ifBlank { "Usuario" }
                val actorUsername = (actorUsernameOverride?.takeIf { it.isNotBlank() }
                    ?: config.userUsername.trim().ifBlank {
                        currentUser.email?.substringBefore("@").orEmpty()
                    }).removePrefix("@").take(60)
                val rawAvatar = actorAvatarOverride?.takeIf { it.isNotBlank() }
                    ?: AvatarStorage.encodeAnyImageToCloudDataUri(
                        context = context,
                        source = config.userAvatarPath,
                        maxDimension = 160,
                        maxChars = 65_000
                    ).orEmpty().ifBlank { currentUser.photoUrl?.toString().orEmpty() }
                val safeAvatar = if (rawAvatar.length <= 150_000) rawAvatar else ""
                val safePostId = postId.trim().take(128)
                val safePostPreview = postPreview.replace('\n', ' ').trim().take(240)
                val safeCommentPreview = commentPreview.replace('\n', ' ').trim().take(240)

                val db = getFirestore(context)
                val notifId = "ntf_${UUID.randomUUID().toString().replace("-", "").take(20)}"
                val payload = mapOf(
                    "type" to type,
                    "actorUid" to myUid,
                    "actorName" to actorName,
                    "actorUsername" to actorUsername,
                    "actorAvatarUrl" to safeAvatar,
                    "postId" to safePostId,
                    "postPreview" to safePostPreview,
                    "commentPreview" to safeCommentPreview,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                db.collection("users")
                    .document(recipientUid)
                    .collection("notifications")
                    .document(notifId)
                    .set(payload)
                    .await()
            }.onFailure { e ->
                if (e is CancellationException) throw e
                Log.w(TAG, "Failed to dispatch social notification ($type -> $recipientUid)", e)
            }
        }
    }

    fun observeSocialNotifications(context: Context): Flow<List<SocialNotification>> = callbackFlow {
        val user = Firebase.auth.currentUser
        if (user == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val db = getFirestore(context)
        val listener = db.collection("users")
            .document(user.uid)
            .collection("notifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(60L)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error observing social notifications", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                    SocialNotification(
                        id = doc.id,
                        type = data["type"] as? String ?: SocialNotificationType.LIKE,
                        actorUid = data["actorUid"] as? String ?: "",
                        actorName = data["actorName"] as? String ?: "Usuario",
                        actorUsername = data["actorUsername"] as? String ?: "",
                        actorAvatarUrl = data["actorAvatarUrl"] as? String ?: "",
                        postId = data["postId"] as? String ?: "",
                        postPreview = data["postPreview"] as? String ?: "",
                        commentPreview = data["commentPreview"] as? String ?: "",
                        read = data["read"] as? Boolean ?: false,
                        createdAt = extractTimestampMillis(data["createdAt"], System.currentTimeMillis())
                    )
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun markSocialNotificationRead(context: Context, notificationId: String) {
        val user = Firebase.auth.currentUser ?: return
        if (notificationId.isBlank()) return
        runCatching {
            getFirestore(context)
                .collection("users")
                .document(user.uid)
                .collection("notifications")
                .document(notificationId)
                .update("read", true)
                .await()
        }.onFailure { e ->
            if (e is CancellationException) throw e
            Log.w(TAG, "Error marking notification $notificationId read", e)
        }
    }

    suspend fun markAllSocialNotificationsRead(context: Context, unreadIds: List<String>) {
        val user = Firebase.auth.currentUser ?: return
        val ids = unreadIds.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return
        runCatching {
            val db = getFirestore(context)
            val colRef = db.collection("users").document(user.uid).collection("notifications")
            ids.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.update(colRef.document(id), "read", true)
                }
                batch.commit().await()
            }
        }.onFailure { e ->
            if (e is CancellationException) throw e
            Log.w(TAG, "Error marking all notifications read", e)
        }
    }
}
