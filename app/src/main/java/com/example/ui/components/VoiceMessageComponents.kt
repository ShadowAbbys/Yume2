package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.NexoThemeTokens
import com.example.voice.RecordedVoiceNote
import com.example.voice.VoiceNotePlayer
import com.example.voice.VoiceNoteRecorder
import com.example.voice.formatVoiceDuration
import com.example.voice.parseVoiceWaveform
import java.io.File
import kotlin.math.max

@Composable
fun VoiceMessageBubbleContent(
    messageKey: String,
    audioPath: String?,
    audioDurationMs: Long,
    audioWaveform: String,
    isOutgoing: Boolean,
    textColor: Color,
    voicePlayer: VoiceNotePlayer,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val playingKey by voicePlayer.playingKey.collectAsState()
    val isPlaying by voicePlayer.isPlaying.collectAsState()
    val currentPositionMs by voicePlayer.currentPositionMs.collectAsState()
    val playerDurationMs by voicePlayer.durationMs.collectAsState()
    val playbackSpeed by voicePlayer.playbackSpeed.collectAsState()

    val audioExists = remember(audioPath) {
        !audioPath.isNullOrBlank() && File(audioPath).let { it.exists() && it.length() > 0L }
    }
    val missingAudioText = stringResource(R.string.voice_file_missing)

    val isActive = playingKey == messageKey
    val isThisPlaying = isActive && isPlaying
    val effectiveDurationMs = if (isActive && playerDurationMs > 0L) {
        playerDurationMs
    } else {
        audioDurationMs
    }
    val progress = if (isActive && effectiveDurationMs > 0L) {
        (currentPositionMs.toFloat() / effectiveDurationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val bars = remember(audioWaveform) { parseVoiceWaveform(audioWaveform, barCount = 26) }
    val activeBarColor = if (isOutgoing) textColor else MaterialTheme.colorScheme.primary
    val inactiveBarColor = textColor.copy(alpha = 0.30f)
    val playBgColor = if (isOutgoing) {
        textColor.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.primary
    }
    val playIconTint = if (isOutgoing) textColor else MaterialTheme.colorScheme.onPrimary

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .widthIn(min = 205.dp, max = 272.dp)
            .testTag("voice_bubble_$messageKey")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .clip(CircleShape)
                .clickable {
                    if (!audioExists || audioPath.isNullOrBlank()) {
                        onError(missingAudioText)
                    } else {
                        voicePlayer.togglePlay(
                            key = messageKey,
                            filePath = audioPath,
                            fallbackDurationMs = audioDurationMs,
                            onError = onError
                        )
                    }
                }
                .testTag("voice_play_button_$messageKey")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (audioExists) playBgColor else textColor.copy(alpha = 0.14f)
                    )
            ) {
                Icon(
                    imageVector = when {
                        !audioExists -> Icons.Rounded.MicOff
                        isThisPlaying -> Icons.Rounded.Pause
                        else -> Icons.Rounded.PlayArrow
                    },
                    contentDescription = stringResource(
                        if (isThisPlaying) R.string.voice_pause_desc else R.string.voice_play_desc
                    ),
                    tint = if (audioExists) playIconTint else textColor.copy(alpha = 0.55f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (!audioExists) {
                Text(
                    text = missingAudioText,
                    style = MaterialTheme.typography.labelMedium,
                    color = textColor.copy(alpha = 0.8f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                var waveformWidthPx = remember { 1f }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .onSizeChanged { waveformWidthPx = max(1, it.width).toFloat() }
                        .pointerInput(messageKey, isActive) {
                            detectTapGestures { offset ->
                                if (isActive) {
                                    voicePlayer.seekToFraction(
                                        key = messageKey,
                                        fraction = (offset.x / waveformWidthPx).coerceIn(0f, 1f)
                                    )
                                } else if (!audioPath.isNullOrBlank()) {
                                    voicePlayer.togglePlay(
                                        key = messageKey,
                                        filePath = audioPath,
                                        fallbackDurationMs = audioDurationMs,
                                        onError = onError
                                    )
                                }
                            }
                        }
                        .pointerInput(messageKey, isActive) {
                            detectHorizontalDragGestures { change, _ ->
                                if (isActive) {
                                    change.consume()
                                    voicePlayer.seekToFraction(
                                        key = messageKey,
                                        fraction = (change.position.x / waveformWidthPx).coerceIn(0f, 1f)
                                    )
                                }
                            }
                        }
                        .testTag("voice_waveform_$messageKey")
                ) {
                    bars.forEachIndexed { idx, amplitude ->
                        val barProgress = (idx + 0.5f) / bars.size.toFloat()
                        val isFilled = isActive && barProgress <= progress
                        val barHeightFraction = amplitude.coerceIn(0.18f, 1f)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(barHeightFraction)
                                .clip(RoundedCornerShape(50))
                                .background(if (isFilled) activeBarColor else inactiveBarColor)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                val timeLabel = if (isActive && (isThisPlaying || currentPositionMs > 0L)) {
                    "${formatVoiceDuration(currentPositionMs)} / ${formatVoiceDuration(effectiveDurationMs)}"
                } else {
                    formatVoiceDuration(effectiveDurationMs)
                }
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = textColor.copy(alpha = 0.85f),
                    maxLines = 1
                )

                val speedLabel = when (playbackSpeed) {
                    1.5f -> "1.5x"
                    2.0f -> "2x"
                    else -> "1x"
                }
                Surface(
                    shape = CircleShape,
                    color = textColor.copy(alpha = if (isActive) 0.20f else 0.12f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { voicePlayer.cycleSpeed() }
                        .testTag("voice_speed_button_$messageKey")
                ) {
                    Text(
                        text = speedLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = textColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun VoiceRecordingComposerBar(
    elapsedMs: Long,
    amplitudes: List<Int>,
    onCancel: () -> Unit,
    onStopToPreview: () -> Unit,
    onSendImmediately: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    val infiniteTransition = rememberInfiniteTransition(label = "voice_recording_dot")
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 560, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rec_dot_alpha"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("voice_recording_bar")
    ) {
        IconButton(
            onClick = onCancel,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f))
                .testTag("cancel_voice_recording_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = stringResource(R.string.voice_cancel_recording),
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(22.dp)
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(extended.searchPillBg)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.32f),
                    shape = RoundedCornerShape(24.dp)
                )
                .padding(horizontal = 14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .alpha(dotAlpha)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error)
            )
            Text(
                text = formatVoiceDuration(elapsedMs),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
            Text(
                text = "/ ${formatVoiceDuration(VoiceNoteRecorder.MAX_DURATION_MS)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )

            Spacer(modifier = Modifier.width(2.dp))

            val displayedSamples = remember(amplitudes) {
                val targetCount = 18
                val tail = amplitudes.takeLast(targetCount)
                if (tail.size < targetCount) {
                    List(targetCount - tail.size) { 12 } + tail
                } else {
                    tail
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(24.dp)
            ) {
                displayedSamples.forEach { amp ->
                    val fraction = (amp / 100f).coerceIn(0.15f, 1f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(fraction)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }

        IconButton(
            onClick = onStopToPreview,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(extended.searchPillBg)
                .testTag("stop_voice_recording_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Stop,
                contentDescription = stringResource(R.string.voice_stop_preview),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            extended.bubbleOutgoingStart,
                            extended.bubbleOutgoingEnd
                        )
                    )
                )
                .clickable(onClick = onSendImmediately)
                .testTag("send_voice_recording_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Send,
                contentDescription = stringResource(R.string.voice_send_desc),
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun PendingVoicePreviewBar(
    voiceNote: RecordedVoiceNote,
    voicePlayer: VoiceNotePlayer,
    onDiscard: () -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(extended.searchPillBg)
            .padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
            .testTag("pending_voice_preview_bar")
    ) {
        VoiceMessageBubbleContent(
            messageKey = "pending_preview_${voiceNote.filePath}",
            audioPath = voiceNote.filePath,
            audioDurationMs = voiceNote.durationMs,
            audioWaveform = voiceNote.waveformCsv,
            isOutgoing = false,
            textColor = MaterialTheme.colorScheme.onBackground,
            voicePlayer = voicePlayer,
            onError = onError,
            modifier = Modifier.weight(1f)
        )

        IconButton(
            onClick = onDiscard,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("remove_pending_voice_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.voice_discard_preview),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
