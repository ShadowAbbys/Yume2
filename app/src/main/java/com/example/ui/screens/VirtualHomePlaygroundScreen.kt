package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AiProfileEntity
import com.example.data.local.RelationshipStatsLogic
import com.example.data.local.SpriteCharacterDna
import com.example.data.local.VirtualHomeCompanionEntity
import com.example.data.local.VirtualHomeJsonCodec
import com.example.data.local.VirtualSpriteStyle
import com.example.ui.components.PersonaAvatar
import com.example.ui.components.VirtualCharacterSprite
import com.example.ui.theme.NexoThemeTokens

@Composable
fun VirtualHomePlaygroundScreen(
    profile: AiProfileEntity,
    companion: VirtualHomeCompanionEntity,
    userSpritePath: String?,
    userName: String,
    userDnaJson: String,
    onBackClick: () -> Unit,
    onInteract: (actionKey: String, actionLabel: String) -> Unit,
    onMoveUser: (newX: Float, newY: Float) -> Unit,
    justCharacterEventEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    val snap = RelationshipStatsLogic.snapshotFromProfile(profile)
    val isObsessive = RelationshipStatsLogic.isObsessiveLoveActive(
        snapshot = snap,
        justCharacterEventEnabled = justCharacterEventEnabled
    )

    var userX by remember(companion.userPosX) { mutableStateOf(companion.userPosX) }
    var userY by remember(companion.userPosY) { mutableStateOf(companion.userPosY) }
    var aiX by remember(companion.aiPosX) { mutableStateOf(companion.aiPosX) }
    var aiY by remember(companion.aiPosY) { mutableStateOf(companion.aiPosY) }
    var facingLeft by remember { mutableStateOf(false) }
    var isWalking by remember { mutableStateOf(false) }

    var latestDialogue by remember { mutableStateOf<String?>(null) }
    var lastRewardToast by remember { mutableStateOf<String?>(null) }
    var showActionMenu by remember { mutableStateOf(false) }

    val userDna = remember(userDnaJson) {
        VirtualHomeJsonCodec.decodeDna(userDnaJson) ?: SpriteCharacterDna(summary = "Tú")
    }
    val aiDna = remember(companion.aiSpriteDnaJson) {
        VirtualHomeJsonCodec.decodeDna(companion.aiSpriteDnaJson) ?: SpriteCharacterDna(summary = profile.displayName())
    }
    val spriteStyle = VirtualSpriteStyle.fromId(companion.spriteStyleId)

    fun moveBy(dx: Float, dy: Float) {
        isWalking = true
        facingLeft = dx < 0f
        userX = (userX + dx).coerceIn(0.12f, 0.88f)
        userY = (userY + dy).coerceIn(0.40f, 0.85f)
        onMoveUser(userX, userY)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        if (isObsessive) {
                            extended.obsessiveContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        },
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    )
                )
            )
            .statusBarsPadding()
    ) {
        // Room Background Canvas (Wooden floor, cozy wall, window, rug, plants)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Wall top
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF2C3E50).copy(alpha = 0.28f), Color(0xFFBDC3C7).copy(alpha = 0.15f)),
                    startY = 0f,
                    endY = h * 0.52f
                ),
                size = Size(w, h * 0.52f)
            )

            // Window
            drawRect(
                color = Color(0xFF85C1E9).copy(alpha = 0.32f),
                topLeft = Offset(w * 0.32f, h * 0.08f),
                size = Size(w * 0.36f, h * 0.28f)
            )

            // Wooden Floor
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFFD4AC0D).copy(alpha = 0.22f), Color(0xFF873600).copy(alpha = 0.30f)),
                    startY = h * 0.52f,
                    endY = h
                ),
                topLeft = Offset(0f, h * 0.52f),
                size = Size(w, h * 0.48f)
            )

            // Cozy Rug in Center
            drawOval(
                color = Color(0xFFE67E22).copy(alpha = 0.25f),
                topLeft = Offset(w * 0.24f, h * 0.62f),
                size = Size(w * 0.52f, h * 0.22f)
            )
        }

        // Top HUD Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                        .testTag("virtual_home_back_button")
                ) {
                    Icon(imageVector = Icons.Rounded.ArrowBack, contentDescription = stringResource(R.string.cancel))
                }
                Column {
                    Text(
                        text = stringResource(R.string.virtual_home_room_title, profile.displayName()),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when {
                            isObsessive -> stringResource(R.string.virtual_home_obsessive_subtitle)
                            companion.hasBaby -> stringResource(R.string.virtual_home_room_with_baby, companion.babyName)
                            else -> stringResource(R.string.virtual_home_room_subtitle)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isObsessive) extended.obsessiveAccent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = if (isObsessive) extended.obsessiveContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isObsessive) extended.obsessiveAccent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                ),
                modifier = if (isObsessive) Modifier.testTag("virtual_home_obsessive_badge") else Modifier
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = if (isObsessive) extended.obsessiveAccent else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isObsessive) {
                            stringResource(R.string.virtual_home_obsessive_badge)
                        } else {
                            "${snap.relationshipProgress}%"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isObsessive) extended.obsessiveOnContainer else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Playground Stage (Sprites positioned via BoxWithConstraints percent offsets)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 70.dp, bottom = 140.dp)
        ) {
            val stageW = maxWidth
            val stageH = maxHeight

            // AI Sprite
            Box(
                modifier = Modifier
                    .offset(
                        x = stageW * aiX - 47.dp,
                        y = stageH * aiY - 94.dp
                    )
            ) {
                VirtualCharacterSprite(
                    spritePath = companion.aiSpritePath,
                    dna = aiDna,
                    style = spriteStyle,
                    isWalking = false,
                    facingLeft = false,
                    size = 94.dp
                )
            }

            // User Sprite
            Box(
                modifier = Modifier
                    .offset(
                        x = stageW * userX - 47.dp,
                        y = stageH * userY - 94.dp
                    )
            ) {
                VirtualCharacterSprite(
                    spritePath = userSpritePath,
                    dna = userDna,
                    style = spriteStyle,
                    isWalking = isWalking,
                    facingLeft = facingLeft,
                    size = 94.dp
                )
            }

            // Baby Sprite (if present)
            if (companion.hasBaby) {
                Box(
                    modifier = Modifier
                        .offset(
                            x = stageW * ((aiX + userX) / 2f) - 32.dp,
                            y = stageH * (((aiY + userY) / 2f) + 0.05f) - 64.dp
                        )
                ) {
                    val babyDna = remember(companion.babyDnaJson) {
                        VirtualHomeJsonCodec.decodeDna(companion.babyDnaJson) ?: SpriteCharacterDna(summary = "Bebé")
                    }
                    VirtualCharacterSprite(
                        spritePath = companion.babySpritePath,
                        dna = babyDna,
                        style = spriteStyle,
                        isWalking = false,
                        facingLeft = false,
                        isBaby = true,
                        size = 64.dp
                    )
                }
            }

            // AI Dialogue Bubble overlay
            AnimatedVisibility(
                visible = !latestDialogue.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 24.dp)
                    .offset(y = stageH * (aiY - 0.28f).coerceAtLeast(0.02f))
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier.clickable { latestDialogue = null }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        PersonaAvatar(profile = profile, size = 32.dp, showOnlineDot = false)
                        Text(
                            text = latestDialogue.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Reward Toast
            AnimatedVisibility(
                visible = !lastRewardToast.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 60.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shadowElevation = 4.dp
                ) {
                    Text(
                        text = lastRewardToast.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Bottom Control Panel & D-Pad / Interaction Action Bar
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
        ) {
            // Action Menu Modal / Row
            AnimatedVisibility(
                visible = showActionMenu,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.virtual_home_interact_title, profile.displayName()),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    showActionMenu = false
                                    onInteract("hug", "Abrazar tiernamente")
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                            ) {
                                Icon(imageVector = Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.virtual_home_action_hug), style = MaterialTheme.typography.labelMedium)
                            }
                            Button(
                                onClick = {
                                    showActionMenu = false
                                    onInteract("tea", "Compartir un té")
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                            ) {
                                Icon(imageVector = Icons.Rounded.Coffee, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.virtual_home_action_tea), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    showActionMenu = false
                                    onInteract("compliment", "Decir algo muy romántico")
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                            ) {
                                Icon(imageVector = Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.virtual_home_action_compliment), style = MaterialTheme.typography.labelMedium)
                            }
                            if (companion.hasBaby) {
                                Button(
                                    onClick = {
                                        showActionMenu = false
                                        onInteract("play_baby", "Jugar con el bebé")
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                ) {
                                    Icon(imageVector = Icons.Rounded.ChildCare, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.virtual_home_action_baby), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            // Movement D-Pad & Interact CTA Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Directional D-Pad
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, extended.subtleBorder)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(8.dp)
                    ) {
                        IconButton(onClick = { moveBy(0f, -0.06f) }, modifier = Modifier.size(36.dp)) {
                            Icon(imageVector = Icons.Rounded.KeyboardArrowUp, contentDescription = "Arriba")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            IconButton(onClick = { moveBy(-0.06f, 0f) }, modifier = Modifier.size(36.dp)) {
                                Icon(imageVector = Icons.Rounded.KeyboardArrowLeft, contentDescription = "Izquierda")
                            }
                            IconButton(onClick = { moveBy(0.06f, 0f) }, modifier = Modifier.size(36.dp)) {
                                Icon(imageVector = Icons.Rounded.KeyboardArrowRight, contentDescription = "Derecha")
                            }
                        }
                        IconButton(onClick = { moveBy(0f, 0.06f) }, modifier = Modifier.size(36.dp)) {
                            Icon(imageVector = Icons.Rounded.KeyboardArrowDown, contentDescription = "Abajo")
                        }
                    }
                }

                // Interact Button
                Button(
                    onClick = { showActionMenu = !showActionMenu },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .height(56.dp)
                        .testTag("virtual_home_interact_button")
                ) {
                    Icon(imageVector = Icons.Rounded.VolunteerActivism, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.virtual_home_interact_cta),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
