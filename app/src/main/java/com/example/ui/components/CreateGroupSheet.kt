package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.data.local.AiProfileEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.SharedChatRoom
import com.example.data.local.UserProfileModel
import com.example.ui.theme.NexoThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateGroupSheet(
    aiProfiles: List<AiProfileEntity>,
    mutualFriends: List<UserProfileModel> = emptyList(),
    myUid: String = "",
    initialGroup: ConversationEntity? = null,
    initialSharedGroup: SharedChatRoom? = null,
    onDismiss: () -> Unit,
    onConfirm: (title: String, selectedFriends: List<UserProfileModel>, selectedAis: List<AiProfileEntity>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extended = NexoThemeTokens.colors
    val isEditingLocalGroup = initialGroup != null
    val isEditingSharedGroup = initialSharedGroup != null
    val isEditing = isEditingLocalGroup || isEditingSharedGroup

    val allAvailableFriends = remember(mutualFriends, initialSharedGroup, myUid) {
        val byId = linkedMapOf<String, UserProfileModel>()
        mutualFriends.forEach { byId[it.userId] = it }
        initialSharedGroup?.members?.values?.forEach { member ->
            if (member.uid.isNotBlank() && member.uid != myUid && !byId.containsKey(member.uid)) {
                byId[member.uid] = UserProfileModel(
                    userId = member.uid,
                    displayName = member.displayName,
                    photoUrl = member.photoUrl
                )
            }
        }
        byId.values.toList()
    }

    val allAvailableAis = remember(aiProfiles, initialSharedGroup) {
        val byId = linkedMapOf<String, AiProfileEntity>()
        aiProfiles.forEach { byId[it.id] = it }
        initialSharedGroup?.aiParticipants?.forEach { snap ->
            if (snap.id.isNotBlank() && !byId.containsKey(snap.id)) {
                byId[snap.id] = snap.toAiProfileEntity()
            }
        }
        byId.values.toList()
    }

    var groupName by remember(initialGroup?.id, initialSharedGroup?.chatId) {
        mutableStateOf(initialSharedGroup?.title ?: initialGroup?.title ?: "")
    }
    val selectedFriendIds = remember(initialGroup?.id, initialSharedGroup?.chatId) {
        mutableStateListOf<String>().apply {
            if (initialSharedGroup != null) {
                addAll(initialSharedGroup.memberUids.filter { it != myUid })
            }
        }
    }
    val selectedAiIds = remember(initialGroup?.id, initialSharedGroup?.chatId) {
        mutableStateListOf<String>().apply {
            if (initialSharedGroup != null) {
                addAll(initialSharedGroup.aiParticipants.map { it.id })
            } else if (initialGroup != null) {
                addAll(initialGroup.parsedParticipantIds())
            }
        }
    }

    val selectedFriends = remember(selectedFriendIds.toList(), allAvailableFriends) {
        selectedFriendIds.mapNotNull { id -> allAvailableFriends.firstOrNull { it.userId == id } }
    }
    val selectedAis = remember(selectedAiIds.toList(), allAvailableAis) {
        selectedAiIds.mapNotNull { id -> allAvailableAis.firstOrNull { it.id == id } }
    }

    val showFriendsSection = !isEditingLocalGroup && allAvailableFriends.isNotEmpty()
    val canConfirm = if (isEditingLocalGroup) {
        selectedAis.size >= 2
    } else if (isEditingSharedGroup) {
        selectedFriends.isNotEmpty()
    } else {
        selectedFriends.isNotEmpty() || selectedAis.size >= 2
    }

    val previewProfiles = remember(selectedFriends, selectedAis) {
        selectedFriends.map { it.toFriendAiProfile() } + selectedAis
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (previewProfiles.size >= 2) {
                    GroupAvatar(participants = previewProfiles, size = 46.dp)
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GroupAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            if (isEditing) R.string.edit_group else R.string.create_group
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(
                            if (showFriendsSection) R.string.group_mixed_hint else R.string.select_group_ais
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = groupName,
                onValueChange = { groupName = it },
                label = { Text(stringResource(R.string.group_name_label)) },
                placeholder = { Text(stringResource(R.string.group_name_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = extended.subtleBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("group_name_input")
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp)
            ) {
                if (showFriendsSection) {
                    item(key = "section_mutual_friends") {
                        Text(
                            text = stringResource(R.string.mutual_friends_section),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                        )
                    }
                    items(allAvailableFriends, key = { "friend_${it.userId}" }) { friend ->
                        val isSelected = selectedFriendIds.contains(friend.userId)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        extended.subtleBorder.copy(alpha = 0.7f)
                                    },
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    if (isSelected) {
                                        selectedFriendIds.remove(friend.userId)
                                    } else {
                                        selectedFriendIds.add(friend.userId)
                                    }
                                }
                                .testTag("group_friend_toggle_${friend.userId}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                UserAvatar(
                                    avatarPath = friend.photoUrl,
                                    photoUrl = friend.photoUrl,
                                    userName = friend.displayName,
                                    size = 44.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = friend.displayName.ifBlank { "Amigo" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = stringResource(R.string.friend_badge),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }
                                SelectionCheckCircle(isSelected = isSelected)
                            }
                        }
                    }

                    if (allAvailableAis.isNotEmpty()) {
                        item(key = "section_ai_characters") {
                            Text(
                                text = stringResource(R.string.ai_characters_section),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                            )
                        }
                    }
                }

                items(allAvailableAis, key = { "ai_${it.id}" }) { profile ->
                    val isSelected = selectedAiIds.contains(profile.id)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    extended.subtleBorder.copy(alpha = 0.7f)
                                },
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                if (isSelected) {
                                    selectedAiIds.remove(profile.id)
                                } else {
                                    selectedAiIds.add(profile.id)
                                }
                            }
                            .testTag("group_member_toggle_${profile.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            PersonaAvatar(
                                profile = profile,
                                size = 44.dp,
                                showOnlineDot = false
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.displayName(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = profile.tagline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            SelectionCheckCircle(isSelected = isSelected)
                        }
                    }
                }
            }

            if (!canConfirm) {
                Text(
                    text = stringResource(
                        if (showFriendsSection) R.string.group_min_mixed_error else R.string.group_min_ais_error
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Button(
                    onClick = { onConfirm(groupName, selectedFriends, selectedAis) },
                    enabled = canConfirm,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(2f)
                        .height(48.dp)
                        .testTag("confirm_create_group_button")
                ) {
                    Text(
                        text = stringResource(
                            if (isEditing) R.string.save else R.string.create_group
                        ),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectionCheckCircle(isSelected: Boolean) {
    val extended = NexoThemeTokens.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(
                if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    extended.searchPillBg
                }
            )
            .border(
                width = 1.dp,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    extended.subtleBorder
                },
                shape = CircleShape
            )
    ) {
        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
