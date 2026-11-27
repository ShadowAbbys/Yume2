package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.local.ForumComment
import com.example.data.local.ForumPost
import com.example.data.local.SharedAiMessage
import com.example.data.remote.FirestoreSyncManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class ForumRepository(private val context: Context) {
    private val db = FirestoreSyncManager.getFirestore(context)
    private val postsCollection = db.collection("forum_posts")

    fun observePosts(): Flow<List<ForumPost>> = callbackFlow {
        val subscription = postsCollection
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("ForumRepository", "Error observing forum posts", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val posts = snapshot?.documents?.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    val sharedMsgMap = data["sharedAiMessage"] as? Map<*, *>
                    val sharedAiMsg = sharedMsgMap?.let {
                        SharedAiMessage(
                            personaName = it["personaName"] as? String ?: "",
                            content = it["content"] as? String ?: "",
                            role = it["role"] as? String ?: "assistant"
                        )
                    }
                    ForumPost(
                        id = doc.id,
                        authorId = data["authorId"] as? String ?: "",
                        authorName = data["authorName"] as? String ?: "Anónimo",
                        authorAvatarPath = data["authorAvatarPath"] as? String,
                        content = data["content"] as? String ?: "",
                        imagePath = data["imagePath"] as? String,
                        sharedAiMessage = sharedAiMsg,
                        createdAt = (data["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                        likesCount = (data["likesCount"] as? Number)?.toInt() ?: 0,
                        likedUserIds = (data["likedUserIds"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    )
                } ?: emptyList()
                trySend(posts)
            }
        awaitClose { subscription.remove() }
    }

    suspend fun createPost(
        content: String,
        imagePath: String?,
        sharedAiMessage: SharedAiMessage?
    ): Result<Unit> {
        return try {
            val user = Firebase.auth.currentUser ?: return Result.failure(Exception("Usuario no autenticado"))
            val newDocRef = postsCollection.document()
            val map = mutableMapOf<String, Any>(
                "authorId" to user.uid,
                "authorName" to (user.displayName ?: user.email?.substringBefore("@") ?: "Usuario"),
                "authorAvatarPath" to (user.photoUrl?.toString() ?: ""),
                "content" to content,
                "createdAt" to System.currentTimeMillis(),
                "likesCount" to 0,
                "likedUserIds" to emptyList<String>()
            )
            if (!imagePath.isNullOrBlank()) {
                map["imagePath"] = imagePath
            }
            if (sharedAiMessage != null) {
                map["sharedAiMessage"] = mapOf(
                    "personaName" to sharedAiMessage.personaName,
                    "content" to sharedAiMessage.content,
                    "role" to sharedAiMessage.role
                )
            }
            newDocRef.set(map).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("ForumRepository", "Error creating post", e)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        return try {
            postsCollection.document(postId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleLike(postId: String): Result<Unit> {
        return try {
            val user = Firebase.auth.currentUser ?: return Result.failure(Exception("No autenticado"))
            val docRef = postsCollection.document(postId)
            db.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                val rawList = snapshot.get("likedUserIds") as? List<*>
                val likedList: List<String> = rawList?.mapNotNull { it as? String } ?: emptyList()
                val newList: List<String> = if (likedList.contains(user.uid)) {
                    likedList.filter { it != user.uid }
                } else {
                    likedList + user.uid
                }
                transaction.update(docRef, mapOf(
                    "likedUserIds" to newList,
                    "likesCount" to newList.size
                ))
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeComments(postId: String): Flow<List<ForumComment>> = callbackFlow {
        val subscription = postsCollection.document(postId).collection("comments")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val comments = snapshot?.documents?.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    ForumComment(
                        id = doc.id,
                        postId = postId,
                        authorId = data["authorId"] as? String ?: "",
                        authorName = data["authorName"] as? String ?: "Anónimo",
                        authorAvatarPath = data["authorAvatarPath"] as? String,
                        content = data["content"] as? String ?: "",
                        createdAt = (data["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                        isHighlighted = data["isHighlighted"] as? Boolean ?: false
                    )
                } ?: emptyList()
                trySend(comments)
            }
        awaitClose { subscription.remove() }
    }

    suspend fun addComment(postId: String, content: String): Result<Unit> {
        return try {
            val user = Firebase.auth.currentUser ?: return Result.failure(Exception("No autenticado"))
            val commentsRef = postsCollection.document(postId).collection("comments").document()
            val map = mapOf(
                "authorId" to user.uid,
                "authorName" to (user.displayName ?: user.email?.substringBefore("@") ?: "Usuario"),
                "authorAvatarPath" to (user.photoUrl?.toString() ?: ""),
                "content" to content,
                "createdAt" to System.currentTimeMillis(),
                "isHighlighted" to false
            )
            commentsRef.set(map).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteComment(postId: String, commentId: String): Result<Unit> {
        return try {
            postsCollection.document(postId).collection("comments").document(commentId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleHighlightComment(postId: String, commentId: String, currentHighlighted: Boolean): Result<Unit> {
        return try {
            postsCollection.document(postId).collection("comments").document(commentId)
                .update("isHighlighted", !currentHighlighted).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
