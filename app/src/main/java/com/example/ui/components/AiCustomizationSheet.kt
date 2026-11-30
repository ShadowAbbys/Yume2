package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.AiMacroDraftPayload
import com.example.data.local.AiMacroEntity
import com.example.data.local.AiProfileDraft
import com.example.data.local.AiProfileEntity
import com.example.data.local.AvatarPreset
import com.example.data.local.MacroCategory
import com.example.data.local.ResponseStyle
import com.example.data.local.VoiceConfigMode
import com.example.macro.MacroPermissionHelper
import com.example.ui.theme.NexoThemeTokens
import com.example.ui.viewmodel.ChatViewModel
import com.example.voice.VoiceBank
import com.example.voice.VoiceCallEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PersonalityPresets = listOf(
    "Cercana y cálida",
    "Profesional y directa",
    "Creativa e ingeniosa",
    "Analítica y técnica",
    "Sarcástica con tacto"
)

private val AppearancePresets = listOf(
    "Cabello oscuro y ojos expresivos",
    "Cabello claro / plateado",
    "Estilo casual moderno",
    "Uniforme elegante o escolar",
    "Estética futurista / cyberpunk",
    "Atuendo de fantasía"
)

private val BehaviorPresets = listOf(
    "Respuestas directas sin rodeos",
    "Explica paso a paso",
    "Incluye ejemplos prácticos",
    "Usa listas y viñetas claras",
    "Háblame de tú"
)

private val AvatarPresetsList = listOf(
    AvatarPreset.ORB,
    AvatarPreset.PLUMA,
    AvatarPreset.DEV,
    AvatarPreset.MENTORA,
    AvatarPreset.AURORA,
    AvatarPreset.CORAL,
    AvatarPreset.EMERALD
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiCustomizationSheet(
    initialProfile: AiProfileEntity?,
    macrosForProfile: List<AiMacroEntity>,
    allMacros: List<AiMacroEntity> = emptyList(),
    macroCategories: List<String> = MacroCategory.defaults,
    onDismiss: () -> Unit,
    onPickPhoto: suspend (Uri) -> String?,
    onSophisticateOpening: suspend (
        name: String,
        personality: String,
        behaviors: String,
        draftIntro: String
    ) -> Result<String>,
    onSaveMacro: (
        existingId: Long?,
        personaId: String?,
        title: String,
        targetPackage: String,
        targetAppName: String,
        triggerContext: String,
        cooldownMinutes: Int,
        isEnabled: Boolean,
        isGlobal: Boolean,
        category: String,
        assignedPersonaIds: List<String>,
        allowReply: Boolean,
        maxReplyTurns: Int
    ) -> Unit,
    onToggleMacro: (Long, Boolean) -> Unit,
    onDeleteMacro: (Long) -> Unit,
    onTestMacro: suspend (AiMacroEntity, String?) -> Result<String>,
    onToggleGlobalMacroLink: (Long, String, Boolean) -> Unit = { _, _, _ -> },
    onCloneGlobalMacroToPersona: (Long, String) -> Unit = { _, _ -> },
    onCreateMacroCategory: (String) -> Unit = {},
    onRequestMacroPermissions: () -> Unit,
    onSave: (
        existingId: String?,
        name: String,
        tagline: String,
        appearance: String,
        personality: String,
        behaviorInstructions: String,
        responseStyle: String,
        avatarType: String,
        avatarPath: String?,
        openingPrompt: String,
        voiceMode: String,
        voicePresetId: String,
        voicePrompt: String,
        pendingMacros: List<ChatViewModel.PendingMacroDraft>
    ) -> Unit,
    onDeleteProfile: (String) -> Unit,
    savedDraft: AiProfileDraft? = null,
    onSaveDraft: (AiProfileDraft) -> Unit = {},
    onClearDraft: (String) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extended = NexoThemeTokens.colors
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val draftKey = AiProfileDraft.keyFor(initialProfile?.id)
    val baseline = remember(initialProfile) { AiProfileDraft.baseline(initialProfile) }
    val activeRestoredDraft = remember(draftKey, initialProfile) {
        savedDraft?.takeIf { it.hasChangesComparedTo(initialProfile) }
    }
    var isDraftRestoredBannerVisible by remember(draftKey) {
        mutableStateOf(activeRestoredDraft != null)
    }
    val suppressDraftSaveOnDisposeState = remember(draftKey) { mutableStateOf(false) }
    var suppressDraftSaveOnDispose by suppressDraftSaveOnDisposeState

    var name by remember(draftKey) {
        mutableStateOf(activeRestoredDraft?.name ?: baseline.name)
    }
    var tagline by remember(draftKey) {
        mutableStateOf(activeRestoredDraft?.tagline ?: baseline.tagline)
    }
    var appearance by remember(draftKey) {
        mutableStateOf(activeRestoredDraft?.appearance ?: baseline.appearance)
    }
    var personality by remember(draftKey) {
        mutableStateOf(activeRestoredDraft?.personality ?: baseline.personality)
    }
    var behaviorInstructions by remember(draftKey) {
        mutableStateOf(activeRestoredDraft?.behaviorInstructions ?: baseline.behaviorInstructions)
    }
    var responseStyle by remember(draftKey) {
        mutableStateOf(activeRestoredDraft?.responseStyle ?: baseline.responseStyle)
    }
    var openingPrompt by remember(draftKey) {
        mutableStateOf(activeRestoredDraft?.openingPrompt ?: baseline.openingPrompt)
    }
    var voiceMode by remember(draftKey) {
        mutableStateOf(activeRestoredDraft?.voiceMode ?: baseline.voiceMode)
    }
    var voicePresetId by remember(draftKey) {
        mutableStateOf(activeRestoredDraft?.voicePresetId ?: baseline.voicePresetId)
    }
    var voicePrompt by remember(draftKey) {
        mutableStateOf(activeRestoredDraft?.voicePrompt ?: baseline.voicePrompt)
    }
    var voicePreviewError by remember { mutableStateOf<String?>(null) }
    val previewVoiceEngine = remember {
        VoiceCallEngine(
            context = context,
            onTtsError = { err -> voicePreviewError = err }
        )
    }
    DisposableEffect(Unit) {
        onDispose { previewVoiceEngine.release() }
    }
    val isPreviewSpeaking by previewVoiceEngine.isSpeaking.collectAsStateWithLifecycle()
    val isTtsReady by previewVoiceEngine.isTtsReady.collectAsStateWithLifecycle()
    val availableDeviceVoices by previewVoiceEngine.availableVoices.collectAsStateWithLifecycle()

    var isSophisticating by remember { mutableStateOf(false) }
    var sophisticateError by remember { mutableStateOf<String?>(null) }
    var avatarType by remember(draftKey) {
        mutableStateOf(activeRestoredDraft?.avatarType ?: baseline.avatarType)
    }
    var avatarPath by remember(draftKey) {
        mutableStateOf(activeRestoredDraft?.avatarPath ?: baseline.avatarPath)
    }

    val pendingDraftMacros = remember(draftKey) {
        mutableStateListOf<ChatViewModel.PendingMacroDraft>().apply {
            activeRestoredDraft?.pendingMacros?.forEach { macro ->
                add(
                    ChatViewModel.PendingMacroDraft(
                        title = macro.title,
                        targetPackage = macro.targetPackage,
                        targetAppName = macro.targetAppName,
                        triggerContext = macro.triggerContext,
                        cooldownMinutes = macro.cooldownMinutes,
                        isEnabled = macro.isEnabled,
                        category = macro.category,
                        allowReply = macro.allowReply,
                        maxReplyTurns = macro.maxReplyTurns
                    )
                )
            }
        }
    }
    var showMacroEditor by remember { mutableStateOf(false) }
    var showGlobalMacroPicker by remember { mutableStateOf(false) }
    var editingPersistedMacro by remember { mutableStateOf<AiMacroEntity?>(null) }
    var editingDraftIndex by remember { mutableStateOf<Int?>(null) }
    var testingMacroId by remember { mutableStateOf<Long?>(null) }
    var macroTestFeedback by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var hasAllMacroPerms by remember {
        mutableStateOf(MacroPermissionHelper.hasAllMacroPermissions(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAllMacroPerms = MacroPermissionHelper.hasAllMacroPermissions(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = onPickPhoto(uri)
                if (savedPath != null) {
                    avatarPath = savedPath
                }
            }
        }
    }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    val draftMacrosSnapshot = pendingDraftMacros.toList()
    val currentDraftSnapshot = remember(
        draftKey,
        initialProfile?.id,
        name,
        tagline,
        appearance,
        personality,
        behaviorInstructions,
        responseStyle,
        avatarType,
        avatarPath,
        openingPrompt,
        voiceMode,
        voicePresetId,
        voicePrompt,
        draftMacrosSnapshot
    ) {
        AiProfileDraft(
            draftKey = draftKey,
            targetProfileId = initialProfile?.id,
            name = name,
            tagline = tagline,
            appearance = appearance,
            personality = personality,
            behaviorInstructions = behaviorInstructions,
            responseStyle = responseStyle,
            avatarType = avatarType,
            avatarPath = avatarPath,
            openingPrompt = openingPrompt,
            voiceMode = voiceMode,
            voicePresetId = voicePresetId,
            voicePrompt = voicePrompt,
            pendingMacros = draftMacrosSnapshot.map { m ->
                AiMacroDraftPayload(
                    title = m.title,
                    targetPackage = m.targetPackage,
                    targetAppName = m.targetAppName,
                    triggerContext = m.triggerContext,
                    cooldownMinutes = m.cooldownMinutes,
                    isEnabled = m.isEnabled,
                    category = m.category,
                    allowReply = m.allowReply,
                    maxReplyTurns = m.maxReplyTurns
                )
            },
            savedAtMillis = System.currentTimeMillis()
        )
    }
    val hasUnsavedChanges = remember(currentDraftSnapshot, initialProfile) {
        currentDraftSnapshot.hasChangesComparedTo(initialProfile)
    }
    val latestDraftState by rememberUpdatedState(currentDraftSnapshot)
    val latestHasChangesState by rememberUpdatedState(hasUnsavedChanges)
    val draftSavedToastText = stringResource(R.string.ai_draft_saved_toast)

    LaunchedEffect(draftKey, currentDraftSnapshot) {
        delay(350L)
        if (!suppressDraftSaveOnDisposeState.value) {
            if (currentDraftSnapshot.hasChangesComparedTo(initialProfile)) {
                onSaveDraft(currentDraftSnapshot.copy(savedAtMillis = System.currentTimeMillis()))
            } else {
                onClearDraft(draftKey)
            }
        }
    }

    DisposableEffect(draftKey) {
        onDispose {
            if (!suppressDraftSaveOnDisposeState.value) {
                if (latestHasChangesState) {
                    onSaveDraft(latestDraftState.copy(savedAtMillis = System.currentTimeMillis()))
                } else {
                    onClearDraft(draftKey)
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            previewVoiceEngine.stopSpeaking()
            if (latestHasChangesState) {
                suppressDraftSaveOnDispose = true
                onSaveDraft(latestDraftState.copy(savedAtMillis = System.currentTimeMillis()))
                Toast.makeText(context, draftSavedToastText, Toast.LENGTH_SHORT).show()
            } else {
                suppressDraftSaveOnDispose = true
                onClearDraft(draftKey)
            }
            onDismiss()
        },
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
            Text(
                text = if (initialProfile == null) {
                    stringResource(R.string.create_ai)
                } else {
                    stringResource(R.string.customize_ai)
                },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            AnimatedVisibility(visible = isDraftRestoredBannerVisible) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_draft_restored_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HistoryEdu,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stringResource(R.string.ai_draft_restored_title),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.ai_draft_restored_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = {
                                suppressDraftSaveOnDispose = false
                                isDraftRestoredBannerVisible = false
                                name = baseline.name
                                tagline = baseline.tagline
                                appearance = baseline.appearance
                                personality = baseline.personality
                                behaviorInstructions = baseline.behaviorInstructions
                                responseStyle = baseline.responseStyle
                                openingPrompt = baseline.openingPrompt
                                voiceMode = baseline.voiceMode
                                voicePresetId = baseline.voicePresetId
                                voicePrompt = baseline.voicePrompt
                                avatarType = baseline.avatarType
                                avatarPath = baseline.avatarPath
                                pendingDraftMacros.clear()
                                onClearDraft(draftKey)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("discard_ai_draft_button")
                        ) {
                            Text(
                                text = stringResource(R.string.ai_draft_discard_cta),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = hasUnsavedChanges && !isDraftRestoredBannerVisible) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HistoryEdu,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.ai_draft_unsaved_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // Avatar Preview + Zero-Permission Photo Picker + Presets
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                PersonaAvatar(
                    avatarType = avatarType,
                    avatarPath = avatarPath,
                    size = 72.dp,
                    showOnlineDot = false
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("pick_ai_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.ai_photo_choose),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        if (!avatarPath.isNullOrBlank()) {
                            TextButton(
                                onClick = { avatarPath = null },
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("remove_ai_photo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.ai_photo_remove))
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        AvatarPresetsList.forEach { preset ->
                            val isSelected = avatarPath == null && avatarType == preset
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(
                                                width = 2.5.dp,
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = CircleShape
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable {
                                        avatarPath = null
                                        avatarType = preset
                                    }
                                    .padding(3.dp)
                                    .testTag("avatar_preset_$preset")
                            ) {
                                PersonaAvatar(
                                    avatarType = preset,
                                    avatarPath = null,
                                    size = 32.dp,
                                    showOnlineDot = false
                                )
                            }
                        }
                    }
                }
            }

            // Name & Short Tagline
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.ai_name_label)) },
                    placeholder = { Text(stringResource(R.string.ai_name_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extended.subtleBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_name_input")
                )

                OutlinedTextField(
                    value = tagline,
                    onValueChange = { tagline = it },
                    label = { Text(stringResource(R.string.ai_tagline_label)) },
                    placeholder = { Text(stringResource(R.string.ai_tagline_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extended.subtleBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_tagline_input")
                )
            }

            // Appearance
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.ai_appearance_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppearancePresets.forEach { preset ->
                        val included = appearance.contains(preset, ignoreCase = true)
                        FilterChip(
                            selected = included,
                            onClick = {
                                appearance = if (included) {
                                    appearance
                                        .replace(preset, "")
                                        .replace(Regex("[.\\s]{2,}"), ". ")
                                        .trim(' ', '.', ',')
                                } else {
                                    if (appearance.isBlank()) {
                                        preset
                                    } else {
                                        "${appearance.trimEnd('.', ' ')}. $preset"
                                    }
                                }
                            },
                            label = { Text(preset) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = appearance,
                    onValueChange = { appearance = it },
                    placeholder = { Text(stringResource(R.string.ai_appearance_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extended.subtleBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_appearance_input")
                )
            }

            // Personality
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.ai_personality_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PersonalityPresets.forEach { preset ->
                        val active = personality.equals(preset, ignoreCase = true)
                        FilterChip(
                            selected = active,
                            onClick = { personality = preset },
                            label = { Text(preset) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = personality,
                    onValueChange = { personality = it },
                    placeholder = { Text(stringResource(R.string.ai_personality_hint)) },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extended.subtleBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_personality_input")
                )
            }

            // Behaviors & Instructions
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.ai_behaviors_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BehaviorPresets.forEach { rule ->
                        val included = behaviorInstructions.contains(rule, ignoreCase = true)
                        FilterChip(
                            selected = included,
                            onClick = {
                                behaviorInstructions = if (included) {
                                    behaviorInstructions
                                        .replace(rule, "")
                                        .replace(Regex("[.\\s]{2,}"), ". ")
                                        .trim(' ', '.', ',')
                                } else {
                                    if (behaviorInstructions.isBlank()) {
                                        rule
                                    } else {
                                        "${behaviorInstructions.trimEnd('.', ' ')}. $rule"
                                    }
                                }
                            },
                            leadingIcon = if (included) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else {
                                null
                            },
                            label = { Text(rule) }
                        )
                    }
                }
                OutlinedTextField(
                    value = behaviorInstructions,
                    onValueChange = { behaviorInstructions = it },
                    placeholder = { Text(stringResource(R.string.ai_behaviors_hint)) },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extended.subtleBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_behaviors_input")
                )
            }

            // Response Style
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.ai_response_style_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ResponseStyle.CONCISE,
                        ResponseStyle.BALANCED,
                        ResponseStyle.DETAILED
                    ).forEach { styleOption ->
                        FilterChip(
                            selected = responseStyle == styleOption,
                            onClick = { responseStyle = styleOption },
                            label = { Text(styleOption) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            // Opening Intro ("¿Cómo quieres empezar el chat?") + Sophisticate with AI
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.ai_opening_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            if (!isSophisticating && openingPrompt.isNotBlank()) {
                                isSophisticating = true
                                sophisticateError = null
                                scope.launch {
                                    val result = onSophisticateOpening(
                                        name,
                                        personality,
                                        behaviorInstructions,
                                        openingPrompt
                                    )
                                    isSophisticating = false
                                    result.fold(
                                        onSuccess = { improved -> openingPrompt = improved },
                                        onFailure = { err ->
                                            sophisticateError = err.message
                                                ?: "No se pudo mejorar la introducción."
                                        }
                                    )
                                }
                            }
                        },
                        enabled = openingPrompt.isNotBlank() && !isSophisticating,
                        modifier = Modifier.testTag("sophisticate_opening_button")
                    ) {
                        if (isSophisticating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.sophisticating))
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoFixHigh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.sophisticate_with_ai))
                        }
                    }
                }

                OutlinedTextField(
                    value = openingPrompt,
                    onValueChange = {
                        openingPrompt = it
                        sophisticateError = null
                    },
                    placeholder = { Text(stringResource(R.string.ai_opening_hint)) },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extended.subtleBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_opening_input")
                )

                sophisticateError?.let { errText ->
                    Text(
                        text = errText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Call Voice Customization (Voice Bank vs Voice Prompt)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RecordVoiceOver,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.voice_settings_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    TextButton(
                        onClick = {
                            voicePreviewError = null
                            if (isPreviewSpeaking) {
                                previewVoiceEngine.stopSpeaking()
                            } else if (voiceMode == VoiceConfigMode.PROMPT && voicePrompt.isBlank()) {
                                voicePreviewError = "Escribe una descripción vocal o elige una sugerencia para probarla."
                            } else {
                                val displayAiName = name.trim().ifBlank { "tu personaje" }
                                previewVoiceEngine.speak(
                                    text = "Hola, soy $displayAiName. Así sonará mi voz cuando hablemos por llamada.",
                                    voiceMode = voiceMode,
                                    voicePresetId = voicePresetId,
                                    voicePrompt = voicePrompt,
                                    muted = false
                                )
                            }
                        },
                        enabled = isTtsReady,
                        modifier = Modifier.testTag("test_ai_voice_button")
                    ) {
                        Icon(
                            imageVector = if (isPreviewSpeaking) Icons.Rounded.Stop else Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isPreviewSpeaking) {
                                stringResource(R.string.call_mic_stop)
                            } else {
                                stringResource(R.string.voice_test_button)
                            }
                        )
                    }
                }

                if (!voicePreviewError.isNullOrBlank()) {
                    Text(
                        text = voicePreviewError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = voiceMode == VoiceConfigMode.BANK,
                        onClick = {
                            voicePreviewError = null
                            previewVoiceEngine.stopSpeaking()
                            voiceMode = VoiceConfigMode.BANK
                        },
                        label = { Text(stringResource(R.string.voice_mode_bank)) },
                        leadingIcon = if (voiceMode == VoiceConfigMode.BANK) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("voice_mode_bank_chip")
                    )
                    FilterChip(
                        selected = voiceMode == VoiceConfigMode.PROMPT,
                        onClick = {
                            voicePreviewError = null
                            previewVoiceEngine.stopSpeaking()
                            voiceMode = VoiceConfigMode.PROMPT
                        },
                        label = { Text(stringResource(R.string.voice_mode_prompt)) },
                        leadingIcon = if (voiceMode == VoiceConfigMode.PROMPT) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("voice_mode_prompt_chip")
                    )
                }

                if (voiceMode == VoiceConfigMode.BANK) {
                    Text(
                        text = stringResource(R.string.voice_bank_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VoiceBank.presets.forEach { preset ->
                            val selected = voicePresetId == preset.id
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    voicePreviewError = null
                                    previewVoiceEngine.stopSpeaking()
                                    voicePresetId = preset.id
                                },
                                label = { Text(preset.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("voice_preset_${preset.id}")
                            )
                        }
                    }

                    VoiceBank.presets.firstOrNull { it.id == voicePresetId }?.let { activePreset ->
                        Text(
                            text = "${activePreset.label}: ${activePreset.subtitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (availableDeviceVoices.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.voice_device_voices_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableDeviceVoices.forEach { deviceVoice ->
                                val key = "${VoiceBank.DEVICE_VOICE_PREFIX}${deviceVoice.voiceName}"
                                val selected = voicePresetId == key
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        voicePreviewError = null
                                        previewVoiceEngine.stopSpeaking()
                                        voicePresetId = key
                                    },
                                    label = { Text(deviceVoice.displayLabel) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.voice_prompt_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "Voz dulce, tierna y pausada",
                            "Voz masculina grave y misteriosa",
                            "Voz juvenil, alegre y enérgica",
                            "Voz cálida, suave y susurrada"
                        ).forEach { suggestion ->
                            FilterChip(
                                selected = voicePrompt.equals(suggestion, ignoreCase = true),
                                onClick = {
                                    voicePreviewError = null
                                    previewVoiceEngine.stopSpeaking()
                                    voicePrompt = suggestion
                                },
                                label = { Text(suggestion) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = voicePrompt,
                        onValueChange = {
                            voicePreviewError = null
                            voicePrompt = it
                        },
                        placeholder = { Text(stringResource(R.string.voice_prompt_hint)) },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = extended.subtleBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_prompt_input")
                    )
                }
            }

            // AI Notification Macros Section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.macro_section_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (initialProfile != null) {
                            TextButton(
                                onClick = { showGlobalMacroPicker = true },
                                modifier = Modifier.testTag("reuse_global_macro_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.macros_import_from_global))
                            }
                        }
                        TextButton(
                            onClick = {
                                editingPersistedMacro = null
                                editingDraftIndex = null
                                showMacroEditor = true
                            },
                            modifier = Modifier.testTag("add_ai_macro_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.macro_add_button))
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.macro_section_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!hasAllMacroPerms) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = extended.warningAccent.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = extended.warningAccent.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(14.dp)
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = extended.warningAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.macro_permissions_missing_banner),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onRequestMacroPermissions,
                                modifier = Modifier.testTag("configure_macro_perms_from_ai")
                            ) {
                                Text(stringResource(R.string.macro_permissions_configure))
                            }
                        }
                    }
                }

                if (initialProfile != null) {
                    if (macrosForProfile.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.macro_empty_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            macrosForProfile.forEach { macro ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            width = 1.dp,
                                            color = extended.subtleBorder.copy(alpha = 0.7f),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .testTag("macro_card_${macro.id}")
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = macro.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = "${macro.targetAppName} • cada ${macro.cooldownMinutes} min",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = MaterialTheme.colorScheme.surface
                                                    ) {
                                                        Text(
                                                            text = MacroCategory.normalize(macro.category),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                    if (macro.isGlobal) {
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = MaterialTheme.colorScheme.primaryContainer
                                                        ) {
                                                            Text(
                                                                text = stringResource(R.string.macros_global_badge),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                            )
                                                        }
                                                    }
                                                    if (macro.allowReply) {
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f)
                                                        ) {
                                                            Text(
                                                                text = if (macro.maxReplyTurns == 1) "1 respuesta" else "${macro.maxReplyTurns} respuestas",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            Switch(
                                                checked = macro.isEnabled,
                                                onCheckedChange = { enabled ->
                                                    onToggleMacro(macro.id, enabled)
                                                },
                                                modifier = Modifier.testTag("macro_switch_${macro.id}")
                                            )
                                        }

                                        Text(
                                            text = macro.triggerContext,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            TextButton(
                                                onClick = {
                                                    if (testingMacroId == null) {
                                                        testingMacroId = macro.id
                                                        macroTestFeedback = null
                                                        scope.launch {
                                                            val res = onTestMacro(macro, initialProfile.id)
                                                            testingMacroId = null
                                                            macroTestFeedback = res.fold(
                                                                onSuccess = { macro.id to "Enviado: $it" },
                                                                onFailure = { macro.id to (it.message ?: "Error al probar") }
                                                            )
                                                        }
                                                    }
                                                },
                                                enabled = testingMacroId != macro.id,
                                                modifier = Modifier.testTag("test_macro_${macro.id}")
                                            ) {
                                                if (testingMacroId == macro.id) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(14.dp),
                                                        strokeWidth = 2.dp
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(stringResource(R.string.macro_testing))
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Rounded.PlayArrow,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(stringResource(R.string.macro_test_button))
                                                }
                                            }

                                            Row {
                                                IconButton(
                                                    onClick = {
                                                        editingPersistedMacro = macro
                                                        editingDraftIndex = null
                                                        showMacroEditor = true
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Edit,
                                                        contentDescription = stringResource(R.string.edit),
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        if (macro.isGlobal) {
                                                            onToggleGlobalMacroLink(macro.id, initialProfile.id, false)
                                                        } else {
                                                            onDeleteMacro(macro.id)
                                                        }
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DeleteOutline,
                                                        contentDescription = stringResource(R.string.delete),
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }

                                        if (macroTestFeedback?.first == macro.id) {
                                            Text(
                                                text = macroTestFeedback?.second.orEmpty(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (pendingDraftMacros.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.macro_empty_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            pendingDraftMacros.forEachIndexed { index, draft ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = draft.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${draft.targetAppName} • ${draft.triggerContext}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                editingPersistedMacro = null
                                                editingDraftIndex = index
                                                showMacroEditor = true
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = stringResource(R.string.edit),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { pendingDraftMacros.removeAt(index) }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = stringResource(R.string.delete),
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Save & Optional Delete
            Button(
                onClick = {
                    suppressDraftSaveOnDispose = true
                    onClearDraft(draftKey)
                    previewVoiceEngine.stopSpeaking()
                    onSave(
                        initialProfile?.id,
                        name,
                        tagline,
                        appearance,
                        personality,
                        behaviorInstructions,
                        responseStyle,
                        avatarType,
                        avatarPath,
                        openingPrompt,
                        voiceMode,
                        voicePresetId,
                        voicePrompt,
                        pendingDraftMacros.toList()
                    )
                },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_ai_profile_button")
            ) {
                Text(stringResource(R.string.save))
            }

            if (initialProfile != null) {
                TextButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("delete_ai_profile_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.ai_delete_profile),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }

    if (showDeleteConfirm && initialProfile != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.delete_ai_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.delete_ai_confirm_body,
                        initialProfile.displayName()
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        suppressDraftSaveOnDispose = true
                        onClearDraft(draftKey)
                        previewVoiceEngine.stopSpeaking()
                        onDeleteProfile(initialProfile.id)
                    },
                    modifier = Modifier.testTag("confirm_delete_ai_button")
                ) {
                    Text(
                        text = stringResource(R.string.delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showGlobalMacroPicker && initialProfile != null) {
        GlobalMacroPickerDialog(
            targetPersona = initialProfile,
            allMacros = allMacros,
            categories = macroCategories,
            onToggleLinkGlobal = onToggleGlobalMacroLink,
            onCloneToPersona = onCloneGlobalMacroToPersona,
            onTestMacro = { macro, pid -> onTestMacro(macro, pid) },
            onDismiss = { showGlobalMacroPicker = false }
        )
    }

    if (showMacroEditor) {
        val draftToEdit = editingDraftIndex?.let { idx -> pendingDraftMacros.getOrNull(idx) }
        val persistedToEdit = editingPersistedMacro
        MacroRuleEditorDialog(
            initialTitle = persistedToEdit?.title ?: draftToEdit?.title ?: "",
            initialPackage = persistedToEdit?.targetPackage
                ?: draftToEdit?.targetPackage
                ?: "com.discord",
            initialAppName = persistedToEdit?.targetAppName
                ?: draftToEdit?.targetAppName
                ?: "Discord",
            initialContext = persistedToEdit?.triggerContext
                ?: draftToEdit?.triggerContext
                ?: "Comenta en personaje qué está haciendo en esta app con humor o curiosidad.",
            initialCooldownMinutes = persistedToEdit?.cooldownMinutes
                ?: draftToEdit?.cooldownMinutes
                ?: 5,
            availableCategories = macroCategories,
            initialCategory = persistedToEdit?.category
                ?: draftToEdit?.category
                ?: MacroCategory.GENERAL,
            showScopeControls = false,
            initialIsGlobal = persistedToEdit?.isGlobal ?: false,
            initialPersonaId = initialProfile?.id,
            initialAssignedPersonaIds = persistedToEdit?.parsedAssignedPersonaIds().orEmpty(),
            isEditing = persistedToEdit != null || draftToEdit != null,
            initialAllowReply = persistedToEdit?.allowReply ?: draftToEdit?.allowReply ?: true,
            initialMaxReplyTurns = persistedToEdit?.maxReplyTurns ?: draftToEdit?.maxReplyTurns ?: 1,
            onCreateCategory = onCreateMacroCategory,
            onDismiss = {
                showMacroEditor = false
                editingPersistedMacro = null
                editingDraftIndex = null
            },
            onConfirm = { result ->
                if (initialProfile != null) {
                    val keepGlobal = persistedToEdit?.isGlobal == true
                    onSaveMacro(
                        persistedToEdit?.id,
                        if (keepGlobal) null else initialProfile.id,
                        result.title,
                        result.targetPackage,
                        result.targetAppName,
                        result.triggerContext,
                        result.cooldownMinutes,
                        persistedToEdit?.isEnabled ?: true,
                        keepGlobal,
                        result.category,
                        persistedToEdit?.parsedAssignedPersonaIds().orEmpty(),
                        result.allowReply,
                        result.maxReplyTurns
                    )
                } else {
                    val draft = ChatViewModel.PendingMacroDraft(
                        title = result.title,
                        targetPackage = result.targetPackage,
                        targetAppName = result.targetAppName,
                        triggerContext = result.triggerContext,
                        cooldownMinutes = result.cooldownMinutes,
                        isEnabled = true,
                        category = result.category,
                        allowReply = result.allowReply,
                        maxReplyTurns = result.maxReplyTurns
                    )
                    val idx = editingDraftIndex
                    if (idx != null && idx in pendingDraftMacros.indices) {
                        pendingDraftMacros[idx] = draft
                    } else {
                        pendingDraftMacros.add(draft)
                    }
                }
                showMacroEditor = false
                editingPersistedMacro = null
                editingDraftIndex = null
            }
        )
    }
}
