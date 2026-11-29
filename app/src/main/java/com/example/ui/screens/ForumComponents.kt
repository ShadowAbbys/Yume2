package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.AvatarStorage
import com.example.data.local.ForumComment
import com.example.data.local.ForumPost
import com.example.data.local.SharedAiMessage
import com.example.data.local.UserProfileModel
import com.example.data.preferences.ApiConfig
import com.example.data.remote.FirestoreSyncManager
import com.example.data.repository.ForumRepository
import com.example.ui.components.DeveloperVerifiedBadge
import com.example.ui.components.ForumForwardAiSheet
import com.example.ui.components.UserAvatar
import com.example.ui.components.resolveComposeImageModel
import com.example.ui.theme.NexoThemeTokens
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun formatRelativeForumTime(createdAt: Long): String {
    val diff = (System.currentTimeMillis() - createdAt).coerceAtLeast(0L)
    val minutes = diff / 60_000L
    val hours = diff / 3_600_000L
    val days = diff / 86_400_000L
    return when {
        minutes < 1L -> "ahora"
        minutes < 60L -> "${minutes}m"
        hours < 24L -> "${hours}h"
        days < 7L -> "${days}d"
        else -> SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(createdAt))
    }
}

@Composable
fun ForumPostCard(
    post: ForumPost,
    currentUserId: String,
    authorProfile: UserProfileModel? = null,
    currentConfig: ApiConfig = ApiConfig(),
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onDeletePost: () -> Unit,
    onUserClick: ((String) -> Unit)? = null,
    onImageClick: ((String) -> Unit)? = null,
    showFeaturedBadge: Boolean = false,
    useCardContainer: Boolean = false
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val extended = NexoThemeTokens.colors
    val isOwner = post.authorId == currentUserId && currentUserId.isNotBlank()
    var showMenu by remember { mutableStateOf(false) }
    val relativeTime = remember(post.createdAt) { formatRelativeForumTime(post.createdAt) }
    val isLiked = post.likedUserIds.contains(currentUserId)

    val resolvedAuthorName = when {
        isOwner && currentConfig.userName.isNotBlank() -> currentConfig.userName
        !authorProfile?.displayName.isNullOrBlank() -> authorProfile!!.displayName
        else -> post.authorName.ifBlank { "Usuario" }
    }
    val resolvedAuthorUsername = when {
        isOwner && currentConfig.userUsername.isNotBlank() -> currentConfig.userUsername
        !authorProfile?.username.isNullOrBlank() -> authorProfile!!.username
        else -> post.authorUsername
    }.trim().removePrefix("@")
    val resolvedAuthorAvatar = when {
        isOwner && !currentConfig.userAvatarPath.isNullOrBlank() -> currentConfig.userAvatarPath
        authorProfile != null -> authorProfile.photoUrl?.takeIf { it.isNotBlank() }
        else -> post.authorAvatarPath?.takeIf { it.isNotBlank() }
    }

    val shareText = remember(post.content, post.sharedAiMessage, resolvedAuthorName) {
        buildString {
            append("$resolvedAuthorName: ")
            if (post.content.isNotBlank()) append(post.content)
            post.sharedAiMessage?.let { shared ->
                if (post.content.isNotBlank()) append("\n\n")
                append("✨ ${shared.personaName}: \"${shared.content}\"")
            }
        }
    }

    val containerModifier = if (useCardContainer) {
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onCommentClick)
    } else {
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onCommentClick)
    }

    val postBody: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .then(
                            if (onUserClick != null && post.authorId.isNotBlank()) {
                                Modifier.clickable { onUserClick(post.authorId) }
                            } else Modifier
                        )
                ) {
                    UserAvatar(
                        avatarPath = resolvedAuthorAvatar,
                        photoUrl = resolvedAuthorAvatar,
                        userName = resolvedAuthorName,
                        size = 44.dp
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (showFeaturedBadge) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Destacado en la comunidad",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Twitter-style Author Header Row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .then(
                                    if (onUserClick != null && post.authorId.isNotBlank()) {
                                        Modifier.clickable { onUserClick(post.authorId) }
                                    } else Modifier
                                )
                        ) {
                            Text(
                                text = resolvedAuthorName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val isAuthorDeveloper = (isOwner && currentConfig.isDeveloperMode) ||
                                (authorProfile?.isDeveloper == true)
                            if (isAuthorDeveloper) {
                                DeveloperVerifiedBadge(
                                    displayName = resolvedAuthorName,
                                    iconSize = 16.dp
                                )
                            }
                            if (resolvedAuthorUsername.isNotBlank()) {
                                Text(
                                    text = "@$resolvedAuthorUsername",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                            Text(
                                text = "· $relativeTime",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.MoreHoriz,
                                    contentDescription = "Opciones",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                if (onUserClick != null && post.authorId.isNotBlank()) {
                                    DropdownMenuItem(
                                        text = { Text("Ver perfil") },
                                        onClick = {
                                            showMenu = false
                                            onUserClick(post.authorId)
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Person, contentDescription = null)
                                        }
                                    )
                                }
                                if (shareText.isNotBlank()) {
                                    DropdownMenuItem(
                                        text = { Text("Copiar texto") },
                                        onClick = {
                                            showMenu = false
                                            clipboard.setText(AnnotatedString(shareText))
                                            Toast.makeText(context, "Copiado al portapapeles", Toast.LENGTH_SHORT).show()
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                        }
                                    )
                                }
                                if (isOwner) {
                                    DropdownMenuItem(
                                        text = { Text("Eliminar publicación", color = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            showMenu = false
                                            onDeletePost()
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Tweet Text
                    if (post.content.isNotBlank()) {
                        Text(
                            text = post.content,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Quote-Tweet style Shared AI Message
                    post.sharedAiMessage?.let { shared ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, extended.subtleBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer)
                                    ) {
                                        Icon(
                                            Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                    Text(
                                        text = shared.personaName.ifBlank { "IA" },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "IA",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = shared.content,
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Attached Image
                    if (!post.imagePath.isNullOrBlank()) {
                        val postImageModel = remember(post.imagePath) {
                            resolveComposeImageModel(post.imagePath)
                        }
                        var imageLoadFailed by remember(post.imagePath) { mutableStateOf(false) }
                        if (postImageModel != null && !imageLoadFailed) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(0.8.dp, extended.subtleBorder),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(215.dp)
                                    .padding(top = 2.dp)
                                    .then(
                                        if (onImageClick != null) {
                                            Modifier.clickable { onImageClick(post.imagePath) }
                                        } else Modifier
                                    )
                            ) {
                                AsyncImage(
                                    model = postImageModel,
                                    contentDescription = "Imagen de la publicación",
                                    contentScale = ContentScale.Crop,
                                    onError = { imageLoadFailed = true },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.BrokenImage,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Imagen no disponible",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Twitter-style Bottom Action Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, end = 24.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TwitterEngagementButton(
                            icon = Icons.Rounded.ChatBubbleOutline,
                            countText = if (post.commentsCount > 0) "${post.commentsCount}" else "",
                            contentDescription = "Comentar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = onCommentClick,
                            modifier = Modifier.testTag("forum_comment_button_${post.id}")
                        )

                        TwitterEngagementButton(
                            icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            countText = if (post.likesCount > 0) "${post.likesCount}" else "",
                            contentDescription = "Me gusta",
                            tint = if (isLiked) Color(0xFFE91E63) else MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = onLikeClick,
                            modifier = Modifier.testTag("forum_like_button_${post.id}")
                        )

                        TwitterEngagementButton(
                            icon = Icons.Rounded.Share,
                            countText = "",
                            contentDescription = "Compartir",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = {
                                if (shareText.isNotBlank()) {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Compartir publicación"))
                                }
                            },
                            modifier = Modifier.testTag("forum_share_button_${post.id}")
                        )
                    }
                }
            }

            if (!useCardContainer) {
                HorizontalDivider(
                    thickness = 0.7.dp,
                    color = extended.subtleBorder.copy(alpha = 0.6f)
                )
            }
        }
    }

    if (useCardContainer) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extended.subtleBorder),
            modifier = containerModifier
        ) {
            postBody()
        }
    } else {
        Box(modifier = containerModifier) {
            postBody()
        }
    }
}

@Composable
private fun TwitterEngagementButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    countText: String,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        if (countText.isNotBlank()) {
            Text(
                text = countText,
                style = MaterialTheme.typography.labelMedium,
                color = tint
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateForumPostDialog(
    isAuthenticated: Boolean = true,
    isOfflineNano: Boolean = false,
    onOpenProfileAuth: () -> Unit = {},
    onDismiss: () -> Unit,
    onSubmit: suspend (content: String, imagePath: String?, sharedAiMessage: SharedAiMessage?) -> Result<Unit>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var content by remember { mutableStateOf("") }
    var imagePath by remember { mutableStateOf<String?>(null) }
    var sharedMessageText by remember { mutableStateOf("") }
    var sharedPersonaName by remember { mutableStateOf("") }
    var sharedChatTitle by remember { mutableStateOf("") }
    var showAiPicker by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val previous = imagePath
                val copied = AvatarStorage.copyPickedChatImageToInternal(
                    context = context,
                    sourceUri = uri,
                    maxDimension = 1280
                )
                imagePath = copied ?: uri.toString()
                submitError = null
                if (previous != null && previous != imagePath) {
                    AvatarStorage.deleteChatImageIfOwned(previous)
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (!isSubmitting) {
                val pendingFile = imagePath
                if (pendingFile != null) {
                    scope.launch { AvatarStorage.deleteChatImageIfOwned(pendingFile) }
                }
                onDismiss()
            }
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Nueva publicación",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (!isAuthenticated) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = "Inicia sesión con Google en tu perfil para poder publicar en el foro.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onOpenProfileAuth) {
                            Text("Conectar")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = content,
                onValueChange = {
                    content = it
                    submitError = null
                },
                label = if (sharedMessageText.isNotBlank()) {
                    { Text("Tu comentario sobre este mensaje") }
                } else null,
                placeholder = {
                    Text(
                        if (sharedMessageText.isNotBlank()) {
                            "Añade un comentario sobre lo que dijo ${sharedPersonaName.ifBlank { "la IA" }}..."
                        } else {
                            "¿Qué está pasando? Comparte algo con la comunidad..."
                        }
                    )
                },
                minLines = 3,
                maxLines = 6,
                enabled = !isSubmitting,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_forum_post_content_input")
            )

            if (!imagePath.isNullOrBlank()) {
                val previewModel = remember(imagePath) { resolveComposeImageModel(imagePath) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                ) {
                    AsyncImage(
                        model = previewModel ?: imagePath,
                        contentDescription = "Vista previa de imagen",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    IconButton(
                        onClick = {
                            val removed = imagePath
                            imagePath = null
                            if (removed != null) {
                                scope.launch { AvatarStorage.deleteChatImageIfOwned(removed) }
                            }
                        },
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f), CircleShape)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Quitar imagen", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (sharedMessageText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = buildString {
                                    append("Mensaje de ")
                                    append(sharedPersonaName.ifBlank { "IA" })
                                    if (sharedChatTitle.isNotBlank()) {
                                        append(" • $sharedChatTitle")
                                    }
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = sharedMessageText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = {
                                sharedMessageText = ""
                                sharedPersonaName = ""
                                sharedChatTitle = ""
                            },
                            enabled = !isSubmitting
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Quitar mensaje compartido", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Imagen")
                }

                OutlinedButton(
                    onClick = { showAiPicker = true },
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("create_forum_post_share_ai_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (sharedMessageText.isNotBlank()) "Cambiar IA" else "Compartir IA")
                }
            }

            submitError?.let { errorText ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            Button(
                onClick = {
                    val hasBody = content.isNotBlank() || !imagePath.isNullOrBlank() || sharedMessageText.isNotBlank()
                    if (!hasBody) {
                        submitError = "Escribe un mensaje, elige una imagen o comparte una frase de IA."
                        return@Button
                    }
                    if (!isSubmitting) {
                        isSubmitting = true
                        submitError = null
                        val sharedMsg = if (sharedMessageText.isNotBlank()) {
                            SharedAiMessage(personaName = sharedPersonaName, content = sharedMessageText)
                        } else null
                        scope.launch {
                            val result = onSubmit(content, imagePath, sharedMsg)
                            isSubmitting = false
                            if (result.isSuccess) {
                                imagePath?.let { AvatarStorage.deleteChatImageIfOwned(it) }
                            } else {
                                val msg = result.exceptionOrNull()?.message ?: "Error al crear la publicación"
                                submitError = msg
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
                enabled = !isSubmitting && isAuthenticated,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Publicando...", fontWeight = FontWeight.Bold)
                } else {
                    Text("Publicar", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showAiPicker) {
        ForumForwardAiSheet(
            isOfflineNano = isOfflineNano,
            onSelectMessage = { picked ->
                sharedMessageText = picked.content
                sharedPersonaName = picked.personaName.ifBlank { "IA" }
                sharedChatTitle = picked.chatTitle
                submitError = null
                showAiPicker = false
            },
            onDismiss = { showAiPicker = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForumPostDetailSheet(
    post: ForumPost,
    currentUserId: String,
    currentConfig: ApiConfig = ApiConfig(),
    authorProfiles: Map<String, UserProfileModel> = emptyMap(),
    forumRepository: ForumRepository,
    onOpenProfileAuth: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val extended = NexoThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val commentFocusRequester = remember { FocusRequester() }
    var comments by remember { mutableStateOf<List<ForumComment>>(emptyList()) }
    var resolvedProfiles by remember(authorProfiles) { mutableStateOf(authorProfiles) }
    var commentInput by remember { mutableStateOf("") }
    var isSendingComment by remember { mutableStateOf(false) }
    var commentError by remember { mutableStateOf<String?>(null) }
    val isAuthenticated = currentUserId.isNotBlank()
    val isPostOwner = isAuthenticated && post.authorId == currentUserId

    LaunchedEffect(post.id, currentUserId) {
        forumRepository.observeComments(post.id).collectLatest { list ->
            comments = list
        }
    }

    LaunchedEffect(comments, authorProfiles) {
        val missingUids = comments
            .map { it.authorId }
            .filter { it.isNotBlank() && !resolvedProfiles.containsKey(it) }
            .distinct()
        if (missingUids.isNotEmpty()) {
            val fetched = FirestoreSyncManager.fetchProfilesByIds(context, missingUids)
            if (fetched.isNotEmpty()) {
                resolvedProfiles = resolvedProfiles + fetched.associateBy { it.userId }
            }
        }
    }

    fun submitComment() {
        if (isSendingComment) return
        if (!isAuthenticated) {
            val msg = "Inicia sesión con Google en Mi Perfil para comentar."
            commentError = msg
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            return
        }
        val text = commentInput.trim()
        if (text.isBlank()) {
            commentError = "Escribe una respuesta antes de enviar."
            runCatching { commentFocusRequester.requestFocus() }
            return
        }
        isSendingComment = true
        commentError = null
        scope.launch {
            val result = forumRepository.addComment(post.id, text)
            isSendingComment = false
            if (result.isSuccess) {
                commentInput = ""
                commentError = null
            } else {
                val msg = result.exceptionOrNull()?.message ?: "No se pudo enviar el comentario."
                commentError = msg
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.fillMaxHeight(0.92f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hilo",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cerrar")
                }
            }

            HorizontalDivider(thickness = 0.7.dp, color = extended.subtleBorder.copy(alpha = 0.6f))

            if (!isAuthenticated) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = "Inicia sesión con Google en tu perfil para responder.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onOpenProfileAuth) {
                            Text("Conectar")
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f)
            ) {
                item {
                    ForumPostCard(
                        post = post,
                        currentUserId = currentUserId,
                        authorProfile = resolvedProfiles[post.authorId],
                        currentConfig = currentConfig,
                        onLikeClick = {
                            scope.launch {
                                val res = forumRepository.toggleLike(post.id)
                                if (res.isFailure) {
                                    val msg = res.exceptionOrNull()?.message ?: "Error al dar me gusta"
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onCommentClick = {
                            runCatching { commentFocusRequester.requestFocus() }
                        },
                        onDeletePost = {
                            scope.launch {
                                val res = forumRepository.deletePost(post.id)
                                if (res.isSuccess) {
                                    Toast.makeText(context, "Publicación eliminada", Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                } else {
                                    val msg = res.exceptionOrNull()?.message ?: "No se pudo eliminar la publicación"
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                }

                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "${comments.size} Respuestas",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${post.likesCount} Me gusta",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(thickness = 0.7.dp, color = extended.subtleBorder.copy(alpha = 0.6f))
                }

                if (comments.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp, horizontal = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Sé el primero en responder a esta publicación.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(comments, key = { it.id }) { comment ->
                        ForumCommentItem(
                            comment = comment,
                            currentUserId = currentUserId,
                            isPostOwner = isPostOwner,
                            authorProfile = resolvedProfiles[comment.authorId],
                            currentConfig = currentConfig,
                            onDelete = {
                                scope.launch {
                                    val res = forumRepository.deleteComment(post.id, comment.id)
                                    if (res.isSuccess) {
                                        Toast.makeText(context, "Respuesta eliminada", Toast.LENGTH_SHORT).show()
                                    } else {
                                        val msg = res.exceptionOrNull()?.message ?: "No se pudo eliminar la respuesta"
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            onToggleHighlight = {
                                scope.launch {
                                    val res = forumRepository.toggleHighlightComment(post.id, comment.id, comment.isHighlighted)
                                    if (res.isFailure) {
                                        val msg = res.exceptionOrNull()?.message ?: "No se pudo actualizar la respuesta"
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                    }
                }
            }

            commentError?.let { errorText ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            HorizontalDivider(thickness = 0.7.dp, color = extended.subtleBorder.copy(alpha = 0.6f))

            // Comment input bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = commentInput,
                    onValueChange = {
                        commentInput = it
                        commentError = null
                    },
                    placeholder = { Text("Postea tu respuesta...") },
                    shape = RoundedCornerShape(24.dp),
                    enabled = !isSendingComment,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submitComment() }),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(commentFocusRequester)
                        .testTag("forum_comment_input"),
                    singleLine = true
                )
                IconButton(
                    onClick = { submitComment() },
                    enabled = !isSendingComment,
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            if (commentInput.isNotBlank() && isAuthenticated) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            },
                            CircleShape
                        )
                        .testTag("forum_send_comment_button")
                ) {
                    if (isSendingComment) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            Icons.Rounded.Send,
                            contentDescription = "Enviar",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ForumCommentItem(
    comment: ForumComment,
    currentUserId: String,
    isPostOwner: Boolean,
    authorProfile: UserProfileModel? = null,
    currentConfig: ApiConfig = ApiConfig(),
    onDelete: () -> Unit,
    onToggleHighlight: () -> Unit
) {
    val extended = NexoThemeTokens.colors
    val isCommentOwner = comment.authorId == currentUserId && currentUserId.isNotBlank()
    val canModerate = isPostOwner || isCommentOwner
    var showMenu by remember { mutableStateOf(false) }
    val relativeTime = remember(comment.createdAt) { formatRelativeForumTime(comment.createdAt) }

    val resolvedName = when {
        isCommentOwner && currentConfig.userName.isNotBlank() -> currentConfig.userName
        !authorProfile?.displayName.isNullOrBlank() -> authorProfile!!.displayName
        else -> comment.authorName.ifBlank { "Usuario" }
    }
    val resolvedUsername = when {
        isCommentOwner && currentConfig.userUsername.isNotBlank() -> currentConfig.userUsername
        !authorProfile?.username.isNullOrBlank() -> authorProfile!!.username
        else -> comment.authorUsername
    }.trim().removePrefix("@")
    val resolvedAvatar = when {
        isCommentOwner && !currentConfig.userAvatarPath.isNullOrBlank() -> currentConfig.userAvatarPath
        authorProfile != null -> authorProfile.photoUrl?.takeIf { it.isNotBlank() }
        else -> comment.authorAvatarPath?.takeIf { it.isNotBlank() }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (comment.isHighlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.18f)
                else Color.Transparent
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            UserAvatar(
                avatarPath = resolvedAvatar,
                photoUrl = resolvedAvatar,
                userName = resolvedName,
                size = 34.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = resolvedName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val isCommentDeveloper = (isCommentOwner && currentConfig.isDeveloperMode) ||
                        (authorProfile?.isDeveloper == true)
                    if (isCommentDeveloper) {
                        DeveloperVerifiedBadge(
                            displayName = resolvedName,
                            iconSize = 15.dp
                        )
                    }
                    if (resolvedUsername.isNotBlank()) {
                        Text(
                            text = "@$resolvedUsername",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Text(
                        text = "· $relativeTime",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (comment.isHighlighted) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = "Destacado",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))

                    if (canModerate) {
                        Box {
                            IconButton(onClick = { showMenu = true }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Opciones", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                if (isPostOwner) {
                                    DropdownMenuItem(
                                        text = { Text(if (comment.isHighlighted) "Quitar destacado" else "Destacar respuesta") },
                                        onClick = {
                                            showMenu = false
                                            onToggleHighlight()
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.Star, contentDescription = null) }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Eliminar", color = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        showMenu = false
                                        onDelete()
                                    },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                                )
                            }
                        }
                    }
                }

                Text(
                    text = comment.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        HorizontalDivider(thickness = 0.6.dp, color = extended.subtleBorder.copy(alpha = 0.5f))
    }
}
