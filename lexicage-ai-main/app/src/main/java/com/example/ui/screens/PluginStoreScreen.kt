package com.example.ui.screens

import com.example.ui.screens.plugins.AnkiNotionConnectorWorkspace
import com.example.ui.screens.plugins.DialoghiContextualWorkspace
import com.example.ui.screens.plugins.FSRSFlashcardsWorkspace
import com.example.ui.screens.plugins.GoogleDocsConnectorWorkspace
import com.example.ui.screens.plugins.GradedStorytellerWorkspace
import com.example.ui.screens.plugins.ImitazioneShadowingWorkspace
import com.example.ui.screens.plugins.ItalianArticleReaderWorkspace
import com.example.ui.screens.plugins.LyricWordSyncWorkspace
import com.example.ui.screens.plugins.ObsidianVaultSyncWorkspace
import com.example.ui.screens.plugins.ShadowingProsodyLabWorkspace
import com.example.ui.screens.plugins.SocraticCageRoleplayWorkspace
import com.example.ui.screens.plugins.StorieFilosofiaWorkspace
import com.example.ui.screens.plugins.VocabolarioExplorerWorkspace
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Sync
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLanguage
import com.example.data.LexiCoreBridge
import com.example.data.LexiPluginEvent
import com.example.data.PluginCategory
import com.example.data.PluginDescriptor
import com.example.data.PluginLifecycleState
import com.example.data.PluginRegistry
import com.example.data.RegisteredLexiPlugin
import com.example.model.ThemeConfig
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiEmptyState
import com.example.ui.components.LexiSectionHeader
import com.example.ui.components.LexiPillBadge
import com.example.ui.components.LexiSegmentedControl
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.components.bouncingClickable
import com.example.ui.components.horizontalEdgeFade
import com.example.ui.components.lexiVolumetricGlassBorder
import com.example.ui.components.lexiWaterMeniscus
import com.example.ui.screens.plugins.StorieFilosofiaWorkspace
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bounceClick
import java.util.Locale
import com.example.ui.theme.chipLabel
import com.example.ui.theme.chatBody

enum class PluginStoreFilter(
    val labelPt: String,
    val labelIt: String
) {
    ALL("Todos", "Tutti"),
    INSTALLED("Instalados", "Installati"),
    AVAILABLE("Disponíveis", "Disponibili"),
    STUDY("Estudo", "Studio"),
    AUDIO("Áudio & Fala", "Audio & Voce"),
    CONNECTORS("Conectores", "Connettori")
}

fun iconForPlugin(pluginId: String): ImageVector = when (pluginId) {
    PluginRegistry.PLUGIN_STORIE_STUDIO -> Icons.Default.AutoStories
    PluginRegistry.PLUGIN_FLASHCARDS -> Icons.Default.Style
    PluginRegistry.PLUGIN_VOCABOLARIO -> Icons.AutoMirrored.Filled.MenuBook
    PluginRegistry.PLUGIN_IMITAZIONE -> Icons.Default.RecordVoiceOver
    PluginRegistry.PLUGIN_DIALOGHI -> Icons.Default.ChatBubble
    PluginRegistry.PLUGIN_ANKI_NOTION -> Icons.Default.Sync
    PluginRegistry.PLUGIN_ITALIAN_READER -> Icons.Default.Newspaper
    PluginRegistry.PLUGIN_OBSIDIAN_VAULT -> Icons.Default.BookmarkAdd
    PluginRegistry.PLUGIN_LYRIC_SYNC -> Icons.Default.MusicNote
    PluginRegistry.PLUGIN_SOCRATIC_CAGE -> Icons.Default.AutoAwesome
    PluginRegistry.PLUGIN_GRADED_STORY -> Icons.Default.AutoStories
    PluginRegistry.PLUGIN_SHADOWING_LAB -> Icons.Default.GraphicEq
    else -> Icons.Default.Extension
}

fun bindPluginRegistryUIContracts(pluginRegistry: PluginRegistry) {
    val catalog = PluginRegistry.DEFAULT_CATALOG
    catalog.forEach { descriptor ->
        val contract = RegisteredLexiPlugin(
            descriptor = descriptor,
            onInitCallback = { bridge ->
                bridge.publishEvent(
                    LexiPluginEvent.OnPluginLifecycleChanged(
                        descriptor.id,
                        PluginLifecycleState.INITIALIZED
                    )
                )
            },
            onInstallCallback = { bridge ->
                bridge?.publishEvent(
                    LexiPluginEvent.OnPluginLifecycleChanged(
                        descriptor.id,
                        PluginLifecycleState.INSTALLED
                    )
                )
            },
            onUninstallCallback = { bridge ->
                bridge?.publishEvent(
                    LexiPluginEvent.OnPluginLifecycleChanged(
                        descriptor.id,
                        PluginLifecycleState.AVAILABLE
                    )
                )
            },
            contentRenderer = { bridge, theme ->
                RenderPluginContractContent(
                    pluginId = descriptor.id,
                    bridge = bridge,
                    currentTheme = theme
                )
            }
        )
        pluginRegistry.registerContract(contract)
    }
}

@Composable
fun PluginStoreScreen(
    plugins: List<PluginDescriptor>,
    currentTheme: ThemeConfig,
    currentLanguage: AppLanguage,
    onDownloadPlugin: (String) -> Unit,
    onUninstallPlugin: (String) -> Unit,
    onOpenPlugin: (String) -> Unit,
    onTogglePinPlugin: (String) -> Unit,
    activeTargetLanguage: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = currentTheme.colors
    val tokens = LocalLexiTokens.current
    var selectedFilter by remember { mutableStateOf(PluginStoreFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    androidx.compose.runtime.LaunchedEffect(selectedFilter) {
        listState.scrollToItem(0)
    }

    val isItalianTarget = remember(activeTargetLanguage) {
        com.example.core.language.LanguageCatalog.normalizeIsoCode(activeTargetLanguage) ==
            com.example.core.language.LanguageCatalog.italianIsoCode
    }
    val visibleCatalogPlugins = remember(plugins, isItalianTarget, activeTargetLanguage) {
        plugins.filter { !it.isCuratedItalianOnly || isItalianTarget || activeTargetLanguage.isNullOrBlank() }
    }
    val installedPlugins = remember(plugins) { plugins.filter { it.isInstalled } }

    val filteredPlugins = remember(visibleCatalogPlugins, selectedFilter, searchQuery) {
        visibleCatalogPlugins.filter { plugin ->
            val matchesFilter = when (selectedFilter) {
                PluginStoreFilter.ALL -> true
                PluginStoreFilter.INSTALLED -> plugin.isInstalled
                PluginStoreFilter.AVAILABLE -> !plugin.isInstalled
                PluginStoreFilter.STUDY -> plugin.category == PluginCategory.STUDY_TOOL
                PluginStoreFilter.AUDIO -> plugin.category == PluginCategory.AUDIO_IMMERSION
                PluginStoreFilter.CONNECTORS -> plugin.category == PluginCategory.CONNECTOR
            }
            val q = searchQuery.trim().lowercase(Locale.ROOT)
            val matchesQuery = q.isEmpty() ||
                plugin.namePt.lowercase(Locale.ROOT).contains(q) ||
                plugin.descriptionPt.lowercase(Locale.ROOT).contains(q) ||
                plugin.id.lowercase(Locale.ROOT).contains(q)
            matchesFilter && matchesQuery
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("plugin_store_screen")
    ) {
        // Cabeçalho compacto sem redundância de abas (E55 / RF-161)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Recursos extras",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp),
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                val activeBadgeText = if (installedPlugins.size == 1) "1 ativo" else "${installedPlugins.size} ativos"
                LexiPillBadge(
                    text = "${visibleCatalogPlugins.size} • $activeBadgeText",
                    containerColor = colors.surface,
                    contentColor = colors.textSecondary,
                    borderColor = colors.border,
                    mono = true
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag(if (selectedFilter == PluginStoreFilter.INSTALLED) "plugin_installed_list" else "plugin_catalog_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "plugin_store_search_and_filters") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Search bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Buscar plugin",
                                tint = colors.textSecondary
                            )
                        },
                        placeholder = {
                            Text(
                                text = "Buscar plugin ou ferramenta...",
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.chipLabel,
                                color = colors.textSecondary
                            )
                        },
                        shape = RoundedCornerShape(tokens.radiusMedium),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.border,
                            focusedContainerColor = tokens.surfaceTranslucent,
                            unfocusedContainerColor = tokens.surfaceTranslucent,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            focusedPlaceholderColor = colors.textSecondary,
                            unfocusedPlaceholderColor = colors.textSecondary,
                            cursorColor = colors.accent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("plugin_search_input")
                    )

                    // Standardized Liquid Glass Filter Capsule (>= 48dp por pílula)
                    val filterScrollState = rememberScrollState()
                    Surface(
                        shape = RoundedCornerShape(tokens.radiusPill),
                        color = tokens.surfaceTranslucent,
                        border = BorderStroke(
                            width = 1.dp,
                            brush = lexiVolumetricGlassBorder(currentTheme, tokens.cardElevatedBorder)
                        ),
                        shadowElevation = tokens.elevationSubtle,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .lexiWaterMeniscus(theme = currentTheme, meniscusColor = tokens.meniscusHighlight)
                                .padding(4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalEdgeFade(
                                        showStart = filterScrollState.canScrollBackward,
                                        showEnd = filterScrollState.canScrollForward
                                    )
                                    .horizontalScroll(filterScrollState),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PluginStoreFilter.entries.forEach { filter ->
                                    val isSelected = selectedFilter == filter
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = tokens.touchTargetMin)
                                            .bouncingClickable { selectedFilter = filter }
                                            .testTag("plugin_filter_${filter.name}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(tokens.radiusPill),
                                            color = if (isSelected) colors.card else Color.Transparent,
                                            shadowElevation = if (isSelected) 1.dp else 0.dp,
                                            border = if (isSelected) {
                                                BorderStroke(
                                                    width = 0.75.dp,
                                                    color = colors.accent.copy(alpha = if (currentTheme.isDark) 0.55f else 0.35f)
                                                )
                                            } else {
                                                null
                                            },
                                            modifier = Modifier.heightIn(min = tokens.visualChipHeight)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    text = filter.labelPt,
                                                    fontFamily = LexiFonts.Ui,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSelected) colors.accent else colors.textPrimary.copy(alpha = 0.78f),
                                                    maxLines = 1,
                                                    softWrap = false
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

            if (filteredPlugins.isEmpty()) {
                item(key = "empty_plugins_state") {
                    LexiEmptyState(
                        icon = Icons.Default.Extension,
                        title = "Nenhum plugin encontrado",
                        description = "Tente limpar a busca ou selecionar o filtro 'Todos'.",
                        theme = currentTheme
                    )
                }
            } else {
                val groupedSections = StudyIntentGrouping.groupByIntent(filteredPlugins, currentLanguage)
                groupedSections.forEach { section ->
                    item(key = "intent_header_${section.intent.name}") {
                        LexiSectionHeader(
                            title = section.title,
                            subtitle = section.subtitle,
                            theme = currentTheme,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .testTag("study_intent_header_${section.intent.name}")
                        )
                    }
                    items(section.plugins, key = { it.id }) { plugin ->
                        Box(modifier = Modifier.animateItem()) {
                            PluginCatalogCard(
                                plugin = plugin,
                                currentTheme = currentTheme,
                                currentLanguage = currentLanguage,
                                activeTargetLanguage = activeTargetLanguage,
                                onDownload = { onDownloadPlugin(plugin.id) },
                                onUninstall = { onUninstallPlugin(plugin.id) },
                                onOpen = { onOpenPlugin(plugin.id) },
                                onTogglePin = { onTogglePinPlugin(plugin.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PluginCatalogCard(
    plugin: PluginDescriptor,
    currentTheme: ThemeConfig,
    currentLanguage: AppLanguage,
    activeTargetLanguage: String? = null,
    onDownload: () -> Unit,
    onUninstall: () -> Unit,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit
) {
    val colors = currentTheme.colors
    val tokens = LocalLexiTokens.current
    val langSuffix = buildString {
        if (plugin.isCuratedItalianOnly && com.example.core.language.LanguageCatalog.normalizeIsoCode(activeTargetLanguage) != com.example.core.language.LanguageCatalog.italianIsoCode) {
            append(" • ${com.example.core.language.LanguageCatalog.nameOf(com.example.core.language.LanguageCatalog.italianIsoCode)}")
        }
        if (plugin.isExperimental) {
            append(" • Beta")
        }
    }

    LexiSurfaceCard(
        theme = currentTheme,
        highlighted = plugin.isInstalled,
        highlightColor = colors.accent,
        translucent = true,
        showMeniscus = true,
        cornerRadius = tokens.radiusMedium,
        contentPadding = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("plugin_card_${plugin.id}")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(tokens.radiusSmall),
                    color = colors.accentSoft,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(text = plugin.iconGlyph, style = MaterialTheme.typography.headlineSmall)
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = plugin.title(currentLanguage),
                        fontFamily = LexiFonts.Reading,
                        style = MaterialTheme.typography.chatBody,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "v${plugin.version} • ${plugin.sizeKb} KB • ${plugin.category.labelPt}$langSuffix",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = LexiFonts.Mono,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colors.textSecondary
                    )
                }

                LexiPillBadge(
                    text = plugin.statusLabel(currentLanguage),
                    containerColor = if (plugin.isInstalled) colors.successSoft else colors.background.copy(alpha = 0.72f),
                    contentColor = if (plugin.isInstalled) colors.success else colors.textSecondary,
                    borderColor = if (plugin.isInstalled) colors.success.copy(alpha = 0.25f) else colors.border.copy(alpha = 0.50f),
                    mono = true,
                    modifier = Modifier.testTag("plugin_status_badge_${plugin.id}")
                )
            }

            Text(
                text = plugin.description(currentLanguage),
                fontFamily = LexiFonts.Ui,
                style = MaterialTheme.typography.labelMedium,
                lineHeight = 18.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                color = colors.textSecondary
            )

            if (plugin.isDownloading) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { plugin.downloadProgress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(MaterialTheme.shapes.extraSmall),
                        color = colors.accent,
                        trackColor = colors.border
                    )
                    Text(
                        text = "Baixando e validando contrato...",
                        fontFamily = LexiFonts.Mono,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accent
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (plugin.isInstalled) {
                    LexiActionButton(
                        text = "Abrir Módulo",
                        onClick = onOpen,
                        theme = currentTheme,
                        icon = iconForPlugin(plugin.id),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("button_open_plugin_${plugin.id}")
                    )

                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier
                            .size(tokens.touchTargetMin)
                            .bounceClick()
                            .testTag("button_pin_plugin_${plugin.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = if (plugin.isPinnedToTopBar) {
                                "Desafixar da barra superior"
                            } else {
                                "Fixar na barra superior"
                            },
                            tint = if (plugin.isPinnedToTopBar) colors.accent else colors.textSecondary
                        )
                    }

                    IconButton(
                        onClick = onUninstall,
                        modifier = Modifier
                            .size(tokens.touchTargetMin)
                            .bounceClick()
                            .testTag("button_uninstall_plugin_${plugin.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Desinstalar plugin",
                            tint = colors.textSecondary
                        )
                    }
                } else {
                    LexiActionButton(
                        text = if (plugin.isDownloading) {
                            "Instalando..."
                        } else {
                            "Baixar & Instalar (${plugin.sizeKb} KB)"
                        },
                        onClick = onDownload,
                        theme = currentTheme,
                        icon = Icons.Default.Download,
                        isLoading = plugin.isDownloading,
                        enabled = !plugin.isDownloading,
                        containerColor = colors.accentSoft,
                        contentColor = colors.accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("button_install_plugin_${plugin.id}")
                    )
                }
            }
        }
    }
}

@Composable
fun ActivePluginWorkspaceModal(
    pluginId: String,
    bridge: LexiCoreBridge,
    currentTheme: ThemeConfig,
    onClose: () -> Unit,
    pluginRegistry: PluginRegistry? = null,
    fsrsInitialFilter: String? = null,
    fsrsInitialCardId: String? = null,
    modifier: Modifier = Modifier
) {
    BackHandler { onClose() }

    val colors = currentTheme.colors
    val tokens = LocalLexiTokens.current
    val descriptor = PluginRegistry.DEFAULT_CATALOG.firstOrNull { it.id == pluginId }
    val title = descriptor?.title(bridge.currentLanguage) ?: pluginId
    val iconGlyph = descriptor?.iconGlyph ?: "🧩"
    val lastEvent by bridge.lastEventState.collectAsState()
    // PL4a: contexto (conversa/documentos) com que o plugin foi aberto a partir do chat.
    val launchContext = pluginRegistry?.launchContext?.collectAsState()?.value

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        colors.background.copy(alpha = 0.88f),
                        colors.accentSoft.copy(alpha = if (currentTheme.isDark) 0.18f else 0.24f),
                        colors.background.copy(alpha = 0.94f)
                    )
                )
            )
            .safeDrawingPadding()
    ) {
        // Halo difuso de fundo (desfoque restrito à camada ambiente em API 31+, sem borrar o texto do modal)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(20.dp) else Modifier)
                .background(
                    Brush.radialGradient(
                        listOf(
                            colors.accent.copy(alpha = if (currentTheme.isDark) 0.10f else 0.08f),
                            colors.background.copy(alpha = 0.0f)
                        )
                    )
                )
        )

        Surface(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 14.dp)
                .imePadding()
                .testTag("active_plugin_workspace_$pluginId"),
            shape = RoundedCornerShape(tokens.radiusModal),
            color = tokens.surfaceModalTranslucent,
            border = BorderStroke(
                width = 1.2.dp,
                brush = lexiVolumetricGlassBorder(currentTheme, tokens.cardElevatedBorder)
            ),
            shadowElevation = tokens.elevationFloating
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Modal Header translúcido com menisco d'água na borda superior
                Surface(
                    color = tokens.surfaceTranslucent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .lexiWaterMeniscus(theme = currentTheme, meniscusColor = tokens.meniscusHighlight)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(text = iconGlyph, style = MaterialTheme.typography.headlineSmall)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                fontFamily = LexiFonts.Reading,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Plugin Runtime • 3+2 Sync",
                                fontFamily = LexiFonts.Mono,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(tokens.touchTargetMin)
                                .bounceClick()
                                .testTag("button_close_plugin_workspace")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Fechar workspace do plugin",
                                tint = colors.textPrimary
                            )
                        }
                    }
                }
                HorizontalDivider(color = colors.border.copy(alpha = 0.65f), thickness = tokens.borderHairline)

                val isDeviceOnline by bridge.isDeviceOnlineState.collectAsState()
                if (!isDeviceOnline) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("plugin_offline_status_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(colors.warning)
                        )
                        Text(
                            text = "Offline • Recursos locais disponíveis",
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = colors.textSecondary
                        )
                    }
                }

                // Live Event Banner from LexiCoreBridge
                lastEvent?.let { event ->
                    val summary = when (event) {
                        is LexiPluginEvent.OnRetentionChanged ->
                            "Estágio 3+2 atualizado (${event.lemmaId} -> ${event.newStage ?: 0})"
                        is LexiPluginEvent.OnLemmaExtracted ->
                            "${event.count} lemas extraídos de '${event.sourceTitle}'"
                        is LexiPluginEvent.OnVaultSyncRequested ->
                            "Exportação ${event.format}: ${event.exportedCount} itens"
                        is LexiPluginEvent.OnPronunciationEvaluated ->
                            "Pronúncia avaliada: ${event.score}%"
                        else -> null
                    }
                    summary?.let { text ->
                        Surface(
                            color = colors.accentSoft,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lexi_core_bridge_event_banner")
                        ) {
                            Text(
                                text = text,
                                fontFamily = LexiFonts.Mono,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.accent,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Body
                val contract = pluginRegistry?.getContract(pluginId)
                val isSelfScrollingWorkspace = pluginId == PluginRegistry.PLUGIN_STORIE_STUDIO ||
                    pluginId == PluginRegistry.PLUGIN_FLASHCARDS ||
                    pluginId == PluginRegistry.PLUGIN_VOCABOLARIO ||
                    pluginId == PluginRegistry.PLUGIN_DIALOGHI

                if (isSelfScrollingWorkspace) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .let {
                                if (pluginId == PluginRegistry.PLUGIN_STORIE_STUDIO) it
                                else it.padding(14.dp)
                            }
                    ) {
                        if (pluginId == PluginRegistry.PLUGIN_STORIE_STUDIO) {
                            StorieFilosofiaWorkspace(bridge = bridge, theme = currentTheme)
                        } else if (pluginId == PluginRegistry.PLUGIN_FLASHCARDS) {
                            FSRSFlashcardsWorkspace(
                                bridge = bridge,
                                theme = currentTheme,
                                initialFilterOverride = fsrsInitialFilter,
                                initialCardId = fsrsInitialCardId,
                                launchContext = launchContext
                            )
                        } else if (contract != null) {
                            contract.Content(bridge = bridge, theme = currentTheme)
                        } else {
                            RenderPluginContractContent(
                                pluginId = pluginId,
                                bridge = bridge,
                                currentTheme = currentTheme
                            )
                        }
                    }
                } else if (pluginId == PluginRegistry.PLUGIN_SOCRATIC_CAGE) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    ) {
                        SocraticCageRoleplayWorkspace(
                            bridge = bridge,
                            currentTheme = currentTheme,
                            launchContext = launchContext
                        )
                    }
                } else if (pluginId == PluginRegistry.PLUGIN_GRADED_STORY) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    ) {
                        GradedStorytellerWorkspace(
                            bridge = bridge,
                            currentTheme = currentTheme,
                            launchContext = launchContext
                        )
                    }
                } else if (contract != null) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    ) {
                        contract.Content(
                            bridge = bridge,
                            theme = currentTheme
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    ) {
                        RenderPluginContractContent(
                            pluginId = pluginId,
                            bridge = bridge,
                            currentTheme = currentTheme
                        )
                    }
                }
            }
        }
    }
}

private val PLUGIN_WORKSPACE_RENDERERS: Map<String, @Composable (LexiCoreBridge, ThemeConfig) -> Unit> = mapOf(
    PluginRegistry.PLUGIN_STORIE_STUDIO to { bridge, theme ->
        StorieFilosofiaWorkspace(bridge = bridge, theme = theme)
    },
    PluginRegistry.PLUGIN_FLASHCARDS to { bridge, theme ->
        FSRSFlashcardsWorkspace(bridge = bridge, theme = theme)
    },
    PluginRegistry.PLUGIN_VOCABOLARIO to { bridge, theme ->
        VocabolarioExplorerWorkspace(bridge = bridge, theme = theme)
    },
    PluginRegistry.PLUGIN_IMITAZIONE to { bridge, theme ->
        ImitazioneShadowingWorkspace(bridge = bridge, theme = theme)
    },
    PluginRegistry.PLUGIN_DIALOGHI to { bridge, theme ->
        DialoghiContextualWorkspace(bridge = bridge, theme = theme)
    },
    PluginRegistry.PLUGIN_ANKI_NOTION to { bridge, theme ->
        AnkiNotionConnectorWorkspace(bridge = bridge, currentTheme = theme)
    },
    PluginRegistry.PLUGIN_ITALIAN_READER to { bridge, theme ->
        ItalianArticleReaderWorkspace(bridge = bridge, currentTheme = theme)
    },
    PluginRegistry.PLUGIN_OBSIDIAN_VAULT to { bridge, theme ->
        ObsidianVaultSyncWorkspace(bridge = bridge, currentTheme = theme)
    },
    PluginRegistry.PLUGIN_LYRIC_SYNC to { bridge, theme ->
        LyricWordSyncWorkspace(bridge = bridge, currentTheme = theme)
    },
    PluginRegistry.PLUGIN_SOCRATIC_CAGE to { bridge, theme ->
        SocraticCageRoleplayWorkspace(bridge = bridge, currentTheme = theme)
    },
    PluginRegistry.PLUGIN_GRADED_STORY to { bridge, theme ->
        GradedStorytellerWorkspace(bridge = bridge, currentTheme = theme)
    },
    PluginRegistry.PLUGIN_SHADOWING_LAB to { bridge, theme ->
        ShadowingProsodyLabWorkspace(bridge = bridge, currentTheme = theme)
    },
    PluginRegistry.PLUGIN_GOOGLE_DOCS to { bridge, theme ->
        GoogleDocsConnectorWorkspace(bridge = bridge, currentTheme = theme)
    }
)

internal fun hasRegisteredPluginWorkspace(pluginId: String): Boolean =
    pluginId in PLUGIN_WORKSPACE_RENDERERS

@Composable
private fun RenderPluginContractContent(
    pluginId: String,
    bridge: LexiCoreBridge,
    currentTheme: ThemeConfig
) {
    val renderer = PLUGIN_WORKSPACE_RENDERERS[pluginId]
    if (renderer != null) {
        renderer(bridge, currentTheme)
    } else {
        LexiEmptyState(
            icon = Icons.Default.Extension,
            title = "Plugin não encontrado",
            description = "O módulo '$pluginId' não está registrado no catálogo atual do LexiCage.",
            theme = currentTheme,
            modifier = Modifier.testTag("plugin_unknown_error")
        )
    }
}

@Composable
private fun Flashcards3Plus2Workspace(
    bridge: LexiCoreBridge,
    currentTheme: ThemeConfig
) {
    val colors = currentTheme.colors
    val tokens = LocalLexiTokens.current
    val cards = remember(bridge.dailySlots, bridge.lemmas) {
        bridge.dailySlots.ifEmpty { bridge.lemmas }.take(15)
    }
    var cardIndex by remember { mutableIntStateOf(0) }
    var isRevealed by remember { mutableStateOf(false) }

    if (cards.isEmpty()) {
        Text(
            text = "Nenhum lema disponível no baralho 3+2 ainda.",
            fontFamily = LexiFonts.Ui,
            color = colors.textSecondary
        )
        return
    }
    val currentCard = cards[cardIndex % cards.size]
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LexiSurfaceCard(
            theme = currentTheme,
            translucent = true,
            showMeniscus = true,
            cornerRadius = tokens.radiusMedium,
            contentPadding = 18.dp,
            modifier = Modifier
                .fillMaxWidth()
                .bouncingClickable { isRevealed = !isRevealed }
                .testTag("flashcard_interactive_card")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = currentCard.lemma,
                    fontFamily = LexiFonts.Reading,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = currentCard.exampleSentence,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.chipLabel,
                    color = colors.textSecondary
                )
                if (isRevealed) {
                    Text(
                        text = currentCard.translation,
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.chatBody,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent
                    )
                }
            }
        }
        LexiActionButton(
            text = "Ouvir Pronúncia",
            onClick = { bridge.onSpeakText(currentCard.lemma) },
            theme = currentTheme,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("flashcard_speak_button")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LexiActionButton(
                text = "Esqueci",
                onClick = {
                    bridge.onFailRetention(currentCard.id)
                    cardIndex = (cardIndex + 1) % cards.size
                    isRevealed = false
                },
                theme = currentTheme,
                outlined = true,
                contentColor = colors.warning,
                modifier = Modifier
                    .weight(1f)
                    .testTag("flashcard_button_forgot")
            )
            LexiActionButton(
                text = "Lembrei",
                onClick = {
                    bridge.onAdvanceRetention(currentCard.id)
                    cardIndex = (cardIndex + 1) % cards.size
                    isRevealed = false
                },
                theme = currentTheme,
                containerColor = colors.success,
                contentColor = if (currentTheme.isDark) colors.background else colors.card,
                modifier = Modifier
                    .weight(1f)
                    .testTag("flashcard_button_remembered")
            )
        }
    }
}
