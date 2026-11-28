package com.example.data.remote

import com.example.data.local.AvatarStorage
import com.example.data.local.MessageEntity
import com.example.data.local.MessageRole
import com.example.voice.formatVoiceDuration
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

sealed interface NanoSupportState {
    data object Checking : NanoSupportState
    data object Available : NanoSupportState
    data object Downloadable : NanoSupportState
    data class Downloading(val bytesDownloaded: Long = 0L) : NanoSupportState
    data class Unavailable(val reason: String? = null) : NanoSupportState

    val isCompatible: Boolean
        get() = this is Available || this is Downloadable || this is Downloading

    val isReadyOffline: Boolean
        get() = this is Available
}

class LocalNanoAiService {

    @Volatile
    private var modelInstance: GenerativeModel? = null

    private fun getOrCreateModel(): GenerativeModel? {
        modelInstance?.let { return it }
        return synchronized(this) {
            modelInstance ?: runCatching {
                Generation.getClient()
            }.getOrNull()?.also { modelInstance = it }
        }
    }

    suspend fun checkAvailability(): NanoSupportState = withContext(Dispatchers.IO) {
        val model = getOrCreateModel()
            ?: return@withContext NanoSupportState.Unavailable(
                "Este dispositivo no cuenta con soporte para Gemini Nano (AICore)."
            )

        try {
            when (model.checkStatus()) {
                FeatureStatus.AVAILABLE -> NanoSupportState.Available
                FeatureStatus.DOWNLOADABLE -> NanoSupportState.Downloadable
                FeatureStatus.DOWNLOADING -> NanoSupportState.Downloading()
                FeatureStatus.UNAVAILABLE -> NanoSupportState.Unavailable(
                    "Este teléfono no es compatible con Gemini Nano sin conexión."
                )
                else -> NanoSupportState.Unavailable(
                    "Estado de compatibilidad no reconocido en este dispositivo."
                )
            }
        } catch (e: GenAiException) {
            NanoSupportState.Unavailable(e.localizedMessage ?: "Gemini Nano no está disponible.")
        } catch (e: Throwable) {
            NanoSupportState.Unavailable(e.localizedMessage ?: "No se pudo verificar AICore.")
        }
    }

    fun downloadModel(): Flow<NanoSupportState> = flow {
        val model = getOrCreateModel()
        if (model == null) {
            emit(NanoSupportState.Unavailable("Este dispositivo no soporta Gemini Nano."))
            return@flow
        }

        val currentStatus = runCatching { model.checkStatus() }.getOrNull()
        if (currentStatus == FeatureStatus.AVAILABLE) {
            emit(NanoSupportState.Available)
            return@flow
        }
        if (currentStatus == FeatureStatus.UNAVAILABLE) {
            emit(
                NanoSupportState.Unavailable(
                    "Este teléfono no es compatible con Gemini Nano sin conexión."
                )
            )
            return@flow
        }

        emit(NanoSupportState.Downloading(0L))
        model.download().collect { downloadStatus ->
            when (downloadStatus) {
                is DownloadStatus.DownloadStarted -> {
                    emit(NanoSupportState.Downloading(0L))
                }
                is DownloadStatus.DownloadProgress -> {
                    emit(NanoSupportState.Downloading(downloadStatus.totalBytesDownloaded))
                }
                DownloadStatus.DownloadCompleted -> {
                    emit(NanoSupportState.Available)
                }
                is DownloadStatus.DownloadFailed -> {
                    emit(
                        NanoSupportState.Unavailable(
                            downloadStatus.e.localizedMessage
                                ?: "No se pudo descargar el modelo sin conexión."
                        )
                    )
                }
            }
        }
    }.catch { error ->
        emit(
            NanoSupportState.Unavailable(
                error.localizedMessage ?: "Error al descargar Gemini Nano."
            )
        )
    }.flowOn(Dispatchers.IO)

    suspend fun generateReply(
        systemPrompt: String,
        history: List<MessageEntity>
    ): Result<String> = withContext(Dispatchers.IO) {
        val model = getOrCreateModel()
            ?: return@withContext Result.failure(
                IllegalStateException(
                    "Este teléfono no es compatible con Gemini Nano sin conexión."
                )
            )

        val status = runCatching { model.checkStatus() }.getOrElse { error ->
            return@withContext Result.failure(
                IllegalStateException(
                    error.localizedMessage ?: "No se pudo consultar el modelo local.",
                    error
                )
            )
        }

        when (status) {
            FeatureStatus.UNAVAILABLE -> {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Este teléfono no es compatible con Gemini Nano (AICore)."
                    )
                )
            }
            FeatureStatus.DOWNLOADABLE -> {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Falta descargar Gemini Nano en Ajustes (requiere conexión la primera vez)."
                    )
                )
            }
            FeatureStatus.DOWNLOADING -> {
                return@withContext Result.failure(
                    IllegalStateException(
                        "El modelo local Gemini Nano se está descargando. Espera un momento."
                    )
                )
            }
            FeatureStatus.AVAILABLE -> Unit
        }

        val lastAudioMsg = history.lastOrNull()
        if (lastAudioMsg != null && !lastAudioMsg.audioPath.isNullOrBlank() && lastAudioMsg.content.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Gemini Nano sin conexión solo admite texto e imágenes. Cambia a Gemini en la nube u OpenAI para que la IA escuche mensajes de voz."
                )
            )
        }

        val prompt = buildNanoPrompt(systemPrompt, history)
        val recentImageMsg = history.takeLast(2).lastOrNull { !it.imagePath.isNullOrBlank() }
        val bitmap = AvatarStorage.loadScaledBitmapForAi(recentImageMsg?.imagePath, maxDimension = 768)
        try {
            val request = if (bitmap != null) {
                generateContentRequest(ImagePart(bitmap), TextPart(prompt)) {
                    temperature = 0.7f
                }
            } else {
                generateContentRequest(TextPart(prompt)) {
                    temperature = 0.7f
                }
            }
            val response = model.generateContent(request)
            val replyText = response.candidates.firstOrNull()?.text?.trim()
            if (replyText.isNullOrBlank()) {
                Result.failure(
                    IllegalStateException("Gemini Nano devolvió una respuesta vacía. Intenta de nuevo.")
                )
            } else {
                Result.success(replyText)
            }
        } catch (e: GenAiException) {
            val message = if (bitmap != null) {
                e.localizedMessage
                    ?: "Esta versión de Gemini Nano sin conexión no pudo analizar la imagen."
            } else {
                e.localizedMessage ?: "Error al generar respuesta con Gemini Nano."
            }
            Result.failure(IllegalStateException(message, e))
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    e.localizedMessage ?: "Error inesperado en el modo sin conexión.",
                    e
                )
            )
        } finally {
            bitmap?.recycle()
        }
    }

    private fun buildNanoPrompt(
        systemPrompt: String,
        history: List<MessageEntity>
    ): String {
        val trimmedSystem = systemPrompt.trim().take(1200)
        val filtered = history.filter {
            it.role == MessageRole.USER || it.role == MessageRole.ASSISTANT
        }
        val recentTurns = filtered.takeLast(8)
        val lastMessage = recentTurns.lastOrNull()
        val earlierTurns = if (recentTurns.size > 1) recentTurns.dropLast(1) else emptyList()

        return buildString {
            if (trimmedSystem.isNotBlank()) {
                append("## Instrucciones del personaje\n")
                append(trimmedSystem)
                append("\n\n")
            }
            if (earlierTurns.isNotEmpty()) {
                append("## Conversación reciente\n")
                earlierTurns.forEach { msg ->
                    val speaker = if (msg.role == MessageRole.USER) "Usuario" else "Personaje"
                    val body = msg.content.trim().ifBlank {
                        when {
                            !msg.audioPath.isNullOrBlank() -> "[Mensaje de voz (${formatVoiceDuration(msg.audioDurationMs)})]"
                            !msg.imagePath.isNullOrBlank() -> "[Imagen enviada]"
                            else -> ""
                        }
                    }
                    append("$speaker: ${body.take(280)}\n")
                }
                append("\n")
            }
            if (lastMessage != null) {
                val label = if (lastMessage.role == MessageRole.USER) {
                    "Mensaje actual del usuario"
                } else {
                    "Contexto"
                }
                val body = lastMessage.content.trim().ifBlank {
                    when {
                        !lastMessage.audioPath.isNullOrBlank() ->
                            "[Mensaje de voz (${formatVoiceDuration(lastMessage.audioDurationMs)})]"
                        !lastMessage.imagePath.isNullOrBlank() ->
                            "Observa la imagen adjunta y responde en personaje."
                        else -> ""
                    }
                }
                append("## $label\n")
                append(body.take(900))
                append("\n\n")
            }
            append("## Responde ahora en personaje:")
        }
    }

    fun close() {
        synchronized(this) {
            runCatching { modelInstance?.close() }
            modelInstance = null
        }
    }
}
