package com.example.ui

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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLanguage
import com.example.data.I18n
import com.example.data.analytics.lexiClarityMask
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.data.local.Documento
import com.example.model.LemmaItem
import com.example.model.SrsRating
import com.example.model.ThemeConfig
import com.example.ui.components.LexiProviderSelector
import com.example.ui.components.horizontalEdgeFade
import com.example.ui.perf.intentPrefetch
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.chipLabel
import com.example.ui.theme.gentlePulse
import com.example.ui.ux.HapticStyle
import com.example.ui.ux.LexiHaptics
import com.example.ui.ux.LocalLexiHapticsEnabled
import com.example.ui.ux.LocalReducedMotion
import com.example.ui.theme.bounceClick
import com.example.ui.theme.bouncingClickable
import kotlinx.coroutines.delay
import androidx.compose.runtime.MutableState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.stateDescription
import com.example.data.PluginDescriptor
import com.example.ui.theme.LexiMotion

/** Regex do gatilho "@nome" no fim do rascunho (P15): captura o termo digitado após o '@'. */
private val COMPOSER_MENTION_REGEX = Regex("(?:^|\\s)@([\\p{L}\\p{N}_-]*)$")

/** Máximo de plugins sugeridos no menu "@nome". */
private const val MAX_MENTION_SUGGESTIONS = 5

@Composable
internal fun ChatInputBar(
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
    // Mantido por compatibilidade de API; ignorado (tok/s só aparece no chip da top bar em debug).
    @Suppress("UNUSED_PARAMETER") tokensPerSecondFlow: kotlinx.coroutines.flow.StateFlow<Float?>? = null,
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
    onToggleReplyHints: () -> Unit = {},
    // P15: botão "+" que abre o sheet "Ferramentas da sessão" (null = botão oculto).
    onOpenSessionTools: (() -> Unit)? = null,
    isSessionToolsOpen: Boolean = false,
    // P15: "@nome" sugere plugins instalados; selecionar abre o workspace do plugin.
    mentionPlugins: List<PluginDescriptor> = emptyList(),
    onMentionPluginSelected: (String) -> Unit = {}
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

    // P15: menu "@nome" — termo após o '@' no fim do rascunho filtra os plugins instalados.
    val mentionQuery = remember(textInput) {
        COMPOSER_MENTION_REGEX.find(textInput)?.groupValues?.getOrNull(1)
    }
    val mentionSuggestions = remember(mentionQuery, mentionPlugins) {
        val query = mentionQuery ?: return@remember emptyList<PluginDescriptor>()
        val normalized = query.lowercase()
        mentionPlugins
            .filter { plugin ->
                normalized.isEmpty() ||
                    plugin.namePt.lowercase().contains(normalized) ||
                    plugin.id.lowercase().contains(normalized) ||
                    plugin.shortBadgePt.lowercase().contains(normalized)
            }
            .take(MAX_MENTION_SUGGESTIONS)
    }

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
                        .clip(CircleShape)
                        .background(if (isPreloaded) colors.accent else colors.card)
                        .border(
                            width = 1.dp,
                            color = if (isPreloaded) colors.accent else colors.border.copy(alpha = 0.7f),
                            shape = CircleShape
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
                        style = MaterialTheme.typography.labelMedium,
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
                                style = MaterialTheme.typography.labelMedium,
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
                    style = MaterialTheme.typography.labelMedium,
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

    // P10: composer flutuante em pílula (shapes.extraLarge) com sombra; o fundo/gradiente fica no contêiner pai.
    val outerShape = MaterialTheme.shapes.extraLarge
    val innerShape = RoundedCornerShape(tokens.radiusLarge)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent,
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
                        fontWeight = FontWeight.Medium,
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = if (textInput.length >= (maxChatChars * 0.9f).toInt()) colors.warning else colors.textSecondary,
                        modifier = Modifier.testTag("conversa_late_char_counter")
                    )
                }
            }

            // Contorno duplo editorial estilo Antigravity IDE (E48), agora em pílula flutuante com sombra (P10)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(elevation = tokens.elevationFloating, shape = outerShape, clip = false)
                    .clip(outerShape)
                    .background(colors.background)
                    .border(
                        width = 1.dp,
                        color = if (isInputFocused) {
                            colors.accent.copy(alpha = 0.45f)
                        } else {
                            colors.border.copy(alpha = 0.85f)
                        },
                        shape = outerShape
                    )
                    .padding(4.dp)
                    .testTag("chat_composer_container")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(innerShape)
                        .background(colors.card)
                        .border(
                            width = 1.dp,
                            color = inputFocusBorderColor,
                            shape = innerShape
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
                                                    .clip(CircleShape)
                                                    .background(colors.warning)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = I18n.t("listening", currentLanguage),
                                            style = MaterialTheme.typography.chipLabel,
                                            fontWeight = FontWeight.Medium,
                                            color = colors.textPrimary,
                                            fontFamily = uiFont
                                        )
                                    }
                                    Text(
                                        text = timerLabel,
                                        style = MaterialTheme.typography.labelMedium,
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
                                // P15: sugestões "@nome" de plugins instalados (lista inline, sem roubar o foco do campo)
                                AnimatedVisibility(
                                    visible = mentionSuggestions.isNotEmpty(),
                                    enter = fadeIn(tween(LexiMotion.Short)) + expandVertically(),
                                    exit = fadeOut(tween(LexiMotion.Short)) + shrinkVertically()
                                ) {
                                    ChatMentionSuggestions(
                                        plugins = mentionSuggestions,
                                        theme = theme,
                                        onSelect = { plugin ->
                                            val query = mentionQuery.orEmpty()
                                            val cleaned = textInput
                                                .dropLast(query.length + 1)
                                                .trimEnd()
                                            textInput = cleaned
                                            onDraftChanged(cleaned)
                                            LexiHaptics.perform(view, HapticStyle.SELECTION, hapticsEnabled)
                                            onMentionPluginSelected(plugin.id)
                                        }
                                    )
                                }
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
                                                        style = MaterialTheme.typography.chipLabel,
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
                                        // P15: "+" abre o sheet "Ferramentas da sessão" (Tetris, dicas, áudio e plugins)
                                        if (onOpenSessionTools != null) {
                                            val toolsStateLabel = if (isSessionToolsOpen) {
                                                I18n.tOr("session_tools_state_open", "aberto")
                                            } else {
                                                I18n.tOr("session_tools_state_closed", "fechado")
                                            }
                                            // O antigo botão "⚙ Ações do chat" do cabeçalho (chat_audio_controls_toggle)
                                            // foi unificado neste "+": a tag legada envolve o botão (mesmo alvo de 48dp).
                                            Box(
                                                modifier = Modifier.testTag("chat_audio_controls_toggle"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(tokens.touchTargetMin)
                                                        .clip(CircleShape)
                                                        .background(if (isSessionToolsOpen) colors.accentSoft else Color.Transparent)
                                                        .bouncingClickable {
                                                            LexiHaptics.perform(view, HapticStyle.SELECTION, hapticsEnabled)
                                                            onOpenSessionTools()
                                                        }
                                                        .semantics { stateDescription = toolsStateLabel }
                                                        .testTag("chat_session_tools_button"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Add,
                                                        contentDescription = I18n.tOr("session_tools_title", "Ferramentas da sessão"),
                                                        modifier = Modifier.size(22.dp),
                                                        tint = if (isSessionToolsOpen) colors.accent else colors.textSecondary
                                                    )
                                                }
                                            }
                                        }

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
                                                    // Com o "+" de ferramentas presente, o anexo usa o clipe para não haver dois "+".
                                                    imageVector = if (onOpenSessionTools != null) Icons.Filled.AttachFile else Icons.Filled.Add,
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
                                                        style = MaterialTheme.typography.labelSmall,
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
                                            // tok/s não é exibido no composer: a telemetria vive só
                                            // no chip do modelo da top bar (LexiModelChip, debug).
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        val sendDraft: () -> Unit = {
                                            if (canSend) {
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
                                        }

                                        // Microfone/Enviar continuam visíveis durante a geração; o Enviar
                                        // fica travado (canSend == false enquanto isGenerating, RF-40).
                                        AnimatedContent(
                                            targetState = textInput.isNotBlank(),
                                            transitionSpec = {
                                                (fadeIn(tween(150)) + scaleIn(initialScale = 0.78f))
                                                    .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.78f))
                                            },
                                            label = "micToSendMorph"
                                        ) { hasText ->
                                            if (hasText) {
                                                ChatComposerSendButton(
                                                    canSend = canSend,
                                                    theme = theme,
                                                    onAccentTextColor = onAccentTextColor,
                                                    onSend = sendDraft
                                                )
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

                                                    // Durante a geração o slot do mãos-livres é ocupado pelo "Parar".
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

                                        if (isGenerating) {
                                            // P9/P10: durante a geração aparece "Parar" (48dp) ao lado do microfone/enviar.
                                            Box(
                                                modifier = Modifier
                                                    .size(tokens.touchTargetMin)
                                                    .clip(CircleShape)
                                                    .background(colors.accent)
                                                    .bouncingClickable {
                                                        LexiHaptics.perform(view, HapticStyle.MEDIUM, hapticsEnabled)
                                                        onStopGeneration()
                                                    }
                                                    .testTag("chat_stop_generation_button"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Stop,
                                                    contentDescription = I18n.tOr("chat_stop_reply_a11y", "Parar resposta"),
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

@Composable
internal fun ChatPostTurnSrsSection(
    activeSrsCard: LemmaItem?,
    activeSrsBadge: String?,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    localHandledSrsCardIdState: MutableState<String?>,
    localReviewedSrsBadgeState: MutableState<String?>,
    onSpeakText: (String) -> Unit,
    onPrefetchAudio: (String) -> Unit,
    onDismissPostTurnSrsCard: () -> Unit,
    onReviewPostTurnSrsCard: (lemmaId: String, rating: Int) -> Unit
) {
    val colors = theme.colors
    val readingFont = LexiFonts.Reading
    val uiFont = LexiFonts.Ui
    var localHandledSrsCardId by localHandledSrsCardIdState
    var localReviewedSrsBadge by localReviewedSrsBadgeState
    if (activeSrsCard != null) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .testTag("post_turn_srs_card"),
            shape = MaterialTheme.shapes.medium,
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
                        style = MaterialTheme.typography.chipLabel,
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
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary,
                                fontFamily = uiFont
                            )
                        }
                    }
                }
                Text(
                    text = "${activeSrsCard.translation} — “${activeSrsCard.exampleSentence}”",
                    style = MaterialTheme.typography.bodySmall,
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
                .clip(CircleShape)
                .background(colors.successSoft)
                .border(1.dp, colors.success.copy(alpha = 0.4f), CircleShape)
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("srs_reviewed_badge"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = activeSrsBadge,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.success,
                fontFamily = uiFont
            )
        }
    }
}

@Composable
internal fun ChatDailyTargetsStrip(
    displayedTargets: List<LemmaItem>,
    usedTargetLemmas: Set<String>,
    revealedTargetWordState: MutableState<String?>,
    theme: ThemeConfig
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val uiFont = LexiFonts.Ui
    var revealedTargetWord by revealedTargetWordState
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
            style = MaterialTheme.typography.bodyMedium,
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
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isUsed) colors.success else colors.textPrimary,
                        fontFamily = uiFont,
                        maxLines = 2
                    )
                    if (isUsed) {
                        Text(
                            text = "✓ ${androidx.compose.ui.res.stringResource(com.example.R.string.chat_target_used_badge)}",
                            style = MaterialTheme.typography.labelSmall,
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
}

/** Botão circular de envio (48dp). Mantém o testTag `conversa_send_button` e a trava `canSend`. */
@Composable
private fun ChatComposerSendButton(
    canSend: Boolean,
    theme: ThemeConfig,
    onAccentTextColor: Color,
    onSend: () -> Unit
) {
    val tokens = LocalLexiTokens.current
    Box(
        modifier = Modifier
            .size(tokens.touchTargetMin)
            .alpha(if (canSend) 1f else 0.45f)
            .clip(CircleShape)
            .background(theme.colors.accent)
            .bouncingClickable(enabled = canSend) {
                if (!canSend) return@bouncingClickable
                onSend()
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
}

/** Lista inline de plugins sugeridos pelo gatilho "@nome" (P15). Cada linha tem alvo >= 48dp. */
@Composable
private fun ChatMentionSuggestions(
    plugins: List<PluginDescriptor>,
    theme: ThemeConfig,
    onSelect: (PluginDescriptor) -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = tokens.spacingSm, vertical = tokens.spacingXs)
            .testTag("chat_mention_suggestions")
    ) {
        Text(
            text = I18n.tOr("chat_mention_open_plugin", "Abrir plugin"),
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = tokens.spacingSm, vertical = tokens.spacingXs)
        )
        plugins.forEach { plugin ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = tokens.touchTargetMin)
                    .clip(RoundedCornerShape(tokens.radiusSmall))
                    .bouncingClickable { onSelect(plugin) }
                    .padding(horizontal = tokens.spacingSm)
                    .testTag("chat_mention_plugin_${plugin.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm)
            ) {
                Text(
                    text = plugin.iconGlyph,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.accent
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "@${plugin.namePt}",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (plugin.shortBadgePt.isNotBlank()) {
                        Text(
                            text = plugin.shortBadgePt,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = tokens.spacingXs)
                .height(tokens.borderHairline)
                .background(colors.border)
        )
    }
}

/**
 * Sugestão de início de conversa do estado vazio (P10, estilo Gemini).
 * [isJourney] = chip do Percurso Diário (DailyJourneyRecommender), que chama a sessão diária
 * em vez de enviar [message].
 */
@Immutable
internal data class ChatStarterSuggestion(
    val id: String,
    val label: String,
    val message: String? = null,
    val isJourney: Boolean = false
)

/** Sugestões fixas do estado vazio (enviam a mensagem ao tutor). */
internal val DefaultChatStarterSuggestions: List<ChatStarterSuggestion>
    get() = listOf(
        ChatStarterSuggestion(
            id = "my_day",
            label = I18n.tOr("chat_starter_my_day_label", "Conversar sobre o meu dia"),
            message = I18n.tOr("chat_starter_my_day_message", "Quero conversar sobre o meu dia.")
        ),
        ChatStarterSuggestion(
            id = "fix_paragraph",
            label = I18n.tOr("chat_starter_fix_paragraph_label", "Corrigir um parágrafo"),
            message = I18n.tOr("chat_starter_fix_paragraph_message", "Pode corrigir um parágrafo que eu vou escrever?")
        ),
        ChatStarterSuggestion(
            id = "story_a2",
            label = I18n.tOr("chat_starter_story_a2_label", "Uma história nível A2"),
            message = I18n.tOr("chat_starter_story_a2_message", "Conte uma história curta de nível A2.")
        )
    )

/**
 * Chips de sugestão do estado vazio, acima do composer, com entrada escalonada.
 * ADR 0029 (1 CTA preenchido por dobra): o chip do percurso é tonal e os demais são contornados,
 * já que o composer mantém o seu botão preenchido.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChatStarterSuggestionChips(
    suggestions: List<ChatStarterSuggestion>,
    theme: ThemeConfig,
    onJourneyClick: () -> Unit,
    onSendSuggestion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (suggestions.isEmpty()) return
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val reducedMotion = LocalReducedMotion.current
    val chipShape = RoundedCornerShape(tokens.radiusPill)
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = tokens.spacingXs)
            .testTag("chat_starter_suggestions"),
        horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(tokens.spacingSm)
    ) {
        suggestions.forEachIndexed { index, suggestion ->
            val visibleState = remember(suggestion.id) { MutableTransitionState(reducedMotion) }
            LaunchedEffect(suggestion.id) { visibleState.targetState = true }
            val staggerDelay = index * 70
            AnimatedVisibility(
                visibleState = visibleState,
                enter = fadeIn(
                    tween(LexiMotion.Medium, delayMillis = staggerDelay, easing = LexiMotion.Emphasized)
                ) + slideInVertically(
                    tween(LexiMotion.Medium, delayMillis = staggerDelay, easing = LexiMotion.Emphasized)
                ) { it / 3 },
                exit = fadeOut(tween(LexiMotion.Short))
            ) {
                Surface(
                    color = if (suggestion.isJourney) colors.accentSoft else Color.Transparent,
                    shape = chipShape,
                    border = BorderStroke(
                        tokens.borderHairline,
                        if (suggestion.isJourney) colors.accent.copy(alpha = 0.45f) else colors.border
                    ),
                    modifier = Modifier
                        .heightIn(min = tokens.touchTargetMin)
                        .clip(chipShape)
                        .bouncingClickable {
                            if (suggestion.isJourney) {
                                onJourneyClick()
                            } else {
                                onSendSuggestion(suggestion.message ?: suggestion.label)
                            }
                        }
                        .testTag("chat_starter_chip_${suggestion.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (suggestion.isJourney) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = suggestion.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (suggestion.isJourney) colors.accent else colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
