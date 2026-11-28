package com.example.data.local

data class SharedAiMessage(
    val personaName: String = "",
    val content: String = "",
    val role: String = "assistant"
)

data class ForumPost(
    val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorAvatarPath: String? = null,
    val content: String = "",
    val imagePath: String? = null,
    val sharedAiMessage: SharedAiMessage? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val likesCount: Int = 0,
    val likedUserIds: List<String> = emptyList(),
    val commentsCount: Int = 0
)

data class ForumComment(
    val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorAvatarPath: String? = null,
    val content: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val isHighlighted: Boolean = false
)

object SocialNotificationType {
    const val LIKE = "like"
    const val COMMENT = "comment"
    const val FOLLOW = "follow"
}

data class SocialNotification(
    val id: String = "",
    val type: String = SocialNotificationType.LIKE,
    val actorUid: String = "",
    val actorName: String = "",
    val actorUsername: String = "",
    val actorAvatarUrl: String = "",
    val postId: String = "",
    val postPreview: String = "",
    val commentPreview: String = "",
    val read: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

