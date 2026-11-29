package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ForumPost
import com.example.data.local.ProfileSearchMatcher
import com.example.data.local.UserProfileModel
import com.example.data.preferences.ApiConfig
import com.example.data.remote.FirestoreSyncManager
import com.example.ui.screens.ForumPostCard
import com.example.ui.theme.NexoThemeTokens
import kotlinx.coroutines.delay

private enum class QuickSearchFilter(val label: String, val icon: ImageVector?) {
    ALL("Todo", null),
    PEOPLE("Perfiles", Icons.Rounded.Person),
    AI_QUOTES("Con IA", Icons.Rounded.AutoAwesome),
    MEDIA("Con foto", Icons.Rounded.Image),
    POPULAR("Populares", Icons.Rounded.LocalFireDepartment)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForumQuickSearchSheet(
    posts: List<ForumPost>,
    authorProfiles: Map<String, UserProfileModel>,
    followingIds: Set<String>,
    currentUserId: String,
    currentConfig: ApiConfig,
    recentQueries: List<String>,
    onSaveRecentQuery: (String) -> Unit,
    onClearRecentQueries: () -> Unit,
    onFollowUserToggle: (String) -> Unit,
    onOpenPostDetail: (ForumPost) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onLikePost: (ForumPost) -> Unit,
    onDeletePost: (ForumPost) -> Unit,
    onImageClick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val extended = NexoThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { FocusRequester() }

    var query by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(QuickSearchFilter.ALL) }
    var directoryProfiles by remember { mutableStateOf<List<UserProfileModel>>(emptyList()) }
    var isSearchingUsers by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(120L)
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(currentUserId) {
        if (currentUserId.isNotBlank()) {
            isSearchingUsers = true
            directoryProfiles = FirestoreSyncManager.fetchAllSearchableProfiles(context)
            isSearchingUsers = false
        } else {
            directoryProfiles = emptyList()
            isSearchingUsers = false
        }
    }

    val mergedProfiles = remember(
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

    val searchedProfiles = remember(mergedProfiles, query) {
        ProfileSearchMatcher.filterAndSort(
            profiles = mergedProfiles,
            rawQuery = query,
            limit = 30
        )
    }

    val matchingPosts = remember(posts, query, selectedFilter, authorProfiles, currentUserId, currentConfig) {
        val clean = query.trim()
        val base = when (selectedFilter) {
            QuickSearchFilter.ALL -> posts
            QuickSearchFilter.PEOPLE -> emptyList()
            QuickSearchFilter.AI_QUOTES -> posts.filter { it.sharedAiMessage != null }
            QuickSearchFilter.MEDIA -> posts.filter { !it.imagePath.isNullOrBlank() }
            QuickSearchFilter.POPULAR -> posts
                .filter { it.likesCount > 0 || it.commentsCount > 0 }
                .sortedWith(
                    compareByDescending<ForumPost> { it.likesCount * 2 + it.commentsCount }
                        .thenByDescending { it.createdAt }
                )
        }
        if (clean.isBlank()) {
            base
        } else {
            val needle = clean.removePrefix("@")
            base.filter { post ->
                val profile = authorProfiles[post.authorId]
                val isOwner = post.authorId == currentUserId && currentUserId.isNotBlank()
                val name = if (isOwner && currentConfig.userName.isNotBlank()) currentConfig.userName else profile?.displayName ?: post.authorName
                val username = if (isOwner && currentConfig.userUsername.isNotBlank()) currentConfig.userUsername else profile?.username ?: post.authorUsername
                post.content.contains(clean, ignoreCase = true) ||
                    name.contains(needle, ignoreCase = true) ||
                    username.contains(needle, ignoreCase = true) ||
                    (post.sharedAiMessage?.content?.contains(clean, ignoreCase = true) == true) ||
                    (post.sharedAiMessage?.personaName?.contains(clean, ignoreCase = true) == true)
            }
        }
    }

    val visibleUsers = remember(searchedProfiles, selectedFilter, query) {
        when {
            selectedFilter == QuickSearchFilter.AI_QUOTES || selectedFilter == QuickSearchFilter.MEDIA -> emptyList()
            query.isBlank() && selectedFilter == QuickSearchFilter.ALL -> searchedProfiles.take(10)
            else -> searchedProfiles
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.94f)
                .imePadding()
        ) {
            // Top Search Input Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 6.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(
                            text = "Buscar perfiles (@usuario o nombre) o temas...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { query = "" },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Limpiar búsqueda",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            if (query.isNotBlank()) onSaveRecentQuery(query.trim())
                        }
                    ),
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .testTag("forum_quick_search_input")
                )

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Cerrar", fontWeight = FontWeight.SemiBold)
                }
            }

            // Quick Filter Chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                QuickSearchFilter.entries.forEach { filter ->
                    val isSelected = selectedFilter == filter
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label, maxLines = 1) },
                        leadingIcon = filter.icon?.let { icon ->
                            {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        },
                        modifier = Modifier.testTag("quick_search_filter_${filter.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider(thickness = 0.8.dp, color = extended.subtleBorder.copy(alpha = 0.7f))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                // Recent Searches when input is empty
                if (query.isBlank() && recentQueries.isNotEmpty()) {
                    item(key = "recent_queries") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Búsquedas recientes",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "Limpiar",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onClearRecentQueries)
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                recentQueries.forEach { recent ->
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        border = BorderStroke(0.8.dp, extended.subtleBorder),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { query = recent }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.History,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = recent,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalDivider(thickness = 0.6.dp, color = extended.subtleBorder.copy(alpha = 0.5f))
                    }
                }

                // People Results Section
                if (isSearchingUsers && visibleUsers.isEmpty()) {
                    item(key = "users_loading") {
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
                } else if (visibleUsers.isNotEmpty()) {
                    item(key = "people_section_header") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)
                        ) {
                            Text(
                                text = if (query.isBlank()) "Perfiles sugeridos" else "Perfiles (${visibleUsers.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (query.isNotBlank() && selectedFilter == QuickSearchFilter.ALL && visibleUsers.size > 5) {
                                Text(
                                    text = "Ver todos",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { selectedFilter = QuickSearchFilter.PEOPLE }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (selectedFilter == QuickSearchFilter.PEOPLE || query.isNotBlank()) {
                        val rowsToShow = if (selectedFilter == QuickSearchFilter.PEOPLE) {
                            visibleUsers
                        } else {
                            visibleUsers.take(5)
                        }
                        items(rowsToShow, key = { "person_row_${it.userId}" }) { user ->
                            ForumProfileSearchRow(
                                user = user,
                                isSelf = user.userId == currentUserId && currentUserId.isNotBlank(),
                                isFollowing = followingIds.contains(user.userId),
                                onOpenProfile = {
                                    if (query.isNotBlank()) onSaveRecentQuery(query.trim())
                                    onOpenUserProfile(user.userId)
                                },
                                onToggleFollow = { onFollowUserToggle(user.userId) }
                            )
                            HorizontalDivider(thickness = 0.6.dp, color = extended.subtleBorder.copy(alpha = 0.45f))
                        }
                    } else {
                        item(key = "people_horizontal_row") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(visibleUsers, key = { "person_card_${it.userId}" }) { user ->
                                    QuickSearchUserCard(
                                        user = user,
                                        isSelf = user.userId == currentUserId && currentUserId.isNotBlank(),
                                        isFollowing = followingIds.contains(user.userId),
                                        onOpenProfile = {
                                            if (query.isNotBlank()) onSaveRecentQuery(query.trim())
                                            onOpenUserProfile(user.userId)
                                        },
                                        onToggleFollow = { onFollowUserToggle(user.userId) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            HorizontalDivider(thickness = 0.6.dp, color = extended.subtleBorder.copy(alpha = 0.5f))
                        }
                    }
                }

                // Posts Results Section
                if (selectedFilter != QuickSearchFilter.PEOPLE) {
                    if (matchingPosts.isNotEmpty()) {
                        item(key = "posts_section_header") {
                            Text(
                                text = when {
                                    query.isNotBlank() -> "Publicaciones (${matchingPosts.size})"
                                    selectedFilter == QuickSearchFilter.POPULAR -> "Más populares"
                                    selectedFilter == QuickSearchFilter.AI_QUOTES -> "Citas de IA compartidas"
                                    selectedFilter == QuickSearchFilter.MEDIA -> "Publicaciones con imagen"
                                    else -> "Publicaciones recientes"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
                            )
                        }

                        items(matchingPosts, key = { "search_post_${it.id}" }) { post ->
                            ForumPostCard(
                                post = post,
                                currentUserId = currentUserId,
                                authorProfile = authorProfiles[post.authorId],
                                currentConfig = currentConfig,
                                showFeaturedBadge = selectedFilter == QuickSearchFilter.POPULAR,
                                onLikeClick = { onLikePost(post) },
                                onCommentClick = {
                                    if (query.isNotBlank()) onSaveRecentQuery(query.trim())
                                    onOpenPostDetail(post)
                                },
                                onDeletePost = { onDeletePost(post) },
                                onUserClick = { uid ->
                                    if (query.isNotBlank()) onSaveRecentQuery(query.trim())
                                    onOpenUserProfile(uid)
                                },
                                onImageClick = onImageClick
                            )
                        }
                    } else if (visibleUsers.isEmpty() && !isSearchingUsers) {
                        item(key = "search_empty_state") {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 32.dp, vertical = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = if (query.isBlank()) "Sin resultados en este filtro" else "No encontramos coincidencias para \"$query\"",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Prueba con otro nombre, @usuario, palabra clave o cambia el filtro.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else if (visibleUsers.isEmpty() && !isSearchingUsers) {
                    item(key = "people_empty_state") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp, vertical = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "Sin usuarios encontrados",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = if (currentUserId.isBlank()) {
                                    "Inicia sesión con Google en Mi Perfil para buscar personas de la comunidad."
                                } else {
                                    "Intenta buscar con otro nombre o @usuario."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSearchUserCard(
    user: UserProfileModel,
    isSelf: Boolean,
    isFollowing: Boolean,
    onOpenProfile: () -> Unit,
    onToggleFollow: () -> Unit
) {
    val extended = NexoThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.8.dp, extended.subtleBorder),
        modifier = Modifier
            .width(156.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenProfile)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            UserAvatar(
                avatarPath = user.photoUrl,
                photoUrl = user.photoUrl,
                userName = user.displayName,
                size = 48.dp
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = user.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (user.isDeveloper) {
                    DeveloperVerifiedBadge(
                        displayName = user.displayName,
                        iconSize = 15.dp
                    )
                }
            }
            val cardHandle = user.effectiveHandle()
            if (cardHandle.isNotBlank()) {
                Text(
                    text = "@$cardHandle",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = "${user.followersCount} seg.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!isSelf) {
                if (isFollowing) {
                    OutlinedButton(
                        onClick = onToggleFollow,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                    ) {
                        Text("Siguiendo", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                } else {
                    Button(
                        onClick = onToggleFollow,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                    ) {
                        Text("Seguir", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun ForumProfileSearchRow(
    user: UserProfileModel,
    isSelf: Boolean,
    isFollowing: Boolean,
    onOpenProfile: () -> Unit,
    onToggleFollow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val handle = user.effectiveHandle()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenProfile)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("profile_search_row_${user.userId}")
    ) {
        UserAvatar(
            avatarPath = user.photoUrl,
            photoUrl = user.photoUrl,
            userName = user.displayName,
            size = 44.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = user.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (user.isDeveloper) {
                    DeveloperVerifiedBadge(
                        displayName = user.displayName,
                        iconSize = 16.dp
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (handle.isNotBlank()) {
                    Text(
                        text = "@$handle",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${user.followersCount} seguidores",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (!isSelf) {
            if (isFollowing) {
                OutlinedButton(
                    onClick = onToggleFollow,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Siguiendo", style = MaterialTheme.typography.labelMedium)
                }
            } else {
                Button(
                    onClick = onToggleFollow,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Seguir", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
