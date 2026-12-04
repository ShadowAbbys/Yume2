package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AiProfileEntity
import com.example.data.local.AvatarPreset
import com.example.ui.theme.NexoThemeTokens
import java.io.File

@Composable
fun PersonaAvatar(
    profile: AiProfileEntity?,
    fallbackPersonaId: String = "nexo",
    size: Dp = 48.dp,
    showOnlineDot: Boolean = true,
    isObsessive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val avatarType = profile?.avatarType ?: defaultAvatarTypeForId(fallbackPersonaId)
    val avatarPath = profile?.avatarPath
    PersonaAvatar(
        avatarType = avatarType,
        avatarPath = avatarPath,
        size = size,
        showOnlineDot = showOnlineDot,
        isObsessive = isObsessive,
        modifier = modifier
    )
}

@Composable
fun PersonaAvatar(
    avatarType: String,
    avatarPath: String? = null,
    size: Dp = 48.dp,
    showOnlineDot: Boolean = true,
    isObsessive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    val surfaceColor = MaterialTheme.colorScheme.background
    val resolvedModel = remember(avatarPath) {
        resolveComposeImageModel(avatarPath)
    }

    Box(modifier = modifier.size(size)) {
        if (resolvedModel != null) {
            AsyncImage(
                model = resolvedModel,
                contentDescription = stringResource(R.string.ai_avatar_desc),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            when (avatarType) {
                AvatarPreset.ORB -> {
                    Image(
                        painter = painterResource(id = R.drawable.img_ai_avatar_yume_1795613860036),
                        contentDescription = stringResource(R.string.ai_avatar_desc),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
                AvatarPreset.DEV -> {
                    GradientIconAvatar(
                        colors = listOf(Color(0xFF111827), Color(0xFF334155)),
                        icon = Icons.Rounded.Code,
                        iconSize = size * 0.52f
                    )
                }
                AvatarPreset.PLUMA -> {
                    GradientIconAvatar(
                        colors = listOf(Color(0xFFF48FB1), Color(0xFFEC4899)),
                        icon = Icons.Rounded.EditNote,
                        iconSize = size * 0.54f
                    )
                }
                AvatarPreset.MENTORA -> {
                    GradientIconAvatar(
                        colors = listOf(Color(0xFFE86F9A), Color(0xFFA855F7)),
                        icon = Icons.Rounded.School,
                        iconSize = size * 0.5f
                    )
                }
                AvatarPreset.AURORA -> {
                    GradientIconAvatar(
                        colors = listOf(Color(0xFF6366F1), Color(0xFFEC4899)),
                        icon = Icons.Rounded.AutoAwesome,
                        iconSize = size * 0.5f
                    )
                }
                AvatarPreset.CORAL -> {
                    GradientIconAvatar(
                        colors = listOf(Color(0xFFF97316), Color(0xFFEF4444)),
                        icon = Icons.Rounded.Bolt,
                        iconSize = size * 0.52f
                    )
                }
                AvatarPreset.EMERALD -> {
                    GradientIconAvatar(
                        colors = listOf(Color(0xFF10B981), Color(0xFF059669)),
                        icon = Icons.Rounded.Psychology,
                        iconSize = size * 0.52f
                    )
                }
                else -> {
                    Image(
                        painter = painterResource(id = R.drawable.img_ai_avatar_yume_1795613860036),
                        contentDescription = stringResource(R.string.ai_avatar_desc),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }
        }

        if (isObsessive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = if (size >= 50.dp) 2.5.dp else 1.8.dp,
                        color = extended.obsessiveAccent,
                        shape = CircleShape
                    )
            )
            if (size >= 26.dp) {
                val heartBadgeSize = (size * 0.34f).coerceIn(13.dp, 20.dp)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-2).dp)
                        .size(heartBadgeSize)
                        .clip(CircleShape)
                        .background(extended.obsessiveAccent)
                        .border(width = 1.5.dp, color = surfaceColor, shape = CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(heartBadgeSize * 0.6f)
                    )
                }
            }
        }

        if (showOnlineDot) {
            val dotSize = (size * 0.27f).coerceIn(9.dp, 14.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 1.dp, y = 1.dp)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(if (isObsessive) extended.obsessiveAccent else extended.onlineDot)
                    .border(width = 2.dp, color = surfaceColor, shape = CircleShape)
            )
        }
    }
}

fun defaultAvatarTypeForId(personaId: String): String = when (personaId) {
    "dev" -> AvatarPreset.DEV
    "pluma" -> AvatarPreset.PLUMA
    "mentora" -> AvatarPreset.MENTORA
    else -> AvatarPreset.ORB
}

@Composable
private fun GradientIconAvatar(
    colors: List<Color>,
    icon: ImageVector,
    iconSize: Dp
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .background(Brush.linearGradient(colors))
    ) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(R.string.ai_avatar_desc),
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun GroupAvatar(
    participants: List<AiProfileEntity>,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    if (participants.size <= 1) {
        PersonaAvatar(
            profile = participants.firstOrNull(),
            size = size,
            showOnlineDot = false,
            modifier = modifier
        )
        return
    }
    val surfaceColor = MaterialTheme.colorScheme.background
    val subSize = size * 0.66f
    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(subSize)
                .clip(CircleShape)
                .border(1.5.dp, surfaceColor, CircleShape)
        ) {
            PersonaAvatar(
                profile = participants[1],
                size = subSize,
                showOnlineDot = false
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .size(subSize)
                .clip(CircleShape)
                .border(2.dp, surfaceColor, CircleShape)
        ) {
            PersonaAvatar(
                profile = participants[0],
                size = subSize,
                showOnlineDot = false
            )
        }
    }
}

fun resolveComposeImageModel(source: String?): Any? {
    val clean = source?.trim()?.takeIf { it.isNotBlank() } ?: return null
    if (clean.startsWith("data:image", ignoreCase = true)) {
        val commaIndex = clean.indexOf(',')
        if (commaIndex in 0 until clean.lastIndex) {
            val payload = clean.substring(commaIndex + 1)
            val bytes = runCatching {
                android.util.Base64.decode(payload, android.util.Base64.DEFAULT)
            }.getOrNull()
            if (bytes != null && bytes.isNotEmpty()) return bytes
        }
        return null
    }
    if (clean.startsWith("http://", ignoreCase = true) ||
        clean.startsWith("https://", ignoreCase = true) ||
        clean.startsWith("content://", ignoreCase = true) ||
        clean.startsWith("file://", ignoreCase = true)
    ) {
        return clean
    }
    return File(clean).takeIf { it.exists() }
}

@Composable
fun UserAvatar(
    avatarPath: String?,
    userName: String,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier,
    photoUrl: String? = null
) {
    val imageModel = remember(avatarPath, photoUrl) {
        resolveComposeImageModel(avatarPath) ?: resolveComposeImageModel(photoUrl)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.secondary
                    )
                )
            )
    ) {
        if (imageModel != null) {
            AsyncImage(
                model = imageModel,
                contentDescription = stringResource(R.string.profile_avatar_desc),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else if (userName.isNotBlank()) {
            androidx.compose.material3.Text(
                text = userName.trim().first().uppercaseChar().toString(),
                style = if (size <= 32.dp) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleLarge,
                color = Color.White
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = stringResource(R.string.profile_avatar_desc),
                tint = Color.White,
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}
