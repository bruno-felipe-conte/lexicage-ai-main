package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.KeyboardVoice
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.cache.CachedLemmaItem
import com.example.data.llm.LLMConfig
import com.example.model.ThemeColors
import com.example.model.ThemeConfig
import com.example.speech.VoiceToTextLemmaService
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiThemeConfig
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import kotlinx.coroutines.launch
import androidx.compose.material3.MaterialTheme
import com.example.ui.theme.chipLabel
import com.example.ui.theme.chatBody

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VoiceLemmaDictationCard(
    colors: ThemeColors,
    llmConfig: LLMConfig,
    activeLanguageCode: String? = null,
    modifier: Modifier = Modifier,
    onLemmasExtracted: (List<CachedLemmaItem>) -> Unit = {},
    theme: ThemeConfig = LocalLexiThemeConfig.current
) {
    val context = LocalContext.current
    val resolvedLanguageCode = com.example.core.language.LanguageCatalog
        .normalizeToBcp47(activeLanguageCode)
        ?: com.example.core.language.StudyLanguageSettings.getInstance(context).getTargetLanguageSync()
        .orEmpty()
    val scope = rememberCoroutineScope()
    val tokens = LocalLexiTokens.current
    val primaryColor = colors.accent
    val mutedColor = colors.textSecondary
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.textSecondary,
        focusedPlaceholderColor = colors.textSecondary,
        unfocusedPlaceholderColor = colors.textSecondary,
        cursorColor = colors.accent
    )

    val voiceService = remember(context) {
        VoiceToTextLemmaService(context = context, scope = scope)
    }

    DisposableEffect(voiceService) {
        onDispose {
            voiceService.destroy()
        }
    }

    val isRecording by voiceService.isRecording.collectAsState()
    val transcript by voiceService.transcript.collectAsState()
    val isProcessing by voiceService.isProcessingLemmas.collectAsState()
    val extractedLemmas by voiceService.extractedLemmas.collectAsState()
    val statusMessage by voiceService.statusMessage.collectAsState()
    val soundLevel by voiceService.soundLevel.collectAsState()

    var manualTextInput by remember { mutableStateOf("") }
    var isInputFocused by remember { mutableStateOf(false) }

    LaunchedEffect(transcript) {
        if (transcript.isNotBlank()) {
            manualTextInput = transcript
        }
    }

    LaunchedEffect(manualTextInput, isInputFocused) {
        if (isInputFocused) {
            bringIntoViewRequester.bringIntoView()
        }
    }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            voiceService.startRecording(resolvedLanguageCode)
        } else {
            Toast.makeText(
                context,
                "Permissão de microfone necessária para gravação de voz.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    LexiSurfaceCard(
        theme = theme,
        modifier = modifier.testTag("voice_lemma_dictation_card"),
        highlighted = isRecording,
        highlightColor = if (isRecording) colors.warning else primaryColor,
        translucent = true,
        cornerRadius = tokens.radiusMedium,
        contentPadding = 16.dp
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isNarrow = maxWidth < 340.dp
            if (isNarrow) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = (if (isRecording) colors.warning else primaryColor).copy(alpha = 0.14f),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isRecording) Icons.Filled.Mic else Icons.Filled.KeyboardVoice,
                                    contentDescription = "Voice Dictation",
                                    tint = if (isRecording) colors.warning else primaryColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Voz & Lematização Gemini",
                                fontFamily = LexiFonts.Reading,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.chatBody,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Dite frases por voz para extração morfológica instantânea",
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelMedium,
                                color = mutedColor
                            )
                        }
                    }
                    LexiPillBadge(
                        text = if (isRecording) "Gravando..." else "Voice API",
                        containerColor = (if (isRecording) colors.warning else primaryColor).copy(alpha = 0.14f),
                        contentColor = if (isRecording) colors.warning else primaryColor,
                        borderColor = (if (isRecording) colors.warning else primaryColor).copy(alpha = 0.35f)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = (if (isRecording) colors.warning else primaryColor).copy(alpha = 0.14f),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isRecording) Icons.Filled.Mic else Icons.Filled.KeyboardVoice,
                                    contentDescription = "Voice Dictation",
                                    tint = if (isRecording) colors.warning else primaryColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Gravação de Voz & Lematização Gemini",
                                fontFamily = LexiFonts.Reading,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.chatBody,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Dite frases por voz para extração morfológica instantânea",
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelMedium,
                                color = mutedColor
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    LexiPillBadge(
                        text = if (isRecording) "Gravando..." else "Voice API",
                        containerColor = (if (isRecording) colors.warning else primaryColor).copy(alpha = 0.14f),
                        contentColor = if (isRecording) colors.warning else primaryColor,
                        borderColor = (if (isRecording) colors.warning else primaryColor).copy(alpha = 0.35f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Status bar & sound meter
        LexiSurfaceCard(
            theme = theme,
            containerColor = colors.background,
            translucent = true,
            showMeniscus = false,
            cornerRadius = 10.dp,
            contentPadding = 10.dp
        ) {
            Text(
                text = "Status: $statusMessage",
                fontFamily = LexiFonts.Ui,
                style = MaterialTheme.typography.labelMedium,
                color = if (isProcessing) primaryColor else mutedColor
            )
            AnimatedVisibility(visible = isRecording) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    LinearProgressIndicator(
                        progress = { soundLevel },
                        color = colors.warning,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Preview paginado da transcrição quando longa
        if (transcript.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            PagedTranscriptPreview(
                transcript = transcript,
                isRecording = isRecording,
                colors = colors,
                theme = theme
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Multi-line Text Field com heightIn + BringIntoView para manter foco e texto visíveis
        OutlinedTextField(
            value = manualTextInput,
            onValueChange = { manualTextInput = it },
            placeholder = {
                Text(
                    text = "Pressione 'Gravar Voz' ou digite um texto longo para extrair lemas...",
                    style = MaterialTheme.typography.chipLabel,
                    lineHeight = 18.sp
                )
            },
            textStyle = TextStyle(
                fontFamily = LexiFonts.Ui,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = colors.textPrimary
            ),
            colors = textFieldColors,
            singleLine = false,
            minLines = 2,
            maxLines = 6,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Default
            ),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 88.dp, max = 168.dp)
                .bringIntoViewRequester(bringIntoViewRequester)
                .onFocusChanged { focusState ->
                    isInputFocused = focusState.isFocused
                    if (focusState.isFocused) {
                        scope.launch {
                            bringIntoViewRequester.bringIntoView()
                        }
                    }
                }
                .testTag("voice_dictated_text_field")
        )

        Spacer(modifier = Modifier.height(12.dp))

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isNarrow = maxWidth < 340.dp
            if (isNarrow) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LexiActionButton(
                        text = if (isRecording) "Parar Gravação" else "Gravar Voz",
                        icon = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                        onClick = {
                            if (isRecording) {
                                voiceService.stopRecording()
                            } else if (hasMicPermission) {
                                voiceService.startRecording(resolvedLanguageCode)
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        theme = theme,
                        containerColor = if (isRecording) colors.warning else primaryColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_record_btn")
                    )

                    LexiActionButton(
                        text = if (isProcessing) "Analisando..." else "Extrair Lemas",
                        icon = Icons.Filled.AutoFixHigh,
                        isLoading = isProcessing,
                        enabled = !isProcessing && (transcript.isNotBlank() || manualTextInput.isNotBlank()),
                        onClick = {
                            val textToProcess = if (manualTextInput.isNotBlank()) manualTextInput else transcript
                            voiceService.extractLemmas(
                                text = textToProcess,
                                languageCode = resolvedLanguageCode,
                                llmConfig = llmConfig,
                                onComplete = onLemmasExtracted
                            )
                        },
                        theme = theme,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("extract_lemmas_btn")
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LexiActionButton(
                        text = if (isRecording) "Parar Gravação" else "Gravar Voz",
                        icon = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                        onClick = {
                            if (isRecording) {
                                voiceService.stopRecording()
                            } else if (hasMicPermission) {
                                voiceService.startRecording(resolvedLanguageCode)
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        theme = theme,
                        containerColor = if (isRecording) colors.warning else primaryColor,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_record_btn")
                    )

                    LexiActionButton(
                        text = if (isProcessing) "Analisando..." else "Extrair Lemas",
                        icon = Icons.Filled.AutoFixHigh,
                        isLoading = isProcessing,
                        enabled = !isProcessing && (transcript.isNotBlank() || manualTextInput.isNotBlank()),
                        onClick = {
                            val textToProcess = if (manualTextInput.isNotBlank()) manualTextInput else transcript
                            voiceService.extractLemmas(
                                text = textToProcess,
                                languageCode = resolvedLanguageCode,
                                llmConfig = llmConfig,
                                onComplete = onLemmasExtracted
                            )
                        },
                        theme = theme,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("extract_lemmas_btn")
                    )
                }
            }
        }

        // Shimmer Effect durante processamento da extração de lemas
        AnimatedVisibility(visible = isProcessing) {
            LemmaResultsShimmerCard(colors = colors)
        }

        // Área de exibição de novos lemas com Content Paging & Dynamic Auto-Scaling
        AnimatedVisibility(visible = !isProcessing && extractedLemmas.isNotEmpty()) {
            PagedExtractedLemmasSection(
                extractedLemmas = extractedLemmas,
                colors = colors,
                theme = theme,
                onLemmaClick = { item ->
                    Toast.makeText(
                        context,
                        "${item.lemma} (${item.pos}): ${item.translation}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )
        }
    }
}

@Composable
private fun PagedTranscriptPreview(
    transcript: String,
    isRecording: Boolean,
    colors: ThemeColors,
    theme: ThemeConfig
) {
    val pages = remember(transcript) { paginateShortText(transcript, maxChars = 180) }
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()

    LaunchedEffect(pages.size) {
        if (pagerState.currentPage >= pages.size) {
            pagerState.scrollToPage((pages.size - 1).coerceAtLeast(0))
        }
    }

    val autoFontSize = if (transcript.length > 140) 12.sp else 13.sp
    val autoLineHeight = if (transcript.length > 140) 16.5.sp else 18.sp

    LexiSurfaceCard(
        theme = theme,
        containerColor = colors.background,
        translucent = true,
        showMeniscus = false,
        cornerRadius = 10.dp,
        contentPadding = 10.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isRecording) "Ouvindo microfone..." else "Transcrição de Voz:",
                fontFamily = LexiFonts.Ui,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (isRecording) colors.warning else colors.textSecondary
            )
            if (pages.size > 1) {
                LexiPillBadge(
                    text = "Pág. ${pagerState.currentPage + 1}/${pages.size}",
                    containerColor = colors.accent.copy(alpha = 0.14f),
                    contentColor = colors.accent,
                    mono = true
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        if (pages.size == 1) {
            Text(
                text = pages.first(),
                fontFamily = LexiFonts.Ui,
                fontSize = autoFontSize,
                lineHeight = autoLineHeight,
                color = colors.textPrimary
            )
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                val pageText = pages.getOrNull(page).orEmpty()
                Text(
                    text = pageText,
                    fontFamily = LexiFonts.Ui,
                    fontSize = autoFontSize,
                    lineHeight = autoLineHeight,
                    color = colors.textPrimary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            CompactPagerBar(
                currentPage = pagerState.currentPage,
                totalPages = pages.size,
                colors = colors,
                onPrev = {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                },
                onNext = {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                }
            )
        }
    }
}

@Composable
private fun PagedExtractedLemmasSection(
    extractedLemmas: List<CachedLemmaItem>,
    colors: ThemeColors,
    theme: ThemeConfig,
    onLemmaClick: (CachedLemmaItem) -> Unit
) {
    val primaryColor = colors.accent

    Column(modifier = Modifier.padding(top = 14.dp)) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isNarrow = maxWidth < 340.dp
            val avgDensity = remember(extractedLemmas) {
                if (extractedLemmas.isEmpty()) 0
                else extractedLemmas.sumOf { it.lemma.length + it.translation.length } / extractedLemmas.size
            }
            val isDenseText = avgDensity > 26
            val itemsPerPage = when {
                isNarrow && isDenseText -> 3
                isNarrow -> 4
                isDenseText -> 4
                else -> 6
            }
            val titleSize = if (extractedLemmas.size > 8 || isDenseText) 12.sp else 13.sp
            val lemmaTitleSize = when {
                isNarrow && isDenseText -> 11.5.sp
                isNarrow || extractedLemmas.size > 10 || isDenseText -> 12.sp
                else -> 13.sp
            }

            val lemmaPages = remember(extractedLemmas, itemsPerPage) {
                extractedLemmas.chunked(itemsPerPage)
            }
            val pagerState = rememberPagerState(pageCount = { lemmaPages.size })
            val scope = rememberCoroutineScope()

            LaunchedEffect(lemmaPages.size) {
                if (pagerState.currentPage >= lemmaPages.size) {
                    pagerState.scrollToPage((lemmaPages.size - 1).coerceAtLeast(0))
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Lemas Morfológicos Extraídos (${extractedLemmas.size})",
                        fontFamily = LexiFonts.Ui,
                        fontWeight = FontWeight.Bold,
                        fontSize = titleSize,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (lemmaPages.size > 1) {
                        Spacer(modifier = Modifier.width(6.dp))
                        LexiPillBadge(
                            text = "Pág. ${pagerState.currentPage + 1}/${lemmaPages.size}",
                            containerColor = primaryColor.copy(alpha = 0.14f),
                            contentColor = primaryColor,
                            mono = true
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("extracted_lemmas_pager")
                ) { pageIdx ->
                    val pageItems = lemmaPages.getOrNull(pageIdx).orEmpty()
                    if (isNarrow) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pageItems.forEach { item ->
                                ExtractedLemmaTile(
                                    item = item,
                                    lemmaFontSize = lemmaTitleSize.value,
                                    colors = colors,
                                    theme = theme,
                                    onClick = { onLemmaClick(item) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pageItems.chunked(2).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowItems.forEach { item ->
                                        ExtractedLemmaTile(
                                            item = item,
                                            lemmaFontSize = lemmaTitleSize.value,
                                            colors = colors,
                                            theme = theme,
                                            onClick = { onLemmaClick(item) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (rowItems.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                if (lemmaPages.size > 1) {
                    Spacer(modifier = Modifier.height(8.dp))
                    CompactPagerBar(
                        currentPage = pagerState.currentPage,
                        totalPages = lemmaPages.size,
                        colors = colors,
                        onPrev = {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        },
                        onNext = {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExtractedLemmaTile(
    item: CachedLemmaItem,
    lemmaFontSize: Float,
    colors: ThemeColors,
    theme: ThemeConfig,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LexiSurfaceCard(
        theme = theme,
        containerColor = colors.accent.copy(alpha = 0.12f),
        highlighted = true,
        highlightColor = colors.accent,
        translucent = true,
        showMeniscus = false,
        cornerRadius = 10.dp,
        contentPadding = 10.dp,
        modifier = modifier
            .heightIn(min = 48.dp)
            .bouncingClickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.lemma,
                fontFamily = LexiFonts.Reading,
                fontWeight = FontWeight.Bold,
                fontSize = lemmaFontSize.sp,
                color = colors.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "[${item.pos}]",
                fontFamily = LexiFonts.Mono,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = item.translation,
            fontFamily = LexiFonts.Ui,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactPagerBar(
    currentPage: Int,
    totalPages: Int,
    colors: ThemeColors,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(
            onClick = onPrev,
            enabled = currentPage > 0,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Página anterior",
                tint = if (currentPage > 0) colors.accent else colors.textSecondary.copy(alpha = 0.35f)
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val windowStart = (currentPage - 2).coerceIn(0, (totalPages - 6).coerceAtLeast(0))
            val visibleCount = minOf(totalPages, 6)
            repeat(visibleCount) { offset ->
                val index = windowStart + offset
                Box(
                    modifier = Modifier
                        .size(if (index == currentPage) 7.dp else 5.dp)
                        .clip(CircleShape)
                        .background(
                            if (index == currentPage) colors.accent
                            else colors.textSecondary.copy(alpha = 0.35f)
                        )
                )
            }
        }

        IconButton(
            onClick = onNext,
            enabled = currentPage < totalPages - 1,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Próxima página",
                tint = if (currentPage < totalPages - 1) colors.accent else colors.textSecondary.copy(alpha = 0.35f)
            )
        }
    }
}

private fun paginateShortText(text: String, maxChars: Int): List<String> {
    val clean = text.trim()
    if (clean.length <= maxChars) return listOf(clean)

    val words = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
    val pages = mutableListOf<String>()
    val current = StringBuilder()

    for (word in words) {
        val nextLen = if (current.isEmpty()) word.length else current.length + 1 + word.length
        if (nextLen > maxChars && current.isNotEmpty()) {
            pages.add(current.toString())
            current.clear()
        }
        if (current.isNotEmpty()) current.append(" ")
        current.append(word)
    }
    if (current.isNotEmpty()) pages.add(current.toString())
    return pages.ifEmpty { listOf(clean) }
}
