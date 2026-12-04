package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.RelationshipStatsLogic
import com.example.ui.theme.NexoThemeTokens
import com.example.ui.viewmodel.ActiveCallState
import com.example.ui.viewmodel.CallIntegrationMode
import com.example.voice.VoiceBank
import com.example.voice.VoiceCallEngine
import kotlinx.coroutines.delay

@Composable
fun VoiceCallScreen(
    callState: ActiveCallState,
    onSendTurn: (String) -> Unit,
    onReportFeedback: (String) -> Unit,
    onClearFeedback: () -> Unit,
    onEndCall: () -> Unit,
    justCharacterEventEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extended = NexoThemeTokens.colors
    val isObsessive = RelationshipStatsLogic.isObsessiveLoveActive(
        profile = callState.profile,
        justCharacterEventEnabled = justCharacterEventEnabled
    )
    var isSpeakerMuted by remember { mutableStateOf(false) }
    var typedFallback by remember { mutableStateOf("") }
    var elapsedSeconds by remember(callState.startedAtMillis) { mutableLongStateOf(0L) }
    var lastSpokenId by remember(callState.startedAtMillis) { mutableLongStateOf(0L) }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    val micNeededMsg = stringResource(R.string.call_mic_permission_needed)

    val voiceEngine = remember {
        VoiceCallEngine(
            context = context,
            onSpeechResult = { recognized -> onSendTurn(recognized) },
            onSpeechError = { errMsg -> onReportFeedback(errMsg) }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            voiceEngine.release()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            onClearFeedback()
            voiceEngine.startListening()
        } else {
            onReportFeedback(micNeededMsg)
        }
    }

    val isTtsReady by voiceEngine.isTtsReady.collectAsStateWithLifecycle()
    val isSpeaking by voiceEngine.isSpeaking.collectAsStateWithLifecycle()
    val isListening by voiceEngine.isListening.collectAsStateWithLifecycle()
    val partialTranscript by voiceEngine.partialTranscript.collectAsStateWithLifecycle()

    LaunchedEffect(callState.startedAtMillis) {
        while (true) {
            elapsedSeconds = ((System.currentTimeMillis() - callState.startedAtMillis) / 1000L)
                .coerceAtLeast(0L)
            delay(1_000L)
        }
    }

    LaunchedEffect(callState.latestAiSpeechId, isTtsReady, isSpeakerMuted) {
        val text = callState.latestAiSpeechText
        if (!text.isNullOrBlank() &&
            isTtsReady &&
            callState.latestAiSpeechId != lastSpokenId
        ) {
            lastSpokenId = callState.latestAiSpeechId
            if (!isSpeakerMuted) {
                voiceEngine.speak(
                    text = text,
                    voiceMode = callState.profile.voiceMode,
                    voicePresetId = callState.profile.voicePresetId,
                    voicePrompt = callState.profile.voicePrompt,
                    muted = false
                )
            }
        }
    }

    BackHandler {
        voiceEngine.stopSpeaking()
        voiceEngine.stopListening()
        onEndCall()
    }

    val listState = rememberLazyListState()
    LaunchedEffect(callState.transcript.size) {
        if (callState.transcript.isNotEmpty()) {
            listState.animateScrollToItem(callState.transcript.lastIndex)
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "call_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "call_aura_scale"
    )
    val isPulseActive = callState.isConnecting || callState.isThinking || isSpeaking || isListening

    val statusText = when {
        callState.isConnecting -> stringResource(R.string.call_status_connecting)
        isListening -> stringResource(R.string.call_status_listening)
        callState.isThinking -> stringResource(R.string.call_status_thinking)
        isSpeaking -> stringResource(R.string.call_status_speaking)
        else -> stringResource(R.string.call_status_ready)
    }

    val formattedTimer = remember(elapsedSeconds) {
        val mins = elapsedSeconds / 60L
        val secs = elapsedSeconds % 60L
        "%02d:%02d".format(mins, secs)
    }

    val isIndependent = callState.mode == CallIntegrationMode.INDEPENDENT
    val voiceSummary = VoiceBank.getVoiceSummaryLabel(
        voiceMode = callState.profile.voiceMode,
        voicePresetId = callState.profile.voicePresetId,
        voicePrompt = callState.profile.voicePrompt
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        if (isObsessive) {
                            extended.obsessiveContainer.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        },
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("voice_call_screen")
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Top call status header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    modifier = Modifier.border(
                        width = 1.dp,
                        color = extended.subtleBorder,
                        shape = CircleShape
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = if (isIndependent) {
                                Icons.Rounded.PhoneInTalk
                            } else {
                                Icons.Rounded.Forum
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(
                                if (isIndependent) {
                                    R.string.call_mode_independent_badge
                                } else {
                                    R.string.call_mode_integrated_badge
                                }
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                ) {
                    Text(
                        text = formattedTimer,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Center Avatar + Voice Info + Live Status
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(144.dp)
                ) {
                    if (isPulseActive) {
                        Box(
                            modifier = Modifier
                                .size(134.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(
                                    (if (isObsessive) extended.obsessiveAccent else MaterialTheme.colorScheme.primary).copy(
                                        alpha = if (isListening) 0.24f else 0.16f
                                    )
                                )
                        )
                    }
                    PersonaAvatar(
                        profile = callState.profile,
                        size = 108.dp,
                        showOnlineDot = true,
                        isObsessive = isObsessive
                    )
                }

                if (isObsessive) {
                    Surface(
                        shape = CircleShape,
                        color = extended.obsessiveContainer,
                        border = BorderStroke(1.dp, extended.obsessiveAccent.copy(alpha = 0.55f)),
                        modifier = Modifier.testTag("call_obsessive_badge")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = extended.obsessiveAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = stringResource(R.string.call_obsessive_badge),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = extended.obsessiveOnContainer
                            )
                        }
                    }
                }

                Text(
                    text = callState.profile.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = if (isObsessive) extended.obsessiveAccent else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = voiceSummary,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (callState.isConnecting || callState.isThinking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = if (isObsessive) extended.obsessiveAccent else MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = when {
                            isObsessive && (isListening || isSpeaking) -> extended.obsessiveAccent
                            isListening || isSpeaking -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center
                    )
                }

                if (isObsessive) {
                    Text(
                        text = stringResource(R.string.call_obsessive_note),
                        style = MaterialTheme.typography.labelMedium,
                        color = extended.obsessiveAccent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("call_obsessive_note")
                    )
                }

                AnimatedVisibility(visible = isListening && partialTranscript.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = partialTranscript,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Live Transcript Area
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                items(callState.transcript, key = { it.id }) { entry ->
                    Row(
                        horizontalArrangement = if (entry.isUser) {
                            Arrangement.End
                        } else {
                            Arrangement.Start
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (entry.isUser) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                            },
                            modifier = Modifier.widthIn(max = 310.dp)
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = if (entry.isUser) "Tú" else callState.profile.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (entry.isUser) {
                                        Color.White.copy(alpha = 0.82f)
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                                Text(
                                    text = entry.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (entry.isUser) {
                                        Color.White
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Feedback banner (mic unavailable, permission note, network error)
            AnimatedVisibility(visible = !callState.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = callState.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onClearFeedback,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cancel),
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Fallback text composer for quiet environments or devices without STT
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(extended.searchPillBg)
                        .padding(horizontal = 16.dp, vertical = 11.dp)
                ) {
                    if (typedFallback.isEmpty()) {
                        Text(
                            text = stringResource(R.string.call_type_fallback_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = typedFallback,
                        onValueChange = { typedFallback = it },
                        maxLines = 3,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onBackground
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("call_fallback_input")
                    )
                }

                val canSendTyped = typedFallback.isNotBlank() && !callState.isThinking
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (canSendTyped) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                extended.searchPillBg
                            }
                        )
                        .clickable(enabled = canSendTyped) {
                            val toSend = typedFallback
                            typedFallback = ""
                            voiceEngine.stopSpeaking()
                            onSendTurn(toSend)
                        }
                        .testTag("call_fallback_send")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.send),
                        tint = if (canSendTyped) {
                            Color.White
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Primary Call Controls Row (Speaker, Mic, End Call)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp)
            ) {
                // Speaker Mute Toggle
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSpeakerMuted) {
                                    MaterialTheme.colorScheme.surfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                }
                            )
                            .clickable {
                                val nextMuted = !isSpeakerMuted
                                isSpeakerMuted = nextMuted
                                if (nextMuted) {
                                    voiceEngine.stopSpeaking()
                                }
                            }
                            .testTag("call_speaker_toggle")
                    ) {
                        Icon(
                            imageVector = if (isSpeakerMuted) {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            },
                            contentDescription = stringResource(
                                if (isSpeakerMuted) R.string.call_speaker_off else R.string.call_speaker_on
                            ),
                            tint = if (isSpeakerMuted) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = stringResource(
                            if (isSpeakerMuted) R.string.call_speaker_off else R.string.call_speaker_on
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Mic Push-to-Talk Toggle
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isListening -> MaterialTheme.colorScheme.primary
                                    callState.isThinking -> MaterialTheme.colorScheme.surfaceVariant
                                    else -> MaterialTheme.colorScheme.primaryContainer
                                }
                            )
                            .clickable(enabled = !callState.isThinking) {
                                onClearFeedback()
                                if (isListening) {
                                    voiceEngine.stopListening()
                                } else if (hasMicPermission) {
                                    voiceEngine.startListening()
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                            .testTag("call_mic_button")
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = stringResource(
                                if (isListening) R.string.call_mic_stop else R.string.call_mic_start
                            ),
                            tint = if (isListening) {
                                Color.White
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = stringResource(
                            if (isListening) R.string.call_mic_stop else R.string.call_mic_start
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Hang-up Button
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error)
                            .clickable {
                                voiceEngine.stopSpeaking()
                                voiceEngine.stopListening()
                                onEndCall()
                            }
                            .testTag("call_end_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CallEnd,
                            contentDescription = stringResource(R.string.call_end),
                            tint = MaterialTheme.colorScheme.onError,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.call_end),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
