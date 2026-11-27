package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.macro.MacroPermissionHelper
import com.example.ui.theme.NexoThemeTokens

@Composable
fun MacroPermissionsDialog(
    autoRequestNotificationsOnShow: Boolean,
    onDismiss: () -> Unit,
    onPermissionsUpdated: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val extended = NexoThemeTokens.colors

    var hasNotifications by remember {
        mutableStateOf(MacroPermissionHelper.hasNotificationPermission(context))
    }
    var hasUsageStats by remember {
        mutableStateOf(MacroPermissionHelper.hasUsageStatsPermission(context))
    }
    var hasAutoPrompted by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifications = granted || MacroPermissionHelper.hasNotificationPermission(context)
        onPermissionsUpdated()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifications = MacroPermissionHelper.hasNotificationPermission(context)
                hasUsageStats = MacroPermissionHelper.hasUsageStatsPermission(context)
                onPermissionsUpdated()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(autoRequestNotificationsOnShow) {
        if (autoRequestNotificationsOnShow && !hasAutoPrompted && !hasNotifications &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            hasAutoPrompted = true
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        title = {
            Text(
                text = stringResource(R.string.macro_perms_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.macro_perms_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                PermissionRequirementCard(
                    icon = Icons.Rounded.NotificationsActive,
                    title = stringResource(R.string.macro_perm_notif_title),
                    description = stringResource(R.string.macro_perm_notif_desc),
                    granted = hasNotifications,
                    actionLabel = stringResource(R.string.macro_perm_allow),
                    grantedColor = extended.onlineDot,
                    subtleBorder = extended.subtleBorder,
                    buttonTag = "grant_notifications_perm_button",
                    onActionClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            MacroPermissionHelper.openAppNotificationSettings(context)
                        }
                    }
                )

                PermissionRequirementCard(
                    icon = Icons.Rounded.Apps,
                    title = stringResource(R.string.macro_perm_usage_title),
                    description = stringResource(R.string.macro_perm_usage_desc),
                    granted = hasUsageStats,
                    actionLabel = stringResource(R.string.macro_perm_open_settings),
                    grantedColor = extended.onlineDot,
                    subtleBorder = extended.subtleBorder,
                    buttonTag = "grant_usage_stats_perm_button",
                    onActionClick = {
                        MacroPermissionHelper.openUsageAccessSettings(context)
                    }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("macro_perms_continue_button")
            ) {
                Text(
                    text = if (hasNotifications && hasUsageStats) {
                        stringResource(R.string.macro_perms_done)
                    } else {
                        stringResource(R.string.macro_perms_later)
                    }
                )
            }
        },
        dismissButton = if (!hasNotifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            {
                TextButton(
                    onClick = { MacroPermissionHelper.openAppNotificationSettings(context) }
                ) {
                    Text(stringResource(R.string.settings))
                }
            }
        } else {
            null
        }
    )
}

@Composable
private fun PermissionRequirementCard(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    grantedColor: androidx.compose.ui.graphics.Color,
    subtleBorder: androidx.compose.ui.graphics.Color,
    buttonTag: String,
    onActionClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (granted) grantedColor.copy(alpha = 0.45f) else subtleBorder,
                shape = RoundedCornerShape(16.dp)
            )
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                    contentDescription = null,
                    tint = if (granted) grantedColor else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(
                        if (granted) R.string.macro_perm_granted else R.string.macro_perm_pending
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (granted) grantedColor else MaterialTheme.colorScheme.primary
                )

                if (!granted) {
                    OutlinedButton(
                        onClick = onActionClick,
                        shape = CircleShape,
                        modifier = Modifier
                            .height(40.dp)
                            .testTag(buttonTag)
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}
