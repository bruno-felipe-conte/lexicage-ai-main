package com.example.ui

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.core.study.ChatConversationMode
import com.example.core.study.CorrectionRigor
import com.example.core.study.RoleplayScenarioCatalog
import com.example.core.study.StudyPreferences
import com.example.data.TetrisBoardSize
import com.example.ui.components.ActionEmphasis
import com.example.ui.components.LexiSegmentedControl
import com.example.ui.conversa.ChatSessionSummaryBuilder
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppLanguage
import com.example.data.ChatRepository
import com.example.data.I18n
import com.example.data.analytics.lexiClarityMask
import com.example.data.language.LanguagePresetRegistry
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.data.local.Conversa
import com.example.data.local.Documento
import com.example.data.wordcard.EnrichedWordCardUiState
import com.example.data.wordcard.WordCardEnrichmentService
import com.example.flashcards.FSRS
import com.example.model.BonusWord
import com.example.model.ChatMessage
import com.example.model.ChatTurnError
import com.example.model.ConversationWordStats
import com.example.model.FSRSCard
import com.example.model.FSRSRating
import com.example.model.LemmaItem
import com.example.model.MessageSender
import com.example.model.SrsRating
import com.example.model.ThemeConfig
import com.example.speech.SpeechManager
import com.example.ui.components.ConversaShimmerResultCard
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiBreathingStatusRow
import com.example.ui.components.LexiCopyMorphButton
import com.example.ui.components.LexiGlassModalContainer
import com.example.ui.components.LexiInlineConfirmButton
import com.example.ui.components.LexiProviderSelector
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.components.WordDropPopover
import com.example.ui.components.computeWordDropPlacement
import com.example.ui.components.horizontalEdgeFade
import com.example.ui.perf.intentPrefetch
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.gentlePulse
import com.example.ui.ux.HapticStyle
import com.example.ui.ux.LexiHaptics
import com.example.ui.ux.LocalLexiHapticsEnabled
import com.example.ui.ux.LocalReducedMotion
import com.example.ui.theme.bounceClick
import com.example.ui.theme.bouncingClickable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

private class LayoutCoordsRef(var value: LayoutCoordinates? = null)

internal fun buildBilingualMirrorBlocks(
    originalText: String,
    translationText: String?
): List<Pair<String, String?>> {
    if (originalText.isBlank()) return emptyList()
    val doubleBreakRegex = Regex("\\r?\\n\\s*\\r?\\n")
    var origBlocks = originalText.trim()
        .split(doubleBreakRegex)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    var transBlocks = translationText?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.split(doubleBreakRegex)
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        .orEmpty()

    if (origBlocks.size == 1 && transBlocks.size <= 1) {
        val singleLineOrig = originalText.trim().lines().map { it.trim() }.filter { it.isNotEmpty() }
        val singleLineTrans = translationText?.trim()?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        if (singleLineOrig.size > 1 && singleLineTrans.size == singleLineOrig.size) {
            origBlocks = singleLineOrig
            transBlocks = singleLineTrans
        }
    }

    if (transBlocks.isEmpty()) {
        return origBlocks.map { it to null }
    }
    if (transBlocks.size <= origBlocks.size) {
        return origBlocks.mapIndexed { index, orig ->
            orig to transBlocks.getOrNull(index)
        }
    }
    return origBlocks.mapIndexed { index, orig ->
        val pairedTranslation = if (index < origBlocks.lastIndex) {
            transBlocks[index]
        } else {
            transBlocks.drop(index).joinToString("\n")
        }
        orig to pairedTranslation
    }
}

@androidx.compose.runtime.Immutable
internal data class MessageWordSpan(
    val start: Int,
    val endExclusive: Int,
    val word: String,
    val matchedBonus: BonusWord?
)

internal fun resolveMessageWordSpans(
    text: String,
    bonusWords: List<BonusWord>
): List<MessageWordSpan> {
    if (text.isBlank()) return emptyList()
    val spans = mutableListOf<MessageWordSpan>()

    fun overlaps(start: Int, endExclusive: Int): Boolean =
        spans.any { start < it.endExclusive && endExclusive > it.start }

    val sortedBonuses = bonusWords
        .mapNotNull { bonus -> bonus.word.trim().takeIf { it.isNotEmpty() }?.let { bonus to it } }
        .sortedByDescending { it.second.length }

    for ((bonus, target) in sortedBonuses) {
        val boundaryRegex = Regex(
            "(?<![\\p{L}'’\\-])${Regex.escape(target)}(?![\\p{L}'’\\-])",
            RegexOption.IGNORE_CASE
        )
        boundaryRegex.findAll(text).forEach { match ->
            val s = match.range.first
            val e = match.range.last + 1
            if (!overlaps(s, e)) {
                spans.add(MessageWordSpan(s, e, match.value, bonus))
            }
        }
    }

    val wordRegex = Regex("[\\p{L}][\\p{L}'’\\-]*")
    wordRegex.findAll(text).forEach { match ->
        val s = match.range.first
        val e = match.range.last + 1
        if (!overlaps(s, e)) {
            spans.add(MessageWordSpan(s, e, match.value, null))
        }
    }

    return spans.sortedBy { it.start }
}

enum class TutorTab {
    TIP,
    GLOSSARY
}

internal fun previewFsrsIntervalLabel(
    lemma: LemmaItem,
    rating: FSRSRating,
    now: Long = System.currentTimeMillis()
): String {
    if (rating == FSRSRating.AGAIN) return "+10m"
    val card = FSRSCard(
        id = lemma.id,
        lemma = lemma.lemma,
        translation = lemma.translation,
        pos = lemma.pos,
        ipa = "",
        exampleSentence = lemma.exampleSentence,
        exampleTranslation = "",
        culturalNote = "",
        stability = lemma.stability,
        difficulty = lemma.difficulty,
        retrievability = 1.0,
        reps = lemma.repetitions,
        lapses = lemma.lapses,
        lastReview = lemma.lastReviewAt,
        nextReview = lemma.dueAt
    )
    val updated = FSRS.review(card = card, rating = rating, now = now)
    val days = FSRS.nextInterval(updated.stability)
    return "+${days}d"
}

@Immutable
private enum class ChatActiveOverlay {
    NONE,
    SESSION_SHEET,
    TETRIS_SHEET,
    AUDIO_POPOVER,
    REPLY_HINTS_SHEET,
    WORD_DROP
}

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
    isTetrisEnabled: Boolean = true,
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
    wordDropState: EnrichedWordCardUiState? = null,
    onOpenWordDrop: ((word: String, sentenceContext: String, bonusTranslationHint: String) -> Unit)? = null,
    onDismissWordDrop: () -> Unit = {},
    onRefreshWordDropWithAi: () -> Unit = {},
    onPromoteWordDropToFullCard: () -> Unit = {},
    onSpeakIsolatedWord: ((word: String, rate: Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val readingFont = LexiFonts.Reading
    val uiFont = LexiFonts.Ui
    val monoFont = LexiFonts.Mono
    val onAccentTextColor = if (theme.isDark) colors.background else Color.White
    val effectiveTargetLanguage = remember(activeSessionTargetLanguage, targetLanguage) {
        com.example.core.language.LanguageCatalog.normalizeToBcp47(activeSessionTargetLanguage)
            ?: com.example.core.language.LanguageCatalog.normalizeToBcp47(targetLanguage)
    }
    val isTargetLanguageConfigured = effectiveTargetLanguage != null
    val effectiveAttachedDocs = remember(attachedDocuments, activeDocument) {
        if (attachedDocuments.isNotEmpty()) attachedDocuments else listOfNotNull(activeDocument)
    }

    var auditoryFocusEnabled by rememberSaveable { mutableStateOf(false) }
    var activeOverlay by rememberSaveable { mutableStateOf(ChatActiveOverlay.NONE) }
    var sessionSheetTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var showDocLanguageModal by rememberSaveable { mutableStateOf(false) }
    val tetrisViewportSize = remember(tetrisBoardSize) {
        when (tetrisBoardSize) {
            TetrisBoardSize.COMPACT_8X6 -> com.example.data.tetris.TetrisViewportSize.SMALL
            TetrisBoardSize.STANDARD_8X8 -> com.example.data.tetris.TetrisViewportSize.MEDIUM
            TetrisBoardSize.WIDE_8X12 -> com.example.data.tetris.TetrisViewportSize.LARGE
        }
    }
    val isTetrisTranslucentBg = tetrisBackgroundStyle == com.example.data.TetrisBackgroundStyle.TRANSLUCENT_CHAT
    var editingUserMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editingDraftText by remember { mutableStateOf("") }
    val revealedMessages = remember { mutableStateMapOf<String, Boolean>() }
    val translationOverrideByMsg = remember { mutableStateMapOf<String, Boolean>() }
    val translationParagraphOverrides = remember { mutableStateMapOf<Pair<String, Int>, Boolean>() }
    val activeTutorTabByMsg = remember { mutableStateMapOf<String, TutorTab?>() }
    val expandedUserCorrections = remember { mutableStateMapOf<String, Boolean>() }
    var correctionCardCreatedToast by remember { mutableStateOf(false) }
    var replyHints by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var isLoadingReplyHints by remember { mutableStateOf(false) }
    var pendingHintToInsert by remember { mutableStateOf<String?>(null) }
    var revealedTargetWord by remember { mutableStateOf<String?>(null) }
    var summarySavedBanner by remember { mutableStateOf<String?>(null) }
    var shadowingTargetText by remember { mutableStateOf<String?>(null) }
    val localGlobalTranslations = remember(studyPrefs.globalShowTranslations) {
        mutableStateOf(studyPrefs.globalShowTranslations)
    }
    var globalShowTranslations by localGlobalTranslations

    val lastAiMessageId = remember(messages) {
        messages.lastOrNull { it.sender == MessageSender.AI }?.id
    }
    val lastUserMessageId = remember(messages) {
        messages.lastOrNull { it.sender == MessageSender.USER }?.id
    }

    var localReviewedSrsBadge by remember { mutableStateOf<String?>(null) }
    var localHandledSrsCardId by remember(postTurnSrsCard?.id) { mutableStateOf<String?>(null) }
    var selectedBonusWord by remember { mutableStateOf<BonusWord?>(null) }
    var selectedBonusContext by remember { mutableStateOf("") }
    var wordDropAnchorInRoot by remember { mutableStateOf<Offset?>(null) }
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
    var inspectedDiagnosticEvent by remember { mutableStateOf<com.example.data.diagnostics.DiagnosticEvent?>(null) }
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
            if (isGenerating) {
                listState.scrollToItem(totalItems - 1, Int.MAX_VALUE / 2)
            } else {
                listState.animateScrollToItem(totalItems - 1, Int.MAX_VALUE / 2)
            }
        }
    }

    LaunchedEffect(isGenerating, streamingReplyFlow, streamingReply) {
        if (!isGenerating) return@LaunchedEffect
        if (streamingReplyFlow != null) {
            var lastScrollMs = 0L
            streamingReplyFlow.collect { chunk ->
                if (!chunk.isNullOrBlank() && isNearBottom) {
                    val now = System.currentTimeMillis()
                    if (now - lastScrollMs >= 120L) {
                        lastScrollMs = now
                        val count = listState.layoutInfo.totalItemsCount
                        if (count > 0) {
                            listState.scrollToItem(count - 1, Int.MAX_VALUE / 2)
                        }
                    }
                }
            }
        } else if (!streamingReply.isNullOrBlank() && isNearBottom && totalItems > 0) {
            listState.scrollToItem(totalItems - 1, Int.MAX_VALUE / 2)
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
                    ChatActiveOverlay.AUDIO_POPOVER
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

            // Faixa fina silenciosa do Chat (E38 / RF-72): 5 controles em 1 linha com hitbox >= 48dp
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .testTag("chat_compact_header_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = tokens.touchTargetMin)
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 1. Chip Documento + Idioma Detectado (elipse permitida apenas para nome de doc longo)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = tokens.touchTargetMin)
                                .bouncingClickable { showDocLanguageModal = true }
                                .testTag("chat_doc_language_chip"),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = tokens.visualChipHeight)
                                    .clip(RoundedCornerShape(tokens.radiusSmall))
                                    .background(colors.card)
                                    .border(0.75.dp, colors.border, RoundedCornerShape(tokens.radiusSmall))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (activeLangEntry != null) {
                                        "${activeLangEntry.flagEmoji} $sessionTitleLabel • ${activeLangEntry.bcp47Code}"
                                    } else {
                                        "🌐 $sessionTitleLabel"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textPrimary,
                                    fontFamily = uiFont,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // 2. Botão único "Sessão" (unifica contagem de palavras + aba Resumo — E59 / RF-191)
                        val sessionOpen = activeOverlay == ChatActiveOverlay.SESSION_SHEET
                        Box(
                            modifier = Modifier
                                .heightIn(min = tokens.touchTargetMin)
                                .bouncingClickable {
                                    sessionSheetTabIndex = 0
                                    activeOverlay = if (sessionOpen) {
                                        ChatActiveOverlay.NONE
                                    } else {
                                        ChatActiveOverlay.SESSION_SHEET
                                    }
                                }
                                .testTag("chat_word_count_pill"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .heightIn(min = tokens.visualChipHeight)
                                    .clip(RoundedCornerShape(tokens.radiusSmall))
                                    .background(if (sessionOpen) colors.accentSoft else colors.card)
                                    .border(
                                        width = 0.75.dp,
                                        color = if (sessionOpen) colors.accent else colors.border,
                                        shape = RoundedCornerShape(tokens.radiusSmall)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Sessão",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (sessionOpen) colors.accent else colors.textPrimary,
                                    fontFamily = uiFont,
                                    maxLines = 1
                                )
                                Text(
                                    text = wordCountLabel,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (sessionOpen) colors.accent else colors.textSecondary,
                                    fontFamily = monoFont,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    maxLines = 1
                                )
                            }
                        }

                        // 3b. Botão do Tetris de Vocabulário no topo (E51 / E59)
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                                .bouncingClickable {
                                    if (isTetrisEnabled && activeOverlay == ChatActiveOverlay.TETRIS_SHEET) {
                                        activeOverlay = ChatActiveOverlay.NONE
                                    }
                                    onToggleTetris()
                                }
                                .testTag("chat_tetris_toggle_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .heightIn(min = tokens.visualChipHeight)
                                    .clip(RoundedCornerShape(tokens.radiusSmall))
                                    .background(if (isTetrisEnabled) colors.accentSoft else Color.Transparent)
                                    .border(
                                        width = 0.75.dp,
                                        color = if (isTetrisEnabled) colors.accent else colors.border,
                                        shape = RoundedCornerShape(tokens.radiusSmall)
                                    )
                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GridView,
                                    contentDescription = "Tetris de Vocabulário",
                                    tint = if (isTetrisEnabled) colors.accent else colors.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        // 4. Botão global de tradução da sessão (C14)
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                                .bouncingClickable {
                                    val next = !globalShowTranslations
                                    globalShowTranslations = next
                                    translationOverrideByMsg.clear()
                                    translationParagraphOverrides.clear()
                                    onToggleGlobalTranslations(next)
                                }
                                .testTag("chat_global_translation_toggle"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .heightIn(min = tokens.visualChipHeight)
                                    .clip(RoundedCornerShape(tokens.radiusSmall))
                                    .background(if (globalShowTranslations) colors.accentSoft else Color.Transparent)
                                    .border(
                                        width = 0.75.dp,
                                        color = if (globalShowTranslations) colors.accent else colors.border,
                                        shape = RoundedCornerShape(tokens.radiusSmall)
                                    )
                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (globalShowTranslations) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                    contentDescription = androidx.compose.ui.res.stringResource(com.example.R.string.chat_global_translation_desc),
                                    tint = if (globalShowTranslations) colors.accent else colors.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        // 4c. Botão "Voltar ao card" quando veio de Flashcard (C16)
                        if (!returnToCardId.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = tokens.touchTargetMin)
                                    .bouncingClickable { onReturnToCard(returnToCardId) }
                                    .testTag("chat_return_to_card_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = tokens.visualChipHeight)
                                        .clip(RoundedCornerShape(tokens.radiusSmall))
                                        .background(colors.accentSoft)
                                        .border(0.75.dp, colors.accent, RoundedCornerShape(tokens.radiusSmall))
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = androidx.compose.ui.res.stringResource(com.example.R.string.chat_return_to_card),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.accent,
                                        fontFamily = uiFont
                                    )
                                }
                            }
                        }

                        // 5. Menu popover ⚙ (somente ações do chat: Pedir Dica e 🎧 Foco Auditivo; Velocidade removida para Ajustes > Voz)
                        val popoverOpen = activeOverlay == ChatActiveOverlay.AUDIO_POPOVER
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                                    .bouncingClickable {
                                        activeOverlay = if (popoverOpen) {
                                            ChatActiveOverlay.NONE
                                        } else {
                                            ChatActiveOverlay.AUDIO_POPOVER
                                        }
                                    }
                                    .testTag("chat_audio_controls_toggle"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = tokens.visualChipHeight)
                                        .clip(RoundedCornerShape(tokens.radiusSmall))
                                        .background(if (popoverOpen) colors.accentSoft else Color.Transparent)
                                        .border(
                                            width = 0.75.dp,
                                            color = if (popoverOpen) colors.accent else colors.border,
                                            shape = RoundedCornerShape(tokens.radiusSmall)
                                        )
                                        .padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Settings,
                                        contentDescription = "Ações do chat",
                                        tint = if (popoverOpen) colors.accent else colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = popoverOpen,
                                onDismissRequest = { activeOverlay = ChatActiveOverlay.NONE },
                                modifier = Modifier
                                    .background(colors.card)
                                    .testTag("chat_actions_popover")
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = I18n.t("ask_hint", currentLanguage),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = colors.textPrimary,
                                            fontFamily = uiFont
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.TipsAndUpdates,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        activeOverlay = ChatActiveOverlay.NONE
                                        onAskHint()
                                    },
                                    modifier = Modifier
                                        .heightIn(min = tokens.touchTargetMin)
                                        .testTag("audio_hint_button")
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = I18n.t("auditory_focus", currentLanguage),
                                            fontSize = 13.sp,
                                            fontWeight = if (auditoryFocusEnabled) FontWeight.Bold else FontWeight.Medium,
                                            color = if (auditoryFocusEnabled) colors.accent else colors.textPrimary,
                                            fontFamily = uiFont
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Headphones,
                                            contentDescription = null,
                                            tint = if (auditoryFocusEnabled) colors.accent else colors.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        auditoryFocusEnabled = !auditoryFocusEnabled
                                        activeOverlay = ChatActiveOverlay.NONE
                                    },
                                    modifier = Modifier
                                        .heightIn(min = tokens.touchTargetMin)
                                        .testTag("auditory_focus_toggle")
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.border)
                    )
                }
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
                        fontSize = 11.sp,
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
                        fontSize = 11.sp,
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
                            fontSize = 11.5.sp,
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
                                    fontSize = 12.sp,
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
                                    fontSize = 12.sp,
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
                        fontSize = 11.sp,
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
                            fontSize = 11.sp,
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

            // Lista de mensagens com fundo translúcido opcional + overlays não modais (E59)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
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
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .lexiClarityMask(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                items(
                    items = messages,
                    key = { it.id },
                    contentType = { it.sender }
                ) { msg ->
                    val isAi = msg.sender == MessageSender.AI
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isAi) Arrangement.Start else Arrangement.End
                    ) {
                        if (isAi) {
                            val isRevealed = revealedMessages[msg.id] == true
                            val shouldBlur = auditoryFocusEnabled && !isRevealed
                            val isTranslationVisible = translationOverrideByMsg[msg.id] ?: globalShowTranslations
                            val activeTab = activeTutorTabByMsg[msg.id]
                            AiMessageBubble(
                                msg = msg,
                                shouldBlur = shouldBlur,
                                isTranslationVisible = isTranslationVisible,
                                paragraphOverrides = translationParagraphOverrides,
                                onToggleParagraphTranslation = { pIdx ->
                                    val current = translationParagraphOverrides[msg.id to pIdx] ?: isTranslationVisible
                                    translationParagraphOverrides[msg.id to pIdx] = !current
                                },
                                activeTab = activeTab,
                                theme = theme,
                                currentLanguage = currentLanguage,
                                avatarBrush = tutorAvatarBrush,
                                readingFont = readingFont,
                                uiFont = uiFont,
                                onReveal = { revealedMessages[msg.id] = true },
                                onToggleTranslation = {
                                    val currentlyVisible = translationOverrideByMsg[msg.id] ?: globalShowTranslations
                                    translationOverrideByMsg[msg.id] = !currentlyVisible
                                    val keysToRemove = translationParagraphOverrides.keys.filter { it.first == msg.id }
                                    keysToRemove.forEach { translationParagraphOverrides.remove(it) }
                                },
                                onSelectTab = { tab ->
                                    activeTutorTabByMsg[msg.id] = if (activeTab == tab) null else tab
                                },
                                onSpeakText = onSpeakText,
                                onPrefetchAudio = onPrefetchAudio,
                                onWordClick = { word, matchedBonus, anchorRoot ->
                                    openWordDropFromTap(word, matchedBonus, msg.text, anchorRoot)
                                },
                                onBonusWordClick = { bonus ->
                                    openWordDropFromTap(bonus.word, bonus, msg.text, null)
                                },
                                onAnalyzeOnDemand = { onAnalyzeMessageOnDemand(msg.id) },
                                isLastAiMessage = msg.id == lastAiMessageId,
                                isGenerating = isGenerating,
                                onRegenerate = onRegenerateLastResponse,
                                onToggleFavorite = { onToggleMessageFavorite(msg.id) },
                                onStartShadowing = { shadowingTargetText = msg.text }
                            )
                        } else {
                            val isCorrectionOpen = expandedUserCorrections[msg.id] == true
                            UserMessageBubble(
                                msg = msg,
                                isCorrectionOpen = isCorrectionOpen,
                                theme = theme,
                                currentLanguage = currentLanguage,
                                userBubbleBrush = userBubbleBrush,
                                onAccentTextColor = onAccentTextColor,
                                readingFont = readingFont,
                                uiFont = uiFont,
                                onToggleCorrection = {
                                    expandedUserCorrections[msg.id] = !isCorrectionOpen
                                },
                                onSpeakText = onSpeakText,
                                onCorrectionWordClick = { word, anchorRoot ->
                                    openWordDropFromTap(word, null, msg.correctedText, anchorRoot)
                                },
                                canEditAndResubmit = msg.id == lastUserMessageId && !isGenerating,
                                suppressInlineCorrection = studyPrefs.correctionRigor == CorrectionRigor.END_ONLY ||
                                    studyPrefs.correctionRigor == CorrectionRigor.NONE,
                                onCreateCorrectionCard = { wrong, fixed ->
                                    onCreateCorrectionCard(wrong, fixed)
                                    correctionCardCreatedToast = true
                                },
                                onToggleFavorite = { onToggleMessageFavorite(msg.id) },
                                onRequestEdit = {
                                    editingUserMessage = msg
                                    editingDraftText = msg.text
                                }
                            )
                        }
                    }
                }

                if (isGenerating) {
                    item(key = "generating", contentType = "GENERATING") {
                        StreamingReplySlot(
                            streamingReplyFlow = streamingReplyFlow,
                            fallbackStreamingReply = streamingReply,
                            auditoryFocusEnabled = auditoryFocusEnabled,
                            theme = theme,
                            currentLanguage = currentLanguage,
                            avatarBrush = tutorAvatarBrush,
                            readingFont = readingFont,
                            uiFont = uiFont
                        )
                    }
                }

                if (chatTurnError != null && !isGenerating) {
                    item(key = "turn_error", contentType = "ERROR") {
                        val tokens = LocalLexiTokens.current
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_turn_error_card"),
                            shape = RoundedCornerShape(tokens.radiusMedium),
                            color = colors.warningSoft,
                            border = BorderStroke(1.dp, colors.warning)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = chatTurnError.message,
                                    fontSize = 12.sp,
                                    color = colors.textPrimary,
                                    fontFamily = uiFont
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = {
                                            val found = com.example.data.diagnostics.AppErrorReporter
                                                .findEventById(chatTurnError.diagnosticEventId)
                                            inspectedDiagnosticEvent = found ?: com.example.data.diagnostics.DiagnosticEvent(
                                                id = "diag_inline_chat",
                                                timestampMs = System.currentTimeMillis(),
                                                timestampIso = "Agora",
                                                severity = com.example.data.diagnostics.ErrorSeverity.ERROR,
                                                domain = com.example.data.diagnostics.ErrorDomain.LLM_CLOUD,
                                                code = chatTurnError.diagnosticCode ?: "ERR-CHAT-TURN",
                                                operation = "ConversaScreen.sendMessage",
                                                userMessage = chatTurnError.message,
                                                technicalMessage = chatTurnError.message,
                                                exceptionClass = "LlmTurnException",
                                                rootCauseMessage = chatTurnError.message,
                                                stackTraceSnippet = ""
                                            )
                                        },
                                        modifier = Modifier
                                            .heightIn(min = tokens.touchTargetMin)
                                            .testTag("chat_turn_inspect_error_button")
                                    ) {
                                        Text(
                                            text = if (!chatTurnError.diagnosticCode.isNullOrBlank()) {
                                                "Ver Causa (${chatTurnError.diagnosticCode})"
                                            } else {
                                                "Ver Causa"
                                            },
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textSecondary,
                                            fontFamily = uiFont
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    if (chatTurnError.canConfigureAi) {
                                        TextButton(
                                            onClick = onOpenAiSettings,
                                            modifier = Modifier
                                                .heightIn(min = tokens.touchTargetMin)
                                                .testTag("chat_turn_configure_ai_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Settings,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = I18n.t("configure_ai", currentLanguage),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.accent,
                                                fontFamily = uiFont,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    TextButton(
                                        onClick = onRetryLastTurn,
                                        modifier = Modifier
                                            .heightIn(min = tokens.touchTargetMin)
                                            .testTag("chat_turn_retry_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = I18n.t("retry_turn", currentLanguage),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.accent,
                                            fontFamily = uiFont
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

                if (showTetris && isTetrisTranslucentBg && messages.isNotEmpty()) {
                    com.example.ui.conversa.VocabTetrisVerticalFadeScrim(
                        theme = theme,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .height(96.dp)
                    )
                }

                if (messages.isEmpty() && !isGenerating && chatTurnError == null) {
                    if (!isTargetLanguageConfigured) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 24.dp)
                        ) {
                            com.example.ui.components.TargetLanguageEmptyState(
                                theme = theme,
                                onGoToSettings = onGoToSettings
                            )
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 24.dp)
                                .testTag("chat_empty_editorial_greeting")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoStories,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = I18n.t("chat_empty_editorial_greeting", currentLanguage),
                                fontFamily = readingFont,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Surface(
                                color = colors.accentSoft,
                                shape = RoundedCornerShape(tokens.radiusMedium),
                                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 320.dp)
                                    .heightIn(min = tokens.touchTargetMin)
                                    .bouncingClickable { onOpenAddContent() }
                                    .testTag("chat_empty_attach_material_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (effectiveAttachedDocs.isEmpty()) {
                                                "Adicionar documento ou colar texto"
                                            } else {
                                                "${effectiveAttachedDocs.size} conteúdo(s) anexado(s) • Adicionar mais"
                                            },
                                            fontFamily = uiFont,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "PDF, TXT ou texto colado para estudar neste chat",
                                            fontFamily = uiFont,
                                            fontSize = 11.5.sp,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = !isNearBottom && messages.isNotEmpty(),
                    enter = fadeIn(tween(160)) + slideInVertically { it / 2 },
                    exit = fadeOut(tween(150)) + slideOutVertically { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 12.dp, bottom = 10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(tokens.radiusPill),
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
                    val summary = remember(messages) { ChatSessionSummaryBuilder.build(messages) }
                    Surface(
                        color = colors.card,
                        shape = RoundedCornerShape(topStart = tokens.radiusModal, topEnd = tokens.radiusModal),
                        border = BorderStroke(tokens.borderHairline, colors.border),
                        shadowElevation = tokens.elevationFloating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 330.dp)
                            .align(Alignment.BottomCenter)
                            .testTag("chat_session_sheet")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Sessão",
                                    fontFamily = readingFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = colors.textPrimary
                                )
                                IconButton(
                                    onClick = { activeOverlay = ChatActiveOverlay.NONE },
                                    modifier = Modifier
                                        .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                                        .testTag("chat_session_sheet_close_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Fechar sessão",
                                        tint = colors.textSecondary
                                    )
                                }
                            }

                            LexiSegmentedControl(
                                items = listOf(
                                    "Palavras" to "session_tab_words",
                                    "Resumo" to "session_tab_summary"
                                ),
                                selectedIndex = sessionSheetTabIndex,
                                onSelect = { sessionSheetTabIndex = it },
                                theme = theme
                            )

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (sessionSheetTabIndex == 0) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("chat_word_count_breakdown"),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${I18n.t("word_count_you", currentLanguage)}: ${conversationWordStats.userWords}",
                                                fontSize = 12.sp,
                                                color = colors.textPrimary,
                                                fontFamily = monoFont
                                            )
                                            Text(
                                                text = "${I18n.t("word_count_assistant", currentLanguage)}: ${conversationWordStats.aiWords}",
                                                fontSize = 12.sp,
                                                color = colors.textPrimary,
                                                fontFamily = monoFont
                                            )
                                            Text(
                                                text = "${I18n.t("word_count_total", currentLanguage)}: ${conversationWordStats.totalWords}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.accent,
                                                fontFamily = monoFont
                                            )
                                        }
                                        if (expandedUserWordFreqs.isNotEmpty()) {
                                            FlowRow(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("chat_word_freq_list"),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                expandedUserWordFreqs.take(24).forEach { (word, count) ->
                                                    Surface(
                                                        color = colors.accentSoft,
                                                        shape = RoundedCornerShape(tokens.radiusSmall),
                                                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                                                        modifier = Modifier.testTag("chat_word_freq_chip_$word")
                                                    ) {
                                                        Text(
                                                            text = "${count}x $word",
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = colors.accent,
                                                            fontFamily = monoFont,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            Text(
                                                text = "Envie mensagens no idioma estudado para acompanhar as palavras usadas nesta conversa.",
                                                fontSize = 12.sp,
                                                color = colors.textSecondary,
                                                fontFamily = uiFont
                                            )
                                        }
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("chat_session_summary_dialog"),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Turnos na sessão: ${summary.userTurnCount}",
                                            fontFamily = uiFont,
                                            fontSize = 12.sp,
                                            color = colors.textSecondary
                                        )
                                        if (summary.corrections.isNotEmpty()) {
                                            Text(
                                                text = "Correções registradas:",
                                                fontFamily = uiFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = colors.accent
                                            )
                                            summary.corrections.forEach { corr ->
                                                Text(
                                                    text = "• ${corr.wrongText} → ${corr.correctedText}",
                                                    fontFamily = readingFont,
                                                    fontSize = 12.sp,
                                                    color = colors.textPrimary
                                                )
                                            }
                                            LexiActionButton(
                                                text = androidx.compose.ui.res.stringResource(
                                                    com.example.R.string.chat_save_summary_corrections,
                                                    summary.corrections.size
                                                ),
                                                onClick = {
                                                    summary.corrections.forEach { corr ->
                                                        onCreateCorrectionCard(corr.wrongText, corr.correctedText)
                                                    }
                                                    summarySavedBanner = "${summary.corrections.size} cards de correção salvos."
                                                    activeOverlay = ChatActiveOverlay.NONE
                                                },
                                                theme = theme,
                                                emphasis = ActionEmphasis.SECONDARY,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = tokens.touchTargetMin)
                                                    .testTag("btn_save_summary_corrections")
                                            )
                                        }
                                        if (summary.newWords.isNotEmpty()) {
                                            Text(
                                                text = "Palavras novas (${summary.newWords.size}):",
                                                fontFamily = uiFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = colors.accent
                                            )
                                            summary.newWords.forEach { item ->
                                                val pt = if (item.translationPt.isNotBlank()) " — ${item.translationPt}" else ""
                                                Text(
                                                    text = "• ${item.word}$pt",
                                                    fontFamily = uiFont,
                                                    fontSize = 12.sp,
                                                    color = colors.textPrimary
                                                )
                                            }
                                            LexiActionButton(
                                                text = androidx.compose.ui.res.stringResource(
                                                    com.example.R.string.chat_save_summary_words,
                                                    summary.newWords.size
                                                ),
                                                onClick = {
                                                    onSaveSummaryWords(summary.newWords.map { it.word to it.translationPt })
                                                    summarySavedBanner = "${summary.newWords.size} palavras salvas no deck."
                                                    activeOverlay = ChatActiveOverlay.NONE
                                                },
                                                theme = theme,
                                                emphasis = ActionEmphasis.PRIMARY,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = tokens.touchTargetMin)
                                                    .testTag("btn_save_summary_words")
                                            )
                                        }
                                        if (summary.corrections.isEmpty() && summary.newWords.isEmpty()) {
                                            Text(
                                                text = "Nenhuma correção ou palavra nova acumulada nesta conversa ainda.",
                                                fontFamily = uiFont,
                                                fontSize = 12.sp,
                                                color = colors.textSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val activeSrsCard = postTurnSrsCard?.takeIf { localHandledSrsCardId != it.id }
            val isSrsCardVisible = activeSrsCard != null

            // Card SRS Inline Não-Bloqueante entre o último turno e o input
            if (activeSrsCard != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("post_turn_srs_card"),
                    shape = RoundedCornerShape(18.dp),
                    color = colors.card,
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "⚡ Revisão Rápida (SRS) • ${activeSrsCard.lemma}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                fontFamily = uiFont
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(
                                    onClick = { onSpeakText(activeSrsCard.lemma) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .intentPrefetch(activeSrsCard.lemma) { onPrefetchAudio(activeSrsCard.lemma) }
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Ouvir card SRS",
                                        tint = colors.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        localHandledSrsCardId = activeSrsCard.id
                                        onDismissPostTurnSrsCard()
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("srs_dismiss_button")
                                ) {
                                    Text(
                                        text = I18n.t("not_now", currentLanguage),
                                        fontSize = 12.sp,
                                        color = colors.textSecondary,
                                        fontFamily = uiFont
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${activeSrsCard.translation} — “${activeSrsCard.exampleSentence}”",
                            fontSize = 12.sp,
                            color = colors.textSecondary,
                            fontFamily = readingFont
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val previewCard = remember(
                            activeSrsCard.id,
                            activeSrsCard.stability,
                            activeSrsCard.difficulty,
                            activeSrsCard.repetitions,
                            activeSrsCard.lapses,
                            activeSrsCard.dueAt,
                            activeSrsCard.lastReviewAt
                        ) {
                            com.example.model.FSRSCard(
                                id = activeSrsCard.id,
                                lemma = activeSrsCard.lemma,
                                translation = activeSrsCard.translation,
                                pos = activeSrsCard.pos,
                                ipa = "",
                                exampleSentence = activeSrsCard.exampleSentence,
                                exampleTranslation = "",
                                culturalNote = "",
                                stability = if (activeSrsCard.stability > 0.0) activeSrsCard.stability else 1.0,
                                difficulty = if (activeSrsCard.difficulty > 0.0) activeSrsCard.difficulty else 5.0,
                                reps = activeSrsCard.repetitions,
                                lapses = activeSrsCard.lapses,
                                lastReview = activeSrsCard.lastReviewAt,
                                nextReview = activeSrsCard.dueAt
                            )
                        }
                        val intervals = remember(previewCard) {
                            com.example.flashcards.FSRS.previewIntervals(previewCard)
                        }
                        com.example.ui.components.SrsRatingBar(
                            intervals = intervals,
                            theme = theme,
                            onSelectRating = { fsrsRating ->
                                val mapped = when (fsrsRating) {
                                    com.example.model.FSRSRating.AGAIN -> SrsRating.AGAIN
                                    com.example.model.FSRSRating.HARD -> SrsRating.HARD
                                    com.example.model.FSRSRating.GOOD -> SrsRating.GOOD
                                    com.example.model.FSRSRating.EASY -> SrsRating.EASY
                                }
                                val label = intervals[fsrsRating].orEmpty()
                                localHandledSrsCardId = activeSrsCard.id
                                localReviewedSrsBadge = "✓ Revisado: $label (${activeSrsCard.lemma})"
                                onReviewPostTurnSrsCard(activeSrsCard.id, mapped.code)
                            }
                        )
                    }
                }
            } else if (activeSrsBadge != null) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.successSoft)
                        .border(1.dp, colors.success.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .testTag("srs_reviewed_badge"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activeSrsBadge,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.success,
                        fontFamily = uiFont
                    )
                }
            }

            // Faixa C11: Alvos do dia acima do composer (1 linha horizontal, ícone 🎯 no lugar de texto longo — E59 / RF-191)
            val displayedTargets = remember(dailyTargetLemmas, dailySlots) {
                dailyTargetLemmas.ifEmpty { dailySlots }.take(3)
            }
            val targetsStripContent: (@Composable () -> Unit)? = if (isTargetLanguageConfigured && displayedTargets.isNotEmpty()) ({
                val dailyTargetsDesc = androidx.compose.ui.res.stringResource(com.example.R.string.chat_daily_targets_title)
                Row(
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .testTag("chat_daily_targets_strip"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🎯",
                        fontSize = 14.sp,
                        fontFamily = uiFont,
                        modifier = Modifier.semantics { contentDescription = dailyTargetsDesc }
                    )
                    displayedTargets.forEach { target ->
                        val isUsed = target.lemma.lowercase() in usedTargetLemmas
                        val isRevealed = revealedTargetWord == target.lemma
                        Surface(
                            color = if (isUsed) colors.successSoft else colors.surface,
                            shape = RoundedCornerShape(tokens.radiusPill),
                            border = BorderStroke(
                                1.dp,
                                if (isUsed) colors.success.copy(alpha = 0.5f) else colors.border
                            ),
                            modifier = Modifier
                                .heightIn(min = tokens.touchTargetMin)
                                .bouncingClickable {
                                    revealedTargetWord = if (isRevealed) null else target.lemma
                                }
                                .testTag("chat_daily_target_chip_${target.lemma.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isRevealed && target.translation.isNotBlank()) {
                                        "${target.lemma} (${target.translation})"
                                    } else {
                                        target.lemma
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isUsed) colors.success else colors.textPrimary,
                                    fontFamily = uiFont,
                                    maxLines = 2
                                )
                                if (isUsed) {
                                    Text(
                                        text = "✓ ${androidx.compose.ui.res.stringResource(com.example.R.string.chat_target_used_badge)}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.success,
                                        fontFamily = uiFont,
                                        modifier = Modifier.testTag("chat_target_used_${target.lemma.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            }) else null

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

            AnimatedVisibility(
                visible = activeOverlay == ChatActiveOverlay.REPLY_HINTS_SHEET,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    color = colors.card,
                    shape = RoundedCornerShape(topStart = tokens.radiusMedium, topEnd = tokens.radiusMedium),
                    border = BorderStroke(tokens.borderHairline, colors.border),
                    shadowElevation = tokens.elevationCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = if (isImeVisible) 76.dp else 210.dp)
                        .testTag("chat_reply_hints_sheet")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isLoadingReplyHints && replyHints.isEmpty()) {
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.example.R.string.chat_reply_hint_loading),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.textSecondary,
                                fontFamily = uiFont
                            )
                        } else if (isImeVisible) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                replyHints.forEachIndexed { idx, (targetText, _) ->
                                    Surface(
                                        color = colors.accentSoft,
                                        shape = RoundedCornerShape(tokens.radiusPill),
                                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.4f)),
                                        modifier = Modifier
                                            .heightIn(min = tokens.touchTargetMin)
                                            .bouncingClickable {
                                                pendingHintToInsert = targetText
                                                replyHints = emptyList()
                                                activeOverlay = ChatActiveOverlay.NONE
                                            }
                                            .testTag("chat_reply_hint_option_$idx")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = targetText,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textPrimary,
                                                fontFamily = readingFont
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.example.R.string.chat_reply_hint_btn),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accent,
                                    fontFamily = uiFont
                                )
                                IconButton(
                                    onClick = { activeOverlay = ChatActiveOverlay.NONE },
                                    modifier = Modifier.sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Fechar sugestões",
                                        tint = colors.textSecondary
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                replyHints.forEachIndexed { idx, (targetText, ptText) ->
                                    Surface(
                                        color = colors.accentSoft,
                                        shape = RoundedCornerShape(tokens.radiusSmall),
                                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = tokens.touchTargetMin)
                                            .bouncingClickable {
                                                pendingHintToInsert = targetText
                                                replyHints = emptyList()
                                                activeOverlay = ChatActiveOverlay.NONE
                                            }
                                            .testTag("chat_reply_hint_option_$idx")
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                            Text(
                                                text = targetText,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textPrimary,
                                                fontFamily = readingFont
                                            )
                                            if (ptText.isNotBlank()) {
                                                Text(
                                                    text = ptText,
                                                    fontSize = 12.sp,
                                                    color = colors.textSecondary,
                                                    fontFamily = uiFont
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (correctionCardCreatedToast) {
                Text(
                    text = androidx.compose.ui.res.stringResource(com.example.R.string.chat_correction_card_created),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.success,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
                )
            }
            summarySavedBanner?.let { banner ->
                Text(
                    text = banner,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.success,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
                )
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
                availableGeminiModels = availableGeminiModels,
                onSelectProvider = onSelectProvider,
                onSelectGeminiModel = onSelectGeminiModel,
                onOpenAiSettings = onOpenAiSettings,
                showReplyHintButton = canShowReplyHintButton,
                isReplyHintsOpen = activeOverlay == ChatActiveOverlay.REPLY_HINTS_SHEET,
                isLoadingReplyHints = isLoadingReplyHints,
                onToggleReplyHints = {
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
            )
        }
    }

    if (activeOverlay == ChatActiveOverlay.WORD_DROP && selectedBonusWord != null) {
        val bonus = selectedBonusWord!!
        val normalizedKey = bonus.word.trim().lowercase()
        val isAlreadySaved = locallySavedBonusWords[normalizedKey] == true ||
            savedLemmaWords.any { it.equals(bonus.word.trim(), ignoreCase = true) } ||
            dailySlots.any { it.lemma.equals(bonus.word.trim(), ignoreCase = true) }

        val effectiveWordDropState = wordDropState ?: remember(bonus, selectedBonusContext, effectiveTargetLanguage) {
            EnrichedWordCardUiState.Loaded(
                card = WordCardEnrichmentService.buildLocalFallbackCard(
                    word = bonus.word,
                    languageCode = effectiveTargetLanguage ?: "en-US",
                    translationHint = bonus.translation,
                    exampleHint = selectedBonusContext
                )
            )
        }

        var popupSize by remember(bonus.word) { mutableStateOf(IntSize.Zero) }
        val anchorInContainer = remember(wordDropAnchorInRoot, rootSize) {
            val rawAnchor = wordDropAnchorInRoot
            val coords = rootCoordsRef.value
            when {
                rawAnchor != null && coords != null && coords.isAttached -> {
                    val rootPos = coords.positionInRoot()
                    Offset(rawAnchor.x - rootPos.x, rawAnchor.y - rootPos.y)
                }
                rawAnchor != null -> rawAnchor
                rootSize.width > 0 && rootSize.height > 0 -> {
                    Offset(rootSize.width * 0.5f, rootSize.height * 0.42f)
                }
                else -> Offset(200f, 320f)
            }
        }
        val topSafeMarginPx = with(density) { 64.dp.roundToPx() }
        val horizontalMarginPx = with(density) { 12.dp.roundToPx() }
        val gapPx = with(density) { 8.dp.roundToPx() }
        val placement = remember(anchorInContainer, rootSize, popupSize) {
            computeWordDropPlacement(
                anchorInContainer = anchorInContainer,
                containerSize = rootSize,
                popupSize = popupSize,
                topSafeMarginPx = topSafeMarginPx,
                horizontalMarginPx = horizontalMarginPx,
                gapPx = gapPx
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(24f)
                .pointerInput(Unit) {
                    detectTapGestures { closeWordDropOverlay() }
                }
        ) {
            WordDropPopover(
                word = bonus.word,
                state = effectiveWordDropState,
                theme = theme,
                currentLanguage = currentLanguage,
                isAlreadySavedInSrs = isAlreadySaved,
                beakAtBottom = if (wordDropAnchorInRoot != null) placement.beakAtBottom else false,
                beakCenterXFraction = if (wordDropAnchorInRoot != null) placement.beakCenterXFraction else 0.5f,
                onSpeakNormal = { text ->
                    onSpeakIsolatedWord?.invoke(text, SpeechManager.ISOLATED_NORMAL_RATE) ?: onSpeakText(text)
                },
                onSpeakSlow = { text ->
                    onSpeakIsolatedWord?.invoke(text, SpeechManager.ISOLATED_SLOW_RATE) ?: onSpeakText(text)
                },
                onSaveToSrs = { card ->
                    if (!isAlreadySaved) {
                        locallySavedBonusWords[normalizedKey] = true
                        val resolvedBonus = if (bonus.translation.isBlank() && card != null && card.translation.isNotBlank()) {
                            bonus.copy(translation = card.translation)
                        } else {
                            bonus
                        }
                        onSaveBonusWordToSrs(resolvedBonus, selectedBonusContext)
                    }
                },
                onOpenFullCard = {
                    selectedBonusWord = null
                    wordDropAnchorInRoot = null
                    activeOverlay = ChatActiveOverlay.NONE
                    onPromoteWordDropToFullCard()
                },
                onEnrichWithAi = onRefreshWordDropWithAi,
                onDismiss = closeWordDropOverlay,
                modifier = Modifier
                    .then(
                        if (rootSize.width > 0 && rootSize.height > 0 && popupSize.width > 0 && popupSize.height > 0) {
                            Modifier.offset { IntOffset(placement.offsetX, placement.offsetY) }
                        } else {
                            Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 16.dp)
                        }
                    )
                    .onGloballyPositioned { coords ->
                        if (popupSize != coords.size) {
                            popupSize = coords.size
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { /* consome toque dentro do balão */ }
                    }
            )
        }
    }

    editingUserMessage?.let { targetMsg ->
        Dialog(
            onDismissRequest = { editingUserMessage = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background.copy(alpha = if (theme.isDark) 0.58f else 0.42f))
                    .pointerInput(Unit) { detectTapGestures { editingUserMessage = null } }
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                LexiGlassModalContainer(
                    theme = theme,
                    cornerRadius = tokens.radiusModal,
                    contentPadding = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .testTag("edit_resubmit_dialog")
                        .pointerInput(Unit) { detectTapGestures { } }
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Editar e reenviar",
                            fontFamily = readingFont,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Uma nova resposta será gerada a partir desta mensagem.",
                            fontFamily = uiFont,
                            fontSize = 12.sp,
                            color = colors.textSecondary
                        )
                        OutlinedTextField(
                            value = editingDraftText,
                            onValueChange = { editingDraftText = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 96.dp)
                                .lexiClarityMask()
                                .testTag("edit_resubmit_text_field"),
                            textStyle = TextStyle(fontSize = 14.sp, color = colors.textPrimary, fontFamily = uiFont),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.accent,
                                unfocusedBorderColor = colors.border,
                                focusedTextColor = colors.textPrimary,
                                unfocusedTextColor = colors.textPrimary
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { editingUserMessage = null },
                                modifier = Modifier
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("edit_resubmit_cancel_btn")
                            ) {
                                Text(
                                    text = I18n.t("close", currentLanguage),
                                    color = colors.textSecondary,
                                    fontFamily = uiFont
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            LexiActionButton(
                                text = "Reenviar",
                                onClick = {
                                    val updated = editingDraftText.trim()
                                    if (updated.isNotEmpty()) {
                                        onEditAndResubmitMessage(targetMsg.id, updated)
                                        editingUserMessage = null
                                    }
                                },
                                enabled = editingDraftText.isNotBlank(),
                                theme = theme,
                                modifier = Modifier
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("edit_resubmit_confirm_btn")
                            )
                        }
                    }
                }
            }
        }
    }

    inspectedDiagnosticEvent?.let { ev ->
        com.example.ui.components.ErrorDetailModal(
            event = ev,
            theme = theme,
            onDismiss = { inspectedDiagnosticEvent = null }
        )
    }

    if (showDocLanguageModal) {
        val currentEntry = com.example.core.language.LanguageCatalog.entryOrNull(activeSessionTargetLanguage)
        Dialog(
            onDismissRequest = { showDocLanguageModal = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background.copy(alpha = if (theme.isDark) 0.58f else 0.42f))
                    .pointerInput(Unit) { detectTapGestures { showDocLanguageModal = false } }
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                LexiGlassModalContainer(
                    theme = theme,
                    cornerRadius = tokens.radiusModal,
                    contentPadding = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .testTag("chat_doc_language_modal")
                        .pointerInput(Unit) { detectTapGestures { } }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Language,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = activeDocument?.nome ?: I18n.t("free_chat_label", currentLanguage),
                                        fontFamily = readingFont,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (currentEntry != null) {
                                            "${currentEntry.flagEmoji} Idioma ativo: ${currentEntry.displayNamePt}"
                                        } else {
                                            "🌐 Nenhum idioma selecionado"
                                        },
                                        fontFamily = uiFont,
                                        fontSize = 11.sp,
                                        color = colors.accent
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showDocLanguageModal = false },
                                modifier = Modifier
                                    .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                                    .bounceClick()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = I18n.t("close", currentLanguage),
                                    tint = colors.textSecondary
                                )
                            }
                        }

                        activeDocument?.resumoEstrutural?.takeIf { it.isNotBlank() }?.let { summary ->
                            Surface(
                                color = colors.surface,
                                shape = RoundedCornerShape(tokens.radiusSmall),
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = summary,
                                    fontFamily = uiFont,
                                    fontSize = 12.sp,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Text(
                            text = "Corrigir idioma desta sessão:",
                            fontFamily = uiFont,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )

                        val sessionLanguageOptions = remember {
                            com.example.core.language.LanguageCatalog.allStudyLanguages.map { entry ->
                                com.example.ui.components.LexiLanguageOption(
                                    code = entry.bcp47Code,
                                    flagEmoji = entry.flagEmoji,
                                    title = entry.displayNamePt,
                                    subtitle = entry.bcp47Code,
                                    testTag = "chat_lang_override_${entry.isoCode}"
                                )
                            }
                        }
                        com.example.ui.components.LexiLanguageDrawerSelector(
                            theme = theme,
                            options = sessionLanguageOptions,
                            selectedCode = activeSessionTargetLanguage,
                            onSelect = { opt ->
                                onOverrideSessionLanguage(opt.code)
                                showDocLanguageModal = false
                            },
                            placeholderText = "Selecionar idioma desta sessão",
                            toggleTestTag = "chat_lang_override_drawer_toggle",
                            listTestTag = "chat_lang_override_drawer_list"
                        )

                        if (effectiveAttachedDocs.isNotEmpty()) {
                            androidx.compose.material3.HorizontalDivider(color = colors.border)
                            LexiActionButton(
                                text = androidx.compose.ui.res.stringResource(
                                    if (excludeDocumentFromNextTurn) {
                                        com.example.R.string.chat_resume_doc_turn
                                    } else {
                                        com.example.R.string.chat_pause_doc_turn
                                    }
                                ),
                                onClick = {
                                    onToggleExcludeDocumentFromNextTurn()
                                    showDocLanguageModal = false
                                },
                                outlined = !excludeDocumentFromNextTurn,
                                containerColor = if (excludeDocumentFromNextTurn) colors.warningSoft else colors.surface,
                                contentColor = if (excludeDocumentFromNextTurn) colors.warning else colors.accent,
                                theme = theme,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("chat_toggle_exclude_doc_btn")
                            )
                        }

                        androidx.compose.material3.HorizontalDivider(color = colors.border)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_attached_docs_section"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Conteúdos neste chat (${effectiveAttachedDocs.size})",
                                fontFamily = uiFont,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                            if (effectiveAttachedDocs.isEmpty()) {
                                Text(
                                    text = "Nenhum documento ou texto anexado a este chat ainda.",
                                    fontFamily = uiFont,
                                    fontSize = 11.5.sp,
                                    color = colors.textSecondary
                                )
                            } else {
                                effectiveAttachedDocs.forEach { doc ->
                                    Surface(
                                        color = colors.surface,
                                        shape = RoundedCornerShape(tokens.radiusSmall),
                                        border = BorderStroke(1.dp, colors.border),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Description,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = doc.nome,
                                                    fontFamily = uiFont,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${doc.tipoOrigem} • ${doc.idiomaDetectado}",
                                                    fontFamily = uiFont,
                                                    fontSize = 11.sp,
                                                    color = colors.textSecondary,
                                                    maxLines = 1
                                                )
                                            }
                                            IconButton(
                                                onClick = { onDetachDocument(doc.id) },
                                                modifier = Modifier
                                                    .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                                                    .bounceClick()
                                                    .testTag("chat_detach_doc_${doc.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = "Desvincular ${doc.nome}",
                                                    tint = colors.textSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            LexiActionButton(
                                text = "Adicionar conteúdo a este chat",
                                icon = Icons.Filled.Add,
                                onClick = {
                                    showDocLanguageModal = false
                                    onOpenAddContent()
                                },
                                outlined = true,
                                contentColor = colors.accent,
                                theme = theme,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("chat_session_add_content_btn")
                            )
                        }

                        androidx.compose.material3.HorizontalDivider(color = colors.border)
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.example.R.string.chat_mode_title),
                            fontFamily = uiFont,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ChatConversationMode.entries.forEach { mode ->
                                val selected = studyPrefs.conversationMode == mode
                                Surface(
                                    color = if (selected) colors.accentSoft else colors.surface,
                                    shape = RoundedCornerShape(tokens.radiusPill),
                                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
                                    modifier = Modifier
                                        .heightIn(min = tokens.touchTargetMin)
                                        .bouncingClickable {
                                            val scenarioId = if (mode == ChatConversationMode.ROLEPLAY && studyPrefs.roleplayScenarioId.isBlank()) {
                                                RoleplayScenarioCatalog.scenarios.first().id
                                            } else {
                                                studyPrefs.roleplayScenarioId
                                            }
                                            onSelectConversationMode(mode, scenarioId)
                                        }
                                        .testTag("chat_mode_${mode.name.lowercase()}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = mode.labelPt,
                                            fontFamily = uiFont,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) colors.accent else colors.textPrimary
                                        )
                                    }
                                }
                            }
                        }

                        if (studyPrefs.conversationMode == ChatConversationMode.ROLEPLAY) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                RoleplayScenarioCatalog.scenarios.forEach { scenario ->
                                    val selected = studyPrefs.roleplayScenarioId == scenario.id
                                    Surface(
                                        color = if (selected) colors.accent else colors.card,
                                        shape = RoundedCornerShape(tokens.radiusSmall),
                                        border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
                                        modifier = Modifier
                                            .heightIn(min = tokens.touchTargetMin)
                                            .bouncingClickable {
                                                onSelectConversationMode(ChatConversationMode.ROLEPLAY, scenario.id)
                                                showDocLanguageModal = false
                                            }
                                            .testTag("chat_roleplay_${scenario.id}")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = androidx.compose.ui.res.stringResource(scenario.titleRes),
                                                fontFamily = uiFont,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (selected) onAccentTextColor else colors.textPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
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

@Composable
private fun ChatInputBar(
    activeConversaId: String = "",
    initialDraftText: String = "",
    onDraftChanged: (String) -> Unit = {},
    isSrsCardVisible: Boolean,
    preloadedSuggestedWord: String?,
    lastAiSuggested: List<String>,
    dailySlots: List<LemmaItem>,
    leadingTargets: (@Composable () -> Unit)? = null,
    leadingTargetLemmas: Set<String> = emptySet(),
    activeDocument: Documento?,
    attachedDocuments: List<Documento> = emptyList(),
    isImeVisible: Boolean = false,
    onDetachDocument: (String) -> Unit = {},
    excludeDocumentFromNextTurn: Boolean = false,
    isListening: Boolean,
    isHandsFree: Boolean,
    isGenerating: Boolean,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    uiFont: FontFamily,
    monoFont: FontFamily,
    onAccentTextColor: Color,
    onOpenDocLanguageModal: () -> Unit,
    onOpenAddContent: () -> Unit = {},
    onToggleExcludeDocumentFromNextTurn: () -> Unit = {},
    onConsumePreloadedWord: () -> Unit,
    onToggleListening: () -> Unit,
    onToggleHandsFree: () -> Unit,
    onStopGeneration: () -> Unit = {},
    onSendMessage: (String) -> Unit,
    llmConfig: LLMConfig? = null,
    availableGeminiModels: List<String> = emptyList(),
    onSelectProvider: (LLMProvider) -> Unit = {},
    onSelectGeminiModel: (String) -> Unit = {},
    onOpenAiSettings: () -> Unit = {},
    isTargetLanguageConfigured: Boolean = true,
    replyHintTextToInsert: String? = null,
    onConsumeReplyHintInsert: () -> Unit = {},
    showReplyHintButton: Boolean = false,
    isReplyHintsOpen: Boolean = false,
    isLoadingReplyHints: Boolean = false,
    onToggleReplyHints: () -> Unit = {}
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val view = LocalView.current
    val hapticsEnabled = LocalLexiHapticsEnabled.current
    val reducedMotion = LocalReducedMotion.current
    var textInput by rememberSaveable(activeConversaId) { mutableStateOf(initialDraftText) }
    LaunchedEffect(replyHintTextToInsert) {
        if (!replyHintTextToInsert.isNullOrBlank()) {
            textInput = replyHintTextToInsert
            onDraftChanged(replyHintTextToInsert)
            onConsumeReplyHintInsert()
        }
    }
    var isInputFocused by remember { mutableStateOf(false) }
    var currentPinnedWord by remember(preloadedSuggestedWord) { mutableStateOf(preloadedSuggestedWord) }

    // Linha de suggested_vocabulary (máx 4 chips >= 48dp, exclusão mútua com card SRS)
    val typedWordsCount = remember(textInput) {
        textInput.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }
    val hasPinned = !currentPinnedWord.isNullOrBlank()
    val isPinnedTyped = hasPinned && textInput.contains(currentPinnedWord.orEmpty(), ignoreCase = true)

    val suggestedVocabChips = remember(currentPinnedWord, lastAiSuggested, dailySlots) {
        buildList {
            if (!currentPinnedWord.isNullOrBlank()) add(currentPinnedWord!!)
            addAll(lastAiSuggested)
            addAll(dailySlots.map { it.lemma })
        }.distinct().take(4)
    }

    val shouldShowSuggestions = !isSrsCardVisible && suggestedVocabChips.isNotEmpty() && (
        (hasPinned && !isPinnedTyped) || (typedWordsCount <= 2)
    )

    AnimatedVisibility(
        visible = shouldShowSuggestions || leadingTargets != null,
        enter = expandVertically(
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f)
        ) + fadeIn(),
        exit = shrinkVertically(
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 480f)
        ) + fadeOut()
    ) {
        val suggestedScrollState = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 8.dp)
                .horizontalEdgeFade(
                    showStart = suggestedScrollState.canScrollBackward,
                    showEnd = suggestedScrollState.canScrollForward
                )
                .horizontalScroll(suggestedScrollState)
                .testTag("suggested_vocabulary_row"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leadingTargets?.invoke()
            if (shouldShowSuggestions) suggestedVocabChips.filterNot { it.lowercase() in leadingTargetLemmas }.forEach { word ->
                val isPreloaded = word.equals(currentPinnedWord, ignoreCase = true)
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isPreloaded) colors.accent else colors.card)
                        .border(
                            width = 1.dp,
                            color = if (isPreloaded) colors.accent else colors.border.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(999.dp)
                        )
                        .bouncingClickable {
                            val updated = if (textInput.isBlank()) word else "${textInput.trimEnd()} $word "
                            textInput = updated
                            onDraftChanged(updated)
                            if (isPreloaded) {
                                currentPinnedWord = null
                                onConsumePreloadedWord()
                            }
                        }
                        .padding(
                            start = 14.dp,
                            end = if (isPreloaded) 6.dp else 14.dp,
                            top = 4.dp,
                            bottom = 4.dp
                        )
                        .testTag("suggested_vocab_chip_$word"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isPreloaded) "🎯 $word" else "+ $word",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isPreloaded) onAccentTextColor else colors.textPrimary,
                        fontFamily = uiFont
                    )
                    if (isPreloaded) {
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = {
                                currentPinnedWord = null
                                onConsumePreloadedWord()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("dismiss_pinned_chip_$word")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dispensar palavra sugerida",
                                tint = onAccentTextColor.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    val effectiveDocsInBar = remember(attachedDocuments, activeDocument) {
        if (attachedDocuments.isNotEmpty()) attachedDocuments else listOfNotNull(activeDocument)
    }

    if (effectiveDocsInBar.isNotEmpty() && !isImeVisible) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp)
                .testTag("chat_attached_docs_strip"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(
                items = effectiveDocsInBar,
                key = { it.id }
            ) { doc ->
                Surface(
                    color = colors.surface,
                    shape = RoundedCornerShape(tokens.radiusPill),
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.4f)),
                    modifier = Modifier.heightIn(min = tokens.touchTargetMin)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .heightIn(min = tokens.touchTargetMin)
                                .bouncingClickable { onOpenDocLanguageModal() },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Description,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = doc.nome,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.textPrimary,
                                fontFamily = uiFont,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 150.dp)
                            )
                        }
                        IconButton(
                            onClick = { onDetachDocument(doc.id) },
                            modifier = Modifier
                                .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                                .bounceClick()
                                .testTag("chat_strip_detach_${doc.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remover ${doc.nome}",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (effectiveDocsInBar.isNotEmpty() && excludeDocumentFromNextTurn) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = colors.warningSoft,
                shape = RoundedCornerShape(tokens.radiusLarge),
                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.65f)),
                modifier = Modifier.testTag("chat_context_excluded_chip")
            ) {
                Text(
                    text = "⏸ Documento pausado apenas neste turno",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.warning,
                    fontFamily = uiFont,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }

    // Barra inferior ancorada isolada com Morphing Microfone -> Enviar, Barra Elástica (1..5 linhas) & Waveform GPU-Only (E40 + E41)
    val maxChatChars = 600
    val canSend = textInput.isNotBlank() && textInput.length <= maxChatChars && !isGenerating && isTargetLanguageConfigured
    val emptyLangPrompt = androidx.compose.ui.res.stringResource(com.example.R.string.study_lang_empty_title)
    val placeholders = remember(currentLanguage, isTargetLanguageConfigured, emptyLangPrompt) {
        if (!isTargetLanguageConfigured) {
            listOf(emptyLangPrompt)
        } else {
            listOf(
                I18n.t("type_message", currentLanguage),
                "Peça um exemplo com uma palavra...",
                "Conte sobre o texto que está lendo..."
            )
        }
    }
    var placeholderIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(textInput.isEmpty(), isInputFocused, currentLanguage) {
        if (textInput.isEmpty() && !isInputFocused) {
            while (true) {
                delay(4000L)
                placeholderIndex = (placeholderIndex + 1) % placeholders.size
            }
        } else {
            placeholderIndex = 0
        }
    }
    val inputFocusBorderColor by animateColorAsState(
        targetValue = if (isInputFocused) colors.accent else colors.border,
        animationSpec = tween(180),
        label = "chatInputFocusBorder"
    )

    val outerCorner = tokens.radiusModal + 4.dp
    val innerCorner = tokens.radiusModal

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.background,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            AnimatedVisibility(
                visible = !isListening && textInput.length >= (maxChatChars * 0.75f).toInt(),
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(140))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp, end = 6.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = "${textInput.length}/$maxChatChars",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = uiFont,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        color = if (textInput.length >= (maxChatChars * 0.9f).toInt()) colors.warning else colors.textSecondary,
                        modifier = Modifier.testTag("conversa_late_char_counter")
                    )
                }
            }

            // Contorno duplo editorial estilo Antigravity IDE (E48) sobre colors.background
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(outerCorner))
                    .background(colors.background)
                    .border(
                        width = 1.dp,
                        color = if (isInputFocused) {
                            colors.accent.copy(alpha = 0.45f)
                        } else {
                            colors.border.copy(alpha = 0.85f)
                        },
                        shape = RoundedCornerShape(outerCorner)
                    )
                    .padding(4.dp)
                    .testTag("chat_composer_container")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(innerCorner))
                        .background(colors.card)
                        .border(
                            width = 1.dp,
                            color = inputFocusBorderColor,
                            shape = RoundedCornerShape(innerCorner)
                        )
                ) {
                    AnimatedContent(
                        targetState = isListening,
                        transitionSpec = {
                            fadeIn(tween(180)).togetherWith(fadeOut(tween(140)))
                        },
                        label = "chatInputWaveformMorph"
                    ) { listeningActive ->
                        if (listeningActive) {
                            var elapsedSeconds by remember { mutableIntStateOf(0) }
                            LaunchedEffect(Unit) {
                                while (true) {
                                    delay(1000L)
                                    elapsedSeconds += 1
                                }
                            }
                            val waveTransition = if (reducedMotion) null else rememberInfiniteTransition(label = "chatWaveform")
                            val mins = elapsedSeconds / 60
                            val secs = elapsedSeconds % 60
                            val timerLabel = String.format(java.util.Locale.US, "%02d:%02d", mins, secs)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("chat_waveform_recorder"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(tokens.radiusPill))
                                        .background(colors.surface)
                                        .border(1.dp, colors.warning.copy(alpha = 0.7f), RoundedCornerShape(tokens.radiusPill))
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        listOf(0, 140, 280, 90, 210).forEachIndexed { barIdx, delayOffset ->
                                            val staticScales = listOf(0.5f, 0.85f, 0.65f, 0.9f, 0.55f)
                                            val animatedScale = if (reducedMotion || waveTransition == null) {
                                                staticScales[barIdx % staticScales.size]
                                            } else {
                                                val barScaleState = waveTransition.animateFloat(
                                                    initialValue = 0.35f,
                                                    targetValue = 1.0f,
                                                    animationSpec = infiniteRepeatable(
                                                        animation = tween(durationMillis = 480 + delayOffset),
                                                        repeatMode = RepeatMode.Reverse
                                                    ),
                                                    label = "waveBar_$barIdx"
                                                )
                                                barScaleState.value
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .width(4.dp)
                                                    .height(20.dp)
                                                    .graphicsLayer {
                                                        scaleY = animatedScale.coerceIn(0.3f, 1.0f)
                                                    }
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(colors.warning)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = I18n.t("listening", currentLanguage),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = colors.textPrimary,
                                            fontFamily = uiFont
                                        )
                                    }
                                    Text(
                                        text = timerLabel,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.warning,
                                        fontFamily = monoFont
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(colors.warning)
                                        .bouncingClickable { onToggleListening() }
                                        .testTag("push_to_talk_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MicOff,
                                        contentDescription = I18n.t("listening", currentLanguage),
                                        modifier = Modifier.size(20.dp),
                                        tint = onAccentTextColor
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .gentlePulse(active = isHandsFree)
                                        .clip(CircleShape)
                                        .background(if (isHandsFree) colors.success else colors.accent)
                                        .bouncingClickable { onToggleHandsFree() }
                                        .testTag("hands_free_toggle_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.GraphicEq,
                                        contentDescription = I18n.t("hands_free", currentLanguage),
                                        modifier = Modifier.size(20.dp),
                                        tint = onAccentTextColor
                                    )
                                }
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                // Andar 1 (Topo): Campo limpo 100% da largura sem caixa interna
                                BasicTextField(
                                    value = textInput,
                                    onValueChange = { next ->
                                        textInput = next
                                        onDraftChanged(next)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp, max = 148.dp)
                                        .animateContentSize(animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f))
                                        .onFocusChanged { isInputFocused = it.isFocused }
                                        .lexiClarityMask()
                                        .testTag("conversa_text_input"),
                                    textStyle = TextStyle(
                                        fontSize = 14.5.sp,
                                        lineHeight = 21.sp,
                                        color = colors.textPrimary,
                                        fontFamily = uiFont
                                    ),
                                    cursorBrush = SolidColor(colors.accent),
                                    singleLine = false,
                                    maxLines = 5,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Sentences,
                                        imeAction = ImeAction.Default
                                    ),
                                    decorationBox = { innerTextField ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 8.dp),
                                            contentAlignment = Alignment.TopStart
                                        ) {
                                            if (textInput.isEmpty()) {
                                                AnimatedContent(
                                                    targetState = placeholders[placeholderIndex],
                                                    transitionSpec = {
                                                        (fadeIn(tween(220)) + slideInVertically { it / 2 })
                                                            .togetherWith(fadeOut(tween(160)) + slideOutVertically { -it / 2 })
                                                    },
                                                    label = "livingPlaceholder"
                                                ) { hint ->
                                                    Text(
                                                        text = hint,
                                                        fontSize = 13.5.sp,
                                                        lineHeight = 19.sp,
                                                        color = colors.textSecondary,
                                                        fontFamily = uiFont,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            innerTextField()
                                        }
                                    }
                                )

                                // Andar 2 (Base): + e Seletor de IA à esquerda; Voz/Envio/Parar à direita
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 4.dp, end = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .bouncingClickable { onOpenAddContent() }
                                                .testTag("chat_attach_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.accentSoft)
                                                    .border(
                                                        width = 1.dp,
                                                        color = colors.accent.copy(alpha = 0.45f),
                                                        shape = CircleShape
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Add,
                                                    contentDescription = I18n.t("chat_attach_content", currentLanguage),
                                                    modifier = Modifier.size(20.dp),
                                                    tint = colors.accent
                                                )
                                            }
                                            if (effectiveDocsInBar.isNotEmpty()) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(top = 3.dp, end = 3.dp)
                                                        .size(16.dp)
                                                        .clip(CircleShape)
                                                        .background(colors.accent)
                                                        .testTag("chat_attach_count_badge"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = effectiveDocsInBar.size.toString(),
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = onAccentTextColor,
                                                        fontFamily = monoFont
                                                    )
                                                }
                                            }
                                        }

                                        if (showReplyHintButton) {
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isReplyHintsOpen) colors.accentSoft else Color.Transparent)
                                                    .bouncingClickable(enabled = !isLoadingReplyHints) {
                                                        onToggleReplyHints()
                                                    }
                                                    .testTag("chat_reply_hint_btn"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.TipsAndUpdates,
                                                    contentDescription = androidx.compose.ui.res.stringResource(com.example.R.string.chat_reply_hint_btn),
                                                    modifier = Modifier.size(20.dp),
                                                    tint = if (isReplyHintsOpen) colors.accent else colors.textSecondary
                                                )
                                            }
                                        }

                                        if (llmConfig != null) {
                                            LexiProviderSelector(
                                                llmConfig = llmConfig,
                                                availableGeminiModels = availableGeminiModels,
                                                isGenerating = isGenerating,
                                                theme = theme,
                                                currentLanguage = currentLanguage,
                                                onSelectProvider = onSelectProvider,
                                                onSelectGeminiModel = onSelectGeminiModel,
                                                onOpenAiSettings = onOpenAiSettings,
                                                composerMode = true
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (isGenerating) {
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.warning)
                                                    .bouncingClickable {
                                                        LexiHaptics.perform(view, HapticStyle.MEDIUM, hapticsEnabled)
                                                        onStopGeneration()
                                                    }
                                                    .testTag("chat_stop_generation_button"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Stop,
                                                    contentDescription = "Parar geração",
                                                    modifier = Modifier.size(20.dp),
                                                    tint = onAccentTextColor
                                                )
                                            }
                                        }

                                        AnimatedContent(
                                            targetState = textInput.isNotBlank(),
                                            transitionSpec = {
                                                (fadeIn(tween(150)) + scaleIn(initialScale = 0.78f))
                                                    .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.78f))
                                            },
                                            label = "micToSendMorph"
                                        ) { hasText ->
                                            if (hasText) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .alpha(if (canSend) 1f else 0.45f)
                                                        .clip(CircleShape)
                                                        .background(colors.accent)
                                                        .bouncingClickable(enabled = canSend) {
                                                            if (!canSend) return@bouncingClickable
                                                            val trimmed = textInput.trim()
                                                            if (trimmed.isNotEmpty()) {
                                                                LexiHaptics.perform(view, HapticStyle.LIGHT, hapticsEnabled)
                                                                onSendMessage(trimmed)
                                                                textInput = ""
                                                                onDraftChanged("")
                                                                if (currentPinnedWord != null) {
                                                                    currentPinnedWord = null
                                                                    onConsumePreloadedWord()
                                                                }
                                                            }
                                                        }
                                                        .testTag("conversa_send_button"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.ArrowUpward,
                                                        contentDescription = "Enviar",
                                                        modifier = Modifier.size(20.dp),
                                                        tint = onAccentTextColor
                                                    )
                                                }
                                            } else {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(48.dp)
                                                            .alpha(if (isTargetLanguageConfigured) 1f else 0.45f)
                                                            .clip(CircleShape)
                                                            .bouncingClickable(enabled = isTargetLanguageConfigured) {
                                                                if (!isTargetLanguageConfigured) return@bouncingClickable
                                                                LexiHaptics.perform(view, HapticStyle.SELECTION, hapticsEnabled)
                                                                onToggleListening()
                                                            }
                                                            .testTag("push_to_talk_button"),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Mic,
                                                            contentDescription = I18n.t("tap_to_speak", currentLanguage),
                                                            modifier = Modifier.size(20.dp),
                                                            tint = colors.textSecondary
                                                        )
                                                    }

                                                    if (!isGenerating) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(48.dp)
                                                                .alpha(if (isTargetLanguageConfigured) 1f else 0.45f)
                                                                .gentlePulse(active = isHandsFree && isTargetLanguageConfigured)
                                                                .clip(CircleShape)
                                                                .background(if (isHandsFree) colors.success else colors.accent)
                                                                .bouncingClickable(enabled = isTargetLanguageConfigured) {
                                                                    if (!isTargetLanguageConfigured) return@bouncingClickable
                                                                    onToggleHandsFree()
                                                                }
                                                                .testTag("hands_free_toggle_button"),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Filled.GraphicEq,
                                                                contentDescription = I18n.t("hands_free", currentLanguage),
                                                                modifier = Modifier.size(20.dp),
                                                                tint = onAccentTextColor
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiMessageBubble(
    msg: ChatMessage,
    shouldBlur: Boolean,
    isTranslationVisible: Boolean,
    paragraphOverrides: Map<Pair<String, Int>, Boolean> = emptyMap(),
    onToggleParagraphTranslation: (Int) -> Unit = {},
    activeTab: TutorTab?,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    avatarBrush: Brush,
    readingFont: FontFamily,
    uiFont: FontFamily,
    onReveal: () -> Unit,
    onToggleTranslation: () -> Unit,
    onSelectTab: (TutorTab) -> Unit,
    onSpeakText: (String) -> Unit,
    onWordClick: (String, BonusWord?, Offset?) -> Unit,
    onBonusWordClick: (BonusWord) -> Unit,
    onAnalyzeOnDemand: () -> Unit = {},
    onPrefetchAudio: (String) -> Unit = {},
    isLastAiMessage: Boolean = false,
    isGenerating: Boolean = false,
    onRegenerate: () -> Unit = {},
    onToggleFavorite: () -> Unit = {},
    onStartShadowing: () -> Unit = {}
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val shape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = 4.dp,
        bottomEnd = 20.dp
    )
    Column(
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .clip(shape)
            .background(colors.card)
            .border(width = 1.dp, color = colors.border.copy(alpha = 0.65f), shape = shape)
            .then(
                if (shouldBlur) {
                    Modifier.clickable { onReveal() }
                } else {
                    Modifier
                }
            )
            .padding(14.dp)
            .testTag("ai_bubble_${msg.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f, fill = false),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(avatarBrush),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "T",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.card
                    )
                }
                Text(
                    text = I18n.t("tutor_title", currentLanguage),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    fontFamily = uiFont,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // C14: Cabeçalho enxuto com apenas 🔊 e menu ⋯ (copiar, regenerar, mostrar/ocultar tradução)
            val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
            var showAiOverflow by remember { mutableStateOf(false) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                IconButton(
                    onClick = { onSpeakText(msg.text) },
                    modifier = Modifier
                        .size(tokens.touchTargetMin)
                        .intentPrefetch(msg.text) { onPrefetchAudio(msg.text) }
                        .testTag("ai_speak_button_${msg.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = I18n.t("listen_pronunciation", currentLanguage),
                        modifier = Modifier.size(20.dp),
                        tint = colors.textSecondary
                    )
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(tokens.touchTargetMin)
                        .testTag("msg_favorite_btn_${msg.id}")
                ) {
                    Icon(
                        imageVector = if (msg.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = androidx.compose.ui.res.stringResource(
                            if (msg.isFavorite) com.example.R.string.msg_favorite_remove else com.example.R.string.msg_favorite_add
                        ),
                        modifier = Modifier.size(18.dp),
                        tint = if (msg.isFavorite) colors.accent else colors.textSecondary
                    )
                }
                Box {
                    IconButton(
                        onClick = { showAiOverflow = true },
                        modifier = Modifier
                            .size(tokens.touchTargetMin)
                            .testTag("ai_overflow_menu_${msg.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = androidx.compose.ui.res.stringResource(com.example.R.string.chat_overflow_menu_desc),
                            modifier = Modifier.size(20.dp),
                            tint = colors.textSecondary
                        )
                    }
                    DropdownMenu(
                        expanded = showAiOverflow,
                        onDismissRequest = { showAiOverflow = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Copiar resposta") },
                            onClick = {
                                clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(msg.text))
                                showAiOverflow = false
                            },
                            modifier = Modifier
                                .heightIn(min = tokens.touchTargetMin)
                                .testTag("ai_copy_button_${msg.id}")
                        )
                        DropdownMenuItem(
                            text = { Text(androidx.compose.ui.res.stringResource(com.example.R.string.shadowing_repeat_phrase)) },
                            onClick = {
                                showAiOverflow = false
                                onStartShadowing()
                            },
                            modifier = Modifier
                                .heightIn(min = tokens.touchTargetMin)
                                .testTag("ai_shadowing_btn_${msg.id}")
                        )
                        if (isLastAiMessage && !isGenerating) {
                            DropdownMenuItem(
                                text = { Text("Regenerar resposta") },
                                onClick = {
                                    showAiOverflow = false
                                    onRegenerate()
                                },
                                modifier = Modifier
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("ai_regenerate_button_${msg.id}")
                            )
                        }
                        if (!msg.replyTranslation.isNullOrBlank()) {
                            DropdownMenuItem(
                                text = { Text(if (isTranslationVisible) "Ocultar tradução" else "Mostrar tradução") },
                                onClick = {
                                    showAiOverflow = false
                                    onToggleTranslation()
                                },
                                modifier = Modifier
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("ai_toggle_translation_${msg.id}")
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (msg.analysisStatus == "PARTIAL_INTERRUPTED") {
            Row(
                modifier = Modifier
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(tokens.radiusSmall))
                    .background(colors.warningSoft)
                    .border(0.75.dp, colors.warning.copy(alpha = 0.45f), RoundedCornerShape(tokens.radiusSmall))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("ai_partial_interrupted_badge_${msg.id}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Resposta parcial interrompida",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.warning,
                    fontFamily = uiFont
                )
            }
        }

        if (shouldBlur) {
            DisableSelection {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("blurred_message_container_${msg.id}")
                        .clearAndSetSemantics {
                            contentDescription = I18n.t("hidden_text_a11y", currentLanguage)
                        }
                ) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Box(modifier = Modifier.blur(7.dp)) {
                            AiMessageTextContent(
                                message = msg,
                                readingFont = readingFont,
                                uiFont = uiFont,
                                theme = theme,
                                isTranslationVisible = false,
                                includeWordLinks = false,
                                onWordClick = { _, _, _ -> }
                            )
                        }
                    } else {
                        Text(
                            text = I18n.t("hidden_text_mask", currentLanguage),
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            color = colors.textSecondary,
                            fontFamily = uiFont,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("message_content_pager_${msg.id}")
                        )
                    }
                }
            }
        } else {
            SelectionContainer {
                AiMessageTextContent(
                    message = msg,
                    readingFont = readingFont,
                    uiFont = uiFont,
                    theme = theme,
                    isTranslationVisible = isTranslationVisible,
                    paragraphOverrides = paragraphOverrides,
                    onToggleParagraphTranslation = onToggleParagraphTranslation,
                    includeWordLinks = true,
                    onWordClick = onWordClick,
                    onSpeakText = onSpeakText,
                    onPrefetchAudio = onPrefetchAudio
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (msg.analysisStatus == "SKIPPED" || msg.analysisStatus == "FAILED") {
            val isFailed = msg.analysisStatus == "FAILED"
            if (isFailed) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                        .clip(RoundedCornerShape(tokens.radiusSmall))
                        .background(colors.warningSoft)
                        .border(0.75.dp, colors.warning.copy(alpha = 0.45f), RoundedCornerShape(tokens.radiusSmall))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("chat_analysis_failed_notice_${msg.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Análise pedagógica falhou — toque para tentar novamente.",
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        fontWeight = FontWeight.Medium,
                        color = colors.warning,
                        fontFamily = uiFont
                    )
                }
            }
            TextButton(
                onClick = onAnalyzeOnDemand,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("chat_analyze_on_demand_${msg.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isFailed) {
                        I18n.t("retry_analysis", currentLanguage)
                    } else {
                        I18n.t("analyze_turn", currentLanguage)
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent,
                    fontFamily = uiFont
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        // Barra discreta de revelação progressiva (Dica & Glossário; tradução agora é espelho nativo no balão)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TutorDisclosurePill(
                label = I18n.t("tab_tip", currentLanguage),
                icon = Icons.Filled.TipsAndUpdates,
                isSelected = activeTab == TutorTab.TIP,
                theme = theme,
                testTag = "tutor_tab_tip_${msg.id}",
                onClick = { onSelectTab(TutorTab.TIP) }
            )
            TutorDisclosurePill(
                label = if (msg.bonusWords.isNotEmpty()) {
                    "${I18n.t("tab_glossary", currentLanguage)} (${msg.bonusWords.size})"
                } else {
                    I18n.t("tab_glossary", currentLanguage)
                },
                icon = Icons.AutoMirrored.Filled.MenuBook,
                isSelected = activeTab == TutorTab.GLOSSARY,
                theme = theme,
                testTag = "tutor_tab_glossary_${msg.id}",
                onClick = { onSelectTab(TutorTab.GLOSSARY) }
            )
        }

        // Painel único expandido suavemente sem rebote para evitar jitter no scroll
        AnimatedVisibility(
            visible = activeTab != null,
            enter = expandVertically(
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f)
            ) + fadeIn(),
            exit = shrinkVertically(
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 480f)
            ) + fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                when (activeTab) {
                    TutorTab.TIP -> {
                        val tipText = msg.mainTip?.takeIf { it.isNotBlank() }
                            ?: I18n.t("no_grammar_tip_turn", currentLanguage)
                        Text(
                            text = tipText,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = colors.textSecondary,
                            fontFamily = uiFont,
                            modifier = Modifier.testTag("tutor_panel_tip_${msg.id}")
                        )
                    }
                    TutorTab.GLOSSARY -> {
                        Column(modifier = Modifier.testTag("tutor_panel_glossary_${msg.id}")) {
                            if (msg.bonusWords.isEmpty()) {
                                Text(
                                    text = I18n.t("all_words_active_vocab", currentLanguage),
                                    fontSize = 13.sp,
                                    color = colors.textSecondary,
                                    fontFamily = uiFont
                                )
                            } else {
                                BonusWordFlowRow(
                                    bonusWords = msg.bonusWords,
                                    uiFont = uiFont,
                                    theme = theme,
                                    onBonusWordClick = onBonusWordClick
                                )
                            }
                        }
                    }
                    null -> {}
                }
            }
        }
    }
}

@Composable
private fun StreamingReplySlot(
    streamingReplyFlow: StateFlow<String?>?,
    fallbackStreamingReply: String?,
    auditoryFocusEnabled: Boolean,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    avatarBrush: Brush,
    readingFont: FontFamily,
    uiFont: FontFamily
) {
    val effectiveFlow = remember(streamingReplyFlow) {
        streamingReplyFlow ?: MutableStateFlow<String?>(null)
    }
    val flowReply by effectiveFlow.collectAsStateWithLifecycle()
    val activeStreamingReply = flowReply ?: fallbackStreamingReply
    val colors = theme.colors

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        // RF-37 / RNF-16: Se Foco Auditivo estiver ativo, mostra apenas o shimmer para não vazar texto em claro
        if (!auditoryFocusEnabled && !activeStreamingReply.isNullOrBlank()) {
            StreamingTutorBubble(
                text = activeStreamingReply,
                theme = theme,
                currentLanguage = currentLanguage,
                avatarBrush = avatarBrush,
                readingFont = readingFont,
                uiFont = uiFont
            )
        } else {
            Column(modifier = Modifier.fillMaxWidth(0.92f)) {
                LexiBreathingStatusRow(
                    label = "Pensando na resposta...",
                    theme = theme,
                    modifier = Modifier
                        .padding(bottom = 6.dp)
                        .testTag("chat_breathing_status")
                )
                ConversaShimmerResultCard(colors = colors)
            }
        }
    }
}

@Composable
private fun StreamingTutorBubble(
    text: String,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    avatarBrush: Brush,
    readingFont: FontFamily,
    uiFont: FontFamily
) {
    val colors = theme.colors
    val shape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = 4.dp,
        bottomEnd = 20.dp
    )
    Column(
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .clip(shape)
            .background(colors.card)
            .border(width = 1.dp, color = colors.border.copy(alpha = 0.65f), shape = shape)
            .padding(14.dp)
            .testTag("streaming_tutor_bubble")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(avatarBrush),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "T",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.card
                )
            }
            Text(
                text = I18n.t("tutor_title", currentLanguage),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                fontFamily = uiFont
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = text,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            color = colors.textPrimary,
            fontFamily = readingFont
        )
    }
}

@Composable
private fun UserMessageBubble(
    msg: ChatMessage,
    isCorrectionOpen: Boolean,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    userBubbleBrush: Brush,
    onAccentTextColor: Color,
    readingFont: FontFamily,
    uiFont: FontFamily,
    onToggleCorrection: () -> Unit,
    onSpeakText: (String) -> Unit,
    onCorrectionWordClick: (String, Offset?) -> Unit = { _, _ -> },
    canEditAndResubmit: Boolean = false,
    suppressInlineCorrection: Boolean = false,
    onCreateCorrectionCard: (wrongText: String, correctedText: String) -> Unit = { _, _ -> },
    onToggleFavorite: () -> Unit = {},
    onRequestEdit: () -> Unit = {}
) {
    val colors = theme.colors
    val hasCorrection = !suppressInlineCorrection && msg.needsCorrection && msg.correctedText.isNotBlank()
    val shape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = 20.dp,
        bottomEnd = 4.dp
    )
    Column(
        modifier = Modifier
            .fillMaxWidth(0.85f)
            .clip(shape)
            .background(userBubbleBrush)
            .bouncingClickable {
                if (hasCorrection) {
                    onToggleCorrection()
                }
            }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("user_bubble_${msg.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = msg.text,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = onAccentTextColor,
                fontFamily = uiFont,
                modifier = Modifier
                    .weight(1f)
                    .wrapContentHeight()
            )
            if (canEditAndResubmit) {
                IconButton(
                    onClick = onRequestEdit,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("user_edit_resubmit_button_${msg.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Editar mensagem",
                        modifier = Modifier.size(16.dp),
                        tint = onAccentTextColor.copy(alpha = 0.9f)
                    )
                }
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("msg_favorite_btn_${msg.id}")
            ) {
                Icon(
                    imageVector = if (msg.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = androidx.compose.ui.res.stringResource(
                        if (msg.isFavorite) com.example.R.string.msg_favorite_remove else com.example.R.string.msg_favorite_add
                    ),
                    modifier = Modifier.size(16.dp),
                    tint = onAccentTextColor.copy(alpha = 0.95f)
                )
            }
            if (hasCorrection) {
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.background.copy(alpha = 0.22f))
                        .bouncingClickable { onToggleCorrection() }
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("user_correction_badge_${msg.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Sugestão de correção",
                        modifier = Modifier.size(13.dp),
                        tint = onAccentTextColor
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(onAccentTextColor)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = hasCorrection && isCorrectionOpen,
            enter = expandVertically(
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f)
            ) + fadeIn(),
            exit = shrinkVertically(
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 480f)
            ) + fadeOut()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.card.copy(alpha = 0.94f))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("user_correction_diff_${msg.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = I18n.t("suggested_natural_form", currentLanguage),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent,
                        fontFamily = uiFont
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val correctionLayoutHolder = remember(msg.correctedText) {
                        object {
                            var layout: TextLayoutResult? = null
                            var coords: LayoutCoordinates? = null
                        }
                    }
                    val correctionSpans = remember(msg.correctedText) {
                        resolveMessageWordSpans(msg.correctedText, emptyList())
                    }
                    val correctionAnnotated = remember(msg.correctedText, correctionSpans) {
                        buildAnnotatedString {
                            append(msg.correctedText)
                            correctionSpans.forEach { span ->
                                addLink(
                                    clickable = LinkAnnotation.Clickable(
                                        tag = "CORR_WORD_${span.start}",
                                        linkInteractionListener = {
                                            val box = runCatching {
                                                correctionLayoutHolder.layout?.getBoundingBox(span.start)
                                            }.getOrNull()
                                            val anchorInRoot = if (box != null && correctionLayoutHolder.coords?.isAttached == true) {
                                                correctionLayoutHolder.coords?.localToRoot(Offset(box.center.x, box.top))
                                            } else {
                                                correctionLayoutHolder.coords?.takeIf { it.isAttached }?.let { c ->
                                                    c.localToRoot(Offset(c.size.width * 0.5f, 0f))
                                                }
                                            }
                                            onCorrectionWordClick(span.word, anchorInRoot)
                                        }
                                    ),
                                    start = span.start,
                                    end = span.endExclusive
                                )
                            }
                        }
                    }
                    Text(
                        text = correctionAnnotated,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        fontFamily = readingFont,
                        onTextLayout = { correctionLayoutHolder.layout = it },
                        modifier = Modifier
                            .onGloballyPositioned { correctionLayoutHolder.coords = it }
                            .testTag("user_correction_text_${msg.id}")
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = { onCreateCorrectionCard(msg.text, msg.correctedText) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_create_correction_card_${msg.id}")
                    ) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.example.R.string.chat_create_correction_card),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                            fontFamily = uiFont
                        )
                    }
                }
                IconButton(
                    onClick = { onSpeakText(msg.correctedText) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Ouvir correção",
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AiMessageTextContent(
    message: ChatMessage,
    readingFont: FontFamily,
    uiFont: FontFamily,
    theme: ThemeConfig,
    isTranslationVisible: Boolean = true,
    paragraphOverrides: Map<Pair<String, Int>, Boolean> = emptyMap(),
    onToggleParagraphTranslation: (Int) -> Unit = {},
    includeWordLinks: Boolean = true,
    onWordClick: (String, BonusWord?, Offset?) -> Unit = { _, _, _ -> },
    onSpeakText: (String) -> Unit = {},
    onPrefetchAudio: (String) -> Unit = {}
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val blocks = remember(message.text, message.replyTranslation) {
        buildBilingualMirrorBlocks(
            originalText = message.text,
            translationText = message.replyTranslation
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .testTag("message_content_pager_${message.id}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        blocks.forEachIndexed { index, (origBlock, transBlock) ->
            val wordSpans = remember(origBlock, message.bonusWords, includeWordLinks) {
                if (includeWordLinks) resolveMessageWordSpans(origBlock, message.bonusWords) else emptyList()
            }
            val blockLayoutHolder = remember(origBlock) {
                object {
                    var layout: TextLayoutResult? = null
                    var coords: LayoutCoordinates? = null
                }
            }
            val annotatedBlock = remember(origBlock, wordSpans, includeWordLinks, colors.accent) {
                buildAnnotatedString {
                    append(origBlock)
                    if (includeWordLinks) {
                        wordSpans.forEach { span ->
                            if (span.matchedBonus != null) {
                                addStyle(
                                    style = SpanStyle(
                                        color = colors.accent,
                                        fontWeight = FontWeight.SemiBold,
                                        textDecoration = TextDecoration.Underline
                                    ),
                                    start = span.start,
                                    end = span.endExclusive
                                )
                            }
                            addLink(
                                clickable = LinkAnnotation.Clickable(
                                    tag = "WORD_${index}_${span.start}",
                                    linkInteractionListener = {
                                        val box = runCatching {
                                            blockLayoutHolder.layout?.getBoundingBox(span.start)
                                        }.getOrNull()
                                        val anchorInRoot = if (box != null && blockLayoutHolder.coords?.isAttached == true) {
                                            blockLayoutHolder.coords?.localToRoot(Offset(box.center.x, box.top))
                                        } else {
                                            blockLayoutHolder.coords?.takeIf { it.isAttached }?.let { c ->
                                                c.localToRoot(Offset(c.size.width * 0.5f, 0f))
                                            }
                                        }
                                        onWordClick(span.word, span.matchedBonus, anchorInRoot)
                                    }
                                ),
                                start = span.start,
                                end = span.endExclusive
                            )
                        }
                    }
                }
            }
            val hasTranslation = !transBlock.isNullOrBlank()
            val showBlockTranslation = hasTranslation &&
                (paragraphOverrides[message.id to index] ?: isTranslationVisible)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (includeWordLinks && hasTranslation) {
                            Modifier
                                .clickable { onToggleParagraphTranslation(index) }
                                .testTag("ai_paragraph_toggle_${message.id}_$index")
                        } else {
                            Modifier
                        }
                    )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = annotatedBlock,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        color = colors.textPrimary,
                        fontFamily = readingFont,
                        onTextLayout = { blockLayoutHolder.layout = it },
                        modifier = Modifier
                            .weight(1f)
                            .wrapContentHeight()
                            .onGloballyPositioned { blockLayoutHolder.coords = it }
                    )
                    if (includeWordLinks && origBlock.isNotBlank()) {
                        IconButton(
                            onClick = { onSpeakText(origBlock) },
                            modifier = Modifier
                                .size(tokens.touchTargetMin)
                                .intentPrefetch(origBlock) { onPrefetchAudio(origBlock) }
                                .testTag("ai_block_speak_button_${message.id}_$index")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Ouvir bloco",
                                modifier = Modifier.size(18.dp),
                                tint = colors.accent
                            )
                        }
                    }
                }
                if (transBlock != null && (paragraphOverrides[message.id to index] ?: isTranslationVisible) && transBlock.isNotBlank()) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.border.copy(alpha = 0.55f))
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = 1f }
                            .testTag("ai_translation_block_${message.id}_$index")
                    ) {
                        Text(
                            text = transBlock,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            fontStyle = FontStyle.Italic,
                            color = colors.textSecondary,
                            fontFamily = uiFont,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (index == 0) {
                                        Modifier.testTag("ai_translation_${message.id}")
                                    } else {
                                        Modifier
                                    }
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TutorDisclosurePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    theme: ThemeConfig,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = theme.colors
    val uiFont = LexiFonts.Ui
    val onAccentTextColor = if (theme.isDark) colors.background else Color.White

    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (isSelected) colors.accent else colors.surface)
            .border(
                width = 1.dp,
                color = if (isSelected) colors.accent else colors.border.copy(alpha = 0.65f),
                shape = RoundedCornerShape(999.dp)
            )
            .bouncingClickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = if (isSelected) onAccentTextColor else colors.textSecondary
        )
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) onAccentTextColor else colors.textSecondary,
            fontFamily = uiFont
        )
    }
}

@Composable
private fun SrsInlineActionButton(
    label: String,
    containerColor: Color,
    contentColor: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(containerColor)
            .bouncingClickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 10.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            fontFamily = LexiFonts.Ui
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BonusWordFlowRow(
    bonusWords: List<BonusWord>,
    uiFont: FontFamily,
    theme: ThemeConfig,
    onBonusWordClick: (BonusWord) -> Unit
) {
    val colors = theme.colors
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        bonusWords.forEach { bonus ->
            Surface(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .bouncingClickable { onBonusWordClick(bonus) }
                    .testTag("bonus_word_chip_${bonus.word}"),
                shape = RoundedCornerShape(8.dp),
                color = colors.accentSoft,
                border = BorderStroke(0.5.dp, colors.accent.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(colors.accent)
                    )
                    Text(
                        text = "${bonus.word} (i+1)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent,
                        fontFamily = uiFont
                    )
                }
            }
        }
    }
}

private val USER_WORD_TOKEN_REGEX = Regex("""[\p{L}\p{M}]+(?:['’][\p{L}\p{M}]+)*""")

/**
 * Agrupa as palavras enviadas pelo usuário na conversa por frequência decrescente
 * (ex: "ciao" -> 3 para exibição no formato "3x ciao").
 */
internal fun computeUserWordFrequencies(messages: List<ChatMessage>): List<Pair<String, Int>> {
    val counts = linkedMapOf<String, Int>()
    messages.asSequence()
        .filter { it.sender == MessageSender.USER }
        .forEach { msg ->
            USER_WORD_TOKEN_REGEX.findAll(msg.text).forEach { match ->
                val token = match.value.lowercase(java.util.Locale.ROOT).trim('\'', '’')
                if (token.isNotEmpty()) {
                    counts[token] = (counts[token] ?: 0) + 1
                }
            }
        }
    return counts.entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .map { it.key to it.value }
}
