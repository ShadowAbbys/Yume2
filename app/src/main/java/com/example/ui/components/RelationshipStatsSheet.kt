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
    justCharacterEventEnabled: Boolean = true,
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
    val isObsessive = justCharacterEventEnabled && snapshot.hasReached500 && !isDisgustDominant
    val accentColor = when {
        isDisgustDominant -> MaterialTheme.colorScheme.error
        isObsessive -> extended.obsessiveAccent
        snapshot.is200CapUnlocked -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isObsessive) {
            extended.obsessiveContainer.copy(alpha = 0.96f)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
        },
        shadowElevation = 6.dp,
        tonalElevation = 3.dp,
        border = BorderStroke(
            width = if (isObsessive) 1.5.dp else 1.2.dp,
            color = accentColor.copy(alpha = if (isObsessive) 0.72f else 0.45f)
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
                            when {
                                isDisgustDominant -> listOf(
                                    MaterialTheme.colorScheme.error,
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.78f)
                                )
                                isObsessive -> listOf(
                                    extended.obsessiveAccent,
                                    extended.obsessiveAccent.copy(alpha = 0.8f)
                                )
                                else -> listOf(extended.bubbleOutgoingStart, extended.bubbleOutgoingEnd)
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
                    text = if (isObsessive) {
                        stringResource(R.string.stats_obsessive_pill_hint)
                    } else {
                        "${snapshot.relationshipProgress}%"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isObsessive) extended.obsessiveOnContainer else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isDisgustDominant) {
                        "Disgusto ${snapshot.disgust}"
                    } else {
                        "Cariño ${snapshot.affection}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isObsessive) extended.obsessiveAccent else MaterialTheme.colorScheme.onSurfaceVariant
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
    justCharacterEventEnabled: Boolean = true,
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
    var showObsessiveResetBlock by remember { mutableStateOf(false) }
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
                            text = RelationshipStatsLogic.describeCurrentTreatment(
                                snapshot = snapshot,
                                justCharacterEventEnabled = justCharacterEventEnabled
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            val affectionMilestones = listOf(
                (RelationshipStatsSnapshot.UNLOCK_200_AFFECTION_THRESHOLD.toFloat() / RelationshipStatsSnapshot.MAX_AFFECTION) to "200% (500)",
                (RelationshipStatsSnapshot.UNLOCK_300_AFFECTION_THRESHOLD.toFloat() / RelationshipStatsSnapshot.MAX_AFFECTION) to "300% (1.5k)",
                (RelationshipStatsSnapshot.UNLOCK_400_AFFECTION_THRESHOLD.toFloat() / RelationshipStatsSnapshot.MAX_AFFECTION) to "400% (3k)",
                (RelationshipStatsSnapshot.UNLOCK_500_AFFECTION_THRESHOLD.toFloat() / RelationshipStatsSnapshot.MAX_AFFECTION) to "500% (5k)"
            )
            val affectionNextLabel = when {
                !snapshot.is200CapUnlocked ->
                    "500 Cariño desbloquea 200% (faltan ${RelationshipStatsSnapshot.UNLOCK_200_AFFECTION_THRESHOLD - snapshot.affection})"
                !snapshot.is300CapUnlocked ->
                    "1500 Cariño desbloquea 300% (faltan ${RelationshipStatsSnapshot.UNLOCK_300_AFFECTION_THRESHOLD - snapshot.affection})"
                !snapshot.is400CapUnlocked ->
                    "3000 Cariño desbloquea 400% (faltan ${RelationshipStatsSnapshot.UNLOCK_400_AFFECTION_THRESHOLD - snapshot.affection})"
                !snapshot.is500CapUnlocked ->
                    "5000 Cariño desbloquea 500% (faltan ${RelationshipStatsSnapshot.UNLOCK_500_AFFECTION_THRESHOLD - snapshot.affection})"
                else ->
                    "¡Todos los topes desbloqueados hasta el 500%!"
            }

            // Stat 1: Cariño
            NumericStatCard(
                icon = Icons.Rounded.Favorite,
                label = stringResource(R.string.stats_affection_label),
                value = snapshot.affection,
                maxVisualScale = RelationshipStatsSnapshot.MAX_AFFECTION,
                milestones = affectionMilestones,
                milestoneLabel = affectionNextLabel,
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
                milestones = emptyList(),
                milestoneLabel = null,
                description = stringResource(R.string.stats_disgust_desc),
                accentColor = MaterialTheme.colorScheme.error,
                trackColor = extended.searchPillBg,
                borderColor = extended.subtleBorder,
                testTag = "stat_card_disgust"
            )

            // Stat 3: Avance de la relación (0% -> 500%)
            RelationshipProgressCard(
                personaName = activeProfile.displayName(),
                snapshot = snapshot,
                trackColor = extended.searchPillBg,
                borderColor = extended.subtleBorder,
                justCharacterEventEnabled = justCharacterEventEnabled
            )

            OutlinedButton(
                onClick = {
                    if (justCharacterEventEnabled && snapshot.hasReached500) {
                        showObsessiveResetBlock = true
                    } else {
                        showResetConfirm = true
                    }
                },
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
            modifier = Modifier.testTag("stats_reset_confirm_dialog"),
            icon = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            },
            title = { Text(stringResource(R.string.stats_reset_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.stats_reset_confirm_body,
                        activeProfile.displayName()
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetStats(activeProfile.id)
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_reset_stats_button")
                ) {
                    Text(stringResource(R.string.stats_reset_button))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetConfirm = false },
                    modifier = Modifier.testTag("cancel_reset_stats_button")
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showObsessiveResetBlock) {
        AlertDialog(
            onDismissRequest = { showObsessiveResetBlock = false },
            title = { Text(stringResource(R.string.obsessive_block_reset_title, activeProfile.displayName())) },
            text = { Text(stringResource(R.string.obsessive_block_reset_body, activeProfile.displayName())) },
            confirmButton = {
                Button(
                    onClick = { showObsessiveResetBlock = false },
                    modifier = Modifier.testTag("dismiss_obsessive_reset_block_button")
                ) {
                    Text(stringResource(R.string.obsessive_block_cta))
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
    milestones: List<Pair<Float, String>> = emptyList(),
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
                milestones.forEach { (fraction, _) ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Spacer(modifier = Modifier.weight(fraction.coerceIn(0.005f, 0.995f)))
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f))
                        )
                        Spacer(modifier = Modifier.weight((1f - fraction).coerceIn(0.005f, 0.995f)))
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

            if (milestones.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    milestones.forEach { (fraction, mLabel) ->
                        val isReached = value >= (fraction * maxVisualScale).roundToInt()
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isReached) accentColor.copy(alpha = 0.15f) else trackColor.copy(alpha = 0.7f),
                            border = BorderStroke(
                                1.dp,
                                if (isReached) accentColor.copy(alpha = 0.4f) else borderColor
                            )
                        ) {
                            Text(
                                text = (if (isReached) "✓ " else "🔒 ") + mLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isReached) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isReached) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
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
    borderColor: Color,
    justCharacterEventEnabled: Boolean = true
) {
    val extended = NexoThemeTokens.colors
    val tier1Fraction by animateFloatAsState(
        targetValue = (snapshot.relationshipProgress.coerceIn(0, 100) / 100f),
        animationSpec = tween(420),
        label = "progress_tier_1"
    )
    val tier2Fraction by animateFloatAsState(
        targetValue = ((snapshot.relationshipProgress - 100).coerceIn(0, 100) / 100f),
        animationSpec = tween(420),
        label = "progress_tier_2"
    )
    val tier3Fraction by animateFloatAsState(
        targetValue = ((snapshot.relationshipProgress - 200).coerceIn(0, 100) / 100f),
        animationSpec = tween(420),
        label = "progress_tier_3"
    )
    val tier4Fraction by animateFloatAsState(
        targetValue = ((snapshot.relationshipProgress - 300).coerceIn(0, 100) / 100f),
        animationSpec = tween(420),
        label = "progress_tier_4"
    )
    val tier5Fraction by animateFloatAsState(
        targetValue = ((snapshot.relationshipProgress - 400).coerceIn(0, 100) / 100f),
        animationSpec = tween(420),
        label = "progress_tier_5"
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

            // Segmented 0%..500% (5 segments of 100% each)
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Tier 1: 0% -> 100%
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(trackColor)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(tier1Fraction)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(extended.bubbleOutgoingStart, extended.bubbleOutgoingEnd)
                                )
                            )
                    )
                }

                // Tiers 2 to 5: 200%, 300%, 400%, 500%
                val higherTiers = listOf(
                    tier2Fraction to snapshot.is200CapUnlocked,
                    tier3Fraction to snapshot.is300CapUnlocked,
                    tier4Fraction to snapshot.is400CapUnlocked,
                    tier5Fraction to snapshot.is500CapUnlocked
                )
                higherTiers.forEach { (fraction, isUnlocked) ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(12.dp)
                            .clip(CircleShape)
                            .background(if (isUnlocked) trackColor else trackColor.copy(alpha = 0.45f))
                            .border(
                                width = 1.dp,
                                color = if (isUnlocked) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else borderColor,
                                shape = CircleShape
                            )
                    ) {
                        if (isUnlocked) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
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
                }
            }

            // Labels for tiers: 100%, 200%, 300%, 400%, 500%
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                val tierHeaders = listOf(
                    "100%" to true,
                    "200%" to snapshot.is200CapUnlocked,
                    "300%" to snapshot.is300CapUnlocked,
                    "400%" to snapshot.is400CapUnlocked,
                    "500%" to snapshot.is500CapUnlocked
                )
                tierHeaders.forEach { (label, unlocked) ->
                    Text(
                        text = (if (unlocked) "" else "🔒 ") + label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        fontWeight = if (unlocked) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }

            // Cap unlock status pill
            val capText = when {
                snapshot.is500CapUnlocked ->
                    stringResource(R.string.stats_cap_all_unlocked)
                snapshot.is400CapUnlocked ->
                    stringResource(
                        R.string.stats_cap_unlocked_next,
                        400,
                        500,
                        RelationshipStatsSnapshot.UNLOCK_500_AFFECTION_THRESHOLD,
                        (RelationshipStatsSnapshot.UNLOCK_500_AFFECTION_THRESHOLD - snapshot.affection).coerceAtLeast(0)
                    )
                snapshot.is300CapUnlocked ->
                    stringResource(
                        R.string.stats_cap_unlocked_next,
                        300,
                        400,
                        RelationshipStatsSnapshot.UNLOCK_400_AFFECTION_THRESHOLD,
                        (RelationshipStatsSnapshot.UNLOCK_400_AFFECTION_THRESHOLD - snapshot.affection).coerceAtLeast(0)
                    )
                snapshot.is200CapUnlocked ->
                    stringResource(
                        R.string.stats_cap_unlocked_next,
                        200,
                        300,
                        RelationshipStatsSnapshot.UNLOCK_300_AFFECTION_THRESHOLD,
                        (RelationshipStatsSnapshot.UNLOCK_300_AFFECTION_THRESHOLD - snapshot.affection).coerceAtLeast(0)
                    )
                else ->
                    stringResource(
                        R.string.stats_cap_locked_tier,
                        200,
                        RelationshipStatsSnapshot.UNLOCK_200_AFFECTION_THRESHOLD,
                        (RelationshipStatsSnapshot.UNLOCK_200_AFFECTION_THRESHOLD - snapshot.affection).coerceAtLeast(0)
                    )
            }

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
                        text = capText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (snapshot.is200CapUnlocked) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            val highestMilestone = when {
                snapshot.hasReached500 -> 500
                snapshot.hasReached400 -> 400
                snapshot.hasReached300 -> 300
                snapshot.hasReachedEternalDevotion -> 200
                snapshot.hasSurpassed100 -> 100
                else -> 0
            }

            if (highestMilestone > 0) {
                val isObsessiveMilestone = highestMilestone == 500 && justCharacterEventEnabled
                val (titleRes, descRes) = when (highestMilestone) {
                    500 -> if (isObsessiveMilestone) {
                        R.string.stats_milestone_500_obsessive_title to R.string.stats_milestone_500_obsessive_desc
                    } else {
                        R.string.stats_milestone_500_title to R.string.stats_milestone_500_desc
                    }
                    400 -> R.string.stats_milestone_400_title to R.string.stats_milestone_400_desc
                    300 -> R.string.stats_milestone_300_title to R.string.stats_milestone_300_desc
                    200 -> R.string.stats_milestone_200_title to R.string.stats_milestone_200_desc
                    else -> R.string.stats_milestone_100_plus_title to R.string.stats_milestone_100_plus_desc
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = when {
                        isObsessiveMilestone -> extended.obsessiveContainer
                        highestMilestone >= 200 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                    },
                    border = BorderStroke(
                        width = if (isObsessiveMilestone) 1.2.dp else 1.dp,
                        color = when {
                            isObsessiveMilestone -> extended.obsessiveAccent.copy(alpha = 0.65f)
                            highestMilestone >= 200 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            else -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stats_milestone_${highestMilestone}_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = if (highestMilestone >= 200) Icons.Rounded.Favorite else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = when {
                                isObsessiveMilestone -> extended.obsessiveAccent
                                highestMilestone >= 200 -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.secondary
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(titleRes),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    isObsessiveMilestone -> extended.obsessiveOnContainer
                                    highestMilestone >= 200 -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                                }
                            )
                            Text(
                                text = stringResource(descRes, personaName),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isObsessiveMilestone) extended.obsessiveOnContainer else MaterialTheme.colorScheme.onSurface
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
