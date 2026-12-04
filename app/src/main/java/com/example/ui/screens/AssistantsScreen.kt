package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AiMacroEntity
import com.example.data.local.AiProfileEntity
import com.example.data.local.MacroCategory
import com.example.data.local.RelationshipStatsLogic
import com.example.ui.components.PersonaAvatar
import com.example.ui.theme.NexoThemeTokens

private enum class AssistantsSubTab {
    PERSONAS,
    MACROS
}

@Composable
fun AssistantsScreen(
    profiles: List<AiProfileEntity>,
    existingChatPersonaIds: Set<String> = emptySet(),
    mutualFriendsCount: Int = 0,
    allMacros: List<AiMacroEntity> = emptyList(),
    macroCategories: List<String> = MacroCategory.defaults,
    draftKeys: Set<String> = emptySet(),
    onCreateNewAi: () -> Unit,
    onCreateGroup: () -> Unit,
    onEditProfile: (AiProfileEntity) -> Unit,
    onDeleteProfile: (AiProfileEntity) -> Unit = {},
    onExportProfile: (AiProfileEntity) -> Unit = {},
    onImportProfile: () -> Unit = {},
    onStartChatWithProfile: (AiProfileEntity) -> Unit,
    onCallProfile: (AiProfileEntity) -> Unit = {},
    onOpenMacroPermissions: () -> Unit = {},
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
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onToggleMacro: (Long, Boolean) -> Unit = { _, _ -> },
    onDeleteMacro: (Long) -> Unit = {},
    onTestMacro: suspend (AiMacroEntity, String?) -> Result<String> = { _, _ ->
        Result.failure(IllegalStateException("Not configured"))
    },
    onMoveMacroCategory: (Long, String) -> Unit = { _, _ -> },
    onUpdateGlobalAssignments: (Long, List<String>) -> Unit = { _, _ -> },
    onCloneMacroToPersonas: (Long, List<String>) -> Unit = { _, _ -> },
    onPromoteMacroToGlobal: (Long) -> Unit = {},
    onAddMacroCategory: (String) -> Unit = {},
    onRenameMacroCategory: (String, String) -> Unit = { _, _ -> },
    onDeleteMacroCategory: (String) -> Unit = {},
    justCharacterEventEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    var profileToDelete by remember { mutableStateOf<AiProfileEntity?>(null) }
    var obsessiveBlockProfile by remember { mutableStateOf<AiProfileEntity?>(null) }
    var activeSubTab by rememberSaveable { mutableStateOf(AssistantsSubTab.PERSONAS) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text(
                text = stringResource(
                    if (activeSubTab == AssistantsSubTab.PERSONAS) {
                        R.string.assistants_title
                    } else {
                        R.string.macros_screen_title
                    }
                ),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            if (activeSubTab == AssistantsSubTab.PERSONAS) {
                val hasNewDraft = com.example.data.local.AiProfileDraft.NEW_DRAFT_KEY in draftKeys
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onImportProfile,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("import_ai_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileUpload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = stringResource(R.string.ai_import_character))
                    }

                    Button(
                        onClick = onCreateNewAi,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("create_ai_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (hasNewDraft) {
                                "${stringResource(R.string.create_ai)} • ${stringResource(R.string.ai_draft_badge)}"
                            } else {
                                stringResource(R.string.create_ai)
                            }
                        )
                    }
                }
            }
        }

        // Segmented tab selector: Personajes | Macros
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(4.dp)
            ) {
                val personasSelected = activeSubTab == AssistantsSubTab.PERSONAS
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (personasSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { activeSubTab = AssistantsSubTab.PERSONAS }
                        .testTag("assistants_tab_personas")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (personasSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.assistants_tab_personas),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (personasSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                val macrosSelected = activeSubTab == AssistantsSubTab.MACROS
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (macrosSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { activeSubTab = AssistantsSubTab.MACROS }
                        .testTag("assistants_tab_macros")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = if (macrosSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (allMacros.isNotEmpty()) {
                                "${stringResource(R.string.assistants_tab_macros)} (${allMacros.size})"
                            } else {
                                stringResource(R.string.assistants_tab_macros)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (macrosSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }

        if (activeSubTab == AssistantsSubTab.MACROS) {
            MacrosScreen(
                allMacros = allMacros,
                profiles = profiles,
                categories = macroCategories,
                showBackButton = false,
                applyHeaderTopPadding = false,
                onOpenMacroPermissions = onOpenMacroPermissions,
                onSaveMacro = onSaveMacro,
                onToggleMacro = onToggleMacro,
                onDeleteMacro = onDeleteMacro,
                onTestMacro = onTestMacro,
                onMoveMacroCategory = onMoveMacroCategory,
                onUpdateGlobalAssignments = onUpdateGlobalAssignments,
                onCloneMacroToPersonas = onCloneMacroToPersonas,
                onPromoteMacroToGlobal = onPromoteMacroToGlobal,
                onAddCategory = onAddMacroCategory,
                onRenameCategory = onRenameMacroCategory,
                onDeleteCategory = onDeleteMacroCategory,
                justCharacterEventEnabled = justCharacterEventEnabled,
                modifier = Modifier.weight(1f)
            )
            return@Column
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (profiles.size >= 2 || mutualFriendsCount >= 1) {
                item(key = "create_group_banner") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onCreateGroup)
                            .testTag("assistants_create_group_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GroupAdd,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.create_group),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = stringResource(R.string.select_group_ais),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = stringResource(R.string.new_group),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            items(profiles, key = { it.id }) { profile ->
                val isObsessive = RelationshipStatsLogic.isObsessiveLoveActive(
                    profile = profile,
                    justCharacterEventEnabled = justCharacterEventEnabled
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isObsessive) {
                        extended.obsessiveContainer.copy(alpha = 0.42f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (isObsessive) 1.4.dp else 1.dp,
                            color = if (isObsessive) {
                                extended.obsessiveAccent.copy(alpha = 0.65f)
                            } else {
                                extended.subtleBorder.copy(alpha = 0.8f)
                            },
                            shape = RoundedCornerShape(20.dp)
                        )
                        .testTag("assistant_card_${profile.id}")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            PersonaAvatar(
                                profile = profile,
                                size = 58.dp,
                                showOnlineDot = true,
                                isObsessive = isObsessive
                            )

                            Column(
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = profile.displayName(),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(
                                            alpha = 0.65f
                                        )
                                    ) {
                                        Text(
                                            text = profile.responseStyle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(
                                                horizontal = 8.dp,
                                                vertical = 3.dp
                                            )
                                        )
                                    }
                                    if (profile.id in draftKeys) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.tertiaryContainer
                                        ) {
                                            Text(
                                                text = stringResource(R.string.ai_draft_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.padding(
                                                    horizontal = 8.dp,
                                                    vertical = 3.dp
                                                )
                                            )
                                        }
                                    }
                                }
                                if (isObsessive) {
                                    Surface(
                                        shape = CircleShape,
                                        color = extended.obsessiveContainer,
                                        border = BorderStroke(0.8.dp, extended.obsessiveAccent.copy(alpha = 0.6f)),
                                        modifier = Modifier.testTag("assistant_obsessive_badge_${profile.id}")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Favorite,
                                                contentDescription = null,
                                                tint = extended.obsessiveAccent,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.assistant_obsessive_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = extended.obsessiveOnContainer
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = if (profile.nickname.isNotBlank() &&
                                        !profile.nickname.trim().equals(profile.name, ignoreCase = true)
                                    ) {
                                        "${profile.name} • ${profile.tagline}"
                                    } else {
                                        profile.tagline
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = {
                                    val snap = RelationshipStatsLogic.snapshotFromProfile(profile)
                                    if (justCharacterEventEnabled && snap.hasReached500) {
                                        obsessiveBlockProfile = profile
                                    } else {
                                        profileToDelete = profile
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("delete_assistant_${profile.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.ai_delete_profile),
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        if (isObsessive) {
                            Text(
                                text = stringResource(R.string.assistant_obsessive_note),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = extended.obsessiveAccent,
                                modifier = Modifier.testTag("assistant_obsessive_note_${profile.id}")
                            )
                        }

                        if (profile.appearance.isNotBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.ai_appearance_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = profile.appearance,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (profile.personality.isNotBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.ai_personality_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = profile.personality,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (profile.behaviorInstructions.isNotBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.ai_behaviors_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = profile.behaviorInstructions,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { onEditProfile(profile) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("edit_assistant_${profile.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.customize_ai),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            FilledTonalIconButton(
                                onClick = { onExportProfile(profile) },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("export_assistant_${profile.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FileDownload,
                                    contentDescription = stringResource(R.string.ai_export_character),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            FilledTonalIconButton(
                                onClick = { onCallProfile(profile) },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("call_assistant_${profile.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Call,
                                    contentDescription = stringResource(R.string.call_button_desc),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Button(
                                onClick = { onStartChatWithProfile(profile) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("chat_assistant_${profile.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChatBubbleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                val hasExistingChat = existingChatPersonaIds.contains(profile.id)
                                Text(
                                    text = stringResource(
                                        if (hasExistingChat) R.string.ai_open_chat else R.string.ai_chat_now
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    profileToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { profileToDelete = null },
            title = { Text(stringResource(R.string.delete_ai_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.delete_ai_confirm_body,
                        target.displayName()
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteProfile(target)
                        profileToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_assistant_button")
                ) {
                    Text(
                        text = stringResource(R.string.delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { profileToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    obsessiveBlockProfile?.let { target ->
        AlertDialog(
            onDismissRequest = { obsessiveBlockProfile = null },
            title = { Text(stringResource(R.string.obsessive_block_delete_title, target.displayName())) },
            text = { Text(stringResource(R.string.obsessive_block_delete_body, target.displayName())) },
            confirmButton = {
                Button(
                    onClick = { obsessiveBlockProfile = null },
                    modifier = Modifier.testTag("dismiss_obsessive_delete_block_button")
                ) {
                    Text(stringResource(R.string.obsessive_block_cta))
                }
            }
        )
    }
}
