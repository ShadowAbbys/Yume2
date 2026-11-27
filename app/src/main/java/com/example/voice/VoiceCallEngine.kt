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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class VoiceCallEngine(
    context: Context,
    private val onSpeechResult: (String) -> Unit = {},
    private val onSpeechError: (String) -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null

    private val _isTtsReady = MutableStateFlow(false)
    val isTtsReady: StateFlow<Boolean> = _isTtsReady.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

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
                val engine = tts ?: return@TextToSpeech
                val spanishLocale = Locale("es", "ES")
                val langRes = engine.setLanguage(spanishLocale)
                if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.getDefault())
                }

                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                    }
                })

                loadDeviceVoices(engine)
                _isTtsReady.value = true
            } else {
                _isTtsReady.value = false
            }
        }
    }

    private fun loadDeviceVoices(engine: TextToSpeech) {
        val voices = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        if (voices.isEmpty()) {
            _availableVoices.value = emptyList()
            return
        }

        val spanishVoices = voices.filter {
            it.locale.language.equals("es", ignoreCase = true) && !it.isNetworkConnectionRequired
        }.ifEmpty {
            voices.filter { it.locale.language.equals("es", ignoreCase = true) }
        }.ifEmpty {
            voices.take(6)
        }.distinctBy { it.name }.take(10)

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
        muted: Boolean = false
    ) {
        val cleanText = VoiceBank.sanitizeForSpeech(text)
        if (muted || cleanText.isBlank()) {
            _isSpeaking.value = false
            return
        }
        val engine = tts ?: return
        if (!_isTtsReady.value) return

        val resolved = VoiceBank.resolveTtsParams(
            voiceMode = voiceMode,
            voicePresetId = voicePresetId,
            voicePrompt = voicePrompt,
            availableVoices = _availableVoices.value
        )

        resolved.deviceVoiceName?.let { voiceName ->
            rawVoicesMap[voiceName]?.let { deviceVoice ->
                runCatching { engine.voice = deviceVoice }
            }
        }
        engine.setPitch(resolved.pitch)
        engine.setSpeechRate(resolved.speechRate)

        val utteranceId = UUID.randomUUID().toString()
        engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, Bundle(), utteranceId)
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
        _isSpeaking.value = false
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
