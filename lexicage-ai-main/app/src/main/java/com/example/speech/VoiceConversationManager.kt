package com.example.speech

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class VoiceConversationManager(
    private val context: Context,
    private var onVoiceCaptured: ((String) -> Unit)? = null,
    private var onPartialVoiceCaptured: ((String) -> Unit)? = null
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = runCatching {
        TextToSpeech(context.applicationContext, this)
    }.getOrNull()

    private var speechRecognizer: SpeechRecognizer? = null
    private var isTtsReady = false
    private var activeLanguageTag =
        com.example.core.language.StudyLanguageSettings.getInstance(context).getTargetLanguageSync().orEmpty()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isHandsFree = MutableStateFlow(false)
    val isHandsFree: StateFlow<Boolean> = _isHandsFree.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _lastRecognizedText = MutableStateFlow("")
    val lastRecognizedText: StateFlow<String> = _lastRecognizedText.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _errorMessage = MutableStateFlow("")
    val errorMessage: StateFlow<String> = _errorMessage.asStateFlow()

    init {
        setupSpeechRecognizer()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsReady = true
            tts?.let { engine ->
                val targetLocale = com.example.core.language.LanguageCatalog.localeOrNull(activeLanguageTag)
                    ?: Locale.getDefault()
                val result = engine.setLanguage(targetLocale)
                if (result == TextToSpeech.LANG_MISSING_DATA ||
                    result == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    engine.setLanguage(Locale.getDefault())
                }
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) {
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            if (_isHandsFree.value) {
                                startListening(activeLanguageTag)
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) = Unit
                })
            }
        }
    }

    fun setCallbacks(
        onVoiceCaptured: ((String) -> Unit)? = null,
        onPartialVoiceCaptured: ((String) -> Unit)? = null
    ) {
        this.onVoiceCaptured = onVoiceCaptured
        this.onPartialVoiceCaptured = onPartialVoiceCaptured
    }

    private fun setupSpeechRecognizer() {
        createRecognizerInternal()
    }

    private fun createRecognizerInternal() {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic || !SpeechRecognizer.isRecognitionAvailable(context)) {
            speechRecognizer = null
            return
        }

        val recognizer = runCatching {
            SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
        }.getOrNull() ?: return

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _errorMessage.value = ""
            }

            override fun onBeginningOfSpeech() = Unit

            override fun onRmsChanged(rmsdB: Float) {
                _rmsLevel.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                _isListening.value = false
                _rmsLevel.value = 0f
            }

            override fun onError(error: Int) {
                _isListening.value = false
                _rmsLevel.value = 0f
                _errorMessage.value = mapSpeechError(error)
            }

            override fun onResults(results: Bundle?) {
                _isListening.value = false
                _rmsLevel.value = 0f
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (spoken.isNotEmpty()) {
                    processSpokenInput(spoken)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isNotEmpty()) {
                    _partialTranscript.value = partial
                    onPartialVoiceCaptured?.invoke(partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        speechRecognizer = recognizer
    }

    fun processSpokenInput(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        _partialTranscript.value = ""
        _lastRecognizedText.value = clean
        _errorMessage.value = ""
        onVoiceCaptured?.invoke(clean)
    }

    fun startListening(
        languageTag: String = activeLanguageTag,
        onCaptured: ((String) -> Unit)? = null
    ) {
        if (onCaptured != null) {
            onVoiceCaptured = onCaptured
        }
        activeLanguageTag = languageTag

        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            _isListening.value = false
            _errorMessage.value = "Permissão de microfone (RECORD_AUDIO) necessária."
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _isListening.value = false
            _errorMessage.value = "Serviço de reconhecimento de voz indisponível neste dispositivo."
            return
        }

        if (speechRecognizer == null) {
            createRecognizerInternal()
        }
        val recognizer = speechRecognizer
        if (recognizer == null) {
            _isListening.value = false
            _errorMessage.value = "Não foi possível inicializar o gravador de voz."
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }

        runCatching {
            _errorMessage.value = ""
            _isListening.value = true
            recognizer.startListening(intent)
        }.onFailure { err ->
            _isListening.value = false
            _errorMessage.value = err.localizedMessage ?: "Falha ao iniciar captura de voz."
        }
    }

    fun stopListening() {
        runCatching { speechRecognizer?.stopListening() }
        _isListening.value = false
        _rmsLevel.value = 0f
    }

    fun toggleListening(
        languageTag: String = activeLanguageTag,
        onCaptured: ((String) -> Unit)? = null
    ) {
        if (_isListening.value) {
            stopListening()
        } else {
            startListening(languageTag, onCaptured)
        }
    }

    fun setHandsFreeMode(
        enabled: Boolean,
        onCaptured: ((String) -> Unit)? = null
    ) {
        _isHandsFree.value = enabled
        if (onCaptured != null) {
            onVoiceCaptured = onCaptured
        }
        if (enabled) {
            startListening(activeLanguageTag, onVoiceCaptured)
        } else {
            stopListening()
        }
    }

    fun speakFeedback(text: String) {
        val cleaned = text.trim()
        if (cleaned.isBlank()) {
            runCatching { tts?.stop() }
            return
        }
        if (!isTtsReady) return
        runCatching {
            tts?.stop()
            tts?.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, "voice_feedback_${System.currentTimeMillis()}")
        }
    }

    private fun mapSpeechError(errorCode: Int): String = when (errorCode) {
        SpeechRecognizer.ERROR_AUDIO -> "Erro ao capturar áudio do microfone."
        SpeechRecognizer.ERROR_CLIENT -> "Erro no cliente de reconhecimento."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permissão de microfone negada."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Erro de rede durante reconhecimento."
        SpeechRecognizer.ERROR_NO_MATCH -> "Nenhuma fala reconhecida. Tente novamente."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Reconhecedor ocupado no momento."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Tempo limite sem fala detectada."
        else -> "Falha no reconhecimento de voz ($errorCode)."
    }

    fun destroy() {
        _isHandsFree.value = false
        _isListening.value = false
        _rmsLevel.value = 0f
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
    }
}
