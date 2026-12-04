package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SportsTennis
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AiProfileEntity
import com.example.data.local.RelationshipStatsLogic
import com.example.data.repository.ChatRepository
import com.example.data.repository.DefaultAiProfiles
import com.example.ui.components.PersonaAvatar
import com.example.ui.minigames.BuscameMinigame
import com.example.ui.minigames.CakeMakerMinigame
import com.example.ui.minigames.ChessMinigame
import com.example.ui.minigames.PingPongMinigame
import com.example.ui.minigames.TetrisMinigame
import com.example.ui.theme.NexoThemeTokens
import kotlinx.coroutines.launch

enum class MinigameType {
    CHESS,
    PING_PONG,
    CAKE,
    BUSCAME,
    TETRIS
}

private object MinigameCardAccents {
    val ChessStart = Color(0xFF5C6BC0)
    val ChessEnd = Color(0xFF3949AB)
    val PingPongStart = Color(0xFF00897B)
    val PingPongEnd = Color(0xFF00695C)
    val CakeStart = Color(0xFFEC407A)
    val CakeEnd = Color(0xFFD81B60)
    val BuscameStart = Color(0xFFF59E0B)
    val BuscameEnd = Color(0xFFD97706)
    val TetrisStart = Color(0xFF0284C7)
    val TetrisEnd = Color(0xFF7C3AED)
}

@Composable
fun MinigamesScreen(
    aiProfiles: List<AiProfileEntity>,
    justCharacterEventEnabled: Boolean,
    showBackButton: Boolean = true,
    onBackClick: () -> Unit,
    onRecordMinigamePlayed: (personaId: String, onRewarded: (ChatRepository.MinigameRewardResult) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val availableProfiles = remember(aiProfiles) {
        aiProfiles.ifEmpty { DefaultAiProfiles.defaults }
    }
    var selectedPersonaId by rememberSaveable {
        mutableStateOf(availableProfiles.first().id)
    }
    LaunchedEffect(availableProfiles) {
        if (availableProfiles.none { it.id == selectedPersonaId }) {
            selectedPersonaId = availableProfiles.first().id
        }
    }

    val selectedProfile = remember(availableProfiles, selectedPersonaId) {
        availableProfiles.firstOrNull { it.id == selectedPersonaId } ?: availableProfiles.first()
    }
    val isSelectedObsessive = remember(selectedProfile, justCharacterEventEnabled) {
        RelationshipStatsLogic.isObsessiveLoveActive(
            profile = selectedProfile,
            justCharacterEventEnabled = justCharacterEventEnabled
        )
    }

    var activeGame by rememberSaveable { mutableStateOf<MinigameType?>(null) }
    var sessionAffectionEarned by rememberSaveable { mutableIntStateOf(0) }
    var lastRewardMessage by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = activeGame != null) {
        activeGame = null
    }

    val handleMatchCompleted: () -> Unit = {
        onRecordMinigamePlayed(selectedProfile.id) { result ->
            sessionAffectionEarned += 10
            val toastMsg = context.getString(
                R.string.minigames_reward_toast,
                result.personaName,
                result.newAffection
            )
            lastRewardMessage = toastMsg
            scope.launch {
                snackbarHostState.showSnackbar(toastMsg)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    if (showBackButton || activeGame != null) {
                        IconButton(
                            onClick = {
                                if (activeGame != null) {
                                    activeGame = null
                                } else {
                                    onBackClick()
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("minigames_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Icon(
                            imageVector = when (activeGame) {
                                MinigameType.CHESS -> Icons.Rounded.GridOn
                                MinigameType.PING_PONG -> Icons.Rounded.SportsTennis
                                MinigameType.CAKE -> Icons.Rounded.Cake
                                MinigameType.BUSCAME -> Icons.Rounded.LocalCafe
                                MinigameType.TETRIS -> Icons.Rounded.Extension
                                null -> Icons.Rounded.SportsEsports
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (activeGame) {
                                MinigameType.CHESS -> stringResource(R.string.minigame_chess_title)
                                MinigameType.PING_PONG -> stringResource(R.string.minigame_pingpong_title)
                                MinigameType.CAKE -> stringResource(R.string.minigame_cake_title)
                                MinigameType.BUSCAME -> stringResource(R.string.minigame_buscame_title)
                                MinigameType.TETRIS -> stringResource(R.string.minigame_tetris_title)
                                null -> stringResource(R.string.minigames_title)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (activeGame == null) {
                                stringResource(R.string.minigames_subtitle)
                            } else {
                                "${selectedProfile.displayName()} · ${stringResource(R.string.minigames_affection_counter, selectedProfile.affection)}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = if (isSelectedObsessive) extended.obsessiveContainer else MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = if (sessionAffectionEarned > 0) {
                                stringResource(R.string.minigames_session_earned, sessionAffectionEarned)
                            } else {
                                stringResource(R.string.minigames_reward_pill)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelectedObsessive) extended.obsessiveAccent else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(extended.subtleBorder.copy(alpha = 0.65f))
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .navigationBarsPadding()
        ) {
            AnimatedContent(
                targetState = activeGame,
                label = "minigame_stage_transition"
            ) { currentGame ->
                when (currentGame) {
                    null -> {
                        MinigamesHubContent(
                            profiles = availableProfiles,
                            selectedProfile = selectedProfile,
                            isSelectedObsessive = isSelectedObsessive,
                            justCharacterEventEnabled = justCharacterEventEnabled,
                            lastRewardMessage = lastRewardMessage,
                            onSelectPersona = { selectedPersonaId = it.id },
                            onLaunchGame = { game -> activeGame = game }
                        )
                    }
                    MinigameType.CHESS -> {
                        ChessMinigame(
                            opponentProfile = selectedProfile,
                            isObsessive = isSelectedObsessive,
                            onMatchCompleted = handleMatchCompleted
                        )
                    }
                    MinigameType.PING_PONG -> {
                        PingPongMinigame(
                            opponentProfile = selectedProfile,
                            isObsessive = isSelectedObsessive,
                            onMatchCompleted = handleMatchCompleted
                        )
                    }
                    MinigameType.CAKE -> {
                        CakeMakerMinigame(
                            opponentProfile = selectedProfile,
                            isObsessive = isSelectedObsessive,
                            onMatchCompleted = handleMatchCompleted
                        )
                    }
                    MinigameType.BUSCAME -> {
                        BuscameMinigame(
                            opponentProfile = selectedProfile,
                            isObsessive = isSelectedObsessive,
                            onMatchCompleted = handleMatchCompleted
                        )
                    }
                    MinigameType.TETRIS -> {
                        TetrisMinigame(
                            opponentProfile = selectedProfile,
                            isObsessive = isSelectedObsessive,
                            onMatchCompleted = handleMatchCompleted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MinigamesHubContent(
    profiles: List<AiProfileEntity>,
    selectedProfile: AiProfileEntity,
    isSelectedObsessive: Boolean,
    justCharacterEventEnabled: Boolean,
    lastRewardMessage: String?,
    onSelectPersona: (AiProfileEntity) -> Unit,
    onLaunchGame: (MinigameType) -> Unit
) {
    val extended = NexoThemeTokens.colors

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 16.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
        ) {
            AnimatedVisibility(
                visible = !lastRewardMessage.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                lastRewardMessage?.let { rewardText ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .testTag("minigames_last_reward_banner")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = rewardText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }

            // Section 1: Pick AI Companion
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.minigames_choose_ai_label),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.testTag("minigames_ai_selector_row")
                ) {
                    items(profiles, key = { it.id }) { profile ->
                        val isSelected = profile.id == selectedProfile.id
                        val isObsessive = RelationshipStatsLogic.isObsessiveLoveActive(
                            profile = profile,
                            justCharacterEventEnabled = justCharacterEventEnabled
                        )
                        val cardBg = when {
                            isSelected && isObsessive -> extended.obsessiveContainer
                            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        }
                        val cardBorder = when {
                            isSelected && isObsessive -> extended.obsessiveAccent
                            isSelected -> MaterialTheme.colorScheme.primary
                            else -> extended.subtleBorder
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cardBg,
                            border = BorderStroke(if (isSelected) 1.8.dp else 1.dp, cardBorder),
                            modifier = Modifier
                                .width(118.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onSelectPersona(profile) }
                                .testTag("minigames_pick_ai_${profile.id}")
                        ) {
                            Box {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 12.dp)
                                ) {
                                    PersonaAvatar(
                                        profile = profile,
                                        size = 52.dp,
                                        showOnlineDot = true,
                                        isObsessive = isObsessive
                                    )
                                    Text(
                                        text = profile.displayName(),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.minigames_affection_counter, profile.affection),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isObsessive) extended.obsessiveAccent else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = if (isObsessive) extended.obsessiveAccent else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (isSelectedObsessive) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = extended.obsessiveContainer.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, extended.obsessiveAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.minigames_obsessive_partner_note, selectedProfile.displayName()),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = extended.obsessiveOnContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Section 2: Pick Minigame
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 20.dp)
            ) {
                Text(
                    text = stringResource(R.string.minigames_choose_game_label),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                MinigameSelectionCard(
                    title = stringResource(R.string.minigame_chess_title),
                    description = stringResource(R.string.minigame_chess_card_desc),
                    icon = Icons.Rounded.GridOn,
                    gradientColors = listOf(MinigameCardAccents.ChessStart, MinigameCardAccents.ChessEnd),
                    tag = "minigame_card_chess",
                    onClick = { onLaunchGame(MinigameType.CHESS) }
                )

                MinigameSelectionCard(
                    title = stringResource(R.string.minigame_pingpong_title),
                    description = stringResource(R.string.minigame_pingpong_card_desc),
                    icon = Icons.Rounded.SportsTennis,
                    gradientColors = listOf(MinigameCardAccents.PingPongStart, MinigameCardAccents.PingPongEnd),
                    tag = "minigame_card_pingpong",
                    onClick = { onLaunchGame(MinigameType.PING_PONG) }
                )

                MinigameSelectionCard(
                    title = stringResource(R.string.minigame_cake_title),
                    description = stringResource(R.string.minigame_cake_card_desc),
                    icon = Icons.Rounded.Cake,
                    gradientColors = listOf(MinigameCardAccents.CakeStart, MinigameCardAccents.CakeEnd),
                    tag = "minigame_card_cake",
                    onClick = { onLaunchGame(MinigameType.CAKE) }
                )

                MinigameSelectionCard(
                    title = stringResource(R.string.minigame_buscame_title),
                    description = stringResource(R.string.minigame_buscame_card_desc),
                    icon = Icons.Rounded.LocalCafe,
                    gradientColors = listOf(MinigameCardAccents.BuscameStart, MinigameCardAccents.BuscameEnd),
                    tag = "minigame_card_buscame",
                    onClick = { onLaunchGame(MinigameType.BUSCAME) }
                )

                MinigameSelectionCard(
                    title = stringResource(R.string.minigame_tetris_title),
                    description = stringResource(R.string.minigame_tetris_card_desc),
                    icon = Icons.Rounded.Extension,
                    gradientColors = listOf(MinigameCardAccents.TetrisStart, MinigameCardAccents.TetrisEnd),
                    tag = "minigame_card_tetris",
                    onClick = { onLaunchGame(MinigameType.TETRIS) }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun MinigameSelectionCard(
    title: String,
    description: String,
    icon: ImageVector,
    gradientColors: List<Color>,
    tag: String,
    onClick: () -> Unit
) {
    val extended = NexoThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, extended.subtleBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(gradientColors))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(R.string.minigames_play_cta),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
