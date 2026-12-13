package com.example.ui

import com.example.ui.theme.onColorFor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.core.study.ChatConversationMode
import com.example.core.study.StudyPreferences
import com.example.data.TetrisBoardSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLanguage
import com.example.data.I18n
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.data.local.Conversa
import com.example.data.local.Documento
import com.example.data.wordcard.EnrichedWordCardUiState
import com.example.model.BonusWord
import com.example.model.ChatMessage
import com.example.model.ChatTurnError
import com.example.model.ConversationWordStats
import com.example.model.LemmaItem
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.speech.SpeechManager
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import androidx.compose.material3.MaterialTheme
import com.example.ui.theme.bouncingClickable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

internal class LayoutCoordsRef(var value: LayoutCoordinates? = null)

@Immutable
internal enum class ChatActiveOverlay {
    NONE,
    SESSION_SHEET,
    TETRIS_SHEET,
    REPLY_HINTS_SHEET,
    WORD_DROP,
    // P15: sheet "Ferramentas da sessão" aberto pelo "+" do composer
    SESSION_TOOLS_SHEET
}

/** Altura do degradê que funde a lista com o composer flutuante (P10). */
private val ComposerFadeHeight = 16.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConversaScreen(
    dailySlots: List<LemmaItem>,
    messages: List<ChatMessage>,
    isListening: Boolean,
    isHandsFree: Boolean,
    isGenerating: Boolean = false,
    streamingReply: String? = null,
    streamingReplyFlow: StateFlow<String?>? = null,
    speechRate: Float,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onSpeechRateChange: (Float) -> Unit,
    onToggleHandsFree: () -> Unit,
    onToggleListening: () -> Unit,
    onSendMessage: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onAskHint: () -> Unit,
    postTurnSrsCard: LemmaItem? = null,
    preloadedSuggestedWord: String? = null,
    srsReviewFeedback: String? = null,
    chatTurnError: ChatTurnError? = null,
    onReviewPostTurnSrsCard: (lemmaId: String, rating: Int) -> Unit = { _, _ -> },
    onDismissPostTurnSrsCard: () -> Unit = {},
    onClearSrsReviewFeedback: () -> Unit = {},
    onRetryLastTurn: () -> Unit = {},
    onOpenAiSettings: () -> Unit = {},
    onConsumePreloadedWord: () -> Unit = {},
    savedLemmaWords: Set<String> = emptySet(),
    onSaveBonusWordToSrs: (BonusWord, String) -> Unit = { _, _ -> },
    conversationWordStats: ConversationWordStats = ConversationWordStats(),
    conversas: List<Conversa> = emptyList(),
    activeConversaId: String = "",
    activeDocument: Documento? = null,
    attachedDocuments: List<Documento> = emptyList(),
    onDetachDocument: (String) -> Unit = {},
    languageMismatchNotice: ChatLanguageMismatchNotice? = null,
    onDismissLanguageMismatchNotice: () -> Unit = {},
    activeSessionTargetLanguage: String? = null,
    targetLanguage: String? = null,
    onGoToSettings: () -> Unit = {},
    aiProviderLabel: String = "",
    isAiConfigured: Boolean = true,
    llmConfig: LLMConfig? = null,
    availableGeminiModels: List<String> = emptyList(),
    onSelectProvider: (LLMProvider) -> Unit = {},
    onSelectGeminiModel: (String) -> Unit = {},
    onOverrideSessionLanguage: (String) -> Unit = {},
    onOpenAddContent: () -> Unit = {},
    onAnalyzeMessageOnDemand: (String) -> Unit = {},
    onPrefetchAudio: (String) -> Unit = {},
    isDeviceOnline: Boolean = true,
    excludeDocumentFromNextTurn: Boolean = false,
    initialDraftText: String = "",
    onDraftChanged: (String) -> Unit = {},
    onStopGeneration: () -> Unit = {},
    onRegenerateLastResponse: () -> Unit = {},
    onEditAndResubmitMessage: (String, String) -> Unit = { _, _ -> },
    onToggleExcludeDocumentFromNextTurn: () -> Unit = {},
    tetrisBoardState: com.example.data.tetris.TetrisBoardState? = null,
    tetrisBoardSize: TetrisBoardSize = TetrisBoardSize.STANDARD_8X8,
    tetrisBackgroundStyle: com.example.data.TetrisBackgroundStyle = com.example.data.TetrisBackgroundStyle.DARK_GAMEBOY,
    tetrisFadeEnabled: Boolean = false,
    tetrisLiquidGravityEnabled: Boolean = true,
    // P15: Tetris desligado por padrão (o usuário liga em "Ferramentas da sessão", pelo "+" do composer).
    isTetrisEnabled: Boolean = false,
    onToggleTetris: () -> Unit = {},
    onTapTetrisWord: (String) -> Unit = {},
    studyPrefs: StudyPreferences = StudyPreferences(),
    dailyTargetLemmas: List<LemmaItem> = emptyList(),
    usedTargetLemmas: Set<String> = emptySet(),
    effectiveCefrLevel: String = "A1",
    returnToCardId: String? = null,
    onCreateCorrectionCard: (wrongText: String, correctedText: String) -> Unit = { _, _ -> },
    onSaveSummaryWords: (List<Pair<String, String>>) -> Unit = {},
    onSelectConversationMode: (ChatConversationMode, String) -> Unit = { _, _ -> },
    onToggleGlobalTranslations: (Boolean) -> Unit = {},
    onRequestReplyHints: suspend (lastTutorMsg: String, cefr: String) -> List<Pair<String, String>> = { _, _ -> emptyList() },
    onReturnToCard: (String) -> Unit = {},
    onToggleMessageFavorite: (String) -> Unit = {},
    onReportAiMessage: (String, String) -> Unit = { _, _ -> },
    wordDropState: EnrichedWordCardUiState? = null,
    onOpenWordDrop: ((word: String, sentenceContext: String, bonusTranslationHint: String) -> Unit)? = null,
    onDismissWordDrop: () -> Unit = {},
    onRefreshWordDropWithAi: () -> Unit = {},
    onPromoteWordDropToFullCard: () -> Unit = {},
    onSpeakIsolatedWord: ((word: String, rate: Float) -> Unit)? = null,
    // Etapa real da geração, tok/s e preparo do modelo local (coletados nos composables-folha).
    generationPhaseFlow: StateFlow<GenerationPhase>? = null,
    // Ignorado pelo composer: tok/s (telemetria de debug) é exibido só no chip do modelo da top bar.
    tokensPerSecondFlow: StateFlow<Float?>? = null,
    isPreparingNativeModelFlow: StateFlow<Boolean>? = null,
    // P15: plugins instalados (sheet "Ferramentas da sessão" e "@nome" no composer) e abertura do workspace.
    installedPlugins: List<com.example.data.PluginDescriptor> = emptyList(),
    onOpenPlugin: (String) -> Unit = {},
    pendingPluginIntent: com.example.data.intent.ChatPluginIntent? = null,
    onConfirmPluginIntent: () -> Unit = {},
    onDismissPluginIntent: (Boolean) -> Unit = {},
    // P10: 1º chip do estado vazio vem do Percurso Diário; null = calcula a partir de dailySlots.
    journeyRecommendation: DailyJourneyRecommendation? = null,
    // P10: ação do chip do percurso (null = chip oculto).
    onStartOrResumeDailySession: (() -> Unit)? = null,
    // P14: onboarding curto no chat sem idioma-alvo (null = mantém o card "escolha um idioma").
    onCompleteOnboarding: ((com.example.ui.conversa.ChatOnboardingResult) -> Unit)? = null,
    // P15: atalho "Ferramentas / Plugins" no sheet do "+" (null = item oculto).
    onOpenPluginStore: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val readingFont = LexiFonts.Reading
    val uiFont = LexiFonts.Ui
    val monoFont = LexiFonts.Mono
    val onAccentTextColor = onColorFor(colors.accent)
    val effectiveTargetLanguage = remember(activeSessionTargetLanguage, targetLanguage) {
        com.example.core.language.LanguageCatalog.normalizeToBcp47(activeSessionTargetLanguage)
            ?: com.example.core.language.LanguageCatalog.normalizeToBcp47(targetLanguage)
    }
    val isTargetLanguageConfigured = effectiveTargetLanguage != null
    val effectiveAttachedDocs = remember(attachedDocuments, activeDocument) {
        if (attachedDocuments.isNotEmpty()) attachedDocuments else listOfNotNull(activeDocument)
    }

    val auditoryFocusEnabledState = rememberSaveable { mutableStateOf(false) }
    val auditoryFocusEnabled by auditoryFocusEnabledState
    val activeOverlayState = rememberSaveable { mutableStateOf(ChatActiveOverlay.NONE) }
    var activeOverlay by activeOverlayState
    val sessionSheetTabIndexState = rememberSaveable { mutableIntStateOf(0) }
    val showDocLanguageModalState = rememberSaveable { mutableStateOf(false) }
    var showDocLanguageModal by showDocLanguageModalState
    val tetrisViewportSize = remember(tetrisBoardSize) {
        when (tetrisBoardSize) {
            TetrisBoardSize.COMPACT_8X6 -> com.example.data.tetris.TetrisViewportSize.SMALL
            TetrisBoardSize.STANDARD_8X8 -> com.example.data.tetris.TetrisViewportSize.MEDIUM
            TetrisBoardSize.WIDE_8X12 -> com.example.data.tetris.TetrisViewportSize.LARGE
        }
    }
    val isTetrisTranslucentBg = tetrisBackgroundStyle == com.example.data.TetrisBackgroundStyle.TRANSLUCENT_CHAT
    val editingUserMessageState = remember { mutableStateOf<ChatMessage?>(null) }
    val editingUserMessage by editingUserMessageState
    val editingDraftTextState = remember { mutableStateOf("") }
    val revealedMessages = remember { mutableStateMapOf<String, Boolean>() }
    val translationOverrideByMsg = remember { mutableStateMapOf<String, Boolean>() }
    val translationParagraphOverrides = remember { mutableStateMapOf<Pair<String, Int>, Boolean>() }
    val activeTutorTabByMsg = remember { mutableStateMapOf<String, TutorTab?>() }
    val expandedUserCorrections = remember { mutableStateMapOf<String, Boolean>() }
    val correctionCardCreatedToastState = remember { mutableStateOf(false) }
    var correctionCardCreatedToast by correctionCardCreatedToastState
    val replyHintsState = remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var replyHints by replyHintsState
    var isLoadingReplyHints by remember { mutableStateOf(false) }
    val pendingHintToInsertState = remember { mutableStateOf<String?>(null) }
    var pendingHintToInsert by pendingHintToInsertState
    val revealedTargetWordState = remember { mutableStateOf<String?>(null) }
    val summarySavedBannerState = remember { mutableStateOf<String?>(null) }
    val summarySavedBanner by summarySavedBannerState
    val shadowingTargetTextState = remember { mutableStateOf<String?>(null) }
    var shadowingTargetText by shadowingTargetTextState
    val localGlobalTranslations = remember(studyPrefs.globalShowTranslations) {
        mutableStateOf(studyPrefs.globalShowTranslations)
    }
    val globalShowTranslations by localGlobalTranslations

    val lastAiMessageId = remember(messages) {
        messages.lastOrNull { it.sender == MessageSender.AI }?.id
    }
    val lastUserMessageId = remember(messages) {
        messages.lastOrNull { it.sender == MessageSender.USER }?.id
    }

    val localReviewedSrsBadgeState = remember { mutableStateOf<String?>(null) }
    var localReviewedSrsBadge by localReviewedSrsBadgeState
    val localHandledSrsCardIdState = remember(postTurnSrsCard?.id) { mutableStateOf<String?>(null) }
    val localHandledSrsCardId by localHandledSrsCardIdState
    val selectedBonusWordState = remember { mutableStateOf<BonusWord?>(null) }
    var selectedBonusWord by selectedBonusWordState
    var selectedBonusContext by remember { mutableStateOf("") }
    val wordDropAnchorInRootState = remember { mutableStateOf<Offset?>(null) }
    var wordDropAnchorInRoot by wordDropAnchorInRootState
    val rootCoordsRef = remember { LayoutCoordsRef() }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    val locallySavedBonusWords = remember { mutableStateMapOf<String, Boolean>() }

    val closeWordDropOverlay = {
        selectedBonusWord = null
        wordDropAnchorInRoot = null
        if (activeOverlay == ChatActiveOverlay.WORD_DROP) {
            activeOverlay = ChatActiveOverlay.NONE
        }
        onDismissWordDrop()
    }

    val openWordDropFromTap: (String, BonusWord?, String, Offset?) -> Unit = { tappedWord, matchedBonus, sentenceCtx, anchorRootOffset ->
        val cleanWord = tappedWord.trim()
        if (cleanWord.isNotBlank()) {
            onSpeakIsolatedWord?.invoke(cleanWord, SpeechManager.ISOLATED_NORMAL_RATE) ?: onSpeakText(cleanWord)
            selectedBonusWord = matchedBonus ?: BonusWord(word = cleanWord, translation = "")
            selectedBonusContext = sentenceCtx
            wordDropAnchorInRoot = anchorRootOffset
            activeOverlay = ChatActiveOverlay.WORD_DROP
            onOpenWordDrop?.invoke(cleanWord, sentenceCtx, matchedBonus?.translation.orEmpty())
        }
    }
    val inspectedDiagnosticEventState = remember { mutableStateOf<com.example.data.diagnostics.DiagnosticEvent?>(null) }
    var inspectedDiagnosticEvent by inspectedDiagnosticEventState
    val coroutineScope = rememberCoroutineScope()

    val activeSrsBadge = srsReviewFeedback ?: localReviewedSrsBadge

    LaunchedEffect(activeSrsBadge) {
        if (activeSrsBadge != null) {
            delay(4500)
            localReviewedSrsBadge = null
            onClearSrsReviewFeedback()
        }
    }

    LaunchedEffect(correctionCardCreatedToast) {
        if (correctionCardCreatedToast) {
            delay(3000)
            correctionCardCreatedToast = false
        }
    }

    LaunchedEffect(activeConversaId, lastAiMessageId) {
        replyHints = emptyList()
    }

    val listState = rememberLazyListState()
    val totalItems = messages.size + (if (isGenerating) 1 else 0) + (if (chatTurnError != null && !isGenerating) 1 else 0)

    val isNearBottom by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = layoutInfo.totalItemsCount
            total <= 2 || lastVisible >= (total - 3).coerceAtLeast(0)
        }
    }

    LaunchedEffect(totalItems) {
        if (totalItems > 0 && isNearBottom) {
            // Início do turno também rola suavemente; durante o streaming o ChatMessageList
            // acompanha o texto internamente (ChatStreamAutoFollow com animateScrollBy).
            listState.animateScrollToItem(totalItems - 1, Int.MAX_VALUE / 2)
        }
    }

    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    LaunchedEffect(isImeVisible) {
        if (isImeVisible) {
            if (activeOverlay == ChatActiveOverlay.WORD_DROP) {
                closeWordDropOverlay()
            } else if (activeOverlay in setOf(
                    ChatActiveOverlay.TETRIS_SHEET,
                    ChatActiveOverlay.SESSION_SHEET,
                    ChatActiveOverlay.SESSION_TOOLS_SHEET
                )
            ) {
                activeOverlay = ChatActiveOverlay.NONE
            }
            if (totalItems > 0) {
                listState.animateScrollToItem(totalItems - 1)
            }
        }
    }

    androidx.activity.compose.BackHandler(enabled = activeOverlay != ChatActiveOverlay.NONE) {
        if (activeOverlay == ChatActiveOverlay.WORD_DROP) {
            closeWordDropOverlay()
        } else {
            activeOverlay = ChatActiveOverlay.NONE
        }
    }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress && activeOverlay == ChatActiveOverlay.WORD_DROP) {
            closeWordDropOverlay()
        }
    }

    LaunchedEffect(activeOverlay) {
        if (activeOverlay != ChatActiveOverlay.WORD_DROP && selectedBonusWord != null) {
            selectedBonusWord = null
            wordDropAnchorInRoot = null
            onDismissWordDrop()
        }
        if (activeOverlay in setOf(ChatActiveOverlay.TETRIS_SHEET, ChatActiveOverlay.REPLY_HINTS_SHEET) && totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    val tutorAvatarBrush = remember(colors.accent) {
        Brush.linearGradient(listOf(colors.accent, colors.accent.copy(alpha = 0.82f)))
    }
    val userBubbleBrush = remember(colors.accent) {
        Brush.horizontalGradient(listOf(colors.accent, colors.accent.copy(alpha = 0.88f)))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .onGloballyPositioned { coords ->
                rootCoordsRef.value = coords
                if (rootSize != coords.size) {
                    rootSize = coords.size
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            // Cabeçalho de Sessão do Chat (Sessões, Documento+Idioma, Contagem, Status IA, Áudio)
            val activeLangEntry = remember(activeSessionTargetLanguage) {
                com.example.core.language.LanguageCatalog.entryOrNull(activeSessionTargetLanguage)
            }
            val sessionTitleLabel = when {
                effectiveAttachedDocs.size >= 2 ->
                    "${effectiveAttachedDocs.first().nome} (+${effectiveAttachedDocs.size - 1})"
                effectiveAttachedDocs.size == 1 ->
                    effectiveAttachedDocs.first().nome.takeIf { it.isNotBlank() }
                        ?: conversas.firstOrNull { it.id == activeConversaId }?.titulo?.takeIf { it.isNotBlank() }
                        ?: I18n.t("free_chat_label", currentLanguage)
                else ->
                    conversas.firstOrNull { it.id == activeConversaId }?.titulo?.takeIf { it.isNotBlank() }
                        ?: I18n.t("free_chat_label", currentLanguage)
            }

            // Faixa fina silenciosa do Chat (E38 / RF-72): chip Documento+Idioma e "Sessão" em 1 linha com hitbox >= 48dp
            val userWordFreqs = remember(messages) { computeUserWordFrequencies(messages) }
            val uniqueUsedCount = userWordFreqs.size
            val displayCount = if (uniqueUsedCount > 0) uniqueUsedCount else conversationWordStats.totalWords
            val wordCountLabel = if (displayCount == 1) {
                String.format(I18n.t("word_count_singular", currentLanguage), displayCount)
            } else {
                String.format(I18n.t("word_count_plural", currentLanguage), displayCount)
            }

            AnimatedVisibility(
                visible = !isImeVisible,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                // Cabeçalho limpo (estilo Gemini): Tetris, tradução global, dica e Foco Auditivo
                // vivem só no sheet "Ferramentas da sessão" (P15 — "+" do composer).
                ChatCompactHeaderBar(
                    theme = theme,
                    activeLangEntry = activeLangEntry,
                    sessionTitleLabel = sessionTitleLabel,
                    wordCountLabel = wordCountLabel,
                    returnToCardId = returnToCardId,
                    activeOverlayState = activeOverlayState,
                    sessionSheetTabIndexState = sessionSheetTabIndexState,
                    showDocLanguageModalState = showDocLanguageModalState,
                    onReturnToCard = onReturnToCard
                )
            }

            val expandedUserWordFreqs = remember(messages) { computeUserWordFrequencies(messages) }

            if (!isDeviceOnline) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("offline_status_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(colors.warning)
                    )
                    Text(
                        text = "Offline • Estudo local ativo",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = colors.textSecondary,
                        fontFamily = uiFont
                    )
                }
            }

            if (auditoryFocusEnabled) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.accentSoft)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = I18n.t("auditory_focus_active", currentLanguage),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = colors.accent,
                        fontFamily = uiFont
                    )
                }
            }

            // Banner discreto quando anexo difere do idioma do chat (E65 / RF-225)
            if (languageMismatchNotice != null) {
                val detectedEntry = com.example.core.language.LanguageCatalog.entryOrNull(languageMismatchNotice.detectedLanguageCode)
                val chatEntry = com.example.core.language.LanguageCatalog.entryOrNull(languageMismatchNotice.chatLanguageCode)
                val detectedLabel = detectedEntry?.displayNamePt ?: languageMismatchNotice.detectedLanguageCode
                val chatLabel = chatEntry?.displayNamePt ?: languageMismatchNotice.chatLanguageCode
                Surface(
                    color = colors.accentSoft,
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_doc_lang_mismatch_banner")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "\"${languageMismatchNotice.documentName}\" está em $detectedLabel. Adicionado apenas como contexto deste chat (sem alterar o Léxico de $chatLabel).",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary,
                            fontFamily = uiFont
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = onDismissLanguageMismatchNotice,
                                modifier = Modifier
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("chat_lang_mismatch_keep_btn")
                            ) {
                                Text(
                                    text = "Manter $chatLabel",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textSecondary,
                                    fontFamily = uiFont
                                )
                            }
                            TextButton(
                                onClick = {
                                    onOverrideSessionLanguage(languageMismatchNotice.detectedLanguageCode)
                                    onDismissLanguageMismatchNotice()
                                },
                                modifier = Modifier
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("chat_lang_mismatch_switch_btn")
                            ) {
                                Text(
                                    text = "Trocar para $detectedLabel",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accent,
                                    fontFamily = uiFont
                                )
                            }
                        }
                    }
                }
            }

            // Banner discreto para documento legado sem texto integral indexado (Etapa I-06)
            val primaryLegacyDoc = effectiveAttachedDocs.firstOrNull()
            if (primaryLegacyDoc != null && primaryLegacyDoc.totalChunks == 0 && primaryLegacyDoc.textoOriginal.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.warningSoft)
                        .border(1.dp, colors.warning.copy(alpha = 0.45f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("chat_legacy_doc_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = colors.warning,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = I18n.t("legacy_doc_banner", currentLanguage),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textPrimary,
                        fontFamily = uiFont,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onOpenAddContent,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = I18n.t("add_content", currentLanguage),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                            fontFamily = uiFont
                        )
                    }
                }
            }

            // Mini-tabuleiro fixo do Tetris (~96dp) no topo (E59 / RF-193) — visível quando ativo e idioma configurado
            val activeTetrisBoard = tetrisBoardState
            val showTetris = isTetrisEnabled && activeTetrisBoard != null && isTargetLanguageConfigured
            val tetrisLiquidState = com.example.ui.conversa.rememberTetrisLiquidState(
                enabled = showTetris && tetrisLiquidGravityEnabled,
                reducedMotion = com.example.ui.ux.LocalReducedMotion.current
            )
            if (isTetrisEnabled && isTargetLanguageConfigured && activeTetrisBoard != null) {
                com.example.ui.conversa.VocabTetrisMiniStrip(
                    board = activeTetrisBoard,
                    backgroundStyle = tetrisBackgroundStyle,
                    fadeEnabled = tetrisFadeEnabled,
                    theme = theme,
                    onExpandSheet = {
                        activeOverlay = if (activeOverlay == ChatActiveOverlay.TETRIS_SHEET) {
                            ChatActiveOverlay.NONE
                        } else {
                            ChatActiveOverlay.TETRIS_SHEET
                        }
                    },
                    liquidState = tetrisLiquidState
                )
            }

            // C15 + E59: Sugestões de resposta abertas sob demanda pelo botão 💡 na barra (1 overlay ativo por vez)
            val resolvedCefr = remember(studyPrefs.manualCefrLevel, effectiveCefrLevel) {
                if (!studyPrefs.manualCefrLevel.equals("AUTO", ignoreCase = true)) {
                    studyPrefs.manualCefrLevel.uppercase()
                } else {
                    effectiveCefrLevel.uppercase()
                }
            }
            val lastAiReplyText = remember(messages) {
                messages.lastOrNull { it.sender == MessageSender.AI }?.text.orEmpty()
            }
            val canShowReplyHintButton = isTargetLanguageConfigured &&
                resolvedCefr in setOf("A1", "A2") &&
                lastAiReplyText.isNotBlank() &&
                !isGenerating
            val toggleReplyHints: () -> Unit = {
                if (activeOverlay == ChatActiveOverlay.REPLY_HINTS_SHEET) {
                    activeOverlay = ChatActiveOverlay.NONE
                } else {
                    activeOverlay = ChatActiveOverlay.REPLY_HINTS_SHEET
                    if (replyHints.isEmpty() && !isLoadingReplyHints) {
                        isLoadingReplyHints = true
                        coroutineScope.launch {
                            replyHints = onRequestReplyHints(lastAiReplyText, resolvedCefr)
                            isLoadingReplyHints = false
                        }
                    }
                }
            }

            // P10: composer flutuante sobreposto à área da lista; a lista reserva a altura medida do composer.
            var composerStackHeightPx by remember { mutableIntStateOf(0) }
            val listBottomInset = with(density) { composerStackHeightPx.toDp() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                // Lista de mensagens com fundo translúcido opcional (E59). P10: a lista ocupa a área
                // inteira e rola por baixo do composer flutuante (reserva listBottomInset no fim).
                if (isTetrisEnabled && isTargetLanguageConfigured && isTetrisTranslucentBg && activeTetrisBoard != null) {
                    com.example.ui.conversa.VocabTetrisTranslucentBackdrop(
                        board = activeTetrisBoard,
                        viewportSize = tetrisViewportSize,
                        backgroundStyle = tetrisBackgroundStyle,
                        fadeEnabled = tetrisFadeEnabled,
                        theme = theme,
                        onTapWord = onTapTetrisWord,
                        modifier = Modifier.align(Alignment.TopCenter),
                        liquidState = tetrisLiquidState
                    )
                }
                ChatMessageList(
                        listState = listState,
                        messages = messages,
                        theme = theme,
                        currentLanguage = currentLanguage,
                        auditoryFocusEnabled = auditoryFocusEnabled,
                        globalShowTranslations = globalShowTranslations,
                        revealedMessages = revealedMessages,
                        translationOverrideByMsg = translationOverrideByMsg,
                        translationParagraphOverrides = translationParagraphOverrides,
                        activeTutorTabByMsg = activeTutorTabByMsg,
                        expandedUserCorrections = expandedUserCorrections,
                        tutorAvatarBrush = tutorAvatarBrush,
                        userBubbleBrush = userBubbleBrush,
                        onAccentTextColor = onAccentTextColor,
                        readingFont = readingFont,
                        uiFont = uiFont,
                        lastAiMessageId = lastAiMessageId,
                        lastUserMessageId = lastUserMessageId,
                        isGenerating = isGenerating,
                        streamingReplyFlow = streamingReplyFlow,
                        streamingReply = streamingReply,
                        generationPhaseFlow = generationPhaseFlow,
                        isPreparingNativeModelFlow = isPreparingNativeModelFlow,
                        chatTurnError = chatTurnError,
                        studyPrefs = studyPrefs,
                        openWordDropFromTap = openWordDropFromTap,
                        shadowingTargetTextState = shadowingTargetTextState,
                        correctionCardCreatedToastState = correctionCardCreatedToastState,
                        editingUserMessageState = editingUserMessageState,
                        editingDraftTextState = editingDraftTextState,
                        inspectedDiagnosticEventState = inspectedDiagnosticEventState,
                        onSpeakText = onSpeakText,
                        onPrefetchAudio = onPrefetchAudio,
                        onAnalyzeMessageOnDemand = onAnalyzeMessageOnDemand,
                        onRegenerateLastResponse = onRegenerateLastResponse,
                        onToggleMessageFavorite = onToggleMessageFavorite,
                        onReportAiMessage = onReportAiMessage,
                        onCreateCorrectionCard = onCreateCorrectionCard,
                        onOpenAiSettings = onOpenAiSettings,
                        onRetryLastTurn = onRetryLastTurn,
                        bottomContentPadding = listBottomInset
                    )

                // Overlays não modais (estado vazio, "ir para o final" e sheets) acima do composer (E59)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = listBottomInset)
                ) {
                    if (showTetris && isTetrisTranslucentBg && messages.isNotEmpty()) {
                        com.example.ui.conversa.VocabTetrisVerticalFadeScrim(
                            theme = theme,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .height(96.dp)
                        )
                    }

                    if (messages.isEmpty() && !isGenerating && chatTurnError == null) {
                        ChatEmptyState(
                            isTargetLanguageConfigured = isTargetLanguageConfigured,
                            theme = theme,
                            currentLanguage = currentLanguage,
                            effectiveAttachedDocs = effectiveAttachedDocs,
                            onGoToSettings = onGoToSettings,
                            onOpenAddContent = onOpenAddContent,
                            onCompleteOnboarding = onCompleteOnboarding,
                            // N1: "configurado" = provedor atual realmente tem chave/URL (não só ≠ Gemini).
                            isCloudConfigured = llmConfig == null ||
                                com.example.ui.components.isAiProviderConfigured(llmConfig),
                            onOpenAiSettings = onOpenAiSettings
                        )
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isNearBottom && messages.isNotEmpty(),
                        enter = fadeIn(tween(160)) + slideInVertically { it / 2 },
                        exit = fadeOut(tween(150)) + slideOutVertically { it / 2 },
                        // P10: "ir para o final" centralizado logo acima do composer flutuante (e do degradê)
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = ComposerFadeHeight + tokens.spacingXs)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = colors.card,
                            border = BorderStroke(1.dp, colors.border),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .size(48.dp)
                                .bouncingClickable {
                                    coroutineScope.launch {
                                        listState.animateScrollToItem((totalItems - 1).coerceAtLeast(0))
                                    }
                                }
                                .testTag("chat_scroll_to_bottom_pill")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Ir para o final da conversa",
                                    tint = colors.accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    // Sheets NÃO modais exclusivos por vez (regra de 1 painel ativo — E59 / RF-191 & RF-193)
                    if (activeOverlay == ChatActiveOverlay.TETRIS_SHEET && isTetrisEnabled && isTargetLanguageConfigured && activeTetrisBoard != null) {
                        com.example.ui.conversa.VocabTetrisExpandedSheet(
                            board = activeTetrisBoard,
                            viewportSize = tetrisViewportSize,
                            backgroundStyle = tetrisBackgroundStyle,
                            fadeEnabled = tetrisFadeEnabled,
                            theme = theme,
                            onDismiss = { activeOverlay = ChatActiveOverlay.NONE },
                            onTapWord = onTapTetrisWord,
                            modifier = Modifier.align(Alignment.BottomCenter),
                            liquidState = tetrisLiquidState
                        )
                    } else if (activeOverlay == ChatActiveOverlay.SESSION_SHEET) {
                        ChatSessionSheet(
                            messages = messages,
                            theme = theme,
                            currentLanguage = currentLanguage,
                            conversationWordStats = conversationWordStats,
                            expandedUserWordFreqs = expandedUserWordFreqs,
                            activeOverlayState = activeOverlayState,
                            sessionSheetTabIndexState = sessionSheetTabIndexState,
                            summarySavedBannerState = summarySavedBannerState,
                            onCreateCorrectionCard = onCreateCorrectionCard,
                            onSaveSummaryWords = onSaveSummaryWords
                        )
                    } else if (activeOverlay == ChatActiveOverlay.SESSION_TOOLS_SHEET) {
                        // P15: Tetris, dicas, áudio e plugins reunidos num único sheet (1 painel por vez)
                        val toolGroups = listOf(
                            com.example.ui.components.SessionToolGroup(
                                title = I18n.tOr("session_tools_group_practice", "Prática"),
                                items = listOf(
                                    com.example.ui.components.SessionToolItem(
                                        id = "tetris",
                                        title = I18n.tOr("session_tool_tetris_title", "Tetris de Vocabulário"),
                                        icon = Icons.Filled.GridView,
                                        subtitle = if (isTargetLanguageConfigured) {
                                            I18n.tOr("session_tool_tetris_subtitle", "Peças com as palavras que você usa na conversa")
                                        } else {
                                            I18n.tOr("session_tool_tetris_subtitle_disabled", "Escolha um idioma de estudo para ativar")
                                        },
                                        isToggle = true,
                                        isActive = isTetrisEnabled,
                                        // Esta linha é o único lugar para ligar/desligar o Tetris:
                                        // desligar precisa funcionar mesmo sem idioma de estudo.
                                        enabled = isTargetLanguageConfigured || isTetrisEnabled,
                                        testTag = "chat_tetris_toggle_btn"
                                    )
                                )
                            ),
                            com.example.ui.components.SessionToolGroup(
                                title = I18n.tOr("session_tools_group_hints", "Dicas"),
                                items = listOfNotNull(
                                    com.example.ui.components.SessionToolItem(
                                        id = "ask_hint",
                                        title = I18n.t("ask_hint", currentLanguage),
                                        icon = Icons.Filled.TipsAndUpdates,
                                        subtitle = I18n.tOr("session_tool_ask_hint_subtitle", "Ouça uma dica com as palavras do dia"),
                                        testTag = "audio_hint_button"
                                    ),
                                    if (canShowReplyHintButton) {
                                        com.example.ui.components.SessionToolItem(
                                            id = "reply_hints",
                                            title = I18n.tOr("session_tool_reply_hints_title", "Sugestões de resposta"),
                                            icon = Icons.Filled.Lightbulb,
                                            subtitle = I18n.tOr("session_tool_reply_hints_subtitle", "Ideias curtas para responder ao tutor")
                                        )
                                    } else {
                                        null
                                    }
                                )
                            ),
                            com.example.ui.components.SessionToolGroup(
                                title = I18n.tOr("session_tools_group_audio", "Áudio e leitura"),
                                items = listOf(
                                    com.example.ui.components.SessionToolItem(
                                        id = "auditory_focus",
                                        title = I18n.t("auditory_focus", currentLanguage),
                                        icon = Icons.Filled.Headphones,
                                        subtitle = I18n.tOr("session_tool_auditory_focus_subtitle", "Oculta o texto do tutor até você tocar"),
                                        isToggle = true,
                                        isActive = auditoryFocusEnabled,
                                        testTag = "auditory_focus_toggle"
                                    ),
                                    com.example.ui.components.SessionToolItem(
                                        id = "global_translations",
                                        title = I18n.tOr("session_tool_translations_title", "Traduções da sessão"),
                                        icon = if (globalShowTranslations) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                        subtitle = I18n.tOr("session_tool_translations_subtitle", "Mostrar a tradução abaixo das respostas"),
                                        isToggle = true,
                                        isActive = globalShowTranslations,
                                        testTag = "chat_global_translation_toggle"
                                    )
                                )
                            ),
                            com.example.ui.components.SessionToolGroup(
                                title = I18n.tOr("session_tools_group_tools", "Ferramentas"),
                                items = listOfNotNull(
                                    if (onOpenPluginStore != null) {
                                        com.example.ui.components.SessionToolItem(
                                            id = "plugin_store",
                                            title = I18n.tOr("session_tool_plugin_store_title", "Ferramentas / Plugins"),
                                            icon = Icons.Filled.Extension,
                                            subtitle = I18n.tOr("session_tool_plugin_store_subtitle", "Instale e gerencie plugins na loja")
                                        )
                                    } else {
                                        null
                                    }
                                )
                            )
                        )
                        // Preserva a testTag legada do antigo popover de ações do cabeçalho (AGENTS.md #9),
                        // num contêiner externo para não sobrescrever "session_tools_sheet".
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .testTag("chat_actions_popover")
                        ) {
                        com.example.ui.components.SessionToolsSheet(
                            theme = theme,
                            groups = toolGroups,
                            plugins = installedPlugins,
                            onToolClick = { tool ->
                                when (tool.id) {
                                    "tetris" -> onToggleTetris()
                                    "ask_hint" -> {
                                        activeOverlay = ChatActiveOverlay.NONE
                                        onAskHint()
                                    }
                                    "reply_hints" -> toggleReplyHints()
                                    "auditory_focus" -> {
                                        auditoryFocusEnabledState.value = !auditoryFocusEnabledState.value
                                    }
                                    "global_translations" -> {
                                        val next = !localGlobalTranslations.value
                                        localGlobalTranslations.value = next
                                        translationOverrideByMsg.clear()
                                        translationParagraphOverrides.clear()
                                        onToggleGlobalTranslations(next)
                                    }
                                    "plugin_store" -> {
                                        activeOverlay = ChatActiveOverlay.NONE
                                        onOpenPluginStore?.invoke()
                                    }
                                }
                            },
                            onPluginClick = { plugin ->
                                activeOverlay = ChatActiveOverlay.NONE
                                onOpenPlugin(plugin.id)
                            },
                            onDismiss = { activeOverlay = ChatActiveOverlay.NONE }
                        )
                        }
                    }
                }

                // P10: degradê que funde a lista com o composer (só sem sheet aberto, para não velar o painel)
                val hasBottomSheetOpen = activeOverlay == ChatActiveOverlay.TETRIS_SHEET ||
                    activeOverlay == ChatActiveOverlay.SESSION_SHEET ||
                    activeOverlay == ChatActiveOverlay.SESSION_TOOLS_SHEET
                if (messages.isNotEmpty() && !hasBottomSheetOpen && composerStackHeightPx > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(bottom = listBottomInset)
                            .height(ComposerFadeHeight)
                            .background(
                                Brush.verticalGradient(
                                    listOf(colors.background.copy(alpha = 0f), colors.background)
                                )
                            )
                    )
                }

                // P10: pilha inferior flutuante (SRS, dicas, avisos, sugestões e composer em pílula)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .onSizeChanged { size ->
                            if (composerStackHeightPx != size.height) {
                                composerStackHeightPx = size.height
                            }
                        }
                        .background(colors.background)
                ) {
                    val activeSrsCard = postTurnSrsCard?.takeIf { localHandledSrsCardId != it.id }
                    val isSrsCardVisible = activeSrsCard != null

                    // Card SRS Inline Não-Bloqueante entre o último turno e o input
                    ChatPostTurnSrsSection(
                        activeSrsCard = activeSrsCard,
                        activeSrsBadge = activeSrsBadge,
                        theme = theme,
                        currentLanguage = currentLanguage,
                        localHandledSrsCardIdState = localHandledSrsCardIdState,
                        localReviewedSrsBadgeState = localReviewedSrsBadgeState,
                        onSpeakText = onSpeakText,
                        onPrefetchAudio = onPrefetchAudio,
                        onDismissPostTurnSrsCard = onDismissPostTurnSrsCard,
                        onReviewPostTurnSrsCard = onReviewPostTurnSrsCard
                    )

                    // Faixa C11: Alvos do dia acima do composer (1 linha horizontal, ícone 🎯 no lugar de texto longo — E59 / RF-191)
                    val displayedTargets = remember(dailyTargetLemmas, dailySlots) {
                        dailyTargetLemmas.ifEmpty { dailySlots }.take(3)
                    }
                    val targetsStripContent: (@Composable () -> Unit)? = if (isTargetLanguageConfigured && displayedTargets.isNotEmpty()) ({
                        ChatDailyTargetsStrip(
                            displayedTargets = displayedTargets,
                            usedTargetLemmas = usedTargetLemmas,
                            revealedTargetWordState = revealedTargetWordState,
                            theme = theme
                        )
                    }) else null

                    AnimatedVisibility(
                        visible = activeOverlay == ChatActiveOverlay.REPLY_HINTS_SHEET,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        ChatReplyHintsSheet(
                            isImeVisible = isImeVisible,
                            isLoadingReplyHints = isLoadingReplyHints,
                            theme = theme,
                            replyHintsState = replyHintsState,
                            pendingHintToInsertState = pendingHintToInsertState,
                            activeOverlayState = activeOverlayState
                        )
                    }

                    if (correctionCardCreatedToast) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.example.R.string.chat_correction_card_created),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.success,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
                        )
                    }
                    summarySavedBanner?.let { banner ->
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.success,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
                        )
                    }

                    // P10: estado vazio estilo Gemini — chips de início acima do composer (1º = Percurso Diário)
                    val showStarterSuggestions = messages.isEmpty() && !isGenerating &&
                        chatTurnError == null && isTargetLanguageConfigured
                    if (showStarterSuggestions) {
                        val hasJourneyAction = onStartOrResumeDailySession != null
                        val starterSuggestions = remember(journeyRecommendation, dailySlots, currentLanguage, hasJourneyAction) {
                            val journey = if (hasJourneyAction) {
                                journeyRecommendation ?: DailyJourneyRecommender.recommend(
                                    lemmas = dailySlots,
                                    dailySlots = dailySlots,
                                    learnedWordsCount = 0,
                                    activeDocumentName = "",
                                    language = currentLanguage
                                )
                            } else {
                                null
                            }
                            buildList {
                                // CAPTURE_FIRST_TEXT já tem o CTA "Adicionar documento" no estado vazio.
                                if (journey != null && journey.actionType != JourneyActionType.CAPTURE_FIRST_TEXT) {
                                    add(
                                        ChatStarterSuggestion(
                                            id = "daily_journey",
                                            label = journey.title,
                                            isJourney = true
                                        )
                                    )
                                }
                                addAll(DefaultChatStarterSuggestions)
                            }
                        }
                        ChatStarterSuggestionChips(
                            suggestions = starterSuggestions,
                            theme = theme,
                            onJourneyClick = { onStartOrResumeDailySession?.invoke() },
                            onSendSuggestion = onSendMessage
                        )
                    }

                    val intentReducedMotion = com.example.ui.ux.LocalReducedMotion.current
                    AnimatedVisibility(
                        visible = pendingPluginIntent != null,
                        enter = if (intentReducedMotion) androidx.compose.animation.EnterTransition.None else fadeIn() + expandVertically(),
                        exit = if (intentReducedMotion) androidx.compose.animation.ExitTransition.None else fadeOut() + shrinkVertically()
                    ) {
                        pendingPluginIntent?.let { intent ->
                            val pluginName = installedPlugins.firstOrNull { it.id == intent.pluginId }?.namePt ?: "plugin"
                            com.example.ui.components.LexiSurfaceCard(
                                theme = theme,
                                translucent = true,
                                cornerRadius = tokens.radiusMedium,
                                contentPadding = tokens.spacingSm,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                    .testTag("chat_intent_banner")
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(tokens.spacingXs)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = intent.labelPt,
                                            fontFamily = uiFont,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.textPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        androidx.compose.material3.IconButton(
                                            onClick = { onDismissPluginIntent(false) },
                                            modifier = Modifier
                                                .size(tokens.touchTargetMin)
                                                .testTag("chat_intent_dismiss")
                                        ) {
                                            Icon(
                                                imageVector = androidx.compose.material.icons.Icons.Filled.Close,
                                                contentDescription = "Dispensar sugestão de plugin",
                                                tint = colors.textSecondary
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(tokens.spacingXs)
                                    ) {
                                        com.example.ui.components.LexiActionButton(
                                            text = "Abrir $pluginName",
                                            onClick = onConfirmPluginIntent,
                                            theme = theme,
                                            compact = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = tokens.touchTargetMin)
                                                .testTag("chat_intent_open_plugin")
                                        )
                                        com.example.ui.components.LexiActionButton(
                                            text = "Perguntar ao tutor mesmo assim",
                                            onClick = { onDismissPluginIntent(true) },
                                            theme = theme,
                                            outlined = true,
                                            compact = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = tokens.touchTargetMin)
                                                .testTag("chat_intent_send_anyway")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val lastAiSuggested = remember(messages) {
                        messages.lastOrNull { it.sender == MessageSender.AI }?.suggestedVocabulary.orEmpty()
                    }
                    ChatInputBar(
                        activeConversaId = activeConversaId,
                        initialDraftText = initialDraftText,
                        onDraftChanged = onDraftChanged,
                        replyHintTextToInsert = pendingHintToInsert,
                        onConsumeReplyHintInsert = { pendingHintToInsert = null },
                        isSrsCardVisible = isSrsCardVisible,
                        preloadedSuggestedWord = preloadedSuggestedWord,
                        lastAiSuggested = lastAiSuggested,
                        dailySlots = dailySlots,
                        leadingTargets = targetsStripContent,
                        leadingTargetLemmas = displayedTargets.map { it.lemma.lowercase() }.toSet(),
                        activeDocument = activeDocument,
                        attachedDocuments = effectiveAttachedDocs,
                        isImeVisible = isImeVisible,
                        onDetachDocument = onDetachDocument,
                        excludeDocumentFromNextTurn = excludeDocumentFromNextTurn,
                        isListening = isListening,
                        isHandsFree = isHandsFree,
                        isGenerating = isGenerating,
                        isTargetLanguageConfigured = isTargetLanguageConfigured,
                        theme = theme,
                        currentLanguage = currentLanguage,
                        uiFont = uiFont,
                        monoFont = monoFont,
                        onAccentTextColor = onAccentTextColor,
                        onOpenDocLanguageModal = { showDocLanguageModal = true },
                        onOpenAddContent = onOpenAddContent,
                        onToggleExcludeDocumentFromNextTurn = onToggleExcludeDocumentFromNextTurn,
                        onConsumePreloadedWord = onConsumePreloadedWord,
                        onToggleListening = onToggleListening,
                        onToggleHandsFree = onToggleHandsFree,
                        onStopGeneration = onStopGeneration,
                        onSendMessage = onSendMessage,
                        llmConfig = llmConfig,
                        tokensPerSecondFlow = tokensPerSecondFlow,
                        availableGeminiModels = availableGeminiModels,
                        onSelectProvider = onSelectProvider,
                        onSelectGeminiModel = onSelectGeminiModel,
                        onOpenAiSettings = onOpenAiSettings,
                        showReplyHintButton = canShowReplyHintButton,
                        isReplyHintsOpen = activeOverlay == ChatActiveOverlay.REPLY_HINTS_SHEET,
                        isLoadingReplyHints = isLoadingReplyHints,
                        onToggleReplyHints = toggleReplyHints,
                        onOpenSessionTools = {
                            activeOverlay = if (activeOverlay == ChatActiveOverlay.SESSION_TOOLS_SHEET) {
                                ChatActiveOverlay.NONE
                            } else {
                                ChatActiveOverlay.SESSION_TOOLS_SHEET
                            }
                        },
                        isSessionToolsOpen = activeOverlay == ChatActiveOverlay.SESSION_TOOLS_SHEET,
                        mentionPlugins = installedPlugins,
                        onMentionPluginSelected = { pluginId -> onOpenPlugin(pluginId) }
                    )
                } // fim da pilha inferior flutuante (P10)
            } // fim da área lista + composer (P10)
        }
    }

    if (activeOverlay == ChatActiveOverlay.WORD_DROP && selectedBonusWord != null) {
        ChatWordDropOverlay(
            theme = theme,
            currentLanguage = currentLanguage,
            selectedBonusWordState = selectedBonusWordState,
            selectedBonusContext = selectedBonusContext,
            wordDropAnchorInRootState = wordDropAnchorInRootState,
            activeOverlayState = activeOverlayState,
            rootCoordsRef = rootCoordsRef,
            rootSize = rootSize,
            locallySavedBonusWords = locallySavedBonusWords,
            savedLemmaWords = savedLemmaWords,
            dailySlots = dailySlots,
            wordDropState = wordDropState,
            effectiveTargetLanguage = effectiveTargetLanguage,
            closeWordDropOverlay = closeWordDropOverlay,
            onSpeakIsolatedWord = onSpeakIsolatedWord,
            onSpeakText = onSpeakText,
            onSaveBonusWordToSrs = onSaveBonusWordToSrs,
            onPromoteWordDropToFullCard = onPromoteWordDropToFullCard,
            onRefreshWordDropWithAi = onRefreshWordDropWithAi
        )
    }

    editingUserMessage?.let { targetMsg ->
        ChatEditResubmitDialog(
            targetMsg = targetMsg,
            theme = theme,
            currentLanguage = currentLanguage,
            editingUserMessageState = editingUserMessageState,
            editingDraftTextState = editingDraftTextState,
            onEditAndResubmitMessage = onEditAndResubmitMessage
        )
    }

    inspectedDiagnosticEvent?.let { ev ->
        com.example.ui.components.ErrorDetailModal(
            event = ev,
            theme = theme,
            onDismiss = { inspectedDiagnosticEvent = null }
        )
    }

    if (showDocLanguageModal) {
        ChatDocLanguageModal(
            theme = theme,
            currentLanguage = currentLanguage,
            showDocLanguageModalState = showDocLanguageModalState,
            activeSessionTargetLanguage = activeSessionTargetLanguage,
            activeDocument = activeDocument,
            effectiveAttachedDocs = effectiveAttachedDocs,
            excludeDocumentFromNextTurn = excludeDocumentFromNextTurn,
            studyPrefs = studyPrefs,
            onAccentTextColor = onAccentTextColor,
            onOverrideSessionLanguage = onOverrideSessionLanguage,
            onToggleExcludeDocumentFromNextTurn = onToggleExcludeDocumentFromNextTurn,
            onDetachDocument = onDetachDocument,
            onOpenAddContent = onOpenAddContent,
            onSelectConversationMode = onSelectConversationMode
        )
    }

    shadowingTargetText?.let { targetPhrase ->
        com.example.ui.components.ShadowingPracticeDialog(
            referenceText = targetPhrase,
            targetLanguageCode = effectiveTargetLanguage,
            theme = theme,
            onSpeakReference = onSpeakText,
            onDismiss = { shadowingTargetText = null }
        )
    }
}
