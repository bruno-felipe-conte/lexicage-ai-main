package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.language.LanguageCatalog
import com.example.data.AppLanguage
import com.example.data.I18n
import com.example.data.local.DailyRetentionSnapshot
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.model.Tier
import com.example.ui.components.ActionEmphasis
import com.example.ui.components.ImportTextDialog
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiEmptyState
import com.example.ui.components.LexiGlassModalContainer
import com.example.ui.components.LexiPillBadge
import com.example.ui.components.LexiSegmentedControl
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.components.horizontalEdgeFade
import com.example.ui.theme.LexiFonts
import com.example.ui.lexico.PalaceWordDetailDialogModular
import com.example.ui.lexico.palaceContentItems
import com.example.ui.lexico.quickReviewBannerItem
import com.example.ui.perf.intentPrefetch
import com.example.ui.perf.rememberOptimisticQueueController
import com.example.ui.perf.rememberProgressiveWindowSize
import com.example.ui.screens.LexicalCageEvolutionChart
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import com.example.ui.theme.gentlePulse

enum class LexicoFilter {
    DAILY_5,
    ESSENTIALS,
    NICHE,
    ALL,
    MASTERED
}

@Composable
fun LexicoScreen(
    lemmas: List<LemmaItem>,
    dailySlots: List<LemmaItem>,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onSpeakText: (String) -> Unit,
    onConfirmReviewSuccess: (String) -> Unit,
    onConfirmReviewForgot: (String) -> Unit,
    onMarkMastered: (String) -> Unit,
    onRestoreLemma: (String) -> Unit,
    targetLanguageCode: String? = null,
    onGoToSettings: () -> Unit = {},
    dailyEvolutionSnapshots: List<DailyRetentionSnapshot> = emptyList(),
    onPickFile: () -> Unit = {},
    onOpenAddContent: (() -> Unit)? = null,
    onLoadSampleDocument: () -> Unit = {},
    onPasteText: (title: String, text: String) -> Unit = { _, _ -> },
    onPracticeWordInChat: (String) -> Unit = {},
    onConfirmReviewEasy: (String) -> Unit = onConfirmReviewSuccess,
    activeDocumentName: String = "",
    learnedWordsCount: Int = 0,
    studyRhythm: com.example.data.StudyRhythmSnapshot = com.example.data.StudyRhythmSnapshot(),
    onUpdateDailyWordGoal: (Int) -> Unit = {},
    onPrefetchAudio: (String) -> Unit = {},
    onReviewLemmaOptimistic: ((String, com.example.model.FSRSRating, () -> Unit, (Throwable) -> Unit) -> Unit)? = null,
    onOpenEnrichedWordCard: ((LemmaItem) -> Unit)? = null,
    dailySessionState: com.example.core.study.DailySessionState = com.example.core.study.DailySessionState(),
    onStartOrResumeDailySession: () -> Unit = {},
    onSkipDailySessionStep: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val typo = MaterialTheme.typography
    val onAccentTextColor = if (theme.isDark) colors.background else Color.White

    var viewMode by rememberSaveable { mutableStateOf(0) } // 0 = Lista & Pareto, 1 = Palácio da Memória
    var selectedPalaceRoom by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedPalaceLemmaId by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf(searchQuery) }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            debouncedQuery = ""
        } else {
            delay(300)
            debouncedQuery = searchQuery
        }
    }

    var selectedFilter by rememberSaveable { mutableStateOf(LexicoFilter.DAILY_5) }
    var expandedLemmaId by rememberSaveable { mutableStateOf<String?>(null) }
    var showEvolutionChart by rememberSaveable { mutableStateOf(false) }
    var reengagementDismissed by rememberSaveable { mutableStateOf(false) }

    val journeyRecommendation = remember(
        lemmas,
        dailySlots,
        learnedWordsCount,
        activeDocumentName,
        currentLanguage
    ) {
        DailyJourneyRecommender.recommend(
            lemmas = lemmas,
            dailySlots = dailySlots,
            learnedWordsCount = learnedWordsCount,
            activeDocumentName = activeDocumentName,
            language = currentLanguage
        )
    }

    val selectedPalaceLemma = remember(selectedPalaceLemmaId, lemmas) {
        selectedPalaceLemmaId?.let { id -> lemmas.firstOrNull { it.id == id } }
    }

    selectedPalaceLemma?.let { palaceLemma ->
        PalaceWordDetailDialogModular(
            item = palaceLemma,
            theme = theme,
            currentLanguage = currentLanguage,
            onDismiss = { selectedPalaceLemmaId = null },
            onSpeak = { onSpeakText(palaceLemma.lemma) },
            onPracticeInChat = {
                val wordToPractice = palaceLemma.lemma
                selectedPalaceLemmaId = null
                onPracticeWordInChat(wordToPractice)
            },
            onOpenEnrichedCard = onOpenEnrichedWordCard?.let { openCard ->
                {
                    selectedPalaceLemmaId = null
                    openCard(palaceLemma)
                }
            },
            onPrefetchAudio = onPrefetchAudio
        )
    }

    // Fila reativa de revisões vencidas (dueAt <= now) + controlador otimista no frame 0 (E41 / RF-81)
    val optimisticReviewQueue = rememberOptimisticQueueController()
    var reviewRollbackNotice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(reviewRollbackNotice) {
        if (reviewRollbackNotice != null) {
            delay(3000)
            reviewRollbackNotice = null
        }
    }
    val reviewItems = remember(lemmas) {
        val now = System.currentTimeMillis()
        val todayEpoch = com.example.flashcards.FlashcardAdaptiveEngine.epochDay(now)
        lemmas
            .filter {
                !it.isSuspended &&
                    !it.isIgnored &&
                    it.buriedUntilEpochDay < todayEpoch &&
                    it.retentionState >= 1 &&
                    it.dueAt <= now
            }
            .sortedWith(compareBy<LemmaItem> { it.dueAt }.thenByDescending { it.priorityScore })
    }
    LaunchedEffect(reviewItems) {
        optimisticReviewQueue.reconcile(reviewItems.mapTo(HashSet(reviewItems.size)) { it.id })
    }
    val visibleReviewItems = remember(reviewItems, optimisticReviewQueue.dismissedIds) {
        optimisticReviewQueue.filterVisible(reviewItems) { it.id }
    }
    val currentReviewItem = visibleReviewItems.firstOrNull()
    val palaceRoomsMap = remember(lemmas) { lemmas.groupBy { it.cefrRoom } }
    val nicheCount = remember(lemmas) { lemmas.count { it.tier == Tier.NICHE && it.retentionState < 3 } }
    val masteredCount = remember(lemmas) { lemmas.count { it.retentionState == 3 } }

    val scheduledNewWords = remember(dailySlots) {
        dailySlots.filter { it.retentionState == 0 }.take(3)
    }
    val scheduledReviewWords = remember(dailySlots) {
        dailySlots.filter { it.retentionState in 1..2 }.take(2)
    }

    // Filtered list with debounced query to prevent Main Thread jank
    val filteredLemmas = remember(lemmas, dailySlots, selectedFilter, debouncedQuery) {
        val baseList = when (selectedFilter) {
            LexicoFilter.DAILY_5 -> dailySlots
            LexicoFilter.ESSENTIALS -> lemmas.filter { it.tier == Tier.ESSENTIAL && it.retentionState < 3 }
            LexicoFilter.NICHE -> lemmas.filter { it.tier == Tier.NICHE && it.retentionState < 3 }
            LexicoFilter.ALL -> lemmas.filter { it.retentionState < 3 }
            LexicoFilter.MASTERED -> lemmas.filter { it.retentionState >= 3 }
        }

        if (debouncedQuery.isBlank()) {
            baseList
        } else {
            val q = debouncedQuery.trim().lowercase()
            baseList.filter { item ->
                item.lemma.lowercase().contains(q) ||
                item.translation.lowercase().contains(q) ||
                item.variations.any { it.form.lowercase().contains(q) }
            }
        }
    }

    val listState = rememberLazyListState()
    val progressiveWindowSize by rememberProgressiveWindowSize(
        totalCount = filteredLemmas.size,
        listState = listState,
        resetKey = Pair(selectedFilter, debouncedQuery)
    )
    val visibleFilteredLemmas = remember(filteredLemmas, progressiveWindowSize) {
        filteredLemmas.take(progressiveWindowSize)
    }
    val coroutineScope = rememberCoroutineScope()
    val readingProgress by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            if (total <= 4) 0f
            else {
                val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                ((lastVisible + 1).toFloat() / total.toFloat()).coerceIn(0f, 1f)
            }
        }
    }
    var showBackToTop by remember { mutableStateOf(false) }
    LaunchedEffect(listState.firstVisibleItemIndex, listState.isScrollInProgress) {
        if (listState.firstVisibleItemIndex >= 8) {
            showBackToTop = true
            if (!listState.isScrollInProgress) {
                delay(3500L)
                showBackToTop = false
            }
        } else {
            showBackToTop = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

        val resolvedTargetLang = LanguageCatalog.normalizeToBcp47(targetLanguageCode)
        if (lemmas.isEmpty() && resolvedTargetLang == null) {
            item(key = "target_language_empty_lexico") {
                com.example.ui.components.TargetLanguageEmptyState(
                    theme = theme,
                    onGoToSettings = onGoToSettings,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        } else if (lemmas.isEmpty()) {
            val langName = LanguageCatalog.nameOf(resolvedTargetLang)
            item(key = "quick_start_onboarding") {
                LexiSurfaceCard(
                    theme = theme,
                    translucent = false,
                    cornerRadius = tokens.radiusLarge,
                    contentPadding = 18.dp,
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .testTag("quick_start_onboarding_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LexiPillBadge(
                            text = "COMEÇO RÁPIDO • 60s",
                            containerColor = colors.accentSoft,
                            contentColor = colors.accent,
                            borderColor = colors.accent.copy(alpha = 0.25f),
                            mono = true
                        )
                        Text(
                            text = I18n.t("empty_lexico_title", currentLanguage),
                            style = typo.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Text(
                            text = I18n.t("empty_lexico_desc", currentLanguage),
                            style = typo.bodyMedium,
                            color = colors.textSecondary
                        )
                        Text(
                            text = "1. Escolha sua meta diária:",
                            style = typo.labelLarge,
                            color = colors.textPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                Triple(3, "Leve", "3/dia"),
                                Triple(5, "Média", "5/dia"),
                                Triple(10, "Intensa", "10/dia")
                            ).forEach { (goal, title, subtitle) ->
                                val selected = studyRhythm.dailyWordGoal == goal
                                Surface(
                                    color = if (selected) colors.accentSoft else colors.background,
                                    shape = RoundedCornerShape(tokens.radiusSmall),
                                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .bouncingClickable { onUpdateDailyWordGoal(goal) }
                                        .testTag("onboarding_goal_chip_$goal")
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = title,
                                            style = typo.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (selected) colors.accent else colors.textPrimary,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = subtitle,
                                            style = typo.labelSmall,
                                            color = if (selected) colors.accent else colors.textSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = "2. Adicione um documento ou texto no Chat em $langName:",
                            style = typo.labelLarge,
                            color = colors.textPrimary
                        )
                        LexiActionButton(
                            text = "Adicionar conteúdo no Chat",
                            icon = Icons.Default.UploadFile,
                            onClick = { onOpenAddContent?.invoke() ?: onPickFile() },
                            theme = theme,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("lexico_empty_add_content_btn")
                        )
                        LexiActionButton(
                            text = androidx.compose.ui.res.stringResource(com.example.R.string.load_sample_doc, langName),
                            icon = Icons.Default.AutoAwesome,
                            onClick = onLoadSampleDocument,
                            theme = theme,
                            outlined = true,
                            compact = true,
                            emphasis = ActionEmphasis.GHOST,
                            contentColor = colors.textSecondary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("lexico_empty_sample_doc_btn")
                        )
                    }
                }
            }
        } else {
            // Card C16: Sessão do Dia encadeada (Revisão -> Conversa com difíceis -> Resumo)
            item(key = "daily_session_card_c16") {
                val isRunning = dailySessionState.step != com.example.core.study.DailySessionStep.IDLE &&
                    dailySessionState.step != com.example.core.study.DailySessionStep.COMPLETED
                val stepLabel = when (dailySessionState.step) {
                    com.example.core.study.DailySessionStep.IDLE ->
                        androidx.compose.ui.res.stringResource(com.example.R.string.lexico_daily_session_subtitle)
                    com.example.core.study.DailySessionStep.REVIEW_DUE ->
                        "Etapa 1/3 · Revisar vencidos (${dailySessionState.reviewedCount} feitos)"
                    com.example.core.study.DailySessionStep.CHAT_PRACTICE ->
                        "Etapa 2/3 · Conversa com alvos difíceis (${dailySessionState.chatTurnsCompleted} turnos)"
                    com.example.core.study.DailySessionStep.SUMMARY_SAVE ->
                        "Etapa 3/3 · Salvar novos cards no resumo"
                    com.example.core.study.DailySessionStep.COMPLETED ->
                        "Sessão de hoje concluída! (${dailySessionState.reviewedCount} revisões, ${dailySessionState.savedCardsCount} cards)"
                }
                LexiSurfaceCard(
                    theme = theme,
                    translucent = true,
                    cornerRadius = tokens.radiusMedium,
                    contentPadding = 14.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lexico_daily_session_card")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.example.R.string.lexico_daily_session_title),
                            style = typo.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Text(
                            text = stepLabel,
                            style = typo.bodySmall,
                            color = colors.textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LexiActionButton(
                                text = androidx.compose.ui.res.stringResource(
                                    if (isRunning) com.example.R.string.lexico_daily_session_resume
                                    else com.example.R.string.lexico_daily_session_start
                                ),
                                onClick = onStartOrResumeDailySession,
                                theme = theme,
                                emphasis = ActionEmphasis.PRIMARY,
                                compact = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("btn_start_daily_session")
                            )
                            if (isRunning) {
                                LexiActionButton(
                                    text = androidx.compose.ui.res.stringResource(com.example.R.string.lexico_daily_session_skip),
                                    onClick = onSkipDailySessionStep,
                                    theme = theme,
                                    outlined = true,
                                    emphasis = ActionEmphasis.SECONDARY,
                                    compact = true,
                                    modifier = Modifier
                                        .heightIn(min = tokens.touchTargetMin)
                                        .testTag("btn_skip_daily_session_step")
                                )
                            }
                        }
                    }
                }
            }

            // Card Hero: Percurso Inteligente ("Seu Próximo Passo" — ADR 0015 / Onda UX-1)
            item(key = "daily_journey_hero") {
                LexiSurfaceCard(
                    theme = theme,
                    translucent = true,
                    cornerRadius = tokens.radiusLarge,
                    contentPadding = 14.dp,
                    modifier = Modifier.testTag("daily_journey_hero_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LexiPillBadge(
                                text = journeyRecommendation.badgeLabel,
                                containerColor = colors.accentSoft,
                                contentColor = colors.accent,
                                borderColor = colors.accent.copy(alpha = 0.25f),
                                mono = true
                            )
                            Text(
                                text = "${journeyRecommendation.masteredCount} dominadas",
                                style = typo.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = colors.success,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Text(
                            text = journeyRecommendation.title,
                            style = typo.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )

                        Text(
                            text = journeyRecommendation.subtitle,
                            style = typo.bodySmall,
                            color = colors.textSecondary
                        )

                        journeyRecommendation.resumeDocumentName?.let { docName ->
                            Text(
                                text = "Continuar de onde parou: $docName",
                                style = typo.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Slot preenchido na E18 (ADR 0017): Strip de Ritmo Semanal (não-punitivo)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("weekly_rhythm_strip"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                studyRhythm.last7DaysActive.forEach { isActive ->
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (isActive) colors.accent else colors.border)
                                    )
                                }
                            }
                            Text(
                                text = "Ritmo: ${studyRhythm.daysStudiedLast7}/${studyRhythm.weeklyGoalDays} dias",
                                style = typo.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.textSecondary
                            )
                        }

                        if (studyRhythm.daysSinceLastStudy >= 3 && !reengagementDismissed) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(tokens.radiusSmall))
                                    .background(colors.accentSoft)
                                    .border(1.dp, colors.accent.copy(alpha = 0.28f), RoundedCornerShape(tokens.radiusSmall))
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("gentle_reengagement_banner"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Que bom te ver de volta! Uma revisão rápida já retoma seu ritmo.",
                                    style = typo.bodySmall,
                                    color = colors.textPrimary,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                TextButton(
                                    onClick = { reengagementDismissed = true },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("dismiss_reengagement_banner_btn")
                                ) {
                                    Text(
                                        text = "Dispensar",
                                        style = typo.labelMedium,
                                        color = colors.accent
                                    )
                                }
                            }
                        }

                        LexiActionButton(
                            text = journeyRecommendation.primaryCtaLabel,
                            icon = Icons.Default.PlayArrow,
                            onClick = {
                                when (journeyRecommendation.actionType) {
                                    JourneyActionType.CAPTURE_FIRST_TEXT -> onOpenAddContent?.invoke() ?: onPickFile()
                                    JourneyActionType.REVIEW_DUE,
                                    JourneyActionType.PRACTICE_IN_CHAT -> {
                                        val word = journeyRecommendation.targetWord
                                        if (!word.isNullOrBlank()) {
                                            onPracticeWordInChat(word)
                                        } else {
                                            selectedFilter = LexicoFilter.DAILY_5
                                        }
                                    }
                                }
                            },
                            theme = theme,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("daily_journey_primary_cta")
                        )
                    }
                }
            }

            // Seletor superior: Lista & Pareto vs Palácio da Memória (5 Cômodos CEFR)
            item {
                LexiSegmentedControl(
                    items = listOf(
                        "📋 Lista de Palavras" to "lexico_tab_list",
                        "🏛️ Palácio da Memória" to "lexico_tab_palace"
                    ),
                    selectedIndex = viewMode,
                    onSelect = { viewMode = it },
                    theme = theme,
                    modifier = Modifier.testTag("lexico_view_mode_selector")
                )
            }

            if (viewMode == 1) {
                palaceContentItems(
                    lemmasCount = lemmas.size,
                    palaceRoomsMap = palaceRoomsMap,
                    selectedPalaceRoom = selectedPalaceRoom,
                    onSelectPalaceRoom = { selectedPalaceRoom = it },
                    theme = theme,
                    currentLanguage = currentLanguage,
                    onSelectLemmaId = { selectedPalaceLemmaId = it },
                    onSpeakText = onSpeakText
                )
            } else {
            // A0. Divulgação Progressiva do Gráfico de Evolução Lexical (ADR 0015)
            item(key = "evolution_chart_disclosure") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        color = colors.surface,
                        shape = RoundedCornerShape(tokens.radiusMedium),
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .bouncingClickable { showEvolutionChart = !showEvolutionChart }
                            .testTag("toggle_evolution_chart_btn")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (showEvolutionChart) "Ocultar gráfico de evolução" else "Ver gráfico de evolução lexical",
                                style = typo.labelLarge,
                                color = colors.textPrimary
                            )
                            Icon(
                                imageVector = if (showEvolutionChart) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = colors.textSecondary
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = showEvolutionChart,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            LexicalCageEvolutionChart(
                                snapshots = dailyEvolutionSnapshots,
                                targetLanguageCode = targetLanguageCode,
                                theme = theme
                            )
                        }
                    }
                }
            }

        // A. Banner modular de revisão rápida FSRS em fila reativa (dueAt <= now) com avanço otimista no frame 0 (E41)
        if (reviewRollbackNotice != null) {
            item(key = "review_rollback_notice", contentType = "notice") {
                Surface(
                    color = colors.warningSoft,
                    shape = RoundedCornerShape(tokens.radiusSmall),
                    border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = reviewRollbackNotice.orEmpty(),
                        style = typo.labelMedium,
                        color = colors.warning,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
        quickReviewBannerItem(
            currentReviewItem = currentReviewItem,
            pendingCount = visibleReviewItems.size,
            theme = theme,
            currentLanguage = currentLanguage,
            onSpeakText = onSpeakText,
            onPrefetchAudio = onPrefetchAudio,
            onConfirmReviewForgot = { id ->
                if (optimisticReviewQueue.tryAdvance(id)) {
                    if (onReviewLemmaOptimistic != null) {
                        onReviewLemmaOptimistic(
                            id,
                            com.example.model.FSRSRating.AGAIN,
                            { optimisticReviewQueue.markSettled(id) },
                            {
                                optimisticReviewQueue.rollback(id)
                                reviewRollbackNotice = "Não foi possível salvar revisão; cartão restaurado."
                            }
                        )
                    } else {
                        onConfirmReviewForgot(id)
                        optimisticReviewQueue.markSettled(id)
                    }
                }
            },
            onConfirmReviewSuccess = { id ->
                if (optimisticReviewQueue.tryAdvance(id)) {
                    if (onReviewLemmaOptimistic != null) {
                        onReviewLemmaOptimistic(
                            id,
                            com.example.model.FSRSRating.GOOD,
                            { optimisticReviewQueue.markSettled(id) },
                            {
                                optimisticReviewQueue.rollback(id)
                                reviewRollbackNotice = "Não foi possível salvar revisão; cartão restaurado."
                            }
                        )
                    } else {
                        onConfirmReviewSuccess(id)
                        optimisticReviewQueue.markSettled(id)
                    }
                }
            },
            onConfirmReviewEasy = { id ->
                if (optimisticReviewQueue.tryAdvance(id)) {
                    if (onReviewLemmaOptimistic != null) {
                        onReviewLemmaOptimistic(
                            id,
                            com.example.model.FSRSRating.EASY,
                            { optimisticReviewQueue.markSettled(id) },
                            {
                                optimisticReviewQueue.rollback(id)
                                reviewRollbackNotice = "Não foi possível salvar revisão; cartão restaurado."
                            }
                        )
                    } else {
                        onConfirmReviewEasy(id)
                        optimisticReviewQueue.markSettled(id)
                    }
                }
            },
            onConfirmReviewHard = { id ->
                if (optimisticReviewQueue.tryAdvance(id)) {
                    if (onReviewLemmaOptimistic != null) {
                        onReviewLemmaOptimistic(
                            id,
                            com.example.model.FSRSRating.HARD,
                            { optimisticReviewQueue.markSettled(id) },
                            {
                                optimisticReviewQueue.rollback(id)
                                reviewRollbackNotice = "Não foi possível salvar revisão; cartão restaurado."
                            }
                        )
                    } else {
                        onConfirmReviewForgot(id)
                        optimisticReviewQueue.markSettled(id)
                    }
                }
            }
        )

        // B. Search Bar + Quick Paste Action
        item(key = "search_bar", contentType = "search_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = I18n.t("search_hint", currentLanguage),
                            style = typo.bodyMedium,
                            color = colors.textSecondary.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(tokens.touchTargetMin)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Limpar busca",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(tokens.radiusLarge),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = tokens.surfaceTranslucent,
                        unfocusedContainerColor = tokens.surfaceTranslucent,
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.border.copy(alpha = 0.6f),
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = tokens.touchTargetMin)
                        .testTag("lemma_search_field")
                )
            }
        }

        // C. Horizontal Filter Pills (5)
        item(key = "filter_pills", contentType = "filter_pills") {
            val scrollState = rememberScrollState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalEdgeFade(
                        showStart = scrollState.canScrollBackward,
                        showEnd = scrollState.canScrollForward
                    )
                    .horizontalScroll(scrollState),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterPill(
                    label = I18n.t("filter_daily", currentLanguage),
                    isSelected = selectedFilter == LexicoFilter.DAILY_5,
                    theme = theme,
                    onClick = { selectedFilter = LexicoFilter.DAILY_5 }
                )
                FilterPill(
                    label = I18n.t("filter_essential", currentLanguage),
                    isSelected = selectedFilter == LexicoFilter.ESSENTIALS,
                    theme = theme,
                    onClick = { selectedFilter = LexicoFilter.ESSENTIALS }
                )
                FilterPill(
                    label = "${I18n.t("filter_niche", currentLanguage)} ($nicheCount)",
                    isSelected = selectedFilter == LexicoFilter.NICHE,
                    theme = theme,
                    onClick = { selectedFilter = LexicoFilter.NICHE }
                )
                FilterPill(
                    label = "${I18n.t("filter_all", currentLanguage)} (${lemmas.size})",
                    isSelected = selectedFilter == LexicoFilter.ALL,
                    theme = theme,
                    onClick = { selectedFilter = LexicoFilter.ALL }
                )
                FilterPill(
                    label = "${I18n.t("filter_mastered", currentLanguage)} ($masteredCount)",
                    isSelected = selectedFilter == LexicoFilter.MASTERED,
                    theme = theme,
                    onClick = { selectedFilter = LexicoFilter.MASTERED }
                )
            }
        }

        // D. List of Lemma Cards (janela progressiva 75% + contentType)
        items(visibleFilteredLemmas, key = { it.id }, contentType = { "lemma_card" }) { item ->
            val isExpanded = expandedLemmaId == item.id
            Box(modifier = Modifier.animateItem()) {
                LemmaCard(
                    item = item,
                    isExpanded = isExpanded,
                    theme = theme,
                    currentLanguage = currentLanguage,
                    onToggleExpand = {
                        expandedLemmaId = if (isExpanded) null else item.id
                    },
                    onSpeak = onSpeakText,
                    onPrefetchAudio = onPrefetchAudio,
                    onMarkMastered = { onMarkMastered(item.id) },
                    onRestore = { onRestoreLemma(item.id) },
                    onOpenEnrichedWordCard = onOpenEnrichedWordCard?.let { open -> { open(item) } }
                )
            }
        }

        item(key = "bottom_spacer", contentType = "spacer") { Spacer(modifier = Modifier.height(18.dp)) }
            }
        }
    }

        if (readingProgress > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .height(2.dp)
                    .graphicsLayer {
                        scaleX = readingProgress.coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    .background(colors.accent)
                    .testTag("lexico_reading_progress_bar")
            )
        }

        AnimatedVisibility(
            visible = showBackToTop,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(tokens.radiusPill),
                color = colors.card,
                border = BorderStroke(1.dp, colors.border),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .heightIn(min = tokens.touchTargetMin)
                    .bouncingClickable {
                        coroutineScope.launch { listState.animateScrollToItem(0) }
                        showBackToTop = false
                    }
                    .testTag("lexico_scroll_to_top_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Topo",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent
                    )
                }
            }
        }
    }
}

@Composable
private fun PalaceWordCard(
    item: LemmaItem,
    theme: ThemeConfig,
    onClick: () -> Unit,
    onSpeak: () -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val typo = MaterialTheme.typography
    val tier = item.clarityTier.coerceIn(1, 4)

    val backgroundAlpha = when (tier) {
        1 -> 0.45f
        2 -> 0.70f
        else -> 1.0f
    }
    val tierLabel = when (tier) {
        1 -> "Tier 1 · Neblina"
        2 -> "Tier 2 · Fixação"
        3 -> "Tier 3 · Familiar"
        else -> "Tier 4 · Dominada"
    }
    val borderColor = when (tier) {
        4 -> colors.accent
        3 -> colors.border
        else -> colors.border.copy(alpha = 0.65f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(tokens.radiusLarge))
            .background(tokens.surfaceTranslucent.copy(alpha = tokens.surfaceTranslucent.alpha * backgroundAlpha))
            .then(
                if (tier == 1) {
                    Modifier.drawBehind {
                        drawRoundRect(
                            color = borderColor,
                            style = Stroke(
                                width = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                            ),
                            cornerRadius = CornerRadius(tokens.radiusLarge.toPx())
                        )
                    }
                } else {
                    Modifier.border(
                        width = if (tier == 4) 1.5.dp else 1.dp,
                        color = borderColor,
                        shape = RoundedCornerShape(tokens.radiusLarge)
                    )
                }
            )
            .bouncingClickable { onClick() }
            .padding(16.dp)
            .testTag("palace_word_card_${item.id}")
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
                Box(
                    modifier = Modifier
                        .size(tokens.touchTargetMin)
                        .clip(CircleShape)
                        .background(colors.accentSoft)
                        .bouncingClickable { onSpeak() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Ouvir palavra do palácio",
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = item.lemma,
                        style = typo.titleLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = item.translation,
                        style = typo.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }

            LexiPillBadge(
                text = tierLabel,
                containerColor = if (tier == 4) colors.accentSoft else colors.surface,
                contentColor = if (tier == 4) colors.accent else colors.textSecondary
            )
        }
    }
}

@Composable
private fun PalaceWordDetailDialog(
    item: LemmaItem,
    theme: ThemeConfig,
    onDismiss: () -> Unit,
    onSpeak: () -> Unit,
    onPracticeInChat: () -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val typo = MaterialTheme.typography

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LexiGlassModalContainer(
            theme = theme,
            cornerRadius = tokens.radiusModal,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("palace_word_modal")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(tokens.touchTargetMin)
                                .clip(CircleShape)
                                .background(colors.accentSoft)
                                .bouncingClickable { onSpeak() }
                                .testTag("palace_modal_tts"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Ouvir pronúncia",
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = item.lemma,
                                style = typo.titleLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "${item.pos} • Cômodo ${item.cefrRoom} • Clarity Tier ${item.clarityTier}/4",
                                style = typo.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(tokens.touchTargetMin)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Fechar",
                            tint = colors.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Significado: ${item.translation}",
                    style = typo.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(colors.surface)
                        .border(1.dp, colors.border, MaterialTheme.shapes.small)
                        .padding(12.dp)
                ) {
                    Column {
                        Text(
                            text = "Contexto registrado:",
                            style = typo.labelSmall,
                            color = colors.accent
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "“${item.exampleSentence}”",
                            style = typo.bodyLarge,
                            fontStyle = FontStyle.Italic,
                            color = colors.textPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                LexiActionButton(
                    text = "Praticar no Chat",
                    icon = Icons.Default.AutoAwesome,
                    onClick = onPracticeInChat,
                    theme = theme,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("palace_practice_in_chat_button")
                )
            }
        }
    }
}

@Composable
fun FilterPill(
    label: String,
    isSelected: Boolean,
    theme: ThemeConfig,
    onClick: () -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val typo = MaterialTheme.typography
    val onAccentTextColor = if (theme.isDark) colors.background else Color.White

    Box(
        modifier = Modifier
            .heightIn(min = tokens.touchTargetMin)
            .clip(CircleShape)
            .background(if (isSelected) colors.accent else tokens.surfaceTranslucent)
            .border(
                1.dp,
                if (isSelected) colors.accent else colors.border.copy(alpha = 0.65f),
                CircleShape
            )
            .bouncingClickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = typo.labelLarge,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (isSelected) onAccentTextColor else colors.textPrimary
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LemmaCard(
    item: LemmaItem,
    isExpanded: Boolean,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onToggleExpand: () -> Unit,
    onSpeak: (String) -> Unit,
    onMarkMastered: () -> Unit,
    onRestore: () -> Unit,
    onPrefetchAudio: (String) -> Unit = {},
    onOpenEnrichedWordCard: (() -> Unit)? = null
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val typo = MaterialTheme.typography
    val onAccentTextColor = if (theme.isDark) colors.background else Color.White

    LexiSurfaceCard(
        theme = theme,
        translucent = true,
        cornerRadius = tokens.radiusLarge,
        contentPadding = 16.dp,
        modifier = Modifier
            .bouncingClickable { onToggleExpand() }
            .testTag("lemma_card_${item.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Collapsed Row: Audio + Lemma + POS + Status + Badge + Share + Chevron
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left: Audio button (48dp) + Lemma + POS
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(tokens.touchTargetMin)
                            .clip(CircleShape)
                            .background(colors.accentSoft)
                            .intentPrefetch(item.lemma) { onPrefetchAudio(item.lemma) }
                            .bouncingClickable { onSpeak(item.lemma) }
                            .testTag("speak_lemma_${item.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Ouvir lema",
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = item.lemma,
                                style = typo.titleLarge,
                                color = colors.textPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))

                            when {
                                item.retentionState == 1 -> Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .gentlePulse(active = true)
                                        .clip(CircleShape)
                                        .background(colors.warning)
                                )
                                item.retentionState == 2 -> Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = "Consolidada",
                                    tint = colors.success,
                                    modifier = Modifier.size(16.dp)
                                )
                                item.retentionState >= 3 -> Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Dominada",
                                    tint = colors.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                else -> Icon(
                                    imageVector = Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = "Nova",
                                    tint = colors.border,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = "${item.pos} • ${item.formsCount} ${I18n.t("forms", currentLanguage)}",
                            style = typo.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }

                // Right: Utility Badge + Text Share % + Chevron
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isEssential = item.tier == Tier.ESSENTIAL
                    LexiPillBadge(
                        text = if (isEssential) {
                            "${I18n.t("essential", currentLanguage)} ${item.globalUtility}%"
                        } else {
                            "${I18n.t("niche", currentLanguage)} ${item.globalUtility}%"
                        },
                        containerColor = if (isEssential) colors.successSoft else colors.surface,
                        contentColor = if (isEssential) colors.success else colors.textSecondary
                    )

                    Text(
                        text = "${item.textShare}%",
                        style = typo.labelMedium,
                        color = colors.textSecondary
                    )

                    Icon(
                        imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (isExpanded) {
                            I18n.t("collapse_card", currentLanguage)
                        } else {
                            I18n.t("expand_card", currentLanguage)
                        },
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Expanded Accordion (Things 3 tactile spring)
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f)
                ) + fadeIn(),
                exit = shrinkVertically(
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 480f)
                ) + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.border.copy(alpha = 0.6f))
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Line 1: Translation & "Já domino" / "Restaurar" (WCAG >= 48dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.translation.ifBlank { I18n.t("translation_pending", currentLanguage) },
                            style = typo.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        if (item.retentionState >= 3) {
                            Row(
                                modifier = Modifier
                                    .heightIn(min = tokens.touchTargetMin)
                                    .clip(MaterialTheme.shapes.small)
                                    .background(colors.surface)
                                    .border(1.dp, colors.border, MaterialTheme.shapes.small)
                                    .bouncingClickable { onRestore() }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Restore,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = I18n.t("restore", currentLanguage),
                                    style = typo.labelLarge,
                                    color = colors.textSecondary
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .heightIn(min = tokens.touchTargetMin)
                                    .clip(MaterialTheme.shapes.small)
                                    .background(colors.surface)
                                    .border(1.dp, colors.border, MaterialTheme.shapes.small)
                                    .bouncingClickable { onMarkMastered() }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("mark_mastered_${item.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = I18n.t("already_mastered", currentLanguage),
                                    style = typo.labelLarge,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Line 2: Variation Pills (WCAG >= 48dp)
                    Text(
                        text = I18n.t("variations_label", currentLanguage),
                        style = typo.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (variation in item.variations) {
                            Row(
                                modifier = Modifier
                                    .heightIn(min = tokens.touchTargetMin)
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(colors.surface)
                                    .border(1.dp, colors.border, MaterialTheme.shapes.medium)
                                    .intentPrefetch(variation.form) { onPrefetchAudio(variation.form) }
                                    .bouncingClickable { onSpeak(variation.form) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Ouvir variação",
                                    tint = colors.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${variation.form} (${variation.count}x)",
                                    style = typo.labelMedium,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Line 3: Original Sentence Box + Shadowing Play (WCAG >= 48dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .background(colors.surface)
                            .border(1.dp, colors.border, MaterialTheme.shapes.small)
                            .padding(12.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = I18n.t("original_sentence", currentLanguage),
                                    style = typo.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accent
                                )

                                Row(
                                    modifier = Modifier
                                        .heightIn(min = tokens.touchTargetMin)
                                        .clip(MaterialTheme.shapes.small)
                                        .background(colors.accent)
                                        .intentPrefetch(item.exampleSentence) { onPrefetchAudio(item.exampleSentence) }
                                        .bouncingClickable { onSpeak(item.exampleSentence) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("shadowing_play_${item.id}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Play",
                                        tint = onAccentTextColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = I18n.t("shadowing_play", currentLanguage),
                                        style = typo.labelLarge,
                                        color = onAccentTextColor
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = "“${item.exampleSentence}”",
                                style = typo.bodyLarge,
                                fontStyle = FontStyle.Italic,
                                color = colors.textPrimary
                            )
                        }
                    }

                    if (onOpenEnrichedWordCard != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LexiActionButton(
                            text = "Card completo & Verbo",
                            icon = Icons.Default.AutoAwesome,
                            outlined = true,
                            contentColor = colors.accent,
                            onClick = onOpenEnrichedWordCard,
                            theme = theme,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = tokens.touchTargetMin)
                                .testTag("open_enriched_card_${item.id}")
                        )
                    }
                }
            }
        }
    }
}
