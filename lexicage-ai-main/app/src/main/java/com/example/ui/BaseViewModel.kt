package com.example.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.core.language.LanguageCatalog
import com.example.core.language.NativeLanguage
import com.example.data.AppLanguage
import com.example.data.TetrisBackgroundStyle
import com.example.data.TetrisBoardSize
import com.example.data.UiPreferencesRepository
import com.example.data.VocabularyRepository
import com.example.data.WritingPracticeMode
import com.example.data.language.CustomLanguageProfile
import com.example.data.language.UserLanguageProfileRepository
import com.example.data.language.UserLanguagesState
import com.example.data.tetris.TetrisBoardState
import com.example.data.tetris.VocabTetrisEngine
import com.example.data.tetris.VocabTetrisRepository
import com.example.data.sync.ExternalLlmPromptBuilder
import com.example.data.sync.ExternalLlmSyncManager
import com.example.data.sync.ExternalLlmSyncParser
import com.example.data.sync.ExternalPromptOptions
import com.example.data.sync.ExternalSyncCommitResult
import com.example.data.sync.ExternalSyncDryRunPreview
import com.example.data.wordcard.EnrichedWordCardUiState
import com.example.data.wordcard.WordCardEnrichmentService
import com.example.data.I18n
import com.example.data.llm.ApiKeyAutoDetector
import com.example.data.llm.AutoDetectUiState
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.LLMResponse
import com.example.data.llm.LlmSettingsRepository
import com.example.data.llm.NativeLlmManager
import com.example.data.llm.NativeLlmModelSpec
import com.example.data.llm.NativeModelInstallState
import com.example.data.llm.NativeWarmupState
import com.example.data.tasks.BackgroundTaskCenter
import com.example.data.tasks.TaskState
import com.example.data.tasks.TaskStatus
import com.example.ui.ajustes.SettingsCategory
import com.example.model.BonusWord
import com.example.model.ChatMessage
import com.example.model.ConversationWordStats
import com.example.model.GeminiConnectionState
import com.example.model.ImportUiState
import com.example.model.LemmaItem
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.model.WritingAnalysisResult
import com.example.ui.screens.CanvasStroke
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import java.io.InputStream
import java.util.UUID

@Immutable
data class ChatLanguageMismatchNotice(
    val documentName: String,
    val detectedLanguageCode: String,
    val chatLanguageCode: String
)

@Immutable
data class GlobalUiState(
    val theme: ThemeConfig = ThemeConfig.Default,
    val language: AppLanguage = AppLanguage.PT,
    val activeTab: Int = 1,
    val activeDocumentName: String = "",
    val solidCoverage: Double = 0.0,
    val todayCoverage: Double = 0.0,
    val isGeneratingAiResponse: Boolean = false,
    val lastUsedModelName: String? = null,
    val lastFallbackNotice: String? = null
)

class BaseViewModel(application: Application) : AndroidViewModel(application) {

    init {
        com.example.data.I18n.init(application)
    }

    val repository = VocabularyRepository(application)
    val llmManager = LLMManager(application)
    val chatRepository = com.example.data.ChatRepository(
        context = application,
        db = com.example.data.local.LexiCageDatabase.getInstance(application),
        llmManager = llmManager,
        vocabularyRepository = repository
    )
    val pluginRegistry: com.example.data.PluginRegistry by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        com.example.data.PluginRegistry.getInstance(application)
    }
    val pluginManager: com.example.data.PluginRegistry get() = pluginRegistry
    val spacedRepetitionEngine = com.example.data.SpacedRepetitionEngine(
        com.example.data.local.LexiCageDatabase.getInstance(application)
    )

    // 1. Reactive Theme State (JSON Motor + persistência independente em lexicage_ui_prefs)
    private val _themeConfig = MutableStateFlow(com.example.data.UiPreferencesRepository.loadTheme(application))

    /** Tema fixo escolhido pelo usuário (persistido em `theme_json`). */
    val themeConfig: StateFlow<ThemeConfig> = _themeConfig.asStateFlow()

    /** Modo "Seguir sistema" + escolhas de tema claro/escuro (Ajustes > Aparência > Tema). */
    val themeModeState: StateFlow<com.example.ui.theme.ThemeModeState> =
        com.example.ui.theme.ThemeModePreferences.observe(application)

    /**
     * Tema efetivo exibido em [uiState]: o tema fixo, ou — com "Seguir sistema" ligado — o tema
     * claro/escuro escolhido conforme a polaridade atual do sistema ([com.example.ui.theme.SystemDarkThemeState]).
     */
    private val effectiveThemeFlow = combine(
        _themeConfig,
        themeModeState,
        com.example.ui.theme.SystemDarkThemeState.also { it.initFrom(application) }.isDark
    ) { fixed, mode, systemDark ->
        if (mode.followSystem) mode.resolve(systemDark) else fixed
    }.distinctUntilChanged()

    // 2. Reactive i18n State (100% desacoplado do idioma de aprendizagem da sessão)
    private val _language = MutableStateFlow(com.example.data.UiPreferencesRepository.loadLanguage(application))
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    val studyLanguageSettings = com.example.core.language.StudyLanguageSettings.getInstance(application)
    val targetLanguage: StateFlow<String?> = studyLanguageSettings.targetLanguageFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = studyLanguageSettings.getTargetLanguageSync()
        )

    fun setTargetLanguage(code: String?) {
        viewModelScope.launch {
            val normalized = studyLanguageSettings.setTargetLanguage(code)
            if (normalized != null) {
                userLanguageProfileRepository.syncFromTargetLanguage(normalized)
            } else {
                userLanguageProfileRepository.clearAll()
            }
            chatRepository.ensureDefaultConversaExists()
            if (normalized != null && _isTetrisEnabled.value) {
                runCatching {
                    vocabTetrisRepository.loadOrCreateBoard(normalized, _tetrisBoardSize.value)
                }
            }
            com.example.widget.LexiDueCardsWidgetProvider.requestRefresh(getApplication())
        }
    }

    val activeSessionTargetLanguage: StateFlow<String?> = chatRepository.activeSessionTargetLanguage
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = studyLanguageSettings.getTargetLanguageSync()
        )

    // 2b. Preferências Pedagógicas, Máquina de Sessão do Dia & Receipt FSRS (Parte C / E50)
    val studyPreferencesRepository = com.example.core.study.StudyPreferencesRepository.getInstance(application)
    val studyPreferencesState: StateFlow<com.example.core.study.StudyPreferences> =
        studyPreferencesRepository.preferencesFlow

    val dailySessionRepository = com.example.core.study.DailySessionRepository.getInstance(application)
    val dailySessionState: StateFlow<com.example.core.study.DailySessionState> =
        dailySessionRepository.stateFlow

    val reviewLogsState: StateFlow<List<com.example.data.local.FlashcardReviewLog>> =
        repository.reviewLogsState

    private val _lastReviewReceipt = MutableStateFlow<com.example.data.FsrsReviewReceipt?>(null)
    val lastReviewReceipt: StateFlow<com.example.data.FsrsReviewReceipt?> = _lastReviewReceipt.asStateFlow()

    private val _fsrsInitialFilterOverride = MutableStateFlow<String?>(null)
    val fsrsInitialFilterOverride: StateFlow<String?> = _fsrsInitialFilterOverride.asStateFlow()

    private val _fsrsInitialCardIdOverride = MutableStateFlow<String?>(null)
    val fsrsInitialCardIdOverride: StateFlow<String?> = _fsrsInitialCardIdOverride.asStateFlow()

    fun consumeFsrsOverrides() {
        _fsrsInitialFilterOverride.value = null
        _fsrsInitialCardIdOverride.value = null
    }

    val usedTargetLemmas: StateFlow<Set<String>> = chatRepository.usedTargetLemmas

    fun setNewCardsPerDay(value: Int) = studyPreferencesRepository.setNewCardsPerDay(value)
    fun setReviewsPerDay(value: Int) = studyPreferencesRepository.setReviewsPerDay(value)
    fun setDesiredRetention(value: Double) = studyPreferencesRepository.setDesiredRetention(value)
    fun setDailyReminder(enabled: Boolean, hour: Int, minute: Int) {
        studyPreferencesRepository.setDailyReminder(enabled, hour, minute)
        com.example.core.study.DailyReviewReminderScheduler.scheduleOrCancel(getApplication(), enabled, hour, minute)
    }
    fun setCorrectionRigor(rigor: com.example.core.study.CorrectionRigor) =
        studyPreferencesRepository.setCorrectionRigor(rigor)
    fun setResponseLength(length: com.example.core.study.ResponseLength) =
        studyPreferencesRepository.setResponseLength(length)
    fun setManualCefrLevel(level: String) = studyPreferencesRepository.setManualCefrLevel(level)
    fun setConversationMode(mode: com.example.core.study.ChatConversationMode, scenarioId: String) =
        studyPreferencesRepository.setConversationMode(mode, scenarioId)
    fun setGlobalShowTranslations(show: Boolean) = studyPreferencesRepository.setGlobalShowTranslations(show)

    // 3. Tab State (Etapa I-06: inicia na aba Conversa preservando índices do Dock)
    private val _activeTab = MutableStateFlow(1)
    val activeTab: StateFlow<Int> = _activeTab.asStateFlow()

    // 3b. Estado persistido de recolhimento do drawer permanente (E44) e estilo de navegação
    private val _isDrawerCollapsed = MutableStateFlow(
        com.example.data.UiPreferencesRepository.loadDrawerCollapsed(application)
    )
    val isDrawerCollapsed: StateFlow<Boolean> = _isDrawerCollapsed.asStateFlow()

    private val _navStyle = MutableStateFlow(
        com.example.data.UiPreferencesRepository.loadNavStyle(application)
    )
    val navStyle: StateFlow<com.example.data.NavStyle> = _navStyle.asStateFlow()

    private val _drawerPluginsLayout = MutableStateFlow(
        UiPreferencesRepository.loadDrawerPluginsLayout(application)
    )
    val drawerPluginsLayout: StateFlow<com.example.data.DrawerPluginsLayout> = _drawerPluginsLayout.asStateFlow()

    // 3d. Preferências da E49: modo exclusivo de escrita, slots do Tetris E51 e Meus Idiomas
    val userLanguageProfileRepository = UserLanguageProfileRepository(application)
    val userLanguagesState: StateFlow<UserLanguagesState> = userLanguageProfileRepository.state

    init {
        viewModelScope.launch {
            targetLanguage.collect { lang ->
                if (lang != null) {
                    userLanguageProfileRepository.syncFromTargetLanguage(lang)
                }
            }
        }
    }

    private val _writingPracticeMode = MutableStateFlow(
        UiPreferencesRepository.loadWritingPracticeMode(application)
    )
    val writingPracticeMode: StateFlow<WritingPracticeMode> = _writingPracticeMode.asStateFlow()

    private val _tetrisBoardSize = MutableStateFlow(
        UiPreferencesRepository.loadTetrisBoardSize(application)
    )
    val tetrisBoardSize: StateFlow<TetrisBoardSize> = _tetrisBoardSize.asStateFlow()

    private val _tetrisBackgroundStyle = MutableStateFlow(
        UiPreferencesRepository.loadTetrisBackgroundStyle(application)
    )
    val tetrisBackgroundStyle: StateFlow<TetrisBackgroundStyle> = _tetrisBackgroundStyle.asStateFlow()

    private val _tetrisFadeEnabled = MutableStateFlow(
        UiPreferencesRepository.loadTetrisFadeEnabled(application)
    )
    val tetrisFadeEnabled: StateFlow<Boolean> = _tetrisFadeEnabled.asStateFlow()

    private val _tetrisLiquidGravityEnabled = MutableStateFlow(
        UiPreferencesRepository.loadTetrisLiquidGravityEnabled(application)
    )
    val tetrisLiquidGravityEnabled: StateFlow<Boolean> = _tetrisLiquidGravityEnabled.asStateFlow()

    private val _audioWordHighlightEnabled = MutableStateFlow(
        UiPreferencesRepository.loadAudioWordHighlightEnabled(application)
    )
    val audioWordHighlightEnabled: StateFlow<Boolean> = _audioWordHighlightEnabled.asStateFlow()

    // 3f. Tetris de Vocabulário "Game Boy" (E51 / RF-127..132)
    private val db = com.example.data.local.LexiCageDatabase.getInstance(application)
    val vocabTetrisRepository = VocabTetrisRepository(
        tetrisDao = db.vocabTetrisDao(),
        lemaDao = db.lemaDao()
    )
    val tetrisBoardState: StateFlow<TetrisBoardState?> = vocabTetrisRepository.boardState

    // P15: Tetris desligado por padrão (o usuário liga em "Ferramentas da sessão").
    private val _isTetrisEnabled = MutableStateFlow(false)
    val isTetrisEnabled: StateFlow<Boolean> = _isTetrisEnabled.asStateFlow()

    fun toggleTetrisEnabled() {
        val next = !_isTetrisEnabled.value
        _isTetrisEnabled.value = next
        if (next) {
            refreshTetrisBoard()
        }
    }

    fun refreshTetrisBoard(languageCode: String? = activeSessionTargetLanguage.value) {
        val resolvedLang = LanguageCatalog.normalizeToBcp47(languageCode) ?: targetLanguage.value ?: return
        viewModelScope.launch {
            try {
                vocabTetrisRepository.loadOrCreateBoard(resolvedLang, _tetrisBoardSize.value)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.STORAGE_SECURITY,
                    code = "ERR-TETRIS-REFRESH",
                    operation = "BaseViewModel.refreshTetrisBoard",
                    throwable = e,
                    userMessage = "Não foi possível carregar o tabuleiro do Tetris."
                )
            }
        }
    }

    fun recordTetrisPracticeFromText(text: String, languageCode: String? = activeSessionTargetLanguage.value) {
        val tokens = VocabTetrisEngine.extractNormalizedWords(text)
        if (tokens.isEmpty()) return
        val resolvedLang = LanguageCatalog.normalizeToBcp47(languageCode) ?: targetLanguage.value ?: return
        viewModelScope.launch {
            try {
                vocabTetrisRepository.recordPracticeWords(tokens, resolvedLang, _tetrisBoardSize.value)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.STORAGE_SECURITY,
                    code = "ERR-TETRIS-RECORD",
                    operation = "BaseViewModel.recordTetrisPracticeFromText",
                    throwable = e,
                    userMessage = "Não foi possível atualizar progresso das palavras no Tetris."
                )
            }
        }
    }

    fun recordTetrisPracticeFromLemmaId(lemmaId: String) {
        val item = lemmas.value.firstOrNull { it.id == lemmaId } ?: return
        recordTetrisPracticeFromText(item.lemma, item.language)
    }

    fun setWritingPracticeMode(mode: WritingPracticeMode) {
        _writingPracticeMode.value = mode
        UiPreferencesRepository.saveWritingPracticeMode(getApplication(), mode)
    }

    fun setTetrisBoardSize(size: TetrisBoardSize) {
        _tetrisBoardSize.value = size
        UiPreferencesRepository.saveTetrisBoardSize(getApplication(), size)
        if (_isTetrisEnabled.value) {
            refreshTetrisBoard()
        }
    }

    fun setTetrisBackgroundStyle(style: TetrisBackgroundStyle) {
        _tetrisBackgroundStyle.value = style
        UiPreferencesRepository.saveTetrisBackgroundStyle(getApplication(), style)
    }

    fun setTetrisFadeEnabled(enabled: Boolean) {
        _tetrisFadeEnabled.value = enabled
        UiPreferencesRepository.saveTetrisFadeEnabled(getApplication(), enabled)
    }

    fun setTetrisLiquidGravityEnabled(enabled: Boolean) {
        _tetrisLiquidGravityEnabled.value = enabled
        UiPreferencesRepository.saveTetrisLiquidGravityEnabled(getApplication(), enabled)
    }

    fun setAudioWordHighlightEnabled(enabled: Boolean) {
        _audioWordHighlightEnabled.value = enabled
        UiPreferencesRepository.saveAudioWordHighlightEnabled(getApplication(), enabled)
    }

    fun addStudyLanguage(isoCode: String) {
        val next = userLanguageProfileRepository.addBuiltInLanguage(isoCode)
        val active = next.activeLanguageCode
        if (targetLanguage.value == null && active != null) {
            setTargetLanguage(active)
        }
    }

    fun selectActiveStudyLanguage(isoCode: String) {
        val next = userLanguageProfileRepository.setActiveLanguage(isoCode)
        val activeBcp47 = next.activeLanguageCode ?: return
        viewModelScope.launch {
            try {
                studyLanguageSettings.setTargetLanguage(activeBcp47)
                chatRepository.ensureDefaultConversaExists(activeBcp47)
                if (_isTetrisEnabled.value) {
                    vocabTetrisRepository.loadOrCreateBoard(activeBcp47, _tetrisBoardSize.value)
                }
                com.example.widget.LexiDueCardsWidgetProvider.requestRefresh(getApplication())
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.STORAGE_SECURITY,
                    code = "ERR-LANG-SELECT",
                    operation = "BaseViewModel.selectActiveStudyLanguage",
                    throwable = e,
                    userMessage = "Não foi possível atualizar o idioma ativo de estudo."
                )
            }
        }
    }

    fun removeStudyLanguage(isoCode: String, wipeVocabulary: Boolean) {
        val prevActive = userLanguagesState.value.activeLanguageCode
        val targetNorm = LanguageCatalog.normalizeToBcp47(isoCode) ?: isoCode
        val removed = userLanguageProfileRepository.removeLanguage(targetNorm)
        if (!removed) return
        val nextActive = userLanguagesState.value.activeLanguageCode
        viewModelScope.launch {
            try {
                if (wipeVocabulary) {
                    repository.deleteVocabularyForLanguage(targetNorm)
                }
                if (nextActive != null && nextActive != prevActive) {
                    studyLanguageSettings.setTargetLanguage(nextActive)
                    chatRepository.ensureDefaultConversaExists(nextActive)
                    com.example.widget.LexiDueCardsWidgetProvider.requestRefresh(getApplication())
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.STORAGE_SECURITY,
                    code = "ERR-LANG-REMOVE",
                    operation = "BaseViewModel.removeStudyLanguage",
                    throwable = e,
                    userMessage = "Não foi possível concluir a remoção do idioma."
                )
            }
        }
    }

    fun saveCustomStudyLanguage(
        displayName: String,
        nativeName: String,
        bcp47Locale: String,
        digitalInkTag: String = bcp47Locale,
        pedagogicalDirective: String = "",
        flagEmoji: String = "🌐"
    ): Result<CustomLanguageProfile> {
        val res = userLanguageProfileRepository.saveCustomLanguage(
            displayName = displayName,
            nativeName = nativeName,
            bcp47Locale = bcp47Locale,
            digitalInkTag = digitalInkTag,
            pedagogicalDirective = pedagogicalDirective,
            flagEmoji = flagEmoji
        )
        res.onSuccess { profile ->
            viewModelScope.launch {
                try {
                    studyLanguageSettings.setTargetLanguage(profile.bcp47Locale)
                    chatRepository.ensureDefaultConversaExists(profile.bcp47Locale)
                    com.example.widget.LexiDueCardsWidgetProvider.requestRefresh(getApplication())
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    com.example.data.diagnostics.AppErrorReporter.report(
                        domain = com.example.data.diagnostics.ErrorDomain.STORAGE_SECURITY,
                        code = "ERR-LANG-CUSTOM-ACTIVATE",
                        operation = "BaseViewModel.saveCustomStudyLanguage",
                        throwable = e,
                        userMessage = "Idioma salvo, mas não foi possível aplicá-lo à sessão aberta."
                    )
                }
            }
        }
        return res
    }

    fun generateCustomLanguageDirectiveWithAi(
        languageName: String,
        bcp47Locale: String,
        onResult: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val res = llmManager.generateLanguageProfileWithAi(
                    languageName = languageName,
                    bcp47Locale = bcp47Locale,
                    config = llmConfig.value
                )
                onResult(res)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.LLM_CLOUD,
                    code = "ERR-LANG-AI-DIRECTIVE",
                    operation = "BaseViewModel.generateCustomLanguageDirectiveWithAi",
                    throwable = e,
                    userMessage = "Não foi possível gerar diretiva com a IA."
                )
                onResult(Result.failure(e))
            }
        }
    }

    fun setNavStyle(style: com.example.data.NavStyle) {
        _navStyle.value = style
        com.example.data.UiPreferencesRepository.saveNavStyle(getApplication(), style)
    }

    fun setDrawerPluginsLayout(layout: com.example.data.DrawerPluginsLayout) {
        _drawerPluginsLayout.value = layout
        UiPreferencesRepository.saveDrawerPluginsLayout(getApplication(), layout)
    }

    fun setDrawerCollapsed(collapsed: Boolean) {
        _isDrawerCollapsed.value = collapsed
        com.example.data.UiPreferencesRepository.saveDrawerCollapsed(getApplication(), collapsed)
    }

    fun toggleDrawerCollapsed() {
        setDrawerCollapsed(!_isDrawerCollapsed.value)
    }

    // 3c. Busca de conversas no Drawer com debounce de 250 ms (E44)
    private val _drawerSearchQuery = MutableStateFlow("")
    val drawerSearchQuery: StateFlow<String> = _drawerSearchQuery.asStateFlow()

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    val drawerSearchResultIds: StateFlow<List<String>?> = _drawerSearchQuery
        .debounce(250L)
        .flatMapLatest { query ->
            if (query.isBlank()) {
                flowOf<List<String>?>(null)
            } else {
                flow<List<String>?> {
                    emit(chatRepository.searchConversaIds(query))
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val favoriteConversationIdsFlow: StateFlow<Set<String>> = chatRepository.favoriteConversationIdsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptySet()
        )

    val favoriteMessagesFlow: StateFlow<List<com.example.data.local.MessageSearchHit>> =
        chatRepository.favoriteMessagesFlow
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    fun toggleMessageFavorite(messageId: String) {
        viewModelScope.launch {
            chatRepository.toggleMessageFavorite(messageId)
        }
    }

    fun reportAiMessage(aiMsgId: String, reason: String) {
        viewModelScope.launch {
            chatRepository.reportAiMessage(aiMsgId, reason)
            _lastFallbackNotice.value = "Obrigado. A resposta foi marcada para revisão."
        }
    }

    fun updateDrawerSearchQuery(query: String) {
        _drawerSearchQuery.value = query
    }

    fun clearDrawerSearch() {
        _drawerSearchQuery.value = ""
    }

    private val _importUiState = MutableStateFlow<ImportUiState>(ImportUiState.Idle)
    val importUiState: StateFlow<ImportUiState> = _importUiState.asStateFlow()

    fun clearImportUiState() {
        _importUiState.value = ImportUiState.Idle
    }

    // 4. LLM Configuration State & Persistence (delegado ao LlmSettingsRepository - ADR 0012)
    private fun loadSavedLlmConfig(): LLMConfig {
        val defaultGeminiKey = try {
            val key = if (BuildConfig.DEBUG) BuildConfig.GEMINI_API_KEY else ""
            if (key != "MY_GEMINI_API_KEY") key else ""
        } catch (_: Exception) {
            ""
        }
        val persisted = LlmSettingsRepository.load(getApplication())
        val resolved = if (persisted != null) {
            if (persisted.geminiApiKey.isBlank() && defaultGeminiKey.isNotBlank()) {
                persisted.copy(geminiApiKey = defaultGeminiKey)
            } else {
                persisted
            }
        } else {
            LLMConfig(
                provider = if (defaultGeminiKey.isNotBlank()) LLMProvider.GEMINI else LLMProvider.NATIVE,
                geminiApiKey = defaultGeminiKey
            )
        }
        LLMManager.latestObservedConfig = resolved
        return resolved
    }

    private fun persistLlmConfig(cfg: LLMConfig) {
        LLMManager.latestObservedConfig = cfg
        LlmSettingsRepository.save(getApplication(), cfg)
    }

    private val _llmConfig = MutableStateFlow(loadSavedLlmConfig())
    val llmConfig: StateFlow<LLMConfig> = _llmConfig.asStateFlow()

    // 4b. Study Rhythm & Gentle Retention (ADR 0017 / Onda UX-3 + E43 RF-96)
    val studyRhythmRepository = com.example.data.StudyRhythmRepository(application)
    val studyRhythm: StateFlow<com.example.data.StudyRhythmSnapshot> = studyRhythmRepository.snapshot

    // 4b-bis. Ponte de Estudo em LLM Externa (E52 / RF-133..136)
    val externalLlmSyncManager = ExternalLlmSyncManager(
        context = application,
        db = db,
        vocabularyRepository = repository,
        chatRepository = chatRepository,
        vocabTetrisRepository = vocabTetrisRepository,
        studyRhythmRepository = studyRhythmRepository
    )

    // 4c. Acessibilidade Sensorial, Rascunho Local & Conectividade (E43 RF-93..RF-95)
    val uxSensoryPrefsRepository = com.example.ui.ux.UxSensoryPrefsRepository(application)
    val uxSensoryPrefs: StateFlow<com.example.ui.ux.UxSensoryPrefs> = uxSensoryPrefsRepository.state
    val chatDraftStore = com.example.ui.ux.ChatDraftStore(application)
    private val connectivityObserver = com.example.ui.ux.ConnectivityStatusObserver(application)
    val isDeviceOnline: StateFlow<Boolean> = connectivityObserver.isOnline

    private var activeGenerationJob: Job? = null
    private val _excludeDocumentFromNextTurn = MutableStateFlow(false)
    val excludeDocumentFromNextTurn: StateFlow<Boolean> = _excludeDocumentFromNextTurn.asStateFlow()

    private val _chatLanguageMismatchNotice = MutableStateFlow<ChatLanguageMismatchNotice?>(null)
    val chatLanguageMismatchNotice: StateFlow<ChatLanguageMismatchNotice?> = _chatLanguageMismatchNotice.asStateFlow()

    fun dismissChatLanguageMismatchNotice() {
        _chatLanguageMismatchNotice.value = null
    }

    private val _lastCorrelationId = MutableStateFlow<String?>(null)
    val lastCorrelationId: StateFlow<String?> = _lastCorrelationId.asStateFlow()

    fun updateDailyWordGoal(goal: Int) {
        studyRhythmRepository.setDailyWordGoal(goal)
    }

    fun updateDailyReminderEnabled(enabled: Boolean) {
        studyRhythmRepository.setReminderEnabled(enabled)
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        studyRhythmRepository.setQuietHoursEnabled(enabled)
    }

    fun setReducedMotionOverride(override: Boolean?) {
        uxSensoryPrefsRepository.setReducedMotionOverride(override)
    }

    fun setHapticsEnabled(enabled: Boolean) {
        uxSensoryPrefsRepository.setHapticsEnabled(enabled)
    }

    fun toggleExcludeDocumentFromNextTurn() {
        _excludeDocumentFromNextTurn.update { !it }
    }

    fun getChatDraft(conversaId: String): String = chatDraftStore.getDraft(conversaId)

    fun saveChatDraft(conversaId: String, text: String) {
        chatDraftStore.saveDraft(conversaId, text)
    }

    fun clearChatDraft(conversaId: String) {
        chatDraftStore.clearDraft(conversaId)
    }

    override fun onCleared() {
        super.onCleared()
        // A central de tarefas vive pelo processo inteiro, mas os "tentar de novo" registrados por
        // runTrackedTask capturam o viewModelScope deste VM (já cancelado): descarta-os.
        backgroundTaskCenter.revokeRetries(this)
        connectivityObserver.stop()
        chatRepository.close()
        repository.close()
    }

    internal fun clearForTest() {
        onCleared()
        viewModelScope.cancel()
    }

    // Dynamic Gemini Models state (SWR com TTL — E41 / RF-84)
    private val swrPrefs by lazy {
        getApplication<Application>().getSharedPreferences(SWR_PREFS_NAME, android.content.Context.MODE_PRIVATE)
    }
    private val _availableGeminiModels = MutableStateFlow(
        loadCachedGeminiModelsSwr() ?: llmManager.defaultGeminiModels
    )
    val availableGeminiModels: StateFlow<List<String>> = _availableGeminiModels.asStateFlow()

    internal fun loadCachedGeminiModelsSwr(): List<String>? {
        val raw = swrPrefs.getString(KEY_GEMINI_MODELS_SWR_JSON, null) ?: return null
        return com.example.data.diagnostics.AppErrorReporter.runCatchingReported(
            domain = com.example.data.diagnostics.ErrorDomain.LLM_CLOUD,
            code = "ERR-SWR-CACHE-PARSE",
            operation = "BaseViewModel.loadCachedGeminiModelsSwr",
            userMessage = "Cache local de modelos Gemini corrompido; ignorando entrada.",
            severity = com.example.data.diagnostics.ErrorSeverity.WARN
        ) {
            val arr = JSONArray(raw)
            List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    internal fun saveCachedGeminiModelsSwr(models: List<String>, nowMs: Long = System.currentTimeMillis()) {
        val clean = models.filter { it.isNotBlank() }.distinct()
        if (clean.isEmpty()) return
        com.example.data.diagnostics.AppErrorReporter.runCatchingReported(
            domain = com.example.data.diagnostics.ErrorDomain.LLM_CLOUD,
            code = "ERR-SWR-CACHE-WRITE",
            operation = "BaseViewModel.saveCachedGeminiModelsSwr",
            userMessage = "Falha ao salvar lista de modelos Gemini em cache local.",
            severity = com.example.data.diagnostics.ErrorSeverity.WARN
        ) {
            val arr = JSONArray()
            clean.forEach { arr.put(it) }
            swrPrefs.edit()
                .putString(KEY_GEMINI_MODELS_SWR_JSON, arr.toString())
                .putLong(KEY_GEMINI_MODELS_SWR_TS, nowMs)
                .apply()
        }
    }

    internal fun isGeminiModelsSwrExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
        val ts = swrPrefs.getLong(KEY_GEMINI_MODELS_SWR_TS, 0L)
        val hasCached = !swrPrefs.getString(KEY_GEMINI_MODELS_SWR_JSON, null).isNullOrBlank()
        return !hasCached || ts <= 0L || (nowMs - ts) > GEMINI_MODELS_SWR_TTL_MS
    }

    private val _isFetchingModels = MutableStateFlow(false)
    val isFetchingModels: StateFlow<Boolean> = _isFetchingModels.asStateFlow()

    private val _geminiConnectionState = MutableStateFlow(
        GeminiConnectionState(
            isConnected = _llmConfig.value.geminiApiKey.isNotBlank() &&
                _llmConfig.value.provider == LLMProvider.GEMINI,
            statusMessage = if (_llmConfig.value.geminiApiKey.isNotBlank() &&
                _llmConfig.value.provider == LLMProvider.GEMINI
            ) {
                "Configurado • ${_llmConfig.value.geminiSelectedModel}"
            } else {
                null
            }
        )
    )
    val geminiConnectionState: StateFlow<GeminiConnectionState> = _geminiConnectionState.asStateFlow()

    private val _autoDetectState = MutableStateFlow(AutoDetectUiState())
    val autoDetectState: StateFlow<AutoDetectUiState> = _autoDetectState.asStateFlow()

    private val _customAvailableModels = MutableStateFlow<List<String>>(emptyList())
    val customAvailableModels: StateFlow<List<String>> = _customAvailableModels.asStateFlow()

    // 5. Room Database Lemmas Flow
    val lemmas: StateFlow<List<LemmaItem>> = repository.lemmasFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // 5b. Extracted Words vs Actually Learned Words
    val extractedWords: StateFlow<List<String>> = lemmas.map { list ->
        list.map { it.lemma }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    // Palavras que o estudante realmente APRENDEU (3 usos coerentes em >= 2 dias distintos)
    val learnedWords: StateFlow<List<String>> = chatRepository.palavrasAprendidasFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val learnedWordsCount: StateFlow<Int> = chatRepository.countPalavrasAprendidasState

    val activeDocumentName: StateFlow<String> = repository.activeDocumentName

    // 6. Conversas & Histórico Isolado com Contexto
    val conversas: StateFlow<List<com.example.data.local.Conversa>> = chatRepository.conversasFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val activeConversaId: StateFlow<String> = chatRepository.activeConversaId

    val activeConversaDocumentos: StateFlow<List<com.example.data.local.Documento>> = chatRepository.activeConversaDocumentos
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allDocuments: StateFlow<List<com.example.data.local.Documento>> = repository.allDocumentos
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allReusableDocuments: StateFlow<List<com.example.data.local.Documento>> = repository.allDocumentosAllLanguages
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _optimisticUserMessages = MutableStateFlow<List<Pair<String, ChatMessage>>>(emptyList())

    val messages: StateFlow<List<ChatMessage>> = combine(
        chatRepository.activeMensagensFlow,
        activeConversaId,
        _optimisticUserMessages
    ) { persisted, convId, optimistic ->
        mergeOptimisticMessages(
            persistedMessages = persisted,
            activeConversaId = convId,
            optimisticPairs = optimistic
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val errosRecorrentes: StateFlow<List<com.example.data.local.RegraErroRecorrenteDto>> = chatRepository.errosRecorrentesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val postTurnSrsCard: StateFlow<LemmaItem?> = chatRepository.postTurnSrsCard
    val preloadedSuggestedWord: StateFlow<String?> = chatRepository.preloadedSuggestedWord

    private val _srsReviewFeedback = MutableStateFlow<String?>(null)
    val srsReviewFeedback: StateFlow<String?> = _srsReviewFeedback.asStateFlow()

    private val _chatTurnError = MutableStateFlow<com.example.model.ChatTurnError?>(null)
    val chatTurnError: StateFlow<com.example.model.ChatTurnError?> = _chatTurnError.asStateFlow()

    /** C6: erro do turno só da conversa ativa (erro sem `conversaId` é tratado como global). */
    val chatTurnErrorForActiveConversa: StateFlow<com.example.model.ChatTurnError?> = combine(
        _chatTurnError,
        activeConversaId
    ) { err, convId ->
        err?.takeIf { it.conversaId == null || it.conversaId == convId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // C13: ao voltar a ficar online depois de um erro Offline, reenvia o turno uma única vez.
    @Volatile
    private var offlineAutoRetryArmed = false

    init {
        viewModelScope.launch {
            isDeviceOnline.drop(1).filter { it }.collect {
                val err = _chatTurnError.value
                if (offlineAutoRetryArmed && err != null && err.diagnosticCode == "ERR-LLM-OFFLINE" && !_isGenerating.value) {
                    offlineAutoRetryArmed = false
                    retryLastTurn()
                }
            }
        }
    }

    fun reviewPostTurnSrsCard(lemmaId: String, rating: Int) {
        val lemmaName = postTurnSrsCard.value?.lemma.orEmpty()
        viewModelScope.launch {
            val nextDays = chatRepository.reviewPostTurnSrsCard(lemmaId, rating)
            val intervalLabel = com.example.data.ChatRepository.formatSrsIntervalLabel(nextDays)
            _srsReviewFeedback.value = if (lemmaName.isNotBlank()) {
                "✓ Revisado: $intervalLabel ($lemmaName)"
            } else {
                "✓ Revisado: $intervalLabel"
            }
        }
    }

    fun dismissPostTurnSrsCard() {
        chatRepository.dismissPostTurnSrsCard()
    }

    fun clearSrsReviewFeedback() {
        _srsReviewFeedback.value = null
    }

    fun consumePreloadedWord() {
        chatRepository.preloadWordForChatPractice(null)
    }

    fun practiceWordInChat(word: String) {
        chatRepository.preloadWordForChatPractice(word)
        _activeTab.value = 1
    }

    fun practiceCardInChatWithReturn(cardId: String, word: String) {
        dailySessionRepository.setReturnToCardId(cardId)
        practiceWordInChat(word)
    }

    fun returnToFlashcard(cardId: String) {
        dailySessionRepository.clearReturnToCardId()
        _fsrsInitialCardIdOverride.value = cardId.takeIf { it.isNotBlank() }
        pluginManager.openPluginWorkspace(com.example.data.PluginRegistry.PLUGIN_FLASHCARDS)
    }

    fun startOrResumeDailySession() {
        val lang = targetLanguage.value ?: return
        val lemmas = repository.lemmasState.value
        val now = System.currentTimeMillis()
        val hasDue = lemmas.any { !it.isSuspended && !it.isIgnored && it.retentionState >= 1 && it.dueAt <= now }
        val difficult = lemmas
            .filter { it.isDifficult || it.lapses > 0 }
            .sortedByDescending { it.lapses }
            .take(5)
            .map { it.lemma }
        val updated = dailySessionRepository.startOrResume(lang, difficult, hasDue)
        when (updated.step) {
            com.example.core.study.DailySessionStep.REVIEW_DUE -> {
                _fsrsInitialFilterOverride.value = "Revisão Devida"
                pluginManager.openPluginWorkspace(com.example.data.PluginRegistry.PLUGIN_FLASHCARDS)
            }
            com.example.core.study.DailySessionStep.CHAT_PRACTICE -> {
                updated.difficultLemmas.firstOrNull()?.let { chatRepository.preloadWordForChatPractice(it) }
                _activeTab.value = 1
            }
            com.example.core.study.DailySessionStep.SUMMARY_SAVE ->
                _activeTab.value = 1
            else -> Unit
        }
    }

    fun skipDailySessionStep() {
        val lang = targetLanguage.value ?: return
        val updated = dailySessionRepository.skipCurrentStep(lang)
        if (updated.step == com.example.core.study.DailySessionStep.CHAT_PRACTICE) {
            updated.difficultLemmas.firstOrNull()?.let { chatRepository.preloadWordForChatPractice(it) }
            _activeTab.value = 1
        }
    }

    // 3e. Cards Enriquecidos + Balão-Gota PT-BR (E50 / E60) e slot de prática na Escrita
    @Immutable
    data class WordCardRequest(
        val word: String,
        val languageCode: String,
        val lemmaItem: LemmaItem? = null
    )

    @Immutable
    data class WordDropRequest(
        val word: String,
        val languageCode: String,
        val sentenceContext: String = "",
        val bonusTranslationHint: String = "",
        val lemmaItem: LemmaItem? = null
    )

    private val wordCardEnrichmentService = WordCardEnrichmentService(
        dao = com.example.data.local.LexiCageDatabase.getInstance(application).wordCardCacheDao(),
        aiFetcher = { word, languageCode, nativeLanguageCode, posHint, supportsConjugation ->
            llmManager.enrichWordCardJson(
                word = word,
                languageCode = languageCode,
                nativeLanguageCode = nativeLanguageCode,
                posHint = posHint,
                supportsConjugationTable = supportsConjugation,
                config = llmConfig.value
            )
        },
        contextualAiFetcher = { word, languageCode, nativeLanguageCode, posHint, supportsConjugation, sentenceContext ->
            llmManager.enrichWordCardJson(
                word = word,
                languageCode = languageCode,
                nativeLanguageCode = nativeLanguageCode,
                posHint = posHint,
                supportsConjugationTable = supportsConjugation,
                sentenceContext = sentenceContext,
                config = llmConfig.value
            )
        }
    )

    private val _activeWordCardRequest = MutableStateFlow<WordCardRequest?>(null)
    val activeWordCardRequest: StateFlow<WordCardRequest?> = _activeWordCardRequest.asStateFlow()

    private val _activeWordCardState = MutableStateFlow<EnrichedWordCardUiState?>(null)
    val activeWordCardState: StateFlow<EnrichedWordCardUiState?> = _activeWordCardState.asStateFlow()

    private val _activeWordDropRequest = MutableStateFlow<WordDropRequest?>(null)
    val activeWordDropRequest: StateFlow<WordDropRequest?> = _activeWordDropRequest.asStateFlow()

    private val _activeWordDropState = MutableStateFlow<EnrichedWordCardUiState?>(null)
    val activeWordDropState: StateFlow<EnrichedWordCardUiState?> = _activeWordDropState.asStateFlow()

    private val _preloadedWritingWord = MutableStateFlow<String?>(null)
    val preloadedWritingWord: StateFlow<String?> = _preloadedWritingWord.asStateFlow()

    fun openEnrichedWordCard(
        word: String,
        languageCode: String? = activeSessionTargetLanguage.value,
        lemmaItem: LemmaItem? = null,
        forceRefresh: Boolean = false
    ) {
        val cleanWord = word.trim()
        if (cleanWord.isBlank()) return
        val effectiveLemma = lemmaItem ?: lemmas.value.firstOrNull {
            it.lemma.equals(cleanWord, ignoreCase = true)
        }
        val resolvedLang = LanguageCatalog.normalizeToBcp47(effectiveLemma?.language ?: languageCode)
            ?: targetLanguage.value
            ?: languageCode?.trim()?.takeIf { it.isNotBlank() }
            ?: return
        val req = WordCardRequest(
            word = cleanWord,
            languageCode = resolvedLang,
            lemmaItem = effectiveLemma
        )
        _activeWordCardRequest.value = req
        _activeWordCardState.value = EnrichedWordCardUiState.Loading(cleanWord)
        viewModelScope.launch {
            try {
                val nativeCode = _language.value.name.lowercase()
                val allowCloud = isDeviceOnline.value && llmConfig.value.provider != LLMProvider.NATIVE
                // Enriquecimento lento (IA) aparece no sheet "Tarefas"; cache/fallback local
                // instantâneo termina antes do atraso e não gera ruído.
                val nextState = runTrackedTask<EnrichedWordCardUiState>(
                    taskId = wordCardEnrichmentTaskId(req.languageCode, cleanWord),
                    title = I18n.formatOr("task_word_card_title", "Card de \"$cleanWord\"", cleanWord),
                    initialDetail = if (allowCloud) {
                        I18n.tOr("task_word_card_enriching", "Enriquecendo com IA…")
                    } else {
                        I18n.tOr("task_word_card_local", "Montando card local…")
                    },
                    cancellable = false,
                    revealAfterMs = WORD_CARD_TASK_REVEAL_DELAY_MS,
                    onRetry = {
                        openEnrichedWordCard(
                            word = cleanWord,
                            languageCode = req.languageCode,
                            lemmaItem = effectiveLemma,
                            forceRefresh = true
                        )
                    },
                    successDetail = { I18n.tOr("task_word_card_ready", "Card pronto") },
                    failureMessage = { state -> (state as? EnrichedWordCardUiState.Error)?.message }
                ) {
                    wordCardEnrichmentService.getOrEnrich(
                        word = cleanWord,
                        languageCode = req.languageCode,
                        nativeLanguageCode = nativeCode,
                        lemmaId = effectiveLemma?.id,
                        posHint = effectiveLemma?.pos.orEmpty(),
                        translationHint = effectiveLemma?.translation.orEmpty(),
                        exampleHint = effectiveLemma?.exampleSentence.orEmpty(),
                        forceRefresh = forceRefresh,
                        allowCloudFetch = allowCloud
                    )
                }
                if (_activeWordCardRequest.value?.word == cleanWord) {
                    _activeWordCardState.value = nextState
                }
                if (nextState is EnrichedWordCardUiState.Loaded &&
                    nextState.needsBackgroundPtBrRefresh &&
                    allowCloud
                ) {
                    launch {
                        val refreshed = runCatching {
                            wordCardEnrichmentService.getOrEnrich(
                                word = cleanWord,
                                languageCode = req.languageCode,
                                nativeLanguageCode = nativeCode,
                                lemmaId = effectiveLemma?.id,
                                posHint = effectiveLemma?.pos.orEmpty(),
                                translationHint = effectiveLemma?.translation.orEmpty(),
                                exampleHint = effectiveLemma?.exampleSentence.orEmpty(),
                                forceRefresh = true,
                                allowCloudFetch = true
                            )
                        }.getOrNull()
                        if (refreshed is EnrichedWordCardUiState.Loaded &&
                            refreshed.card.pronunciationPtBr.isNotBlank() &&
                            _activeWordCardRequest.value?.word == cleanWord
                        ) {
                            _activeWordCardState.value = refreshed
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.LLM_CLOUD,
                    code = "ERR-WORDCARD-OPEN",
                    operation = "BaseViewModel.openEnrichedWordCard($cleanWord)",
                    throwable = e,
                    userMessage = "Não foi possível abrir o card enriquecido."
                )
                if (_activeWordCardRequest.value?.word == cleanWord) {
                    _activeWordCardState.value = EnrichedWordCardUiState.Error(
                        word = cleanWord,
                        message = e.message ?: "Erro ao carregar card.",
                        fallbackCard = WordCardEnrichmentService.buildLocalFallbackCard(
                            word = cleanWord,
                            languageCode = req.languageCode,
                            translationHint = effectiveLemma?.translation.orEmpty(),
                            exampleHint = effectiveLemma?.exampleSentence.orEmpty()
                        )
                    )
                }
            }
        }
    }

    fun dismissEnrichedWordCard() {
        _activeWordCardRequest.value = null
        _activeWordCardState.value = null
    }

    /**
     * Abre o balão-gota no Chat (E60 / RF-205..RF-209):
     * - Cache `0ms`; 1ª consulta envia a frase como pista contextual.
     * - Modo offline/nativo (`1B–1.7B`) usa fallback determinístico instantâneo sem acionar o modelo local.
     * - Cards antigos sem `pronunciationPtBr` abrem instantaneamente com estimativa local e atualizam em background.
     */
    fun openWordDrop(
        word: String,
        languageCode: String? = activeSessionTargetLanguage.value,
        sentenceContext: String = "",
        bonusTranslationHint: String = "",
        isDeviceOnline: Boolean = this.isDeviceOnline.value,
        forceRefresh: Boolean = false
    ) {
        val cleanWord = word.trim()
        if (cleanWord.isBlank()) return
        val effectiveLemma = lemmas.value.firstOrNull {
            it.lemma.equals(cleanWord, ignoreCase = true)
        }
        val resolvedLang = LanguageCatalog.normalizeToBcp47(effectiveLemma?.language ?: languageCode)
            ?: targetLanguage.value
            ?: languageCode?.trim()?.takeIf { it.isNotBlank() }
            ?: return
        val req = WordDropRequest(
            word = cleanWord,
            languageCode = resolvedLang,
            sentenceContext = sentenceContext.trim(),
            bonusTranslationHint = bonusTranslationHint.trim(),
            lemmaItem = effectiveLemma
        )
        _activeWordDropRequest.value = req
        _activeWordDropState.value = EnrichedWordCardUiState.Loading(cleanWord)
        viewModelScope.launch {
            try {
                val nativeCode = _language.value.name.lowercase()
                val allowCloud = isDeviceOnline && llmConfig.value.provider != LLMProvider.NATIVE
                val translationHint = req.bonusTranslationHint.ifBlank { effectiveLemma?.translation.orEmpty() }
                val exampleHint = req.sentenceContext.ifBlank { effectiveLemma?.exampleSentence.orEmpty() }
                val nextState = wordCardEnrichmentService.getOrEnrich(
                    word = cleanWord,
                    languageCode = req.languageCode,
                    nativeLanguageCode = nativeCode,
                    lemmaId = effectiveLemma?.id,
                    posHint = effectiveLemma?.pos.orEmpty(),
                    translationHint = translationHint,
                    exampleHint = exampleHint,
                    forceRefresh = forceRefresh,
                    sentenceContext = req.sentenceContext,
                    allowCloudFetch = allowCloud
                )
                if (_activeWordDropRequest.value?.word == cleanWord) {
                    _activeWordDropState.value = nextState
                }
                if (nextState is EnrichedWordCardUiState.Loaded &&
                    nextState.needsBackgroundPtBrRefresh &&
                    allowCloud
                ) {
                    launch {
                        val refreshed = runCatching {
                            wordCardEnrichmentService.getOrEnrich(
                                word = cleanWord,
                                languageCode = req.languageCode,
                                nativeLanguageCode = nativeCode,
                                lemmaId = effectiveLemma?.id,
                                posHint = effectiveLemma?.pos.orEmpty(),
                                translationHint = translationHint,
                                exampleHint = exampleHint,
                                forceRefresh = true,
                                sentenceContext = req.sentenceContext,
                                allowCloudFetch = true
                            )
                        }.getOrNull()
                        if (refreshed is EnrichedWordCardUiState.Loaded &&
                            refreshed.card.pronunciationPtBr.isNotBlank() &&
                            _activeWordDropRequest.value?.word == cleanWord
                        ) {
                            _activeWordDropState.value = refreshed
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.LLM_CLOUD,
                    code = "ERR-WORDDROP-OPEN",
                    operation = "BaseViewModel.openWordDrop($cleanWord)",
                    throwable = e,
                    userMessage = "Não foi possível carregar detalhes da palavra."
                )
                if (_activeWordDropRequest.value?.word == cleanWord) {
                    _activeWordDropState.value = EnrichedWordCardUiState.Error(
                        word = cleanWord,
                        message = e.message ?: "Erro ao carregar palavra.",
                        fallbackCard = WordCardEnrichmentService.buildLocalFallbackCard(
                            word = cleanWord,
                            languageCode = req.languageCode,
                            translationHint = req.bonusTranslationHint.ifBlank { effectiveLemma?.translation.orEmpty() },
                            exampleHint = req.sentenceContext.ifBlank { effectiveLemma?.exampleSentence.orEmpty() }
                        )
                    )
                }
            }
        }
    }

    fun dismissWordDrop() {
        _activeWordDropRequest.value = null
        _activeWordDropState.value = null
    }

    fun refreshWordDropWithAi(isDeviceOnline: Boolean = this.isDeviceOnline.value) {
        val current = _activeWordDropRequest.value ?: return
        openWordDrop(
            word = current.word,
            languageCode = current.languageCode,
            sentenceContext = current.sentenceContext,
            bonusTranslationHint = current.bonusTranslationHint,
            isDeviceOnline = isDeviceOnline,
            forceRefresh = true
        )
    }

    fun promoteWordDropToFullCard() {
        val currentReq = _activeWordDropRequest.value
        val currentState = _activeWordDropState.value
        if (currentReq != null && currentState != null) {
            _activeWordCardRequest.value = WordCardRequest(
                word = currentReq.word,
                languageCode = currentReq.languageCode,
                lemmaItem = currentReq.lemmaItem
            )
            _activeWordCardState.value = currentState
            dismissWordDrop()
        } else if (currentReq != null) {
            dismissWordDrop()
            openEnrichedWordCard(
                word = currentReq.word,
                languageCode = currentReq.languageCode,
                lemmaItem = currentReq.lemmaItem
            )
        }
    }

    fun practiceWordInWriting(word: String) {
        val clean = word.trim()
        if (clean.isBlank()) return
        _preloadedWritingWord.value = clean
        _activeTab.value = 2
    }

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _streamingReplyText = MutableStateFlow<String?>(null)
    val streamingReplyText: StateFlow<String?> = _streamingReplyText.asStateFlow()

    /** C6: conversa dona do turno em geração (`null` fora de geração). */
    private val _generationConversaId = MutableStateFlow<String?>(null)
    val generationConversaId: StateFlow<String?> = _generationConversaId.asStateFlow()

    /** C6: `isGenerating` restrito à conversa ativa — trocar de conversa não mostra "digitando" alheio. */
    val isGeneratingInActiveConversa: StateFlow<Boolean> = combine(
        _isGenerating,
        _generationConversaId,
        activeConversaId
    ) { generating, genConv, active ->
        generating && (genConv == null || genConv == active)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /** C6: streaming visível só na conversa que o originou. */
    val streamingReplyTextForActiveConversa: StateFlow<String?> = combine(
        _streamingReplyText,
        _generationConversaId,
        activeConversaId
    ) { text, genConv, active ->
        text?.takeIf { genConv == null || genConv == active }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Instante do último "Parar" (C7): data do balão parcial salvo depois do cancelamento. */
    @Volatile
    private var stopRequestedAtMs: Long? = null

    // --- Etapa da geração, tok/s e cancelamento com prazo (groundwork UX/LLM) ------------------

    private val _generationPhase = MutableStateFlow(GenerationPhase.IDLE)

    /** Etapa real do pipeline de envio do turno atual ([GenerationPhase.IDLE] fora de geração). */
    val generationPhase: StateFlow<GenerationPhase> = _generationPhase.asStateFlow()

    private val _tokensPerSecond = MutableStateFlow<Float?>(null)

    /**
     * Velocidade estimada (tok/s) do streaming do turno atual; mantém o último valor medido
     * após o fim do turno e volta a `null` no início do próximo envio.
     */
    val tokensPerSecond: StateFlow<Float?> = _tokensPerSecond.asStateFlow()

    /** Incrementado a cada turno e em reset forçado: invalida callbacks atrasados de turnos antigos. */
    private val generationSeq = java.util.concurrent.atomic.AtomicLong(0L)
    private var generationPhaseMonitorJob: Job? = null
    private var cancelDeadlineJob: Job? = null

    /** Estado por turno compartilhado entre o callback de streaming (IO) e o monitor (Main). */
    private class GenerationTurnTracker(
        val isNativeProvider: Boolean,
        val nativeCloudFallbackPossible: Boolean
    ) {
        @Volatile var latestAccumulated: String? = null
        @Volatile var hadStreamText: Boolean = false
        @Volatile var firstChunkAtMs: Long = 0L
        @Volatile var firstChunkChars: Int = 0
        @Volatile var lastTpsUpdateMs: Long = 0L
        @Volatile var sawNativeInference: Boolean = false
        @Volatile var replyHandedOff: Boolean = false
        @Volatile var finished: Boolean = false
    }

    private val nativeLlmManagerOrNull: NativeLlmManager? by lazy {
        runCatching { NativeLlmManager.getInstance(getApplication()) }.getOrNull()
    }

    private var nativeWarmUpJob: Job? = null

    /**
     * `true` enquanto o modelo on-device está sendo carregado na memória (warmup ao abrir a
     * Conversa ou 1º uso). A UI mostra "Preparando modelo..." (também refletido em
     * [GenerationPhase.LOADING_MODEL] durante um envio).
     */
    val isPreparingNativeModel: StateFlow<Boolean> =
        nativeLlmManagerOrNull?.isPreparingModel ?: MutableStateFlow(false).asStateFlow()

    // --- Central de tarefas em segundo plano ---------------------------------------------------

    val backgroundTaskCenter: BackgroundTaskCenter = BackgroundTaskCenter.global

    /** Tarefas em segundo plano (downloads de modelo, sync, enriquecimento...) para o sheet "Tarefas". */
    val backgroundTasks: StateFlow<List<TaskStatus>> = backgroundTaskCenter.tasks

    fun cancelBackgroundTask(id: String): Boolean = backgroundTaskCenter.cancel(id)

    fun retryBackgroundTask(id: String): Boolean = backgroundTaskCenter.retry(id)

    fun dismissBackgroundTask(id: String) = backgroundTaskCenter.dismiss(id)

    fun clearFinishedBackgroundTasks() = backgroundTaskCenter.clearFinished()

    /** Canal de progresso de uma tarefa acompanhada por [runTrackedTask]. */
    internal fun interface TrackedTaskProgress {
        /** [progress] em `0f..1f` (`null` = indeterminado); [detail] `null` mantém o texto atual. */
        fun report(progress: Float?, detail: String?)
    }

    /** No máximo ~4 atualizações de progresso por segundo por tarefa. */
    private val trackedTaskThrottle = com.example.ui.components.TaskProgressThrottle()

    /**
     * Executa [block] reportando-o na [backgroundTaskCenter] com o id estável [taskId].
     *
     * - Toda saída fecha a tarefa: sucesso → `finish` (ou `fail` se [failureMessage] devolver
     *   texto), exceção → `fail`, cancelamento → `cancel`; um `finally` garante que nenhuma
     *   tarefa fique "em execução" para sempre.
     * - [cancellable]: "Cancelar" no sheet cancela a coroutine que chamou esta função.
     * - [revealAfterMs] > 0: só aparece no sheet se demorar mais que isso (evita ruído em
     *   operações que costumam ser instantâneas, como cards já em cache).
     * - [failureRetryable]: para uma falha sinalizada por [failureMessage], diz se "Tentar de
     *   novo" faz sentido; `false` fecha a tarefa como FAILED sem retry (ex.: arquivo ilegível).
     * - Os callbacks ficam registrados com este ViewModel como dono: [onCleared] descarta o retry.
     */
    private suspend fun <T> runTrackedTask(
        taskId: String,
        title: String,
        initialDetail: String? = null,
        cancellable: Boolean = true,
        revealAfterMs: Long = 0L,
        onRetry: (() -> Unit)? = null,
        successDetail: (T) -> String? = { null },
        failureMessage: (T) -> String? = { null },
        failureRetryable: (T) -> Boolean = { true },
        block: suspend (TrackedTaskProgress) -> T
    ): T {
        val center = backgroundTaskCenter
        val ownerJob = kotlinx.coroutines.currentCoroutineContext()[Job]
        val registered = java.util.concurrent.atomic.AtomicBoolean(false)
        val settled = java.util.concurrent.atomic.AtomicBoolean(false)
        val lastProgress = java.util.concurrent.atomic.AtomicReference<Float?>(null)
        val lastDetail = java.util.concurrent.atomic.AtomicReference<String?>(initialDetail)
        val cancelAction: (() -> Unit)? = if (cancellable && ownerJob != null) {
            { ownerJob.cancel(CancellationException(I18n.tOr("task_canceled_by_user", "Tarefa cancelada pelo usuário"))) }
        } else {
            null
        }
        val register: () -> Unit = {
            if (!settled.get() && registered.compareAndSet(false, true)) {
                trackedTaskThrottle.reset(taskId)
                center.start(
                    title = title,
                    id = taskId,
                    progress = lastProgress.get(),
                    detail = lastDetail.get(),
                    onCancel = cancelAction,
                    onRetry = onRetry,
                    owner = this@BaseViewModel
                )
            }
        }
        val reporter = TrackedTaskProgress { progress, detail ->
            lastProgress.set(progress)
            if (detail != null) lastDetail.set(detail)
            if (registered.get() && trackedTaskThrottle.tryAcquire(taskId)) {
                center.update(taskId, progress = progress, detail = detail)
            }
        }
        // "Tentar de novo" na central já reabriu esta tarefa em RUNNING antes de chamar onRetry:
        // registra na hora para que um retry rápido (< revealAfterMs) também feche a tarefa,
        // em vez de deixá-la presa em execução sem botão de cancelar.
        val alreadyRunning = center.get(taskId)?.state == TaskState.RUNNING
        val revealJob: Job? = if (revealAfterMs > 0L && !alreadyRunning) {
            viewModelScope.launch {
                kotlinx.coroutines.delay(revealAfterMs)
                register()
            }
        } else {
            register()
            null
        }
        try {
            val result = block(reporter)
            settled.set(true)
            revealJob?.cancel()
            if (registered.get()) {
                val failure = failureMessage(result)
                if (failure != null) {
                    center.fail(taskId, failure, retryable = failureRetryable(result))
                } else {
                    center.finish(taskId, detail = successDetail(result))
                }
            }
            return result
        } catch (ce: CancellationException) {
            settled.set(true)
            revealJob?.cancel()
            if (registered.get()) center.cancel(taskId, invokeCallback = false)
            throw ce
        } catch (e: Exception) {
            settled.set(true)
            revealJob?.cancel()
            if (registered.get()) center.fail(taskId, e.message ?: I18n.tOr("task_unexpected_failure", "Falha inesperada."))
            throw e
        } finally {
            revealJob?.cancel()
            trackedTaskThrottle.reset(taskId)
            if (settled.compareAndSet(false, true) && registered.get()) {
                // Saída por Error/Throwable não previsto: nunca deixa a tarefa presa em execução.
                center.fail(taskId, I18n.tOr("task_interrupted", "Tarefa interrompida."))
            }
        }
    }

    init {
        nativeLlmManagerOrNull?.let { native ->
            // Pré-aquecimento após troca do modelo nativo ativo (ou ao ativar o provedor NATIVE
            // com a Conversa aberta). Ignora a 1ª emissão: a entrada na Conversa usa onConversationVisible().
            viewModelScope.launch {
                var previous: Pair<LLMProvider, String?>? = null
                combine(
                    _llmConfig.map { it.provider }.distinctUntilChanged(),
                    native.activeModelId
                ) { provider, modelId -> provider to modelId }
                    .distinctUntilChanged()
                    .collect { current ->
                        val before = previous
                        previous = current
                        if (before == null) return@collect
                        val (provider, modelId) = current
                        if (provider != LLMProvider.NATIVE || modelId == null) return@collect
                        val modelChanged = before.second != modelId
                        val conversationOpen = AppDestination.fromTabIndex(_activeTab.value) == AppDestination.CONVERSA
                        if (modelChanged || conversationOpen) {
                            requestNativeWarmUp()
                        }
                    }
            }
            // Espelha downloads de modelos on-device na central de tarefas.
            viewModelScope.launch {
                native.installStates.collect { states -> syncNativeDownloadTasks(native, states) }
            }
        }
    }

    /**
     * Chamar ao exibir a tela de Conversa: com provedor NATIVE, pré-aquece o modelo local
     * (idempotente; ignora chamadas repetidas enquanto um warmup está em curso ou já concluído).
     */
    fun onConversationVisible() {
        requestNativeWarmUp()
    }

    private fun requestNativeWarmUp() {
        if (_llmConfig.value.provider != LLMProvider.NATIVE) return
        if (nativeWarmUpJob?.isActive == true) return
        // Durante uma geração o próprio envio carrega o modelo.
        if (_isGenerating.value) return
        val native = nativeLlmManagerOrNull ?: return
        if (native.activeModelId.value == null) return
        val warmup = native.warmupState.value
        if (warmup == NativeWarmupState.READY || warmup == NativeWarmupState.PREPARING) return
        nativeWarmUpJob = viewModelScope.launch {
            try {
                // Mesmo laço de LLMManager.warmUpNativeModel: se o modelo ativo mudar durante o
                // warmup (estado volta a IDLE), aquece o novo modelo enquanto o provedor seguir NATIVE.
                var attempts = 0
                while (attempts < NativeLlmManager.MAX_WARMUP_ATTEMPTS) {
                    val modelBefore = native.activeModelId.value
                    val ready = native.warmUp()
                    attempts++
                    if (ready) break
                    val retry = NativeLlmManager.shouldRetryWarmUpForNewModel(
                        modelIdBefore = modelBefore,
                        modelIdAfter = native.activeModelId.value,
                        stateAfter = native.warmupState.value,
                        attemptsSoFar = attempts
                    ) && _llmConfig.value.provider == LLMProvider.NATIVE
                    if (!retry) break
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.LLM_ON_DEVICE,
                    code = "ERR-NATIVE-WARMUP",
                    operation = "BaseViewModel.requestNativeWarmUp",
                    throwable = e,
                    userMessage = I18n.tOr("native_warmup_failed_user_message", "Não foi possível preparar o modelo local."),
                    severity = com.example.data.diagnostics.ErrorSeverity.WARN
                )
            }
        }
    }

    /**
     * Espelha os estados de instalação dos modelos on-device na central de tarefas.
     * Delega ao [com.example.ui.components.NativeDownloadTaskReporter] (mesma lógica e mesmo
     * limitador de ~4 atualizações/s usados pelo catálogo e pelo onboarding), então os vários
     * coletores são idempotentes entre si.
     */
    private fun syncNativeDownloadTasks(
        native: NativeLlmManager,
        states: Map<String, NativeModelInstallState>
    ) {
        com.example.ui.components.NativeDownloadTaskReporter.syncAll(backgroundTaskCenter, native, states)
    }

    private val _liveStreamingWordState = MutableStateFlow(LiveStreamingWordState())

    val conversationWordStats: StateFlow<ConversationWordStats> = combine(
        chatRepository.activeConversationWordStatsFlow,
        chatRepository.activeMensagensFlow,
        activeConversaId,
        _liveStreamingWordState
    ) { persistedStats, activeMsgs, convId, liveState ->
        mergePersistedAndStreamingWordStats(
            persistedStats = persistedStats,
            persistedMessageIds = activeMsgs.mapTo(HashSet()) { it.id },
            activeConversaId = convId,
            liveState = liveState
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ConversationWordStats()
    )

    private val _lastModelUsed = MutableStateFlow<String?>("Motor Nativo")
    private val _lastFallbackNotice = MutableStateFlow<String?>(null)

    // Combined UI State
    val uiState: StateFlow<GlobalUiState> = combine(
        combine(effectiveThemeFlow, _language, _activeTab) { theme, lang, tab ->
            Triple(theme, lang, tab)
        },
        activeDocumentName,
        lemmas,
        _isGenerating,
        _lastModelUsed
    ) { (theme, lang, tab), docName, lemmaList, generating, modelUsed ->
        GlobalUiState(
            theme = theme,
            language = lang,
            activeTab = tab,
            activeDocumentName = docName,
            solidCoverage = repository.getSolidCoverage(lemmaList),
            todayCoverage = repository.getTodayCoverage(lemmaList),
            isGeneratingAiResponse = generating,
            lastUsedModelName = modelUsed,
            lastFallbackNotice = _lastFallbackNotice.value
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GlobalUiState()
    )

    init {
        com.example.ui.screens.bindPluginRegistryUIContracts(pluginRegistry)
        if (_llmConfig.value.geminiApiKey.isNotBlank() && isGeminiModelsSwrExpired()) {
            refreshGeminiModelsSilently()
        }
        if (_isTetrisEnabled.value && (activeSessionTargetLanguage.value ?: targetLanguage.value) != null) {
            refreshTetrisBoard(activeSessionTargetLanguage.value ?: targetLanguage.value)
        }

        viewModelScope.launch {
            chatRepository.phase2FailureNotice.collect { notice ->
                if (!notice.isNullOrBlank()) {
                    _lastFallbackNotice.value = notice
                }
            }
        }
        viewModelScope.launch {
            chatRepository.streamingResetSignal.collect {
                _streamingReplyText.value = ""
                _lastFallbackNotice.value = "Ajustando o idioma da resposta…"
            }
        }
        // C9: resposta fora do idioma-alvo vira aviso (badge/snackbar) e some ao ser exibida.
        viewModelScope.launch {
            chatRepository.languageMismatchNotice.collect { notice ->
                if (!notice.isNullOrBlank()) {
                    _lastFallbackNotice.value = notice
                    chatRepository.clearLanguageMismatchNotice()
                }
            }
        }

        // Reactively notify LexiCoreBridge / LexiPluginEventBus about the scheduled 3+2 words of the day
        viewModelScope.launch {
            lemmas.collect { list ->
                if (list.isNotEmpty()) {
                    val slots = getDailyTargetSlots(list)
                    val newWords = slots.filter { it.retentionState == 0 }.map { it.lemma }
                    val reviewWords = slots.filter { it.retentionState in 1..3 }.map { it.lemma }
                    com.example.data.LexiPluginEventBus.emitEvent(
                        com.example.data.LexiPluginEvent.OnDaily3Plus2Scheduled(
                            newLemmas = newWords,
                            reviewLemmas = reviewWords
                        )
                    )
                }
            }
        }
    }

    // Daily Slots delegados ao VocabularyRepository (Plano 3+2 persistido por dia + meta configurável)
    fun getDailyTargetSlots(sourceLemmas: List<LemmaItem> = lemmas.value): List<LemmaItem> {
        return repository.getDailyTargetSlots(
            lemmas = sourceLemmas,
            totalGoal = studyRhythm.value.dailyWordGoal
        )
    }

    // Theme Actions
    fun applyTheme(newTheme: ThemeConfig) {
        _themeConfig.value = newTheme
        com.example.data.UiPreferencesRepository.saveTheme(getApplication(), newTheme)
        // "Seguir sistema": o tema tocado vira a escolha da sua polaridade (claro ou escuro).
        if (themeModeState.value.followSystem) {
            com.example.ui.theme.ThemeModePreferences.rememberThemeForPolarity(getApplication(), newTheme)
        }
    }

    /**
     * Liga/desliga "Seguir sistema" (Ajustes > Aparência > Tema). Ao ligar, o tema fixo atual
     * é registrado como a escolha da sua polaridade; a outra mantém a escolha anterior ou o
     * padrão (Cupertino Pure / Midnight Obsidian).
     */
    fun setThemeFollowSystem(enabled: Boolean) {
        val app = getApplication<Application>()
        if (enabled) {
            com.example.ui.theme.ThemeModePreferences.rememberThemeForPolarity(app, _themeConfig.value)
        }
        com.example.ui.theme.ThemeModePreferences.setFollowSystem(app, enabled)
    }

    fun applyThemeJson(jsonString: String): Result<Unit> {
        return try {
            val parsed = ThemeConfig.fromJson(jsonString)
            _themeConfig.value = parsed
            com.example.data.UiPreferencesRepository.saveTheme(getApplication(), parsed)
            if (themeModeState.value.followSystem) {
                com.example.ui.theme.ThemeModePreferences.rememberThemeForPolarity(getApplication(), parsed)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Idioma da interface é fixo em Português Brasileiro (A5)
    fun toggleLanguage() {
        _language.value = AppLanguage.PT
        com.example.data.UiPreferencesRepository.saveLanguage(getApplication(), AppLanguage.PT)
    }

    fun setLanguage(@Suppress("UNUSED_PARAMETER") lang: AppLanguage) {
        _language.value = AppLanguage.PT
        com.example.data.UiPreferencesRepository.saveLanguage(getApplication(), AppLanguage.PT)
    }

    fun setActiveTab(tabIndex: Int) {
        _activeTab.value = tabIndex
    }

    // --- Navegação por destino (AppDestination) sobre a API legada de abas ---------------------

    /** Destino de primeiro nível derivado da aba ativa legada ([activeTab]). */
    val activeDestination: StateFlow<AppDestination> = _activeTab
        .map { AppDestination.fromTabIndex(it) }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = AppDestination.fromTabIndex(_activeTab.value)
        )

    private val _pendingSettingsCategory = MutableStateFlow<SettingsCategory?>(null)

    /** Categoria de Ajustes a abrir ao chegar em [AppDestination.VOCE] (consumida pela tela). */
    val pendingSettingsCategory: StateFlow<SettingsCategory?> = _pendingSettingsCategory.asStateFlow()

    /**
     * Navega para um destino de primeiro nível. Com [settingsCategory] (apenas em
     * [AppDestination.VOCE]) abre Ajustes já na categoria pedida; nos demais destinos a
     * categoria pendente é descartada. Preserva a sub-aba atual quando já se está no destino.
     */
    fun navigateTo(destination: AppDestination, settingsCategory: SettingsCategory? = null) {
        val category = settingsCategory.takeIf { destination == AppDestination.VOCE }
        _pendingSettingsCategory.value = category
        _activeTab.value = AppDestination.resolveTabIndex(
            currentTabIndex = _activeTab.value,
            destination = destination,
            hasSettingsCategory = category != null
        )
    }

    fun consumePendingSettingsCategory() {
        _pendingSettingsCategory.value = null
    }

    // E55 / RF-165 & E65 / RF-220: importação iniciada pelo chat anexa o documento à conversa atual.
    private var attachNextImportToConversaId: String? = null
    private var attachNextImportToActiveFlag: Boolean = false

    private data class ChatImportPolicy(
        val ingestLanguage: String?,
        val extractToLexicon: Boolean,
        val mismatchDetectedBcp47: String?
    )

    fun armAttachNextImportToActiveConversa() {
        attachNextImportToActiveFlag = true
        attachNextImportToConversaId = activeConversaId.value.takeIf { it.isNotBlank() }
    }

    fun disarmAttachNextImport() {
        attachNextImportToActiveFlag = false
        attachNextImportToConversaId = null
    }

    fun isAttachNextImportArmed(): Boolean =
        attachNextImportToActiveFlag || !attachNextImportToConversaId.isNullOrBlank()

    private fun resolveChatImportPolicy(
        sampleText: String?,
        explicitLanguage: String?,
        chatLanguage: String?
    ): ChatImportPolicy {
        val normalizedChatLang = LanguageCatalog.normalizeToBcp47(chatLanguage)
        val normalizedExplicit = LanguageCatalog.normalizeToBcp47(explicitLanguage)
        val detected = sampleText
            ?.takeIf { it.trim().length >= 16 }
            ?.let { com.example.data.language.LanguageDetector.detect(it.take(2500)) }
        val detectedAnyBcp47 = detected
            ?.takeIf { it.confidence >= 0.55f }
            ?.let { LanguageCatalog.normalizeToBcp47(it.isoCode) }
        val detectedStrongBcp47 = detected
            ?.takeIf { !it.isLowConfidence }
            ?.let { LanguageCatalog.normalizeToBcp47(it.isoCode) }

        val chatIso = normalizedChatLang?.let { LanguageCatalog.normalizeIsoCode(it) }
        val detectedAnyIso = detectedAnyBcp47?.let { LanguageCatalog.normalizeIsoCode(it) }

        if (normalizedChatLang != null && detectedAnyBcp47 != null && chatIso != null && detectedAnyIso != null &&
            !chatIso.equals(detectedAnyIso, ignoreCase = true)
        ) {
            return ChatImportPolicy(
                ingestLanguage = detectedAnyBcp47,
                extractToLexicon = false,
                mismatchDetectedBcp47 = detectedAnyBcp47
            )
        }

        val resolvedLang = normalizedExplicit ?: normalizedChatLang ?: detectedStrongBcp47
        val resolvedIso = resolvedLang?.let { LanguageCatalog.normalizeIsoCode(it) }
        val sameAsChat = normalizedChatLang == null || (chatIso != null && resolvedIso != null && chatIso.equals(resolvedIso, ignoreCase = true))
        return ChatImportPolicy(
            ingestLanguage = resolvedLang,
            extractToLexicon = sameAsChat,
            mismatchDetectedBcp47 = if (!sameAsChat) resolvedLang else null
        )
    }

    private suspend fun resolveActiveChatLanguage(armedConversaId: String?): String? {
        val targetConvId = armedConversaId?.takeIf { it.isNotBlank() }
            ?: activeConversaId.value.takeIf { it.isNotBlank() }
        val convTargetLang = targetConvId?.let { id ->
            withContext(Dispatchers.IO) { db.conversaDao().getConversaById(id)?.targetLanguage }
        }
        return LanguageCatalog.normalizeToBcp47(convTargetLang)
            ?: activeSessionTargetLanguage.value
            ?: studyLanguageSettings.getTargetLanguage()
            ?: targetLanguage.value
    }

    private suspend fun associateDocWithChatSession(
        docId: String,
        armedConversaId: String?,
        attachToActive: Boolean
    ): String? {
        if (!attachToActive && armedConversaId == null) {
            return chatRepository.openOrCreateDocumentSession(docId)
        }
        val targetId = armedConversaId?.takeIf { it.isNotBlank() }
            ?: activeConversaId.value.takeIf { it.isNotBlank() }
            ?: chatRepository.ensureDefaultConversaExists()
        if (targetId != null) {
            chatRepository.associarDocumento(targetId, docId)
        } else {
            chatRepository.openOrCreateDocumentSession(docId)
        }
        return targetId
    }

    fun loadSampleDocument() {
        viewModelScope.launch {
            val docId = repository.loadSampleDocumentSuspend() ?: return@launch
            chatRepository.openOrCreateDocumentSession(docId)
        }
    }

    fun ingestRawText(rawText: String, title: String = "Texto Colado", language: String? = null) {
        val displayTitle = title.ifBlank { "Texto Colado" }
        val armedConvId = attachNextImportToConversaId
        val armedToActive = attachNextImportToActiveFlag
        disarmAttachNextImport()
        launchRawTextImport(rawText, displayTitle, language, armedConvId, armedToActive)
    }

    /**
     * Importação de texto colado, reportada no sheet "Tarefas" (id estável por conteúdo,
     * cancelável e com "tentar de novo").
     */
    private fun launchRawTextImport(
        rawText: String,
        displayTitle: String,
        language: String?,
        armedConvId: String?,
        armedToActive: Boolean
    ) {
        _importUiState.value = ImportUiState.Processing(displayTitle)
        val taskId = textImportTaskId(displayTitle, rawText)
        viewModelScope.launch {
            try {
                runTrackedTask<Result<Any?>>(
                    taskId = taskId,
                    title = I18n.formatOr("task_import_title", "Importar \"$displayTitle\"", displayTitle),
                    initialDetail = I18n.tOr("task_import_detecting_language", "Detectando idioma…"),
                    onRetry = { launchRawTextImport(rawText, displayTitle, language, armedConvId, armedToActive) },
                    successDetail = { I18n.tOr("task_import_done", "Vocabulário extraído") },
                    failureMessage = { res -> res.exceptionOrNull()?.let { it.message ?: I18n.tOr("task_import_text_failed", "Falha ao importar o texto.") } }
                ) { progress ->
                    val chatLang = resolveActiveChatLanguage(armedConvId)
                    val policy = if (armedToActive || armedConvId != null) {
                        resolveChatImportPolicy(
                            sampleText = rawText,
                            explicitLanguage = language,
                            chatLanguage = chatLang
                        )
                    } else {
                        ChatImportPolicy(
                            ingestLanguage = language,
                            extractToLexicon = true,
                            mismatchDetectedBcp47 = null
                        )
                    }
                    progress.report(0.3f, I18n.tOr("task_import_extracting", "Extraindo vocabulário…"))
                    val res = repository.ingestRawTextSuspend(
                        name = displayTitle,
                        rawText = rawText,
                        language = policy.ingestLanguage,
                        extractToLexicon = policy.extractToLexicon
                    )
                    res.onSuccess { (docId, detectedLang) ->
                        progress.report(0.9f, I18n.tOr("task_import_linking", "Vinculando à conversa…"))
                        if (policy.mismatchDetectedBcp47 != null && chatLang != null) {
                            _chatLanguageMismatchNotice.value = ChatLanguageMismatchNotice(
                                documentName = displayTitle,
                                detectedLanguageCode = policy.mismatchDetectedBcp47,
                                chatLanguageCode = chatLang
                            )
                        }
                        associateDocWithChatSession(docId, armedConvId, armedToActive)
                        _activeTab.value = 1
                        _importUiState.value = ImportUiState.Success(
                            documentId = docId,
                            fileName = displayTitle,
                            detectedLanguage = detectedLang
                        )
                    }.onFailure { err ->
                        _importUiState.value = ImportUiState.Error(
                            err.message ?: "Não foi possível processar o texto informado."
                        )
                    }
                    res
                }
            } catch (ce: CancellationException) {
                // Cancelada pelo sheet "Tarefas" (ou ViewModel encerrado): some o banner de processamento.
                if (_importUiState.value is ImportUiState.Processing) {
                    _importUiState.value = ImportUiState.Idle
                }
                throw ce
            }
        }
    }

    fun extractWordsFromText(text: String, title: String = "Texto Colado") {
        ingestRawText(text, title)
    }

    // LLM Config Actions
    fun updateLlmProvider(provider: LLMProvider) {
        _llmConfig.value = _llmConfig.value.copy(provider = provider)
        persistLlmConfig(_llmConfig.value)
    }

    fun updateGeminiApiKey(key: String) {
        _llmConfig.value = _llmConfig.value.copy(geminiApiKey = key)
        persistLlmConfig(_llmConfig.value)
    }

    fun connectAndTestGeminiKey(rawKey: String) {
        val trimmed = rawKey.trim()
        if (trimmed.isBlank()) {
            _geminiConnectionState.value = GeminiConnectionState(
                isTesting = false,
                isConnected = false,
                statusMessage = "Informe uma chave de API Gemini válida antes de testar.",
                isError = true
            )
            return
        }
        _llmConfig.value = _llmConfig.value.copy(
            provider = LLMProvider.GEMINI,
            geminiApiKey = trimmed
        )
        persistLlmConfig(_llmConfig.value)
        viewModelScope.launch {
            _isFetchingModels.value = true
            _geminiConnectionState.value = GeminiConnectionState(
                isTesting = true,
                isConnected = false,
                statusMessage = "Conectando ao Google Gemini..."
            )
            try {
                val result = llmManager.fetchAvailableGeminiModels(trimmed)
                result.onSuccess { models ->
                    val probeResult = llmManager.resolveWorkingGeminiModel(trimmed, models)
                    probeResult.onSuccess { (workingModel, rankedModels) ->
                        if (rankedModels.isNotEmpty()) {
                            _availableGeminiModels.value = rankedModels
                            saveCachedGeminiModelsSwr(rankedModels)
                        } else {
                            saveCachedGeminiModelsSwr(models)
                        }
                        _llmConfig.value = _llmConfig.value.copy(
                            provider = LLMProvider.GEMINI,
                            geminiApiKey = trimmed,
                            geminiSelectedModel = workingModel
                        )
                        persistLlmConfig(_llmConfig.value)
                        _geminiConnectionState.value = GeminiConnectionState(
                            isTesting = false,
                            isConnected = true,
                            statusMessage = "Conectado • Modelo ativo: $workingModel",
                            isError = false
                        )
                    }.onFailure { probeErr ->
                        val ranked = LLMManager.rankGeminiChatModels(models)
                        if (ranked.isNotEmpty()) {
                            _availableGeminiModels.value = ranked
                            saveCachedGeminiModelsSwr(ranked)
                        }
                        val errMsg = probeErr.message.orEmpty()
                        val isTemporaryDemandSpike = errMsg.contains("503") || errMsg.contains("429")
                        if (isTemporaryDemandSpike && ranked.isNotEmpty()) {
                            val chosenModel = ranked.first()
                            _llmConfig.value = _llmConfig.value.copy(
                                provider = LLMProvider.GEMINI,
                                geminiApiKey = trimmed,
                                geminiSelectedModel = chosenModel
                            )
                            persistLlmConfig(_llmConfig.value)
                            _geminiConnectionState.value = GeminiConnectionState(
                                isTesting = false,
                                isConnected = true,
                                statusMessage = "Chave válida salva • Modelo: $chosenModel (Google com pico temporário 503/429 — tente no chat em instantes)",
                                isError = false
                            )
                        } else {
                            _geminiConnectionState.value = GeminiConnectionState(
                                isTesting = false,
                                isConnected = false,
                                statusMessage = probeErr.message
                                    ?: "Chave listou modelos, mas a inferência falhou.",
                                isError = true
                            )
                        }
                    }
                }.onFailure { err ->
                    _geminiConnectionState.value = GeminiConnectionState(
                        isTesting = false,
                        isConnected = false,
                        statusMessage = err.message ?: "Falha ao conectar com a API Gemini.",
                        isError = true
                    )
                }
            } finally {
                _isFetchingModels.value = false
            }
        }
    }

    fun updateTwoPhaseStreamingEnabled(enabled: Boolean) {
        _llmConfig.value = _llmConfig.value.copy(twoPhaseStreamingEnabled = enabled)
        persistLlmConfig(_llmConfig.value)
    }

    fun selectGeminiModel(model: String) {
        _llmConfig.value = _llmConfig.value.copy(geminiSelectedModel = model)
        persistLlmConfig(_llmConfig.value)
    }

    fun refreshGeminiModelsSilently() {
        val apiKey = _llmConfig.value.geminiApiKey.trim()
        if (apiKey.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                llmManager.fetchAvailableGeminiModels(apiKey).onSuccess { models ->
                    if (models.isNotEmpty()) {
                        val ranked = LLMManager.rankGeminiChatModels(models).ifEmpty { models }
                        _availableGeminiModels.value = ranked
                        saveCachedGeminiModelsSwr(ranked)
                    }
                }.onFailure { err ->
                    com.example.data.diagnostics.AppErrorReporter.report(
                        domain = com.example.data.diagnostics.ErrorDomain.LLM_CLOUD,
                        code = "ERR-SWR-REFRESH-MODELS",
                        operation = "BaseViewModel.refreshGeminiModelsSilently",
                        throwable = err,
                        userMessage = "Falha na atualização silenciosa dos modelos Gemini.",
                        severity = com.example.data.diagnostics.ErrorSeverity.WARN
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.LLM_CLOUD,
                    code = "ERR-SWR-REFRESH-MODELS",
                    operation = "BaseViewModel.refreshGeminiModelsSilently",
                    throwable = t,
                    userMessage = "Erro inesperado na atualização em segundo plano de modelos Gemini.",
                    severity = com.example.data.diagnostics.ErrorSeverity.WARN
                )
            }
        }
    }

    fun refreshGeminiModels() {
        viewModelScope.launch {
            _isFetchingModels.value = true
            try {
                val result = llmManager.fetchAvailableGeminiModels(_llmConfig.value.geminiApiKey)
                result.onSuccess { models ->
                    if (models.isNotEmpty()) {
                        _availableGeminiModels.value = models
                        saveCachedGeminiModelsSwr(models)
                        val currentModel = _llmConfig.value.geminiSelectedModel
                        val orderedForProbe = (listOfNotNull(currentModel.takeIf { it.isNotBlank() && it in models }) + models).distinct()
                        val probeResult = llmManager.resolveWorkingGeminiModel(_llmConfig.value.geminiApiKey, orderedForProbe)
                        probeResult.onSuccess { (workingModel, rankedModels) ->
                            _availableGeminiModels.value = rankedModels
                            saveCachedGeminiModelsSwr(rankedModels)
                            if (workingModel != _llmConfig.value.geminiSelectedModel) {
                                _llmConfig.value = _llmConfig.value.copy(geminiSelectedModel = workingModel)
                                persistLlmConfig(_llmConfig.value)
                            }
                            _geminiConnectionState.value = GeminiConnectionState(
                                isTesting = false,
                                isConnected = true,
                                statusMessage = "Conectado • Modelo ativo: $workingModel",
                                isError = false
                            )
                        }.onFailure { err ->
                            _geminiConnectionState.value = GeminiConnectionState(
                                isTesting = false,
                                isConnected = false,
                                statusMessage = err.message ?: "Falha ao validar inferência no Gemini.",
                                isError = true
                            )
                        }
                    }
                }.onFailure { err ->
                    _geminiConnectionState.value = GeminiConnectionState(
                        isTesting = false,
                        isConnected = false,
                        statusMessage = err.message ?: "Falha ao consultar modelos Gemini.",
                        isError = true
                    )
                }
            } finally {
                _isFetchingModels.value = false
            }
        }
    }

    fun updateCustomLlmSettings(baseUrl: String, apiKey: String, primaryModel: String, fallbackModels: List<String>) {
        _llmConfig.value = _llmConfig.value.copy(
            customBaseUrl = baseUrl,
            customApiKey = apiKey,
            customPrimaryModel = primaryModel,
            customFallbackModels = fallbackModels
        )
        persistLlmConfig(_llmConfig.value)
    }

    fun autoDetectAndSaveApiKey(rawInput: String) {
        val cleaned = rawInput.trim()
        viewModelScope.launch {
            _isFetchingModels.value = true
            _autoDetectState.value = AutoDetectUiState(
                isDetecting = true,
                statusMessage = "Detectando provedor e modelos compatíveis..."
            )
            try {
                val detected = ApiKeyAutoDetector.detectAndValidate(cleaned)
                if (detected.isConnected && detected.detectedProvider != null) {
                    val updated = ApiKeyAutoDetector.applyDetectionToConfig(
                        current = _llmConfig.value,
                        rawInput = cleaned,
                        detected = detected
                    )
                    _llmConfig.value = updated
                    persistLlmConfig(updated)
                    when (detected.detectedProvider) {
                        LLMProvider.GEMINI -> {
                            if (detected.availableModels.isNotEmpty()) {
                                _availableGeminiModels.value = detected.availableModels
                                saveCachedGeminiModelsSwr(detected.availableModels)
                            }
                            _geminiConnectionState.value = GeminiConnectionState(
                                isTesting = false,
                                isConnected = true,
                                statusMessage = detected.statusMessage,
                                isError = false
                            )
                        }
                        LLMProvider.CUSTOM_API -> {
                            _customAvailableModels.value = detected.availableModels
                        }
                        LLMProvider.OLLAMA -> {
                            _customAvailableModels.value = detected.availableModels
                        }
                        LLMProvider.NATIVE -> Unit
                    }
                }
                _autoDetectState.value = detected
            } finally {
                _isFetchingModels.value = false
            }
        }
    }

    fun clearAutoDetectStatus() {
        _autoDetectState.value = AutoDetectUiState()
    }

    fun updateOllamaSettings(baseUrl: String, model: String) {
        _llmConfig.value = _llmConfig.value.copy(
            ollamaBaseUrl = baseUrl,
            ollamaModel = model
        )
        persistLlmConfig(_llmConfig.value)
    }

    fun updateOllamaEnabled(enabled: Boolean) {
        _llmConfig.value = _llmConfig.value.copy(ollamaEnabled = enabled)
        persistLlmConfig(_llmConfig.value)
    }

    fun updateAllowCloudFallbackInNative(allow: Boolean) {
        _llmConfig.value = _llmConfig.value.copy(allowCloudFallbackInNative = allow)
        persistLlmConfig(_llmConfig.value)
    }

    fun setNativeLanguageRegenEnabled(enabled: Boolean) {
        if (_llmConfig.value.nativeLanguageRegenEnabled == enabled) return
        _llmConfig.value = _llmConfig.value.copy(nativeLanguageRegenEnabled = enabled)
        persistLlmConfig(_llmConfig.value)
    }

    /**
     * Liga/desliga a Fase 2 (análise pedagógica) no aparelho (ADR 0058: opt-in). Atualiza o
     * estado em memória e persiste via [LlmSettingsRepository], para que nenhuma gravação
     * posterior da config sobrescreva a escolha.
     */
    fun setOnDevicePhase2Enabled(enabled: Boolean) {
        if (_llmConfig.value.onDevicePhase2Enabled == enabled) return
        _llmConfig.value = _llmConfig.value.copy(onDevicePhase2Enabled = enabled)
        persistLlmConfig(_llmConfig.value)
    }

    /**
     * Modelo Gemini da Fase 2. `null`/vazio restaura o padrão
     * ([com.example.data.llm.LlmModelDefaults.DEFAULT_GEMINI_ANALYSIS_MODEL]).
     */
    fun setAnalysisModel(model: String?) {
        val resolved = model?.trim()?.removePrefix("models/")?.takeIf { it.isNotBlank() }
            ?: com.example.data.llm.LlmModelDefaults.DEFAULT_GEMINI_ANALYSIS_MODEL
        if (_llmConfig.value.analysisModel == resolved) return
        _llmConfig.value = _llmConfig.value.copy(analysisModel = resolved)
        persistLlmConfig(_llmConfig.value)
    }

    /**
     * Preset on-device (chip "Modelo ▾"): ativa [modelId] pela API de ativação do motor nativo
     * (o pré-aquecimento é disparado pelo observador de `activeModelId`) e, se [phase2Enabled]
     * não for `null`, aplica a Fase 2 on-device. Não troca de provedor.
     *
     * @return `false` se o modelo não estiver instalado (nada é alterado).
     */
    fun applyNativeModelPreset(modelId: String, phase2Enabled: Boolean?): Boolean {
        val native = nativeLlmManagerOrNull ?: return false
        if (native.installStates.value[modelId] !is NativeModelInstallState.Installed) return false
        if (native.activeModelId.value != modelId) {
            native.setActiveModelId(modelId)
        }
        if (phase2Enabled != null) {
            setOnDevicePhase2Enabled(phase2Enabled)
        }
        return true
    }

    fun selectConversa(id: String) {
        _chatLanguageMismatchNotice.value = null
        chatRepository.setActiveConversaId(id)
    }

    fun criarNovaConversa(titulo: String, docIds: List<String> = emptyList()) {
        _chatLanguageMismatchNotice.value = null
        viewModelScope.launch {
            chatRepository.criarNovaConversa(titulo, docIds)
        }
    }

    fun criarConversa(titulo: String, docIds: List<String> = emptyList()) {
        criarNovaConversa(titulo, docIds)
    }

    fun excluirConversa(id: String) {
        viewModelScope.launch {
            chatRepository.excluirConversa(id)
        }
    }

    fun associarDocumentoAoChat(conversaId: String, docId: String) {
        viewModelScope.launch {
            chatRepository.associarDocumento(conversaId, docId)
        }
    }

    fun desassociarDocumentoDoChat(conversaId: String, docId: String) {
        viewModelScope.launch {
            chatRepository.desassociarDocumento(conversaId, docId)
        }
    }

    fun attachExistingDocumentToActiveConversa(docId: String) {
        disarmAttachNextImport()
        viewModelScope.launch {
            val convId = activeConversaId.value.takeIf { it.isNotBlank() }
                ?: chatRepository.ensureDefaultConversaExists()
                ?: return@launch
            val doc = allReusableDocuments.value.firstOrNull { it.id == docId }
                ?: withContext(Dispatchers.IO) { db.documentoDao().getDocumentoById(docId) }
            chatRepository.associarDocumento(convId, docId)
            val chatLang = resolveActiveChatLanguage(convId)
            val chatIso = chatLang?.let { LanguageCatalog.normalizeIsoCode(it) }
            val docIso = doc?.idiomaDetectado?.let { LanguageCatalog.normalizeIsoCode(it) }
            if (doc != null && chatLang != null && chatIso != null && docIso != null &&
                !chatIso.equals(docIso, ignoreCase = true)
            ) {
                _chatLanguageMismatchNotice.value = ChatLanguageMismatchNotice(
                    documentName = doc.nome,
                    detectedLanguageCode = LanguageCatalog.normalizeToBcp47(doc.idiomaDetectado) ?: doc.idiomaDetectado,
                    chatLanguageCode = chatLang
                )
            }
            if (doc != null) {
                _importUiState.value = ImportUiState.Success(
                    documentId = docId,
                    fileName = doc.nome,
                    detectedLanguage = doc.idiomaDetectado
                )
            }
        }
    }

    fun detachDocumentFromActiveConversa(docId: String) {
        val convId = activeConversaId.value
        if (convId.isBlank()) return
        viewModelScope.launch {
            chatRepository.desassociarDocumento(convId, docId)
        }
    }

    fun criarConversaLivre(titulo: String = "Conversa livre") {
        viewModelScope.launch {
            chatRepository.criarConversaLivre(
                titulo = titulo,
                targetLanguage = activeSessionTargetLanguage.value
            )
            _activeTab.value = 1
        }
    }

    fun startNewFreeConversa() {
        viewModelScope.launch {
            try {
                val defaultTitle = com.example.data.I18n.t("drawer_new_chat_default_title", _language.value)
                chatRepository.startOrReuseFreeConversa(
                    targetLanguage = activeSessionTargetLanguage.value,
                    defaultTitle = defaultTitle
                )
                _activeTab.value = 1
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                if (e is com.example.data.TargetLanguageNotConfiguredException) {
                    _activeTab.value = AppDestination.TAB_CONVERSA
                    return@launch
                }
                com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.STORAGE_SECURITY,
                    code = "ERR-DRAWER-NEW-CHAT",
                    operation = "BaseViewModel.startNewFreeConversa",
                    throwable = e,
                    userMessage = "Não foi possível abrir uma nova conversa."
                )
                _lastFallbackNotice.value = "Erro ao abrir nova conversa: ${e.message ?: "falha inesperada"}"
            }
        }
    }

    fun renameConversa(id: String, novoTitulo: String) {
        viewModelScope.launch {
            try {
                chatRepository.renameConversa(id, novoTitulo)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.STORAGE_SECURITY,
                    code = "ERR-DRAWER-RENAME-CHAT",
                    operation = "BaseViewModel.renameConversa",
                    throwable = e,
                    userMessage = "Não foi possível renomear a conversa.",
                    metadata = mapOf("conversaId" to id)
                )
                _lastFallbackNotice.value = "Erro ao renomear conversa: ${e.message ?: "falha inesperada"}"
            }
        }
    }

    fun setConversaPinned(id: String, pinned: Boolean) {
        viewModelScope.launch {
            try {
                chatRepository.setConversaPinned(id, pinned)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.STORAGE_SECURITY,
                    code = "ERR-DRAWER-PIN-CHAT",
                    operation = "BaseViewModel.setConversaPinned",
                    throwable = e,
                    userMessage = "Não foi possível atualizar o status fixado da conversa.",
                    metadata = mapOf("conversaId" to id, "pinned" to pinned.toString())
                )
                _lastFallbackNotice.value = "Erro ao fixar conversa: ${e.message ?: "falha inesperada"}"
            }
        }
    }

    fun overrideActiveSessionLanguage(isoCode: String) {
        _chatLanguageMismatchNotice.value = null
        val convId = activeConversaId.value
        viewModelScope.launch {
            chatRepository.updateSessionTargetLanguage(convId, isoCode, "USER_OVERRIDE")
        }
    }

    fun openDocumentSession(documentoId: String) {
        viewModelScope.launch {
            chatRepository.openOrCreateDocumentSession(documentoId)
            _activeTab.value = 1
        }
    }

    fun deleteDocument(documentoId: String) {
        viewModelScope.launch {
            repository.deleteDocumentSafely(documentoId)
        }
    }

    private val _pendingPluginIntent = MutableStateFlow<com.example.data.intent.ChatPluginIntent?>(null)
    val pendingPluginIntent: StateFlow<com.example.data.intent.ChatPluginIntent?> = _pendingPluginIntent.asStateFlow()
    private var pendingIntentRawText: String = ""
    private var pendingIntentOnReply: ((String) -> Unit)? = null

    fun confirmPluginIntent() {
        val intent = _pendingPluginIntent.value ?: return
        val rawText = pendingIntentRawText
        _pendingPluginIntent.value = null
        pendingIntentRawText = ""
        pendingIntentOnReply = null

        val docs = activeConversaDocumentos.value
        val docIds = docs.map { it.id }.toSet()
        val docTitle = docs.firstOrNull()?.nome
        val recentWords = (intent.words + usedTargetLemmas.value.take(12))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        val ctx = com.example.model.PluginLaunchContext(
            conversaId = activeConversaId.value.takeIf { it.isNotBlank() },
            documentIds = docIds,
            documentTitle = docTitle,
            recentWords = recentWords,
            topicHint = intent.topic,
            sourceIntentText = rawText.takeIf { it.isNotBlank() }
        )
        com.example.data.diagnostics.AppMetricsTracker.record(
            category = com.example.data.diagnostics.MetricCategory.SYSTEM,
            operation = "chat_intent_detected",
            durationMs = 0L,
            success = true,
            detail = "pluginId=${intent.pluginId} confirmed=true"
        )
        pluginRegistry.openPluginWorkspace(intent.pluginId, ctx)
    }

    fun dismissPluginIntent(sendAnyway: Boolean) {
        val intent = _pendingPluginIntent.value
        val rawText = pendingIntentRawText
        val callback = pendingIntentOnReply
        _pendingPluginIntent.value = null
        pendingIntentRawText = ""
        pendingIntentOnReply = null
        if (intent != null) {
            com.example.data.diagnostics.AppMetricsTracker.record(
                category = com.example.data.diagnostics.MetricCategory.SYSTEM,
                operation = "chat_intent_detected",
                durationMs = 0L,
                success = sendAnyway,
                detail = "pluginId=${intent.pluginId} confirmed=false"
            )
        }
        if (sendAnyway && rawText.isNotBlank()) {
            sendMessageInternal(
                text = rawText,
                skipUserInsert = false,
                alreadyReserved = false,
                onAiReplyReady = callback ?: {}
            )
        }
    }

    // Send Message and query LLM via ChatRepository com ContextPack, guarda atômica e erro recuperável
    fun sendMessage(
        text: String,
        skipUserInsert: Boolean = false,
        onAiReplyReady: (String) -> Unit
    ): Boolean {
        if (!skipUserInsert) {
            val detected = com.example.data.intent.ChatIntentDetector.detect(text)
            if (detected != null &&
                detected.confidence >= com.example.data.intent.ChatIntentDetector.MIN_CONFIDENCE &&
                pluginRegistry.plugins.value.any { it.id == detected.pluginId && it.isInstalled }
            ) {
                pendingIntentRawText = text
                pendingIntentOnReply = onAiReplyReady
                _pendingPluginIntent.value = detected
                return false
            }
        }
        return sendMessageInternal(text, skipUserInsert, alreadyReserved = false, onAiReplyReady)
    }

    /**
     * C3: reserva a geração antes de qualquer escrita no Room. Regenerar/editar chamam isto
     * primeiro e só então apagam a resposta antiga, evitando apagar sem gerar nada novo.
     */
    private fun reserveGeneration(): Boolean {
        if (_isGenerating.compareAndSet(false, true)) return true
        _lastFallbackNotice.value = "Aguarde a resposta em andamento antes de enviar outra mensagem."
        return false
    }

    private fun sendMessageInternal(
        text: String,
        skipUserInsert: Boolean,
        alreadyReserved: Boolean,
        onAiReplyReady: (String) -> Unit
    ): Boolean {
        if (text.isBlank()) {
            if (alreadyReserved) _isGenerating.value = false
            return false
        }
        if (!alreadyReserved && !reserveGeneration()) return false
        stopRequestedAtMs = null

        val turnSeq = generationSeq.incrementAndGet()
        val isCurrentTurn: () -> Boolean = { generationSeq.get() == turnSeq }
        val turnConfig = _llmConfig.value
        val turnTracker = GenerationTurnTracker(
            isNativeProvider = turnConfig.provider == LLMProvider.NATIVE,
            nativeCloudFallbackPossible = turnConfig.provider == LLMProvider.NATIVE &&
                turnConfig.allowCloudFallbackInNative &&
                turnConfig.twoPhaseStreamingEnabled
        )
        cancelDeadlineJob?.cancel()
        cancelDeadlineJob = null
        _tokensPerSecond.value = null
        _generationPhase.value = GenerationPhase.BUILDING_CONTEXT
        startGenerationPhaseMonitor(turnSeq, turnTracker)

        val targetConversaId = activeConversaId.value
        _generationConversaId.value = targetConversaId.takeIf { it.isNotBlank() }
        val correlationId = UUID.randomUUID().toString().take(8)
        _lastCorrelationId.value = correlationId
        val skipDocForTurn = _excludeDocumentFromNextTurn.value
        _excludeDocumentFromNextTurn.value = false
        val optimisticId = if (!skipUserInsert) UUID.randomUUID().toString() else null
        if (optimisticId != null) {
            chatDraftStore.clearDraft(targetConversaId)
            val optimisticMsg = ChatMessage(
                id = optimisticId,
                sender = MessageSender.USER,
                text = text,
                timestamp = System.currentTimeMillis()
            )
            _optimisticUserMessages.update { it + (targetConversaId to optimisticMsg) }
        }

        activeGenerationJob = viewModelScope.launch {
            val sessionLang = activeSessionTargetLanguage.value
            _chatTurnError.value = null
            _streamingReplyText.value = ""
            _liveStreamingWordState.value = LiveStreamingWordState(
                conversaId = targetConversaId,
                liveWords = 0,
                persistedAiMsgId = null
            )
            try {
                var lastStreamUiUpdateMs = 0L
                var lastWordCountUpdateMs = 0L
                val (turnResult, modelUsed) = chatRepository.enviarMensagemEstudante(
                    texto = text,
                    config = _llmConfig.value,
                    onStreamingChunk = { chunk ->
                        turnTracker.latestAccumulated = chunk
                        if (isCurrentTurn() && !turnTracker.finished) {
                            val nowMs = System.currentTimeMillis()
                            if (lastStreamUiUpdateMs == 0L || nowMs - lastStreamUiUpdateMs >= 48L) {
                                lastStreamUiUpdateMs = nowMs
                                _streamingReplyText.value = chunk
                            }
                            if (nowMs - lastWordCountUpdateMs >= 350L) {
                                lastWordCountUpdateMs = nowMs
                                _liveStreamingWordState.value = _liveStreamingWordState.value.copy(
                                    conversaId = targetConversaId,
                                    liveWords = com.example.data.WordCounter.count(chunk, sessionLang ?: "")
                                )
                            }
                            onGenerationStreamProgress(turnTracker, chunk, nowMs)
                        }
                    },
                    onAiReplyReady = onAiReplyReady,
                    skipUserInsert = skipUserInsert,
                    uiLanguage = _language.value.name.lowercase(),
                    precomputedUserMsgId = optimisticId,
                    excludeDocumentContext = skipDocForTurn,
                    onBeforePersistAiReply = {
                        turnTracker.replyHandedOff = true
                        if (isCurrentTurn()) {
                            _streamingReplyText.value = null
                            _isGenerating.value = false
                            markGenerationTurnFinished(turnTracker)
                        }
                    },
                    onContextReady = {
                        if (isCurrentTurn() && _generationPhase.value == GenerationPhase.BUILDING_CONTEXT) {
                            _generationPhase.value = GenerationPhase.PREFILL
                        }
                    }
                )
                val persistedId = chatRepository.lastPersistedAiMessageId.value
                if (isCurrentTurn()) {
                    _liveStreamingWordState.value = _liveStreamingWordState.value.copy(
                        liveWords = com.example.data.WordCounter.count(turnResult.replyText, sessionLang ?: ""),
                        persistedAiMsgId = persistedId
                    )
                }
                _lastModelUsed.value = modelUsed
                studyRhythmRepository.recordStudyActivity()
                if (!skipUserInsert) {
                    recordTetrisPracticeFromText(text, sessionLang)
                }
            } catch (ce: CancellationException) {
                // Último texto acumulado deste turno (independe de um reset forçado ter limpado a UI).
                // Após o repasse da resposta final para persistência não há parcial a salvar.
                val partialText = if (turnTracker.replyHandedOff) {
                    ""
                } else {
                    turnTracker.latestAccumulated?.trim().orEmpty()
                }
                if (partialText.isNotBlank()) {
                    withContext(NonCancellable) {
                        com.example.data.diagnostics.AppErrorReporter.runCatchingReported(
                            domain = com.example.data.diagnostics.ErrorDomain.STORAGE_SECURITY,
                            code = "ERR-CHAT-PARTIAL-SAVE",
                            operation = "BaseViewModel.persistPartialInterruptedAiMessage",
                            userMessage = "Não foi possível salvar a resposta parcial interrompida.",
                            severity = com.example.data.diagnostics.ErrorSeverity.WARN,
                            metadata = mapOf("conversaId" to targetConversaId, "correlationId" to correlationId)
                        ) {
                        if (sessionLang != null) {
                            chatRepository.persistPartialInterruptedAiMessage(
                                conversaId = targetConversaId,
                                partialText = partialText,
                                targetLanguage = sessionLang,
                                interruptedAtMs = stopRequestedAtMs ?: System.currentTimeMillis()
                            )
                        }
                        }
                    }
                }
                if (isCurrentTurn()) {
                    _liveStreamingWordState.value = LiveStreamingWordState()
                }
                throw ce
            } catch (e: Exception) {
                if (isCurrentTurn()) {
                    _liveStreamingWordState.value = LiveStreamingWordState()
                }
                val errMsg = e.message ?: "Não foi possível obter resposta do tutor."
                val canConfigureAi = e is com.example.data.llm.LlmTurnException && e.requiresConfiguration
                val turnErr = (e as? com.example.data.llm.LlmTurnException)?.llmError
                val explicitCode = when (turnErr) {
                    is com.example.data.llm.LlmError.NotConfigured -> "ERR-LLM-NOT-CONFIGURED"
                    is com.example.data.llm.LlmError.Auth -> "ERR-LLM-AUTH-401"
                    is com.example.data.llm.LlmError.Offline -> "ERR-LLM-OFFLINE"
                    is com.example.data.llm.LlmError.RateLimit -> "ERR-LLM-RATE-LIMIT-429"
                    is com.example.data.llm.LlmError.Timeout -> "ERR-LLM-TIMEOUT"
                    is com.example.data.llm.LlmError.Blocked -> "ERR-LLM-BLOCKED"
                    is com.example.data.llm.LlmError.Http -> "ERR-LLM-HTTP-${turnErr.code}"
                    is com.example.data.llm.LlmError.Parse -> "ERR-LLM-PARSE"
                    is com.example.data.llm.LlmError.Other ->
                        if (_llmConfig.value.provider == LLMProvider.NATIVE) "ERR-NATIVE-INFER" else "ERR-LLM-NETWORK"
                    null -> null
                }
                val evDomain = if (_llmConfig.value.provider == LLMProvider.NATIVE) {
                    com.example.data.diagnostics.ErrorDomain.LLM_ON_DEVICE
                } else {
                    com.example.data.diagnostics.ErrorDomain.LLM_CLOUD
                }
                val ev = com.example.data.diagnostics.AppErrorReporter.report(
                    domain = evDomain,
                    code = explicitCode ?: if (canConfigureAi) "ERR-LLM-NOT-CONFIGURED" else "ERR-CHAT-TURN",
                    operation = "BaseViewModel.sendMessage",
                    throwable = e,
                    userMessage = errMsg,
                    metadata = mapOf(
                        "provider" to _llmConfig.value.provider.name,
                        "sessionLang" to (sessionLang ?: "unset"),
                        "correlationId" to correlationId
                    )
                )
                // Turno já invalidado por cancelamento forçado: não exibe erro de um turno abandonado.
                if (isCurrentTurn()) {
                    _chatTurnError.value = com.example.model.ChatTurnError(
                        lastUserText = text,
                        message = errMsg,
                        canConfigureAi = canConfigureAi,
                        diagnosticCode = ev?.code,
                        diagnosticEventId = ev?.id,
                        conversaId = targetConversaId.takeIf { it.isNotBlank() }
                    )
                    // C13: arma o reenvio automático único quando a rede voltar.
                    offlineAutoRetryArmed = turnErr is com.example.data.llm.LlmError.Offline
                    _lastFallbackNotice.value = "Erro na conversa: $errMsg"
                }
            } finally {
                if (optimisticId != null) {
                    _optimisticUserMessages.update { list -> list.filterNot { it.second.id == optimisticId } }
                }
                // Só o turno vigente reseta o estado compartilhado (um reset forçado já o fez).
                if (isCurrentTurn()) {
                    activeGenerationJob = null
                    _streamingReplyText.value = null
                    _isGenerating.value = false
                    _generationConversaId.value = null
                    markGenerationTurnFinished(turnTracker)
                }
            }
        }
        return true
    }

    /** Atualiza etapa (STREAMING / FALLBACK_CLOUD) e tok/s a partir do texto acumulado do stream. */
    private fun onGenerationStreamProgress(tracker: GenerationTurnTracker, accumulated: String, nowMs: Long) {
        if (accumulated.isEmpty()) {
            // O FallbackChain zera o texto ao trocar de backend; vindo do motor local = fallback p/ nuvem.
            if (tracker.hadStreamText && tracker.isNativeProvider) {
                _generationPhase.value = GenerationPhase.FALLBACK_CLOUD
            }
            tracker.hadStreamText = false
            tracker.firstChunkAtMs = 0L
            tracker.firstChunkChars = 0
            tracker.lastTpsUpdateMs = 0L
            _tokensPerSecond.value = null
            return
        }
        if (!tracker.hadStreamText) {
            tracker.hadStreamText = true
            tracker.firstChunkAtMs = nowMs
            tracker.firstChunkChars = accumulated.length
        }
        if (_generationPhase.value != GenerationPhase.FALLBACK_CLOUD &&
            _generationPhase.value != GenerationPhase.STREAMING
        ) {
            _generationPhase.value = GenerationPhase.STREAMING
        }
        if (tracker.lastTpsUpdateMs == 0L || nowMs - tracker.lastTpsUpdateMs >= TPS_UPDATE_INTERVAL_MS) {
            val tps = GenerationPhase.estimateTokensPerSecond(
                generatedChars = accumulated.length - tracker.firstChunkChars,
                elapsedMs = nowMs - tracker.firstChunkAtMs
            )
            if (tps != null) {
                tracker.lastTpsUpdateMs = nowMs
                _tokensPerSecond.value = tps
            }
        }
    }

    /**
     * Observa o motor on-device durante o turno para refletir LOADING_MODEL / PREFILL e detectar
     * o fallback para nuvem quando a inferência local termina sem tokens.
     */
    private fun startGenerationPhaseMonitor(turnSeq: Long, tracker: GenerationTurnTracker) {
        generationPhaseMonitorJob?.cancel()
        generationPhaseMonitorJob = null
        if (!tracker.isNativeProvider) return
        val native = nativeLlmManagerOrNull ?: return
        generationPhaseMonitorJob = viewModelScope.launch {
            combine(native.isPreparingModel, native.isRunningInference) { preparing, running ->
                preparing to running
            }.collect { (preparing, running) ->
                if (generationSeq.get() != turnSeq || tracker.finished) return@collect
                if (running) tracker.sawNativeInference = true
                _generationPhase.value = GenerationPhase.resolveNativePhase(
                    current = _generationPhase.value,
                    isPreparingModel = preparing,
                    isRunningInference = running,
                    sawNativeInference = tracker.sawNativeInference,
                    fallbackPossible = tracker.nativeCloudFallbackPossible
                )
            }
        }
    }

    private fun markGenerationTurnFinished(tracker: GenerationTurnTracker) {
        tracker.finished = true
        generationPhaseMonitorJob?.cancel()
        generationPhaseMonitorJob = null
        _generationPhase.value = GenerationPhase.IDLE
    }

    /**
     * Garante que a UI saia do estado de geração em até [CANCEL_DEADLINE_MS] mesmo se o backend
     * demorar a reconhecer o cancelamento. O turno é invalidado (callbacks atrasados são ignorados);
     * a resposta parcial continua sendo salva pelo próprio Job quando ele terminar.
     */
    private fun enforceCancellationDeadline(job: Job) {
        val turnSeq = generationSeq.get()
        cancelDeadlineJob?.cancel()
        cancelDeadlineJob = viewModelScope.launch {
            val completed = withTimeoutOrNull(CANCEL_DEADLINE_MS) {
                job.join()
                true
            } ?: false
            if (!completed && generationSeq.get() == turnSeq && activeGenerationJob === job) {
                forceResetGenerationState()
            }
        }
    }

    private fun forceResetGenerationState() {
        generationSeq.incrementAndGet()
        activeGenerationJob = null
        generationPhaseMonitorJob?.cancel()
        generationPhaseMonitorJob = null
        _streamingReplyText.value = null
        _liveStreamingWordState.value = LiveStreamingWordState()
        _generationPhase.value = GenerationPhase.IDLE
        _isGenerating.value = false
        _generationConversaId.value = null
    }

    /**
     * Cancela a geração em andamento (botão "Parar"): interrompe o stream nativo/nuvem e
     * deixa o estado consistente em até ~300 ms (`isGenerating = false`, etapa IDLE). A resposta
     * parcial não vazia é preservada, como em [stopGeneration].
     */
    fun cancelGeneration(onStopAudio: () -> Unit = {}) {
        stopGeneration(onStopAudio)
    }

    /** Interrompe geração em andamento preservando resposta parcial não vazia (RF-92 / E43 + RF-97 / E43.1). */
    fun stopGeneration(onStopAudio: () -> Unit = {}) {
        com.example.data.diagnostics.AppErrorReporter.runCatchingReported(
            domain = com.example.data.diagnostics.ErrorDomain.LLM_ON_DEVICE,
            code = "ERR-STOP-NATIVE-LLM",
            operation = "BaseViewModel.stopGeneration.native",
            severity = com.example.data.diagnostics.ErrorSeverity.WARN
        ) {
            com.example.data.llm.NativeLlmManager.getInstance(getApplication()).cancelGeneration()
        }
        com.example.data.diagnostics.AppErrorReporter.runCatchingReported(
            domain = com.example.data.diagnostics.ErrorDomain.SPEECH_AUDIO,
            code = "ERR-STOP-AUDIO",
            operation = "BaseViewModel.stopGeneration.audio",
            userMessage = "Não foi possível interromper a reprodução de áudio.",
            severity = com.example.data.diagnostics.ErrorSeverity.WARN
        ) {
            onStopAudio()
        }
        val job = activeGenerationJob
        if (job != null && !job.isCompleted) stopRequestedAtMs = System.currentTimeMillis()
        job?.cancel()
        if (job != null && !job.isCompleted) {
            // O backend pode demorar a reconhecer o cancelamento: aplica o prazo de UI (~300 ms).
            enforceCancellationDeadline(job)
        }
    }

    /** Regenera a última resposta da IA mantendo a mesma pergunta/contexto (RF-92 / E43 + RF-97 / E43.1). */
    fun regenerateLastResponse(onAiReplyReady: (String) -> Unit = {}) {
        // C3: reserva primeiro; só então apaga a resposta antiga no Room.
        if (!reserveGeneration()) return
        val convId = activeConversaId.value
        viewModelScope.launch {
            var handedOff = false
            try {
                val userText = chatRepository.prepareRegenerateLastTurn(convId)
                if (!userText.isNullOrBlank()) {
                    handedOff = true
                    sendMessageInternal(
                        text = userText,
                        skipUserInsert = true,
                        alreadyReserved = true,
                        onAiReplyReady = onAiReplyReady
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.STORAGE_SECURITY,
                    code = "ERR-CHAT-REGENERATE",
                    operation = "BaseViewModel.regenerateLastResponse",
                    throwable = e,
                    userMessage = "Não foi possível preparar a regeneração da resposta.",
                    metadata = mapOf("conversaId" to convId)
                )
                _lastFallbackNotice.value = "Erro ao regenerar resposta: ${e.message ?: "falha inesperada"}"
            } finally {
                if (!handedOff) _isGenerating.value = false
            }
        }
    }

    /** Edita a mensagem do usuário, limpa respostas subsequentes e reenvia (RF-92 / E43 + RF-97 / E43.1). */
    fun editAndResubmitLastUserMessage(
        messageId: String,
        newText: String,
        onAiReplyReady: (String) -> Unit = {}
    ) {
        if (newText.isBlank()) return
        if (!reserveGeneration()) return
        val convId = activeConversaId.value
        val trimmed = newText.trim()
        viewModelScope.launch {
            var handedOff = false
            try {
                val updated = chatRepository.prepareEditAndResubmit(
                    conversaId = convId,
                    userMessageId = messageId,
                    newText = trimmed
                )
                if (updated) {
                    handedOff = true
                    sendMessageInternal(
                        text = trimmed,
                        skipUserInsert = true,
                        alreadyReserved = true,
                        onAiReplyReady = onAiReplyReady
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.STORAGE_SECURITY,
                    code = "ERR-CHAT-EDIT-RESUBMIT",
                    operation = "BaseViewModel.editAndResubmitLastUserMessage",
                    throwable = e,
                    userMessage = "Não foi possível atualizar a mensagem editada.",
                    metadata = mapOf("conversaId" to convId, "messageId" to messageId)
                )
                _lastFallbackNotice.value = "Erro ao reenviar mensagem editada: ${e.message ?: "falha inesperada"}"
            } finally {
                if (!handedOff) _isGenerating.value = false
            }
        }
    }

    fun retryLastTurn(onAiReplyReady: (String) -> Unit = {}) {
        val err = _chatTurnError.value ?: return
        sendMessage(
            text = err.lastUserText,
            skipUserInsert = true,
            onAiReplyReady = onAiReplyReady
        )
    }

    fun clearChatTurnError() {
        _chatTurnError.value = null
    }

    fun analyzeMessageOnDemand(aiMessageId: String) {
        viewModelScope.launch {
            try {
                val ok = chatRepository.analyzeMessageOnDemand(
                    aiMessageId = aiMessageId,
                    config = _llmConfig.value,
                    uiLanguage = _language.value.name.lowercase()
                )
                if (!ok) {
                    _lastFallbackNotice.value = chatRepository.phase2FailureNotice.value
                        ?: "Não foi possível analisar a mensagem. Toque em 'Tentar análise' novamente."
                } else {
                    chatRepository.clearPhase2FailureNotice()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.LLM_CLOUD,
                    code = "ERR-CHAT-ANALYZE-ONDEMAND",
                    operation = "BaseViewModel.analyzeMessageOnDemand",
                    throwable = e,
                    userMessage = "Não foi possível analisar a mensagem sob demanda.",
                    metadata = mapOf("aiMessageId" to aiMessageId)
                )
                _lastFallbackNotice.value = "Erro na análise da mensagem: ${e.message ?: "falha inesperada"}"
            }
        }
    }

    // Retention State mutations in Room (Motor FSRS-4.5 Real — ADR-0008)
    fun confirmReviewSuccess(lemmaId: String) {
        repository.confirmReviewSuccess(lemmaId)
        studyRhythmRepository.recordStudyActivity()
        recordTetrisPracticeFromLemmaId(lemmaId)
    }
    fun confirmReviewEasy(lemmaId: String) {
        repository.confirmReviewEasy(lemmaId)
        studyRhythmRepository.recordStudyActivity()
        recordTetrisPracticeFromLemmaId(lemmaId)
    }
    fun confirmReviewForgot(lemmaId: String) {
        repository.confirmReviewForgot(lemmaId)
        studyRhythmRepository.recordStudyActivity()
    }
    fun markMastered(lemmaId: String) = repository.markMastered(lemmaId)
    fun restoreLemma(lemmaId: String) = repository.restoreLemma(lemmaId)
    fun resetDatabase() = repository.resetRetentionDatabase()

    fun wipeAllUserData() {
        viewModelScope.launch {
            try {
                repository.wipeAllDataSafely()
                chatDraftStore.clearAll()
                userLanguageProfileRepository.clearAll()
                externalLlmSyncManager.clearImportedHistory()
                dailySessionRepository.clearAll()
                studyRhythmRepository.clearHistory()
                _excludeDocumentFromNextTurn.value = false
                chatRepository.ensureDefaultConversaExists()
                // S7 (LGPD art. 18 VI): "apagar tudo" também esquece credenciais, tokens de
                // conectores, registro de diagnóstico, métricas e cache de áudio TTS.
                forgetCredentialsAndDiagnostics()
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.STORAGE_SECURITY,
                    code = "ERR-STORAGE-WIPE",
                    operation = "BaseViewModel.wipeAllUserData",
                    throwable = e,
                    userMessage = "Não foi possível limpar todos os dados locais."
                )
                _lastFallbackNotice.value = "Erro ao limpar dados locais: ${e.message ?: "falha inesperada"}"
            }
        }
    }

    /**
     * S7: esquece tudo o que identifica o usuário fora do Room — chaves de API (Gemini/OpenAI-compat),
     * token Hugging Face, webhook Notion, token Google Docs, `error_log.jsonl`/`last_crash.json`,
     * métricas locais e o cache de áudio TTS. Cada passo é isolado em `runCatching` para que uma
     * falha pontual não impeça os demais.
     */
    private fun forgetCredentialsAndDiagnostics() {
        val app = getApplication<Application>()
        runCatching {
            _llmConfig.value = _llmConfig.value.copy(geminiApiKey = "", customApiKey = "")
            com.example.data.llm.LlmSettingsRepository.clearSecrets(app)
        }
        runCatching { com.example.data.llm.NativeLlmManager.getInstance(app).updateHfToken("") }
        runCatching { pluginRegistry.updateNotionWebhookUrl("") }
        runCatching { pluginRegistry.updateGoogleDocsAccessToken("") }
        runCatching { com.example.data.diagnostics.AppErrorReporter.clearAll() }
        runCatching { com.example.data.diagnostics.AppMetricsTracker.clearAll() }
        runCatching { com.example.core.tts.TtsDiskCache(app).clear() }
    }

    fun reviewLemmaWithFsrs(lemmaId: String, rating: com.example.model.FSRSRating) {
        viewModelScope.launch {
            repository.reviewLemmaWithFsrs(lemmaId, rating)
            studyRhythmRepository.recordStudyActivity()
            if (rating != com.example.model.FSRSRating.AGAIN) {
                recordTetrisPracticeFromLemmaId(lemmaId)
            }
        }
    }

    fun reviewLemmaWithFsrsOptimistic(
        lemmaId: String,
        rating: com.example.model.FSRSRating,
        onSettled: () -> Unit = {},
        onError: (Throwable) -> Unit = {},
        studyMode: String = "NORMAL"
    ) {
        viewModelScope.launch {
            val res = runCatching {
                repository.reviewLemmaWithFsrsReceipt(
                    id = lemmaId,
                    rating = rating,
                    studyMode = studyMode,
                    desiredRetention = studyPreferencesState.value.desiredRetention
                )
            }
            res.onSuccess { receipt ->
                _lastReviewReceipt.value = receipt
                studyRhythmRepository.recordStudyActivity()
                targetLanguage.value?.let { dailySessionRepository.recordReview(it) }
                if (rating != com.example.model.FSRSRating.AGAIN) {
                    recordTetrisPracticeFromLemmaId(lemmaId)
                }
                com.example.widget.LexiDueCardsWidgetProvider.requestRefresh(getApplication())
                onSettled()
            }.onFailure { err ->
                com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.STORAGE_SECURITY,
                    code = "ERR-FSRS-OPTIMISTIC-ROLLBACK",
                    operation = "BaseViewModel.reviewLemmaWithFsrsOptimistic",
                    throwable = err,
                    userMessage = "Falha ao salvar revisão FSRS; o cartão foi restaurado na fila.",
                    metadata = mapOf("lemmaId" to lemmaId, "rating" to rating.name)
                )
                onError(err)
            }
        }
    }

    suspend fun undoLastFsrsReview(receipt: com.example.data.FsrsReviewReceipt): Boolean {
        val reverted = repository.undoFsrsReview(receipt)
        if (reverted && _lastReviewReceipt.value?.logId == receipt.logId) {
            _lastReviewReceipt.value = null
        }
        if (reverted) {
            com.example.widget.LexiDueCardsWidgetProvider.requestRefresh(getApplication())
        }
        return reverted
    }

    fun suspendCard(id: String, suspended: Boolean) {
        viewModelScope.launch { repository.suspendLemma(id, suspended) }
    }

    fun buryCardToday(id: String) {
        viewModelScope.launch { repository.buryLemmaToday(id) }
    }

    fun ignoreCard(id: String, ignored: Boolean) {
        viewModelScope.launch { repository.ignoreLemma(id, ignored) }
    }

    fun editCardContent(id: String, translation: String, exampleSentence: String) {
        viewModelScope.launch { repository.updateLemmaContent(id, translation, exampleSentence) }
    }

    fun saveCardMnemonic(id: String, mnemonic: String) {
        viewModelScope.launch { repository.saveLemmaMnemonic(id, mnemonic) }
    }

    suspend fun generateLeechMnemonic(lemma: String, translation: String, targetLang: String?): String? {
        return llmManager.generateLeechMnemonic(lemma, translation, targetLang, llmConfig.value).getOrNull()
    }

    suspend fun generateNewExampleForCard(lemma: String, translation: String, targetLang: String?): String? {
        return llmManager.generateNewExampleSentence(lemma, translation, targetLang, llmConfig.value).getOrNull()
    }

    fun createCorrectionCard(wrongText: String, correctedText: String) {
        viewModelScope.launch {
            repository.createCorrectionCard(
                wrongText = wrongText,
                correctedText = correctedText,
                targetLanguage = activeSessionTargetLanguage.value ?: targetLanguage.value
            )
        }
    }

    fun saveSummaryWordsBatch(words: List<Pair<String, String>>) {
        viewModelScope.launch {
            var count = 0
            words.forEach { (word, pt) ->
                if (word.isNotBlank()) {
                    repository.saveBonusWordToSrs(word, pt, "")
                    count++
                }
            }
            targetLanguage.value?.let { dailySessionRepository.markCompleted(it, savedCardsCount = count) }
        }
    }

    suspend fun generateReplyHints(lastTutorMsg: String, cefr: String): List<Pair<String, String>> {
        val lang = activeSessionTargetLanguage.value ?: targetLanguage.value
        return llmManager.generateReplyHints(lastTutorMsg, lang, cefr, llmConfig.value)
            .getOrDefault(emptyList())
    }

    fun saveBonusWordToSrs(word: String, translation: String, contextSentence: String = "") {
        viewModelScope.launch {
            repository.saveBonusWordToSrs(word, translation, contextSentence)
        }
    }

    /**
     * PL1 (relatório 2026-12-12): uma única máquina de SRS. Os plugins que "avançam o 3+2"
     * (Socratic, Storie, Leitor, Lyrics) passam a registrar uma revisão FSRS `GOOD`; o
     * `retentionState` continua derivado de reps/stability pelo [VocabularyRepository].
     */
    fun advanceRetention3Plus2(lemmaId: String) {
        viewModelScope.launch {
            repository.reviewLemmaWithFsrsReceipt(
                id = lemmaId,
                rating = com.example.model.FSRSRating.GOOD,
                studyMode = "PLUGIN"
            )
        }
    }

    /** PL1: falha de recall em plugin = revisão FSRS `AGAIN` (não zera mais `dueAt` fora do FSRS). */
    fun failRetention3Plus2(lemmaId: String) {
        viewModelScope.launch {
            repository.reviewLemmaWithFsrsReceipt(
                id = lemmaId,
                rating = com.example.model.FSRSRating.AGAIN,
                studyMode = "PLUGIN"
            )
        }
    }

    fun extractArticleLemmas(title: String, words: List<String>) {
        val activeLang = activeSessionTargetLanguage.value ?: targetLanguage.value ?: return
        viewModelScope.launch {
            spacedRepetitionEngine.registerExtractedLemmas(
                documentoId = "doc_article_${title.hashCode().toUInt().toString(16)}",
                documentName = title,
                words = words,
                targetLanguage = activeLang
            )
            // PL2: cards extraídos nascem com tradução = palavra; enfileira o enriquecimento LLM
            // (tradução + frase) para os modos Reverso/Contexto/Escrita ficarem utilizáveis.
            repository.triggerBatchTranslationEnrichment(llmManager = llmManager, languageCode = activeLang)
        }
    }

    fun ingestDocument(name: String, inputStream: InputStream, language: String? = null) {
        val armedConvId = attachNextImportToConversaId
        val armedToActive = attachNextImportToActiveFlag
        disarmAttachNextImport()
        // O stream só pode ser lido uma vez: os bytes lidos ficam guardados para o "tentar de novo".
        val bytesHolder = java.util.concurrent.atomic.AtomicReference<ByteArray?>(null)
        launchDocumentImport(name, language, armedConvId, armedToActive, bytesHolder) {
            withContext(Dispatchers.IO) {
                try {
                    inputStream.use { com.example.data.PdfTextExtractor.readBoundedBytes(it) }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    /**
     * Importação de documento (PDF/TXT), reportada no sheet "Tarefas" com id estável pelo nome,
     * progresso por etapa (leitura → idioma → extração → vínculo), cancelamento e "tentar de novo"
     * (reaproveita os bytes já lidos).
     */
    private fun launchDocumentImport(
        name: String,
        language: String?,
        armedConvId: String?,
        armedToActive: Boolean,
        bytesHolder: java.util.concurrent.atomic.AtomicReference<ByteArray?>,
        readBytes: suspend () -> ByteArray?
    ) {
        _importUiState.value = ImportUiState.Processing(name)
        viewModelScope.launch {
            try {
                runTrackedTask<Result<Any?>>(
                    taskId = documentImportTaskId(name),
                    title = I18n.formatOr("task_import_title", "Importar \"$name\"", name),
                    initialDetail = I18n.tOr("task_import_reading_file", "Lendo arquivo…"),
                    onRetry = {
                        launchDocumentImport(name, language, armedConvId, armedToActive, bytesHolder) {
                            bytesHolder.get()
                        }
                    },
                    successDetail = { I18n.tOr("task_import_done", "Vocabulário extraído") },
                    failureMessage = { res -> res.exceptionOrNull()?.let { it.message ?: I18n.formatOr("task_import_file_failed", "Falha ao importar \"$name\".", name) } },
                    // Sem os bytes (stream ilegível ou > 10 MB) ou com conteúdo não suportado
                    // (binário, PDF sem texto...) o retry falharia sempre: fecha como FAILED sem
                    // "Tentar de novo". Falhas transitórias depois da leitura (LLM/IO) mantêm o
                    // retry, que reaproveita os bytes guardados.
                    failureRetryable = { res -> isDocumentImportRetryable(res) }
                ) { progress ->
                    val bytes = bytesHolder.get() ?: readBytes()?.also { bytesHolder.set(it) }
                    if (bytes == null) {
                        val message = I18n.formatOr(
                            "task_import_file_unreadable",
                            "Não foi possível ler \"$name\" (erro de leitura ou arquivo acima de 10 MB). Escolha o arquivo de novo.",
                            name
                        )
                        _importUiState.value = ImportUiState.Error(message)
                        return@runTrackedTask Result.failure(DocumentUnreadableException(message))
                    }
                    progress.report(0.2f, I18n.tOr("task_import_detecting_language", "Detectando idioma…"))
                    ingestDocumentBytes(name, bytes, language, armedConvId, armedToActive, progress)
                }
            } catch (ce: CancellationException) {
                if (_importUiState.value is ImportUiState.Processing) {
                    _importUiState.value = ImportUiState.Idle
                }
                throw ce
            }
        }
    }

    private suspend fun ingestDocumentBytes(
        name: String,
        bytes: ByteArray,
        language: String?,
        armedConvId: String?,
        armedToActive: Boolean,
        progress: TrackedTaskProgress
    ): Result<Any?> {
        val chatLang = resolveActiveChatLanguage(armedConvId)
        val policy = if (armedToActive || armedConvId != null) {
            val sampleText = withContext(Dispatchers.IO) {
                val isPdf = name.endsWith(".pdf", ignoreCase = true) ||
                    com.example.data.PdfTextExtractor.isPdfHeader(bytes)
                if (isPdf) {
                    (com.example.data.PdfTextExtractor.extractTextFromBytes(bytes, getApplication())
                        as? com.example.data.PdfExtractionResult.Success)?.text.orEmpty()
                } else {
                    bytes.copyOf(minOf(bytes.size, 8192)).toString(Charsets.UTF_8)
                }
            }
            resolveChatImportPolicy(
                sampleText = sampleText,
                explicitLanguage = language,
                chatLanguage = chatLang
            )
        } else {
            ChatImportPolicy(
                ingestLanguage = language,
                extractToLexicon = true,
                mismatchDetectedBcp47 = null
            )
        }
        progress.report(0.4f, I18n.tOr("task_import_extracting", "Extraindo vocabulário…"))
        val res = repository.ingestDocumentBytesSuspend(
            name = name,
            bytes = bytes,
            language = policy.ingestLanguage,
            extractToLexicon = policy.extractToLexicon
        )
        res.onSuccess { (docId, detectedLang) ->
            progress.report(0.9f, I18n.tOr("task_import_linking", "Vinculando à conversa…"))
            if (policy.mismatchDetectedBcp47 != null && chatLang != null) {
                _chatLanguageMismatchNotice.value = ChatLanguageMismatchNotice(
                    documentName = name,
                    detectedLanguageCode = policy.mismatchDetectedBcp47,
                    chatLanguageCode = chatLang
                )
            }
            associateDocWithChatSession(docId, armedConvId, armedToActive)
            _activeTab.value = 1
            _importUiState.value = ImportUiState.Success(
                documentId = docId,
                fileName = name,
                detectedLanguage = detectedLang
            )
        }.onFailure { err ->
            _importUiState.value = ImportUiState.Error(
                err.message ?: "Falha ao processar \"$name\"."
            )
        }
        return res
    }

    fun exportAsJson(): String = repository.exportAsJson(lemmas.value)
    fun exportAsAnki(): String = repository.exportAsAnkiCsv(lemmas.value)

    // ─────────────────────────────────────────────────────────────
    // Ponte de Estudo em LLM Externa (E52 / RF-133..136)
    // ─────────────────────────────────────────────────────────────
    fun buildExternalLlmPrompt(options: ExternalPromptOptions = ExternalPromptOptions()): String {
        val langCode = activeSessionTargetLanguage.value ?: targetLanguage.value
        if (langCode.isNullOrBlank()) {
            return "Configure primeiro um idioma de estudo em Ajustes > Idiomas para gerar o prompt de sessão externa."
        }
        val customProfile = userLanguagesState.value.customProfiles
            .firstOrNull {
                it.bcp47Locale.equals(langCode, ignoreCase = true) ||
                    it.isoCode.equals(LanguageCatalog.normalizeIsoCode(langCode), ignoreCase = true)
            }
        val preset = com.example.data.language.LanguagePresetRegistry.forCode(langCode)
        val langName = customProfile?.displayName ?: preset.displayNamePt
        val directive = customProfile?.pedagogicalDirective ?: preset.tutorLanguageDirective
        val dailyWords = getDailyTargetSlots().map { it.lemma }
        val nowMs = System.currentTimeMillis()
        val difficultWords = lemmas.value
            .filter { it.isDifficult || (it.retentionState in 1..2 && it.dueAt <= nowMs) }
            .map { it.lemma }
        return ExternalLlmPromptBuilder.buildPrompt(
            targetLanguageCode = langCode,
            targetLanguageName = langName,
            customDirective = directive,
            uiLanguage = _language.value,
            options = options,
            dailyWords = dailyWords,
            difficultWords = difficultWords,
            recurringErrors = errosRecorrentes.value
        )
    }

    suspend fun previewExternalLlmJsonSuspend(rawJson: String): Result<ExternalSyncDryRunPreview> {
        val parsed = ExternalLlmSyncParser.parse(
            rawInput = rawJson,
            defaultLanguage = activeSessionTargetLanguage.value
        )
        val payload = parsed.getOrElse { return Result.failure(it) }
        return runCatching { externalLlmSyncManager.buildDryRunPreview(payload) }
    }

    fun previewExternalLlmJson(
        rawJson: String,
        onResult: (Result<ExternalSyncDryRunPreview>) -> Unit
    ) {
        viewModelScope.launch {
            // O diálogo fecha a tarefa do sheet "Tarefas" no callback: ele é chamado em toda saída
            // (sucesso, falha, exceção inesperada ou cancelamento do ViewModel).
            var delivered = false
            try {
                val result = try {
                    previewExternalLlmJsonSuspend(rawJson)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Result.failure(e)
                }
                delivered = true
                onResult(result)
            } finally {
                if (!delivered) {
                    onResult(Result.failure(CancellationException(I18n.tOr("task_external_sync_analysis_interrupted", "Análise interrompida."))))
                }
            }
        }
    }

    suspend fun commitExternalLlmSyncSuspend(
        preview: ExternalSyncDryRunPreview,
        selectedWordIndices: Set<Int>,
        selectedErrorIndices: Set<Int>,
        saveConversation: Boolean,
        allowDuplicateOverride: Boolean = false,
        onProgress: ((done: Int, total: Int) -> Unit)? = null
    ): Result<ExternalSyncCommitResult> = externalLlmSyncManager.commitSync(
        preview = preview,
        selectedWordIndices = selectedWordIndices,
        selectedErrorIndices = selectedErrorIndices,
        saveConversation = saveConversation,
        boardSize = _tetrisBoardSize.value,
        allowDuplicateOverride = allowDuplicateOverride,
        onProgress = onProgress
    )

    fun commitExternalLlmSync(
        preview: ExternalSyncDryRunPreview,
        selectedWordIndices: Set<Int>,
        selectedErrorIndices: Set<Int>,
        saveConversation: Boolean,
        allowDuplicateOverride: Boolean = false,
        onResult: (Result<ExternalSyncCommitResult>) -> Unit
    ) {
        val taskId = com.example.ui.components.EXTERNAL_SYNC_COMMIT_TASK_ID
        viewModelScope.launch {
            // O diálogo registra a tarefa (mesmo id) e a fecha no callback; aqui só o progresso
            // real (itens gravados / total), limitado a ~4 atualizações por segundo.
            var delivered = false
            try {
                val result = try {
                    commitExternalLlmSyncSuspend(
                        preview = preview,
                        selectedWordIndices = selectedWordIndices,
                        selectedErrorIndices = selectedErrorIndices,
                        saveConversation = saveConversation,
                        allowDuplicateOverride = allowDuplicateOverride,
                        onProgress = { done, total ->
                            val last = done >= total
                            if (total > 0 && trackedTaskThrottle.tryAcquire(taskId, force = last)) {
                                backgroundTaskCenter.update(
                                    taskId,
                                    progress = done.toFloat() / total.toFloat(),
                                    detail = I18n.formatOr("task_external_sync_writing_progress", "Gravando $done de $total item(ns)…", done, total)
                                )
                            }
                        }
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Result.failure(e)
                }
                delivered = true
                onResult(result)
            } finally {
                trackedTaskThrottle.reset(taskId)
                if (!delivered) {
                    onResult(Result.failure(CancellationException(I18n.tOr("task_external_sync_commit_interrupted", "Oficialização interrompida."))))
                }
            }
        }
    }

    // 7. Laboratório de Escrita State & Actions
    private val _writingDraftText = MutableStateFlow("")
    val writingDraftText: StateFlow<String> = _writingDraftText.asStateFlow()

    private val _canvasStrokes = MutableStateFlow<List<CanvasStroke>>(emptyList())
    val canvasStrokes: StateFlow<List<CanvasStroke>> = _canvasStrokes.asStateFlow()

    private val _redoStrokes = MutableStateFlow<List<CanvasStroke>>(emptyList())
    val redoStrokes: StateFlow<List<CanvasStroke>> = _redoStrokes.asStateFlow()

    private val _showRuledLines = MutableStateFlow(true)
    val showRuledLines: StateFlow<Boolean> = _showRuledLines.asStateFlow()

    private val _writingAnalysisResult = MutableStateFlow<WritingAnalysisResult?>(null)
    val writingAnalysisResult: StateFlow<WritingAnalysisResult?> = _writingAnalysisResult.asStateFlow()

    private val _isPerformingOcr = MutableStateFlow(false)
    val isPerformingOcr: StateFlow<Boolean> = _isPerformingOcr.asStateFlow()

    private val _isAnalyzingWriting = MutableStateFlow(false)
    val isAnalyzingWriting: StateFlow<Boolean> = _isAnalyzingWriting.asStateFlow()

    private val _writingOcrNotice = MutableStateFlow<String?>(null)
    val writingOcrNotice: StateFlow<String?> = _writingOcrNotice.asStateFlow()

    fun updateWritingDraftText(text: String) {
        _writingDraftText.value = text
    }

    fun addCanvasStroke(stroke: CanvasStroke) {
        _canvasStrokes.value = _canvasStrokes.value + stroke
        _redoStrokes.value = emptyList()
    }

    fun removeCanvasStroke(stroke: CanvasStroke) {
        val current = _canvasStrokes.value
        if (current.contains(stroke)) {
            _canvasStrokes.value = current - stroke
            _redoStrokes.value = _redoStrokes.value + stroke
        }
    }

    fun removeCanvasStrokes(strokesToRemove: List<CanvasStroke>) {
        if (strokesToRemove.isEmpty()) return
        val current = _canvasStrokes.value
        val newStrokes = current.filterNot { it in strokesToRemove }
        if (newStrokes.size != current.size) {
            _canvasStrokes.value = newStrokes
            _redoStrokes.value = _redoStrokes.value + strokesToRemove
        }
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

    fun clearCanvasStrokes() {
        _canvasStrokes.value = emptyList()
        _redoStrokes.value = emptyList()
    }

    fun toggleRuledLines() {
        _showRuledLines.value = !_showRuledLines.value
    }

    fun runHandwritingOcr(base64Image: String, onTranscribed: (String) -> Unit) {
        viewModelScope.launch {
            _isPerformingOcr.value = true
            _writingOcrNotice.value = null
            try {
                val res = llmManager.performHandwritingOcr(base64Image, _llmConfig.value)
                res.onSuccess { text ->
                    _writingDraftText.value = text
                    _writingOcrNotice.value = "Transcrição concluída com fidelidade"
                    onTranscribed(text)
                }.onFailure { err ->
                    _writingOcrNotice.value = "Erro na transcrição: ${err.message}"
                }
            } finally {
                _isPerformingOcr.value = false
            }
        }
    }

    fun runWritingAnalysis(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            _isAnalyzingWriting.value = true
            try {
                val resolvedLang = activeSessionTargetLanguage.value ?: targetLanguage.value
                if (resolvedLang == null) {
                    _writingAnalysisResult.value = null
                    _writingOcrNotice.value =
                        "Escolha o idioma que você quer aprender antes de analisar a escrita."
                    return@launch
                }
                val res = llmManager.analyzeWriting(
                    text = text,
                    config = _llmConfig.value,
                    targetLanguageCode = resolvedLang
                )
                res.onSuccess { analysis ->
                    _writingAnalysisResult.value = analysis
                }.onFailure {
                    _writingAnalysisResult.value = null
                }
            } finally {
                _isAnalyzingWriting.value = false
            }
        }
    }

    fun clearWritingAnalysis() {
        _writingAnalysisResult.value = null
    }

    // ─────────────────────────────────────────────────────────────
    // Vocabolario Extended Properties (❤️ Favoritos & ⚠️ Difíceis)
    // ─────────────────────────────────────────────────────────────
    val favoritesSet: StateFlow<Set<String>> = repository.favoritesSet
    val difficultSet: StateFlow<Set<String>> = repository.difficultSet

    fun toggleFavorite(lemmaIdOrWord: String) {
        repository.toggleFavorite(lemmaIdOrWord)
    }

    fun setFavorite(lemmaIdOrWord: String, isFavorite: Boolean) {
        repository.setFavorite(lemmaIdOrWord, isFavorite)
    }

    fun setDifficult(lemmaIdOrWord: String, isDifficult: Boolean, source: String = "") {
        repository.setDifficult(lemmaIdOrWord, isDifficult, source)
    }

    fun toggleDifficult(lemmaIdOrWord: String) {
        repository.toggleDifficult(lemmaIdOrWord)
    }

    @androidx.compose.runtime.Immutable
    internal data class LiveStreamingWordState(
        val conversaId: String = "",
        val liveWords: Int = 0,
        val persistedAiMsgId: String? = null
    )

    /** A importação não conseguiu ler os bytes do arquivo (stream com erro ou acima de 10 MB). */
    internal class DocumentUnreadableException(message: String) : IllegalStateException(message)

    companion object {
        internal const val SWR_PREFS_NAME = "lexicage_swr_prefs"
        internal const val KEY_GEMINI_MODELS_SWR_JSON = "gemini_models_swr_json"
        internal const val KEY_GEMINI_MODELS_SWR_TS = "gemini_models_swr_ts"
        internal const val GEMINI_MODELS_SWR_TTL_MS = 6 * 60 * 60 * 1000L

        /** Prazo para a UI sair do estado de geração após "Parar" (requisito: <= 300 ms). */
        internal const val CANCEL_DEADLINE_MS = 250L

        /** Intervalo mínimo entre atualizações de [tokensPerSecond]. */
        internal const val TPS_UPDATE_INTERVAL_MS = 500L

        /** Id estável da tarefa de download de um modelo on-device na [BackgroundTaskCenter]. */
        fun nativeDownloadTaskId(modelId: String): String = "native-model-download:$modelId"

        /** Id estável da importação de um documento (mesmo nome = mesma tarefa / "tentar de novo"). */
        fun documentImportTaskId(fileName: String): String = "document-import:${fileName.trim()}"

        /**
         * `false` quando repetir a importação falharia do mesmo jeito, então a tarefa fecha sem
         * "Tentar de novo":
         * - [DocumentUnreadableException]: falhou antes de ter os bytes (releria o mesmo nada;
         *   o usuário precisa escolher o arquivo de novo);
         * - [com.example.data.UnsupportedDocumentException]: os bytes foram lidos, mas o conteúdo
         *   não serve (binário/formato não suportado, PDF sem texto, com senha ou corrompido).
         * Falhas transitórias (LLM, rede, IO) mantêm o retry, que reaproveita os bytes guardados.
         */
        internal fun isDocumentImportRetryable(result: Result<*>): Boolean =
            when (result.exceptionOrNull()) {
                is DocumentUnreadableException -> false
                is com.example.data.UnsupportedDocumentException -> false
                else -> true
            }

        /** Id estável da importação de texto colado (título + conteúdo). */
        fun textImportTaskId(title: String, rawText: String): String =
            "text-import:${title.trim()}:${Integer.toHexString(rawText.hashCode())}"

        /** Id estável do enriquecimento do card de uma palavra num idioma. */
        fun wordCardEnrichmentTaskId(languageCode: String, word: String): String =
            "word-card-enrich:${languageCode.trim().lowercase()}:${word.trim().lowercase()}"

        /** Enriquecimentos mais rápidos que isso (cache / fallback local) não aparecem no sheet "Tarefas". */
        internal const val WORD_CARD_TASK_REVEAL_DELAY_MS = 700L

        /**
         * Reconcilia mensagens otimistas em memória com a emissão oficial do Room por UUID,
         * garantindo exibição no frame 0 e zero duplicação após persistência.
         */
        internal fun mergeOptimisticMessages(
            persistedMessages: List<ChatMessage>,
            activeConversaId: String,
            optimisticPairs: List<Pair<String, ChatMessage>>
        ): List<ChatMessage> {
            if (optimisticPairs.isEmpty()) return persistedMessages
            val persistedIds = persistedMessages.mapTo(HashSet(persistedMessages.size)) { it.id }
            val pendingForConv = optimisticPairs.mapNotNull { (convId, msg) ->
                if ((convId == activeConversaId || convId.isBlank()) && msg.id !in persistedIds) msg else null
            }
            return if (pendingForConv.isEmpty()) persistedMessages else persistedMessages + pendingForConv
        }

        /**
         * Soma as palavras em streaming apenas enquanto a mensagem persistida [persistedAiMsgId]
         * ainda não apareceu no [Flow] do Room, evitando dupla contagem e flicker na transição.
         */
        internal fun mergePersistedAndStreamingWordStats(
            persistedStats: ConversationWordStats,
            persistedMessageIds: Set<String>,
            activeConversaId: String,
            liveState: LiveStreamingWordState
        ): ConversationWordStats {
            val shouldIncludeLive = liveState.liveWords > 0 &&
                liveState.conversaId.isNotBlank() &&
                liveState.conversaId == activeConversaId &&
                (liveState.persistedAiMsgId == null || liveState.persistedAiMsgId !in persistedMessageIds)
            if (!shouldIncludeLive) return persistedStats
            return ConversationWordStats(
                userWords = persistedStats.userWords,
                aiWords = persistedStats.aiWords + liveState.liveWords,
                totalWords = persistedStats.totalWords + liveState.liveWords
            )
        }
    }
}
