package com.example.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import com.example.data.local.AvatarStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class RecordedVoiceNote(
    val filePath: String,
    val durationMs: Long,
    val waveformCsv: String
)

fun formatVoiceDuration(durationMs: Long): String {
    val totalSeconds = max(0L, durationMs / 1000L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}

fun parseVoiceWaveform(csv: String, barCount: Int = 28): List<Float> {
    val parsed = csv.split(',')
        .mapNotNull { it.trim().toIntOrNull() }
        .map { (it.coerceIn(8, 100)) / 100f }
    if (parsed.isEmpty()) {
        return List(barCount) { idx ->
            when (idx % 6) {
                0 -> 0.25f
                1 -> 0.55f
                2 -> 0.80f
                3 -> 0.45f
                4 -> 0.68f
                else -> 0.32f
            }
        }
    }
    if (parsed.size == barCount) return parsed
    return List(barCount) { targetIdx ->
        val srcIndex = ((targetIdx.toFloat() / barCount) * parsed.size)
            .toInt()
            .coerceIn(0, parsed.lastIndex)
        parsed[srcIndex]
    }
}

class VoiceNoteRecorder(
    context: Context,
    private val onMaxDurationReached: (RecordedVoiceNote) -> Unit = {},
    private val onError: (String) -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMillis: Long = 0L
    private var meterJob: Job? = null

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

    private val _amplitudes = MutableStateFlow<List<Int>>(emptyList())
    val amplitudes: StateFlow<List<Int>> = _amplitudes.asStateFlow()

    private val rawSamples = mutableListOf<Int>()

    companion object {
        const val MAX_DURATION_MS = 90_000L
        const val MIN_DURATION_MS = 450L
    }

    fun startRecording(): Boolean {
        if (_isRecording.value) return true
        val targetFile = AvatarStorage.createChatAudioFile(appContext)
        return try {
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioChannels(1)
            mr.setAudioSamplingRate(24000)
            mr.setAudioEncodingBitRate(32000)
            mr.setMaxDuration(MAX_DURATION_MS.toInt())
            mr.setOutputFile(targetFile.absolutePath)
            mr.setOnInfoListener { _, what, _ ->
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                    val finished = stopRecordingInternal()
                    if (finished != null) {
                        onMaxDurationReached(finished)
                    }
                }
            }
            mr.prepare()
            mr.start()

            recorder = mr
            outputFile = targetFile
            startedAtMillis = System.currentTimeMillis()
            rawSamples.clear()
            _elapsedMs.value = 0L
            _amplitudes.value = emptyList()
            _isRecording.value = true

            startMeterLoop()
            true
        } catch (e: Exception) {
            runCatching { targetFile.delete() }
            runCatching { recorder?.release() }
            recorder = null
            outputFile = null
            _isRecording.value = false
            onError(e.localizedMessage ?: "No se pudo iniciar la grabación de audio.")
            false
        }
    }

    private fun startMeterLoop() {
        meterJob?.cancel()
        meterJob = scope.launch {
            while (isActive && _isRecording.value) {
                val now = System.currentTimeMillis()
                val elapsed = (now - startedAtMillis).coerceAtLeast(0L)
                _elapsedMs.value = elapsed
                val ampRaw = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                val normalized = (sqrt((ampRaw / 32767f).coerceIn(0f, 1f)) * 92f + 8f)
                    .roundToInt()
                    .coerceIn(8, 100)
                rawSamples.add(normalized)
                _amplitudes.value = rawSamples.takeLast(36)
                delay(80L)
            }
        }
    }

    fun stopRecording(): RecordedVoiceNote? {
        return stopRecordingInternal()
    }

    private fun stopRecordingInternal(): RecordedVoiceNote? {
        if (!_isRecording.value) return null
        meterJob?.cancel()
        meterJob = null

        val duration = (System.currentTimeMillis() - startedAtMillis).coerceAtLeast(0L)
        val file = outputFile
        val activeRecorder = recorder
        recorder = null
        outputFile = null
        _isRecording.value = false

        val stoppedOk = runCatching {
            activeRecorder?.stop()
        }.isSuccess
        runCatching { activeRecorder?.release() }

        val samplesCopy = rawSamples.toList()
        rawSamples.clear()
        _elapsedMs.value = 0L
        _amplitudes.value = emptyList()

        if (!stoppedOk || file == null || !file.exists() || file.length() <= 0L || duration < MIN_DURATION_MS) {
            runCatching { file?.delete() }
            return null
        }

        val compressed = compressWaveform(samplesCopy, targetBars = 28)
        return RecordedVoiceNote(
            filePath = file.absolutePath,
            durationMs = duration,
            waveformCsv = compressed.joinToString(",")
        )
    }

    fun cancelRecording() {
        meterJob?.cancel()
        meterJob = null
        val file = outputFile
        val activeRecorder = recorder
        recorder = null
        outputFile = null
        _isRecording.value = false
        rawSamples.clear()
        _elapsedMs.value = 0L
        _amplitudes.value = emptyList()

        runCatching { activeRecorder?.stop() }
        runCatching { activeRecorder?.release() }
        runCatching { file?.delete() }
    }

    fun release() {
        cancelRecording()
        scope.cancel()
    }

    private fun compressWaveform(samples: List<Int>, targetBars: Int): List<Int> {
        if (samples.isEmpty()) return List(targetBars) { 28 }
        if (samples.size <= targetBars) {
            return List(targetBars) { idx ->
                val srcIdx = ((idx.toFloat() / targetBars) * samples.size)
                    .toInt()
                    .coerceIn(0, samples.lastIndex)
                samples[srcIdx].coerceIn(8, 100)
            }
        }
        val bucketSize = samples.size.toFloat() / targetBars
        return List(targetBars) { barIdx ->
            val start = (barIdx * bucketSize).toInt().coerceIn(0, samples.lastIndex)
            val end = (((barIdx + 1) * bucketSize).toInt()).coerceIn(start + 1, samples.size)
            var sum = 0
            for (i in start until end) {
                sum += samples[i]
            }
            (sum / max(1, end - start)).coerceIn(8, 100)
        }
    }
}

class VoiceNotePlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var activeFilePath: String? = null

    private val _playingKey = MutableStateFlow<String?>(null)
    val playingKey: StateFlow<String?> = _playingKey.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPositionMs = MutableStateFlow(0L)
    val currentPositionMs: StateFlow<Long> = _currentPositionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    fun togglePlay(
        key: String,
        filePath: String,
        fallbackDurationMs: Long = 0L,
        onError: (String) -> Unit = {}
    ) {
        val file = File(filePath)
        if (!file.exists() || file.length() <= 0L) {
            onError("No se encontró el archivo de audio en este dispositivo.")
            return
        }

        if (_playingKey.value == key && mediaPlayer != null) {
            val mp = mediaPlayer!!
            if (_isPlaying.value) {
                runCatching { mp.pause() }
                _isPlaying.value = false
                progressJob?.cancel()
            } else {
                applyPlaybackSpeed(mp, _playbackSpeed.value)
                runCatching { mp.start() }
                _isPlaying.value = true
                startProgressLoop()
            }
            return
        }

        stopInternal(clearKey = false)
        _playingKey.value = key
        activeFilePath = filePath
        _currentPositionMs.value = 0L
        _durationMs.value = fallbackDurationMs

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(filePath)
                setOnCompletionListener {
                    progressJob?.cancel()
                    _isPlaying.value = false
                    _currentPositionMs.value = 0L
                    _playingKey.value = null
                    runCatching { it.seekTo(0) }
                }
                setOnErrorListener { _, _, _ ->
                    stopInternal(clearKey = true)
                    onError("No se pudo reproducir la nota de voz.")
                    true
                }
                prepare()
            }
            val realDuration = runCatching { mp.duration.toLong() }.getOrDefault(0L)
            if (realDuration > 0L) {
                _durationMs.value = realDuration
            }
            applyPlaybackSpeed(mp, _playbackSpeed.value)
            mp.start()
            mediaPlayer = mp
            _isPlaying.value = true
            startProgressLoop()
        } catch (e: Exception) {
            stopInternal(clearKey = true)
            onError(e.localizedMessage ?: "No se pudo reproducir el audio.")
        }
    }

    fun seekToFraction(key: String, fraction: Float) {
        if (_playingKey.value != key) return
        val mp = mediaPlayer ?: return
        val total = _durationMs.value.takeIf { it > 0L }
            ?: runCatching { mp.duration.toLong() }.getOrDefault(0L)
        if (total <= 0L) return
        val targetMs = (total * fraction.coerceIn(0f, 1f)).toInt()
        runCatching {
            mp.seekTo(targetMs)
            _currentPositionMs.value = targetMs.toLong()
        }
    }

    fun cycleSpeed() {
        val next = when (_playbackSpeed.value) {
            1.0f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
        _playbackSpeed.value = next
        val mp = mediaPlayer
        if (mp != null && _isPlaying.value) {
            applyPlaybackSpeed(mp, next)
        }
    }

    private fun applyPlaybackSpeed(mp: MediaPlayer, speed: Float) {
        runCatching {
            val params = mp.playbackParams
            params.speed = speed
            mp.playbackParams = params
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive && _isPlaying.value) {
                val mp = mediaPlayer ?: break
                val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(_currentPositionMs.value)
                _currentPositionMs.value = pos
                delay(70L)
            }
        }
    }

    fun stop() {
        stopInternal(clearKey = true)
    }

    private fun stopInternal(clearKey: Boolean) {
        progressJob?.cancel()
        progressJob = null
        val mp = mediaPlayer
        mediaPlayer = null
        runCatching {
            if (mp?.isPlaying == true) {
                mp.stop()
            }
        }
        runCatching { mp?.release() }
        _isPlaying.value = false
        _currentPositionMs.value = 0L
        if (clearKey) {
            _playingKey.value = null
            activeFilePath = null
        }
    }

    fun release() {
        stopInternal(clearKey = true)
        scope.cancel()
    }
}
