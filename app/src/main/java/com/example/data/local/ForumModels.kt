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
    val authorAvatarPath: String? = null,
    val content: String = "",
    val imagePath: String? = null,
    val sharedAiMessage: SharedAiMessage? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val likesCount: Int = 0,
    val likedUserIds: List<String> = emptyList()
)

data class ForumComment(
    val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorAvatarPath: String? = null,
    val content: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val isHighlighted: Boolean = false
)
