package com.example.ui.screens.plugins

import com.example.ui.theme.onColorFor
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.LexiFonts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.language.LanguageCatalog
import com.example.data.FsrsReviewReceipt
import com.example.data.LexiCoreBridge
import com.example.data.LexiPluginEvent
import com.example.data.PluginRegistry
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.flashcards.FSRS
import com.example.flashcards.FlashcardAdaptiveEngine
import com.example.flashcards.FlashcardStatsCalculator
import com.example.flashcards.SpellingEvaluation
import com.example.flashcards.SpellingVerdict
import com.example.model.FSRSCard
import com.example.model.FSRSRating
import com.example.model.FSRSStudyMode
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.model.Tier
import com.example.model.requiresRealTranslation
import com.example.ui.components.ActionEmphasis
import com.example.ui.components.ImportTextDialog
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiEmptyState
import com.example.ui.components.LexiExpandableDrawer
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.components.SrsRatingBar
import com.example.ui.components.TargetLanguageEmptyState
import com.example.ui.components.TtsPlayButton
import com.example.ui.components.horizontalEdgeFade
import com.example.ui.components.lexiVolumetricGlassBorder
import com.example.ui.components.lexiWaterMeniscus
import com.example.ui.perf.intentPrefetch
import com.example.ui.perf.rememberOptimisticQueueController
import com.example.ui.theme.bounceClick
import com.example.ui.theme.bouncingClickable
import com.example.ui.ux.HapticStyle
import com.example.ui.ux.LexiHaptics
import com.example.ui.ux.LocalLexiHapticsEnabled
import com.example.ui.ux.LocalReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.example.ui.theme.chipLabel
import com.example.ui.theme.chatBody

/** PL4a: nome do deck com os lemas dos documentos anexados à conversa que abriu o plugin. */
internal const val DECK_THIS_CONVERSATION = "📎 Desta conversa"

private data class FsrsUndoSnapshot(
    val previousCard: FSRSCard,
    val wasDifficult: Boolean,
    val receipt: FsrsReviewReceipt?
)

private fun FSRSStudyMode.labelForAdaptive(targetLanguage: String?): String = when (this) {
    FSRSStudyMode.MIXED -> "Misto (Adaptativo)"
    else -> labelFor(targetLanguage)
}

/**
 * Plugin: Flashcards Inteligentes FSRS (flashcard)
 * Motor FSRS-4.5 de repetição espaçada integrado ao acervo de palavras aprendidas do usuário.
 * 
 * Sinergia com o app:
 * - Opera ESTRITAMENTE sobre os lemas extraídos dos documentos estudados pelo usuário.
 * - Suporta importação/colagem de texto para alimentar o vocabulário.
 * - Informações auxiliares e técnicas (curva de esquecimento, estatísticas de repetição)
 *   ficam abrigadas em gavetas expansíveis (LexiExpandableDrawer).
 * - Incorpora 6 modos de estudo, survival challenge e verificação ortográfica.
 */
@Composable
fun FSRSFlashcardsWorkspace(
    bridge: LexiCoreBridge,
    theme: ThemeConfig,
    initialFilterOverride: String? = null,
    initialCardId: String? = null,
    /** PL4a: aberto a partir do chat → deck "Desta conversa" com os lemas dos documentos anexados. */
    launchContext: com.example.model.PluginLaunchContext? = null
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val uiFont = LexiFonts.Ui
    val serifFont = LexiFonts.Reading
    val monoFont = LexiFonts.Mono
    val contextDocIds = launchContext?.documentIds.orEmpty()
    val requestedWordsLower = remember(launchContext?.recentWords) {
        launchContext?.recentWords.orEmpty().map { it.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
    }

    val lemmasFromBridge by bridge.lemmasState.collectAsState()
    val favoritesSet by bridge.favoritesSetState.collectAsState()
    val difficultSet by bridge.difficultSetState.collectAsState()
    val reviewLogsFromBridge by bridge.reviewLogsState.collectAsState()
    val studyPrefs by bridge.studyPreferencesState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val isFlashcardsPlugged = remember(bridge) {
        bridge.isPluginInstalled(PluginRegistry.PLUGIN_FLASHCARDS)
    }

    var showPasteDialog by remember { mutableStateOf(false) }
    var selectedMode by remember { mutableStateOf(FSRSStudyMode.NORMAL) }
    var shadowingTargetPhrase by remember { mutableStateOf<String?>(null) }

    // Converte os lemas reais do usuário em cartões FSRS dinâmicos
    val userCards = remember(lemmasFromBridge, bridge.activeTargetLanguage) {
        lemmasFromBridge.map { it.toFSRSCard(bridge.activeTargetLanguage) }
    }

    var cardsDeck by remember(userCards) {
        mutableStateOf(userCards)
    }

    val todayEpochDay = remember { FlashcardAdaptiveEngine.epochDay() }
    val activeBaseCards = remember(cardsDeck, todayEpochDay) {
        cardsDeck.filter { !it.isSuspended && !it.isIgnored && it.buriedUntilEpochDay < todayEpochDay }
    }
    val requestedDeckTitle = remember(activeBaseCards, requestedWordsLower) {
        if (requestedWordsLower.isEmpty()) null
        else "✨ Pedidas no chat (${activeBaseCards.count { it.lemma.trim().lowercase() in requestedWordsLower }})"
    }
    var selectedDeckFilter by remember(initialFilterOverride, contextDocIds, requestedDeckTitle, launchContext?.sourceIntentText) {
        val requestedCount = if (requestedWordsLower.isEmpty()) 0 else activeBaseCards.count {
            it.lemma.trim().lowercase() in requestedWordsLower
        }
        val autoDeck = when {
            initialFilterOverride != null -> initialFilterOverride
            launchContext?.sourceIntentText != null && requestedDeckTitle != null && requestedCount > 0 -> requestedDeckTitle
            contextDocIds.isNotEmpty() -> DECK_THIS_CONVERSATION
            else -> "Todas"
        }
        mutableStateOf(autoDeck)
    }
    val countFav = remember(activeBaseCards, favoritesSet) {
        activeBaseCards.count { favoritesSet.contains(it.id) || favoritesSet.contains(it.lemma.lowercase()) }
    }
    val countDiff = remember(activeBaseCards, difficultSet) {
        activeBaseCards.count { difficultSet.contains(it.id) || difficultSet.contains(it.lemma.lowercase()) }
    }
    val countSuspended = remember(cardsDeck) {
        cardsDeck.count { it.isSuspended }
    }
    val countThisConversation = remember(activeBaseCards, contextDocIds) {
        if (contextDocIds.isEmpty()) 0 else activeBaseCards.count { it.documentoId in contextDocIds }
    }

    // Estado de sessão, undo (C1), resumo (C2), bury siblings (C3) e menu ⋯ / edição (C5-C6)
    var undoSnapshot by remember { mutableStateOf<FsrsUndoSnapshot?>(null) }
    var pendingUndoCardId by remember { mutableStateOf<String?>(null) }
    var sessionStartMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var sessionReviewedCount by remember { mutableIntStateOf(0) }
    var sessionCorrectCount by remember { mutableIntStateOf(0) }
    var sessionHardestCards by remember { mutableStateOf<List<FSRSCard>>(emptyList()) }
    var sessionReviewedLemmas by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showSessionSummary by remember { mutableStateOf(false) }

    var suggestedRating by remember { mutableStateOf<FSRSRating?>(null) }
    var showCardMenu by remember { mutableStateOf(false) }
    var editingCard by remember { mutableStateOf<FSRSCard?>(null) }
    var isGeneratingLeechAi by remember { mutableStateOf(false) }
    var leechFeedback by remember { mutableStateOf<String?>(null) }

    val reviewedLemmasTodayFromLogs = remember(reviewLogsFromBridge, todayEpochDay) {
        reviewLogsFromBridge
            .filter { it.epochDay == todayEpochDay }
            .map { it.lemmaText.trim().lowercase() }
            .toSet()
    }
    val newDoneToday = remember(reviewLogsFromBridge, todayEpochDay) {
        reviewLogsFromBridge.count { it.epochDay == todayEpochDay && it.wasNew }
    }
    val totalDoneToday = remember(reviewLogsFromBridge, todayEpochDay) {
        reviewLogsFromBridge.count { it.epochDay == todayEpochDay }
    }

    // Filtragem de deck (Todas, Favoritos, Difíceis, Essenciais, Nicho, Revisão Devida, Suspensos)
    val filteredCards = remember(
        cardsDeck,
        activeBaseCards,
        selectedDeckFilter,
        selectedMode,
        favoritesSet,
        difficultSet,
        reviewedLemmasTodayFromLogs,
        sessionReviewedLemmas,
        studyPrefs.newCardsPerDay,
        studyPrefs.reviewsPerDay,
        newDoneToday,
        totalDoneToday,
        todayEpochDay
    ) {
        val now = System.currentTimeMillis()
        if (selectedDeckFilter.startsWith("Suspensos")) {
            return@remember cardsDeck.filter { it.isSuspended }
        }
        val byDeck = when {
            selectedDeckFilter.startsWith("❤️ Favoritos") -> activeBaseCards.filter {
                favoritesSet.contains(it.id) || favoritesSet.contains(it.lemma.lowercase())
            }
            selectedDeckFilter.startsWith("⚠️ Difíceis") -> activeBaseCards.filter {
                difficultSet.contains(it.id) || difficultSet.contains(it.lemma.lowercase())
            }
            selectedDeckFilter == "Essenciais (80/20)" -> activeBaseCards.filter { it.deckTag.contains("Essenciais") }
            selectedDeckFilter == "Nicho / Detalhes" -> activeBaseCards.filter { it.deckTag.contains("Nicho") }
            selectedDeckFilter == "Revisão Devida" -> activeBaseCards.filter { it.nextReview <= now }
            selectedDeckFilter == DECK_THIS_CONVERSATION -> activeBaseCards.filter { it.documentoId in contextDocIds }
            requestedDeckTitle != null && selectedDeckFilter == requestedDeckTitle -> activeBaseCards.filter {
                it.lemma.trim().lowercase() in requestedWordsLower
            }
            else -> activeBaseCards
        }.let { deck ->
            // PL2: nos modos que perguntam pela tradução/frase, cards ainda não enriquecidos ficam de fora.
            if (selectedMode.requiresRealTranslation) deck.filterNot { it.isPlaceholderTranslation } else deck
        }
        val newRem = (studyPrefs.newCardsPerDay - newDoneToday).coerceAtLeast(0)
        // PL5: cards novos já consomem `newCardsPerDay`; não contam de novo no limite de revisões.
        val revRem = (studyPrefs.reviewsPerDay - (totalDoneToday - newDoneToday).coerceAtLeast(0)).coerceAtLeast(0)
        val siblingsToday = if (selectedMode == FSRSStudyMode.MIXED) {
            reviewedLemmasTodayFromLogs + sessionReviewedLemmas
        } else {
            emptySet()
        }
        FlashcardAdaptiveEngine.filterActiveStudyQueue(
            cards = byDeck,
            reviewedLemmasToday = siblingsToday,
            todayEpochDay = todayEpochDay,
            newRemaining = newRem.coerceAtLeast(if (byDeck.any { it.reps <= 0 } && newDoneToday == 0) 1 else newRem),
            reviewsRemaining = revRem
        )
    }

    val optimisticQueue = rememberOptimisticQueueController()
    LaunchedEffect(filteredCards) {
        optimisticQueue.reconcile(filteredCards.map { it.id }.toSet())
    }
    val remainingOptimisticCards = remember(filteredCards, optimisticQueue.dismissedIds) {
        optimisticQueue.filterVisible(filteredCards) { it.id }
    }
    val visibleCards = remember(remainingOptimisticCards, filteredCards, showSessionSummary, sessionReviewedCount) {
        if (remainingOptimisticCards.isEmpty() && (showSessionSummary || sessionReviewedCount > 0)) {
            emptyList()
        } else {
            remainingOptimisticCards.ifEmpty { filteredCards }
        }
    }

    var currentCardIndex by remember { mutableIntStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }
    var appliedInitialCardId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialCardId, visibleCards, cardsDeck, selectedDeckFilter) {
        val targetId = initialCardId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (appliedInitialCardId == targetId) return@LaunchedEffect
        val idx = visibleCards.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            currentCardIndex = idx
            isFlipped = false
            appliedInitialCardId = targetId
        } else if (selectedDeckFilter != "Todas" && cardsDeck.any { it.id == targetId }) {
            selectedDeckFilter = "Todas"
        }
    }

    // Spelling mode typed state
    var spellingInput by remember { mutableStateOf("") }
    var spellingEvaluation by remember { mutableStateOf<SpellingEvaluation?>(null) }

    // Survival mode timer (5s)
    var survivalTimerSec by remember { mutableIntStateOf(5) }
    var survivalStreak by remember { mutableIntStateOf(0) }
    var isSurvivalActive by remember { mutableStateOf(false) }

    val activeCard = visibleCards.getOrNull(
        if (visibleCards.isNotEmpty()) currentCardIndex % visibleCards.size else 0
    )
    val effectiveMode = remember(selectedMode, activeCard, todayEpochDay) {
        if (selectedMode == FSRSStudyMode.MIXED && activeCard != null) {
            FlashcardAdaptiveEngine.resolveAdaptiveMode(activeCard, todayEpochDay)
        } else {
            selectedMode
        }
    }

    val stats = remember(cardsDeck, reviewLogsFromBridge, studyPrefs.desiredRetention) {
        FlashcardStatsCalculator.compute(
            cards = cardsDeck,
            logs = reviewLogsFromBridge,
            desiredRetention = studyPrefs.desiredRetention
        )
    }

    // Efeito do modo Sobrevivência (5s por card)
    LaunchedEffect(effectiveMode, currentCardIndex, isSurvivalActive, activeCard?.id) {
        if (effectiveMode == FSRSStudyMode.SURVIVAL && activeCard != null) {
            survivalTimerSec = 5
            isSurvivalActive = true
            while (survivalTimerSec > 0 && !isFlipped) {
                delay(1000L)
                survivalTimerSec--
            }
            if (survivalTimerSec == 0 && !isFlipped) {
                isFlipped = true
                survivalStreak = 0
                suggestedRating = FlashcardAdaptiveEngine.suggestedRatingForTimeoutOrError()
            }
        }
    }

    val view = LocalView.current
    val hapticsEnabled = LocalLexiHapticsEnabled.current
    val reducedMotion = LocalReducedMotion.current
    val cardRotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = if (reducedMotion) snap() else spring(),
        label = "fsrs_card_flip"
    )

    if (showPasteDialog) {
        ImportTextDialog(
            theme = theme,
            onDismiss = { showPasteDialog = false },
            onExtractText = { title, text ->
                bridge.onIngestRawText(title, text)
                showPasteDialog = false
            },
            targetLanguage = bridge.activeTargetLanguage
        )
    }

    editingCard?.let { cardToEdit ->
        var draftTranslation by remember(cardToEdit.id) { mutableStateOf(cardToEdit.translation) }
        var draftExample by remember(cardToEdit.id) { mutableStateOf(cardToEdit.exampleSentence) }
        AlertDialog(
            onDismissRequest = { editingCard = null },
            containerColor = colors.card,
            title = {
                Text(
                    text = stringResource(R.string.flashcard_edit_dialog_title),
                    fontFamily = serifFont,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            },
            text = {
                Column(
                    modifier = Modifier.testTag("fsrs_edit_card_dialog"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = draftTranslation,
                        onValueChange = { draftTranslation = it },
                        label = { Text(stringResource(R.string.flashcard_edit_translation_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draftExample,
                        onValueChange = { draftExample = it },
                        label = { Text(stringResource(R.string.flashcard_edit_example_label)) },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val updatedTrans = draftTranslation.trim()
                        val updatedEx = draftExample.trim()
                        cardsDeck = cardsDeck.map {
                            if (it.id == cardToEdit.id) {
                                it.copy(
                                    translation = updatedTrans.ifBlank { it.translation },
                                    exampleSentence = updatedEx.ifBlank { it.exampleSentence }
                                )
                            } else {
                                it
                            }
                        }
                        bridge.onEditCardContent(cardToEdit.id, updatedTrans, updatedEx)
                        editingCard = null
                    },
                    modifier = Modifier.heightIn(min = tokens.touchTargetMin)
                ) {
                    Text(stringResource(R.string.flashcard_save), color = colors.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { editingCard = null },
                    modifier = Modifier.heightIn(min = tokens.touchTargetMin)
                ) {
                    Text(stringResource(R.string.flashcard_cancel), color = colors.textSecondary)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("fsrs_flashcards_workspace"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Se ainda não houver palavras nem idioma-alvo configurado, exibir estado vazio A3
        val activeLangNormalized = LanguageCatalog.normalizeToBcp47(bridge.activeTargetLanguage)
        if (lemmasFromBridge.isEmpty() && activeLangNormalized == null) {
            TargetLanguageEmptyState(
                theme = theme,
                onGoToSettings = bridge.onGoToSettings
            )
            return@Column
        }
        // Se houver idioma-alvo selecionado mas ainda sem palavras extraídas
        if (lemmasFromBridge.isEmpty()) {
            val langEntry = LanguageCatalog.entryOrNull(activeLangNormalized)
            val sampleSeed = LanguageCatalog.demoSeedFor(activeLangNormalized)
            FlashcardsEmptyState(
                theme = theme,
                onPasteClick = { showPasteDialog = true },
                hasSample = langEntry != null,
                onLoadSampleClick = {
                    val words = sampleSeed?.lemmas?.map { it.lemma }?.take(6)
                        ?.ifEmpty {
                            sampleSeed.text.split(Regex("\\s+")).filter { it.length >= 4 }.distinct().take(6)
                        }
                        ?: emptyList()
                    if (langEntry != null && words.isNotEmpty()) {
                        bridge.onExtractLemmas(langEntry.sampleLiteratureTitle, words)
                        bridge.onEmitEvent(
                            LexiPluginEvent.OnLemmaExtracted(
                                sourceTitle = langEntry.sampleLiteratureTitle,
                                count = words.size,
                                words = words
                            )
                        )
                    }
                }
            )
            return@Column
        }

        // 1. Barra de Modos de Estudo (Chips horizontais com edge fade e escala calma)
        val modesScrollState = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalEdgeFade(
                    showStart = modesScrollState.canScrollBackward,
                    showEnd = modesScrollState.canScrollForward
                )
                .horizontalScroll(modesScrollState),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FSRSStudyMode.entries.forEach { mode ->
                val isSelected = selectedMode == mode
                Box(
                    modifier = Modifier
                        .heightIn(min = tokens.touchTargetMin)
                        .bouncingClickable {
                            selectedMode = mode
                            isFlipped = false
                            spellingInput = ""
                            spellingEvaluation = null
                            suggestedRating = null
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = if (isSelected) colors.accent else colors.card,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, if (isSelected) colors.accent else colors.border),
                        modifier = Modifier.heightIn(min = tokens.visualChipHeight)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "${mode.badgeFor(bridge.activeTargetLanguage)} ${mode.labelForAdaptive(bridge.activeTargetLanguage)}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = uiFont,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) onColorFor(colors.accent) else colors.textPrimary,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        if (selectedMode == FSRSStudyMode.MIXED && activeCard != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(
                    R.string.flashcard_mixed_mode_hint,
                    effectiveMode.labelFor(bridge.activeTargetLanguage)
                ),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = uiFont,
                    fontWeight = FontWeight.SemiBold
                ),
                color = colors.accent,
                modifier = Modifier.testTag("fsrs_mixed_mode_hint")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 2. Filtro de Sub-Decks derivados dos Documentos do Usuário (+ Suspensos C5)
        val decksScrollState = rememberScrollState()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalEdgeFade(
                        showStart = decksScrollState.canScrollBackward,
                        showEnd = decksScrollState.canScrollForward
                    )
                    .horizontalScroll(decksScrollState),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    "Todas",
                    "❤️ Favoritos ($countFav)",
                    "⚠️ Difíceis ($countDiff)",
                    "Essenciais (80/20)",
                    "Nicho / Detalhes",
                    "Revisão Devida",
                    "Suspensos ($countSuspended)"
                ).let { base ->
                    val prefix = buildList {
                        if (requestedDeckTitle != null) add(requestedDeckTitle)
                        if (contextDocIds.isNotEmpty()) add(DECK_THIS_CONVERSATION)
                    }
                    prefix + base
                }.forEach { deckName ->
                    val isDeckSelected = selectedDeckFilter == deckName
                    Box(
                        modifier = Modifier
                            .heightIn(min = tokens.touchTargetMin)
                            .bouncingClickable {
                                selectedDeckFilter = deckName
                                currentCardIndex = 0
                                isFlipped = false
                                showSessionSummary = false
                                suggestedRating = null
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = if (isDeckSelected) colors.accentSoft else colors.surface,
                            shape = RoundedCornerShape(tokens.radiusSmall),
                            modifier = Modifier.heightIn(min = tokens.visualChipHeight)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = deckName,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = monoFont,
                                        fontSize = 10.sp,
                                        fontFeatureSettings = "tnum",
                                        fontWeight = if (isDeckSelected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (isDeckSelected) colors.accent else colors.textSecondary,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // Contador de Card
            Text(
                text = if (visibleCards.isEmpty()) "0/0" else "${(currentCardIndex % visibleCards.size) + 1}/${visibleCards.size}",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = monoFont,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold
                ),
                color = colors.textSecondary,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        // Banner C1: Desfazer última avaliação (reverte FSRS + log + fila otimista)
        undoSnapshot?.let { snap ->
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(tokens.radiusSmall),
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Avaliado: ${snap.previousCard.lemma}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = uiFont),
                        color = colors.textSecondary
                    )
                    TextButton(
                        onClick = {
                            optimisticQueue.rollback(snap.previousCard.id)
                            cardsDeck = cardsDeck.map {
                                if (it.id == snap.previousCard.id) snap.previousCard else it
                            }
                            sessionReviewedCount = (sessionReviewedCount - 1).coerceAtLeast(0)
                            if (snap.receipt?.rating != FSRSRating.AGAIN) {
                                sessionCorrectCount = (sessionCorrectCount - 1).coerceAtLeast(0)
                            }
                            sessionReviewedLemmas = sessionReviewedLemmas - snap.previousCard.lemma.trim().lowercase()
                            showSessionSummary = false
                            isFlipped = false
                            suggestedRating = null
                            if (isFlashcardsPlugged) {
                                bridge.onSetDifficult(snap.previousCard.id, snap.wasDifficult)
                            }
                            val receipt = snap.receipt
                            if (receipt != null) {
                                coroutineScope.launch { bridge.onUndoFsrsReview(receipt) }
                            } else {
                                pendingUndoCardId = snap.previousCard.id
                            }
                            undoSnapshot = null
                        },
                        modifier = Modifier
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("btn_fsrs_undo")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.flashcard_undo_action),
                            fontFamily = uiFont,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent
                        )
                    }
                }
            }
        }

        if (effectiveMode == FSRSStudyMode.SURVIVAL && !isFlipped && activeCard != null) {
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { survivalTimerSec / 5f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(MaterialTheme.shapes.extraSmall),
                color = if (survivalTimerSec <= 2) colors.warning else colors.accent,
                trackColor = colors.border
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 3. Card Interativo 3D com Física de Virada (Flip Card)
        if (activeCard != null) {
            val isCardFav = favoritesSet.contains(activeCard.id) || favoritesSet.contains(activeCard.lemma.lowercase())
            val isCardDiff = difficultSet.contains(activeCard.id) || difficultSet.contains(activeCard.lemma.lowercase())

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 270.dp)
                    .graphicsLayer {
                        rotationY = cardRotation
                        cameraDistance = 14f * density
                    }
                    .bouncingClickable {
                        LexiHaptics.perform(view, HapticStyle.LIGHT, hapticsEnabled)
                        isFlipped = !isFlipped
                    }
                    .testTag("fsrs_interactive_flashcard"),
                color = if (isFlipped) tokens.surfaceTranslucent else colors.card.copy(alpha = if (theme.isDark) 0.84f else 0.88f),
                border = BorderStroke(
                    1.25.dp,
                    lexiVolumetricGlassBorder(
                        theme = theme,
                        baseBorderColor = if (isFlipped) colors.accent else tokens.cardElevatedBorder
                    )
                ),
                shadowElevation = tokens.elevationCard,
                shape = MaterialTheme.shapes.large
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 270.dp)
                        .lexiWaterMeniscus(theme = theme, meniscusColor = tokens.meniscusHighlight),
                    contentAlignment = Alignment.Center
                ) {
                    // Barra de status superior do card (Difícil / Leech + Favorito + Menu ⋯ C5)
                    val isLeechCard = FlashcardAdaptiveEngine.isLeech(activeCard.lapses)
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .graphicsLayer { if (cardRotation > 90f) rotationY = 180f },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isCardDiff) {
                                Surface(
                                    color = colors.warningSoft,
                                    shape = MaterialTheme.shapes.extraSmall,
                                    border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        text = "⚠️ Difícil",
                                        fontFamily = uiFont,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.warning,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (isLeechCard) {
                                Surface(
                                    color = colors.warningSoft,
                                    shape = MaterialTheme.shapes.extraSmall,
                                    border = BorderStroke(1.dp, colors.warning),
                                    modifier = Modifier.testTag("fsrs_leech_badge")
                                ) {
                                    Text(
                                        text = stringResource(R.string.flashcard_leech_badge, activeCard.lapses),
                                        fontFamily = uiFont,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.warning,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (activeCard.sourceOrigin.isNotBlank() && activeCard.sourceOrigin != "DOCUMENT") {
                                Surface(
                                    color = colors.accentSoft,
                                    shape = MaterialTheme.shapes.extraSmall
                                ) {
                                    Text(
                                        text = activeCard.sourceOrigin,
                                        fontFamily = uiFont,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.accent,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { bridge.onToggleFavorite(activeCard.id) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .bounceClick()
                            ) {
                                Icon(
                                    imageVector = if (isCardFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favoritar",
                                    tint = if (isCardFav) LocalLexiTokens.current.favorite else colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { showCardMenu = true },
                                    modifier = Modifier
                                        .size(tokens.touchTargetMin)
                                        .testTag("fsrs_card_menu_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreVert,
                                        contentDescription = stringResource(R.string.flashcard_menu_desc),
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showCardMenu,
                                    onDismissRequest = { showCardMenu = false }
                                ) {
                                    if (activeCard.isSuspended) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.flashcard_action_reactivate)) },
                                            onClick = {
                                                showCardMenu = false
                                                cardsDeck = cardsDeck.map {
                                                    if (it.id == activeCard.id) it.copy(isSuspended = false) else it
                                                }
                                                bridge.onSuspendCard(activeCard.id, false)
                                            },
                                            modifier = Modifier.testTag("fsrs_menu_reactivate")
                                        )
                                    } else {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.flashcard_action_suspend)) },
                                            onClick = {
                                                showCardMenu = false
                                                cardsDeck = cardsDeck.map {
                                                    if (it.id == activeCard.id) it.copy(isSuspended = true) else it
                                                }
                                                bridge.onSuspendCard(activeCard.id, true)
                                                isFlipped = false
                                            },
                                            modifier = Modifier.testTag("fsrs_menu_suspend")
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.flashcard_action_bury)) },
                                        onClick = {
                                            showCardMenu = false
                                            cardsDeck = cardsDeck.map {
                                                if (it.id == activeCard.id) it.copy(buriedUntilEpochDay = todayEpochDay) else it
                                            }
                                            bridge.onBuryCardToday(activeCard.id)
                                            isFlipped = false
                                        },
                                        modifier = Modifier.testTag("fsrs_menu_bury")
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.flashcard_action_ignore)) },
                                        onClick = {
                                            showCardMenu = false
                                            cardsDeck = cardsDeck.map {
                                                if (it.id == activeCard.id) it.copy(isIgnored = true) else it
                                            }
                                            bridge.onIgnoreCard(activeCard.id, true)
                                            isFlipped = false
                                        },
                                        modifier = Modifier.testTag("fsrs_menu_ignore")
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.flashcard_action_edit)) },
                                        onClick = {
                                            showCardMenu = false
                                            editingCard = activeCard
                                        },
                                        modifier = Modifier.testTag("fsrs_menu_edit")
                                    )
                                }
                            }
                        }
                    }

                    if (cardRotation > 90f) {
                    // FACE TRASEIRA (Tradução, Contexto do Texto Original, Frase de Exemplo)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { rotationY = 180f }
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Tradução & Contexto:",
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = activeCard.translation,
                            fontFamily = serifFont,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = colors.card,
                            shape = MaterialTheme.shapes.extraSmall,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "“${activeCard.exampleSentence}”",
                                        fontFamily = serifFont,
                                        style = MaterialTheme.typography.chipLabel,
                                        color = colors.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (activeCard.exampleSentence.isNotBlank()) {
                                        TtsPlayButton(
                                            textToSpeak = activeCard.exampleSentence,
                                            theme = theme,
                                            onSpeak = bridge.onSpeakText,
                                            onPrefetch = bridge.onPrefetchAudio,
                                            prefetchKey = "${activeCard.id}_back_example",
                                            contentDescription = stringResource(R.string.flashcard_listen_example),
                                            testTagValue = "fsrs_back_example_tts_btn"
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = activeCard.exampleTranslation,
                                    fontFamily = uiFont,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        TtsPlayButton(
                            textToSpeak = activeCard.lemma,
                            theme = theme,
                            onSpeak = bridge.onSpeakText,
                            onPrefetch = bridge.onPrefetchAudio,
                            prefetchKey = "${activeCard.id}_back_lemma",
                            label = stringResource(
                                R.string.flashcard_listen_term,
                                LanguageCatalog.nameOf(bridge.activeTargetLanguage)
                            ),
                            contentDescription = stringResource(
                                R.string.flashcard_listen_term,
                                LanguageCatalog.nameOf(bridge.activeTargetLanguage)
                            ),
                            testTagValue = "fsrs_back_lemma_tts_btn"
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LexiActionButton(
                            text = stringResource(R.string.shadowing_repeat_phrase),
                            onClick = {
                                shadowingTargetPhrase = activeCard.exampleSentence.ifBlank { activeCard.lemma }
                            },
                            theme = theme,
                            outlined = true,
                            compact = true,
                            modifier = Modifier
                                .heightIn(min = tokens.touchTargetMin)
                                .testTag("fsrs_shadowing_btn")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "📖 Origem: ${activeCard.culturalNote}",
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            lineHeight = 15.sp
                        )
                    }
                } else {
                    // FACE FRONTAL (Varia de acordo com o modo de estudo ativo)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 48.dp, bottom = 68.dp, start = 18.dp, end = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        when (effectiveMode) {
                            FSRSStudyMode.NORMAL -> {
                                Text(
                                    text = activeCard.lemma,
                                    fontFamily = serifFont,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    color = colors.accentSoft,
                                    shape = MaterialTheme.shapes.extraSmall,
                                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.25f))
                                ) {
                                    Text(
                                        text = "${activeCard.pos} • ${activeCard.ipa}",
                                        fontFamily = monoFont,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.accent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            FSRSStudyMode.REVERSE -> {
                                Text(
                                    text = activeCard.translation,
                                    fontFamily = serifFont,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(
                                        R.string.flashcard_reverse_prompt,
                                        LanguageCatalog.nameOf(bridge.activeTargetLanguage)
                                    ),
                                    fontFamily = uiFont,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary
                                )
                            }
                            FSRSStudyMode.CONTEXT -> {
                                val cloze = activeCard.exampleSentence.replace(
                                    Regex("\\b${Regex.escape(activeCard.lemma)}\\b", RegexOption.IGNORE_CASE),
                                    "[ _____ ]"
                                )
                                Text(
                                    text = "“$cloze”",
                                    fontFamily = serifFont,
                                    style = MaterialTheme.typography.chatBody,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    lineHeight = 21.sp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Dica: ${activeCard.translation}",
                                    fontFamily = uiFont,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accent
                                )
                            }
                            FSRSStudyMode.LISTENING -> {
                                Text(
                                    text = "🎧 Modo Escuta",
                                    fontFamily = uiFont,
                                    style = MaterialTheme.typography.chipLabel,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accent
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                IconButton(
                                    onClick = { bridge.onSpeakText(activeCard.lemma) },
                                    modifier = Modifier
                                        .size(tokens.touchTargetMin)
                                        .clip(CircleShape)
                                        .background(colors.accentSoft)
                                        .intentPrefetch(key = activeCard.id) {
                                            bridge.onPrefetchAudio(activeCard.lemma)
                                        }
                                        .bounceClick()
                                        .testTag("btn_fsrs_listening_speak")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Ouvir pronúncia",
                                        tint = colors.accent,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Toque para ouvir e adivinhe a palavra aprendida",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = uiFont,
                                        fontSize = 11.sp
                                    ),
                                    color = colors.textSecondary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                TextButton(
                                    onClick = {
                                        suggestedRating = FlashcardAdaptiveEngine.suggestedRatingForTimeoutOrError()
                                        isFlipped = true
                                    },
                                    modifier = Modifier
                                        .heightIn(min = tokens.touchTargetMin)
                                        .testTag("btn_fsrs_listening_could_not_hear")
                                ) {
                                    Text(
                                        text = "Não reconheci o áudio",
                                        fontFamily = uiFont,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.warning,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            FSRSStudyMode.SPELLING, FSRSStudyMode.MIXED -> {
                                Text(
                                    text = "Tradução: ${activeCard.translation}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = serifFont,
                                        fontSize = 16.sp
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = spellingInput,
                                    onValueChange = {
                                        spellingInput = it
                                        spellingEvaluation = null
                                    },
                                    placeholder = { Text("Digite a grafia correta...", style = MaterialTheme.typography.bodySmall) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(tokens.radiusSmall),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = colors.accent,
                                        unfocusedBorderColor = colors.border,
                                        focusedTextColor = colors.textPrimary,
                                        unfocusedTextColor = colors.textPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth(0.85f)
                                        .testTag("fsrs_spelling_input")
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                LexiActionButton(
                                    text = "Validar Escrita",
                                    onClick = {
                                        val eval = FlashcardAdaptiveEngine.evaluateSpellingAttempt(
                                            expected = activeCard.lemma,
                                            input = spellingInput
                                        )
                                        spellingEvaluation = eval
                                        suggestedRating = eval.suggestedRating
                                        isFlipped = true
                                    },
                                    theme = theme,
                                    emphasis = ActionEmphasis.PRIMARY,
                                    compact = true,
                                    modifier = Modifier.testTag("btn_fsrs_validate_spelling")
                                )
                                val evalNow = spellingEvaluation
                                if (!isFlipped && evalNow != null && evalNow.verdict != SpellingVerdict.EXACT) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Surface(
                                        color = colors.warningSoft,
                                        shape = MaterialTheme.shapes.extraSmall,
                                        modifier = Modifier.testTag(
                                            if (evalNow.verdict == SpellingVerdict.ALMOST) "fsrs_spelling_almost_badge"
                                            else "fsrs_spelling_wrong_badge"
                                        )
                                    ) {
                                        Text(
                                            text = if (evalNow.verdict == SpellingVerdict.ALMOST) {
                                                stringResource(R.string.flashcard_spelling_almost)
                                            } else {
                                                "Incorreto. Revise a grafia."
                                            },
                                            color = colors.warning,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = uiFont,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            FSRSStudyMode.SURVIVAL -> {
                                Text(
                                    text = activeCard.lemma,
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Tempo restando: ${survivalTimerSec}s",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = monoFont,
                                        fontSize = 14.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = if (survivalTimerSec <= 2) colors.warning else colors.accent
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Toque no card para virar e conferir",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = uiFont),
                            color = colors.textSecondary
                        )
                    }
                }
                if (cardRotation <= 90f && (effectiveMode == FSRSStudyMode.NORMAL || effectiveMode == FSRSStudyMode.SURVIVAL)) {
                    TtsPlayButton(
                        textToSpeak = activeCard.lemma,
                        theme = theme,
                        onSpeak = bridge.onSpeakText,
                        onPrefetch = bridge.onPrefetchAudio,
                        prefetchKey = "${activeCard.id}_front_${effectiveMode.name.lowercase()}",
                        label = stringResource(
                            R.string.flashcard_listen_term,
                            LanguageCatalog.nameOf(bridge.activeTargetLanguage)
                        ),
                        contentDescription = stringResource(
                            R.string.flashcard_listen_term,
                            LanguageCatalog.nameOf(bridge.activeTargetLanguage)
                        ),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp),
                        testTagValue = "fsrs_front_tts_btn"
                    )
                }
            } // Fim do Box
        } // Fim do Card

        Spacer(modifier = Modifier.height(12.dp))

        // 4. Botões de Avaliação FSRS-4.5 (1-Protagonista em "3·Bom" + Fila Otimista Frame 0 + C1 Undo)
        val dispatchOptimisticReview = { rating: FSRSRating ->
            val cardSnapshot = activeCard
            val wasDiffBefore = difficultSet.contains(cardSnapshot.id) ||
                difficultSet.contains(cardSnapshot.lemma.lowercase())
            if (optimisticQueue.tryAdvance(cardSnapshot.id)) {
                if (rating == FSRSRating.AGAIN) {
                    LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                    survivalStreak = 0
                } else if (rating == FSRSRating.EASY) {
                    LexiHaptics.perform(view, HapticStyle.SUCCESS, hapticsEnabled)
                    survivalStreak++
                } else {
                    LexiHaptics.perform(view, HapticStyle.LIGHT, hapticsEnabled)
                    if (rating == FSRSRating.GOOD) survivalStreak++
                }
                val updated = FSRS.review(
                    card = cardSnapshot,
                    rating = rating,
                    desiredRetention = studyPrefs.desiredRetention
                )
                cardsDeck = cardsDeck.map { if (it.id == updated.id) updated else it }
                sessionReviewedCount++
                if (rating != FSRSRating.AGAIN) sessionCorrectCount++
                if (rating == FSRSRating.AGAIN || rating == FSRSRating.HARD) {
                    sessionHardestCards = (listOf(updated) + sessionHardestCards.filter { it.id != updated.id })
                        .sortedByDescending { it.lapses * 10.0 + it.difficulty }
                        .take(5)
                }
                sessionReviewedLemmas = sessionReviewedLemmas + cardSnapshot.lemma.trim().lowercase()
                undoSnapshot = FsrsUndoSnapshot(
                    previousCard = cardSnapshot,
                    wasDifficult = wasDiffBefore,
                    receipt = null
                )
                currentCardIndex = 0
                isFlipped = false
                suggestedRating = null
                spellingInput = ""
                spellingEvaluation = null
                leechFeedback = null

                bridge.onReviewLemmaOptimisticInMode(
                    cardSnapshot.id,
                    rating,
                    effectiveMode.name,
                    {
                        optimisticQueue.markSettled(cardSnapshot.id)
                        val latestReceipt = bridge.lastReviewReceiptState.value
                        if (latestReceipt != null && latestReceipt.lemmaId == cardSnapshot.id) {
                            if (pendingUndoCardId == cardSnapshot.id) {
                                pendingUndoCardId = null
                                coroutineScope.launch { bridge.onUndoFsrsReview(latestReceipt) }
                            } else {
                                undoSnapshot = undoSnapshot?.copy(receipt = latestReceipt)
                            }
                        }
                    },
                    { err ->
                        optimisticQueue.rollback(cardSnapshot.id)
                        if (pendingUndoCardId == cardSnapshot.id) {
                            pendingUndoCardId = null
                        }
                        undoSnapshot = null
                        AppErrorReporter.report(
                            domain = ErrorDomain.PLUGIN_WORKSPACE,
                            code = "ERR-PLUGIN-FSRS-REVIEW",
                            operation = "FSRSFlashcardsWorkspace.reviewOptimistic",
                            throwable = err,
                            userMessage = "Falha ao salvar revisão do card '${cardSnapshot.lemma}'."
                        )
                    }
                )
                // PL5: só marca como difícil; nunca desmarca automaticamente (preserva a marcação manual).
                if (isFlashcardsPlugged && (rating == FSRSRating.AGAIN || rating == FSRSRating.HARD)) {
                    bridge.onSetDifficult(cardSnapshot.id, true)
                }
                if (optimisticQueue.filterVisible(filteredCards) { it.id }.isEmpty()) {
                    showSessionSummary = true
                }
            }
        }
        if (activeCard.isSuspended) {
            LexiActionButton(
                text = stringResource(R.string.flashcard_action_reactivate),
                onClick = {
                    cardsDeck = cardsDeck.map {
                        if (it.id == activeCard.id) it.copy(isSuspended = false) else it
                    }
                    bridge.onSuspendCard(activeCard.id, false)
                },
                theme = theme,
                emphasis = ActionEmphasis.PRIMARY,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = tokens.touchTargetMin)
                    .testTag("btn_fsrs_reactivate")
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        if (!isFlipped) {
            LexiActionButton(
                text = stringResource(R.string.flashcard_show_answer),
                onClick = { isFlipped = true },
                theme = theme,
                emphasis = ActionEmphasis.PRIMARY,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = tokens.touchTargetMin)
                    .testTag("btn_fsrs_show_answer")
            )
        } else {
            val evalBack = spellingEvaluation
            if (effectiveMode == FSRSStudyMode.SPELLING && evalBack != null && evalBack.verdict != SpellingVerdict.EXACT) {
                Surface(
                    color = colors.warningSoft,
                    shape = RoundedCornerShape(tokens.radiusSmall),
                    modifier = Modifier
                        .padding(bottom = 6.dp)
                        .testTag(
                            if (evalBack.verdict == SpellingVerdict.ALMOST) "fsrs_spelling_almost_badge"
                            else "fsrs_spelling_wrong_badge"
                        )
                ) {
                    Text(
                        text = if (evalBack.verdict == SpellingVerdict.ALMOST) {
                            stringResource(R.string.flashcard_spelling_almost)
                        } else {
                            "Incorreto. Revise a grafia."
                        },
                        color = colors.warning,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = uiFont,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            suggestedRating?.let { sugg ->
                val suggLabel = when (sugg) {
                    FSRSRating.AGAIN -> stringResource(R.string.srs_btn_again)
                    FSRSRating.HARD -> stringResource(R.string.srs_btn_hard)
                    FSRSRating.GOOD -> stringResource(R.string.srs_btn_good)
                    FSRSRating.EASY -> stringResource(R.string.srs_btn_easy)
                }
                Text(
                    text = stringResource(R.string.flashcard_suggested_rating_hint, suggLabel),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = uiFont, fontWeight = FontWeight.SemiBold),
                    color = colors.accent,
                    modifier = Modifier
                        .padding(bottom = 6.dp)
                        .testTag("fsrs_suggested_rating_hint")
                )
            }
            SrsRatingBar(
                card = activeCard,
                theme = theme,
                onSelectRating = dispatchOptimisticReview,
                suggestedRating = suggestedRating,
                desiredRetention = studyPrefs.desiredRetention,
                tagForRating = { rating -> "btn_fsrs_${rating.name.lowercase()}" }
            )
        }

            // Bloco C6: Ações de recuperação Leech (lapses >= 8)
            if (FlashcardAdaptiveEngine.isLeech(activeCard.lapses)) {
                Spacer(modifier = Modifier.height(10.dp))
                LexiSurfaceCard(
                    theme = theme,
                    cornerRadius = tokens.radiusMedium,
                    contentPadding = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fsrs_leech_recovery_card")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.flashcard_leech_badge, activeCard.lapses),
                            fontFamily = uiFont,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.warning
                        )
                        if (activeCard.mnemonicText.isNotBlank()) {
                            Text(
                                text = "Mnemônico: ${activeCard.mnemonicText}",
                                fontFamily = serifFont,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.testTag("fsrs_leech_mnemonic_text")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LexiActionButton(
                                text = stringResource(R.string.flashcard_leech_mnemonic),
                                onClick = {
                                    if (!isGeneratingLeechAi) {
                                        isGeneratingLeechAi = true
                                        coroutineScope.launch {
                                            try {
                                                val generated = bridge.onGenerateLeechMnemonic(
                                                    activeCard.lemma,
                                                    activeCard.translation,
                                                    bridge.activeTargetLanguage
                                                )
                                                if (!generated.isNullOrBlank()) {
                                                    cardsDeck = cardsDeck.map {
                                                        if (it.id == activeCard.id) it.copy(mnemonicText = generated) else it
                                                    }
                                                    bridge.onSaveMnemonic(activeCard.id, generated)
                                                    leechFeedback = "Mnemônico salvo no card."
                                                }
                                            } catch (ce: kotlinx.coroutines.CancellationException) {
                                                throw ce
                                            } catch (_: Exception) {
                                                leechFeedback = "Não foi possível gerar o mnemônico agora."
                                            } finally {
                                                isGeneratingLeechAi = false
                                            }
                                        }
                                    }
                                },
                                theme = theme,
                                emphasis = ActionEmphasis.SECONDARY,
                                compact = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("btn_fsrs_leech_mnemonic")
                            )
                            LexiActionButton(
                                text = stringResource(R.string.flashcard_leech_new_example),
                                onClick = {
                                    if (!isGeneratingLeechAi) {
                                        isGeneratingLeechAi = true
                                        coroutineScope.launch {
                                            try {
                                                val generated = bridge.onGenerateLeechExample(
                                                    activeCard.lemma,
                                                    activeCard.translation,
                                                    bridge.activeTargetLanguage
                                                )
                                                if (!generated.isNullOrBlank()) {
                                                    cardsDeck = cardsDeck.map {
                                                        if (it.id == activeCard.id) it.copy(exampleSentence = generated) else it
                                                    }
                                                    bridge.onEditCardContent(activeCard.id, activeCard.translation, generated)
                                                    leechFeedback = "Nova frase de exemplo aplicada."
                                                }
                                            } catch (ce: kotlinx.coroutines.CancellationException) {
                                                throw ce
                                            } catch (_: Exception) {
                                                leechFeedback = "Não foi possível gerar nova frase agora."
                                            } finally {
                                                isGeneratingLeechAi = false
                                            }
                                        }
                                    }
                                },
                                theme = theme,
                                emphasis = ActionEmphasis.SECONDARY,
                                compact = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("btn_fsrs_leech_example")
                            )
                        }
                        leechFeedback?.let { msg ->
                            Text(
                                text = msg,
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Ponte 1 toque FSRS -> Conversa IA (ADR 0016 + C16 retorno)
            LexiActionButton(
                text = "Praticar '${activeCard.lemma}' no Chat",
                icon = Icons.Default.AutoAwesome,
                onClick = { bridge.onPracticeCardInChatWithReturn(activeCard.id, activeCard.lemma) },
                theme = theme,
                emphasis = ActionEmphasis.SECONDARY,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fsrs_practice_in_chat_btn")
            )

            Spacer(modifier = Modifier.height(14.dp))

            // 5. GAVETAS EXPANSÍVEIS (Expandable Drawers) com Informações Extras
            // Gaveta 1: Métricas de Memória FSRS 4.5 & Curva de Ebbinghaus
            LexiExpandableDrawer(
                title = "Parâmetros FSRS-4.5 & Curva de Esquecimento",
                subtitle = "Matemática adaptativa de retenção de memória",
                icon = Icons.Default.Psychology,
                badgeText = "S=${activeCard.stability}d",
                theme = theme
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Estabilidade (S)", style = MaterialTheme.typography.labelSmall.copy(fontFamily = uiFont, fontSize = 11.sp), color = colors.textSecondary)
                            Text("${activeCard.stability} dias", style = MaterialTheme.typography.labelLarge.copy(fontFamily = monoFont, fontFeatureSettings = "tnum"), color = colors.textPrimary)
                        }
                        Column {
                            Text("Dificuldade (D)", style = MaterialTheme.typography.labelSmall.copy(fontFamily = uiFont, fontSize = 11.sp), color = colors.textSecondary)
                            Text("${activeCard.difficulty} / 10", style = MaterialTheme.typography.labelLarge.copy(fontFamily = monoFont, fontFeatureSettings = "tnum"), color = colors.warning)
                        }
                        Column {
                            Text("Retrievability (R)", style = MaterialTheme.typography.labelSmall.copy(fontFamily = uiFont, fontSize = 11.sp), color = colors.textSecondary)
                            Text("${(activeCard.retrievability * 100).toInt()}%", style = MaterialTheme.typography.labelLarge.copy(fontFamily = monoFont, fontFeatureSettings = "tnum"), color = colors.accent)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Fórmula Ebbinghaus: R = (1 + 0.2345 · t / S)^(-0.5). O FSRS recalcula o intervalo ótimo individual de cada palavra estudada.",
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        lineHeight = 15.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Gaveta 2: Contexto Lexical & Frequência no Documento
            LexiExpandableDrawer(
                title = "Contexto no Documento Original",
                subtitle = "Como esta palavra apareceu no texto estudado",
                icon = Icons.AutoMirrored.Filled.MenuBook,
                badgeText = activeCard.deckTag,
                theme = theme
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Frase registrada:",
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "“${activeCard.exampleSentence}”",
                        fontFamily = serifFont,
                        style = MaterialTheme.typography.chipLabel,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Lema: ${activeCard.lemma} | Classe: ${activeCard.pos} | Repetições acumuladas: ${activeCard.reps}",
                        fontFamily = monoFont,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Gaveta 3 (C7): Estatísticas, Heatmap, Previsão 7d & Retenção real vs desejada
            LexiExpandableDrawer(
                title = stringResource(R.string.flashcard_stats_title),
                subtitle = stringResource(
                    R.string.flashcard_stats_retention,
                    (stats.realRetention * 100).roundToInt(),
                    (stats.desiredRetention * 100).roundToInt()
                ),
                icon = Icons.Default.Psychology,
                badgeText = "${stats.currentStreakDays}d",
                theme = theme
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fsrs_stats_panel"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(
                            R.string.flashcard_stats_counts,
                            stats.newCount,
                            stats.learningCount,
                            stats.reviewCount
                        ),
                        fontFamily = monoFont,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.flashcard_stats_heatmap),
                        fontFamily = uiFont,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val heatmapCounts: List<Int> = stats.heatmapByDay.values.toList().takeLast(14)
                        heatmapCounts.forEach { count: Int ->
                            val cellColor = when {
                                count <= 0 -> colors.surface
                                count < 5 -> colors.accentSoft
                                else -> colors.accent
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(12.dp)
                                    .clip(MaterialTheme.shapes.extraSmall)
                                    .background(cellColor)
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.flashcard_stats_forecast) +
                            ": " + stats.forecastNext7Days.joinToString(" · "),
                        fontFamily = monoFont,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }
        } else if (sessionReviewedCount > 0 && showSessionSummary) {
            val elapsedSec = ((System.currentTimeMillis() - sessionStartMs) / 1000L).coerceAtLeast(1L).toInt()
            val accuracyPct = ((sessionCorrectCount * 100.0) / sessionReviewedCount).roundToInt().coerceIn(0, 100)
            Spacer(modifier = Modifier.height(16.dp))
            LexiSurfaceCard(
                theme = theme,
                cornerRadius = tokens.radiusMedium,
                contentPadding = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fsrs_session_summary_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.flashcard_summary_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = serifFont, fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.flashcard_summary_accuracy, accuracyPct) + " · " +
                            stringResource(R.string.flashcard_summary_time, elapsedSec) + " · " +
                            stringResource(R.string.flashcard_summary_streak, stats.currentStreakDays),
                        fontFamily = monoFont,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accent
                    )
                    if (sessionHardestCards.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.flashcard_summary_hardest),
                            fontFamily = uiFont,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary
                        )
                        sessionHardestCards.take(5).forEach { hardCard ->
                            Text(
                                text = "• ${hardCard.lemma} — ${hardCard.translation}",
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                    LexiActionButton(
                        text = stringResource(R.string.flashcard_summary_restart),
                        onClick = {
                            showSessionSummary = false
                            sessionReviewedCount = 0
                            sessionCorrectCount = 0
                            sessionHardestCards = emptyList()
                            sessionStartMs = System.currentTimeMillis()
                            currentCardIndex = 0
                        },
                        theme = theme,
                        emphasis = ActionEmphasis.PRIMARY,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("btn_fsrs_summary_restart")
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(16.dp))
            LexiEmptyState(
                icon = Icons.Default.Psychology,
                title = stringResource(R.string.flashcard_due_empty_title),
                description = "Todos os cartões deste filtro estão em dia.",
                theme = theme,
                actions = {
                    LexiActionButton(
                        text = "Ver todas as cartas",
                        onClick = {
                            selectedDeckFilter = "Todas"
                            currentCardIndex = 0
                        },
                        theme = theme
                    )
                }
            )
        }

        shadowingTargetPhrase?.let { phrase ->
            com.example.ui.components.ShadowingPracticeDialog(
                referenceText = phrase,
                targetLanguageCode = bridge.activeTargetLanguage,
                theme = theme,
                onSpeakReference = bridge.onSpeakText,
                onDismiss = { shadowingTargetPhrase = null }
            )
        }
    }
}

/**
 * Empty State contextual caso o usuário ainda não tenha palavras no banco de dados.
 */
@Composable
private fun FlashcardsEmptyState(
    theme: ThemeConfig,
    onPasteClick: () -> Unit,
    hasSample: Boolean = true,
    onLoadSampleClick: () -> Unit
) {
    val colors = theme.colors
    val uiFont = LexiFonts.Ui
    val serifFont = LexiFonts.Reading

    LexiSurfaceCard(
        theme = theme,
        translucent = true,
        cornerRadius = 16.dp,
        contentPadding = 24.dp,
        modifier = Modifier.padding(vertical = 24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = colors.accentSoft,
                shape = CircleShape,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Nenhum vocabulário ativo",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Os flashcards FSRS operam exclusivamente com base nas palavras e frases extraídas dos documentos ou textos que você estuda!",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))

            LexiActionButton(
                text = "Colar Texto para Aprender",
                icon = Icons.Default.ContentPaste,
                onClick = onPasteClick,
                theme = theme,
                emphasis = ActionEmphasis.PRIMARY,
                modifier = Modifier.fillMaxWidth()
            )

            if (hasSample) {
                Spacer(modifier = Modifier.height(10.dp))

                LexiActionButton(
                    text = "Carregar Documento de Amostra",
                    icon = Icons.Default.AutoAwesome,
                    onClick = onLoadSampleClick,
                    theme = theme,
                    emphasis = ActionEmphasis.SECONDARY,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Converte um LemmaItem aprendido do documento do usuário em um FSRSCard.
 */
private fun LemmaItem.toFSRSCard(languageCode: String? = null): FSRSCard {
    val stab = if (stability > 0.0) {
        stability
    } else {
        when (retentionState) {
            0 -> 1.0
            1 -> 2.4
            2 -> 4.8
            3 -> 9.6
            4 -> 20.0
            else -> 45.0
        }
    }
    val diff = if (difficulty > 0.0) difficulty else (10.0 - (globalUtility / 10.0)).coerceIn(1.0, 9.0)
    val now = System.currentTimeMillis()
    val elapsedDays = if (lastReviewAt > 0L && now > lastReviewAt) {
        (now - lastReviewAt) / 86_400_000.0
    } else {
        0.0
    }
    val realRetrievability = if (repetitions > 0) {
        FSRS.retrievability(elapsedDays, stab)
    } else {
        0.9
    }
    return FSRSCard(
        id = id,
        lemma = lemma,
        translation = translation,
        pos = pos.ifBlank { LanguageCatalog.guessPosFor(lemma, languageCode) },
        ipa = LanguageCatalog.approximateIpaFor(languageCode, lemma),
        exampleSentence = exampleSentence.ifBlank { "Termo em estudo: $lemma." },
        exampleTranslation = "Frase do documento estudado.",
        culturalNote = "Frequência: ${textShare}% | Prioridade: $priorityScore | Categoria: ${tier.name}",
        templeNumber = (priorityScore / 20.0).roundToInt().coerceIn(1, 5),
        deckTag = if (tier == Tier.ESSENTIAL) "Essenciais (80/20)" else "Nicho / Detalhes",
        stability = (stab * 10.0).roundToInt() / 10.0,
        difficulty = (diff * 10.0).roundToInt() / 10.0,
        retrievability = realRetrievability,
        reps = repetitions,
        lapses = lapses,
        lastReview = lastReviewAt,
        nextReview = dueAt,
        isSuspended = isSuspended,
        buriedUntilEpochDay = buriedUntilEpochDay,
        isIgnored = isIgnored,
        mnemonicText = mnemonicText,
        sourceOrigin = sourceOrigin,
        documentoId = documentoId
    )
}
