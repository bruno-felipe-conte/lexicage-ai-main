package com.example.core.tts.engines

import com.example.core.tts.TtsAudioOutput
import com.example.core.tts.TtsLayer
import com.example.core.tts.TtsRequest

class OfflineException(message: String = "Dispositivo offline ou rede não validada.") : Exception(message)

class TtsEngineException(
    val layer: TtsLayer,
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)

interface TtsEngine {
    val layer: TtsLayer
    suspend fun synthesize(request: TtsRequest): TtsAudioOutput
    fun stop()
    fun release()
}
