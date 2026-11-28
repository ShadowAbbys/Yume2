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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.data.local.SocialNotification
import com.example.data.local.SocialNotificationType
import com.example.ui.screens.formatRelativeForumTime
import com.example.ui.theme.NexoThemeTokens

private enum class NotificationFilterTab(val label: String) {
    ALL("Todas"),
    UNREAD("No leídas"),
    INTERACTIONS("Me gusta y comentarios"),
    FOLLOWERS("Seguidores")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForumNotificationsSheet(
    notifications: List<SocialNotification>,
    isAuthenticated: Boolean,
    onMarkAllRead: () -> Unit,
    onOpenNotification: (SocialNotification) -> Unit,
    onOpenActorProfile: (String) -> Unit,
    onOpenAuth: () -> Unit,
    onDismiss: () -> Unit
) {
    val extended = NexoThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedFilter by remember { mutableStateOf(NotificationFilterTab.ALL) }
    val unreadCount = remember(notifications) { notifications.count { !it.read } }

    val filteredNotifications = remember(notifications, selectedFilter) {
        when (selectedFilter) {
            NotificationFilterTab.ALL -> notifications
            NotificationFilterTab.UNREAD -> notifications.filter { !it.read }
            NotificationFilterTab.INTERACTIONS -> notifications.filter {
                it.type == SocialNotificationType.LIKE || it.type == SocialNotificationType.COMMENT
            }
            NotificationFilterTab.FOLLOWERS -> notifications.filter {
                it.type == SocialNotificationType.FOLLOW
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Notificaciones",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (unreadCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (unreadCount > 0) {
                    TextButton(
                        onClick = onMarkAllRead,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("notifications_mark_all_read")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Marcar leídas", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (!isAuthenticated) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsNone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Conecta tu cuenta",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Inicia sesión con Google en Mi Perfil para recibir avisos cuando den me gusta, comenten tus publicaciones o te sigan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(onClick = onOpenAuth, shape = CircleShape) {
                            Text("Ir a Mi Perfil")
                        }
                    }
                }
            } else {
                // Filter Pills
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    NotificationFilterTab.entries.forEach { tab ->
                        FilterChip(
                            selected = selectedFilter == tab,
                            onClick = { selectedFilter = tab },
                            label = { Text(tab.label, maxLines = 1) },
                            modifier = Modifier.testTag("notif_filter_${tab.name.lowercase()}")
                        )
                    }
                }

                HorizontalDivider(thickness = 0.8.dp, color = extended.subtleBorder.copy(alpha = 0.7f))

                if (filteredNotifications.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsNone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(16.dp)
                                        .size(32.dp)
                                )
                            }
                            Text(
                                text = if (selectedFilter == NotificationFilterTab.UNREAD) {
                                    "Estás al día"
                                } else {
                                    "Sin notificaciones aún"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Aquí verás cuando alguien le dé me gusta a tus publicaciones, comente o comience a seguirte.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 28.dp)
                    ) {
                        items(filteredNotifications, key = { it.id }) { notif ->
                            SocialNotificationRow(
                                notification = notif,
                                onClick = { onOpenNotification(notif) },
                                onActorClick = {
                                    if (notif.actorUid.isNotBlank()) {
                                        onOpenActorProfile(notif.actorUid)
                                    }
                                }
                            )
                            HorizontalDivider(thickness = 0.6.dp, color = extended.subtleBorder.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SocialNotificationRow(
    notification: SocialNotification,
    onClick: () -> Unit,
    onActorClick: () -> Unit
) {
    val extended = NexoThemeTokens.colors
    val rowBg = if (!notification.read) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.16f)
    } else {
        Color.Transparent
    }
    val (eventIcon, eventTint, actionPhrase) = when (notification.type) {
        SocialNotificationType.FOLLOW -> Triple(
            Icons.Rounded.PersonAdd,
            MaterialTheme.colorScheme.tertiary,
            "comenzó a seguirte"
        )
        SocialNotificationType.COMMENT -> Triple(
            Icons.Rounded.ChatBubble,
            MaterialTheme.colorScheme.primary,
            "comentó en tu publicación"
        )
        else -> Triple(
            Icons.Rounded.Favorite,
            Color(0xFFE91E63),
            "le dio me gusta a tu publicación"
        )
    }
    val relativeTime = remember(notification.createdAt) {
        formatRelativeForumTime(notification.createdAt)
    }

    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("social_notification_item_${notification.id}")
    ) {
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .size(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = eventIcon,
                contentDescription = null,
                tint = eventTint,
                modifier = Modifier.size(22.dp)
            )
        }

        Box(
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onActorClick)
        ) {
            UserAvatar(
                avatarPath = notification.actorAvatarUrl.takeIf { it.isNotBlank() },
                photoUrl = notification.actorAvatarUrl.takeIf { it.isNotBlank() },
                userName = notification.actorName,
                size = 40.dp
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)) {
                            append(notification.actorName.ifBlank { "Usuario" })
                        }
                        if (notification.actorUsername.isNotBlank()) {
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                                append(" @${notification.actorUsername.removePrefix("@")}")
                            }
                        }
                        append(" ")
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface)) {
                            append(actionPhrase)
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )

                Text(
                    text = relativeTime,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!notification.read) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }

            if (notification.commentPreview.isNotBlank()) {
                Text(
                    text = "\"${notification.commentPreview}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (notification.postPreview.isNotBlank() && notification.type != SocialNotificationType.FOLLOW) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(0.6.dp, extended.subtleBorder.copy(alpha = 0.7f))
                ) {
                    Text(
                        text = notification.postPreview,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
