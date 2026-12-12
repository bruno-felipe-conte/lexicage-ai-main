package com.example.speech

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * ImitazioneService (also known as ImitazioneSpeechServiceContract)
 * Contract to manage the speech shadowing session state, process audio via Speech API,
 * and compute phonetic similarity scores.
 */
interface ImitazioneService {
    val isRecording: StateFlow<Boolean>
    val lastRecognizedText: StateFlow<String>
    val lastEvaluation: StateFlow<PhoneticMatchResult?>
    val audioVolumeRms: StateFlow<Float>
    val errorMessage: StateFlow<String?>

    fun startListening(targetReference: String, referenceIpa: String = "")
    fun stopListening()
    fun processSpokenText(spokenText: String, targetReference: String, referenceIpa: String = ""): PhoneticMatchResult
    fun playReferenceAudio(text: String)
    fun destroy()
}

typealias ImitazioneSpeechServiceContract = ImitazioneService

/**
 * ImitazioneSpeechService
 * Implements ImitazioneSpeechServiceContract wrapping Android SpeechRecognizer / VoiceConversationManager
 * and PhoneticComparisonEngine.
 */
class ImitazioneSpeechService(
    private val context: Context,
    private val onResultEvaluated: ((PhoneticMatchResult) -> Unit)? = null
) : ImitazioneSpeechServiceContract {

    private var currentTargetText: String = ""
    private var currentTargetIpa: String = ""

    private val voiceManager = VoiceConversationManager(
        context = context,
        onVoiceCaptured = { spoken ->
            evaluateSpoken(spoken)
        },
        onPartialVoiceCaptured = { partial ->
            _lastRecognizedText.value = partial
        }
    )

    private val _lastRecognizedText = MutableStateFlow("")
    override val lastRecognizedText: StateFlow<String> = _lastRecognizedText.asStateFlow()

    private val _lastEvaluation = MutableStateFlow<PhoneticMatchResult?>(null)
    override val lastEvaluation: StateFlow<PhoneticMatchResult?> = _lastEvaluation.asStateFlow()

    override val isRecording: StateFlow<Boolean> get() = voiceManager.isListening
    override val audioVolumeRms: StateFlow<Float> get() = voiceManager.rmsLevel
    override val errorMessage: StateFlow<String?> get() = voiceManager.errorMessage

    override fun startListening(targetReference: String, referenceIpa: String) {
        this.currentTargetText = targetReference
        this.currentTargetIpa = referenceIpa
        _lastRecognizedText.value = ""
        _lastEvaluation.value = null
        val targetTag = com.example.core.language.StudyLanguageSettings.getInstance(context).getTargetLanguageSync().orEmpty()
        voiceManager.startListening(targetTag) { spoken ->
            evaluateSpoken(spoken)
        }
    }

    override fun stopListening() {
        voiceManager.stopListening()
    }

    override fun processSpokenText(
        spokenText: String,
        targetReference: String,
        referenceIpa: String
    ): PhoneticMatchResult {
        this.currentTargetText = targetReference
        this.currentTargetIpa = referenceIpa
        return evaluateSpoken(spokenText)
    }

    override fun playReferenceAudio(text: String) {
        voiceManager.speakFeedback(text)
    }

    override fun destroy() {
        voiceManager.destroy()
    }

    private fun evaluateSpoken(spoken: String): PhoneticMatchResult {
        _lastRecognizedText.value = spoken
        val result = PhoneticComparisonEngine.evaluateMatch(
            spokenText = spoken,
            referenceText = currentTargetText,
            referenceIpa = currentTargetIpa
        )
        _lastEvaluation.value = result
        onResultEvaluated?.invoke(result)
        return result
    }
}
