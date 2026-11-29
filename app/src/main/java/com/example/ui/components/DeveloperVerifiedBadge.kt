package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R

val DeveloperGoldTint = Color(0xFFF5B400)
val DeveloperGoldContainer = Color(0xFFFFF3C4)
val DeveloperGoldOnContainer = Color(0xFF6B4800)

@Composable
fun DeveloperVerifiedBadge(
    displayName: String = "",
    iconSize: Dp = 20.dp,
    showLabelPill: Boolean = false,
    modifier: Modifier = Modifier
) {
    var showInfoDialog by remember { mutableStateOf(false) }
    val badgeCd = stringResource(R.string.developer_verified_badge_cd)

    if (showLabelPill) {
        Surface(
            shape = CircleShape,
            color = DeveloperGoldContainer.copy(alpha = 0.85f),
            modifier = modifier
                .clip(CircleShape)
                .minimumInteractiveComponentSize()
                .clickable(role = Role.Button, onClickLabel = badgeCd) { showInfoDialog = true }
                .semantics {
                    contentDescription = badgeCd
                    role = Role.Button
                }
                .testTag("developer_verified_badge")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Verified,
                    contentDescription = null,
                    tint = DeveloperGoldTint,
                    modifier = Modifier.size(iconSize)
                )
                Text(
                    text = stringResource(R.string.developer_verified_pill),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = DeveloperGoldOnContainer
                )
            }
        }
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = badgeCd) { showInfoDialog = true }
                .padding(3.dp)
                .semantics {
                    contentDescription = badgeCd
                    role = Role.Button
                }
                .testTag("developer_verified_badge")
        ) {
            Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = badgeCd,
                tint = DeveloperGoldTint,
                modifier = Modifier.size(iconSize)
            )
        }
    }

    if (showInfoDialog) {
        val cleanName = displayName.trim()
        val bodyText = if (cleanName.isNotBlank() && cleanName != "Usuario") {
            stringResource(R.string.developer_verified_dialog_body_named, cleanName)
        } else {
            stringResource(R.string.developer_verified_dialog_body_generic)
        }
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            icon = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(DeveloperGoldContainer)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = DeveloperGoldTint,
                        modifier = Modifier.size(28.dp)
                    )
                }
            },
            title = {
                Text(
                    text = stringResource(R.string.developer_verified_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = bodyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { showInfoDialog = false },
                    modifier = Modifier.testTag("developer_verified_dialog_ok")
                ) {
                    Text(
                        text = stringResource(R.string.developer_verified_dialog_ok),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.testTag("developer_verified_info_dialog")
        )
    }
}
