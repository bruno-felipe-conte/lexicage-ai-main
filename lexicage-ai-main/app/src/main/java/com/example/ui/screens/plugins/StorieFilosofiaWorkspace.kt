package com.example.ui.screens.plugins

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AppLanguage
import com.example.data.LexiCoreBridge
import com.example.data.cache.StoriaRecord
import com.example.data.cache.StoriaRepository
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.llm.LLMManager
import com.example.data.llm.NativeLlmManager
import com.example.model.ParagrafoStoria
import com.example.model.ParolaGlossario
import com.example.model.StoriaClassicsCatalog
import com.example.model.StoriaItem
import com.example.model.ThemeColors
import com.example.model.ThemeConfig
import com.example.ui.components.ActionEmphasis
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiGlassModalContainer
import com.example.ui.components.LexiInlineConfirmButton
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.components.horizontalEdgeFade
import com.example.ui.components.lexiWaterMeniscus
import com.example.ui.components.rememberLexiShimmerBrush
import com.example.ui.perf.intentPrefetch
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bounceClick
import com.example.ui.theme.bouncingClickable
import com.example.ui.ux.HapticStyle
import com.example.ui.ux.LexiHaptics
import com.example.ui.ux.LocalLexiHapticsEnabled
import com.example.ui.ux.LocalReducedMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import com.example.ui.theme.chipLabel
import com.example.ui.theme.chatBody

@Immutable
private enum class StudioCollectionTab {
    CLASSICS,
    MY_TEXTS
}

@Immutable
private data class SelectedGlossaryContext(
    val paragraph: ParagrafoStoria,
    val word: ParolaGlossario
)

@Immutable
private data class ConfettiParticle(
    val xRatio: Float,
    val speedY: Float,
    val driftX: Float,
    val radiusDp: Float,
    val colorSlot: Int
)

@Composable
fun StorieFilosofiaWorkspace(
    bridge: LexiCoreBridge,
    theme: ThemeConfig,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val hapticsEnabled = LocalLexiHapticsEnabled.current
    val scope = rememberCoroutineScope()
    val colors = theme.colors

    val activeLangNormalized = remember(bridge.activeTargetLanguage) {
        com.example.core.language.LanguageCatalog.normalizeToBcp47(bridge.activeTargetLanguage)
    }
    if (activeLangNormalized == null) {
        com.example.ui.components.TargetLanguageEmptyState(
            theme = theme,
            onGoToSettings = bridge.onGoToSettings,
            modifier = Modifier.padding(16.dp)
        )
        return
    }
    if (!activeLangNormalized.startsWith("it", ignoreCase = true)) {
        com.example.ui.components.LexiEmptyState(
            icon = Icons.Default.AutoStories,
            title = "Estúdio Clássico curado para italiano",
            description = "Os clássicos anotados deste estúdio estão disponíveis para italiano. Para estudar no idioma ativo, importe seus textos na aba + Importar Doc do Conversa/Léxico.",
            theme = theme,
            modifier = Modifier
                .padding(16.dp)
                .testTag("storie_non_italian_empty_state")
        )
        return
    }

    val repository = remember(context) { StoriaRepository(context) }
    val llmManager = remember(bridge.sharedLlmManager) { bridge.sharedLlmManager ?: LLMManager() }

    LaunchedEffect(repository) {
        repository.ensureClassicsSeeded()
    }

    val storedRecords by repository.observeStories().collectAsState(initial = emptyList())
    val effectiveRecords: List<StoriaRecord> = remember(storedRecords) {
        if (storedRecords.isNotEmpty()) storedRecords
        else StoriaClassicsCatalog.PRELOADED_STORIES.map {
            StoriaRecord(
                story = it,
                completed = false,
                exploredIndices = emptySet(),
                updatedAtMs = 1L
            )
        }
    }

    var activeTab by remember { mutableStateOf(StudioCollectionTab.CLASSICS) }
    var selectedStoryId by remember { mutableStateOf(StoriaClassicsCatalog.PRELOADED_STORIES.first().id) }
    var totalStudioXp by remember { mutableIntStateOf(repository.getTotalStudioXp()) }

    val classicsList = remember(effectiveRecords) {
        effectiveRecords.filter { !it.story.isCustomUpload }
    }
    val customList = remember(effectiveRecords) {
        effectiveRecords.filter { it.story.isCustomUpload }
    }
    val visibleTabStories = if (activeTab == StudioCollectionTab.CLASSICS) classicsList else customList

    LaunchedEffect(visibleTabStories, activeTab) {
        if (visibleTabStories.isNotEmpty() && visibleTabStories.none { it.story.id == selectedStoryId }) {
            selectedStoryId = visibleTabStories.first().story.id
        }
    }

    val activeRecord = remember(effectiveRecords, visibleTabStories, selectedStoryId) {
        visibleTabStories.firstOrNull { it.story.id == selectedStoryId }
            ?: effectiveRecords.firstOrNull { it.story.id == selectedStoryId }
            ?: visibleTabStories.firstOrNull()
    }

    // Dialog & Modal States
    var showImportDialog by remember { mutableStateOf(false) }
    var isProcessingAi by remember { mutableStateOf(false) }
    var importJob by remember { mutableStateOf<Job?>(null) }
    var importErrorNotice by remember { mutableStateOf<String?>(null) }
    var studioBannerNotice by remember { mutableStateOf<String?>(null) }

    // Reading & Paragraph Interaction States
    val expandedMirrorMap = remember { mutableStateMapOf<String, Boolean>() }
    var activeSpeakingParagraphKey by remember { mutableStateOf<String?>(null) }
    var activeGlossaryModal by remember { mutableStateOf<SelectedGlossaryContext?>(null) }
    val savedLemmasInSession = remember { mutableStateMapOf<String, Boolean>() }
    var statusFeedbackToast by remember { mutableStateOf<String?>(null) }
    var showCelebrationConfetti by remember { mutableStateOf(false) }

    LaunchedEffect(statusFeedbackToast) {
        if (statusFeedbackToast != null) {
            delay(2800)
            statusFeedbackToast = null
        }
    }

    LaunchedEffect(showCelebrationConfetti) {
        if (showCelebrationConfetti) {
            delay(1900)
            showCelebrationConfetti = false
        }
    }

    val activeStory = activeRecord?.story
    val totalParagraphs = activeStory?.paragrafos?.size ?: 0
    val exploredParagraphNumbers = remember(activeRecord) {
        val validNums = activeStory?.paragrafos?.map { it.numero }?.toSet().orEmpty()
        activeRecord?.exploredIndices?.intersect(validNums).orEmpty()
    }
    val progressFraction = if (totalParagraphs > 0) {
        (exploredParagraphNumbers.size.toFloat() / totalParagraphs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val progressPercent = (progressFraction * 100f).toInt()
    val isReadyToComplete = totalParagraphs > 0 && exploredParagraphNumbers.size >= totalParagraphs
    val isStoryCompleted = activeRecord?.completed == true

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("storie_filosofia_workspace")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1) Header de Ingestão e Seletor (Clássicos vs Meus Textos + Barra de Progresso)
            StudioHeaderSection(
                theme = theme,
                activeTab = activeTab,
                classicsCount = classicsList.size,
                customCount = customList.size,
                visibleStories = visibleTabStories,
                selectedStoryId = activeStory?.id,
                totalStudioXp = totalStudioXp,
                progressFraction = progressFraction,
                progressPercent = progressPercent,
                exploredCount = exploredParagraphNumbers.size,
                totalParagraphs = totalParagraphs,
                bannerNotice = studioBannerNotice,
                onSelectTab = { tab ->
                    activeTab = tab
                    val target = if (tab == StudioCollectionTab.CLASSICS) classicsList else customList
                    target.firstOrNull()?.let { selectedStoryId = it.story.id }
                },
                onSelectStory = { selectedStoryId = it },
                onOpenImportDialog = {
                    importErrorNotice = null
                    showImportDialog = true
                },
                onDismissBanner = { studioBannerNotice = null }
            )

            // 2) Reading Stream Cards
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (activeStory == null) {
                    EmptyMyTextsState(
                        theme = theme,
                        onOpenImportDialog = {
                            importErrorNotice = null
                            showImportDialog = true
                        }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("storie_reading_stream"),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "story_meta_${activeStory.id}") {
                            StoryMetadataCard(
                                story = activeStory,
                                isCompleted = isStoryCompleted,
                                theme = theme,
                                onDeleteCustom = if (activeStory.isCustomUpload) {
                                    {
                                        scope.launch {
                                            repository.deleteCustomStory(activeStory.id)
                                            studioBannerNotice = "Texto removido da biblioteca local."
                                        }
                                    }
                                } else null
                            )
                        }

                        if (isProcessingAi) {
                            item(key = "ai_processing_shimmer") {
                                StudioIngestionShimmerCard(colors = colors)
                            }
                        }

                        itemsIndexed(
                            items = activeStory.paragrafos,
                            key = { _, paragraph -> "${activeStory.id}_${paragraph.id}" }
                        ) { _, paragraph ->
                            val mirrorKey = "${activeStory.id}_${paragraph.id}"
                            val isMirrorExpanded = expandedMirrorMap[mirrorKey] == true
                            val isExplored = exploredParagraphNumbers.contains(paragraph.numero)
                            val isSpeaking = activeSpeakingParagraphKey == mirrorKey

                            ParagraphReadingCard(
                                paragraph = paragraph,
                                theme = theme,
                                isMirrorExpanded = isMirrorExpanded,
                                isExplored = isExplored,
                                isSpeaking = isSpeaking,
                                onSpeakParagraph = {
                                    val stopping = isSpeaking
                                    activeSpeakingParagraphKey = if (stopping) null else mirrorKey
                                    bridge.onSpeakText(if (stopping) "" else paragraph.testoIt)
                                    if (!stopping) {
                                        scope.launch {
                                            repository.markParagraphExplored(
                                                storyId = activeStory.id,
                                                paragraphNumber = paragraph.numero,
                                                totalParagraphs = totalParagraphs
                                            )
                                        }
                                    }
                                },
                                onPrefetchParagraph = {
                                    if (!isSpeaking) {
                                        bridge.onPrefetchAudio(paragraph.testoIt)
                                    }
                                },
                                onToggleMirror = {
                                    val next = !isMirrorExpanded
                                    expandedMirrorMap[mirrorKey] = next
                                    if (next) {
                                        scope.launch {
                                            repository.markParagraphExplored(
                                                storyId = activeStory.id,
                                                paragraphNumber = paragraph.numero,
                                                totalParagraphs = totalParagraphs
                                            )
                                        }
                                    }
                                },
                                onGlossaryWordClick = { word ->
                                    activeGlossaryModal = SelectedGlossaryContext(paragraph, word)
                                    expandedMirrorMap[mirrorKey] = true
                                    scope.launch {
                                        repository.markParagraphExplored(
                                            storyId = activeStory.id,
                                            paragraphNumber = paragraph.numero,
                                            totalParagraphs = totalParagraphs
                                        )
                                    }
                                }
                            )
                        }

                        item(key = "bottom_spacer") {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }

                // Floating feedback toast above bottom bar
                androidx.compose.animation.AnimatedVisibility(
                    visible = statusFeedbackToast != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    statusFeedbackToast?.let { toastText ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = colors.textPrimary,
                            shadowElevation = 4.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = colors.success,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = toastText,
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.surface
                                )
                            }
                        }
                    }
                }
            }

            // 3) Bottom Action Bar (Concluir Estudo +80 XP)
            if (activeStory != null) {
                StudioBottomActionBar(
                    theme = theme,
                    xpReward = activeStory.xpRecompensa,
                    exploredCount = exploredParagraphNumbers.size,
                    totalCount = totalParagraphs,
                    isUnlocked = isReadyToComplete,
                    isCompleted = isStoryCompleted,
                    onCompleteStudy = {
                        scope.launch {
                            val updatedXp = repository.completeStudySession(activeStory, bridge)
                            totalStudioXp = updatedXp
                            showCelebrationConfetti = true
                            statusFeedbackToast = if (isStoryCompleted) {
                                "Revisão concluída! Total acumulado: $updatedXp XP"
                            } else {
                                "Estudo concluído! +${activeStory.xpRecompensa} XP conquistados!"
                            }
                        }
                    }
                )
            }
        }

        // Celebratory Confetti Overlay on Study Completion
        if (showCelebrationConfetti) {
            CelebrationConfettiOverlay(
                colors = colors,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    // 4) Dialog: Importar / Colar Novo Texto (SAF + Multi-line + CEFR + Shimmer IA)
    if (showImportDialog) {
        ImportBilingualTextDialog(
            theme = theme,
            isProcessing = isProcessingAi,
            errorNotice = importErrorNotice,
            onDismiss = {
                if (!isProcessingAi) {
                    showImportDialog = false
                }
            },
            onCancelProcessing = {
                NativeLlmManager.getInstance(context).cancelGeneration()
                importJob?.cancel()
                LexiHaptics.perform(view, HapticStyle.MEDIUM, hapticsEnabled)
            },
            onSubmitText = { rawText, optionalTitle, targetLevel ->
                if (rawText.isBlank()) {
                    importErrorNotice = "Cole um texto em italiano ou importe um arquivo .txt/.md antes de processar."
                    return@ImportBilingualTextDialog
                }
                importErrorNotice = null
                isProcessingAi = true
                importJob = scope.launch {
                    try {
                        val outcome = llmManager.enrichBilingualStoryWithOutcome(
                            rawText = rawText,
                            targetLevel = targetLevel,
                            config = LLMManager.resolveEffectiveConfig(),
                            optionalTitle = optionalTitle,
                            context = context
                        )
                        repository.saveCustomStory(outcome.story)
                        activeTab = StudioCollectionTab.MY_TEXTS
                        selectedStoryId = outcome.story.id
                        studioBannerNotice = outcome.noticeMessage
                            ?: "Texto estruturado via ${outcome.providerLabel} (${outcome.story.paragrafos.size} parágrafos)."
                        statusFeedbackToast = "Texto salvo em 'Meus Textos'!"
                        LexiHaptics.perform(view, HapticStyle.SUCCESS, hapticsEnabled)
                        showImportDialog = false
                    } catch (ce: CancellationException) {
                        importErrorNotice = "Processamento cancelado."
                        throw ce
                    } catch (e: Exception) {
                        AppErrorReporter.report(
                            domain = ErrorDomain.PLUGIN_WORKSPACE,
                            code = "ERR-PLUGIN-STORIE-IMPORT",
                            operation = "StorieFilosofiaWorkspace.importBilingualText",
                            throwable = e,
                            userMessage = "Falha ao processar texto no Leitor Editorial."
                        )
                        LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                        importErrorNotice = "Falha ao processar texto: ${e.message ?: "erro inesperado"}"
                    } finally {
                        isProcessingAi = false
                        importJob = null
                    }
                }
            }
        )
    }

    // 5) Inline Glossary Modal (IPA + Audio Isolado + "+ Salvar na Gaiola Léxica (Room)")
    activeGlossaryModal?.let { ctx ->
        val storyForWord = activeStory ?: return@let
        val lemmaKey = "${storyForWord.id}_${ctx.word.lemma.lowercase()}"
        val alreadySaved = savedLemmasInSession[lemmaKey] == true

        InlineGlossaryModal(
            theme = theme,
            glossaryWord = ctx.word,
            alreadySaved = alreadySaved,
            onDismiss = { activeGlossaryModal = null },
            onSpeakWord = {
                bridge.onSpeakText(ctx.word.parola)
            },
            onPrefetchWord = {
                bridge.onPrefetchAudio(ctx.word.parola)
            },
            onSaveToLexicalCage = {
                scope.launch {
                    val saved = repository.saveGlossaryWordToLexicalCage(
                        story = storyForWord,
                        paragraph = ctx.paragraph,
                        glossaryWord = ctx.word,
                        bridge = bridge
                    )
                    if (saved) {
                        savedLemmasInSession[lemmaKey] = true
                        statusFeedbackToast = "'${ctx.word.lemma}' salvo no estágio Novo (ciclo 3+2)!"
                        activeGlossaryModal = null
                    } else {
                        statusFeedbackToast = "Não foi possível salvar o lema no banco local."
                    }
                }
            }
        )
    }
}

@Composable
private fun StudioHeaderSection(
    theme: ThemeConfig,
    activeTab: StudioCollectionTab,
    classicsCount: Int,
    customCount: Int,
    visibleStories: List<StoriaRecord>,
    selectedStoryId: String?,
    totalStudioXp: Int,
    progressFraction: Float,
    progressPercent: Int,
    exploredCount: Int,
    totalParagraphs: Int,
    bannerNotice: String?,
    onSelectTab: (StudioCollectionTab) -> Unit,
    onSelectStory: (String) -> Unit,
    onOpenImportDialog: () -> Unit,
    onDismissBanner: () -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val reducedMotion = LocalReducedMotion.current
    val accentContentColor = if (theme.isDark) colors.background else Color.White
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 300),
        label = "studio_progress_anim"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = tokens.surfaceTranslucent,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .lexiWaterMeniscus(theme = theme, meniscusColor = tokens.meniscusHighlight)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top bar: Studio subtitle + XP badge (modal header already renders the plugin title)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Estúdio IA • Espelho + IPA + Gaiola 3+2",
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    shape = RoundedCornerShape(tokens.radiusPill),
                    color = colors.accentSoft,
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.25f))
                ) {
                    Text(
                        text = "$totalStudioXp XP",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = LexiFonts.Mono,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Bold,
                        color = colors.accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        softWrap = false
                    )
                }
            }

            // Segmented Selector: Clássicos vs Meus Textos + Import CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.small)
                        .background(colors.background)
                        .border(1.dp, colors.border, MaterialTheme.shapes.small)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SegmentTabButton(
                        label = "Clássicos ($classicsCount)",
                        selected = activeTab == StudioCollectionTab.CLASSICS,
                        colors = colors,
                        testTag = "storie_tab_classics",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectTab(StudioCollectionTab.CLASSICS) }
                    )
                    SegmentTabButton(
                        label = "Meus Textos ($customCount)",
                        selected = activeTab == StudioCollectionTab.MY_TEXTS,
                        colors = colors,
                        testTag = "storie_tab_custom",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectTab(StudioCollectionTab.MY_TEXTS) }
                    )
                }

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = colors.accent,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .bouncingClickable { onOpenImportDialog() }
                        .testTag("storie_import_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Importar ou colar novo texto",
                            tint = accentContentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Importar / Colar",
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentContentColor,
                            softWrap = false
                        )
                    }
                }
            }

            // Horizontal Story Picker Row
            if (visibleStories.isNotEmpty()) {
                val storiesScrollState = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalEdgeFade(
                            showStart = storiesScrollState.canScrollBackward,
                            showEnd = storiesScrollState.canScrollForward
                        )
                        .horizontalScroll(storiesScrollState),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    visibleStories.forEach { record ->
                        val isSelected = record.story.id == selectedStoryId
                        Box(
                            modifier = Modifier
                                .heightIn(min = tokens.touchTargetMin)
                                .bouncingClickable { onSelectStory(record.story.id) }
                                .testTag("storie_chip_${record.story.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(tokens.radiusSmall),
                                color = if (isSelected) colors.accentSoft else colors.card,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) colors.accent else colors.border
                                ),
                                modifier = Modifier.heightIn(min = tokens.visualChipHeight)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                Text(text = record.story.icone, style = MaterialTheme.typography.chipLabel)
                                Text(
                                    text = record.story.titulo,
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) colors.accent else colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 175.dp)
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = colors.background
                                ) {
                                    Text(
                                        text = record.story.livello,
                                        fontFamily = LexiFonts.Mono,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textSecondary,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                        softWrap = false
                                    )
                                }
                                if (record.completed) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "História concluída",
                                        tint = colors.success,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                        }
                    }
                }
            }

            // Real-time Reading Progress Bar
            if (totalParagraphs > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Progresso de leitura ($exploredCount/$totalParagraphs parágrafos)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = LexiFonts.Ui,
                                fontSize = 11.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.textSecondary
                        )
                        Text(
                            text = "$progressPercent% concluído",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = LexiFonts.Mono,
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.Bold,
                            color = if (progressPercent >= 100) colors.success else colors.accent
                        )
                    }
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (progressPercent >= 100) colors.success else colors.accent,
                        trackColor = colors.border.copy(alpha = 0.45f)
                    )
                }
            }

            // Optional Offline/Enrichment Notice Banner
            AnimatedVisibility(visible = bannerNotice != null) {
                bannerNotice?.let { notice ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = colors.warningSoft,
                        border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = notice,
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onDismissBanner,
                                modifier = Modifier
                                    .size(48.dp)
                                    .bounceClick()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Fechar aviso",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = colors.border, thickness = 1.dp)
    }
}

@Composable
private fun SegmentTabButton(
    label: String,
    selected: Boolean,
    colors: ThemeColors,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = if (selected) colors.surface else Color.Transparent,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier
            .heightIn(min = 48.dp)
            .bouncingClickable { onClick() }
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Text(
                text = label,
                fontFamily = LexiFonts.Ui,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) colors.accent else colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StoryMetadataCard(
    story: StoriaItem,
    isCompleted: Boolean,
    theme: ThemeConfig,
    onDeleteCustom: (() -> Unit)?
) {
    val colors = theme.colors
    LexiSurfaceCard(
        theme = theme,
        translucent = true,
        cornerRadius = 14.dp,
        contentPadding = 14.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = colors.accentSoft,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(text = story.icone, style = MaterialTheme.typography.titleLarge)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = story.titulo,
                        fontFamily = LexiFonts.Reading,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = story.tituloPt,
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.chipLabel,
                        color = colors.textSecondary
                    )
                }
                if (onDeleteCustom != null) {
                    LexiInlineConfirmButton(
                        icon = Icons.Default.DeleteOutline,
                        confirmLabel = "Excluir?",
                        onConfirm = onDeleteCustom,
                        theme = theme,
                        contentDescription = "Excluir texto personalizado",
                        modifier = Modifier.testTag("storie_delete_custom_button")
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MetaPillChip(text = story.autore, colors = colors, highlighted = false)
                MetaPillChip(text = story.epoca, colors = colors, highlighted = false)
                MetaPillChip(text = "CEFR ${story.livello}", colors = colors, highlighted = true)
                MetaPillChip(
                    text = if (isCompleted) "Concluído (+${story.xpRecompensa} XP)" else "+${story.xpRecompensa} XP",
                    colors = colors,
                    highlighted = isCompleted,
                    isSuccess = isCompleted
                )
            }
        }
    }
}

@Composable
private fun MetaPillChip(
    text: String,
    colors: ThemeColors,
    highlighted: Boolean,
    isSuccess: Boolean = false
) {
    val bg = when {
        isSuccess -> colors.successSoft
        highlighted -> colors.accentSoft
        else -> colors.background
    }
    val fg = when {
        isSuccess -> colors.success
        highlighted -> colors.accent
        else -> colors.textSecondary
    }
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.22f))
    ) {
        Text(
            text = text,
            fontFamily = LexiFonts.Mono,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            softWrap = false
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParagraphReadingCard(
    paragraph: ParagrafoStoria,
    theme: ThemeConfig,
    isMirrorExpanded: Boolean,
    isExplored: Boolean,
    isSpeaking: Boolean,
    onSpeakParagraph: () -> Unit,
    onPrefetchParagraph: () -> Unit = {},
    onToggleMirror: () -> Unit,
    onGlossaryWordClick: (ParolaGlossario) -> Unit
) {
    val colors = theme.colors
    val accentContentColor = if (theme.isDark) colors.background else Color.White
    val glossaryRanges = remember(paragraph.id, paragraph.testoIt, paragraph.paroleGlossario) {
        locateGlossaryMatches(paragraph.testoIt, paragraph.paroleGlossario)
    }

    val annotatedItalian = remember(
        paragraph.id,
        paragraph.testoIt,
        glossaryRanges,
        colors.accent,
        colors.textPrimary
    ) {
        buildAnnotatedString {
            var cursor = 0
            glossaryRanges.forEachIndexed { idx, match ->
                if (match.start > cursor) {
                    append(paragraph.testoIt.substring(cursor, match.start))
                }
                val link = LinkAnnotation.Clickable(
                    tag = "glossary_${paragraph.id}_$idx",
                    styles = TextLinkStyles(
                        style = SpanStyle(
                            color = colors.accent,
                            fontWeight = FontWeight.Bold,
                            textDecoration = TextDecoration.Underline,
                            background = colors.accentSoft.copy(alpha = 0.55f)
                        )
                    )
                ) {
                    onGlossaryWordClick(match.word)
                }
                withLink(link) {
                    append(paragraph.testoIt.substring(match.start, match.end))
                }
                cursor = match.end
            }
            if (cursor < paragraph.testoIt.length) {
                append(paragraph.testoIt.substring(cursor))
            }
        }
    }

    LexiSurfaceCard(
        theme = theme,
        translucent = true,
        highlighted = isExplored,
        highlightColor = colors.success,
        cornerRadius = 18.dp,
        elevation = 2.dp,
        contentPadding = 14.dp,
        modifier = Modifier.testTag("storie_paragraph_card_${paragraph.numero}")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card Top Bar: Paragraph Number + Status + TTS Play Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = colors.background,
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Text(
                        text = "§ ${paragraph.numero}",
                        fontFamily = LexiFonts.Mono,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        softWrap = false
                    )
                }

                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = if (isExplored) colors.successSoft else colors.background
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isExplored) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = colors.success,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = if (isExplored) "Explorado" else "Novo",
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isExplored) colors.success else colors.textSecondary,
                            softWrap = false
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (isSpeaking) colors.accent else colors.accentSoft,
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .intentPrefetch(key = paragraph.id) { onPrefetchParagraph() }
                        .bouncingClickable { onSpeakParagraph() }
                        .testTag("storie_tts_button_${paragraph.numero}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Ouvir parágrafo em italiano",
                            tint = if (isSpeaking) accentContentColor else colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isSpeaking) "Ouvindo IT" else "Ouvir IT",
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSpeaking) accentContentColor else colors.accent,
                            softWrap = false
                        )
                    }
                }
            }

            // Italian Paragraph Text with Clickable Highlighted Glossary Words
            Text(
                text = annotatedItalian,
                fontFamily = LexiFonts.Reading,
                style = MaterialTheme.typography.bodyLarge,
                lineHeight = 25.sp,
                color = colors.textPrimary
            )

            // Quick Glossary Pills beneath paragraph for effortless discovery
            if (paragraph.paroleGlossario.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    paragraph.paroleGlossario.forEach { glossaryItem ->
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = colors.accentSoft.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .bouncingClickable { onGlossaryWordClick(glossaryItem) }
                                .testTag("storie_glossary_chip_${glossaryItem.lemma}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = glossaryItem.parola,
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accent
                                )
                                Text(
                                    text = glossaryItem.ipa,
                                    fontFamily = LexiFonts.Mono,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Bilingual Mirror Button ("Espelho Bilíngue")
            Surface(
                shape = MaterialTheme.shapes.small,
                color = colors.background,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .bouncingClickable { onToggleMirror() }
                    .testTag("storie_mirror_toggle_${paragraph.numero}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Translate,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isMirrorExpanded) {
                            "Espelho Bilíngue (Recolher PT)"
                        } else {
                            "Espelho Bilíngue (Revelar Tradução PT)"
                        },
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (isMirrorExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Smooth Expanding Portuguese Mirror Box
            AnimatedVisibility(
                visible = isMirrorExpanded,
                enter = expandVertically(animationSpec = tween(240)) + fadeIn(animationSpec = tween(220)),
                exit = shrinkVertically(animationSpec = tween(200)) + fadeOut(animationSpec = tween(180))
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("storie_mirror_box_${paragraph.numero}"),
                    shape = MaterialTheme.shapes.small,
                    color = colors.card,
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.24f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "TRADUÇÃO EM ESPELHO (PT-BR)",
                            fontFamily = LexiFonts.Mono,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent
                        )
                        Text(
                            text = paragraph.testoPt,
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 21.sp,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Immutable
private data class GlossaryMatchSpan(
    val start: Int,
    val end: Int,
    val word: ParolaGlossario
)

private fun locateGlossaryMatches(
    text: String,
    words: List<ParolaGlossario>
): List<GlossaryMatchSpan> {
    if (text.isBlank() || words.isEmpty()) return emptyList()
    val candidates = mutableListOf<GlossaryMatchSpan>()
    words.forEach { item ->
        val needle = item.parola.trim()
        if (needle.isNotBlank()) {
            val regex = Regex("(?i)\\b${Regex.escape(needle)}\\b")
            val match = regex.find(text) ?: Regex("(?i)${Regex.escape(needle)}").find(text)
            if (match != null) {
                candidates.add(
                    GlossaryMatchSpan(
                        start = match.range.first,
                        end = match.range.last + 1,
                        word = item
                    )
                )
            }
        }
    }
    val sorted = candidates.sortedBy { it.start }
    val nonOverlapping = mutableListOf<GlossaryMatchSpan>()
    var lastEnd = 0
    for (span in sorted) {
        if (span.start >= lastEnd) {
            nonOverlapping.add(span)
            lastEnd = span.end
        }
    }
    return nonOverlapping
}

@Composable
private fun ImportBilingualTextDialog(
    theme: ThemeConfig,
    isProcessing: Boolean,
    errorNotice: String?,
    onDismiss: () -> Unit,
    onCancelProcessing: () -> Unit = {},
    onSubmitText: (rawText: String, optionalTitle: String, targetLevel: String) -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val accentContentColor = if (theme.isDark) colors.background else Color.White
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var titleInput by remember { mutableStateOf("") }
    var textInput by remember { mutableStateOf("") }
    var selectedLevel by remember { mutableStateOf("B1") }
    var importedFileLabel by remember { mutableStateOf<String?>(null) }

    val safDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val (fileName, content) = withContext(Dispatchers.IO) {
                    val name = queryDisplayName(context, uri)
                    val loadedText = context.contentResolver.openInputStream(uri)?.use { stream ->
                        BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
                    }.orEmpty()
                    name to loadedText
                }
                if (content.isNotBlank()) {
                    textInput = content.take(12000)
                    importedFileLabel = fileName
                    if (titleInput.isBlank() && !fileName.isNullOrBlank()) {
                        titleInput = fileName.substringBeforeLast('.')
                    }
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 560.dp)
                .imePadding()
        ) {
            LexiGlassModalContainer(
                theme = theme,
                cornerRadius = tokens.radiusModal,
                contentPadding = 16.dp,
                modifier = Modifier.testTag("storie_import_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Estúdio IA • Importar / Colar Texto",
                            fontFamily = LexiFonts.Reading,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismiss,
                            enabled = !isProcessing,
                            modifier = Modifier
                                .size(48.dp)
                                .bounceClick()
                                .testTag("storie_dialog_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Fechar diálogo",
                                tint = colors.textSecondary
                            )
                        }
                    }

                    Text(
                        text = "Cole um trecho filosófico, literário ou redação em italiano (ou abra um arquivo .txt/.md). A IA dividirá em parágrafos, gerará espelho PT-BR e glossário com IPA.",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.labelMedium,
                        lineHeight = 17.sp,
                        color = colors.textSecondary
                    )

                    // Optional Title Field
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        enabled = !isProcessing,
                        singleLine = true,
                        label = {
                            Text(
                                text = "Título Opcional",
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        placeholder = {
                            Text(
                                text = "Ex.: Lettera a Lucilio IV",
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.chipLabel
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.border,
                            focusedLabelColor = colors.accent,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("storie_import_title_input")
                    )

                    // SAF File Picker Row (.txt / .md)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LexiActionButton(
                            text = "Abrir .txt / .md",
                            icon = Icons.Default.FileOpen,
                            onClick = {
                                safDocumentLauncher.launch(
                                    arrayOf("text/plain", "text/markdown", "text/*")
                                )
                            },
                            theme = theme,
                            emphasis = ActionEmphasis.SECONDARY,
                            compact = true,
                            enabled = !isProcessing,
                            contentColor = colors.accent,
                            modifier = Modifier.testTag("storie_saf_picker_button")
                        )

                        Text(
                            text = importedFileLabel ?: "Nenhum arquivo selecionado",
                            fontFamily = LexiFonts.Mono,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Expandable Multi-line Text Area (with heightIn bound)
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        enabled = !isProcessing,
                        minLines = 5,
                        maxLines = 10,
                        label = {
                            Text(
                                text = "Texto em Italiano",
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        placeholder = {
                            Text(
                                text = "Cole parágrafos em italiano aqui...",
                                fontFamily = LexiFonts.Reading,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.border,
                            focusedLabelColor = colors.accent,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 135.dp, max = 250.dp)
                            .testTag("storie_import_body_input")
                    )

                    // Target CEFR Level Selector (A2, B1, B2, C1)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Nível Alvo do Glossário (CEFR)",
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("A2", "B1", "B2", "C1").forEach { cefr ->
                                val isSelected = selectedLevel == cefr
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (isSelected) colors.accent else colors.background,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) colors.accent else colors.border
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .bouncingClickable(enabled = !isProcessing) {
                                            selectedLevel = cefr
                                        }
                                        .testTag("storie_cefr_$cefr")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = cefr,
                                            fontFamily = LexiFonts.Mono,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) accentContentColor else colors.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Error Notice
                    errorNotice?.let { err ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = colors.warningSoft,
                            border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = err,
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    // Animated Shimmer Feedback during LLM Enrichment
                    AnimatedVisibility(visible = isProcessing) {
                        StudioIngestionShimmerCard(colors = colors)
                    }

                    // Action Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LexiActionButton(
                            text = if (isProcessing) "Interromper IA" else "Cancelar",
                            onClick = if (isProcessing) onCancelProcessing else onDismiss,
                            theme = theme,
                            emphasis = ActionEmphasis.GHOST,
                            compact = true,
                            contentColor = if (isProcessing) colors.warning else colors.textSecondary,
                            modifier = Modifier.testTag(if (isProcessing) "storie_cancel_processing_btn" else "storie_cancel_import_btn")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        LexiActionButton(
                            text = if (isProcessing) "Processando..." else "Processar com IA",
                            icon = Icons.Default.AutoAwesome,
                            onClick = { onSubmitText(textInput, titleInput, selectedLevel) },
                            theme = theme,
                            emphasis = ActionEmphasis.PRIMARY,
                            isLoading = isProcessing,
                            enabled = !isProcessing && textInput.isNotBlank(),
                            modifier = Modifier.testTag("storie_process_ai_button")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioIngestionShimmerCard(colors: ThemeColors) {
    val brush: Brush = rememberLexiShimmerBrush(colors)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("storie_ai_shimmer"),
        shape = MaterialTheme.shapes.small,
        color = colors.card,
        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Estúdio IA • Segmentando parágrafos, espelho PT e IPA...",
                fontFamily = LexiFonts.Ui,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.accent
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .height(13.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(brush)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(13.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(brush)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .width(78.dp)
                        .height(20.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(brush)
                )
                Box(
                    modifier = Modifier
                        .width(92.dp)
                        .height(20.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(brush)
                )
            }
        }
    }
}

@Composable
private fun InlineGlossaryModal(
    theme: ThemeConfig,
    glossaryWord: ParolaGlossario,
    alreadySaved: Boolean,
    onDismiss: () -> Unit,
    onSpeakWord: () -> Unit,
    onPrefetchWord: () -> Unit = {},
    onSaveToLexicalCage: () -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val filledContentColor = if (theme.isDark) colors.background else Color.White

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 460.dp)
        ) {
            LexiGlassModalContainer(
                theme = theme,
                cornerRadius = tokens.radiusModal,
                contentPadding = 18.dp,
                modifier = Modifier.testTag("storie_inline_glossary_modal")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = glossaryWord.parola,
                                fontFamily = LexiFonts.Reading,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Lema canônico: ${glossaryWord.lemma}",
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = colors.accentSoft
                        ) {
                            Text(
                                text = glossaryWord.classeGramatical.ifBlank { "Vocabolo" },
                                fontFamily = LexiFonts.Mono,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                softWrap = false
                            )
                        }
                    }

                    // IPA Box + Isolated Word TTS
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = colors.background,
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PRONÚNCIA IPA (ITALIANO)",
                                    fontFamily = LexiFonts.Mono,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textSecondary
                                )
                                Text(
                                    text = glossaryWord.ipa,
                                    fontFamily = LexiFonts.Mono,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accent
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = colors.accent,
                                modifier = Modifier
                                    .size(48.dp)
                                    .intentPrefetch(key = glossaryWord.parola) { onPrefetchWord() }
                                    .bouncingClickable { onSpeakWord() }
                                    .testTag("storie_glossary_speak_word")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Ouvir pronúncia isolada da palavra",
                                        tint = filledContentColor,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Contextual Meaning in Portuguese
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = colors.card,
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "SIGNIFICADO CONTEXTUAL",
                                fontFamily = LexiFonts.Mono,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.textSecondary
                            )
                            Text(
                                text = glossaryWord.traduzionePt,
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.chatBody,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                        }
                    }

                    // Direct Save to Room Lexical Cage Button
                    LexiActionButton(
                        text = if (alreadySaved) {
                            "Salvo na Gaiola Léxica (3+2)"
                        } else {
                            "+ Salvar na Gaiola Léxica (Room)"
                        },
                        icon = if (alreadySaved) Icons.Default.CheckCircle else Icons.Default.BookmarkAdd,
                        onClick = onSaveToLexicalCage,
                        theme = theme,
                        emphasis = ActionEmphasis.PRIMARY,
                        enabled = !alreadySaved,
                        containerColor = if (alreadySaved) colors.success else colors.accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("storie_save_to_cage_button")
                    )

                    LexiActionButton(
                        text = "Fechar",
                        onClick = onDismiss,
                        theme = theme,
                        emphasis = ActionEmphasis.GHOST,
                        compact = true,
                        contentColor = colors.textSecondary,
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioBottomActionBar(
    theme: ThemeConfig,
    xpReward: Int,
    exploredCount: Int,
    totalCount: Int,
    isUnlocked: Boolean,
    isCompleted: Boolean,
    onCompleteStudy: () -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val filledContentColor = if (theme.isDark) colors.background else Color.White

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("storie_bottom_action_bar"),
        color = tokens.surfaceTranslucent,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .lexiWaterMeniscus(theme = theme, meniscusColor = tokens.meniscusHighlight)
        ) {
            HorizontalDivider(color = colors.border, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            isCompleted -> "Leitura concluída"
                            isUnlocked -> "Pronto para concluir!"
                            else -> "Explore os parágrafos"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isUnlocked || isCompleted) colors.success else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$exploredCount/$totalCount parágrafos",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = LexiFonts.Mono,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                LexiActionButton(
                    text = if (isCompleted) {
                        "Concluído (+$xpReward XP)"
                    } else {
                        "Concluir (+$xpReward XP)"
                    },
                    icon = Icons.Default.CheckCircle,
                    onClick = onCompleteStudy,
                    theme = theme,
                    emphasis = ActionEmphasis.PRIMARY,
                    compact = true,
                    enabled = isUnlocked,
                    containerColor = if (isCompleted) colors.success else colors.accent,
                    modifier = Modifier.testTag("storie_complete_study_button")
                )
            }
        }
    }
}

@Composable
private fun EmptyMyTextsState(
    theme: ThemeConfig,
    onOpenImportDialog: () -> Unit
) {
    val colors = theme.colors
    val accentContentColor = if (theme.isDark) colors.background else Color.White

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        LexiSurfaceCard(
            theme = theme,
            translucent = true,
            cornerRadius = 16.dp,
            contentPadding = 20.dp,
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoStories,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    text = "Nenhum texto pessoal ainda",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = "Cole qualquer artigo, conto filosófico ou importe um arquivo .txt/.md. O Estúdio IA prepara a leitura bilíngue completa para estudo offline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                LexiActionButton(
                    text = "+ Importar / Colar Novo Texto",
                    icon = Icons.Default.Add,
                    onClick = onOpenImportDialog,
                    theme = theme,
                    emphasis = ActionEmphasis.PRIMARY,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun CelebrationConfettiOverlay(
    colors: ThemeColors,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }
    val particles = remember {
        val rng = Random(42)
        List(36) { idx ->
            ConfettiParticle(
                xRatio = rng.nextFloat(),
                speedY = 0.65f + rng.nextFloat() * 0.75f,
                driftX = (rng.nextFloat() - 0.5f) * 80f,
                radiusDp = 4f + rng.nextFloat() * 4.5f,
                colorSlot = idx % 3
            )
        }
    }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1800, easing = FastOutSlowInEasing)
        )
    }

    Canvas(modifier = modifier) {
        val t = progress.value
        val alpha = (1f - t).coerceIn(0f, 1f)
        particles.forEach { p ->
            val px = p.xRatio * size.width + sin(t * 9f + p.xRatio * 10f) * p.driftX
            val py = (t * p.speedY * size.height * 0.9f) + cos(t * 5f) * 14f
            val particleColor = when (p.colorSlot) {
                0 -> colors.accent
                1 -> colors.success
                else -> colors.warning
            }.copy(alpha = alpha)
            drawCircle(
                color = particleColor,
                radius = p.radiusDp.dp.toPx(),
                center = Offset(px, py)
            )
        }
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }.getOrNull()
}

