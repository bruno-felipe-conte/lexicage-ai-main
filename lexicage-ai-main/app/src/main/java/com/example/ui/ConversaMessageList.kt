package com.example.ui

import com.example.ui.theme.onColorFor
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.example.ui.components.LexiStreamingText
import com.example.ui.components.lexiThinkingGlow
import com.example.ui.theme.LexiMotion
import com.example.ui.theme.chatBody
import com.example.ui.theme.chatMeta
import com.example.ui.theme.gentlePulse
import com.example.ui.ux.LocalReducedMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.core.study.CorrectionRigor
import com.example.core.study.StudyPreferences
import com.example.core.tts.SpokenWordHighlight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppLanguage
import com.example.data.I18n
import com.example.data.analytics.lexiClarityMask
import com.example.data.local.Documento
import com.example.flashcards.FSRS
import com.example.model.BonusWord
import com.example.model.ChatMessage
import com.example.model.ChatTurnError
import com.example.model.FSRSCard
import com.example.model.FSRSRating
import com.example.model.LemmaItem
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.ui.components.ConversaShimmerResultCard
import com.example.ui.perf.intentPrefetch
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.chipLabel
import com.example.ui.theme.bouncingClickable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.example.data.diagnostics.DiagnosticEvent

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

private val SENTENCE_SPLIT_REGEX = Regex("(?<=[.!?…])\\s+")

/**
 * Divide texto original e tradução em pares individuais por frase para expansão sob toque.
 * Preserva alinhamento por parágrafo quando possível e aplica fallback seguro se a contagem divergir.
 */
internal fun buildSentenceTranslationPairs(
    originalText: String,
    translationText: String?
): List<Pair<String, String?>> {
    val paragraphPairs = buildBilingualMirrorBlocks(originalText, translationText)
    if (paragraphPairs.isEmpty()) return emptyList()
    val result = mutableListOf<Pair<String, String?>>()
    for ((origPara, transPara) in paragraphPairs) {
        val origSentences = origPara.trim()
            .split(SENTENCE_SPLIT_REGEX)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (origSentences.isEmpty()) continue
        val transSentences = transPara?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.split(SENTENCE_SPLIT_REGEX)
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        if (transSentences.isEmpty()) {
            origSentences.forEach { result.add(it to null) }
        } else if (transSentences.size <= origSentences.size) {
            origSentences.forEachIndexed { idx, sent ->
                result.add(sent to transSentences.getOrNull(idx))
            }
        } else {
            origSentences.forEachIndexed { idx, sent ->
                val paired = if (idx < origSentences.lastIndex) {
                    transSentences[idx]
                } else {
                    transSentences.drop(idx).joinToString(" ")
                }
                result.add(sent to paired)
            }
        }
    }
    return result
}

enum class TutorTab {
    TIP,
    VOCABULARY,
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

@Composable
internal fun ChatMessageList(
    listState: LazyListState,
    messages: List<ChatMessage>,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    auditoryFocusEnabled: Boolean,
    globalShowTranslations: Boolean,
    revealedMessages: SnapshotStateMap<String, Boolean>,
    translationOverrideByMsg: SnapshotStateMap<String, Boolean>,
    translationParagraphOverrides: SnapshotStateMap<Pair<String, Int>, Boolean>,
    activeTutorTabByMsg: SnapshotStateMap<String, TutorTab?>,
    expandedUserCorrections: SnapshotStateMap<String, Boolean>,
    tutorAvatarBrush: Brush,
    userBubbleBrush: Brush,
    onAccentTextColor: Color,
    readingFont: FontFamily,
    uiFont: FontFamily,
    lastAiMessageId: String?,
    lastUserMessageId: String?,
    isGenerating: Boolean,
    streamingReplyFlow: StateFlow<String?>?,
    streamingReply: String?,
    generationPhaseFlow: StateFlow<GenerationPhase>? = null,
    isPreparingNativeModelFlow: StateFlow<Boolean>? = null,
    chatTurnError: ChatTurnError?,
    studyPrefs: StudyPreferences,
    openWordDropFromTap: (String, BonusWord?, String, Offset?) -> Unit,
    shadowingTargetTextState: MutableState<String?>,
    correctionCardCreatedToastState: MutableState<Boolean>,
    editingUserMessageState: MutableState<ChatMessage?>,
    editingDraftTextState: MutableState<String>,
    inspectedDiagnosticEventState: MutableState<DiagnosticEvent?>,
    onSpeakText: (String) -> Unit,
    onPrefetchAudio: (String) -> Unit,
    onAnalyzeMessageOnDemand: (String) -> Unit,
    onRegenerateLastResponse: () -> Unit,
    onToggleMessageFavorite: (String) -> Unit,
    onReportAiMessage: (String, String) -> Unit = { _, _ -> },
    onCreateCorrectionCard: (wrongText: String, correctedText: String) -> Unit,
    onOpenAiSettings: () -> Unit,
    onRetryLastTurn: () -> Unit,
    audioWordHighlightEnabled: Boolean = true,
    activeWordHighlight: SpokenWordHighlight? = null,
    // P10: altura do composer flutuante; a lista rola por baixo dele e reserva este espaço no fim.
    bottomContentPadding: Dp = 0.dp
) {
    val colors = theme.colors
    var shadowingTargetText by shadowingTargetTextState
    var correctionCardCreatedToast by correctionCardCreatedToastState
    var editingUserMessage by editingUserMessageState
    var editingDraftText by editingDraftTextState
    var inspectedDiagnosticEvent by inspectedDiagnosticEventState
    val reducedMotion = LocalReducedMotion.current

    // P8: a resposta em streaming e a mensagem final compartilham a mesma key no LazyColumn.
    val replySlotTracker = remember { ReplySlotKeyTracker() }
    var replyHoldExpiredTurn by remember { mutableIntStateOf(-1) }
    replySlotTracker.onComposition(isGenerating = isGenerating, messages = messages)
    val replyKeyAliases: Map<String, String> = replySlotTracker.aliasSnapshot()
    // Entre o fim do stream e a chegada da mensagem persistida, o slot continua visível com o
    // último texto (evita o "buraco" de um frame que fazia a lista saltar).
    val showHeldReply = !isGenerating &&
        chatTurnError == null &&
        replySlotTracker.isHoldingReply &&
        replyHoldExpiredTurn != replySlotTracker.turn
    val replySlotKey: String = replySlotTracker.pendingKey ?: GENERATING_SLOT_FALLBACK_KEY

    LaunchedEffect(isGenerating) {
        if (!isGenerating && replySlotTracker.isHoldingReply) {
            val heldTurn = replySlotTracker.turn
            delay(REPLY_HOLD_TIMEOUT_MS)
            if (replySlotTracker.isHoldingReply && replySlotTracker.turn == heldTurn) {
                replySlotTracker.expireHold()
                replyHoldExpiredTurn = heldTurn
            }
        }
    }

    ChatStreamAutoFollow(listState = listState, isGenerating = isGenerating)

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .lexiClarityMask(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 10.dp + bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        itemsIndexed(
            items = messages,
            key = { _, msg -> replyKeyAliases[msg.id] ?: msg.id },
            contentType = { _, msg -> msg.sender }
        ) { msgIndex, msg ->
            val isAi = msg.sender == MessageSender.AI
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (reducedMotion) {
                            Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)
                        } else {
                            Modifier.animateItem()
                        }
                    ),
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
                        onReport = { reason -> onReportAiMessage(msg.id, reason) },
                        onStartShadowing = { shadowingTargetText = msg.text },
                        audioWordHighlightEnabled = audioWordHighlightEnabled,
                        activeWordHighlight = activeWordHighlight,
                        animateActionsIn = replySlotTracker.shouldAnimateActions(msg.id)
                    )
                    SideEffect { replySlotTracker.markActionsRevealed(msg.id) }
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
                            studyPrefs.correctionRigor == CorrectionRigor.NONE ||
                            (messages.getOrNull(msgIndex + 1)?.takeIf { it.sender == MessageSender.AI }?.correctedText?.isNotBlank() == true),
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

        if (isGenerating || showHeldReply) {
            // Mesma key (e mesmo contentType) que a mensagem final da IA receberá: sem salto ao concluir.
            item(key = replySlotKey, contentType = MessageSender.AI) {
                StreamingReplySlot(
                    streamingReplyFlow = streamingReplyFlow,
                    fallbackStreamingReply = streamingReply,
                    generationPhaseFlow = generationPhaseFlow,
                    isPreparingNativeModelFlow = isPreparingNativeModelFlow,
                    auditoryFocusEnabled = auditoryFocusEnabled,
                    theme = theme,
                    currentLanguage = currentLanguage,
                    avatarBrush = tutorAvatarBrush,
                    readingFont = readingFont,
                    uiFont = uiFont,
                    isStreamActive = isGenerating,
                    heldReplyText = if (isGenerating) null else replySlotTracker.heldText,
                    onVisibleStreamText = { replySlotTracker.lastVisibleStreamText = it },
                    modifier = if (reducedMotion) {
                        Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)
                    } else {
                        Modifier.animateItem()
                    }
                )
            }
        }

        if (chatTurnError != null && !isGenerating) {
            item(key = "turn_error", contentType = "ERROR") {
                val tokens = LocalLexiTokens.current
                Surface(
                    modifier = Modifier
                        .then(
                            if (reducedMotion) {
                                Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)
                            } else {
                                Modifier.animateItem()
                            }
                        )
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
                                    style = MaterialTheme.typography.labelMedium,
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
                                        style = MaterialTheme.typography.labelMedium,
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
        }
    }
}

@Composable
internal fun BoxScope.ChatEmptyState(
    isTargetLanguageConfigured: Boolean,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    effectiveAttachedDocs: List<Documento>,
    onGoToSettings: () -> Unit,
    onOpenAddContent: () -> Unit,
    // P14: quando fornecido, o onboarding curto do chat substitui o card "escolha um idioma".
    onCompleteOnboarding: ((com.example.ui.conversa.ChatOnboardingResult) -> Unit)? = null,
    isCloudConfigured: Boolean = true,
    onOpenAiSettings: (() -> Unit)? = null
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val readingFont = LexiFonts.Reading
    val uiFont = LexiFonts.Ui
    if (!isTargetLanguageConfigured && onCompleteOnboarding != null) {
        com.example.ui.conversa.ChatOnboarding(
            theme = theme,
            onComplete = onCompleteOnboarding,
            isCloudConfigured = isCloudConfigured,
            onOpenAiSettings = onOpenAiSettings,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    } else if (!isTargetLanguageConfigured) {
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
                style = MaterialTheme.typography.titleLarge,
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
                            style = MaterialTheme.typography.chipLabel,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "PDF, TXT ou texto colado para estudar neste chat",
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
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
    onReport: (String) -> Unit = {},
    onStartShadowing: () -> Unit = {},
    audioWordHighlightEnabled: Boolean = true,
    activeWordHighlight: SpokenWordHighlight? = null,
    animateActionsIn: Boolean = false
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val reducedMotion = LocalReducedMotion.current
    val shape = TutorBubbleShape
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
        // P8: cabeçalho idêntico ao do balão em streaming (mesma altura mínima = sem salto ao concluir).
        TutorAvatarHeader(
            avatarBrush = avatarBrush,
            theme = theme,
            currentLanguage = currentLanguage,
            uiFont = uiFont,
            modifier = Modifier.fillMaxWidth()
        )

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
                    style = MaterialTheme.typography.labelSmall,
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
                            style = MaterialTheme.typography.chatBody,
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
                    audioWordHighlightEnabled = audioWordHighlightEnabled,
                    activeWordHighlight = activeWordHighlight,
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
                        style = MaterialTheme.typography.labelMedium,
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
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent,
                    fontFamily = uiFont
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        // Barra discreta de revelação progressiva: Dicas · Vocabulário · Glossário (todos oclusos por padrão)
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                label = if (msg.suggestedVocabulary.isNotEmpty()) {
                    "${chatText("tab_vocabulary", "Vocabulário")} (${msg.suggestedVocabulary.size})"
                } else {
                    chatText("tab_vocabulary", "Vocabulário")
                },
                icon = Icons.Filled.AutoStories,
                isSelected = activeTab == TutorTab.VOCABULARY,
                theme = theme,
                testTag = "tutor_tab_vocab_${msg.id}",
                onClick = { onSelectTab(TutorTab.VOCABULARY) }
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
                    .clip(MaterialTheme.shapes.small)
                    .background(colors.surface)
                    .border(1.dp, colors.border.copy(alpha = 0.6f), MaterialTheme.shapes.small)
                    .padding(12.dp)
            ) {
                when (activeTab) {
                    TutorTab.TIP -> {
                        val tipText = msg.mainTip?.takeIf { it.isNotBlank() }
                            ?: I18n.t("no_grammar_tip_turn", currentLanguage)
                        Text(
                            text = tipText,
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 20.sp,
                            color = colors.textSecondary,
                            fontFamily = uiFont,
                            modifier = Modifier.testTag("tutor_panel_tip_${msg.id}")
                        )
                    }
                    TutorTab.VOCABULARY -> {
                        Column(modifier = Modifier.testTag("tutor_panel_vocab_${msg.id}")) {
                            if (msg.suggestedVocabulary.isEmpty()) {
                                Text(
                                    text = chatText("no_suggested_vocab_turn", "Nenhuma palavra sugerida neste turno."),
                                    style = MaterialTheme.typography.chipLabel,
                                    color = colors.textSecondary,
                                    fontFamily = uiFont
                                )
                            } else {
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    msg.suggestedVocabulary.forEach { vocabWord ->
                                        Surface(
                                            modifier = Modifier
                                                .heightIn(min = tokens.touchTargetMin)
                                                .bouncingClickable { onSpeakText(vocabWord) }
                                                .testTag("vocab_chip_$vocabWord"),
                                            shape = MaterialTheme.shapes.extraSmall,
                                            color = colors.accentSoft,
                                            border = BorderStroke(0.5.dp, colors.accent.copy(alpha = 0.35f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = vocabWord,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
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
                    TutorTab.GLOSSARY -> {
                        Column(modifier = Modifier.testTag("tutor_panel_glossary_${msg.id}")) {
                            if (msg.bonusWords.isEmpty()) {
                                Text(
                                    text = I18n.t("all_words_active_vocab", currentLanguage),
                                    style = MaterialTheme.typography.chipLabel,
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

        // P8: ações no RODAPÉ do balão, reveladas suavemente quando a resposta acaba de concluir.
        val actionsVisibleState = remember {
            MutableTransitionState(!animateActionsIn).apply { targetState = true }
        }
        AnimatedVisibility(
            visibleState = actionsVisibleState,
            enter = if (reducedMotion) {
                EnterTransition.None
            } else {
                fadeIn(animationSpec = tween(durationMillis = LexiMotion.Medium)) +
                    expandVertically(
                        animationSpec = tween(durationMillis = LexiMotion.Medium, easing = LexiMotion.Emphasized),
                        expandFrom = Alignment.Top
                    )
            },
            exit = ExitTransition.None
        ) {
            AiMessageFooterActions(
                msg = msg,
                theme = theme,
                currentLanguage = currentLanguage,
                canRegenerate = isLastAiMessage && !isGenerating,
                onSpeakText = onSpeakText,
                onPrefetchAudio = onPrefetchAudio,
                onRegenerate = onRegenerate,
                onToggleFavorite = onToggleFavorite,
                onReport = onReport,
                onStartShadowing = onStartShadowing
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiMessageFooterActions(
    msg: ChatMessage,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    canRegenerate: Boolean,
    onSpeakText: (String) -> Unit,
    onPrefetchAudio: (String) -> Unit,
    onRegenerate: () -> Unit,
    onToggleFavorite: () -> Unit,
    onReport: (String) -> Unit,
    onStartShadowing: () -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
    var showAiOverflow by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    if (showReportDialog) {
        AiReportMessageDialog(
            msg = msg,
            theme = theme,
            onDismiss = { showReportDialog = false },
            onConfirm = { reason ->
                showReportDialog = false
                onReport(reason)
            }
        )
    }
    // Barra compacta no rodapé (E2-1): Favoritar, Reportar e ⋯ (demais ações dentro do menu).
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .testTag("ai_footer_actions_${msg.id}"),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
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
        AiReportActionButton(
            isReported = msg.reportedAt > 0L,
            theme = theme,
            onClick = { showReportDialog = true },
            modifier = Modifier.testTag("ai_report_button_${msg.id}")
        )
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
                    text = { Text(chatText("ai_speak_all_action", "Reproduzir tudo")) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = I18n.t("listen_pronunciation", currentLanguage),
                            modifier = Modifier.size(18.dp),
                            tint = colors.textSecondary
                        )
                    },
                    onClick = {
                        showAiOverflow = false
                        onSpeakText(msg.text)
                    },
                    modifier = Modifier
                        .heightIn(min = tokens.touchTargetMin)
                        .intentPrefetch(msg.text) { onPrefetchAudio(msg.text) }
                        .testTag("ai_speak_button_${msg.id}")
                )
                DropdownMenuItem(
                    text = { Text(chatText("ai_copy_action", "Copiar resposta")) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = colors.textSecondary
                        )
                    },
                    onClick = {
                        showAiOverflow = false
                        clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(msg.text))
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
                if (canRegenerate) {
                    DropdownMenuItem(
                        text = { Text(chatText("ai_regenerate_action", "Regenerar resposta")) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = colors.textSecondary
                            )
                        },
                        onClick = {
                            showAiOverflow = false
                            onRegenerate()
                        },
                        modifier = Modifier
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("ai_regenerate_button_${msg.id}")
                    )
                }
            }
        }
    }
}

/** Botão "Reportar" na bolha do tutor (exigência Play Store IA generativa). */
@Composable
private fun AiReportActionButton(
    isReported: Boolean,
    theme: ThemeConfig,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val tint = if (isReported) colors.warning else colors.textSecondary
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = tokens.touchTargetMin),
        contentPadding = PaddingValues(horizontal = tokens.spacingSm)
    ) {
        Icon(
            imageVector = if (isReported) Icons.Filled.Flag else Icons.Outlined.Flag,
            contentDescription = if (isReported) chatText("ai_reported_desc", "Resposta reportada") else null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = chatText("ai_report_action", "Reportar"),
            style = MaterialTheme.typography.labelLarge,
            color = tint,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun AiReportMessageDialog(
    msg: ChatMessage,
    theme: ThemeConfig,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
    val reasons = listOf(
        "Idioma errado",
        "Informação incorreta",
        "Conteúdo inadequado",
        "Fora do assunto",
        "Outro"
    )
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var otherText by remember { mutableStateOf("") }
    var copyToClipboard by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        com.example.ui.components.LexiGlassModalContainer(
            theme = theme,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 480.dp)
                .testTag("ai_report_dialog")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacingSm)) {
                Text(
                    text = "Reportar resposta",
                    fontFamily = LexiFonts.Reading,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Text(
                    text = "O motivo e o texto ficam registrados apenas no seu aparelho para análise.",
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.chipLabel,
                    color = colors.textSecondary
                )
                reasons.forEach { reason ->
                    val isSelected = selectedReason == reason
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = tokens.touchTargetMin)
                            .clip(RoundedCornerShape(tokens.radiusSmall))
                            .bouncingClickable { selectedReason = reason }
                            .padding(horizontal = tokens.spacingXs)
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = null
                        )
                        Text(
                            text = reason,
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.chatBody,
                            color = colors.textPrimary
                        )
                    }
                }
                if (selectedReason == "Outro") {
                    OutlinedTextField(
                        value = otherText,
                        onValueChange = { if (it.length <= 200) otherText = it },
                        label = { Text("Descreva o motivo (opcional, até 200 chars)") },
                        maxLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.border,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_report_other_input")
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = tokens.touchTargetMin)
                        .bouncingClickable { copyToClipboard = !copyToClipboard }
                ) {
                    Checkbox(
                        checked = copyToClipboard,
                        onCheckedChange = { copyToClipboard = it },
                        modifier = Modifier.testTag("ai_report_copy_checkbox")
                    )
                    Text(
                        text = "Copiar relatório para a área de transferência",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.chipLabel,
                        color = colors.textPrimary
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    com.example.ui.components.LexiActionButton(
                        text = "Cancelar",
                        onClick = onDismiss,
                        theme = theme,
                        outlined = true,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("ai_report_cancel")
                    )
                    com.example.ui.components.LexiActionButton(
                        text = "Enviar",
                        onClick = {
                            val finalReason = if (selectedReason == "Outro" && otherText.isNotBlank()) {
                                "Outro: ${otherText.trim()}"
                            } else {
                                selectedReason
                            }
                            if (copyToClipboard) {
                                val report = com.example.data.diagnostics.AppErrorReporter.buildDiagnosticReport(
                                    mapOf(
                                        "reportedMessage" to msg.text,
                                        "reason" to finalReason,
                                        "messageId" to msg.id
                                    )
                                )
                                clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(report))
                            }
                            onConfirm(finalReason)
                        },
                        theme = theme,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("ai_report_confirm")
                    )
                }
            }
        }
    }
}

@Composable
private fun StreamingReplySlot(
    streamingReplyFlow: StateFlow<String?>?,
    fallbackStreamingReply: String?,
    generationPhaseFlow: StateFlow<GenerationPhase>? = null,
    isPreparingNativeModelFlow: StateFlow<Boolean>? = null,
    auditoryFocusEnabled: Boolean,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    avatarBrush: Brush,
    readingFont: FontFamily,
    uiFont: FontFamily,
    isStreamActive: Boolean = true,
    heldReplyText: String? = null,
    onVisibleStreamText: (String?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val effectiveFlow = remember(streamingReplyFlow) {
        streamingReplyFlow ?: MutableStateFlow<String?>(null)
    }
    val flowReply by effectiveFlow.collectAsStateWithLifecycle()
    // Último texto não nulo do turno: quando o VM zera o stream (null) ao entregar a resposta,
    // o balão mantém o texto em vez de piscar o estado "pensando" por um frame.
    val streamMemo = remember { StreamTextMemo() }
    val liveReply = if (isStreamActive) flowReply ?: fallbackStreamingReply else null
    if (liveReply != null) streamMemo.text = liveReply
    val activeStreamingReply = liveReply ?: heldReplyText ?: streamMemo.text
    val turnStartUptimeMs = remember { SystemClock.uptimeMillis() }
    val effectivePhaseFlow = remember(generationPhaseFlow) {
        generationPhaseFlow ?: MutableStateFlow(GenerationPhase.IDLE)
    }
    val generationPhase by effectivePhaseFlow.collectAsStateWithLifecycle()
    val effectivePreparingFlow = remember(isPreparingNativeModelFlow) {
        isPreparingNativeModelFlow ?: MutableStateFlow(false)
    }
    val isPreparingNativeModel by effectivePreparingFlow.collectAsStateWithLifecycle()
    // Rótulo da etapa real (GenerationPhase); sem sinal de etapa, mantém o texto genérico anterior.
    val phaseKey = if (isPreparingNativeModel) {
        GenerationPhase.LOADING_MODEL.i18nKey
    } else {
        generationPhase.i18nKey
    }
    val statusLabel = phaseKey?.let { I18n.t(it, currentLanguage) } ?: "Pensando na resposta..."
    // RF-37 / RNF-16: Se Foco Auditivo estiver ativo, mostra apenas o estado "pensando" para não vazar texto em claro
    val visibleStreamText: String? =
        if (!auditoryFocusEnabled && !activeStreamingReply.isNullOrBlank()) activeStreamingReply else null
    SideEffect { onVisibleStreamText(visibleStreamText) }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        if (visibleStreamText != null) {
            StreamingTutorBubble(
                text = visibleStreamText,
                isStreaming = isStreamActive,
                theme = theme,
                currentLanguage = currentLanguage,
                avatarBrush = avatarBrush,
                readingFont = readingFont,
                uiFont = uiFont
            )
        } else {
            ThinkingTutorBubble(
                statusLabel = statusLabel,
                turnStartUptimeMs = turnStartUptimeMs,
                theme = theme,
                currentLanguage = currentLanguage,
                avatarBrush = avatarBrush,
                uiFont = uiFont
            )
        }
    }
}

/**
 * Balão "pensando" (P9): cabeçalho do tutor com pulso, etapa real da geração (AnimatedContent)
 * com tempo decorrido após 3s, esqueleto shimmer e brilho em gradiente do tema.
 */
@Composable
private fun ThinkingTutorBubble(
    statusLabel: String,
    turnStartUptimeMs: Long,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    avatarBrush: Brush,
    uiFont: FontFamily
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val shape = TutorBubbleShape
    Column(
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .lexiThinkingGlow(shape = shape, gradient = tokens.thinkingGradient)
            .clip(shape)
            .background(colors.card)
            .border(width = 1.dp, color = colors.border.copy(alpha = 0.65f), shape = shape)
            .padding(14.dp)
            .testTag("chat_thinking_bubble")
    ) {
        TutorAvatarHeader(
            avatarBrush = avatarBrush,
            theme = theme,
            currentLanguage = currentLanguage,
            uiFont = uiFont,
            isThinking = true,
            modifier = Modifier.fillMaxWidth()
        )
        ThinkingStatusRow(
            label = statusLabel,
            turnStartUptimeMs = turnStartUptimeMs,
            theme = theme,
            modifier = Modifier
                .padding(bottom = 8.dp)
                .testTag("chat_breathing_status")
        )
        ConversaShimmerResultCard(
            colors = colors,
            label = null,
            loadingDescription = chatText("chat_loading_reply_a11y", "Carregando resposta"),
            framed = false
        )
    }
}

/** Ponto pulsante + rótulo da etapa (com transição) + segundos decorridos após 3s. */
@Composable
private fun ThinkingStatusRow(
    label: String,
    turnStartUptimeMs: Long,
    theme: ThemeConfig,
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val reducedMotion = LocalReducedMotion.current
    var elapsedSeconds by remember(turnStartUptimeMs) {
        mutableIntStateOf(((SystemClock.uptimeMillis() - turnStartUptimeMs) / 1000L).toInt().coerceAtLeast(0))
    }
    LaunchedEffect(turnStartUptimeMs) {
        // Ticker de 1s (sem trabalho por quadro): acorda no próximo limite de segundo.
        while (true) {
            val elapsedMs = (SystemClock.uptimeMillis() - turnStartUptimeMs).coerceAtLeast(0L)
            val seconds = (elapsedMs / 1000L).toInt()
            if (seconds != elapsedSeconds) elapsedSeconds = seconds
            delay(1000L - (elapsedMs % 1000L))
        }
    }
    val metaStyle = MaterialTheme.typography.chatMeta
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .gentlePulse(active = !reducedMotion)
                .background(colors.accent)
        )
        if (reducedMotion) {
            Text(text = label, style = metaStyle, color = colors.textSecondary)
        } else {
            AnimatedContent(
                targetState = label,
                transitionSpec = {
                    fadeIn(animationSpec = tween(durationMillis = LexiMotion.Medium)) togetherWith
                        fadeOut(animationSpec = tween(durationMillis = LexiMotion.Short))
                },
                label = "thinking_phase_label"
            ) { phaseLabel ->
                Text(text = phaseLabel, style = metaStyle, color = colors.textSecondary)
            }
        }
        if (elapsedSeconds >= THINKING_ELAPSED_VISIBLE_AFTER_S) {
            Text(
                text = "· ${elapsedSecondsLabel(elapsedSeconds)}",
                style = metaStyle,
                color = colors.textSecondary.copy(alpha = 0.75f),
                modifier = Modifier.testTag("chat_thinking_elapsed")
            )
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
    uiFont: FontFamily,
    isStreaming: Boolean = true
) {
    val colors = theme.colors
    val shape = TutorBubbleShape
    Column(
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .clip(shape)
            .background(colors.card)
            .border(width = 1.dp, color = colors.border.copy(alpha = 0.65f), shape = shape)
            .padding(14.dp)
            .testTag("streaming_tutor_bubble")
    ) {
        // Mesmo cabeçalho (altura mínima = touchTargetMin) do balão final: sem salto ao concluir.
        TutorAvatarHeader(
            avatarBrush = avatarBrush,
            theme = theme,
            currentLanguage = currentLanguage,
            uiFont = uiFont,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(6.dp))
        LexiStreamingText(
            text = text,
            // Mesmas métricas do texto final (AiMessageTextContent): Lora 15/22 sobre o estilo local.
            style = MaterialTheme.typography.chatBody.copy(
                fontFamily = readingFont,
                letterSpacing = LocalTextStyle.current.letterSpacing
            ),
            color = colors.textPrimary,
            cursorColor = colors.accent,
            isStreaming = isStreaming,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Cabeçalho do tutor (avatar "T" + título) compartilhado pelos balões final, streaming e
 * "pensando". Lido como um único elemento pelo TalkBack; [isThinking] aplica um pulso suave no avatar.
 */
@Composable
private fun TutorAvatarHeader(
    avatarBrush: Brush,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    uiFont: FontFamily,
    modifier: Modifier = Modifier,
    isThinking: Boolean = false
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    Row(
        modifier = modifier
            .heightIn(min = tokens.touchTargetMin)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .gentlePulse(active = isThinking)
                .clip(CircleShape)
                .background(avatarBrush),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "T",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = colors.card
            )
        }
        Text(
            text = I18n.t("tutor_title", currentLanguage),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            fontFamily = uiFont,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
    // P8: o balão só é clicável quando há correção; o TalkBack anuncia se ela está aberta ou fechada.
    val correctionStateLabel = if (isCorrectionOpen) {
        chatText("user_correction_state_expanded", "Correção aberta")
    } else {
        chatText("user_correction_state_collapsed", "Correção recolhida")
    }
    Column(
        modifier = Modifier
            .fillMaxWidth(0.85f)
            .clip(shape)
            .background(userBubbleBrush)
            .then(
                if (hasCorrection) {
                    Modifier
                        .bouncingClickable { onToggleCorrection() }
                        .semantics { stateDescription = correctionStateLabel }
                } else {
                    Modifier
                }
            )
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
                style = MaterialTheme.typography.chatBody,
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
                        .clip(CircleShape)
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
                    .clip(MaterialTheme.shapes.small)
                    .background(colors.card.copy(alpha = 0.94f))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("user_correction_diff_${msg.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = I18n.t("suggested_natural_form", currentLanguage),
                        style = MaterialTheme.typography.labelSmall,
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
                        style = MaterialTheme.typography.chipLabel,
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
                            style = MaterialTheme.typography.labelSmall,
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
    audioWordHighlightEnabled: Boolean = true,
    activeWordHighlight: SpokenWordHighlight? = null,
    onWordClick: (String, BonusWord?, Offset?) -> Unit = { _, _, _ -> },
    onSpeakText: (String) -> Unit = {},
    onPrefetchAudio: (String) -> Unit = {}
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val reducedMotion = LocalReducedMotion.current
    val blocks = remember(message.text, message.replyTranslation) {
        buildSentenceTranslationPairs(
            originalText = message.text,
            translationText = message.replyTranslation
        )
    }
    val hasReformulation = message.correctedText.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .testTag("message_content_pager_${message.id}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (hasReformulation) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(tokens.radiusSmall))
                    .background(colors.accentSoft.copy(alpha = 0.45f))
                    .then(
                        if (includeWordLinks) {
                            Modifier.clickable { onToggleParagraphTranslation(-1) }
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("ai_reformulation_toggle_${message.id}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(18.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = message.correctedText,
                    style = MaterialTheme.typography.chatBody,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 22.sp,
                    color = colors.textPrimary,
                    fontFamily = readingFont,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_reformulation_text_${message.id}")
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.border.copy(alpha = 0.45f))
            )
        }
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
            val highlightRange = remember(origBlock, audioWordHighlightEnabled, activeWordHighlight) {
                if (!audioWordHighlightEnabled || activeWordHighlight == null) {
                    null
                } else {
                    resolveBlockWordHighlightRange(
                        origBlock = origBlock,
                        spokenText = activeWordHighlight.spokenText,
                        startChar = activeWordHighlight.startChar,
                        endChar = activeWordHighlight.endChar
                    )
                }
            }
            val annotatedBlock = remember(origBlock, wordSpans, includeWordLinks, highlightRange, colors.accent, colors.accentSoft) {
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
                    if (highlightRange != null && !highlightRange.isEmpty()) {
                        addStyle(
                            style = SpanStyle(
                                background = colors.accentSoft,
                                color = colors.accent,
                                fontWeight = FontWeight.Bold
                            ),
                            start = highlightRange.first,
                            end = highlightRange.last + 1
                        )
                    }
                }
            }
            val hasTranslation = !transBlock.isNullOrBlank()
            val showBlockTranslation = hasTranslation &&
                (paragraphOverrides[message.id to index] ?: isTranslationVisible)

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = annotatedBlock,
                        style = MaterialTheme.typography.chatBody,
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
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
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
                            if (hasTranslation) {
                                IconButton(
                                    onClick = { onToggleParagraphTranslation(index) },
                                    modifier = Modifier
                                        .size(tokens.touchTargetMin)
                                        .then(
                                            if (showBlockTranslation) {
                                                Modifier.background(colors.accentSoft, CircleShape)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .testTag("ai_paragraph_toggle_${message.id}_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Translate,
                                        contentDescription = if (showBlockTranslation) {
                                            "Ocultar tradução"
                                        } else {
                                            "Mostrar tradução"
                                        },
                                        modifier = Modifier.size(18.dp),
                                        tint = if (showBlockTranslation) colors.accent else colors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
                AnimatedVisibility(
                    visible = showBlockTranslation,
                    enter = if (reducedMotion) {
                        EnterTransition.None
                    } else {
                        fadeIn(animationSpec = tween(durationMillis = LexiMotion.Short)) +
                            expandVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                expandFrom = Alignment.Top
                            )
                    },
                    exit = if (reducedMotion) {
                        ExitTransition.None
                    } else {
                        fadeOut(animationSpec = tween(durationMillis = 120)) +
                            shrinkVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                shrinkTowards = Alignment.Top
                            )
                    }
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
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
                                text = transBlock.orEmpty(),
                                style = MaterialTheme.typography.chipLabel,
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
    val onAccentTextColor = onColorFor(colors.accent)

    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(if (isSelected) colors.accent else colors.surface)
            .border(
                width = 1.dp,
                color = if (isSelected) colors.accent else colors.border.copy(alpha = 0.65f),
                shape = CircleShape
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
            style = MaterialTheme.typography.labelMedium,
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
            .clip(MaterialTheme.shapes.small)
            .background(containerColor)
            .bouncingClickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 10.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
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
                shape = MaterialTheme.shapes.extraSmall,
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
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent,
                        fontFamily = uiFont
                    )
                }
            }
        }
    }
}

/** Forma dos balões do tutor (final, streaming e "pensando"). */
private val TutorBubbleShape = RoundedCornerShape(
    topStart = 20.dp,
    topEnd = 20.dp,
    bottomStart = 4.dp,
    bottomEnd = 20.dp
)

/** Key do slot de streaming quando ainda não há turno rastreado (não deve ocorrer na prática). */
private const val GENERATING_SLOT_FALLBACK_KEY = "generating"

/** Prefixo das keys de slot de resposta (uma por turno; nunca colide com ids de mensagem). */
private const val REPLY_SLOT_KEY_PREFIX = "tutor_reply_slot_"

/** Tempo máximo mantendo o último texto do stream à espera da mensagem persistida. */
private const val REPLY_HOLD_TIMEOUT_MS = 1500L

/** Duração do feedback "Copiado". */
internal fun resolveBlockWordHighlightRange(
    origBlock: String,
    spokenText: String,
    startChar: Int,
    endChar: Int
): IntRange? {
    if (origBlock.isBlank() || spokenText.isBlank() || startChar < 0 || endChar <= startChar) {
        return null
    }
    val safeEnd = endChar.coerceAtMost(spokenText.length)
    if (startChar >= safeEnd) return null

    var blockOffset = when {
        spokenText == origBlock -> 0
        else -> spokenText.indexOf(origBlock)
    }
    if (blockOffset < 0) {
        val trimmed = origBlock.trim()
        val trimIdx = if (trimmed.isNotEmpty()) spokenText.indexOf(trimmed) else -1
        if (trimIdx >= 0) {
            val leadTrimmed = origBlock.indexOf(trimmed.first())
            blockOffset = trimIdx - leadTrimmed.coerceAtLeast(0)
        }
    }
    if (blockOffset < 0) {
        if (kotlin.math.abs(spokenText.length - origBlock.length) <= 24) {
            val token = spokenText.substring(startChar, safeEnd).trim()
            if (token.isNotEmpty()) {
                val approxIdx = origBlock.indexOf(token, ignoreCase = false)
                    .takeIf { it >= 0 }
                    ?: origBlock.indexOf(token, ignoreCase = true)
                if (approxIdx >= 0) {
                    return approxIdx until (approxIdx + token.length).coerceAtMost(origBlock.length)
                }
            }
        }
        return null
    }
    val localStart = (startChar - blockOffset).coerceAtLeast(0)
    val localEnd = (safeEnd - blockOffset).coerceAtMost(origBlock.length)
    return if (localStart < localEnd) localStart until localEnd else null
}

/** O tempo decorrido aparece no estado "pensando" a partir deste segundo. */
private const val THINKING_ELAPSED_VISIBLE_AFTER_S = 3

/** Folga para considerar que o usuário voltou ao fim da lista e retomar o acompanhamento. */
private val STREAM_FOLLOW_SLACK = 12.dp

/**
 * Texto da UI via [I18n] com fallback pt-BR enquanto a chave ainda não existe em strings.xml
 * (I18n devolve a própria chave quando não a conhece).
 */
private fun chatText(key: String, fallback: String): String {
    val resolved = I18n.t(key)
    return if (resolved == key) fallback else resolved
}

private fun elapsedSecondsLabel(seconds: Int): String {
    val key = "generation_elapsed_seconds"
    val resolved = I18n.format(key, seconds)
    return if (resolved == key) "$seconds s" else resolved
}

/** Último texto do stream visto pelo slot neste turno (não é estado: não causa recomposição). */
private class StreamTextMemo {
    var text: String? = null
}

/**
 * Faz a resposta em streaming e a mensagem final da IA usarem a MESMA key no LazyColumn (P8).
 *
 * Cada turno recebe uma key de slot ("tutor_reply_slot_N"). Quando a geração termina, a primeira
 * mensagem nova da IA que chega ao fim da lista é associada (alias) a essa key; o slot continua
 * visível com o último texto até ela chegar (ou até [REPLY_HOLD_TIMEOUT_MS]). Assim o item não é
 * removido e reinserido, e `animateItem()` não precisa animar nada ao concluir.
 *
 * Objeto simples (não-snapshot) atualizado durante a composição de forma idempotente.
 */
private class ReplySlotKeyTracker {
    var turn: Int = 0
        private set
    var pendingKey: String? = null
        private set
    var heldText: String? = null
        private set
    /** Escrito pelo slot (SideEffect) com o texto em claro que está na tela, ou null. */
    var lastVisibleStreamText: String? = null

    private var wasGenerating = false
    private val aiIdsSeenDuringTurn = HashSet<String>()
    private val aliases = LinkedHashMap<String, String>()
    private val actionsRevealed = HashSet<String>()

    val isHoldingReply: Boolean get() = pendingKey != null && heldText != null

    fun onComposition(isGenerating: Boolean, messages: List<ChatMessage>) {
        if (isGenerating && !wasGenerating) {
            turn++
            pendingKey = REPLY_SLOT_KEY_PREFIX + turn
            heldText = null
            lastVisibleStreamText = null
            aiIdsSeenDuringTurn.clear()
        } else if (!isGenerating && wasGenerating) {
            heldText = lastVisibleStreamText?.takeIf { it.isNotBlank() }
        }
        wasGenerating = isGenerating

        if (isGenerating) {
            // Mensagens da IA que já existem (ou chegam) durante a geração não são a resposta do slot.
            messages.forEach { if (it.sender == MessageSender.AI) aiIdsSeenDuringTurn.add(it.id) }
            return
        }
        val key = pendingKey ?: return
        val last = messages.lastOrNull() ?: return
        if (last.sender == MessageSender.AI && last.id !in aiIdsSeenDuringTurn && last.id !in aliases) {
            aliases[last.id] = key
            pendingKey = null
            heldText = null
        }
    }

    fun expireHold() {
        heldText = null
    }

    fun aliasSnapshot(): Map<String, String> = if (aliases.isEmpty()) emptyMap() else HashMap(aliases)

    /** Revela as ações do rodapé com animação só na 1ª exibição de uma resposta recém-concluída. */
    fun shouldAnimateActions(messageId: String): Boolean =
        aliases.containsKey(messageId) && messageId !in actionsRevealed

    fun markActionsRevealed(messageId: String) {
        if (aliases.containsKey(messageId)) actionsRevealed.add(messageId)
    }
}

/**
 * Quanto falta rolar (px) para o fim do último item ficar visível; `null` se o último item não
 * está na tela. Considera o contentPadding inferior.
 */
private fun streamFollowOverflowPx(info: LazyListLayoutInfo): Int? {
    val total = info.totalItemsCount
    if (total == 0) return 0
    val last = info.visibleItemsInfo.lastOrNull() ?: return null
    if (last.index != total - 1) return null
    return last.offset + last.size + info.afterContentPadding - info.viewportEndOffset
}

/**
 * P8: acompanha o stream com rolagem suave (animateScrollBy) enquanto o usuário está no fim da
 * lista. Se o usuário arrastar para cima, para de seguir até ele voltar ao fim. Com
 * [LocalReducedMotion] usa rolagem instantânea.
 */
@Composable
private fun ChatStreamAutoFollow(listState: LazyListState, isGenerating: Boolean) {
    val reducedMotion = LocalReducedMotion.current
    val slackPx = with(LocalDensity.current) { STREAM_FOLLOW_SLACK.roundToPx() }
    LaunchedEffect(listState, isGenerating, reducedMotion, slackPx) {
        if (!isGenerating) return@LaunchedEffect
        val initialInfo = listState.layoutInfo
        val initialTotal = initialInfo.totalItemsCount
        val initialLastVisible = initialInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        var following = initialTotal <= 2 || initialLastVisible >= (initialTotal - 3).coerceAtLeast(0)
        var userDragging = false
        launch {
            listState.interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is DragInteraction.Start -> {
                        userDragging = true
                        following = false
                    }
                    is DragInteraction.Stop, is DragInteraction.Cancel -> userDragging = false
                }
            }
        }
        snapshotFlow { streamFollowOverflowPx(listState.layoutInfo) }
            .collect { overflow ->
                if (userDragging) return@collect
                try {
                    if (overflow == null) {
                        if (following) {
                            val total = listState.layoutInfo.totalItemsCount
                            if (total > 0) {
                                if (reducedMotion) {
                                    listState.scrollToItem(total - 1)
                                } else {
                                    listState.animateScrollToItem(total - 1)
                                }
                            }
                        }
                        return@collect
                    }
                    if (!following) {
                        if (overflow <= slackPx) following = true else return@collect
                    }
                    if (overflow <= 0) return@collect
                    if (reducedMotion) {
                        listState.scrollBy(overflow.toFloat())
                    } else {
                        listState.animateScrollBy(
                            value = overflow.toFloat(),
                            animationSpec = tween(durationMillis = LexiMotion.Short, easing = LinearEasing)
                        )
                    }
                } catch (interrupted: CancellationException) {
                    // Rolagem interrompida pelo usuário: segue coletando, a menos que o efeito tenha acabado.
                    currentCoroutineContext().ensureActive()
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
