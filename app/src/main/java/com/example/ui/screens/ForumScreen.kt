package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PeopleOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.local.AvatarStorage
import com.example.data.local.ForumPost
import com.example.data.local.ProfileSearchMatcher
import com.example.data.local.SocialNotification
import com.example.data.local.SocialNotificationType
import com.example.data.local.UserProfileModel
import com.example.data.preferences.ApiConfig
import com.example.data.remote.FirestoreSyncManager
import com.example.data.repository.ForumRepository
import com.example.ui.components.ForumNotificationsSheet
import com.example.ui.components.ForumProfileSearchRow
import com.example.ui.components.ForumQuickSearchSheet
import com.example.ui.components.UserAvatar
import com.example.ui.components.resolveComposeImageModel
import com.example.ui.theme.NexoThemeTokens
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private enum class ForumFeedTab(val label: String, val testTag: String) {
    FOR_YOU("Para ti", "forum_tab_for_you"),
    HIGHLIGHTS("Destacados", "forum_tab_highlights"),
    FOLLOWING("Siguiendo", "forum_tab_following"),
    AI_QUOTES("Con IA", "forum_tab_ai"),
    MEDIA("Multimedia", "forum_tab_media")
}

private enum class InlineSearchScope(val label: String, val testTag: String) {
    ALL("Todo", "forum_search_scope_all"),
    PROFILES("Perfiles", "forum_search_scope_profiles"),
    POSTS("Publicaciones", "forum_search_scope_posts")
}

@Composable
fun ForumScreen(
    currentConfig: ApiConfig = ApiConfig(),
    socialNotifications: List<SocialNotification> = emptyList(),
    unreadNotificationsCount: Int = 0,
    openNotificationsTrigger: Int = 0,
    onMarkNotificationRead: (String) -> Unit = {},
    onMarkAllNotificationsRead: () -> Unit = {},
    onOpenFriendChat: ((UserProfileModel) -> Unit)? = null,
    onOpenEditProfile: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val extended = NexoThemeTokens.colors
    val forumRepository = remember { ForumRepository(context) }
    var currentUserId by remember { mutableStateOf(Firebase.auth.currentUser?.uid ?: "") }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUserId = auth.currentUser?.uid ?: ""
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    var posts by remember { mutableStateOf<List<ForumPost>>(emptyList()) }
    var authorProfiles by remember { mutableStateOf<Map<String, UserProfileModel>>(emptyMap()) }
    var directoryProfiles by remember { mutableStateOf<List<UserProfileModel>>(emptyList()) }
    var isLoadingDirectory by remember { mutableStateOf(false) }
    var followingIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedTab by remember { mutableStateOf(ForumFeedTab.FOR_YOU) }
    var inlineSearchQuery by remember { mutableStateOf("") }
    var inlineSearchScope by remember { mutableStateOf(InlineSearchScope.ALL) }
    var showQuickSearchSheet by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    val recentSearches = remember { mutableStateListOf<String>() }
    var showCreatePostDialog by remember { mutableStateOf(false) }
    var selectedPostForDetail by remember { mutableStateOf<ForumPost?>(null) }
    var viewedUserId by remember { mutableStateOf<String?>(null) }
    var fullScreenImageSource by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(openNotificationsTrigger) {
        if (openNotificationsTrigger > 0) {
            showNotificationsSheet = true
        }
    }

    LaunchedEffect(currentUserId) {
        if (currentUserId.isBlank()) {
            posts = emptyList()
            directoryProfiles = emptyList()
        } else {
            forumRepository.observePosts().collectLatest { list ->
                posts = list
            }
        }
    }

    LaunchedEffect(currentUserId) {
        if (currentUserId.isNotBlank()) {
            isLoadingDirectory = true
            directoryProfiles = FirestoreSyncManager.fetchAllSearchableProfiles(context)
            isLoadingDirectory = false
        }
    }

    LaunchedEffect(inlineSearchQuery, currentUserId) {
        if (inlineSearchQuery.isNotBlank() && currentUserId.isNotBlank() && directoryProfiles.isEmpty() && !isLoadingDirectory) {
            isLoadingDirectory = true
            directoryProfiles = FirestoreSyncManager.fetchAllSearchableProfiles(context)
            isLoadingDirectory = false
        }
    }

    LaunchedEffect(currentUserId) {
        if (currentUserId.isBlank()) {
            followingIds = emptySet()
        } else {
            FirestoreSyncManager.observeFollowingIds(context).collectLatest { ids ->
                followingIds = ids
            }
        }
    }

    LaunchedEffect(posts, currentConfig.userName, currentConfig.userUsername, currentConfig.userAvatarPath) {
        val uids = posts.map { it.authorId }.filter { it.isNotBlank() }.distinct()
        if (uids.isNotEmpty()) {
            val fetched = FirestoreSyncManager.fetchProfilesByIds(context, uids)
            authorProfiles = fetched.associateBy { it.userId }
        }
    }

    val mergedKnownProfiles = remember(
        directoryProfiles,
        authorProfiles,
        posts,
        currentUserId,
        currentConfig.userName,
        currentConfig.userUsername,
        currentConfig.userAvatarPath,
        currentConfig.isDeveloperMode
    ) {
        ProfileSearchMatcher.mergeKnownProfiles(
            directoryProfiles = directoryProfiles,
            authorProfiles = authorProfiles,
            posts = posts,
            currentUserId = currentUserId,
            currentUserName = currentConfig.userName,
            currentUserUsername = currentConfig.userUsername,
            currentUserAvatar = currentConfig.userAvatarPath,
            isCurrentUserDeveloper = currentConfig.isDeveloperMode
        )
    }

    val inlineMatchedProfiles = remember(mergedKnownProfiles, inlineSearchQuery) {
        if (inlineSearchQuery.isBlank()) {
            emptyList()
        } else {
            ProfileSearchMatcher.filterAndSort(
                profiles = mergedKnownProfiles,
                rawQuery = inlineSearchQuery,
                limit = 30
            )
        }
    }

    val inlineMatchedPosts = remember(posts, inlineSearchQuery, authorProfiles, currentUserId, currentConfig) {
        val clean = inlineSearchQuery.trim()
        if (clean.isBlank()) {
            emptyList()
        } else {
            val needle = clean.removePrefix("@")
            posts.filter { post ->
                val profile = authorProfiles[post.authorId]
                val isOwner = post.authorId == currentUserId && currentUserId.isNotBlank()
                val name = if (isOwner && currentConfig.userName.isNotBlank()) currentConfig.userName else profile?.displayName ?: post.authorName
                val username = if (isOwner && currentConfig.userUsername.isNotBlank()) currentConfig.userUsername else profile?.effectiveHandle() ?: post.authorUsername
                post.content.contains(clean, ignoreCase = true) ||
                    name.contains(needle, ignoreCase = true) ||
                    username.contains(needle, ignoreCase = true) ||
                    (post.sharedAiMessage?.content?.contains(clean, ignoreCase = true) == true) ||
                    (post.sharedAiMessage?.personaName?.contains(clean, ignoreCase = true) == true)
            }
        }
    }

    if (inlineSearchQuery.isNotBlank()) {
        BackHandler {
            inlineSearchQuery = ""
            focusManager.clearFocus()
        }
    }

    val tabPosts = remember(posts, selectedTab, followingIds) {
        when (selectedTab) {
            ForumFeedTab.FOR_YOU -> posts
            ForumFeedTab.HIGHLIGHTS -> posts
                .filter { it.likesCount > 0 || it.commentsCount > 0 }
                .sortedWith(
                    compareByDescending<ForumPost> { it.likesCount * 2 + it.commentsCount }
                        .thenByDescending { it.createdAt }
                )
            ForumFeedTab.FOLLOWING -> posts.filter { followingIds.contains(it.authorId) }
            ForumFeedTab.AI_QUOTES -> posts.filter { it.sharedAiMessage != null }
            ForumFeedTab.MEDIA -> posts.filter { !it.imagePath.isNullOrBlank() }
        }
    }

    val myDisplayName = currentConfig.userName.ifBlank { "Tú" }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreatePostDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
                modifier = Modifier.testTag("create_forum_post_fab")
            ) {
                Icon(imageVector = Icons.Rounded.Edit, contentDescription = "Nueva publicación")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
            ) {
                // Twitter-style Top Bar + Notifications Bell
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onOpenEditProfile() }
                            .testTag("forum_header_avatar")
                    ) {
                        UserAvatar(
                            avatarPath = currentConfig.userAvatarPath,
                            photoUrl = currentConfig.userAvatarPath,
                            userName = myDisplayName,
                            size = 36.dp
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "YumeFeed",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    IconButton(
                        onClick = { showQuickSearchSheet = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("forum_open_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Búsqueda avanzada y filtros",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    // Notifications Bell with Unread Badge
                    IconButton(
                        onClick = { showNotificationsSheet = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("forum_open_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotificationsCount > 0) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) {
                                        Text(
                                            text = if (unreadNotificationsCount > 99) "99+" else unreadNotificationsCount.toString(),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (unreadNotificationsCount > 0) {
                                    Icons.Rounded.Notifications
                                } else {
                                    Icons.Rounded.NotificationsNone
                                },
                                contentDescription = "Notificaciones del foro",
                                tint = if (unreadNotificationsCount > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onBackground
                                }
                            )
                        }
                    }
                }

                // Inline YumeFeed Search Bar (Profiles by displayName / @username + Posts)
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(
                        0.8.dp,
                        if (inlineSearchQuery.isNotBlank()) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                        } else {
                            extended.subtleBorder.copy(alpha = 0.75f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .height(44.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 14.dp, end = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Buscar perfiles y publicaciones",
                            tint = if (inlineSearchQuery.isNotBlank()) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (inlineSearchQuery.isEmpty()) {
                                Text(
                                    text = "Buscar perfiles (@usuario o nombre) o temas...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = inlineSearchQuery,
                                onValueChange = { inlineSearchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onBackground
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        val clean = inlineSearchQuery.trim()
                                        if (clean.isNotBlank()) {
                                            recentSearches.remove(clean)
                                            recentSearches.add(0, clean)
                                            if (recentSearches.size > 8) {
                                                recentSearches.removeAt(recentSearches.lastIndex)
                                            }
                                        }
                                        focusManager.clearFocus()
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("forum_inline_search_input")
                            )
                        }
                        if (inlineSearchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    inlineSearchQuery = ""
                                    inlineSearchScope = InlineSearchScope.ALL
                                    focusManager.clearFocus()
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("forum_inline_search_clear")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Limpiar búsqueda",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }

                if (inlineSearchQuery.isNotBlank()) {
                    // Scope Filter Chips while searching
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        InlineSearchScope.entries.forEach { scopeItem ->
                            val isSelected = inlineSearchScope == scopeItem
                            val labelWithCount = when (scopeItem) {
                                InlineSearchScope.ALL -> scopeItem.label
                                InlineSearchScope.PROFILES -> "${scopeItem.label} (${inlineMatchedProfiles.size})"
                                InlineSearchScope.POSTS -> "${scopeItem.label} (${inlineMatchedPosts.size})"
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = { inlineSearchScope = scopeItem },
                                label = { Text(labelWithCount, maxLines = 1) },
                                leadingIcon = if (scopeItem == InlineSearchScope.PROFILES) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                modifier = Modifier.testTag(scopeItem.testTag)
                            )
                        }
                    }
                    HorizontalDivider(thickness = 0.8.dp, color = extended.subtleBorder.copy(alpha = 0.7f))

                    val showProfilesSection = inlineSearchScope != InlineSearchScope.POSTS
                    val showPostsSection = inlineSearchScope != InlineSearchScope.PROFILES
                    val visibleProfiles = if (showProfilesSection) inlineMatchedProfiles else emptyList()
                    val visiblePosts = if (showPostsSection) inlineMatchedPosts else emptyList()

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 88.dp)
                    ) {
                        if (showProfilesSection) {
                            if (isLoadingDirectory && visibleProfiles.isEmpty()) {
                                item(key = "inline_profiles_loading") {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Text(
                                            text = "Buscando perfiles...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else if (visibleProfiles.isNotEmpty()) {
                                item(key = "inline_profiles_header") {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
                                    ) {
                                        Text(
                                            text = "Perfiles (${visibleProfiles.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        if (inlineSearchScope == InlineSearchScope.ALL && visibleProfiles.size > 6) {
                                            Text(
                                                text = "Ver todos",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { inlineSearchScope = InlineSearchScope.PROFILES }
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                val rowsToRender = if (inlineSearchScope == InlineSearchScope.ALL) {
                                    visibleProfiles.take(6)
                                } else {
                                    visibleProfiles
                                }

                                items(rowsToRender, key = { "inline_profile_${it.userId}" }) { user ->
                                    ForumProfileSearchRow(
                                        user = user,
                                        isSelf = user.userId == currentUserId && currentUserId.isNotBlank(),
                                        isFollowing = followingIds.contains(user.userId),
                                        onOpenProfile = {
                                            val clean = inlineSearchQuery.trim()
                                            if (clean.isNotBlank()) {
                                                recentSearches.remove(clean)
                                                recentSearches.add(0, clean)
                                                if (recentSearches.size > 8) {
                                                    recentSearches.removeAt(recentSearches.lastIndex)
                                                }
                                            }
                                            focusManager.clearFocus()
                                            viewedUserId = user.userId
                                        },
                                        onToggleFollow = {
                                            if (currentUserId.isBlank()) {
                                                Toast.makeText(context, "Inicia sesión en Mi Perfil para seguir usuarios.", Toast.LENGTH_SHORT).show()
                                                onOpenEditProfile()
                                            } else {
                                                scope.launch {
                                                    val res = FirestoreSyncManager.toggleFollowUser(context, user.userId)
                                                    res.onFailure { err ->
                                                        Toast.makeText(context, err.message ?: "Error al seguir usuario", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                        }
                                    )
                                    HorizontalDivider(thickness = 0.6.dp, color = extended.subtleBorder.copy(alpha = 0.45f))
                                }
                            }
                        }

                        if (showPostsSection && visiblePosts.isNotEmpty()) {
                            item(key = "inline_posts_header") {
                                Text(
                                    text = "Publicaciones (${visiblePosts.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
                                )
                            }
                            items(visiblePosts, key = { "inline_post_${it.id}" }) { post ->
                                ForumPostCard(
                                    post = post,
                                    currentUserId = currentUserId,
                                    authorProfile = authorProfiles[post.authorId],
                                    currentConfig = currentConfig,
                                    showFeaturedBadge = post.likesCount * 2 + post.commentsCount >= 4,
                                    onLikeClick = {
                                        scope.launch {
                                            val res = forumRepository.toggleLike(post.id)
                                            if (res.isFailure) {
                                                val msg = res.exceptionOrNull()?.message ?: "Error al dar me gusta"
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onCommentClick = { selectedPostForDetail = post },
                                    onDeletePost = {
                                        scope.launch {
                                            val res = forumRepository.deletePost(post.id)
                                            if (res.isSuccess) {
                                                Toast.makeText(context, "Publicación eliminada", Toast.LENGTH_SHORT).show()
                                            } else {
                                                val msg = res.exceptionOrNull()?.message ?: "No se pudo eliminar la publicación"
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onUserClick = { authorId -> viewedUserId = authorId },
                                    onImageClick = { img -> fullScreenImageSource = img }
                                )
                            }
                        }

                        if (visibleProfiles.isEmpty() && visiblePosts.isEmpty() && !(showProfilesSection && isLoadingDirectory)) {
                            item(key = "inline_search_empty") {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 32.dp, vertical = 48.dp)
                                        .testTag("forum_inline_search_empty")
                                ) {
                                    Icon(
                                        imageVector = if (inlineSearchScope == InlineSearchScope.PROFILES) {
                                            Icons.Rounded.Person
                                        } else {
                                            Icons.Rounded.Search
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Text(
                                        text = "Sin resultados para \"${inlineSearchQuery.trim()}\"",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = if (currentUserId.isBlank() && inlineSearchScope != InlineSearchScope.POSTS) {
                                            "Inicia sesión con Google en Mi Perfil para buscar perfiles de toda la comunidad."
                                        } else {
                                            "Escribe el nombre visible o el @usuario del perfil que buscas."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Twitter-style Feed Tabs (Para ti | Destacados | Siguiendo | Con IA | Multimedia)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        ForumFeedTab.entries.forEach { tab ->
                            val isSelected = selectedTab == tab
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                    .clickable { selectedTab = tab }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag(tab.testTag)
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onBackground
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .height(3.dp)
                                        .width(if (isSelected) 36.dp else 0.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                                        )
                                )
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.8.dp, color = extended.subtleBorder.copy(alpha = 0.7f))

                    if (tabPosts.isEmpty()) {
                        val emptySpec = remember(selectedTab, currentUserId) {
                            when {
                                selectedTab == ForumFeedTab.FOLLOWING && currentUserId.isBlank() -> Triple(
                                    Icons.Rounded.PeopleOutline,
                                    "Conecta tu perfil",
                                    "Inicia sesión con Google en Mi Perfil para ver las publicaciones de las personas que sigues."
                                )
                                selectedTab == ForumFeedTab.FOLLOWING -> Triple(
                                    Icons.Rounded.PeopleOutline,
                                    "Aún no hay publicaciones aquí",
                                    "Busca personas o sigue a otros usuarios desde Para ti para ver sus publicaciones aquí."
                                )
                                selectedTab == ForumFeedTab.HIGHLIGHTS -> Triple(
                                    Icons.Rounded.LocalFireDepartment,
                                    "Todavía no hay destacados",
                                    "Las publicaciones con más me gusta y respuestas aparecerán aquí automáticamente."
                                )
                                selectedTab == ForumFeedTab.AI_QUOTES -> Triple(
                                    Icons.Rounded.AutoAwesome,
                                    "Sin citas de IA aún",
                                    "Usa \"Compartir IA\" al publicar para reenviar mensajes de tus chats con IA."
                                )
                                selectedTab == ForumFeedTab.MEDIA -> Triple(
                                    Icons.Rounded.Image,
                                    "No hay imágenes aún",
                                    "Las publicaciones que incluyan fotos aparecerán en esta pestaña."
                                )
                                else -> Triple(
                                    Icons.Rounded.QuestionAnswer,
                                    "No hay publicaciones aún",
                                    "Sé el primero en compartir algo con la comunidad."
                                )
                            }
                        }
                        ForumTabEmptyState(
                            icon = emptySpec.first,
                            title = emptySpec.second,
                            subtitle = emptySpec.third,
                            primaryActionLabel = when {
                                selectedTab == ForumFeedTab.FOLLOWING && currentUserId.isBlank() -> "Ir a Mi Perfil"
                                selectedTab == ForumFeedTab.FOLLOWING -> "Buscar perfiles"
                                selectedTab != ForumFeedTab.FOR_YOU -> "Explorar Para ti"
                                else -> "Crear publicación"
                            },
                            onPrimaryAction = {
                                when {
                                    selectedTab == ForumFeedTab.FOLLOWING && currentUserId.isBlank() -> onOpenEditProfile()
                                    selectedTab == ForumFeedTab.FOLLOWING -> showQuickSearchSheet = true
                                    selectedTab != ForumFeedTab.FOR_YOU -> selectedTab = ForumFeedTab.FOR_YOU
                                    else -> showCreatePostDialog = true
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(bottom = 88.dp)
                        ) {
                            if (selectedTab == ForumFeedTab.FOR_YOU) {
                                item(key = "quick_compose_prompt") {
                                    QuickTwitterComposeRow(
                                        userAvatarPath = currentConfig.userAvatarPath,
                                        userName = myDisplayName,
                                        onClick = { showCreatePostDialog = true }
                                    )
                                    HorizontalDivider(
                                        thickness = 0.8.dp,
                                        color = extended.subtleBorder.copy(alpha = 0.6f)
                                    )
                                }
                            }

                            items(tabPosts, key = { it.id }) { post ->
                                val isHighlightCard = selectedTab == ForumFeedTab.HIGHLIGHTS ||
                                    (post.likesCount * 2 + post.commentsCount >= 4)
                                ForumPostCard(
                                    post = post,
                                    currentUserId = currentUserId,
                                    authorProfile = authorProfiles[post.authorId],
                                    currentConfig = currentConfig,
                                    showFeaturedBadge = isHighlightCard,
                                    onLikeClick = {
                                        scope.launch {
                                            val res = forumRepository.toggleLike(post.id)
                                            if (res.isFailure) {
                                                val msg = res.exceptionOrNull()?.message ?: "Error al dar me gusta"
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onCommentClick = { selectedPostForDetail = post },
                                    onDeletePost = {
                                        scope.launch {
                                            val res = forumRepository.deletePost(post.id)
                                            if (res.isSuccess) {
                                                Toast.makeText(context, "Publicación eliminada", Toast.LENGTH_SHORT).show()
                                            } else {
                                                val msg = res.exceptionOrNull()?.message ?: "No se pudo eliminar la publicación"
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onUserClick = { authorId -> viewedUserId = authorId },
                                    onImageClick = { img -> fullScreenImageSource = img }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQuickSearchSheet) {
        ForumQuickSearchSheet(
            posts = posts,
            authorProfiles = authorProfiles,
            followingIds = followingIds,
            currentUserId = currentUserId,
            currentConfig = currentConfig,
            recentQueries = recentSearches,
            onSaveRecentQuery = { q ->
                val clean = q.trim()
                if (clean.isNotBlank()) {
                    recentSearches.remove(clean)
                    recentSearches.add(0, clean)
                    if (recentSearches.size > 8) {
                        recentSearches.removeAt(recentSearches.lastIndex)
                    }
                }
            },
            onClearRecentQueries = { recentSearches.clear() },
            onFollowUserToggle = { targetUid ->
                if (currentUserId.isBlank()) {
                    showQuickSearchSheet = false
                    Toast.makeText(context, "Inicia sesión en Mi Perfil para seguir usuarios.", Toast.LENGTH_SHORT).show()
                    onOpenEditProfile()
                } else {
                    scope.launch {
                        val res = FirestoreSyncManager.toggleFollowUser(context, targetUid)
                        res.onFailure { err ->
                            Toast.makeText(context, err.message ?: "Error al seguir usuario", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            onOpenPostDetail = { post ->
                showQuickSearchSheet = false
                selectedPostForDetail = post
            },
            onOpenUserProfile = { uid ->
                showQuickSearchSheet = false
                viewedUserId = uid
            },
            onLikePost = { post ->
                scope.launch {
                    val res = forumRepository.toggleLike(post.id)
                    if (res.isFailure) {
                        Toast.makeText(context, res.exceptionOrNull()?.message ?: "Error al dar me gusta", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDeletePost = { post ->
                scope.launch {
                    val res = forumRepository.deletePost(post.id)
                    if (res.isSuccess) {
                        Toast.makeText(context, "Publicación eliminada", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onImageClick = { img -> fullScreenImageSource = img },
            onDismiss = { showQuickSearchSheet = false }
        )
    }

    if (showNotificationsSheet) {
        ForumNotificationsSheet(
            notifications = socialNotifications,
            isAuthenticated = currentUserId.isNotBlank(),
            onMarkAllRead = onMarkAllNotificationsRead,
            onOpenNotification = { notif ->
                if (!notif.read) {
                    onMarkNotificationRead(notif.id)
                }
                showNotificationsSheet = false
                if (notif.type == SocialNotificationType.FOLLOW) {
                    if (notif.actorUid.isNotBlank()) {
                        viewedUserId = notif.actorUid
                    }
                } else if (notif.postId.isNotBlank()) {
                    val existing = posts.firstOrNull { it.id == notif.postId }
                    if (existing != null) {
                        selectedPostForDetail = existing
                    } else {
                        scope.launch {
                            val fetched = forumRepository.getPostById(notif.postId)
                            if (fetched != null) {
                                selectedPostForDetail = fetched
                            } else {
                                Toast.makeText(context, "Esta publicación ya no está disponible.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            },
            onOpenActorProfile = { uid ->
                showNotificationsSheet = false
                viewedUserId = uid
            },
            onOpenAuth = {
                showNotificationsSheet = false
                onOpenEditProfile()
            },
            onDismiss = { showNotificationsSheet = false }
        )
    }

    if (showCreatePostDialog) {
        CreateForumPostDialog(
            isAuthenticated = currentUserId.isNotBlank(),
            isOfflineNano = currentConfig.isOfflineNano,
            onOpenProfileAuth = {
                showCreatePostDialog = false
                onOpenEditProfile()
            },
            onDismiss = { showCreatePostDialog = false },
            onSubmit = { content, imagePath, sharedAiMsg ->
                val res = forumRepository.createPost(content, imagePath, sharedAiMsg)
                if (res.isSuccess) {
                    if (imagePath != null) {
                        AvatarStorage.deleteChatImageIfOwned(imagePath)
                    }
                    showCreatePostDialog = false
                    Toast.makeText(context, "¡Publicación enviada!", Toast.LENGTH_SHORT).show()
                }
                res
            }
        )
    }

    selectedPostForDetail?.let { selected ->
        val livePost = posts.firstOrNull { it.id == selected.id } ?: selected
        ForumPostDetailSheet(
            post = livePost,
            currentUserId = currentUserId,
            currentConfig = currentConfig,
            authorProfiles = authorProfiles,
            forumRepository = forumRepository,
            onOpenProfileAuth = {
                selectedPostForDetail = null
                onOpenEditProfile()
            },
            onDismiss = { selectedPostForDetail = null }
        )
    }

    viewedUserId?.let { authorUid ->
        BackHandler { viewedUserId = null }
        UserProfileScreen(
            currentConfig = currentConfig,
            targetUserId = authorUid,
            onOpenEditProfile = onOpenEditProfile,
            onOpenFriendChat = onOpenFriendChat?.let { openChat ->
                { friend ->
                    viewedUserId = null
                    openChat(friend)
                }
            },
            onBackClick = { viewedUserId = null }
        )
    }

    fullScreenImageSource?.let { src ->
        BackHandler { fullScreenImageSource = null }
        val model = remember(src) { resolveComposeImageModel(src) }
        Dialog(
            onDismissRequest = { fullScreenImageSource = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
                    .clickable { fullScreenImageSource = null },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = model ?: src,
                    contentDescription = "Imagen ampliada",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                )
                IconButton(
                    onClick = { fullScreenImageSource = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cerrar imagen", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun QuickTwitterComposeRow(
    userAvatarPath: String?,
    userName: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("forum_quick_compose_row")
    ) {
        UserAvatar(
            avatarPath = userAvatarPath,
            photoUrl = userAvatarPath,
            userName = userName,
            size = 38.dp
        )
        Text(
            text = "¿Qué está pasando? Comparte algo o cita una IA...",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Publicar",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(6.dp)
                    .size(18.dp)
            )
        }
    }
}

@Composable
private fun ForumTabEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(16.dp)
                        .size(34.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(
                onClick = onPrimaryAction,
                shape = CircleShape
            ) {
                Text(primaryActionLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
