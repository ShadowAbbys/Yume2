package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ForumPost
import com.example.data.local.ProfileAchievements
import com.example.data.local.UserProfileModel
import com.example.data.preferences.ApiConfig
import com.example.data.remote.FirestoreSyncManager
import com.example.data.repository.ForumRepository
import com.example.ui.components.DeveloperConsolePasswordDialog
import com.example.ui.components.DeveloperVerifiedBadge
import com.example.ui.components.ProfileAchievementsSection
import com.example.ui.components.UserAvatar
import com.example.ui.components.resolveComposeImageModel
import com.example.ui.theme.NexoThemeTokens
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileScreen(
    currentConfig: ApiConfig,
    targetUserId: String? = null,
    onOpenEditProfile: () -> Unit,
    onOpenFriendChat: ((UserProfileModel) -> Unit)? = null,
    onSetDeveloperMode: (Boolean) -> Unit = {},
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val forumRepository = remember { ForumRepository(context) }
    var myUid by remember { mutableStateOf(Firebase.auth.currentUser?.uid ?: "") }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            myUid = auth.currentUser?.uid ?: ""
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }
    val profileUid = targetUserId?.ifBlank { myUid } ?: myUid
    val isMyProfile = profileUid == myUid

    var profileModel by remember { mutableStateOf<UserProfileModel?>(null) }
    var userPosts by remember { mutableStateOf<List<ForumPost>>(emptyList()) }
    var isFollowing by remember { mutableStateOf(false) }
    var selectedPostForDetail by remember { mutableStateOf<ForumPost?>(null) }
    var showStatsDialogTitle by remember { mutableStateOf<String?>(null) }
    var statsDialogList by remember { mutableStateOf<List<String>>(emptyList()) }
    var resolvedStatsProfiles by remember { mutableStateOf<Map<String, UserProfileModel>>(emptyMap()) }
    var showDeveloperPasswordDialog by remember { mutableStateOf(false) }
    var showProfileMenu by remember { mutableStateOf(false) }
    var showBlockConfirm by remember { mutableStateOf(false) }
    val isBlocked = currentConfig.blockedUserIds.contains(profileUid)

    DisposableEffect(
        profileUid,
        currentConfig.userName,
        currentConfig.userUsername,
        currentConfig.userAvatarPath,
        currentConfig.userFullBodyPhotoPath,
        currentConfig.userAboutForAi,
        currentConfig.unlockedAchievements
    ) {
        val localAchievements = if (isMyProfile) {
            ProfileAchievements.normalizeIds(currentConfig.unlockedAchievements)
        } else {
            emptyList()
        }
        if (profileUid.isBlank()) {
            profileModel = UserProfileModel(
                userId = "",
                displayName = if (isMyProfile) currentConfig.userName.ifBlank { "Usuario" } else "Usuario",
                username = if (isMyProfile) currentConfig.userUsername else "",
                photoUrl = if (isMyProfile) currentConfig.userAvatarPath else null,
                bannerPath = if (isMyProfile) currentConfig.userFullBodyPhotoPath else null,
                aboutForAi = if (isMyProfile) currentConfig.userAboutForAi else "",
                unlockedAchievements = localAchievements
            )
            return@DisposableEffect onDispose {}
        }
        val db = FirestoreSyncManager.getFirestore(context)
        val listener = db.collection("profiles").document(profileUid)
            .addSnapshotListener { doc, error ->
                if (error != null || doc == null || !doc.exists()) {
                    profileModel = UserProfileModel(
                        userId = profileUid,
                        displayName = if (isMyProfile) currentConfig.userName.ifBlank { "Usuario" } else "Usuario",
                        username = if (isMyProfile) currentConfig.userUsername else "",
                        photoUrl = if (isMyProfile) currentConfig.userAvatarPath else null,
                        bannerPath = if (isMyProfile) currentConfig.userFullBodyPhotoPath else null,
                        aboutForAi = if (isMyProfile) currentConfig.userAboutForAi else "",
                        unlockedAchievements = localAchievements
                    )
                    return@addSnapshotListener
                }
                val data = doc.data
                val followers = (data?.get("followersList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val following = (data?.get("followingList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val docAchievements = ProfileAchievements.normalizeIds(
                    (data?.get("unlockedAchievements") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                )
                val docPhoto = (data?.get("photoUrl") as? String)?.ifBlank { null }
                val bannerFromDoc = (data?.get("bannerPath") as? String)?.ifBlank { null }
                val docUsername = (data?.get("username") as? String)?.trim().orEmpty()
                profileModel = UserProfileModel(
                    userId = profileUid,
                    displayName = if (isMyProfile && currentConfig.userName.isNotBlank()) {
                        currentConfig.userName
                    } else {
                        (data?.get("displayName") as? String)?.ifBlank { null } ?: "Usuario"
                    },
                    username = if (isMyProfile && currentConfig.userUsername.isNotBlank()) {
                        currentConfig.userUsername
                    } else {
                        docUsername
                    },
                    email = data?.get("email") as? String ?: "",
                    photoUrl = if (isMyProfile && !currentConfig.userAvatarPath.isNullOrBlank()) {
                        currentConfig.userAvatarPath
                    } else {
                        docPhoto
                    },
                    bannerPath = if (isMyProfile && !currentConfig.userFullBodyPhotoPath.isNullOrBlank()) {
                        currentConfig.userFullBodyPhotoPath
                    } else {
                        bannerFromDoc ?: ""
                    },
                    aboutForAi = if (isMyProfile && currentConfig.userAboutForAi.isNotBlank()) {
                        currentConfig.userAboutForAi
                    } else {
                        data?.get("aboutForAi") as? String ?: ""
                    },
                    followersCount = followers.size,
                    followingCount = following.size,
                    followersList = followers,
                    followingList = following,
                    isDeveloper = (data?.get("isDeveloper") as? Boolean) ?: false,
                    unlockedAchievements = docAchievements
                )
                isFollowing = followers.contains(myUid)
            }
        onDispose { listener.remove() }
    }

    LaunchedEffect(statsDialogList) {
        if (statsDialogList.isNotEmpty()) {
            val fetched = FirestoreSyncManager.fetchProfilesByIds(context, statsDialogList)
            resolvedStatsProfiles = fetched.associateBy { it.userId }
        }
    }

    LaunchedEffect(profileUid, myUid) {
        if (myUid.isBlank() || profileUid.isBlank()) {
            userPosts = emptyList()
        } else {
            forumRepository.observePosts().collectLatest { allPosts ->
                userPosts = allPosts.filter { it.authorId == profileUid }
            }
        }
    }

    val model = profileModel ?: UserProfileModel(
        userId = profileUid,
        displayName = if (isMyProfile) currentConfig.userName.ifBlank { "Usuario" } else "Usuario",
        username = if (isMyProfile) currentConfig.userUsername else "",
        photoUrl = if (isMyProfile) currentConfig.userAvatarPath else null,
        bannerPath = if (isMyProfile) currentConfig.userFullBodyPhotoPath else null,
        aboutForAi = if (isMyProfile) currentConfig.userAboutForAi else "",
        unlockedAchievements = if (isMyProfile) {
            ProfileAchievements.normalizeIds(currentConfig.unlockedAchievements)
        } else {
            emptyList()
        }
    )
    val displayedAchievements = remember(
        isMyProfile,
        currentConfig.unlockedAchievements,
        model.unlockedAchievements
    ) {
        ProfileAchievements.normalizeIds(
            if (isMyProfile) {
                currentConfig.unlockedAchievements + model.unlockedAchievements
            } else {
                model.unlockedAchievements
            }
        )
    }
    val isProfileDeveloper = if (isMyProfile) currentConfig.isDeveloperMode else model.isDeveloper
    val isMutualFriend = !isMyProfile &&
        myUid.isNotBlank() &&
        model.followersList.contains(myUid) &&
        model.followingList.contains(myUid)
    val extended = NexoThemeTokens.colors

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            // Banner & Header Section
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                ) {
                    // Banner Image or Modern Gradient
                    val bannerModel = remember(model.bannerPath) {
                        resolveComposeImageModel(model.bannerPath)
                    }
                    if (bannerModel != null) {
                        AsyncImage(
                            model = bannerModel,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(170.dp)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(170.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.4f))
                                    )
                                )
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(170.dp)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primaryContainer,
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        )
                                    )
                                )
                        )
                    }

                    // Top Bar Back Button
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(16.dp)
                            .minimumInteractiveComponentSize()
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), CircleShape)
                    ) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Volver")
                    }

                    // Top Bar More Options (3-dots) Menu for other users' profiles
                    if (!isMyProfile && profileUid.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(16.dp)
                        ) {
                            IconButton(
                                onClick = { showProfileMenu = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), CircleShape)
                                    .testTag("profile_more_options_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.profile_more_options_cd),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            DropdownMenu(
                                expanded = showProfileMenu,
                                onDismissRequest = { showProfileMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(
                                                if (isBlocked) R.string.profile_unblock_user else R.string.profile_block_user
                                            ),
                                            color = if (isBlocked) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.error
                                            },
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isBlocked) Icons.Rounded.Check else Icons.Rounded.Block,
                                            contentDescription = null,
                                            tint = if (isBlocked) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.error
                                            }
                                        )
                                    },
                                    onClick = {
                                        showProfileMenu = false
                                        showBlockConfirm = true
                                    },
                                    modifier = Modifier.testTag("profile_block_menu_item")
                                )
                            }
                        }
                    }

                    // Avatar overlapping banner
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 20.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(3.dp, MaterialTheme.colorScheme.surface),
                            shadowElevation = 4.dp,
                            modifier = Modifier.size(92.dp)
                        ) {
                            UserAvatar(
                                avatarPath = model.photoUrl,
                                photoUrl = model.photoUrl,
                                userName = model.displayName,
                                size = 92.dp
                            )
                        }
                    }
                }
            }

            // User Info & Bio Section
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = model.displayName.ifBlank { "Usuario" },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isProfileDeveloper) {
                                    DeveloperVerifiedBadge(
                                        displayName = model.displayName,
                                        iconSize = 20.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Verified,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (isMutualFriend) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Favorite,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "Amigos",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                            val handle = model.effectiveHandle()
                            if (handle.isNotBlank()) {
                                Text(
                                    text = "@$handle",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (isMyProfile) {
                            Button(
                                onClick = onOpenEditProfile,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                border = BorderStroke(1.dp, extended.subtleBorder),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("edit_profile_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Modificar perfil", fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isMutualFriend && onOpenFriendChat != null) {
                                    Button(
                                        onClick = { onOpenFriendChat(model) },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("friend_profile_chat_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ChatBubbleOutline,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Chatear", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                Button(
                                    onClick = {
                                        scope.launch {
                                            val res = FirestoreSyncManager.toggleFollowUser(context, profileUid)
                                            if (res.isSuccess) {
                                                isFollowing = res.getOrDefault(false)
                                                val msg = if (isFollowing) "¡Ahora sigues a ${model.displayName}!" else "Dejaste de seguir"
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(context, res.exceptionOrNull()?.message ?: "Inicia sesión con Google para seguir usuarios", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isFollowing) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary,
                                        contentColor = if (isFollowing) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("profile_follow_button")
                                ) {
                                    Icon(
                                        imageVector = if (isFollowing) Icons.Rounded.PersonRemove else Icons.Rounded.PersonAdd,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isFollowing) "Siguiendo" else "Seguir",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    // Followers / Following / Posts stats row (Social media style)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, extended.subtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProfileStatItem(
                                count = userPosts.size,
                                label = "Publicaciones",
                                icon = Icons.Rounded.Feed,
                                onClick = {}
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(28.dp)
                                    .background(extended.subtleBorder)
                            )
                            ProfileStatItem(
                                count = model.followersCount,
                                label = "Seguidores",
                                icon = Icons.Rounded.People,
                                onClick = {
                                    showStatsDialogTitle = "Seguidores (${model.followersCount})"
                                    statsDialogList = model.followersList
                                }
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(28.dp)
                                    .background(extended.subtleBorder)
                            )
                            ProfileStatItem(
                                count = model.followingCount,
                                label = "Siguiendo",
                                icon = Icons.Rounded.PersonPin,
                                onClick = {
                                    showStatsDialogTitle = "Siguiendo (${model.followingCount})"
                                    statsDialogList = model.followingList
                                }
                            )
                        }
                    }

                    // Bio / About for AI card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Lo que sabe la IA sobre ti",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = model.aboutForAi.ifBlank { "Sin descripción personalizada para las IAs aún." },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    ProfileAchievementsSection(
                        unlockedIds = displayedAchievements
                    )

                    if (isMyProfile) {
                        val unlockedToastText = stringResource(R.string.profile_developer_unlocked_toast)
                        val disabledToastText = stringResource(R.string.profile_developer_disabled_toast)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (currentConfig.isDeveloperMode) {
                                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (currentConfig.isDeveloperMode) {
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                                } else {
                                    extended.subtleBorder
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    if (!currentConfig.isDeveloperMode) {
                                        showDeveloperPasswordDialog = true
                                    }
                                }
                                .testTag("profile_developer_access_card")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(
                                            if (currentConfig.isDeveloperMode) {
                                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)
                                            } else {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                            }
                                        )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Code,
                                        contentDescription = null,
                                        tint = if (currentConfig.isDeveloperMode) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.profile_developer_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (currentConfig.isDeveloperMode) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.tertiaryContainer
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.profile_developer_active_badge),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = stringResource(
                                            if (currentConfig.isDeveloperMode) {
                                                R.string.profile_developer_unlocked_subtitle
                                            } else {
                                                R.string.profile_developer_locked_subtitle
                                            }
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (currentConfig.isDeveloperMode) {
                                    TextButton(
                                        onClick = {
                                            onSetDeveloperMode(false)
                                            Toast.makeText(context, disabledToastText, Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("profile_developer_disable_button")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.profile_developer_disable_cta),
                                            color = MaterialTheme.colorScheme.error,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { showDeveloperPasswordDialog = true },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("profile_developer_unlock_button")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.profile_developer_unlock_cta),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        if (showDeveloperPasswordDialog) {
                            DeveloperConsolePasswordDialog(
                                title = stringResource(R.string.profile_developer_password_title),
                                subtitle = stringResource(R.string.profile_developer_password_subtitle),
                                onDismiss = { showDeveloperPasswordDialog = false },
                                onAuthenticated = {
                                    showDeveloperPasswordDialog = false
                                    onSetDeveloperMode(true)
                                    Toast.makeText(context, unlockedToastText, Toast.LENGTH_LONG).show()
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GridOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Publicaciones en la Comunidad",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "${userPosts.size}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (userPosts.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forum,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "Sin publicaciones en el foro todavía",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(userPosts, key = { it.id }) { post ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        ForumPostCard(
                            post = post,
                            currentUserId = myUid,
                            authorProfile = model,
                            currentConfig = currentConfig,
                            useCardContainer = true,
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
                            }
                        )
                    }
                }
            }
        }
    }

    selectedPostForDetail?.let { selected ->
        val livePost = userPosts.firstOrNull { it.id == selected.id } ?: selected
        ForumPostDetailSheet(
            post = livePost,
            currentUserId = myUid,
            currentConfig = currentConfig,
            authorProfiles = mapOf(model.userId to model),
            forumRepository = forumRepository,
            onOpenProfileAuth = {
                selectedPostForDetail = null
                onOpenEditProfile()
            },
            onDismiss = { selectedPostForDetail = null }
        )
    }

    showStatsDialogTitle?.let { title ->
        AlertDialog(
            onDismissRequest = { showStatsDialogTitle = null },
            title = {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                if (statsDialogList.isEmpty()) {
                    Text(
                        text = "Aún no hay usuarios en esta lista.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        statsDialogList.forEach { uid ->
                            val resolved = resolvedStatsProfiles[uid]
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                UserAvatar(
                                    avatarPath = resolved?.photoUrl,
                                    photoUrl = resolved?.photoUrl,
                                    userName = resolved?.displayName ?: if (uid == myUid) "Tú" else "Usuario",
                                    size = 32.dp
                                )
                                Text(
                                    text = when {
                                        uid == myUid -> "Tú"
                                        !resolved?.displayName.isNullOrBlank() -> resolved!!.displayName
                                        else -> "Usuario"
                                    },
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                val itemIsDev = if (uid == myUid) currentConfig.isDeveloperMode else (resolved?.isDeveloper == true)
                                if (itemIsDev) {
                                    DeveloperVerifiedBadge(
                                        displayName = resolved?.displayName.orEmpty(),
                                        iconSize = 16.dp
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStatsDialogTitle = null }) {
                    Text("Cerrar")
                }
            }
        )
    }

    if (showBlockConfirm && !isMyProfile && profileUid.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { showBlockConfirm = false },
            icon = {
                Icon(
                    imageVector = if (isBlocked) Icons.Rounded.Check else Icons.Rounded.Block,
                    contentDescription = null,
                    tint = if (isBlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    stringResource(
                        if (isBlocked) R.string.profile_unblock_confirm_title else R.string.profile_block_confirm_title
                    )
                )
            },
            text = {
                Text(
                    stringResource(
                        if (isBlocked) R.string.profile_unblock_confirm_body else R.string.profile_block_confirm_body
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockConfirm = false
                        scope.launch {
                            val res = if (isBlocked) {
                                FirestoreSyncManager.unblockUser(context, profileUid)
                            } else {
                                FirestoreSyncManager.blockUser(context, profileUid)
                            }
                            if (res.isSuccess) {
                                val toastMsg = if (isBlocked) {
                                    context.getString(R.string.profile_unblocked_toast)
                                } else {
                                    context.getString(R.string.profile_blocked_toast)
                                }
                                Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(
                                    context,
                                    res.exceptionOrNull()?.message ?: "Error",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isBlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("profile_block_confirm_button")
                ) {
                    Text(
                        stringResource(
                            if (isBlocked) R.string.profile_unblock_confirm_cta else R.string.profile_block_confirm_cta
                        )
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBlockConfirm = false },
                    modifier = Modifier.testTag("profile_block_cancel_button")
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
fun ProfileStatItem(
    count: Int,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "$count",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
