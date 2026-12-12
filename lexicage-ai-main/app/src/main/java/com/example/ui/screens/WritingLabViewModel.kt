package com.example.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ParetoAnalysisResult
import com.example.data.ParetoCalculator
import com.example.data.RetentionPhase
import com.example.data.RetentionStats
import com.example.data.SpacedRepetitionEngine
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.local.Lema
import com.example.data.local.LemaComVariacoes
import com.example.data.local.LexiCageDatabase
import com.example.data.ocr.MlKitDigitalInkRecognizer
import com.example.data.ocr.OfflineHandwritingRecognizer
import com.example.data.ocr.OfflineOcrModelState
import com.example.model.LemmaItem
import com.example.model.Tier
import com.example.model.VariationItem
import com.example.model.WritingAnalysisResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

typealias VoiceConversationManager = com.example.speech.VoiceConversationManager

enum class WritingFocusMode {
    CANVAS_FOCUSED,
    TEXT_FOCUSED,
    SPLIT_VIEW
}

class WritingLabViewModel(application: Application) : AndroidViewModel(application) {

    val llmManager = LLMManager()
    val database = LexiCageDatabase.getInstance(application)
    val spacedRepetitionEngine = SpacedRepetitionEngine(database)
    private val studyLanguageSettings = com.example.core.language.StudyLanguageSettings.getInstance(application)

    // VoiceConversationManager integrated for real-time voice-to-Lexical-Cage interaction
    val voiceConversationManager = com.example.speech.VoiceConversationManager(
        context = application,
        onVoiceCaptured = { spoken ->
            onVoiceInputCaptured(spoken, appendToDraft = true)
        },
        onPartialVoiceCaptured = { partial ->
            onPartialVoicePreview(partial)
        }
    )

    // 1. Offline Room Persistence Flows isolados pelo idioma-alvo ativo
    @OptIn(ExperimentalCoroutinesApi::class)
    val persistedLemmas: StateFlow<List<LemaComVariacoes>> = studyLanguageSettings.targetLanguageFlow
        .flatMapLatest { activeLang ->
            val normalized = com.example.core.language.LanguageCatalog.normalizeToBcp47(activeLang)
            if (normalized == null) {
                flowOf(emptyList())
            } else {
                spacedRepetitionEngine.getAllLemasFlowByLanguage(normalized)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    val retentionStats: StateFlow<RetentionStats> = persistedLemmas
        .map { list -> spacedRepetitionEngine.computeStatsFromList(list) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = RetentionStats(
                novasCount = 0,
                emRevisaoCount = 0,
                consolidadasCount = 0,
                dominadasCount = 0,
                totalCount = 0,
                stageBreakdown = RetentionPhase.entries.associateWith { 0 }
            )
        )

    private val prefs = application.getSharedPreferences("lexicage_writing_lab_prefs", android.content.Context.MODE_PRIVATE)

    // 2. Text Draft State & Pareto 80/20 Calculation
    val defaultSampleText: String
        get() {
            val lang = studyLanguageSettings.getTargetLanguageSync()
            return com.example.core.language.LanguageCatalog.entryOrNull(lang)?.sampleWritingText.orEmpty()
        }
    private val initialText = prefs.getString("saved_draft_text", "") ?: ""
    private val _draftText = MutableStateFlow(initialText)
    val draftText: StateFlow<String> = _draftText.asStateFlow()

    private val _paretoResult = MutableStateFlow(ParetoCalculator.calculate(initialText))
    val paretoResult: StateFlow<ParetoAnalysisResult> = _paretoResult.asStateFlow()

    // 3. Real-time Lexical Cage & Voice State
    private val _matchedCageLemmas = MutableStateFlow<List<String>>(emptyList())
    val matchedCageLemmas: StateFlow<List<String>> = _matchedCageLemmas.asStateFlow()

    private val _voiceCageFeedback = MutableStateFlow<String?>(null)
    val voiceCageFeedback: StateFlow<String?> = _voiceCageFeedback.asStateFlow()

    val isVoiceListening: StateFlow<Boolean> = voiceConversationManager.isListening
    val voicePartialTranscript: StateFlow<String> = voiceConversationManager.partialTranscript
    val voiceErrorMessage: StateFlow<String> = voiceConversationManager.errorMessage

    init {
        viewModelScope.launch {
            voiceConversationManager.errorMessage.collect { msg ->
                if (msg.isNotBlank()) {
                    _voiceCageFeedback.value = msg
                }
            }
        }
    }

    // 4. Canvas Stroke State
    private val _canvasStrokes = MutableStateFlow<List<CanvasStroke>>(emptyList())
    val canvasStrokes: StateFlow<List<CanvasStroke>> = _canvasStrokes.asStateFlow()

    private val _redoStrokes = MutableStateFlow<List<CanvasStroke>>(emptyList())
    val redoStrokes: StateFlow<List<CanvasStroke>> = _redoStrokes.asStateFlow()

    // 5. Ruled Lines (Pautas) State
    private val _showRuledLines = MutableStateFlow(prefs.getBoolean("show_ruled_lines", true))
    val showRuledLines: StateFlow<Boolean> = _showRuledLines.asStateFlow()

    // 6. Focus Transition State
    private val _focusMode = MutableStateFlow(WritingFocusMode.SPLIT_VIEW)
    val focusMode: StateFlow<WritingFocusMode> = _focusMode.asStateFlow()

    // 7. Processing States
    private val _isPerformingOcr = MutableStateFlow(false)
    val isPerformingOcr: StateFlow<Boolean> = _isPerformingOcr.asStateFlow()

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    private val _ocrNotice = MutableStateFlow<String?>(null)
    val ocrNotice: StateFlow<String?> = _ocrNotice.asStateFlow()

    private val _analysisResult = MutableStateFlow<WritingAnalysisResult?>(null)
    val analysisResult: StateFlow<WritingAnalysisResult?> = _analysisResult.asStateFlow()

    // 8. Palm Rejection & Stroke Eraser States
    private val _isStylusOnlyMode = MutableStateFlow(prefs.getBoolean("stylus_only_mode", false))
    val isStylusOnlyMode: StateFlow<Boolean> = _isStylusOnlyMode.asStateFlow()

    private val _lastTranscribedText = MutableStateFlow<String?>(null)
    val lastTranscribedText: StateFlow<String?> = _lastTranscribedText.asStateFlow()

    private val _ocrErrorNotice = MutableStateFlow<String?>(null)
    val ocrErrorNotice: StateFlow<String?> = _ocrErrorNotice.asStateFlow()

    // 9. OCR 100% Offline via ML Kit Digital Ink Recognition (E24 / RF-53, RF-54)
    @Volatile
    internal var offlineRecognizer: OfflineHandwritingRecognizer = MlKitDigitalInkRecognizer()

    private val _offlineOcrModelState = MutableStateFlow(OfflineOcrModelState.Unknown)
    val offlineOcrModelState: StateFlow<OfflineOcrModelState> = _offlineOcrModelState.asStateFlow()

    fun refreshOfflineOcrModelState(languageCode: String) {
        viewModelScope.launch {
            refreshOfflineOcrModelStateDirect(languageCode)
        }
    }

    internal suspend fun refreshOfflineOcrModelStateDirect(languageCode: String): OfflineOcrModelState {
        val ready = try {
            offlineRecognizer.isModelDownloaded(languageCode)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            com.example.data.diagnostics.AppErrorReporter.report(
                domain = com.example.data.diagnostics.ErrorDomain.OCR_WRITING,
                code = "ERR-OCR-MODEL-CHECK",
                operation = "WritingLabViewModel.refreshOfflineOcrModelStateDirect",
                throwable = t,
                userMessage = "Falha ao verificar modelo offline de caligrafia.",
                severity = com.example.data.diagnostics.ErrorSeverity.WARN,
                metadata = mapOf("lang" to languageCode)
            )
            false
        }
        val state = if (ready) OfflineOcrModelState.Ready else OfflineOcrModelState.NotDownloaded
        _offlineOcrModelState.value = state
        return state
    }

    fun downloadOfflineOcrModel(languageCode: String) {
        if (_offlineOcrModelState.value == OfflineOcrModelState.Downloading) return
        viewModelScope.launch {
            downloadOfflineOcrModelDirect(languageCode)
        }
    }

    internal suspend fun downloadOfflineOcrModelDirect(languageCode: String): Result<Unit> {
        _offlineOcrModelState.value = OfflineOcrModelState.Downloading
        _ocrErrorNotice.value = null
        val res = offlineRecognizer.downloadModel(languageCode)
        res.onSuccess {
            _offlineOcrModelState.value = OfflineOcrModelState.Ready
            _ocrNotice.value = "Modelo OCR offline pronto! Agora você pode converter caligrafia sem internet."
        }.onFailure { err ->
            _offlineOcrModelState.value = OfflineOcrModelState.Error
            val msg = err.message ?: "Não foi possível baixar o modelo de caligrafia offline. Verifique a internet."
            _ocrNotice.value = msg
            _ocrErrorNotice.value = msg
        }
        return res
    }

    @Volatile
    internal var paretoDebounceMs: Long = 200L
    private var paretoDebounceJob: Job? = null

    fun updateDraftText(text: String) {
        _draftText.value = text
        paretoDebounceJob?.cancel()
        if (paretoDebounceMs <= 0L) {
            prefs.edit().putString("saved_draft_text", text).apply()
            val domainLemmas = persistedLemmas.value.map { it.toDomainLemmaItem() }
            _paretoResult.value = ParetoCalculator.calculate(text, domainLemmas)
            return
        }
        paretoDebounceJob = viewModelScope.launch {
            try {
                delay(paretoDebounceMs)
                val domainLemmas = persistedLemmas.value.map { it.toDomainLemmaItem() }
                val computed = withContext(Dispatchers.Default) {
                    ParetoCalculator.calculate(text, domainLemmas)
                }
                _paretoResult.value = computed
                withContext(Dispatchers.IO) {
                    prefs.edit().putString("saved_draft_text", text).apply()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.OCR_WRITING,
                    code = "ERR-WRITING-DRAFT-SAVE",
                    operation = "WritingLabViewModel.updateDraftText",
                    throwable = t,
                    userMessage = "Falha ao salvar ou analisar rascunho no Laboratório.",
                    severity = com.example.data.diagnostics.ErrorSeverity.WARN
                )
            }
        }
    }

    fun loadSampleText() {
        updateDraftText(defaultSampleText)
    }

    /**
     * Extracts tokens from the current text and persists them offline into Room Database
     * with 3+2 retention state tracking.
     */
    suspend fun persistDraftLemmasToRoomDirect(
        text: String = _draftText.value,
        documentoId: String = "doc_writing_lab",
        documentName: String = "Laboratório de Escrita (Offline)"
    ): List<Lema> {
        val pareto = ParetoCalculator.calculate(text)
        val activeLang = studyLanguageSettings.getTargetLanguage()
        val stopwords = com.example.core.language.LanguageCatalog.stopwordsFor(activeLang)
        val extractedWords = text.lowercase(Locale.ROOT)
            .replace(Regex("""[.,/#!$%^&*;:{}=\-_`~()?"'«»“”\n\r\t]"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.length >= 3 && it !in stopwords }

        val wordsToPersist = if (extractedWords.isNotEmpty()) {
            extractedWords
        } else {
            pareto.lemmas.map { it.lemma }
        }

        val saved = spacedRepetitionEngine.registerExtractedLemmas(
            documentoId = documentoId,
            documentName = documentName,
            words = wordsToPersist,
            targetLanguage = activeLang
        )
        _paretoResult.value = ParetoCalculator.calculate(
            text,
            persistedLemmas.value.map { it.toDomainLemmaItem() }
        )
        _ocrNotice.value = "${saved.size} lemas sincronizados offline no Room (3+2)"
        return saved
    }

    fun persistDraftLemmasToRoom(text: String = _draftText.value) {
        viewModelScope.launch {
            persistDraftLemmasToRoomDirect(text)
        }
    }

    /**
     * Handles real-time voice input from VoiceConversationManager, updating draft text,
     * checking against the Lexical Cage in Room, and advancing 3+2 retention stages.
     */
    suspend fun processVoiceInputDirect(
        spokenText: String,
        appendToDraft: Boolean = true
    ): List<Lema> {
        val cleaned = spokenText.trim()
        if (cleaned.isEmpty()) return emptyList()

        if (appendToDraft) {
            val current = _draftText.value.trim()
            val updated = if (current.isEmpty()) cleaned else "$current $cleaned"
            _draftText.value = updated
            _paretoResult.value = ParetoCalculator.calculate(
                updated,
                persistedLemmas.value.map { it.toDomainLemmaItem() }
            )
        }

        // First ensure any existing or spoken lemmas are tracked and matched against Room's Lexical Cage no idioma ativo
        val activeLang = studyLanguageSettings.getTargetLanguage()
        val matched = if (activeLang != null) {
            spacedRepetitionEngine.matchAndAdvanceLexicalCage(cleaned, activeLang)
        } else {
            emptyList()
        }
        val matchedNames = matched.map { it.lema }.distinct()
        _matchedCageLemmas.value = (_matchedCageLemmas.value + matchedNames).distinct()

        _voiceCageFeedback.value = if (matchedNames.isNotEmpty()) {
            "Gaiola Léxica ativada! Retenção 3+2 avançada para: ${matchedNames.joinToString(", ")}"
        } else {
            "Voz capturada: \"$cleaned\""
        }
        return matched
    }

    fun onVoiceInputCaptured(spokenText: String, appendToDraft: Boolean = true) {
        viewModelScope.launch {
            processVoiceInputDirect(spokenText, appendToDraft)
        }
    }

    private fun onPartialVoicePreview(partialText: String) {
        if (partialText.isNotBlank()) {
            _voiceCageFeedback.value = "Ouvindo: $partialText..."
        }
    }

    fun startVoiceCapture(languageTag: String = "") {
        val resolvedTag = com.example.core.language.LanguageCatalog.normalizeToBcp47(languageTag)
            ?: studyLanguageSettings.getTargetLanguageSync()
            .orEmpty()
        voiceConversationManager.startListening(resolvedTag) { recognized ->
            onVoiceInputCaptured(recognized, appendToDraft = true)
        }
    }

    fun stopVoiceCapture() {
        voiceConversationManager.stopListening()
    }

    fun toggleVoiceCapture(languageTag: String = "") {
        val resolvedTag = com.example.core.language.LanguageCatalog.normalizeToBcp47(languageTag)
            ?: studyLanguageSettings.getTargetLanguageSync()
            .orEmpty()
        voiceConversationManager.toggleListening(resolvedTag) { recognized ->
            onVoiceInputCaptured(recognized, appendToDraft = true)
        }
    }

    fun addStroke(stroke: CanvasStroke) {
        _canvasStrokes.value = _canvasStrokes.value + stroke
        _redoStrokes.value = emptyList()
    }

    fun removeStroke(stroke: CanvasStroke) {
        val current = _canvasStrokes.value
        if (current.contains(stroke)) {
            _canvasStrokes.value = current - stroke
            _redoStrokes.value = _redoStrokes.value + stroke
        }
    }

    fun removeStrokes(strokesToRemove: List<CanvasStroke>) {
        if (strokesToRemove.isEmpty()) return
        val current = _canvasStrokes.value
        val newStrokes = current.filterNot { it in strokesToRemove }
        if (newStrokes.size != current.size) {
            _canvasStrokes.value = newStrokes
            _redoStrokes.value = _redoStrokes.value + strokesToRemove
        }
    }

    fun toggleStylusOnlyMode() {
        val next = !_isStylusOnlyMode.value
        _isStylusOnlyMode.value = next
        prefs.edit().putBoolean("stylus_only_mode", next).apply()
    }

    fun undoStroke() {
        val current = _canvasStrokes.value
        if (current.isNotEmpty()) {
            val last = current.last()
            _canvasStrokes.value = current.dropLast(1)
            _redoStrokes.value = _redoStrokes.value + last
        }
    }

    fun redoStroke() {
        val redo = _redoStrokes.value
        if (redo.isNotEmpty()) {
            val last = redo.last()
            _redoStrokes.value = redo.dropLast(1)
            _canvasStrokes.value = _canvasStrokes.value + last
        }
    }

    fun clearCanvas() {
        _canvasStrokes.value = emptyList()
        _redoStrokes.value = emptyList()
    }

    fun toggleRuledLines() {
        _showRuledLines.value = !_showRuledLines.value
    }

    fun setRuledLines(show: Boolean) {
        _showRuledLines.value = show
    }

    fun setFocusMode(mode: WritingFocusMode) {
        _focusMode.value = mode
    }

    /**
     * Transcribes handwritten strokes via ML Kit Digital Ink (100% offline when NATIVE without cloud fallback,
     * or as offline fallback) or Gemini Vision API, syncing to draft text.
     */
    suspend fun runHandwritingOcrDirect(
        base64Image: String,
        config: LLMConfig,
        targetLanguageCode: String = "",
        onTranscribed: ((String) -> Unit)? = null
    ): Result<String> {
        _isPerformingOcr.value = true
        _ocrNotice.value = null
        _ocrErrorNotice.value = null
        return try {
            val resolvedLang = com.example.core.language.LanguageCatalog.normalizeToBcp47(targetLanguageCode)
                ?: studyLanguageSettings.getTargetLanguageSync()
            if (resolvedLang == null) {
                val err = IllegalStateException("Escolha o idioma de estudo nos Ajustes antes de usar o OCR.")
                _ocrErrorNotice.value = err.message
                _ocrNotice.value = err.message
                return Result.failure(err)
            }
            val isStrictOfflineMode = config.provider == LLMProvider.NATIVE && !config.allowCloudFallbackInNative
            val inkStrokes = _canvasStrokes.value
                .filterNot { it.isEraser }
                .map { it.toInkStrokeData() }

            val res: Result<String> = if (isStrictOfflineMode) {
                offlineRecognizer.recognize(inkStrokes, resolvedLang)
            } else {
                val cloudRes = llmManager.performHandwritingOcr(base64Image, config, resolvedLang)
                if (cloudRes.isFailure && inkStrokes.isNotEmpty() &&
                    runCatching { offlineRecognizer.isModelDownloaded(resolvedLang) }.getOrDefault(false)
                ) {
                    offlineRecognizer.recognize(inkStrokes, resolvedLang)
                } else {
                    cloudRes
                }
            }

            res.onSuccess { transcribed ->
                val currentDraft = _draftText.value.trim()
                val consolidated = if (currentDraft.isBlank()) {
                    transcribed
                } else {
                    "$currentDraft\n\n$transcribed"
                }
                updateDraftText(consolidated)
                _lastTranscribedText.value = transcribed
                _ocrNotice.value = if (isStrictOfflineMode) {
                    "Texto reconhecido 100% offline e inserido no rascunho!"
                } else {
                    "Texto reconhecido e inserido no rascunho de digitação!"
                }
                onTranscribed?.invoke(transcribed)
            }.onFailure { err ->
                val rawMsg = err.message ?: "Falha na transcrição: verifique conexão, chave de API ou baixe o modelo OCR offline"
                val ev = com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.OCR_WRITING,
                    code = "ERR-OCR-TRANSCRIBE",
                    operation = "WritingLabViewModel.runHandwritingOcrDirect",
                    throwable = err,
                    userMessage = rawMsg,
                    metadata = mapOf(
                        "provider" to config.provider.name,
                        "targetLanguageCode" to targetLanguageCode,
                        "strokes" to inkStrokes.size.toString()
                    )
                )
                val msg = if (ev != null && !rawMsg.startsWith("[")) "[${ev.code}] $rawMsg" else rawMsg
                _ocrNotice.value = msg
                _ocrErrorNotice.value = msg
            }
            res
        } finally {
            _isPerformingOcr.value = false
        }
    }

    fun runHandwritingOcr(
        base64Image: String,
        config: LLMConfig,
        targetLanguageCode: String = "",
        onTranscribed: ((String) -> Unit)? = null
    ): Job = viewModelScope.launch {
        runHandwritingOcrDirect(base64Image, config, targetLanguageCode, onTranscribed)
    }

    /**
     * Processes consolidated text via Gemini API, returning a structured JSON
     * with grammatical corrections, spelling fixes, and style suggestions to be displayed in the UI,
     * while persisting extracted lemmas and advancing 3+2 retention in Room offline.
     */
    suspend fun analyzeConsolidatedTextDirect(
        text: String,
        config: LLMConfig,
        targetLanguageCode: String = ""
    ): WritingAnalysisResult? {
        if (text.isBlank()) return null
        val resolvedLang = com.example.core.language.LanguageCatalog.normalizeToBcp47(targetLanguageCode)
            ?: studyLanguageSettings.getTargetLanguageSync()
            ?: ""
        _isAnalyzing.value = true
        try {
            // Persist extracted lemmas offline in Room and check lexical cage no idioma ativo
            persistDraftLemmasToRoomDirect(text)
            if (resolvedLang.isNotBlank()) {
                spacedRepetitionEngine.matchAndAdvanceLexicalCage(text, resolvedLang)
            }

            val res = llmManager.analyzeWriting(text, config, resolvedLang)
            res.onFailure { err ->
                val rawMsg = err.message ?: "Falha ao analisar escrita."
                val ev = com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.OCR_WRITING,
                    code = "ERR-WRITING-ANALYSIS",
                    operation = "WritingLabViewModel.analyzeConsolidatedTextDirect",
                    throwable = err,
                    userMessage = rawMsg,
                    metadata = mapOf("provider" to config.provider.name, "lang" to resolvedLang)
                )
                _ocrErrorNotice.value = if (ev != null) "[${ev.code}] $rawMsg" else rawMsg
            }
            val result = res.getOrNull()
            _analysisResult.value = result
            return result
        } finally {
            _isAnalyzing.value = false
        }
    }

    fun analyzeConsolidatedText(
        text: String,
        config: LLMConfig,
        targetLanguageCode: String = ""
    ) {
        viewModelScope.launch {
            analyzeConsolidatedTextDirect(text, config, targetLanguageCode)
        }
    }

    fun clearAnalysis() {
        _analysisResult.value = null
    }

    fun dismissOcrNotice() {
        _ocrNotice.value = null
        _ocrErrorNotice.value = null
    }

    override fun onCleared() {
        super.onCleared()
        voiceConversationManager.destroy()
    }

    internal fun clearForTest() {
        onCleared()
        viewModelScope.cancel()
    }

    private fun LemaComVariacoes.toDomainLemmaItem(): LemmaItem {
        return LemmaItem(
            id = lema.id,
            lemma = lema.lema,
            pos = lema.classeGramatical,
            translation = lema.traducao,
            textShare = lema.textShare,
            globalUtility = lema.globalUtility,
            priorityScore = lema.priorityScore,
            tier = if (lema.tier == "ESSENTIAL") Tier.ESSENTIAL else Tier.NICHE,
            retentionState = lema.retentionState,
            variations = variacoes.map { VariationItem(it.forma, it.contagem) },
            exampleSentence = lema.fraseExemplo
        )
    }
}
