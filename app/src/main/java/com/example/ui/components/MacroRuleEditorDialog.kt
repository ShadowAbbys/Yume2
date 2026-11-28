package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AiProfileEntity
import com.example.data.local.MacroCategory
import com.example.macro.InstalledAppOption
import com.example.macro.MacroPermissionHelper
import com.example.ui.theme.NexoThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class MacroEditorResult(
    val title: String,
    val targetPackage: String,
    val targetAppName: String,
    val triggerContext: String,
    val cooldownMinutes: Int,
    val category: String,
    val isGlobal: Boolean,
    val personaId: String?,
    val assignedPersonaIds: List<String>,
    val allowReply: Boolean = true,
    val maxReplyTurns: Int = 1
)

private val MacroContextPresets = listOf(
    "Comenta en personaje qué está haciendo en esta app con humor o curiosidad.",
    "Reacciona con celos juguetones por irse a otra app en medio de nuestro roleplay.",
    "Recuérdale suavemente nuestra historia pendiente para cuando termine."
)

private val CooldownOptions = listOf(1, 5, 15, 30)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MacroRuleEditorDialog(
    initialTitle: String = "",
    initialPackage: String = "com.discord",
    initialAppName: String = "Discord",
    initialContext: String = MacroContextPresets.first(),
    initialCooldownMinutes: Int = 5,
    availableCategories: List<String> = MacroCategory.defaults,
    initialCategory: String = MacroCategory.GENERAL,
    showScopeControls: Boolean = false,
    initialIsGlobal: Boolean = false,
    initialPersonaId: String? = null,
    initialAssignedPersonaIds: List<String> = emptyList(),
    allProfiles: List<AiProfileEntity> = emptyList(),
    isEditing: Boolean = false,
    initialAllowReply: Boolean = true,
    initialMaxReplyTurns: Int = 1,
    onCreateCategory: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onConfirm: (MacroEditorResult) -> Unit
) {
    val context = LocalContext.current
    val extended = NexoThemeTokens.colors

    val selectableAppsState by produceState<List<InstalledAppOption>?>(initialValue = null, context) {
        value = withContext(Dispatchers.IO) {
            MacroPermissionHelper.querySelectableApps(context)
        }
    }

    var showAppPicker by remember { mutableStateOf(false) }
    var showCreateCategoryDialog by remember { mutableStateOf(false) }
    var targetPackage by remember { mutableStateOf(initialPackage) }
    var targetAppName by remember { mutableStateOf(initialAppName) }
    var title by remember {
        mutableStateOf(
            initialTitle.ifBlank { "Al abrir $initialAppName" }
        )
    }
    var triggerContext by remember { mutableStateOf(initialContext) }
    var cooldownMinutes by remember { mutableIntStateOf(initialCooldownMinutes) }
    var selectedCategory by remember { mutableStateOf(MacroCategory.normalize(initialCategory)) }
    val localCategories = remember(availableCategories) {
        mutableStateListOf<String>().apply {
            addAll(availableCategories.distinct())
        }
    }
    var isGlobal by remember { mutableStateOf(initialIsGlobal) }
    var applyToAllChats by remember {
        mutableStateOf(initialIsGlobal && initialAssignedPersonaIds.isEmpty())
    }
    var selectedPersonaId by remember {
        mutableStateOf(initialPersonaId ?: allProfiles.firstOrNull()?.id)
    }
    val selectedGlobalPersonas = remember(initialAssignedPersonaIds) {
        mutableStateListOf<String>().apply { addAll(initialAssignedPersonaIds) }
    }
    var allowReply by remember { mutableStateOf(initialAllowReply) }
    var maxReplyTurns by remember { mutableIntStateOf(initialMaxReplyTurns.coerceIn(1, 5)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(
                    if (isEditing) R.string.macro_editor_title_edit else R.string.macro_editor_title_new
                ),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = stringResource(R.string.macro_select_app_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Full phone app list selector card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { showAppPicker = true }
                        .testTag("open_phone_app_picker_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        InstalledAppIcon(
                            packageName = targetPackage,
                            appName = targetAppName,
                            size = 40.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = targetAppName.ifBlank { targetPackage },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = targetPackage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = stringResource(R.string.macro_choose_app_button),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = targetPackage,
                    onValueChange = { pkg ->
                        targetPackage = pkg
                        val matched = selectableAppsState?.firstOrNull {
                            it.packageName.equals(pkg.trim(), ignoreCase = true)
                        }
                        if (matched != null) {
                            targetAppName = matched.appName
                        } else if (pkg.contains(".")) {
                            targetAppName = pkg.substringAfterLast('.')
                                .replaceFirstChar { it.uppercaseChar() }
                        }
                    },
                    label = { Text(stringResource(R.string.macro_custom_package_label)) },
                    placeholder = { Text(stringResource(R.string.macro_custom_package_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extended.subtleBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("macro_package_input")
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.macro_title_label)) },
                    placeholder = { Text(stringResource(R.string.macro_title_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extended.subtleBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("macro_title_input")
                )

                Text(
                    text = stringResource(R.string.macro_context_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MacroContextPresets.forEach { preset ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { triggerContext = preset }
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = triggerContext,
                    onValueChange = { triggerContext = it },
                    placeholder = { Text(stringResource(R.string.macro_context_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extended.subtleBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("macro_context_input")
                )

                Text(
                    text = stringResource(R.string.macros_category_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    localCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory.equals(cat, ignoreCase = true),
                            onClick = { selectedCategory = cat },
                            leadingIcon = if (selectedCategory.equals(cat, ignoreCase = true)) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            } else {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Label,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            },
                            label = { Text(cat, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("macro_editor_cat_$cat")
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = { showCreateCategoryDialog = true },
                        label = { Text(stringResource(R.string.macros_category_add)) },
                        modifier = Modifier.testTag("macro_editor_add_category")
                    )
                }

                if (showScopeControls) {
                    Text(
                        text = stringResource(R.string.macros_scope_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isGlobal,
                            onClick = { isGlobal = true },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(stringResource(R.string.macros_scope_global_option)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("macro_scope_global_chip")
                        )
                        if (allProfiles.isNotEmpty()) {
                            FilterChip(
                                selected = !isGlobal,
                                onClick = { isGlobal = false },
                                label = { Text(stringResource(R.string.macros_scope_character_option)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("macro_scope_character_chip")
                            )
                        }
                    }

                    if (isGlobal && allProfiles.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = applyToAllChats,
                                onClick = { applyToAllChats = true },
                                label = { Text(stringResource(R.string.macros_scope_all_chats)) },
                                modifier = Modifier.testTag("macro_scope_all_chats_chip")
                            )
                            FilterChip(
                                selected = !applyToAllChats,
                                onClick = { applyToAllChats = false },
                                label = { Text(stringResource(R.string.macros_scope_selected_chats)) },
                                modifier = Modifier.testTag("macro_scope_selected_chats_chip")
                            )
                        }
                        if (!applyToAllChats) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                allProfiles.forEach { profile ->
                                    val chosen = selectedGlobalPersonas.contains(profile.id)
                                    FilterChip(
                                        selected = chosen,
                                        onClick = {
                                            if (chosen) {
                                                selectedGlobalPersonas.remove(profile.id)
                                            } else {
                                                selectedGlobalPersonas.add(profile.id)
                                            }
                                        },
                                        label = { Text(profile.displayName(), maxLines = 1) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    )
                                }
                            }
                        }
                    } else if (!isGlobal && allProfiles.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            allProfiles.forEach { profile ->
                                FilterChip(
                                    selected = selectedPersonaId == profile.id,
                                    onClick = { selectedPersonaId = profile.id },
                                    label = { Text(profile.displayName(), maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.macro_cooldown_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CooldownOptions.forEach { mins ->
                        FilterChip(
                            selected = cooldownMinutes == mins,
                            onClick = { cooldownMinutes = mins },
                            label = {
                                Text(
                                    text = "$mins min",
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }

                // Notification Reply Settings
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.macro_allow_reply_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.macro_allow_reply_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = allowReply,
                                onCheckedChange = { allowReply = it },
                                modifier = Modifier.testTag("macro_allow_reply_switch")
                            )
                        }

                        if (allowReply) {
                            Text(
                                text = stringResource(R.string.macro_max_reply_turns_label),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(1, 2, 3, 5).forEach { turns ->
                                    FilterChip(
                                        selected = maxReplyTurns == turns,
                                        onClick = { maxReplyTurns = turns },
                                        label = {
                                            Text(
                                                text = if (turns == 1) "1 vez" else "$turns veces",
                                                fontWeight = FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier.testTag("macro_reply_turn_chip_$turns")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        MacroEditorResult(
                            title = title.trim(),
                            targetPackage = targetPackage.trim(),
                            targetAppName = targetAppName.trim().ifBlank { targetPackage.trim() },
                            triggerContext = triggerContext.trim(),
                            cooldownMinutes = cooldownMinutes,
                            category = selectedCategory,
                            isGlobal = isGlobal,
                            personaId = if (isGlobal) null else selectedPersonaId,
                            assignedPersonaIds = if (isGlobal && !applyToAllChats) {
                                selectedGlobalPersonas.toList()
                            } else {
                                emptyList()
                            },
                            allowReply = allowReply,
                            maxReplyTurns = maxReplyTurns
                        )
                    )
                },
                enabled = targetPackage.isNotBlank() &&
                    triggerContext.isNotBlank() &&
                    (isGlobal || !showScopeControls || !selectedPersonaId.isNullOrBlank()),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("save_macro_rule_button")
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )

    if (showCreateCategoryDialog) {
        CreateOrRenameCategoryDialog(
            initialName = "",
            isRename = false,
            onDismiss = { showCreateCategoryDialog = false },
            onConfirm = { newCat ->
                val normalized = MacroCategory.normalize(newCat)
                if (localCategories.none { it.equals(normalized, ignoreCase = true) }) {
                    localCategories.add(normalized)
                }
                selectedCategory = normalized
                onCreateCategory(normalized)
                showCreateCategoryDialog = false
            }
        )
    }

    if (showAppPicker) {
        PhoneAppPickerDialog(
            apps = selectableAppsState,
            selectedPackage = targetPackage,
            onDismiss = { showAppPicker = false },
            onSelectApp = { app ->
                val previousAuto = "Al abrir $targetAppName"
                targetPackage = app.packageName
                targetAppName = app.appName
                if (title.isBlank() || title == previousAuto) {
                    title = "Al abrir ${app.appName}"
                }
                showAppPicker = false
            }
        )
    }
}

@Composable
private fun PhoneAppPickerDialog(
    apps: List<InstalledAppOption>?,
    selectedPackage: String,
    onDismiss: () -> Unit,
    onSelectApp: (InstalledAppOption) -> Unit
) {
    val extended = NexoThemeTokens.colors
    var searchQuery by remember { mutableStateOf("") }

    val filteredApps = remember(apps, searchQuery) {
        val list = apps ?: emptyList()
        val q = searchQuery.trim()
        if (q.isBlank()) {
            list
        } else {
            list.filter {
                it.appName.contains(q, ignoreCase = true) ||
                    it.packageName.contains(q, ignoreCase = true)
            }
        }
    }
    val installedApps = remember(filteredApps) { filteredApps.filter { it.isInstalled } }
    val presetApps = remember(filteredApps) { filteredApps.filter { !it.isInstalled } }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.macro_app_picker_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.macro_search_app_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cancel)
                                )
                            }
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extended.subtleBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("phone_app_picker_search")
                )

                if (apps == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.macro_app_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (filteredApps.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.macro_app_picker_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .testTag("phone_app_picker_list")
                    ) {
                        if (installedApps.isNotEmpty()) {
                            item(key = "header_installed") {
                                Text(
                                    text = stringResource(
                                        R.string.macro_app_picker_installed_header,
                                        installedApps.size
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                )
                            }
                            items(
                                items = installedApps,
                                key = { "installed_${it.packageName}" }
                            ) { app ->
                                AppPickerRow(
                                    app = app,
                                    selected = selectedPackage.equals(app.packageName, ignoreCase = true),
                                    onClick = { onSelectApp(app) }
                                )
                            }
                        }

                        if (presetApps.isNotEmpty()) {
                            item(key = "header_presets") {
                                Text(
                                    text = stringResource(R.string.macro_app_picker_presets_header),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(
                                        start = 4.dp,
                                        end = 4.dp,
                                        top = 8.dp,
                                        bottom = 4.dp
                                    )
                                )
                            }
                            items(
                                items = presetApps,
                                key = { "preset_${it.packageName}" }
                            ) { app ->
                                AppPickerRow(
                                    app = app,
                                    selected = selectedPackage.equals(app.packageName, ignoreCase = true),
                                    onClick = { onSelectApp(app) }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun AppPickerRow(
    app: InstalledAppOption,
    selected: Boolean,
    onClick: () -> Unit
) {
    val extended = NexoThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .border(
                width = 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                } else {
                    extended.subtleBorder.copy(alpha = 0.5f)
                },
                shape = RoundedCornerShape(14.dp)
            )
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("phone_app_row_${app.packageName}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            InstalledAppIcon(
                packageName = app.packageName,
                appName = app.appName,
                size = 38.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!app.isInstalled) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = stringResource(R.string.macro_app_not_installed_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
internal fun InstalledAppIcon(
    packageName: String,
    appName: String,
    size: Dp
) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, packageName) {
        value = withContext(Dispatchers.IO) {
            MacroPermissionHelper.loadAppIconBitmap(context, packageName)
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = appName,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
        ) {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = appName,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}
