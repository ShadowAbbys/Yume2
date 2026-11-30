package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.local.AiProfileEntity
import com.example.data.local.VoiceConfigMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class VoiceCallEngine(
    context: Context,
    private val onSpeechResult: (String) -> Unit = {},
    private val onSpeechError: (String) -> Unit = {},
    private val onTtsError: (String) -> Unit = {}
) {
    private data class PendingSpeakRequest(
        val text: String,
        val voiceMode: String,
        val voicePresetId: String,
        val voicePrompt: String,
        val speakKey: String?
    )

    private data class ActiveSpeakAttempt(
        val utteranceId: String,
        val cleanText: String,
        val pitch: Float,
        val speechRate: Float,
        val speakKey: String?,
        val usedCustomDeviceVoice: Boolean,
        val hasRetriedFallback: Boolean
    )

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var ttsInitFailed = false
    private var defaultEngineVoice: Voice? = null
    private var activeAttempt: ActiveSpeakAttempt? = null
    private var pendingSpeakRequest: PendingSpeakRequest? = null

    private val _isTtsReady = MutableStateFlow(false)
    val isTtsReady: StateFlow<Boolean> = _isTtsReady.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _speakingKey = MutableStateFlow<String?>(null)
    val speakingKey: StateFlow<String?> = _speakingKey.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<DeviceVoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<DeviceVoiceOption>> = _availableVoices.asStateFlow()

    private var rawVoicesMap: Map<String, Voice> = emptyMap()

    init {
        initTextToSpeech()
    }

    private fun initTextToSpeech() {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsInitFailed = false
                val engine = tts ?: return@TextToSpeech
                val spanishLocale = Locale.forLanguageTag("es-ES")
                val langRes = engine.setLanguage(spanishLocale)
                if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.getDefault())
                }
                defaultEngineVoice = runCatching { engine.defaultVoice }.getOrNull()

                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        val current = activeAttempt
                        if (current != null && (utteranceId == null || utteranceId == current.utteranceId)) {
                            _isSpeaking.value = true
                            _speakingKey.value = current.speakKey
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        val current = activeAttempt
                        if (current != null && (utteranceId == null || utteranceId == current.utteranceId)) {
                            activeAttempt = null
                            _isSpeaking.value = false
                            _speakingKey.value = null
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        handleUtteranceError(utteranceId)
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        handleUtteranceError(utteranceId)
                    }
                })

                loadDeviceVoices(engine)
                _isTtsReady.value = true

                pendingSpeakRequest?.let { pending ->
                    pendingSpeakRequest = null
                    mainHandler.post {
                        speak(
                            text = pending.text,
                            voiceMode = pending.voiceMode,
                            voicePresetId = pending.voicePresetId,
                            voicePrompt = pending.voicePrompt,
                            muted = false,
                            speakKey = pending.speakKey
                        )
                    }
                }
            } else {
                ttsInitFailed = true
                _isTtsReady.value = false
                if (pendingSpeakRequest != null) {
                    pendingSpeakRequest = null
                    _speakingKey.value = null
                    _isSpeaking.value = false
                    mainHandler.post {
                        onTtsError("No se pudo inicializar el motor de voz en este dispositivo")
                    }
                }
            }
        }
    }

    private fun handleUtteranceError(utteranceId: String?) {
        val current = activeAttempt ?: return
        if (utteranceId != null && utteranceId != current.utteranceId) return

        if (current.usedCustomDeviceVoice && !current.hasRetriedFallback) {
            mainHandler.post {
                val engine = tts ?: run {
                    activeAttempt = null
                    _isSpeaking.value = false
                    _speakingKey.value = null
                    onTtsError("No se pudo reproducir la voz de la IA")
                    return@post
                }
                applyFallbackDefaultVoice(engine)
                engine.setPitch(current.pitch)
                engine.setSpeechRate(current.speechRate)
                val retryId = UUID.randomUUID().toString()
                activeAttempt = current.copy(
                    utteranceId = retryId,
                    usedCustomDeviceVoice = false,
                    hasRetriedFallback = true
                )
                _speakingKey.value = current.speakKey
                _isSpeaking.value = true
                val res = engine.speak(current.cleanText, TextToSpeech.QUEUE_FLUSH, Bundle(), retryId)
                if (res == TextToSpeech.ERROR) {
                    activeAttempt = null
                    _isSpeaking.value = false
                    _speakingKey.value = null
                    onTtsError("No se pudo reproducir la voz de la IA")
                }
            }
            return
        }

        activeAttempt = null
        _isSpeaking.value = false
        _speakingKey.value = null
        mainHandler.post {
            onTtsError("No se pudo reproducir la voz de la IA")
        }
    }

    private fun applyFallbackDefaultVoice(engine: TextToSpeech) {
        val safeDefault = defaultEngineVoice?.takeIf {
            !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
        }
        val fallbackLocal = rawVoicesMap.values.firstOrNull { !it.isNetworkConnectionRequired }
        val chosen = safeDefault ?: fallbackLocal
        if (chosen != null) {
            val res = runCatching { engine.setVoice(chosen) }.getOrDefault(TextToSpeech.ERROR)
            if (res == TextToSpeech.SUCCESS) return
        }
        val spanishLocale = Locale.forLanguageTag("es-ES")
        val langRes = engine.setLanguage(spanishLocale)
        if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.getDefault())
        }
    }

    private fun loadDeviceVoices(engine: TextToSpeech) {
        val allVoices = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        if (allVoices.isEmpty()) {
            _availableVoices.value = emptyList()
            return
        }

        val installedVoices = allVoices.filter { voice ->
            !voice.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
        }.ifEmpty { allVoices }

        val spanishVoices = installedVoices.filter {
            it.locale.language.equals("es", ignoreCase = true) && !it.isNetworkConnectionRequired
        }.ifEmpty {
            installedVoices.filter { it.locale.language.equals("es", ignoreCase = true) }
        }.ifEmpty {
            installedVoices.filter { !it.isNetworkConnectionRequired }
        }.ifEmpty {
            installedVoices
        }
            .distinctBy { it.name }
            .sortedWith(
                compareBy<Voice> { it.isNetworkConnectionRequired }
                    .thenBy { it.latency }
                    .thenBy { it.name }
            )
            .take(10)

        rawVoicesMap = spanishVoices.associateBy { it.name }
        _availableVoices.value = spanishVoices.mapIndexed { idx, voice ->
            val region = voice.locale.country.takeIf { it.isNotBlank() } ?: voice.locale.language.uppercase()
            val genderHint = VoiceBank.inferPreferMaleFromVoice(voice)
            val genderLabel = when (genderHint) {
                true -> "Masculina"
                false -> "Femenina"
                null -> "Neutral"
            }
            DeviceVoiceOption(
                voiceName = voice.name,
                displayLabel = "Voz ${idx + 1} ($region • $genderLabel)",
                localeTag = voice.locale.toLanguageTag(),
                preferMale = genderHint
            )
        }
    }

    fun speak(
        text: String,
        voiceMode: String,
        voicePresetId: String,
        voicePrompt: String,
        muted: Boolean = false,
        speakKey: String? = null
    ) {
        val cleanText = VoiceBank.sanitizeForSpeech(text)
        if (muted || cleanText.isBlank()) {
            stopSpeaking()
            return
        }
        if (ttsInitFailed) {
            onTtsError("No se pudo inicializar el motor de voz en este dispositivo")
            return
        }
        val engine = tts
        if (engine == null || !_isTtsReady.value) {
            pendingSpeakRequest = PendingSpeakRequest(
                text = cleanText,
                voiceMode = voiceMode,
                voicePresetId = voicePresetId,
                voicePrompt = voicePrompt,
                speakKey = speakKey
            )
            _speakingKey.value = speakKey
            return
        }

        val resolved = VoiceBank.resolveTtsParams(
            voiceMode = voiceMode,
            voicePresetId = voicePresetId,
            voicePrompt = voicePrompt,
            availableVoices = _availableVoices.value
        )

        var usedCustomDeviceVoice = false
        resolved.deviceVoiceName?.let { voiceName ->
            rawVoicesMap[voiceName]?.let { deviceVoice ->
                val setRes = runCatching { engine.setVoice(deviceVoice) }.getOrDefault(TextToSpeech.ERROR)
                usedCustomDeviceVoice = (setRes == TextToSpeech.SUCCESS)
            }
        }
        if (!usedCustomDeviceVoice) {
            applyFallbackDefaultVoice(engine)
        }

        engine.setPitch(resolved.pitch)
        engine.setSpeechRate(resolved.speechRate)

        val utteranceId = UUID.randomUUID().toString()
        activeAttempt = ActiveSpeakAttempt(
            utteranceId = utteranceId,
            cleanText = cleanText,
            pitch = resolved.pitch,
            speechRate = resolved.speechRate,
            speakKey = speakKey,
            usedCustomDeviceVoice = usedCustomDeviceVoice,
            hasRetriedFallback = false
        )
        _speakingKey.value = speakKey
        _isSpeaking.value = true
        val res = engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, Bundle(), utteranceId)
        if (res == TextToSpeech.ERROR) {
            if (usedCustomDeviceVoice) {
                applyFallbackDefaultVoice(engine)
                engine.setPitch(resolved.pitch)
                engine.setSpeechRate(resolved.speechRate)
                val retryId = UUID.randomUUID().toString()
                activeAttempt = activeAttempt?.copy(
                    utteranceId = retryId,
                    usedCustomDeviceVoice = false,
                    hasRetriedFallback = true
                )
                val retryRes = engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, Bundle(), retryId)
                if (retryRes != TextToSpeech.ERROR) return
            }
            activeAttempt = null
            _speakingKey.value = null
            _isSpeaking.value = false
            onTtsError("No se pudo reproducir la voz de la IA")
        }
    }

    fun toggleSpeakMessage(
        messageKey: String,
        text: String,
        profile: AiProfileEntity?,
        fallbackPersonaId: String = "nexo"
    ) {
        if (_speakingKey.value == messageKey && (_isSpeaking.value || pendingSpeakRequest != null)) {
            stopSpeaking()
            return
        }
        val voiceMode = profile?.voiceMode?.ifBlank { VoiceConfigMode.BANK } ?: VoiceConfigMode.BANK
        val voicePresetId = profile?.voicePresetId?.ifBlank {
            VoiceBank.defaultPresetForProfile(fallbackPersonaId)
        } ?: VoiceBank.defaultPresetForProfile(fallbackPersonaId)
        val voicePrompt = profile?.voicePrompt.orEmpty()
        speak(
            text = text,
            voiceMode = voiceMode,
            voicePresetId = voicePresetId,
            voicePrompt = voicePrompt,
            muted = false,
            speakKey = messageKey
        )
    }

    fun stopSpeaking() {
        pendingSpeakRequest = null
        activeAttempt = null
        runCatching { tts?.stop() }
        _isSpeaking.value = false
        _speakingKey.value = null
    }

    fun isSpeechRecognitionAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(appContext)

    fun startListening() {
        mainHandler.post {
            stopSpeaking()
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                _isListening.value = false
                onSpeechError("El reconocimiento de voz no está disponible en este dispositivo. Puedes escribir abajo.")
                return@post
            }

            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                    setRecognitionListener(createListener())
                }
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            _partialTranscript.value = ""
            _isListening.value = true
            runCatching {
                speechRecognizer?.startListening(intent)
            }.onFailure {
                _isListening.value = false
                onSpeechError("No se pudo iniciar el micrófono. Puedes escribir abajo.")
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            _isListening.value = false
            _partialTranscript.value = ""
            runCatching { speechRecognizer?.stopListening() }
        }
    }

    private fun createListener(): RecognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _isListening.value = true
        }

        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _isListening.value = false
        }

        override fun onError(error: Int) {
            _isListening.value = false
            _partialTranscript.value = ""
            val msg = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No se escuchó con claridad. Toca Hablar de nuevo o escribe."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Falta el permiso de micrófono."
                SpeechRecognizer.ERROR_AUDIO -> "Error de audio del micrófono."
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Error de red al reconocer voz."
                else -> "No se pudo capturar la voz. Intenta de nuevo o escribe."
            }
            onSpeechError(msg)
        }

        override fun onResults(results: Bundle?) {
            _isListening.value = false
            _partialTranscript.value = ""
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val text = matches?.firstOrNull()?.trim().orEmpty()
            if (text.isNotBlank()) {
                onSpeechResult(text)
            } else {
                onSpeechError("No se detectó texto hablado.")
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (partial.isNotBlank()) {
                _partialTranscript.value = partial
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    fun release() {
        mainHandler.post {
            runCatching {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            }
            speechRecognizer = null
        }
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        _isSpeaking.value = false
        _isListening.value = false
        _isTtsReady.value = false
    }
}
