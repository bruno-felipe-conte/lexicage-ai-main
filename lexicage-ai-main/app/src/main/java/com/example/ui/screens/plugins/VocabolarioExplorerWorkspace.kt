package com.example.ui.screens.plugins

import com.example.ui.theme.onColorFor
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.LexiFonts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LexiCoreBridge
import com.example.data.LexiPluginEvent
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.model.Tier
import com.example.model.VocabolarioItem
import com.example.model.VocabolarioTier
import com.example.ui.components.ActionEmphasis
import com.example.ui.components.ImportTextDialog
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiExpandableDrawer
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.components.horizontalEdgeFade
import com.example.ui.perf.intentPrefetch
import com.example.ui.theme.bounceClick
import com.example.ui.theme.bouncingClickable
import kotlin.math.roundToInt
import com.example.ui.theme.chatBody

/**
 * Plugin: Explorador & Dicionário de Vocabulário (vocabolario)
 * Opera exclusivamente sobre as palavras aprendidas dos documentos e textos estudados.
 * Integra propriedades do ecossistema de aprendizagem de italiano:
 * - ❤️ Favoritos (persistência reativa e filtro dedicado)
 * - ⚠️ Difíceis (sinalizadas a partir do Flashcard quando plugado)
 * - 🙈 Ocultar PT / 🙈 Ocultar IT (Modo Auto-teste com revelação individual ao toque)
 */
@Composable
fun VocabolarioExplorerWorkspace(
    bridge: LexiCoreBridge,
    theme: ThemeConfig
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val uiFont = LexiFonts.Ui
    val serifFont = LexiFonts.Reading
    val monoFont = LexiFonts.Mono

    val lemmasFromBridge by bridge.lemmasState.collectAsState()
    val favoritesSet by bridge.favoritesSetState.collectAsState()
    val difficultSet by bridge.difficultSetState.collectAsState()

    var showPasteDialog by remember { mutableStateOf(false) }

    // Converte os lemas reais para VocabolarioItem aplicando os estados reativos
    val userItems = remember(lemmasFromBridge, favoritesSet, difficultSet, bridge.activeTargetLanguage) {
        lemmasFromBridge.map { it.toVocabolarioItem(favoritesSet, difficultSet, bridge.activeTargetLanguage) }
    }

    var searchQuery by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            debouncedQuery = ""
        } else {
            delay(300)
            debouncedQuery = searchQuery
        }
    }
    var selectedTierFilter by remember { mutableStateOf<String?>("Todos") }
    var showOnlyFavorites by remember { mutableStateOf(false) }
    var showOnlyDifficult by remember { mutableStateOf(false) }

    // Auto-teste (inspirado no blurColuna de vocab.js)
    var hidePt by remember { mutableStateOf(false) }
    var hideIt by remember { mutableStateOf(false) }
    var revealedItemIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var expandedItemId by remember { mutableStateOf<String?>(null) }

    val countFav = remember(userItems) { userItems.count { it.isFavorite } }
    val countDiff = remember(userItems) { userItems.count { it.isDifficult } }

    val masteredCount = remember(lemmasFromBridge) {
        lemmasFromBridge.count { it.retentionState >= 3 }
    }
    val userTier = remember(masteredCount) {
        VocabolarioTier.fromCount(masteredCount)
    }

    if (showPasteDialog) {
        ImportTextDialog(
            theme = theme,
            onDismiss = { showPasteDialog = false },
            onExtractText = { title, text ->
                bridge.onIngestRawText(title, text)
                showPasteDialog = false
            }
        )
    }

    if (lemmasFromBridge.isEmpty()) {
        LexiSurfaceCard(
            theme = theme,
            translucent = true,
            cornerRadius = 16.dp,
            contentPadding = 24.dp,
            modifier = Modifier.padding(16.dp)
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
                    text = "Explorador de Vocabulário Vazio",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "O explorador de vocabulário é construído exclusivamente a partir dos textos e documentos que você estuda!",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                LexiActionButton(
                    text = "Colar Texto para Aprender",
                    icon = Icons.Default.ContentPaste,
                    onClick = { showPasteDialog = true },
                    theme = theme,
                    emphasis = ActionEmphasis.PRIMARY,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                val sampleEntry = com.example.core.language.LanguageCatalog.entryOrNull(bridge.activeTargetLanguage)
                val sampleSeed = com.example.core.language.LanguageCatalog.demoSeedFor(bridge.activeTargetLanguage)
                if (sampleEntry != null) {
                    LexiActionButton(
                        text = "Carregar Documento de Amostra",
                        icon = Icons.Default.AutoAwesome,
                        onClick = {
                            val words = sampleSeed?.lemmas?.map { it.lemma }?.take(6)
                                ?.ifEmpty { sampleSeed.text.split(Regex("\\s+")).filter { it.length >= 4 }.distinct().take(6) }
                                ?: emptyList()
                            if (words.isNotEmpty()) {
                                bridge.onExtractLemmas(sampleEntry.sampleLiteratureTitle, words)
                                bridge.onEmitEvent(
                                    LexiPluginEvent.OnLemmaExtracted(
                                        sourceTitle = sampleEntry.sampleLiteratureTitle,
                                        count = words.size,
                                        words = words
                                    )
                                )
                            }
                        },
                        theme = theme,
                        emphasis = ActionEmphasis.SECONDARY,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        return
    }

    val filteredItems = remember(
        userItems,
        debouncedQuery,
        selectedTierFilter,
        showOnlyFavorites,
        showOnlyDifficult
    ) {
        val q = debouncedQuery.trim().lowercase()
        userItems.filter { item ->
            val matchesSearch = q.isBlank() ||
                item.lemma.lowercase().contains(q) ||
                item.translationPt.lowercase().contains(q) ||
                item.ipa.lowercase().contains(q)

            val matchesTier = selectedTierFilter == "Todos" || item.levelTemple.contains(selectedTierFilter ?: "")
            val matchesFav = !showOnlyFavorites || item.isFavorite
            val matchesDiff = !showOnlyDifficult || item.isDifficult

            matchesSearch && matchesTier && matchesFav && matchesDiff
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp)
            .testTag("vocabolario_explorer_workspace")
    ) {
        // Banner Superior: Nível Lexical + Controles de Auto-teste (Ocultar PT / Ocultar IT)
        LexiSurfaceCard(
            theme = theme,
            translucent = true,
            cornerRadius = 14.dp,
            contentPadding = 12.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = userTier.badge, style = MaterialTheme.typography.headlineSmall)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = "Nível Lexical: ${userTier.title}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent
                        )
                        Text(
                            text = "$masteredCount lemas dominados no ecossistema",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = monoFont,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.textSecondary
                        )
                    }
                }

                // Botões de Auto-teste (Ocultar PT / Ocultar IT)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // 🙈 Ocultar PT
                    Surface(
                        color = if (hidePt) colors.accentSoft else colors.surface,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, if (hidePt) colors.accent else colors.border),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .bouncingClickable {
                                hidePt = !hidePt
                                if (hidePt) hideIt = false
                                revealedItemIds = emptySet()
                            }
                            .testTag("btn_vocab_ocultar_pt")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (hidePt) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Ocultar PT",
                                tint = if (hidePt) colors.accent else colors.textSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "🙈 PT",
                                maxLines = 1,
                                softWrap = false,
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (hidePt) colors.accent else colors.textPrimary
                            )
                        }
                    }

                    // 🙈 Ocultar IT
                    Surface(
                        color = if (hideIt) colors.warningSoft else colors.surface,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, if (hideIt) colors.warning else colors.border),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .bouncingClickable {
                                hideIt = !hideIt
                                if (hideIt) hidePt = false
                                revealedItemIds = emptySet()
                            }
                            .testTag("btn_vocab_ocultar_it")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (hideIt) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Ocultar IT",
                                tint = if (hideIt) colors.warning else colors.textSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "🙈 IT",
                                maxLines = 1,
                                softWrap = false,
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (hideIt) colors.warning else colors.textPrimary
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Gaveta Expansível: Distribuição de Pareto 80/20 & Cobertura
        val essentialCount = remember(lemmasFromBridge) {
            lemmasFromBridge.count { it.tier == Tier.ESSENTIAL }
        }
        val nicheCount = remember(lemmasFromBridge) {
            lemmasFromBridge.count { it.tier == Tier.NICHE }
        }
        LexiExpandableDrawer(
            title = "Análise de Pareto (80/20) & Cobertura",
            subtitle = "$essentialCount essenciais • $nicheCount nicho no documento",
            icon = Icons.Default.PieChart,
            badgeText = "80/20",
            theme = theme
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Princípio de Pareto Lexical:",
                    fontFamily = uiFont,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.accent
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "As 20% das palavras mais frequentes cobrem até 80% da compreensão do texto. Priorize os lemas classificados como 'Essenciais' para atingir fluência rápida de leitura.",
                    fontFamily = uiFont,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    lineHeight = 15.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Barra de Busca
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Buscar termo ou tradução...", style = MaterialTheme.typography.labelMedium) },
            leadingIcon = {
                Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { searchQuery = "" },
                        modifier = Modifier.size(48.dp).bounceClick()
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Limpar busca", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.card,
                unfocusedContainerColor = colors.card,
                focusedBorderColor = colors.accent,
                unfocusedBorderColor = colors.border,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Filtros Rápidos: ❤️ Favoritos, ⚠️ Difíceis e Categorias (edge fade + escala calma)
        val filtersScrollState = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalEdgeFade(
                    showStart = filtersScrollState.canScrollBackward,
                    showEnd = filtersScrollState.canScrollForward
                )
                .horizontalScroll(filtersScrollState),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Chip: ❤️ Favoritos
            Box(
                modifier = Modifier
                    .heightIn(min = tokens.touchTargetMin)
                    .bouncingClickable { showOnlyFavorites = !showOnlyFavorites }
                    .testTag("filter_favoritos"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = if (showOnlyFavorites) colors.accentSoft else colors.surface,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, if (showOnlyFavorites) colors.accent else colors.border),
                    modifier = Modifier.heightIn(min = tokens.visualChipHeight)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "❤️", style = MaterialTheme.typography.labelSmall)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Favoritos ($countFav)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = uiFont,
                                fontSize = 11.sp,
                                fontFeatureSettings = "tnum",
                                fontWeight = if (showOnlyFavorites) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (showOnlyFavorites) colors.accent else colors.textPrimary,
                            softWrap = false
                        )
                    }
                }
            }

            // Chip: ⚠️ Difíceis
            Box(
                modifier = Modifier
                    .heightIn(min = tokens.touchTargetMin)
                    .bouncingClickable { showOnlyDifficult = !showOnlyDifficult }
                    .testTag("filter_dificeis"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = if (showOnlyDifficult) colors.warningSoft else colors.surface,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, if (showOnlyDifficult) colors.warning else colors.border),
                    modifier = Modifier.heightIn(min = tokens.visualChipHeight)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "⚠️", style = MaterialTheme.typography.labelSmall)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Difíceis ($countDiff)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = uiFont,
                                fontSize = 11.sp,
                                fontFeatureSettings = "tnum",
                                fontWeight = if (showOnlyDifficult) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (showOnlyDifficult) colors.warning else colors.textPrimary,
                            softWrap = false
                        )
                    }
                }
            }

            // Categorias de Tier
            listOf("Todos", "Essenciais", "Nicho").forEach { tierFilter ->
                val isSelected = selectedTierFilter == tierFilter && !showOnlyFavorites && !showOnlyDifficult
                Box(
                    modifier = Modifier
                        .heightIn(min = tokens.touchTargetMin)
                        .bouncingClickable {
                            selectedTierFilter = tierFilter
                            showOnlyFavorites = false
                            showOnlyDifficult = false
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = if (isSelected) colors.accent else colors.surface,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, if (isSelected) colors.accent else colors.border),
                        modifier = Modifier.heightIn(min = tokens.visualChipHeight)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = tierFilter,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = uiFont,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (isSelected) onColorFor(colors.accent) else colors.textPrimary,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Lista de Itens do Vocabulário do Usuário
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredItems, key = { it.id }) { item ->
                val isExpanded = expandedItemId == item.id
                val isRevealed = revealedItemIds.contains(item.id)

                LexiSurfaceCard(
                    theme = theme,
                    translucent = true,
                    highlighted = isExpanded,
                    highlightColor = colors.accent,
                    cornerRadius = 14.dp,
                    contentPadding = 12.dp,
                    modifier = Modifier.bouncingClickable {
                        expandedItemId = if (isExpanded) null else item.id
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Coluna Esquerda: Áudio + Termo em Italiano
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { bridge.onSpeakText(item.lemma) },
                                    modifier = Modifier
                                        .size(tokens.touchTargetMin)
                                        .intentPrefetch(key = item.id) {
                                            bridge.onPrefetchAudio(item.lemma)
                                        }
                                        .bounceClick()
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Ouvir",
                                        tint = colors.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(6.dp))

                                Column {
                                    // Se hideIt estiver ativo e não revelado, mostra botão de toque para revelar
                                    if (hideIt && !isRevealed) {
                                        Surface(
                                            color = colors.warningSoft,
                                            shape = MaterialTheme.shapes.extraSmall,
                                            border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.4f)),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .bouncingClickable {
                                                    revealedItemIds = revealedItemIds + item.id
                                                }
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = "🙈 [ IT Oculto • Toque ]",
                                                    fontFamily = monoFont,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.warning
                                                )
                                            }
                                        }
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = if (hideIt && isRevealed) {
                                                Modifier
                                                    .heightIn(min = 48.dp)
                                                    .bouncingClickable {
                                                        revealedItemIds = revealedItemIds - item.id
                                                    }
                                            } else Modifier
                                        ) {
                                            Text(
                                                text = item.lemma,
                                                fontFamily = serifFont,
                                                style = MaterialTheme.typography.chatBody,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textPrimary
                                            )
                                            if (hideIt && isRevealed) {
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(text = "👁️", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(2.dp))

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "${item.pos} • ${item.genderPlural}",
                                            fontFamily = monoFont,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary
                                        )
                                        if (item.isDifficult) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                color = colors.warningSoft,
                                                shape = MaterialTheme.shapes.extraSmall
                                            ) {
                                                Text(
                                                    text = "⚠️ Difícil",
                                                    fontFamily = uiFont,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.warning,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Coluna Direita: Tradução PT + Botão Favorito ❤️
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(horizontalAlignment = Alignment.End) {
                                    if (hidePt && !isRevealed) {
                                        Surface(
                                            color = colors.accentSoft,
                                            shape = MaterialTheme.shapes.extraSmall,
                                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.4f)),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .bouncingClickable {
                                                    revealedItemIds = revealedItemIds + item.id
                                                }
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = "🙈 [ PT Oculto • Toque ]",
                                                    fontFamily = monoFont,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.accent
                                                )
                                            }
                                        }
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = if (hidePt && isRevealed) {
                                                Modifier
                                                    .heightIn(min = 48.dp)
                                                    .bouncingClickable {
                                                        revealedItemIds = revealedItemIds - item.id
                                                    }
                                            } else Modifier
                                        ) {
                                            Text(
                                                text = item.translationPt,
                                                fontFamily = uiFont,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = colors.accent
                                            )
                                            if (hidePt && isRevealed) {
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(text = "👁️", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }

                                    Text(
                                        text = item.levelTemple,
                                        fontFamily = monoFont,
                                        fontSize = 9.sp,
                                        color = colors.textSecondary
                                    )
                                }

                                Spacer(modifier = Modifier.width(6.dp))

                                // Botão de Favorito ❤️ / 🤍
                                IconButton(
                                    onClick = { bridge.onToggleFavorite(item.id) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .bounceClick()
                                ) {
                                    Icon(
                                        imageVector = if (item.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = "Favoritar",
                                        tint = if (item.isFavorite) LocalLexiTokens.current.favorite else colors.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        // Detalhes extras se expandido
                        AnimatedVisibility(visible = isExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                            ) {
                                Surface(
                                    color = colors.surface,
                                    shape = MaterialTheme.shapes.extraSmall,
                                    border = BorderStroke(0.5.dp, colors.border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "“${item.exampleSentenceIt}”",
                                            fontFamily = serifFont,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.textPrimary
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = item.exampleSentencePt,
                                            fontFamily = uiFont,
                                            style = MaterialTheme.typography.labelSmall,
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
    }
}

private fun LemmaItem.toVocabolarioItem(
    favorites: Set<String>,
    difficults: Set<String>,
    languageCode: String? = null
): VocabolarioItem {
    val fav = this.isFavorite || favorites.contains(id) || favorites.contains(lemma.lowercase())
    val diff = this.isDifficult || difficults.contains(id) || difficults.contains(lemma.lowercase())

    return VocabolarioItem(
        id = id,
        lemma = lemma,
        translationPt = translation,
        pos = pos.ifBlank { com.example.core.language.LanguageCatalog.guessPosFor(lemma, languageCode) },
        genderPlural = variations.joinToString(", ") { "${it.form} (${it.count}x)" }.ifBlank { "variável" },
        ipa = com.example.core.language.LanguageCatalog.approximateIpaFor(languageCode, lemma),
        levelTemple = if (tier == Tier.ESSENTIAL) "Essenciais (80/20)" else "Nicho do Documento",
        exampleSentenceIt = exampleSentence.ifBlank { "Termo registrado: $lemma." },
        exampleSentencePt = "Exemplo registrado no texto estudado.",
        isFavorite = fav,
        isDifficult = diff,
        frequencyRank = (priorityScore).roundToInt().coerceAtLeast(1)
    )
}
