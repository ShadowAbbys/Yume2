package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HeartBroken
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AiProfileEntity
import com.example.data.local.RelationshipStage
import com.example.data.local.RelationshipStatsLogic
import com.example.data.local.RelationshipStatsSnapshot
import com.example.ui.theme.NexoThemeTokens
import kotlin.math.roundToInt

private const val DEV_CONSOLE_PASSWORD = "hola123@123"

@Composable
fun DeveloperConsolePasswordDialog(
    onDismiss: () -> Unit,
    onAuthenticated: () -> Unit,
    title: String = stringResource(R.string.ai_console_password_title),
    subtitle: String = stringResource(R.string.ai_console_password_subtitle)
) {
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val wrongPasswordMsg = stringResource(R.string.ai_console_password_error)

    val attemptUnlock = {
        if (password == DEV_CONSOLE_PASSWORD) {
            errorMessage = null
            onAuthenticated()
        } else {
            errorMessage = wrongPasswordMsg
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        if (errorMessage != null) errorMessage = null
                    },
                    label = { Text(stringResource(R.string.ai_console_password_label)) },
                    singleLine = true,
                    isError = errorMessage != null,
                    supportingText = errorMessage?.let { msg ->
                        { Text(text = msg, color = MaterialTheme.colorScheme.error) }
                    },
                    visualTransformation = if (showPassword) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = { showPassword = !showPassword },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = if (showPassword) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = stringResource(R.string.toggle_key_visibility)
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { attemptUnlock() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_console_password_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = attemptUnlock,
                modifier = Modifier.testTag("ai_console_password_submit")
            ) {
                Text(stringResource(R.string.ai_console_unlock_cta))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("ai_console_password_cancel")
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiDeveloperConsoleSheet(
    profiles: List<AiProfileEntity>,
    initialPersonaId: String?,
    justCharacterEventEnabled: Boolean = true,
    onSave: (
        personaId: String,
        affection: Int,
        disgust: Int,
        relationshipProgress: Int,
        stage: String,
        botUserPerception: String,
        isNsfwAllowed: Boolean,
        tagline: String,
        personality: String,
        behaviorInstructions: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    if (profiles.isEmpty()) {
        onDismiss()
        return
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extended = NexoThemeTokens.colors

    var selectedPersonaId by remember(profiles, initialPersonaId) {
        mutableStateOf(
            profiles.firstOrNull { it.id == initialPersonaId }?.id ?: profiles.first().id
        )
    }
    val selectedProfile = profiles.firstOrNull { it.id == selectedPersonaId } ?: profiles.first()

    var affection by remember(selectedProfile.id) { mutableIntStateOf(selectedProfile.affection) }
    var disgust by remember(selectedProfile.id) { mutableIntStateOf(selectedProfile.disgust) }
    var progress by remember(selectedProfile.id) { mutableIntStateOf(selectedProfile.relationshipProgress) }
    var stage by remember(selectedProfile.id) { mutableStateOf(selectedProfile.relationshipStage) }
    var perception by remember(selectedProfile.id) { mutableStateOf(selectedProfile.botUserPerception) }
    var isNsfwAllowed by remember(selectedProfile.id) { mutableStateOf(selectedProfile.isNsfwAllowed) }
    var tagline by remember(selectedProfile.id) { mutableStateOf(selectedProfile.tagline) }
    var personality by remember(selectedProfile.id) { mutableStateOf(selectedProfile.personality) }
    var behaviorInstructions by remember(selectedProfile.id) { mutableStateOf(selectedProfile.behaviorInstructions) }
    var showInternalParams by remember { mutableStateOf(false) }

    val effectiveProgress = RelationshipStatsLogic.clampProgress(progress, affection)
    val previewSnapshot = RelationshipStatsSnapshot(
        affection = affection,
        disgust = disgust,
        relationshipProgress = effectiveProgress
    )
    val liveTreatment = RelationshipStatsLogic.describeCurrentTreatment(
        snapshot = previewSnapshot,
        justCharacterEventEnabled = justCharacterEventEnabled
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ai_console_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.ai_console_dev_badge),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (profiles.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    profiles.forEach { profile ->
                        FilterChip(
                            selected = profile.id == selectedProfile.id,
                            onClick = { selectedPersonaId = profile.id },
                            leadingIcon = {
                                PersonaAvatar(
                                    profile = profile,
                                    size = 20.dp,
                                    showOnlineDot = false
                                )
                            },
                            label = { Text(profile.displayName()) },
                            modifier = Modifier.testTag("ai_console_persona_${profile.id}")
                        )
                    }
                }
            }

            // Relationship stage
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.ai_console_stage_label),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    val stages = listOf(
                        RelationshipStage.ACQUAINTANCES to "Conocidos",
                        RelationshipStage.FRIENDS to "Amigos",
                        RelationshipStage.MORE_THAN_FRIENDS to "Algo más"
                    )
                    stages.forEach { (key, label) ->
                        FilterChip(
                            selected = stage == key,
                            onClick = { stage = key },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("ai_console_stage_$key")
                        )
                    }
                }
            }

            // Live treatment preview box
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Psychology,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = liveTreatment,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Quick Presets
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.ai_console_presets_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AssistChip(
                        onClick = {
                            affection = 10
                            disgust = 240
                            progress = 10
                            stage = RelationshipStage.ACQUAINTANCES
                        },
                        label = { Text("Hostil") }
                    )
                    AssistChip(
                        onClick = {
                            affection = 20
                            disgust = 0
                            progress = 10
                            stage = RelationshipStage.ACQUAINTANCES
                        },
                        label = { Text("Inicial") }
                    )
                    AssistChip(
                        onClick = {
                            affection = 250
                            disgust = 0
                            progress = 75
                            stage = RelationshipStage.FRIENDS
                        },
                        label = { Text("Amigos cercanos") }
                    )
                    AssistChip(
                        onClick = {
                            affection = 550
                            disgust = 0
                            progress = 110
                            stage = RelationshipStage.MORE_THAN_FRIENDS
                        },
                        label = { Text("Siguiente paso 110%") }
                    )
                    AssistChip(
                        onClick = {
                            affection = 700
                            disgust = 0
                            progress = 150
                            stage = RelationshipStage.MORE_THAN_FRIENDS
                        },
                        label = { Text("Siguiente paso 150%") }
                    )
                    AssistChip(
                        onClick = {
                            affection = 1000
                            disgust = 0
                            progress = 200
                            stage = RelationshipStage.MORE_THAN_FRIENDS
                        },
                        label = { Text("Devoción eterna 200%") }
                    )
                    AssistChip(
                        onClick = {
                            affection = 1500
                            disgust = 0
                            progress = 300
                            stage = RelationshipStage.MORE_THAN_FRIENDS
                        },
                        label = { Text("Matrimonio 300%") }
                    )
                    AssistChip(
                        onClick = {
                            affection = 3000
                            disgust = 0
                            progress = 400
                            stage = RelationshipStage.MORE_THAN_FRIENDS
                        },
                        label = { Text("Hijos 400%") }
                    )
                    AssistChip(
                        onClick = {
                            affection = 5000
                            disgust = 0
                            progress = 500
                            stage = RelationshipStage.MORE_THAN_FRIENDS
                        },
                        label = { Text("Devoción absoluta 500%") }
                    )
                }
            }

            // Stats Sliders + Steppers
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
                    .border(1.dp, extended.subtleBorder, RoundedCornerShape(18.dp))
                    .padding(14.dp)
            ) {
                Text(
                    text = stringResource(R.string.ai_console_stats_label),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                DevStatSliderControl(
                    icon = Icons.Rounded.Favorite,
                    tint = Color(0xFFE84C88),
                    label = stringResource(R.string.ai_console_affection_label),
                    value = affection,
                    maxValue = RelationshipStatsSnapshot.MAX_AFFECTION,
                    step = 10,
                    valueSuffix = "",
                    onValueChange = { next ->
                        affection = next.coerceIn(0, RelationshipStatsSnapshot.MAX_AFFECTION)
                    },
                    testTag = "ai_console_affection"
                )

                DevStatSliderControl(
                    icon = Icons.Rounded.HeartBroken,
                    tint = MaterialTheme.colorScheme.error,
                    label = stringResource(R.string.ai_console_disgust_label),
                    value = disgust,
                    maxValue = RelationshipStatsSnapshot.MAX_DISGUST,
                    step = 10,
                    valueSuffix = "",
                    onValueChange = { next ->
                        disgust = next.coerceIn(0, RelationshipStatsSnapshot.MAX_DISGUST)
                    },
                    testTag = "ai_console_disgust"
                )

                DevStatSliderControl(
                    icon = Icons.Rounded.TrendingUp,
                    tint = MaterialTheme.colorScheme.primary,
                    label = stringResource(R.string.ai_console_progress_label),
                    value = progress,
                    maxValue = RelationshipStatsSnapshot.MAX_RELATIONSHIP_PROGRESS,
                    step = 5,
                    valueSuffix = "%",
                    onValueChange = { next ->
                        val clamped = next.coerceIn(0, RelationshipStatsSnapshot.MAX_RELATIONSHIP_PROGRESS)
                        // Unlock cap tiers automatically if developer sets progress above thresholds
                        if (clamped > 400 && affection < RelationshipStatsSnapshot.UNLOCK_500_AFFECTION_THRESHOLD) {
                            affection = RelationshipStatsSnapshot.UNLOCK_500_AFFECTION_THRESHOLD
                        } else if (clamped > 300 && affection < RelationshipStatsSnapshot.UNLOCK_400_AFFECTION_THRESHOLD) {
                            affection = RelationshipStatsSnapshot.UNLOCK_400_AFFECTION_THRESHOLD
                        } else if (clamped > 200 && affection < RelationshipStatsSnapshot.UNLOCK_300_AFFECTION_THRESHOLD) {
                            affection = RelationshipStatsSnapshot.UNLOCK_300_AFFECTION_THRESHOLD
                        } else if (clamped > RelationshipStatsSnapshot.BASE_RELATIONSHIP_CAP &&
                            affection < RelationshipStatsSnapshot.UNLOCK_200_AFFECTION_THRESHOLD
                        ) {
                            affection = RelationshipStatsSnapshot.UNLOCK_200_AFFECTION_THRESHOLD
                        }
                    },
                    testTag = "ai_console_progress"
                )
            }

            // Bot perception about user
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.ai_console_perception_label),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = perception,
                    onValueChange = { perception = it },
                    placeholder = { Text(stringResource(R.string.ai_console_perception_hint)) },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_console_perception_input")
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    val quickPerceptions = listOf(
                        "Confía ciegamente en ti y te admira",
                        "Sospecha que ocultas un secreto",
                        "Está secretamente enamorada/o de ti",
                        "Te ve como su rival más peligroso"
                    )
                    quickPerceptions.forEach { sample ->
                        AssistChip(
                            onClick = { perception = sample },
                            label = { Text(sample) }
                        )
                    }
                }
            }

            HorizontalDivider(color = extended.subtleBorder.copy(alpha = 0.6f))

            // Expandable internal character parameters
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showInternalParams = !showInternalParams }
                    .padding(vertical = 8.dp, horizontal = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.ai_console_internal_params),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = if (showInternalParams) {
                        Icons.Rounded.ExpandLess
                    } else {
                        Icons.Rounded.ExpandMore
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            if (showInternalParams) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = tagline,
                        onValueChange = { tagline = it },
                        label = { Text(stringResource(R.string.ai_tagline_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = personality,
                        onValueChange = { personality = it },
                        label = { Text(stringResource(R.string.ai_personality_label)) },
                        minLines = 2,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = behaviorInstructions,
                        onValueChange = { behaviorInstructions = it },
                        label = { Text(stringResource(R.string.ai_behaviors_label)) },
                        minLines = 2,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // NSFW filter switch card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isNsfwAllowed) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                },
                border = BorderStroke(
                    1.dp,
                    if (isNsfwAllowed) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else extended.subtleBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { isNsfwAllowed = !isNsfwAllowed }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.ai_console_nsfw_filter_label),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.ai_console_nsfw_filter_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isNsfwAllowed,
                        onCheckedChange = { isNsfwAllowed = it },
                        modifier = Modifier.testTag("ai_console_nsfw_switch")
                    )
                }
            }

            // Action Buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_console_cancel_button")
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Button(
                    onClick = {
                        onSave(
                            selectedProfile.id,
                            affection,
                            disgust,
                            progress,
                            stage,
                            perception,
                            isNsfwAllowed,
                            tagline,
                            personality,
                            behaviorInstructions
                        )
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_console_save_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Save,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.ai_console_apply_cta))
                }
            }
        }
    }
}

@Composable
private fun DevStatSliderControl(
    icon: ImageVector,
    tint: Color,
    label: String,
    value: Int,
    maxValue: Int,
    step: Int,
    valueSuffix: String,
    onValueChange: (Int) -> Unit,
    testTag: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { onValueChange((value - step).coerceAtLeast(0)) },
                modifier = Modifier
                    .size(36.dp)
                    .testTag("${testTag}_minus")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "-",
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = "$value$valueSuffix",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = tint
            )
            IconButton(
                onClick = { onValueChange((value + step).coerceAtMost(maxValue)) },
                modifier = Modifier
                    .size(36.dp)
                    .testTag("${testTag}_plus")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "+",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = 0f..maxValue.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = tint,
                activeTrackColor = tint
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${testTag}_slider")
        )
    }
}
