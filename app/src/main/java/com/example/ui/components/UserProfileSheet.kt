package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.preferences.ApiConfig
import com.example.data.remote.CloudSyncState
import com.example.ui.theme.NexoThemeTokens
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileSheet(
    currentConfig: ApiConfig,
    firebaseUid: String? = Firebase.auth.currentUser?.uid,
    cloudSyncState: CloudSyncState = CloudSyncState.Idle,
    onDismiss: () -> Unit,
    onPickPhoto: suspend (Uri) -> String?,
    onGoogleSignIn: suspend () -> Result<Boolean> = { Result.failure(Exception("Not configured")) },
    onGoogleSignOut: () -> Unit = {},
    onSyncNow: () -> Unit = {},
    onSetDeveloperMode: (Boolean) -> Unit = {},
    onSave: (name: String, username: String, avatarPath: String?, bannerPath: String?, aboutForAi: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extended = NexoThemeTokens.colors
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var name by remember(currentConfig.userName) { mutableStateOf(currentConfig.userName) }
    var username by remember(currentConfig.userUsername) { mutableStateOf(currentConfig.userUsername) }
    var avatarPath by remember(currentConfig.userAvatarPath) {
        mutableStateOf(currentConfig.userAvatarPath)
    }
    var bannerPath by remember(currentConfig.userFullBodyPhotoPath) { // reusing full body or storing banner
        mutableStateOf(currentConfig.userFullBodyPhotoPath)
    }
    var aboutForAi by remember(currentConfig.userAboutForAi) {
        mutableStateOf(currentConfig.userAboutForAi)
    }

    var isSigningIn by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showDeveloperPasswordDialog by remember { mutableStateOf(false) }
    val currentUser = remember(firebaseUid) { Firebase.auth.currentUser }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val copied = onPickPhoto(uri)
                if (!copied.isNullOrBlank()) {
                    avatarPath = copied
                }
            }
        }
    }

    val bannerPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val copied = onPickPhoto(uri)
                if (!copied.isNullOrBlank()) {
                    bannerPath = copied
                }
            }
        }
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text(stringResource(R.string.auth_sign_out_confirm_title)) },
            text = { Text(stringResource(R.string.auth_sign_out_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirm = false
                        onGoogleSignOut()
                    },
                    modifier = Modifier.testTag("confirm_google_sign_out_button")
                ) {
                    Text(
                        text = stringResource(R.string.auth_sign_out_cta),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showDeveloperPasswordDialog) {
        val unlockedToastText = stringResource(R.string.profile_developer_unlocked_toast)
        DeveloperConsolePasswordDialog(
            title = stringResource(R.string.profile_developer_password_title),
            subtitle = stringResource(R.string.profile_developer_password_subtitle),
            onDismiss = { showDeveloperPasswordDialog = false },
            onAuthenticated = {
                showDeveloperPasswordDialog = false
                onSetDeveloperMode(true)
                Toast.makeText(context, unlockedToastText, Toast.LENGTH_LONG).show()
            }
        )
    }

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
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Editar Perfil y Cuenta",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (currentConfig.isDeveloperMode) {
                        DeveloperVerifiedBadge(
                            displayName = name.ifBlank { currentConfig.userName },
                            iconSize = 20.dp
                        )
                    }
                }
                Text(
                    text = "Personaliza tu perfil, banner e información para la IA",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Google Account & Cloud Sync Section
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = androidx.compose.foundation.BorderStroke(1.dp, extended.subtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = when (cloudSyncState) {
                                is CloudSyncState.Error -> Icons.Rounded.CloudOff
                                is CloudSyncState.Syncing -> Icons.Rounded.CloudSync
                                else -> Icons.Rounded.CloudDone
                            },
                            contentDescription = null,
                            tint = if (cloudSyncState is CloudSyncState.Error) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.account_section_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (!firebaseUid.isNullOrBlank()) {
                        val accountLabel = currentUser?.email
                            ?: currentConfig.accountEmail.takeIf { it.isNotBlank() }
                            ?: currentUser?.displayName
                            ?: currentConfig.accountDisplayName.takeIf { it.isNotBlank() }
                            ?: "Google"
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                        ) {
                            Text(
                                text = "${stringResource(R.string.signed_in_as)} $accountLabel",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.account_sync_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            val syncStatusText = when (cloudSyncState) {
                                is CloudSyncState.Syncing -> stringResource(R.string.account_syncing)
                                is CloudSyncState.Synced -> stringResource(R.string.account_synced)
                                is CloudSyncState.Error -> stringResource(R.string.account_sync_error, cloudSyncState.message)
                                CloudSyncState.Idle -> stringResource(R.string.cloud_sync_active)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (cloudSyncState is CloudSyncState.Syncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp
                                    )
                                }
                                Text(
                                    text = syncStatusText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (cloudSyncState is CloudSyncState.Error) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = onSyncNow,
                                    enabled = cloudSyncState !is CloudSyncState.Syncing,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .testTag("cloud_sync_now_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Sync,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.account_sync_now),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showSignOutConfirm = true },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("google_sign_out_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Logout,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.auth_sign_out_cta),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.account_sync_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                scope.launch {
                                    isSigningIn = true
                                    val result = onGoogleSignIn()
                                    isSigningIn = false
                                    if (result.isSuccess) {
                                        Toast.makeText(
                                            context,
                                            "¡Sesión iniciada y cuenta sincronizada!",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "No se pudo iniciar sesión con Google",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            enabled = !isSigningIn,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Login,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isSigningIn) {
                                    stringResource(R.string.auth_signing_in)
                                } else {
                                    stringResource(R.string.google_sign_in)
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Banner & Avatar Picker
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Banner de perfil", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    val bannerModel = remember(bannerPath) { resolveComposeImageModel(bannerPath) }
                    if (bannerModel != null) {
                        AsyncImage(
                            model = bannerModel,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Button(
                        onClick = {
                            bannerPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .height(36.dp)
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cambiar banner")
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                UserAvatar(
                    avatarPath = avatarPath,
                    userName = name,
                    size = 84.dp
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(42.dp)
                            .testTag("pick_user_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.profile_photo_choose))
                    }

                    if (!avatarPath.isNullOrBlank()) {
                        TextButton(
                            onClick = { avatarPath = null },
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("remove_user_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.profile_photo_remove),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.profile_name_label)) },
                placeholder = { Text(stringResource(R.string.profile_name_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = extended.subtleBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("user_profile_name_input")
            )

            val isDev = currentConfig.isDeveloperMode
            val canChangeUser = com.example.data.preferences.ApiConfigStore.canChangeUsername(currentConfig.lastUsernameChangedAt, isDev)
            val daysRemaining = com.example.data.preferences.ApiConfigStore.getDaysUntilNextUsernameChange(currentConfig.lastUsernameChangedAt, isDev)
            val isUsernameOnCooldown = !canChangeUser

            OutlinedTextField(
                value = username,
                onValueChange = { raw ->
                    username = raw
                        .removePrefix("@")
                        .replace("@", "")
                        .replace(Regex("\\s+"), "_")
                        .filter { it.isLetterOrDigit() || it == '_' || it == '.' || it == '-' }
                        .take(24)
                },
                label = { Text(stringResource(R.string.profile_username_label)) },
                placeholder = { Text(stringResource(R.string.profile_username_hint)) },
                prefix = { Text("@") },
                supportingText = {
                    when {
                        isDev -> {
                            Text(
                                text = stringResource(R.string.username_cooldown_dev_override),
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        isUsernameOnCooldown -> {
                            Text(
                                text = stringResource(R.string.username_cooldown_hint, daysRemaining),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        else -> {
                            Text(stringResource(R.string.profile_username_helper))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = if (isUsernameOnCooldown) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = if (isUsernameOnCooldown) MaterialTheme.colorScheme.error.copy(alpha = 0.5f) else extended.subtleBorder
                ),
                trailingIcon = {
                    if (isUsernameOnCooldown) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    } else if (isDev) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = "DEV",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("user_profile_username_input")
            )

            OutlinedTextField(
                value = aboutForAi,
                onValueChange = { aboutForAi = it },
                label = { Text(stringResource(R.string.profile_about_label)) },
                placeholder = { Text(stringResource(R.string.profile_about_hint)) },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = extended.subtleBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("user_profile_about_input")
            )

            // Developer access card
            val disabledToastText = stringResource(R.string.profile_developer_disabled_toast)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (currentConfig.isDeveloperMode) {
                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                },
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (currentConfig.isDeveloperMode) {
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                    } else {
                        extended.subtleBorder
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_sheet_developer_access_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = null,
                        tint = if (currentConfig.isDeveloperMode) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.profile_developer_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(
                                if (currentConfig.isDeveloperMode) {
                                    R.string.profile_developer_unlocked_subtitle
                                } else {
                                    R.string.profile_developer_locked_subtitle
                                }
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (currentConfig.isDeveloperMode) {
                        TextButton(
                            onClick = {
                                onSetDeveloperMode(false)
                                Toast.makeText(context, disabledToastText, Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("profile_sheet_developer_disable_button")
                        ) {
                            Text(
                                text = stringResource(R.string.profile_developer_disable_cta),
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = { showDeveloperPasswordDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("profile_sheet_developer_unlock_button")
                        ) {
                            Text(stringResource(R.string.profile_developer_unlock_cta))
                        }
                    }
                }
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
                    onClick = {
                        val requestedChange = username.trim() != currentConfig.userUsername.trim()
                        if (requestedChange && !canChangeUser) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.username_cooldown_error, daysRemaining),
                                Toast.LENGTH_LONG
                            ).show()
                            onSave(name, currentConfig.userUsername, avatarPath, bannerPath, aboutForAi)
                        } else {
                            onSave(name, username, avatarPath, bannerPath, aboutForAi)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(2f)
                        .height(48.dp)
                        .testTag("save_user_profile_button")
                ) {
                    Text(
                        text = stringResource(R.string.save),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
