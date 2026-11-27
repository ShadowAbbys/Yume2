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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.ForumPost
import com.example.data.local.UserProfileModel
import com.example.data.preferences.ApiConfig
import com.example.data.remote.FirestoreSyncManager
import com.example.data.repository.ForumRepository
import com.example.ui.components.UserAvatar
import com.example.ui.theme.NexoThemeTokens
import com.google.firebase.Firebase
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
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val forumRepository = remember { ForumRepository(context) }
    val myUid = Firebase.auth.currentUser?.uid ?: ""
    val profileUid = targetUserId?.ifBlank { myUid } ?: myUid
    val isMyProfile = profileUid == myUid

    var profileModel by remember { mutableStateOf<UserProfileModel?>(null) }
    var userPosts by remember { mutableStateOf<List<ForumPost>>(emptyList()) }
    var isFollowing by remember { mutableStateOf(false) }
    var selectedPostForDetail by remember { mutableStateOf<ForumPost?>(null) }
    var showStatsDialogTitle by remember { mutableStateOf<String?>(null) }
    var statsDialogList by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(profileUid, currentConfig.userName, currentConfig.userAvatarPath, currentConfig.userFullBodyPhotoPath, currentConfig.userAboutForAi) {
        val db = FirestoreSyncManager.getFirestore(context)
        try {
            val doc = db.collection("profiles").document(profileUid).get().await()
            if (doc.exists()) {
                val data = doc.data
                val followers = (data?.get("followersList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val following = (data?.get("followingList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val bannerFromDoc = data?.get("bannerPath") as? String
                profileModel = UserProfileModel(
                    userId = profileUid,
                    displayName = data?.get("displayName") as? String ?: if (isMyProfile) currentConfig.userName else "Usuario",
                    email = data?.get("email") as? String ?: "",
                    photoUrl = data?.get("photoUrl") as? String ?: if (isMyProfile) currentConfig.userAvatarPath else null,
                    bannerPath = if (!bannerFromDoc.isNullOrBlank()) bannerFromDoc else if (isMyProfile) currentConfig.userFullBodyPhotoPath else "",
                    aboutForAi = data?.get("aboutForAi") as? String ?: if (isMyProfile) currentConfig.userAboutForAi else "",
                    followersCount = followers.size,
                    followingCount = following.size,
                    followersList = followers,
                    followingList = following
                )
                isFollowing = followers.contains(myUid)
            } else {
                profileModel = UserProfileModel(
                    userId = profileUid,
                    displayName = if (isMyProfile) currentConfig.userName.ifBlank { "Usuario" } else "Usuario",
                    photoUrl = if (isMyProfile) currentConfig.userAvatarPath else null,
                    bannerPath = if (isMyProfile) currentConfig.userFullBodyPhotoPath else null,
                    aboutForAi = if (isMyProfile) currentConfig.userAboutForAi else ""
                )
            }
        } catch (e: Exception) {
            profileModel = UserProfileModel(
                userId = profileUid,
                displayName = if (isMyProfile) currentConfig.userName.ifBlank { "Usuario" } else "Usuario",
                photoUrl = if (isMyProfile) currentConfig.userAvatarPath else null,
                bannerPath = if (isMyProfile) currentConfig.userFullBodyPhotoPath else null,
                aboutForAi = if (isMyProfile) currentConfig.userAboutForAi else ""
            )
        }
    }

    LaunchedEffect(profileUid) {
        forumRepository.observePosts().collectLatest { allPosts ->
            userPosts = allPosts.filter { it.authorId == profileUid }
        }
    }

    val model = profileModel ?: UserProfileModel(
        userId = profileUid,
        displayName = if (isMyProfile) currentConfig.userName.ifBlank { "Usuario" } else "Usuario",
        photoUrl = if (isMyProfile) currentConfig.userAvatarPath else null,
        bannerPath = if (isMyProfile) currentConfig.userFullBodyPhotoPath else null,
        aboutForAi = if (isMyProfile) currentConfig.userAboutForAi else ""
    )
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
                    if (!model.bannerPath.isNullOrBlank()) {
                        AsyncImage(
                            model = model.bannerPath,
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
                            .padding(16.dp)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), CircleShape)
                    ) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Volver")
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = model.displayName.ifBlank { "Usuario" },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (model.email.isNotBlank()) {
                                Text(
                                    text = "@${model.email.substringBefore("@")}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                    .height(42.dp)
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
                            Button(
                                onClick = {
                                    scope.launch {
                                        val res = FirestoreSyncManager.toggleFollowUser(context, profileUid)
                                        if (res.isSuccess) {
                                            isFollowing = res.getOrDefault(false)
                                            profileModel = model.copy(
                                                followersCount = if (isFollowing) model.followersCount + 1 else maxOf(0, model.followersCount - 1)
                                            )
                                            val msg = if (isFollowing) "¡Ahora sigues a ${model.displayName}!" else "Dejaste de seguir"
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "Inicia sesión con Google para seguir usuarios", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isFollowing) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary,
                                    contentColor = if (isFollowing) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.height(42.dp)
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
                            onLikeClick = {
                                scope.launch { forumRepository.toggleLike(post.id) }
                            },
                            onCommentClick = { selectedPostForDetail = post },
                            onDeletePost = {
                                scope.launch {
                                    forumRepository.deletePost(post.id)
                                    Toast.makeText(context, "Publicación eliminada", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    selectedPostForDetail?.let { post ->
        ForumPostDetailSheet(
            post = post,
            currentUserId = myUid,
            forumRepository = forumRepository,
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = if (uid == myUid) "Tú" else "Usuario",
                                    style = MaterialTheme.typography.bodyMedium
                                )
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
