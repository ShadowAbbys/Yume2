package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HeartBroken
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoodBad
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AiProfileEntity
import com.example.data.local.RelationshipStatsLogic
import com.example.data.local.RelationshipStatsSnapshot
import com.example.ui.theme.NexoThemeTokens
import kotlin.math.roundToInt

@Composable
fun DraggableRelationshipStatsFab(
    profile: AiProfileEntity?,
    containerWidthPx: Float,
    containerHeightPx: Float,
    topPaddingPx: Float,
    bottomPaddingPx: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    val density = LocalDensity.current
    val marginPx = with(density) { 12.dp.toPx() }
    val snapshot = remember(
        profile?.id,
        profile?.affection,
        profile?.disgust,
        profile?.relationshipProgress
    ) {
        profile?.let { RelationshipStatsLogic.snapshotFromProfile(it) }
            ?: RelationshipStatsSnapshot(affection = 20, disgust = 0, relationshipProgress = 10)
    }

    var fabSize by remember { mutableStateOf(IntSize.Zero) }
    val minX = marginPx
    val maxX = (containerWidthPx - fabSize.width.toFloat() - marginPx).coerceAtLeast(minX)
    val minY = (topPaddingPx + marginPx).coerceAtLeast(marginPx)
    val maxY = (containerHeightPx - bottomPaddingPx - fabSize.height.toFloat() - marginPx)
        .coerceAtLeast(minY)

    var initialized by rememberSaveable(profile?.id) { mutableStateOf(false) }
    var offsetX by rememberSaveable(profile?.id) { mutableFloatStateOf(0f) }
    var offsetY by rememberSaveable(profile?.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(containerWidthPx, containerHeightPx, topPaddingPx, bottomPaddingPx, fabSize) {
        if (containerWidthPx > 0f && fabSize.width > 0) {
            if (!initialized) {
                offsetX = maxX
                offsetY = minY + with(density) { 8.dp.toPx() }
                initialized = true
            } else {
                offsetX = offsetX.coerceIn(minX, maxX)
                offsetY = offsetY.coerceIn(minY, maxY)
            }
        }
    }

    val isDisgustDominant = snapshot.disgust > snapshot.affection + 20
    val accentColor = when {
        isDisgustDominant -> MaterialTheme.colorScheme.error
        snapshot.is200CapUnlocked -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shadowElevation = 6.dp,
        tonalElevation = 3.dp,
        border = BorderStroke(
            width = 1.2.dp,
            color = accentColor.copy(alpha = 0.45f)
        ),
        modifier = modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .onSizeChanged { fabSize = it }
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .pointerInput(minX, maxX, minY, maxY) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    offsetX = (offsetX + dragAmount.x).coerceIn(minX, maxX)
                    offsetY = (offsetY + dragAmount.y).coerceIn(minY, maxY)
                }
            }
            .testTag("chat_floating_stats_button")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DragIndicator,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(15.dp)
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            if (isDisgustDominant) {
                                listOf(
                                    MaterialTheme.colorScheme.error,
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.78f)
                                )
                            } else {
                                listOf(extended.bubbleOutgoingStart, extended.bubbleOutgoingEnd)
                            }
                        )
                    )
            ) {
                Icon(
                    imageVector = if (isDisgustDominant) {
                        Icons.Rounded.HeartBroken
                    } else {
                        Icons.Rounded.Favorite
                    },
                    contentDescription = stringResource(R.string.stats_floating_desc),
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Text(
                    text = "${snapshot.relationshipProgress}%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isDisgustDominant) {
                        "Disgusto ${snapshot.disgust}"
                    } else {
                        "Cariño ${snapshot.affection}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RelationshipStatsSheet(
    profiles: List<AiProfileEntity>,
    initialPersonaId: String?,
    onResetStats: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val safeProfiles = profiles.ifEmpty { return }
    var selectedPersonaId by rememberSaveable(initialPersonaId) {
        mutableStateOf(
            initialPersonaId?.takeIf { id -> safeProfiles.any { it.id == id } }
                ?: safeProfiles.first().id
        )
    }
    val activeProfile = safeProfiles.firstOrNull { it.id == selectedPersonaId }
        ?: safeProfiles.first()
    val snapshot = remember(
        activeProfile.id,
        activeProfile.affection,
        activeProfile.disgust,
        activeProfile.relationshipProgress
    ) {
        RelationshipStatsLogic.snapshotFromProfile(activeProfile)
    }

    var showResetConfirm by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extended = NexoThemeTokens.colors

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            if (safeProfiles.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    safeProfiles.forEach { member ->
                        val isSelected = member.id == activeProfile.id
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                extended.searchPillBg
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    extended.subtleBorder
                                }
                            ),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { selectedPersonaId = member.id }
                                .testTag("stats_member_chip_${member.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)
                            ) {
                                PersonaAvatar(
                                    profile = member,
                                    size = 24.dp,
                                    showOnlineDot = false
                                )
                                Text(
                                    text = member.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Header with character avatar and current attitude summary
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                PersonaAvatar(
                    profile = activeProfile,
                    size = 56.dp,
                    showOnlineDot = true
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.stats_sheet_title, activeProfile.name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (activeProfile.tagline.isNotBlank()) {
                        Text(
                            text = activeProfile.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Current treatment banner
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.stats_current_attitude),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = RelationshipStatsLogic.describeCurrentTreatment(snapshot),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Stat 1: Cariño
            NumericStatCard(
                icon = Icons.Rounded.Favorite,
                label = stringResource(R.string.stats_affection_label),
                value = snapshot.affection,
                maxVisualScale = RelationshipStatsSnapshot.MAX_AFFECTION,
                milestoneFraction = RelationshipStatsSnapshot.UNLOCK_200_AFFECTION_THRESHOLD.toFloat() /
                    RelationshipStatsSnapshot.MAX_AFFECTION.toFloat(),
                milestoneLabel = "500 desbloquea 200%",
                description = stringResource(R.string.stats_affection_desc),
                accentColor = MaterialTheme.colorScheme.primary,
                trackColor = extended.searchPillBg,
                borderColor = extended.subtleBorder,
                testTag = "stat_card_affection"
            )

            // Stat 2: Disgusto
            NumericStatCard(
                icon = Icons.Rounded.MoodBad,
                label = stringResource(R.string.stats_disgust_label),
                value = snapshot.disgust,
                maxVisualScale = RelationshipStatsSnapshot.MAX_DISGUST,
                milestoneFraction = null,
                milestoneLabel = null,
                description = stringResource(R.string.stats_disgust_desc),
                accentColor = MaterialTheme.colorScheme.error,
                trackColor = extended.searchPillBg,
                borderColor = extended.subtleBorder,
                testTag = "stat_card_disgust"
            )

            // Stat 3: Avance de la relación (0% -> 100% -> 200% unlocked at 500 Cariño)
            RelationshipProgressCard(
                personaName = activeProfile.displayName(),
                snapshot = snapshot,
                trackColor = extended.searchPillBg,
                borderColor = extended.subtleBorder
            )

            OutlinedButton(
                onClick = { showResetConfirm = true },
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("reset_relationship_stats_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.stats_reset_button))
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(stringResource(R.string.stats_reset_button)) },
            text = {
                Text(
                    "Se restablecerán Cariño (20), Disgusto (0) y Avance (10%) con ${activeProfile.name}."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetStats(activeProfile.id)
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("confirm_reset_stats_button")
                ) {
                    Text(stringResource(R.string.stats_reset_button))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun NumericStatCard(
    icon: ImageVector,
    label: String,
    value: Int,
    maxVisualScale: Int,
    milestoneFraction: Float?,
    milestoneLabel: String?,
    description: String,
    accentColor: Color,
    trackColor: Color,
    borderColor: Color,
    testTag: String
) {
    val animatedFraction by animateFloatAsState(
        targetValue = (value.toFloat() / maxVisualScale.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(420),
        label = "stat_bar_$testTag"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = value.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(trackColor)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedFraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(accentColor)
                )
                if (milestoneFraction != null) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Spacer(modifier = Modifier.weight(milestoneFraction.coerceIn(0.01f, 0.99f)))
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f))
                        )
                        Spacer(modifier = Modifier.weight((1f - milestoneFraction).coerceIn(0.01f, 0.99f)))
                    }
                }
            }

            if (milestoneLabel != null) {
                Text(
                    text = milestoneLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RelationshipProgressCard(
    personaName: String,
    snapshot: RelationshipStatsSnapshot,
    trackColor: Color,
    borderColor: Color
) {
    val extended = NexoThemeTokens.colors
    val firstTierFraction by animateFloatAsState(
        targetValue = (snapshot.relationshipProgress.coerceAtMost(100) / 100f).coerceIn(0f, 1f),
        animationSpec = tween(420),
        label = "progress_tier_1"
    )
    val secondTierFraction by animateFloatAsState(
        targetValue = ((snapshot.relationshipProgress - 100).coerceAtLeast(0) / 100f).coerceIn(0f, 1f),
        animationSpec = tween(420),
        label = "progress_tier_2"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stat_card_relationship_progress")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Insights,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.stats_progress_label),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "${snapshot.relationshipProgress}% / ${snapshot.maxProgressCap}%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Segmented 0%..100% + 100%..200% bar
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // 0% -> 100%
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(trackColor)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(firstTierFraction)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(extended.bubbleOutgoingStart, extended.bubbleOutgoingEnd)
                                )
                            )
                    )
                }

                // 100% -> 200% (locked until Cariño >= 500)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(
                            if (snapshot.is200CapUnlocked) {
                                trackColor
                            } else {
                                trackColor.copy(alpha = 0.5f)
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = if (snapshot.is200CapUnlocked) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                            } else {
                                borderColor
                            },
                            shape = CircleShape
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(secondTierFraction)
                            .fillMaxHeight()
                            .align(Alignment.CenterStart)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.secondary,
                                        MaterialTheme.colorScheme.primary
                                    )
                                )
                            )
                    )
                }
            }

            // Cap unlock status pill
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (snapshot.is200CapUnlocked) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                } else {
                    trackColor
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = if (snapshot.is200CapUnlocked) {
                            Icons.Rounded.LockOpen
                        } else {
                            Icons.Rounded.Lock
                        },
                        contentDescription = null,
                        tint = if (snapshot.is200CapUnlocked) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (snapshot.is200CapUnlocked) {
                            stringResource(R.string.stats_cap_unlocked)
                        } else {
                            stringResource(R.string.stats_cap_locked, snapshot.affectionNeededForUnlock)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (snapshot.is200CapUnlocked) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            if (snapshot.hasReachedEternalDevotion || snapshot.hasSurpassed100) {
                val is200 = snapshot.hasReachedEternalDevotion
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (is200) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (is200) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(if (is200) "stats_milestone_200_card" else "stats_milestone_100_plus_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = if (is200) Icons.Rounded.Favorite else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (is200) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(
                                    if (is200) R.string.stats_milestone_200_title else R.string.stats_milestone_100_plus_title
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (is200) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = stringResource(
                                    if (is200) R.string.stats_milestone_200_desc else R.string.stats_milestone_100_plus_desc,
                                    personaName
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.stats_progress_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
