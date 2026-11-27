package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.preferences.OfflineChatStorageMode
import com.example.data.remote.NanoSupportState
import com.example.ui.theme.NexoThemeTokens

@Composable
fun OfflineCompatibilityDialog(
    nanoSupportState: NanoSupportState,
    isAlreadyUsingNano: Boolean,
    selectedStorageMode: OfflineChatStorageMode,
    onSelectStorageMode: (OfflineChatStorageMode) -> Unit,
    onUseOfflineNano: () -> Unit,
    onDismiss: () -> Unit
) {
    val extended = NexoThemeTokens.colors

    val accentColor = when (nanoSupportState) {
        NanoSupportState.Available -> extended.onlineDot
        NanoSupportState.Downloadable, is NanoSupportState.Downloading -> extended.warningAccent
        is NanoSupportState.Unavailable -> MaterialTheme.colorScheme.error
        NanoSupportState.Checking -> MaterialTheme.colorScheme.primary
    }

    val icon = when (nanoSupportState) {
        NanoSupportState.Available -> Icons.Rounded.CheckCircle
        NanoSupportState.Downloadable, is NanoSupportState.Downloading -> Icons.Rounded.DownloadForOffline
        is NanoSupportState.Unavailable -> Icons.Rounded.ErrorOutline
        NanoSupportState.Checking -> Icons.Rounded.CloudOff
    }

    val titleText = when (nanoSupportState) {
        NanoSupportState.Checking -> stringResource(R.string.offline_dialog_title_checking)
        NanoSupportState.Available -> stringResource(R.string.offline_dialog_title_compatible)
        NanoSupportState.Downloadable, is NanoSupportState.Downloading ->
            stringResource(R.string.offline_dialog_title_needs_download)
        is NanoSupportState.Unavailable -> stringResource(R.string.offline_dialog_title_incompatible)
    }

    val bodyText = when (nanoSupportState) {
        NanoSupportState.Checking -> stringResource(R.string.offline_dialog_body_checking)
        NanoSupportState.Available -> stringResource(R.string.offline_dialog_body_compatible)
        NanoSupportState.Downloadable, is NanoSupportState.Downloading ->
            stringResource(R.string.offline_dialog_body_needs_download)
        is NanoSupportState.Unavailable ->
            nanoSupportState.reason?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.offline_dialog_body_incompatible)
    }

    val showStorageOptions = nanoSupportState == NanoSupportState.Available ||
        nanoSupportState == NanoSupportState.Downloadable

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("offline_compatibility_dialog")
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f))
                ) {
                    if (nanoSupportState == NanoSupportState.Checking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            strokeWidth = 2.6.dp,
                            color = accentColor
                        )
                    } else {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.12f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.offline_dialog_badge),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                    }
                }

                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("offline_dialog_title")
                )

                Text(
                    text = bodyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("offline_dialog_body")
                )

                if (showStorageOptions) {
                    OfflineStorageModeSelector(
                        selectedMode = selectedStorageMode,
                        onSelectMode = onSelectStorageMode,
                        compact = true
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                if (nanoSupportState == NanoSupportState.Available && !isAlreadyUsingNano) {
                    Button(
                        onClick = onUseOfflineNano,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("offline_dialog_use_nano_button")
                    ) {
                        Text(stringResource(R.string.offline_use_nano_cta))
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("offline_dialog_dismiss_button")
                    ) {
                        Text(stringResource(R.string.offline_dialog_close))
                    }
                } else {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("offline_dialog_dismiss_button")
                    ) {
                        Text(stringResource(R.string.offline_dialog_understood))
                    }
                }
            }
        }
    }
}

@Composable
fun OfflineStorageModeDialog(
    currentMode: OfflineChatStorageMode,
    onSelectMode: (OfflineChatStorageMode) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("offline_storage_mode_dialog")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.offline_storage_dialog_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.offline_storage_section_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OfflineStorageModeSelector(
                    selectedMode = currentMode,
                    onSelectMode = { mode ->
                        onSelectMode(mode)
                        onDismiss()
                    },
                    compact = false,
                    showHeader = false
                )

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("offline_storage_dialog_close")
                    ) {
                        Text(stringResource(R.string.offline_dialog_close))
                    }
                }
            }
        }
    }
}

@Composable
fun OfflineStorageModeSelector(
    selectedMode: OfflineChatStorageMode,
    onSelectMode: (OfflineChatStorageMode) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    showHeader: Boolean = true
) {
    val extended = NexoThemeTokens.colors

    Column(
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        if (showHeader) {
            Text(
                text = stringResource(R.string.offline_storage_section_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!compact) {
                Text(
                    text = stringResource(R.string.offline_storage_section_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        OfflineStorageOptionCard(
            icon = Icons.Rounded.Forum,
            title = stringResource(R.string.offline_storage_integrate_title),
            description = stringResource(R.string.offline_storage_integrate_desc),
            selected = selectedMode == OfflineChatStorageMode.INTEGRATE_BASE,
            subtleBorder = extended.subtleBorder,
            compact = compact,
            testTag = "offline_storage_option_integrate",
            onClick = { onSelectMode(OfflineChatStorageMode.INTEGRATE_BASE) }
        )

        OfflineStorageOptionCard(
            icon = Icons.Rounded.CloudOff,
            title = stringResource(R.string.offline_storage_separate_title),
            description = stringResource(R.string.offline_storage_separate_desc),
            selected = selectedMode == OfflineChatStorageMode.SEPARATE_OFFLINE,
            subtleBorder = extended.subtleBorder,
            compact = compact,
            testTag = "offline_storage_option_separate",
            onClick = { onSelectMode(OfflineChatStorageMode.SEPARATE_OFFLINE) }
        )

        OfflineStorageOptionCard(
            icon = Icons.Rounded.VisibilityOff,
            title = stringResource(R.string.offline_storage_dont_save_title),
            description = stringResource(R.string.offline_storage_dont_save_desc),
            selected = selectedMode == OfflineChatStorageMode.DO_NOT_SAVE,
            subtleBorder = extended.subtleBorder,
            compact = compact,
            testTag = "offline_storage_option_dont_save",
            onClick = { onSelectMode(OfflineChatStorageMode.DO_NOT_SAVE) }
        )
    }
}

@Composable
private fun OfflineStorageOptionCard(
    icon: ImageVector,
    title: String,
    description: String,
    selected: Boolean,
    subtleBorder: androidx.compose.ui.graphics.Color,
    compact: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                subtleBorder.copy(alpha = 0.7f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(
                horizontal = 12.dp,
                vertical = if (compact) 8.dp else 10.dp
            )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(if (compact) 30.dp else 34.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(if (compact) 16.dp else 18.dp)
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = if (selected) {
                    Icons.Rounded.CheckCircle
                } else {
                    Icons.Rounded.RadioButtonUnchecked
                },
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                },
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
