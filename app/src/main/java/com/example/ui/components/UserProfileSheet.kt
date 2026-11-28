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
import com.example.data.remote.FirestoreSyncManager
import com.example.ui.theme.NexoThemeTokens
import com.example.util.AuthManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileSheet(
    currentConfig: ApiConfig,
    onDismiss: () -> Unit,
    onPickPhoto: suspend (Uri) -> String?,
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

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isSigningIn by remember { mutableStateOf(false) }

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
                Text(
                    text = "Editar Perfil y Cuenta",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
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
                            imageVector = Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.account_sync_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    val user = currentUser
                    if (user != null) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        ) {
                            Text(
                                text = "${stringResource(R.string.signed_in_as)} ${user.email ?: user.displayName ?: "Google User"}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "✓ ${stringResource(R.string.cloud_sync_active)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            AuthManager.signOut()
                                            currentUser = null
                                            Toast.makeText(context, "Sesión de Google cerrada", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Logout,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.google_sign_out), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    } else {
                        Button(
                            onClick = {
                                scope.launch {
                                    isSigningIn = true
                                    val result = AuthManager.signInWithGoogle(context)
                                    isSigningIn = false
                                    if (result.isSuccess) {
                                        currentUser = Firebase.auth.currentUser
                                        currentUser?.let { u ->
                                            if (name.isBlank()) {
                                                name = u.displayName ?: "Usuario"
                                            }
                                            if (username.isBlank()) {
                                                username = u.email?.substringBefore("@").orEmpty()
                                            }
                                            FirestoreSyncManager.syncUserData(
                                                context = context,
                                                profileName = name,
                                                username = username,
                                                avatarPath = avatarPath,
                                                bannerPath = bannerPath,
                                                aboutForAi = aboutForAi
                                            )
                                        }
                                        Toast.makeText(context, "¡Sesión iniciada con Google correctamente!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "No se pudo iniciar sesión con Google", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Login,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isSigningIn) "Iniciando sesión..." else stringResource(R.string.google_sign_in),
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
                supportingText = { Text(stringResource(R.string.profile_username_helper)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = extended.subtleBorder
                ),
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
                        scope.launch {
                            if (Firebase.auth.currentUser != null) {
                                FirestoreSyncManager.syncUserData(
                                    context = context,
                                    profileName = name,
                                    username = username,
                                    avatarPath = avatarPath,
                                    bannerPath = bannerPath,
                                    aboutForAi = aboutForAi
                                )
                            }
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
