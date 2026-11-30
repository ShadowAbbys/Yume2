package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.local.AvatarStorage
import com.example.data.local.ForumComment
import com.example.data.local.ForumPost
import com.example.data.local.SharedAiMessage
import com.example.data.local.SocialNotificationType
import com.example.data.preferences.ApiConfigStore
import com.example.data.remote.FirestoreSyncManager
import com.example.data.remote.NetworkStatusHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

class ForumRepository(private val context: Context) {
    private val db = FirestoreSyncManager.getFirestore(context)
    private val postsCollection = db.collection("forum_posts")
    private val configStore = ApiConfigStore(context)

    private data class AuthorIdentity(
        val name: String,
        val username: String,
        val avatarPath: String
    )

    private suspend fun resolveAuthorIdentity(user: FirebaseUser): AuthorIdentity = withContext(Dispatchers.IO) {
        val config = configStore.configFlow.first()
        val needsRemoteProfile = config.userName.isBlank() ||
            config.userUsername.isBlank() ||
            (!config.hasUserProfile && config.userAvatarPath.isNullOrBlank())
        val profileDoc = if (needsRemoteProfile) {
            withTimeoutOrNull(2_500L) {
                runCatching {
                    db.collection("profiles").document(user.uid).get().await()
                }.getOrNull()
            }
        } else {
            null
        }

        val resolvedName = config.userName.trim().ifBlank {
            profileDoc?.getString("displayName")?.trim()?.takeIf { it.isNotBlank() }
                ?: user.displayName?.trim()?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")
                ?: "Usuario"
        }
        val resolvedUsername = config.userUsername.trim().removePrefix("@").ifBlank {
            profileDoc?.getString("username")?.trim()?.removePrefix("@").orEmpty()
        }.ifBlank {
            user.email?.substringBefore("@")?.trim().orEmpty()
        }
        val resolvedAvatar = when {
            !config.userAvatarPath.isNullOrBlank() ->
                AvatarStorage.encodeAnyImageToCloudDataUri(
                    context = context,
                    source = config.userAvatarPath,
                    maxDimension = 200,
                    maxChars = 85_000
                ).orEmpty()
            !config.hasUserProfile ->
                profileDoc?.getString("photoUrl")?.takeIf { it.isNotBlank() }
                    ?: user.photoUrl?.toString().orEmpty()
            else ->
                profileDoc?.getString("photoUrl")?.takeIf { it.isNotBlank() }.orEmpty()
        }
        AuthorIdentity(
            name = resolvedName,
            username = resolvedUsername,
            avatarPath = resolvedAvatar
        )
    }

    private fun mapFriendlyPostError(error: Exception): Exception {
        if (error is FirebaseFirestoreException) {
            return when (error.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED,
                FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                    Exception("Inicia sesión con Google en Mi Perfil para publicar.")
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                    Exception("No se pudo conectar con el servidor. Revisa tu internet.")
                FirebaseFirestoreException.Code.INVALID_ARGUMENT ->
                    Exception("La publicación o la imagen excede el tamaño permitido.")
                else ->
                    Exception(error.localizedMessage ?: "Error de conexión al publicar.")
            }
        }
        return error
    }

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
                        authorUsername = data["authorUsername"] as? String ?: "",
                        authorAvatarPath = data["authorAvatarPath"] as? String,
                        content = data["content"] as? String ?: "",
                        imagePath = data["imagePath"] as? String,
                        sharedAiMessage = sharedAiMsg,
                        createdAt = (data["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                        likesCount = (data["likesCount"] as? Number)?.toInt() ?: 0,
                        likedUserIds = (data["likedUserIds"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                        commentsCount = ((data["commentsCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0)
                    )
                } ?: emptyList()
                trySend(posts)
            }
        awaitClose { subscription.remove() }
    }

    suspend fun getPostById(postId: String): ForumPost? = withContext(Dispatchers.IO) {
        if (postId.isBlank()) return@withContext null
        runCatching {
            val doc = postsCollection.document(postId).get().await()
            val data = doc.data ?: return@runCatching null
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
                authorUsername = data["authorUsername"] as? String ?: "",
                authorAvatarPath = data["authorAvatarPath"] as? String,
                content = data["content"] as? String ?: "",
                imagePath = data["imagePath"] as? String,
                sharedAiMessage = sharedAiMsg,
                createdAt = (data["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                likesCount = (data["likesCount"] as? Number)?.toInt() ?: 0,
                likedUserIds = (data["likedUserIds"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                commentsCount = ((data["commentsCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0)
            )
        }.getOrNull()
    }

    suspend fun createPost(
        content: String,
        imagePath: String?,
        sharedAiMessage: SharedAiMessage?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val user = Firebase.auth.currentUser
                ?: return@withContext Result.failure(Exception("Inicia sesión con Google en Mi Perfil para publicar."))
            if (NetworkStatusHelper.isOffline(context)) {
                return@withContext Result.failure(Exception("Sin conexión a internet. Conéctate para publicar."))
            }

            val author = resolveAuthorIdentity(user)
            val trimmedContent = content.trim()
            val textOverhead = trimmedContent.length +
                (sharedAiMessage?.content?.length ?: 0) +
                (sharedAiMessage?.personaName?.length ?: 0) +
                author.name.length +
                author.username.length
            val avatarSize = author.avatarPath.length
            val remainingImageBudget = (720_000 - avatarSize - textOverhead).coerceIn(120_000, 480_000)

            val encodedPostImage = if (!imagePath.isNullOrBlank()) {
                val encoded = AvatarStorage.encodeAnyImageToCloudDataUri(
                    context = context,
                    source = imagePath,
                    maxDimension = 1024,
                    maxChars = remainingImageBudget
                )
                if (encoded.isNullOrBlank()) {
                    return@withContext Result.failure(Exception("No se pudo procesar la imagen seleccionada."))
                }
                encoded
            } else {
                null
            }

            val newDocRef = postsCollection.document()
            val map = mutableMapOf<String, Any>(
                "authorId" to user.uid,
                "authorName" to author.name,
                "authorUsername" to author.username,
                "authorAvatarPath" to author.avatarPath,
                "content" to trimmedContent,
                "createdAt" to System.currentTimeMillis(),
                "likesCount" to 0,
                "likedUserIds" to emptyList<String>(),
                "commentsCount" to 0
            )
            if (!encodedPostImage.isNullOrBlank()) {
                map["imagePath"] = encodedPostImage
            }
            if (sharedAiMessage != null) {
                map["sharedAiMessage"] = mapOf(
                    "personaName" to sharedAiMessage.personaName,
                    "content" to sharedAiMessage.content,
                    "role" to sharedAiMessage.role
                )
            }
            withTimeout(15_000L) {
                newDocRef.set(map).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("ForumRepository", "Error creating post", e)
            Result.failure(mapFriendlyPostError(e))
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        return try {
            postsCollection.document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleLike(postId: String): Result<Unit> {
        return try {
            val user = Firebase.auth.currentUser
                ?: return Result.failure(Exception("Inicia sesión con Google en Mi Perfil para dar me gusta."))
            val docRef = postsCollection.document(postId)
            var didLike = false
            var postAuthorId = ""
            var postPreview = ""
            db.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                postAuthorId = snapshot.getString("authorId").orEmpty()
                val rawContent = snapshot.getString("content").orEmpty()
                val aiQuote = (snapshot.get("sharedAiMessage") as? Map<*, *>)?.get("content") as? String ?: ""
                postPreview = rawContent.ifBlank { aiQuote }
                val rawList = snapshot.get("likedUserIds") as? List<*>
                val likedList: List<String> = rawList?.mapNotNull { it as? String } ?: emptyList()
                didLike = !likedList.contains(user.uid)
                val newList: List<String> = if (didLike) {
                    likedList + user.uid
                } else {
                    likedList.filter { it != user.uid }
                }
                transaction.update(docRef, mapOf(
                    "likedUserIds" to newList,
                    "likesCount" to newList.size
                ))
            }.await()

            if (didLike && postAuthorId.isNotBlank() && postAuthorId != user.uid) {
                FirestoreSyncManager.createSocialNotification(
                    context = context,
                    recipientUid = postAuthorId,
                    type = SocialNotificationType.LIKE,
                    postId = postId,
                    postPreview = postPreview
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("ForumRepository", "Error toggling like on $postId", e)
            Result.failure(mapFriendlyPostError(e))
        }
    }

    fun observeComments(postId: String): Flow<List<ForumComment>> = callbackFlow {
        val subscription = postsCollection.document(postId).collection("comments")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("ForumRepository", "Error observing comments for $postId", error)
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
                        authorUsername = data["authorUsername"] as? String ?: "",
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

    suspend fun addComment(postId: String, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val trimmed = content.trim()
            if (trimmed.isBlank()) {
                return@withContext Result.failure(Exception("Escribe un comentario antes de enviar."))
            }
            val user = Firebase.auth.currentUser
                ?: return@withContext Result.failure(Exception("Inicia sesión con Google en Mi Perfil para comentar."))
            if (NetworkStatusHelper.isOffline(context)) {
                return@withContext Result.failure(Exception("Sin conexión a internet. Conéctate para comentar."))
            }

            val postSnap = postsCollection.document(postId).get().await()
            val postAuthorId = postSnap.getString("authorId").orEmpty()
            val config = configStore.configFlow.first()
            if (config.blockedUserIds.contains(postAuthorId)) {
                return@withContext Result.failure(Exception("No puedes comentar en esta publicación debido a restricciones de bloqueo."))
            }
            if (postAuthorId.isNotBlank() && postAuthorId != user.uid) {
                val authorDoc = db.collection("profiles").document(postAuthorId).get().await()
                val authorBlockedList = (authorDoc.get("blockedUserIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                if (authorBlockedList.contains(user.uid)) {
                    return@withContext Result.failure(Exception("No puedes comentar en esta publicación debido a restricciones de bloqueo."))
                }
            }
            val author = resolveAuthorIdentity(user)
            val commentsRef = postsCollection.document(postId).collection("comments").document()
            val map = mapOf(
                "authorId" to user.uid,
                "authorName" to author.name,
                "authorUsername" to author.username,
                "authorAvatarPath" to author.avatarPath,
                "content" to trimmed,
                "createdAt" to System.currentTimeMillis(),
                "isHighlighted" to false
            )
            withTimeout(15_000L) {
                commentsRef.set(map).await()
            }
            runCatching {
                val postSnap = postsCollection.document(postId).get().await()
                postsCollection.document(postId)
                    .update("commentsCount", FieldValue.increment(1L))
                    .await()
                val postAuthorId = postSnap.getString("authorId").orEmpty()
                val rawContent = postSnap.getString("content").orEmpty()
                val aiQuote = (postSnap.get("sharedAiMessage") as? Map<*, *>)?.get("content") as? String ?: ""
                val postPreview = rawContent.ifBlank { aiQuote }
                if (postAuthorId.isNotBlank() && postAuthorId != user.uid) {
                    FirestoreSyncManager.createSocialNotification(
                        context = context,
                        recipientUid = postAuthorId,
                        type = SocialNotificationType.COMMENT,
                        postId = postId,
                        postPreview = postPreview,
                        commentPreview = trimmed,
                        actorNameOverride = author.name,
                        actorUsernameOverride = author.username,
                        actorAvatarOverride = author.avatarPath
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("ForumRepository", "Error adding comment to $postId", e)
            Result.failure(mapFriendlyPostError(e))
        }
    }

    suspend fun deleteComment(postId: String, commentId: String): Result<Unit> {
        return try {
            postsCollection.document(postId).collection("comments").document(commentId).delete().await()
            runCatching {
                db.runTransaction { tx ->
                    val postRef = postsCollection.document(postId)
                    val snap = tx.get(postRef)
                    val current = (snap.getLong("commentsCount") ?: 0L)
                    tx.update(postRef, "commentsCount", (current - 1L).coerceAtLeast(0L))
                }.await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("ForumRepository", "Error deleting comment $commentId on $postId", e)
            Result.failure(mapFriendlyPostError(e))
        }
    }

    suspend fun toggleHighlightComment(postId: String, commentId: String, currentHighlighted: Boolean): Result<Unit> {
        return try {
            postsCollection.document(postId).collection("comments").document(commentId)
                .update("isHighlighted", !currentHighlighted).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("ForumRepository", "Error highlighting comment $commentId on $postId", e)
            Result.failure(mapFriendlyPostError(e))
        }
    }
}
