package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.data.local.UserProfileModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

object FirestoreSyncManager {
    private const val TAG = "FirestoreSync"

    fun getDatabaseId(context: Context): String {
        return try {
            context.getString(com.example.R.string.firestore_database_id)
        } catch (e: Exception) {
            "ai-studio-android-yumechat-48335757-6a97-43f9-873b-7adff362066d"
        }
    }

    fun getFirestore(context: Context) = Firebase.firestore(getDatabaseId(context))

    suspend fun syncUserData(
        context: Context,
        profileName: String,
        avatarPath: String?,
        bannerPath: String?,
        aboutForAi: String
    ) {
        val user = Firebase.auth.currentUser ?: return
        val uid = user.uid
        try {
            val db = getFirestore(context)
            val userRef = db.collection("users").document(uid)
            val profileRef = db.collection("profiles").document(uid)

            val prefMap = mapOf(
                "userName" to profileName,
                "userAvatarPath" to (avatarPath ?: ""),
                "userBannerPath" to (bannerPath ?: ""),
                "userAboutForAi" to aboutForAi,
                "email" to (user.email ?: ""),
                "displayName" to profileName,
                "photoUrl" to (avatarPath ?: ""),
                "updatedAt" to System.currentTimeMillis()
            )
            userRef.collection("preferences").document("config").set(prefMap).await()

            db.runTransaction { transaction ->
                val snapshot = transaction.get(profileRef)
                val followers = (snapshot.get("followersList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val following = (snapshot.get("followingList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

                val publicProfileMap = mapOf(
                    "userId" to uid,
                    "displayName" to profileName,
                    "email" to (user.email ?: ""),
                    "photoUrl" to (avatarPath ?: ""),
                    "bannerPath" to (bannerPath ?: ""),
                    "aboutForAi" to aboutForAi,
                    "followersList" to followers,
                    "followingList" to following,
                    "followersCount" to followers.size,
                    "followingCount" to following.size,
                    "updatedAt" to System.currentTimeMillis()
                )
                transaction.set(profileRef, publicProfileMap, com.google.firebase.firestore.SetOptions.merge())
            }.await()

            Log.d(TAG, "Datos de usuario y perfil social sincronizados en Firestore para UID: $uid")
        } catch (e: Exception) {
            Log.e(TAG, "Error sincronizando datos con Firestore", e)
        }
    }

    suspend fun toggleFollowUser(context: Context, targetUserId: String): Result<Boolean> {
        return try {
            val currentUser = Firebase.auth.currentUser ?: return Result.failure(Exception("No autenticado"))
            val myUid = currentUser.uid
            if (myUid == targetUserId) return Result.failure(Exception("No puedes seguirte a ti mismo"))

            val db = getFirestore(context)
            val myProfileRef = db.collection("profiles").document(myUid)
            val targetProfileRef = db.collection("profiles").document(targetUserId)

            var isNowFollowing = false
            db.runTransaction { transaction ->
                val mySnapshot = transaction.get(myProfileRef)
                val targetSnapshot = transaction.get(targetProfileRef)

                val myFollowing = (mySnapshot.get("followingList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val targetFollowers = (targetSnapshot.get("followersList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

                isNowFollowing = !myFollowing.contains(targetUserId)

                val newMyFollowing = if (isNowFollowing) myFollowing + targetUserId else myFollowing - targetUserId
                val newTargetFollowers = if (isNowFollowing) targetFollowers + myUid else targetFollowers - myUid

                transaction.update(myProfileRef, mapOf(
                    "followingList" to newMyFollowing,
                    "followingCount" to newMyFollowing.size
                ))
                transaction.update(targetProfileRef, mapOf(
                    "followersList" to newTargetFollowers,
                    "followersCount" to newTargetFollowers.size
                ))
            }.await()

            Result.success(isNowFollowing)
        } catch (e: Exception) {
            Result.failure(e)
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
            val mutualUids = followers.intersect(following.toSet()).toList()

            if (mutualUids.isEmpty()) {
                trySend(emptyList())
                return@addSnapshotListener
            }

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val friendsList = mutableListOf<UserProfileModel>()
                    for (fUid in mutualUids) {
                        val fDoc = db.collection("profiles").document(fUid).get().await()
                        if (fDoc.exists()) {
                            val fFollowers = (fDoc.get("followersList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                            val fFollowing = (fDoc.get("followingList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                            friendsList.add(
                                UserProfileModel(
                                    userId = fUid,
                                    displayName = fDoc.getString("displayName") ?: "Amigo",
                                    email = fDoc.getString("email") ?: "",
                                    photoUrl = fDoc.getString("photoUrl"),
                                    bannerPath = fDoc.getString("bannerPath"),
                                    aboutForAi = fDoc.getString("aboutForAi") ?: "",
                                    followersCount = fFollowers.size,
                                    followingCount = fFollowing.size,
                                    followersList = fFollowers,
                                    followingList = fFollowing
                                )
                            )
                        }
                    }
                    trySend(friendsList)
                } catch (e: Exception) {
                    Log.e(TAG, "Error fetching mutual friends profiles", e)
                }
            }
        }
        awaitClose { listener.remove() }
    }
}
