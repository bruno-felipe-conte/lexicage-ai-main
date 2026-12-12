package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AppLanguage
import com.example.data.DrawerPluginsLayout
import com.example.data.I18n
import com.example.data.PluginDescriptor
import com.example.data.analytics.lexiClarityMask
import com.example.data.language.LanguagePresetRegistry
import com.example.data.local.Conversa
import com.example.model.ThemeConfig
import com.example.ui.AppDestination
import com.example.ui.screens.iconForPlugin
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import com.example.ui.theme.chipLabel
import com.example.ui.theme.chatBody

val PERMANENT_DRAWER_MIN_WIDTH_DP = 840.dp
val DRAWER_PANEL_WIDTH_DP = 280.dp

@Immutable
data class DrawerFilterState(
    val pinnedOnly: Boolean = false,
    val withDocumentOnly: Boolean = false,
    val favoritesOnly: Boolean = false,
    val languageCode: String? = null
) {
    val hasActiveFilters: Boolean
        get() = pinnedOnly || withDocumentOnly || favoritesOnly || !languageCode.isNullOrBlank()
}

fun filterConversasForDrawer(
    conversas: List<Conversa>,
    searchQuery: String,
    searchResultIds: List<String>?,
    filterState: DrawerFilterState,
    favoriteConversationIds: Set<String> = emptySet()
): List<Conversa> {
    val queryClean = searchQuery.trim()
    val afterSearch = when {
        queryClean.isBlank() -> conversas
        searchResultIds != null -> {
            val allowed = searchResultIds.toHashSet()
            conversas.filter { it.id in allowed }
        }
        else -> conversas.filter { it.titulo.contains(queryClean, ignoreCase = true) }
    }
    return afterSearch.filter { conv ->
        val matchesPinned = !filterState.pinnedOnly || conv.isPinned
        val matchesDoc = !filterState.withDocumentOnly ||
            !conv.primaryDocumentId.isNullOrBlank() ||
            conv.mode == "DOCUMENT_STUDY"
        val matchesFavorites = !filterState.favoritesOnly || conv.id in favoriteConversationIds
        val targetLang = filterState.languageCode
        val normFilterLang = targetLang?.let {
            com.example.core.language.LanguageCatalog.normalizeToBcp47(it) ?: it
        }
        val normConvLang = com.example.core.language.LanguageCatalog.normalizeToBcp47(conv.targetLanguage)
            ?: conv.targetLanguage
        val matchesLang = normFilterLang.isNullOrBlank() ||
            normConvLang.equals(normFilterLang, ignoreCase = true) ||
            conv.targetLanguage.equals(targetLang, ignoreCase = true)
        matchesPinned && matchesDoc && matchesFavorites && matchesLang
    }
}

/** Faixas de recência do histórico do drawer (P13): Hoje / Ontem / 7 dias / Mais antigas. */
@Immutable
enum class DrawerRecencyBucket(val i18nKey: String, val fallbackLabel: String, val testTag: String) {
    TODAY("drawer_bucket_today", "Hoje", "drawer_bucket_today"),
    YESTERDAY("drawer_bucket_yesterday", "Ontem", "drawer_bucket_yesterday"),
    LAST_7_DAYS("drawer_bucket_last7", "Últimos 7 dias", "drawer_bucket_last7"),
    OLDER("drawer_bucket_older", "Mais antigas", "drawer_bucket_older")
}

/** Início (00:00 local) do dia de [nowMs] deslocado em [daysAgo] dias. */
private fun startOfLocalDayMs(nowMs: Long, daysAgo: Int, timeZone: java.util.TimeZone): Long {
    val cal = java.util.Calendar.getInstance(timeZone)
    cal.timeInMillis = nowMs
    cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
    cal.set(java.util.Calendar.MINUTE, 0)
    cal.set(java.util.Calendar.SECOND, 0)
    cal.set(java.util.Calendar.MILLISECOND, 0)
    if (daysAgo != 0) cal.add(java.util.Calendar.DAY_OF_YEAR, -daysAgo)
    return cal.timeInMillis
}

/** Faixa de recência de um instante [timestampMs] em relação a [nowMs] (dias do calendário local). */
fun drawerRecencyBucketOf(
    timestampMs: Long,
    nowMs: Long = System.currentTimeMillis(),
    timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
): DrawerRecencyBucket {
    val today = startOfLocalDayMs(nowMs, 0, timeZone)
    val yesterday = startOfLocalDayMs(nowMs, 1, timeZone)
    val weekAgo = startOfLocalDayMs(nowMs, 6, timeZone)
    return when {
        timestampMs >= today -> DrawerRecencyBucket.TODAY
        timestampMs >= yesterday -> DrawerRecencyBucket.YESTERDAY
        timestampMs >= weekAgo -> DrawerRecencyBucket.LAST_7_DAYS
        else -> DrawerRecencyBucket.OLDER
    }
}

/**
 * Agrupa conversas por recência (`atualizadaEm`), na ordem Hoje → Mais antigas, preservando a
 * ordem original dentro de cada faixa e omitindo faixas vazias.
 */
fun groupConversasByRecency(
    conversas: List<Conversa>,
    nowMs: Long = System.currentTimeMillis(),
    timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
): List<Pair<DrawerRecencyBucket, List<Conversa>>> {
    if (conversas.isEmpty()) return emptyList()
    val grouped = conversas.groupBy { drawerRecencyBucketOf(it.atualizadaEm, nowMs, timeZone) }
    return DrawerRecencyBucket.values().mapNotNull { bucket ->
        grouped[bucket]?.takeIf { it.isNotEmpty() }?.let { bucket to it }
    }
}

/**
 * Conteúdo principal do Navigation Drawer estilo Gemini adaptado ao Design System Atelier Editorial Ancorado.
 *
 * P13 (navegação conversa-first): o drawer é o histórico — Nova conversa, busca, fixadas e
 * recentes agrupadas por data (Hoje / Ontem / 7 dias / Mais antigas), com o avatar no rodapé
 * levando a Você. Os atalhos Léxico/Escrita e o item Ajustes foram removidos (o dock cobre
 * os destinos). Quando o drawer é a navegação principal (sem dock, [showDestinationShortcuts]),
 * mantém só a entrada "Biblioteca". A faixa de plugins instalados continua (acesso rápido).
 *
 * Tags preservadas: `tab_button_conversa`/`drawer_tab_conversa` (cabeçalho "Conversas"),
 * `tab_button_lexico`/`drawer_tab_lexico` (Biblioteca), `tab_button_ajustes`/`drawer_tab_ajustes`
 * (avatar Você), `tab_button_plugins`/`drawer_tab_plugins` ("Todos" da faixa de plugins).
 * `tab_button_escrita` agora vive no seletor de sub-aba da Biblioteca. No modo com dock
 * (tags não canônicas) o drawer também compõe `drawer_tab_lexico` (Biblioteca) e
 * `drawer_tab_escrita` (linha secundária que abre Biblioteca > Escrita).
 */
@Composable
fun LexiNavigationDrawerContent(
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    activeTab: Int,
    conversas: List<Conversa>,
    activeConversaId: String,
    searchQuery: String,
    searchResultIds: List<String>?,
    isPermanentMode: Boolean,
    useCanonicalTabTags: Boolean = false,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onCollapseDrawer: () -> Unit,
    onNewFreeConversa: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onSelectConversa: (String) -> Unit,
    onRenameConversa: (String, String) -> Unit,
    onTogglePinConversa: (String, Boolean) -> Unit,
    onDeleteConversa: (String) -> Unit,
    installedPlugins: List<PluginDescriptor> = emptyList(),
    activePluginId: String? = null,
    pluginsLayout: DrawerPluginsLayout = DrawerPluginsLayout.EXPANDABLE_DRAWER,
    onOpenPlugin: (String) -> Unit = {},
    onOpenPluginStore: () -> Unit = { onSelectTab(AppDestination.TAB_PLUGINS) },
    favoriteConversationIds: Set<String> = emptySet(),
    activeTargetLanguage: String? = null,
    modifier: Modifier = Modifier,
    showDestinationShortcuts: Boolean = useCanonicalTabTags,
    onSelectDestination: ((AppDestination) -> Unit)? = null,
    nowMsProvider: () -> Long = { System.currentTimeMillis() }
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val selectDestination: (AppDestination) -> Unit = { destination ->
        if (onSelectDestination != null) {
            onSelectDestination(destination)
        } else {
            onSelectTab(destination.tabIndex)
        }
    }
    val activeDestination = AppDestination.fromTabIndex(activeTab)

    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var pluginsDrawerExpanded by rememberSaveable { mutableStateOf(false) }
    var filterState by remember { mutableStateOf(DrawerFilterState()) }
    var showFilterMenu by remember { mutableStateOf(false) }
    var renamingConversa by remember { mutableStateOf<Conversa?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deletingConversa by remember { mutableStateOf<Conversa?>(null) }

    val availableLanguages = remember(conversas) {
        conversas
            .mapNotNull { conv ->
                com.example.core.language.LanguageCatalog.normalizeToBcp47(conv.targetLanguage)
                    ?: LanguagePresetRegistry.normalizeCode(conv.targetLanguage).takeIf { it != "und" }
            }
            .distinct()
    }
    val showConversationFlags = availableLanguages.size > 1
    val isItalianTarget = remember(activeTargetLanguage) {
        com.example.core.language.LanguageCatalog.normalizeIsoCode(activeTargetLanguage) ==
            com.example.core.language.LanguageCatalog.italianIsoCode
    }

    val drawerPlugins = remember(installedPlugins, isItalianTarget, activeTargetLanguage) {
        installedPlugins
            .filter { !it.isCuratedItalianOnly || isItalianTarget || activeTargetLanguage.isNullOrBlank() }
            .sortedWith(
                compareByDescending<PluginDescriptor> { it.isPinnedToTopBar }
                    .thenBy { it.id }
            )
            .take(5)
    }

    val filteredConversas = remember(conversas, searchQuery, searchResultIds, filterState, favoriteConversationIds) {
        filterConversasForDrawer(
            conversas = conversas,
            searchQuery = searchQuery,
            searchResultIds = searchResultIds,
            filterState = filterState,
            favoriteConversationIds = favoriteConversationIds
        )
    }

    val pinnedConversas = remember(filteredConversas) {
        filteredConversas.filter { it.isPinned }
    }
    val recentConversas = remember(filteredConversas) {
        filteredConversas.filterNot { it.isPinned }
    }
    val recentGroups = remember(recentConversas) {
        groupConversasByRecency(recentConversas, nowMs = nowMsProvider())
    }

    val lexicoTag = if (useCanonicalTabTags) "tab_button_lexico" else "drawer_tab_lexico"
    // Só composto no modo não canônico (dock); no canônico `tab_button_escrita` fica no seletor
    // de sub-aba da Biblioteca (evita tag duplicada).
    val escritaTag = "drawer_tab_escrita"
    val pluginsTag = if (useCanonicalTabTags) "tab_button_plugins" else "drawer_tab_plugins"
    val conversaTag = if (useCanonicalTabTags) "tab_button_conversa" else "drawer_tab_conversa"
    val ajustesTag = if (useCanonicalTabTags) "tab_button_ajustes" else "drawer_tab_ajustes"

    Column(
        modifier = modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .background(colors.surface)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        // 1. Header: "LexiCage AI" em Lora + buscar + recolher (tablet)
        if (isSearchOpen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = tokens.touchTargetMin),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = I18n.t("drawer_search_placeholder", currentLanguage),
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.chipLabel,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    textStyle = TextStyle(
                        fontFamily = LexiFonts.Ui,
                        fontSize = 13.sp,
                        color = colors.textPrimary
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.border,
                        focusedContainerColor = colors.card,
                        unfocusedContainerColor = colors.card
                    ),
                    shape = RoundedCornerShape(tokens.radiusPill),
                    modifier = Modifier
                        .weight(1f)
                        .lexiClarityMask()
                        .testTag("drawer_search_input")
                )
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                        .clip(RoundedCornerShape(tokens.radiusPill))
                        .bouncingClickable {
                            onClearSearch()
                            isSearchOpen = false
                        }
                        .testTag("drawer_search_close"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = I18n.t("drawer_clear_search", currentLanguage),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = tokens.touchTargetMin),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LexiCage AI",
                    fontFamily = LexiFonts.Reading,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                )

                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                        .clip(RoundedCornerShape(tokens.radiusPill))
                        .bouncingClickable { isSearchOpen = true }
                        .testTag("drawer_search_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = I18n.t("drawer_search_action", currentLanguage),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (isPermanentMode) {
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                            .clip(RoundedCornerShape(tokens.radiusPill))
                            .bouncingClickable(onClick = onCollapseDrawer)
                            .testTag("drawer_collapse_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuOpen,
                            contentDescription = I18n.t("drawer_collapse", currentLanguage),
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // 2. Nova conversa (ação principal do histórico; alvo >= 48dp)
        Surface(
            color = colors.accentSoft,
            shape = RoundedCornerShape(tokens.radiusPill),
            border = BorderStroke(tokens.borderHairline, colors.accent.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = tokens.touchTargetMin)
                .clip(RoundedCornerShape(tokens.radiusPill))
                .bouncingClickable(onClick = onNewFreeConversa)
                .testTag("chat_new_free_session_btn")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = I18n.t("drawer_new_chat", currentLanguage),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 3. Sem dock (drawer como navegação principal): só a entrada da Biblioteca.
        //    Conversa = cabeçalho "Conversas" do histórico; Você = avatar no rodapé.
        //    Com dock (tags não canônicas): Biblioteca (`drawer_tab_lexico`) + linha secundária
        //    "Escrita" (`drawer_tab_escrita`) que leva a Biblioteca > Escrita. No modo canônico a
        //    Escrita não é duplicada aqui: `tab_button_escrita` vive no seletor de sub-aba.
        if (showDestinationShortcuts) {
            Spacer(modifier = Modifier.height(6.dp))
            LexiDrawerItem(
                label = lexiString("tab_biblioteca", "Biblioteca", currentLanguage),
                selected = activeDestination == AppDestination.BIBLIOTECA,
                onClick = { selectDestination(AppDestination.BIBLIOTECA) },
                theme = theme,
                leadingIcon = Icons.AutoMirrored.Outlined.LibraryBooks,
                modifier = Modifier.testTag(lexicoTag)
            )
        } else if (!useCanonicalTabTags) {
            Spacer(modifier = Modifier.height(6.dp))
            LexiDrawerItem(
                label = lexiString("tab_biblioteca", "Biblioteca", currentLanguage),
                selected = activeTab == AppDestination.TAB_LEXICO,
                onClick = { onSelectTab(AppDestination.TAB_LEXICO) },
                theme = theme,
                leadingIcon = Icons.AutoMirrored.Outlined.LibraryBooks,
                modifier = Modifier.testTag(lexicoTag)
            )
        }
        if (!useCanonicalTabTags) {
            LexiDrawerItem(
                label = I18n.t("tab_escrita", currentLanguage),
                selected = activeTab == AppDestination.TAB_ESCRITA,
                onClick = { onSelectTab(AppDestination.TAB_ESCRITA) },
                theme = theme,
                leadingIcon = Icons.Outlined.Create,
                modifier = Modifier
                    .padding(start = 16.dp)
                    .testTag(escritaTag)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 3. Plugins no Drawer (Gaveta expansível, Rolagem horizontal ou Rolagem vertical)
        val activePlugin = remember(drawerPlugins, activePluginId) {
            drawerPlugins.firstOrNull { it.id == activePluginId }
        }
        when (pluginsLayout) {
            DrawerPluginsLayout.EXPANDABLE_DRAWER -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drawer_plugins_strip"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = if (pluginsDrawerExpanded || activePlugin != null) colors.accentSoft else colors.card,
                        shape = RoundedCornerShape(tokens.radiusPill),
                        border = BorderStroke(
                            1.dp,
                            if (pluginsDrawerExpanded || activePlugin != null) colors.accent else colors.border
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = tokens.touchTargetMin)
                            .clip(RoundedCornerShape(tokens.radiusPill))
                            .bouncingClickable { pluginsDrawerExpanded = !pluginsDrawerExpanded }
                            .testTag("drawer_plugins_expand_toggle")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Extension,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Plugins",
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.chipLabel,
                                fontWeight = FontWeight.SemiBold,
                                color = if (pluginsDrawerExpanded || activePlugin != null) colors.accent else colors.textPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = activePlugin?.title(currentLanguage)
                                    ?: if (drawerPlugins.isNotEmpty()) (if (drawerPlugins.size == 1) "1 ativo" else "${drawerPlugins.size} ativos") else "Explorar",
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (pluginsDrawerExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (pluginsDrawerExpanded) "Recolher plugins" else "Expandir plugins",
                                tint = if (pluginsDrawerExpanded || activePlugin != null) colors.accent else colors.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = pluginsDrawerExpanded) {
                        Surface(
                            color = colors.card,
                            shape = RoundedCornerShape(tokens.radiusSmall),
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(4.dp)
                                    .testTag("drawer_plugins_expanded_list"),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                drawerPlugins.forEach { plugin ->
                                    val isSelected = activePluginId == plugin.id
                                    Surface(
                                        color = if (isSelected) colors.accentSoft else colors.surface,
                                        shape = RoundedCornerShape(tokens.radiusSmall),
                                        border = BorderStroke(1.dp, if (isSelected) colors.accent else colors.border),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = tokens.touchTargetMin)
                                            .bouncingClickable {
                                                onOpenPlugin(plugin.id)
                                                pluginsDrawerExpanded = false
                                            }
                                            .testTag("drawer_plugin_item_${plugin.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = iconForPlugin(plugin.id),
                                                contentDescription = plugin.title(currentLanguage),
                                                tint = if (isSelected) colors.accent else colors.textPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = plugin.title(currentLanguage),
                                                fontFamily = LexiFonts.Ui,
                                                style = MaterialTheme.typography.chipLabel,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) colors.accent else colors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }

                                val isAllSelected = activeTab == AppDestination.TAB_PLUGINS
                                Surface(
                                    color = if (isAllSelected) colors.accentSoft else colors.surface,
                                    shape = RoundedCornerShape(tokens.radiusSmall),
                                    border = BorderStroke(1.dp, if (isAllSelected) colors.accent else colors.border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = tokens.touchTargetMin)
                                        .bouncingClickable {
                                            onOpenPluginStore()
                                            pluginsDrawerExpanded = false
                                        }
                                        .testTag(pluginsTag)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Extension,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Todos",
                                            fontFamily = LexiFonts.Ui,
                                            style = MaterialTheme.typography.chipLabel,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            DrawerPluginsLayout.HORIZONTAL_SCROLL -> {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drawer_plugins_strip"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(drawerPlugins, key = { "drawer_plugin_${it.id}" }) { plugin ->
                        val isSelected = activePluginId == plugin.id
                        Surface(
                            color = if (isSelected) colors.accentSoft else colors.card,
                            shape = RoundedCornerShape(tokens.radiusPill),
                            border = BorderStroke(1.dp, if (isSelected) colors.accent else colors.border),
                            modifier = Modifier
                                .heightIn(min = tokens.touchTargetMin)
                                .bouncingClickable { onOpenPlugin(plugin.id) }
                                .testTag("drawer_plugin_item_${plugin.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = iconForPlugin(plugin.id),
                                    contentDescription = plugin.title(currentLanguage),
                                    tint = if (isSelected) colors.accent else colors.textPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = plugin.title(currentLanguage),
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.chipLabel,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) colors.accent else colors.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    item(key = "drawer_plugins_see_all_chip") {
                        val isSelected = activeTab == AppDestination.TAB_PLUGINS
                        Surface(
                            color = if (isSelected) colors.accentSoft else colors.surface,
                            shape = RoundedCornerShape(tokens.radiusPill),
                            border = BorderStroke(1.dp, if (isSelected) colors.accent else colors.border),
                            modifier = Modifier
                                .heightIn(min = tokens.touchTargetMin)
                                .bouncingClickable(onClick = onOpenPluginStore)
                                .testTag(pluginsTag)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Extension,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Todos",
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.chipLabel,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.accent
                                )
                            }
                        }
                    }
                }
            }

            DrawerPluginsLayout.VERTICAL_SCROLL -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 196.dp)
                        .testTag("drawer_plugins_strip"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(drawerPlugins, key = { "drawer_plugin_v_${it.id}" }) { plugin ->
                        val isSelected = activePluginId == plugin.id
                        Surface(
                            color = if (isSelected) colors.accentSoft else colors.card,
                            shape = RoundedCornerShape(tokens.radiusPill),
                            border = BorderStroke(1.dp, if (isSelected) colors.accent else colors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = tokens.touchTargetMin)
                                .bouncingClickable { onOpenPlugin(plugin.id) }
                                .testTag("drawer_plugin_item_${plugin.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = iconForPlugin(plugin.id),
                                    contentDescription = plugin.title(currentLanguage),
                                    tint = if (isSelected) colors.accent else colors.textPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = plugin.title(currentLanguage),
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.chipLabel,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) colors.accent else colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    item(key = "drawer_plugins_see_all_vertical") {
                        val isSelected = activeTab == AppDestination.TAB_PLUGINS
                        Surface(
                            color = if (isSelected) colors.accentSoft else colors.surface,
                            shape = RoundedCornerShape(tokens.radiusPill),
                            border = BorderStroke(1.dp, if (isSelected) colors.accent else colors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = tokens.touchTargetMin)
                                .bouncingClickable(onClick = onOpenPluginStore)
                                .testTag(pluginsTag)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Extension,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Todos",
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.chipLabel,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.accent
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(
            thickness = tokens.borderHairline,
            color = colors.border,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        // 4–5. Lista de Conversas
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("drawer_history_list"),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {

            // Seção "Conversas" (cabeçalho clicável + funil)
            item(key = "drawer_conversas_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = tokens.touchTargetMin),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = tokens.touchTargetMin)
                            .clip(RoundedCornerShape(tokens.radiusPill))
                            .bouncingClickable { selectDestination(AppDestination.CONVERSA) }
                            .padding(horizontal = 10.dp)
                            .testTag(conversaTag),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = I18n.t("drawer_conversations", currentLanguage),
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (activeDestination == AppDestination.CONVERSA) colors.accent else colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box {
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                                .clip(RoundedCornerShape(tokens.radiusPill))
                                .bouncingClickable { showFilterMenu = true }
                                .testTag("drawer_filter_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FilterList,
                                contentDescription = I18n.t("drawer_filter_title", currentLanguage),
                                tint = if (filterState.hasActiveFilters) colors.accent else colors.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showFilterMenu,
                            onDismissRequest = { showFilterMenu = false },
                            modifier = Modifier.background(colors.card)
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = I18n.t("drawer_filter_pinned", currentLanguage),
                                        fontFamily = LexiFonts.Ui,
                                        style = MaterialTheme.typography.chipLabel,
                                        color = colors.textPrimary
                                    )
                                },
                                trailingIcon = {
                                    if (filterState.pinnedOnly) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    filterState = filterState.copy(pinnedOnly = !filterState.pinnedOnly)
                                    showFilterMenu = false
                                },
                                modifier = Modifier.testTag("drawer_filter_option_pinned")
                            )

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = I18n.t("drawer_filter_with_doc", currentLanguage),
                                        fontFamily = LexiFonts.Ui,
                                        style = MaterialTheme.typography.chipLabel,
                                        color = colors.textPrimary
                                    )
                                },
                                trailingIcon = {
                                    if (filterState.withDocumentOnly) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    filterState = filterState.copy(withDocumentOnly = !filterState.withDocumentOnly)
                                    showFilterMenu = false
                                },
                                modifier = Modifier.testTag("drawer_filter_option_with_doc")
                            )

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = androidx.compose.ui.res.stringResource(com.example.R.string.drawer_filter_favorites_label),
                                        fontFamily = LexiFonts.Ui,
                                        style = MaterialTheme.typography.chipLabel,
                                        color = colors.textPrimary
                                    )
                                },
                                trailingIcon = {
                                    if (filterState.favoritesOnly) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    filterState = filterState.copy(favoritesOnly = !filterState.favoritesOnly)
                                    showFilterMenu = false
                                },
                                modifier = Modifier.testTag("drawer_filter_option_favorites")
                            )

                            if (availableLanguages.isNotEmpty()) {
                                HorizontalDivider(color = colors.border)
                                availableLanguages.forEach { code ->
                                    val preset = LanguagePresetRegistry.forCode(code)
                                    val normalizedCode = com.example.core.language.LanguageCatalog.normalizeToBcp47(code) ?: code
                                    val normalizedFilter = filterState.languageCode?.let {
                                        com.example.core.language.LanguageCatalog.normalizeToBcp47(it) ?: it
                                    }
                                    val selectedLang = normalizedFilter.equals(normalizedCode, ignoreCase = true)
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${preset.flagEmoji} ${preset.displayNamePt}",
                                                fontFamily = LexiFonts.Ui,
                                                style = MaterialTheme.typography.chipLabel,
                                                color = colors.textPrimary
                                            )
                                        },
                                        trailingIcon = {
                                            if (selectedLang) {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = null,
                                                    tint = colors.accent,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        },
                                        onClick = {
                                            filterState = filterState.copy(
                                                languageCode = if (selectedLang) null else code
                                            )
                                            showFilterMenu = false
                                        },
                                        modifier = Modifier.testTag("drawer_filter_option_lang_$code")
                                    )
                                }
                            }

                            if (filterState.hasActiveFilters) {
                                HorizontalDivider(color = colors.border)
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = I18n.t("drawer_filter_clear", currentLanguage),
                                            fontFamily = LexiFonts.Ui,
                                            style = MaterialTheme.typography.chipLabel,
                                            color = colors.warning
                                        )
                                    },
                                    onClick = {
                                        filterState = DrawerFilterState()
                                        showFilterMenu = false
                                    },
                                    modifier = Modifier.testTag("drawer_filter_menu_clear")
                                )
                            }
                        }
                    }
                }
            }

            // Filtro rápido direto "Favoritos" (D2 / RF-155)
            item(key = "drawer_favorites_quick_filter") {
                val favSelected = filterState.favoritesOnly
                Surface(
                    color = if (favSelected) colors.accentSoft else colors.card,
                    shape = RoundedCornerShape(tokens.radiusSmall),
                    border = BorderStroke(
                        tokens.borderHairline,
                        if (favSelected) colors.accent else colors.border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                        .heightIn(min = tokens.touchTargetMin)
                        .clip(RoundedCornerShape(tokens.radiusSmall))
                        .bouncingClickable { filterState = filterState.copy(favoritesOnly = !favSelected) }
                        .testTag("drawer_filter_favorites")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (favSelected) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = null,
                            tint = if (favSelected) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.example.R.string.drawer_filter_favorites_label),
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.chipLabel,
                            fontWeight = if (favSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (favSelected) colors.accent else colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        if (favoriteConversationIds.isNotEmpty()) {
                            Text(
                                text = favoriteConversationIds.size.toString(),
                                fontFamily = LexiFonts.Mono,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (favSelected) colors.accent else colors.textSecondary
                            )
                        }
                    }
                }
            }

            // Chips de filtros ativos com opção de limpar
            if (filterState.hasActiveFilters) {
                item(key = "drawer_filter_chips") {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        if (filterState.pinnedOnly) {
                            item(key = "chip_pinned") {
                                DrawerActiveFilterChip(
                                    label = I18n.t("drawer_filter_pinned", currentLanguage),
                                    theme = theme,
                                    onRemove = { filterState = filterState.copy(pinnedOnly = false) }
                                )
                            }
                        }
                        if (filterState.withDocumentOnly) {
                            item(key = "chip_doc") {
                                DrawerActiveFilterChip(
                                    label = I18n.t("drawer_filter_with_doc", currentLanguage),
                                    theme = theme,
                                    onRemove = { filterState = filterState.copy(withDocumentOnly = false) }
                                )
                            }
                        }
                        if (filterState.favoritesOnly) {
                            item(key = "chip_favorites") {
                                DrawerActiveFilterChip(
                                    label = androidx.compose.ui.res.stringResource(com.example.R.string.drawer_filter_favorites_label),
                                    theme = theme,
                                    onRemove = { filterState = filterState.copy(favoritesOnly = false) }
                                )
                            }
                        }
                        filterState.languageCode?.let { langCode ->
                            item(key = "chip_lang_$langCode") {
                                val preset = LanguagePresetRegistry.forCode(langCode)
                                DrawerActiveFilterChip(
                                    label = "${preset.flagEmoji} ${preset.isoCode.uppercase()}",
                                    theme = theme,
                                    onRemove = { filterState = filterState.copy(languageCode = null) }
                                )
                            }
                        }
                        item(key = "chip_clear_all") {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = tokens.touchTargetMin)
                                    .bouncingClickable { filterState = DrawerFilterState() }
                                    .testTag("drawer_filter_clear"),
                                contentAlignment = Alignment.Center
                            ) {
                                LexiPillBadge(
                                    text = I18n.t("drawer_filter_clear", currentLanguage),
                                    containerColor = colors.warningSoft,
                                    contentColor = colors.warning,
                                    borderColor = colors.warning.copy(alpha = 0.4f)
                                )
                            }
                        }
                    }
                }
            }

            if (filteredConversas.isEmpty()) {
                item(key = "empty_search_state") {
                    Surface(
                        color = colors.card,
                        shape = RoundedCornerShape(tokens.radiusMedium),
                        border = BorderStroke(tokens.borderHairline, colors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("drawer_search_empty_state")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SearchOff,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = I18n.t("drawer_search_empty", currentLanguage),
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.chipLabel,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            } else {
                if (pinnedConversas.isNotEmpty()) {
                    item(key = "header_pinned") {
                        Text(
                            text = I18n.t("drawer_pinned", currentLanguage),
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    items(pinnedConversas, key = { "pinned_${it.id}" }) { conv ->
                        DrawerConversaHistoryRow(
                            conversa = conv,
                            isActive = conv.id == activeConversaId,
                            canDelete = conversas.size > 1,
                            showLanguageFlag = showConversationFlags,
                            theme = theme,
                            currentLanguage = currentLanguage,
                            onSelect = { onSelectConversa(conv.id) },
                            onRenameRequest = {
                                renameDraft = conv.titulo
                                renamingConversa = conv
                            },
                            onTogglePin = { onTogglePinConversa(conv.id, !conv.isPinned) },
                            onDeleteRequest = { deletingConversa = conv }
                        )
                    }
                }

                recentGroups.forEachIndexed { groupIndex, (bucket, bucketConversas) ->
                    item(key = "header_recent_${bucket.name}") {
                        Text(
                            text = lexiString(bucket.i18nKey, bucket.fallbackLabel, currentLanguage),
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .padding(
                                    start = 10.dp,
                                    end = 10.dp,
                                    top = if (pinnedConversas.isNotEmpty() || groupIndex > 0) 10.dp else 4.dp,
                                    bottom = 4.dp
                                )
                                .testTag(bucket.testTag)
                        )
                    }
                    items(bucketConversas, key = { it.id }) { conv ->
                        DrawerConversaHistoryRow(
                            conversa = conv,
                            isActive = conv.id == activeConversaId,
                            canDelete = conversas.size > 1,
                            showLanguageFlag = showConversationFlags,
                            theme = theme,
                            currentLanguage = currentLanguage,
                            onSelect = { onSelectConversa(conv.id) },
                            onRenameRequest = {
                                renameDraft = conv.titulo
                                renamingConversa = conv
                            },
                            onTogglePin = { onTogglePinConversa(conv.id, !conv.isPinned) },
                            onDeleteRequest = { deletingConversa = conv }
                        )
                    }
                }
            }
        }

        HorizontalDivider(
            thickness = tokens.borderHairline,
            color = colors.border,
            modifier = Modifier.padding(vertical = 6.dp)
        )

        // 6. Rodapé fixo: avatar → Você (progresso, idiomas, IA, aparência, ferramentas)
        DrawerProfileFooter(
            title = lexiString("tab_voce", "Você", currentLanguage),
            subtitle = lexiString("drawer_profile_subtitle", "Progresso, idiomas e ajustes", currentLanguage),
            selected = activeDestination == AppDestination.VOCE,
            onClick = { selectDestination(AppDestination.VOCE) },
            theme = theme,
            modifier = Modifier.testTag(ajustesTag)
        )
    }

    // Modal de Renomeação (LexiGlassModalContainer)
    renamingConversa?.let { target ->
        Dialog(
            onDismissRequest = { renamingConversa = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background.copy(alpha = if (theme.isDark) 0.58f else 0.42f))
                    .pointerInput(Unit) { detectTapGestures { renamingConversa = null } }
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                LexiGlassModalContainer(
                    theme = theme,
                    cornerRadius = tokens.radiusModal,
                    contentPadding = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .testTag("drawer_rename_dialog")
                        .pointerInput(Unit) { detectTapGestures { } }
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = I18n.t("drawer_rename_title", currentLanguage),
                            fontFamily = LexiFonts.Reading,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        OutlinedTextField(
                            value = renameDraft,
                            onValueChange = { renameDraft = it },
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = I18n.t("drawer_rename_placeholder", currentLanguage),
                                    fontFamily = LexiFonts.Ui,
                                    color = colors.textSecondary
                                )
                            },
                            textStyle = TextStyle(
                                fontFamily = LexiFonts.Ui,
                                fontSize = 14.sp,
                                color = colors.textPrimary
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.accent,
                                unfocusedBorderColor = colors.border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .lexiClarityMask()
                                .testTag("drawer_rename_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { renamingConversa = null },
                                modifier = Modifier
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("drawer_rename_cancel_btn")
                            ) {
                                Text(
                                    text = I18n.t("close", currentLanguage),
                                    fontFamily = LexiFonts.Ui,
                                    color = colors.textSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            LexiActionButton(
                                text = I18n.t("drawer_save", currentLanguage),
                                onClick = {
                                    val updated = renameDraft.trim()
                                    if (updated.isNotEmpty()) {
                                        onRenameConversa(target.id, updated)
                                        renamingConversa = null
                                    }
                                },
                                enabled = renameDraft.isNotBlank(),
                                theme = theme,
                                modifier = Modifier
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("drawer_rename_confirm_btn")
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal de Confirmação de Exclusão (LexiGlassModalContainer)
    deletingConversa?.let { target ->
        Dialog(
            onDismissRequest = { deletingConversa = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background.copy(alpha = if (theme.isDark) 0.58f else 0.42f))
                    .pointerInput(Unit) { detectTapGestures { deletingConversa = null } }
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                LexiGlassModalContainer(
                    theme = theme,
                    cornerRadius = tokens.radiusModal,
                    contentPadding = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .testTag("drawer_delete_dialog")
                        .pointerInput(Unit) { detectTapGestures { } }
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = I18n.t("drawer_delete_confirm_title", currentLanguage),
                            fontFamily = LexiFonts.Reading,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "${target.titulo}\n${I18n.t("drawer_delete_confirm_desc", currentLanguage)}",
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.chipLabel,
                            color = colors.textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { deletingConversa = null },
                                modifier = Modifier
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("drawer_delete_cancel_btn")
                            ) {
                                Text(
                                    text = I18n.t("close", currentLanguage),
                                    fontFamily = LexiFonts.Ui,
                                    color = colors.textSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            LexiActionButton(
                                text = I18n.t("drawer_delete", currentLanguage),
                                onClick = {
                                    onDeleteConversa(target.id)
                                    deletingConversa = null
                                },
                                containerColor = colors.warning,
                                theme = theme,
                                modifier = Modifier
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("drawer_delete_confirm_btn")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerActiveFilterChip(
    label: String,
    theme: ThemeConfig,
    onRemove: () -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    Box(
        modifier = Modifier
            .heightIn(min = tokens.touchTargetMin)
            .bouncingClickable(onClick = onRemove),
        contentAlignment = Alignment.Center
    ) {
        LexiPillBadge(
            text = "$label ×",
            containerColor = colors.accentSoft,
            contentColor = colors.accent,
            borderColor = colors.accent.copy(alpha = 0.4f)
        )
    }
}

@Composable
private fun DrawerConversaHistoryRow(
    conversa: Conversa,
    isActive: Boolean,
    canDelete: Boolean,
    showLanguageFlag: Boolean,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onSelect: () -> Unit,
    onRenameRequest: () -> Unit,
    onTogglePin: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val preset = remember(conversa.targetLanguage) {
        LanguagePresetRegistry.forCode(conversa.targetLanguage)
    }
    var menuExpanded by remember { mutableStateOf(false) }

    val shape = RoundedCornerShape(tokens.radiusPill)
    val rowBg = if (isActive) colors.accentSoft else Color.Transparent
    val titleColor = if (isActive) colors.accent else colors.textPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = tokens.touchTargetMin)
            .clip(shape)
            .background(rowBg)
            .bouncingClickable(onClick = onSelect)
            .padding(start = 10.dp, end = 2.dp)
            .testTag("chat_session_item_${conversa.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showLanguageFlag) {
            Text(
                text = preset.flagEmoji,
                style = MaterialTheme.typography.chatBody
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = conversa.titulo,
            fontFamily = LexiFonts.Ui,
            style = MaterialTheme.typography.chatBody,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (conversa.isPinned) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Filled.PushPin,
                contentDescription = I18n.t("drawer_pinned", currentLanguage),
                tint = colors.accent,
                modifier = Modifier.size(14.dp)
            )
        }

        Box {
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                    .clip(RoundedCornerShape(tokens.radiusPill))
                    .bouncingClickable { menuExpanded = true }
                    .testTag("chat_session_menu_${conversa.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = I18n.t("drawer_more_actions", currentLanguage),
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                modifier = Modifier.background(colors.card)
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = I18n.t("drawer_rename", currentLanguage),
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.chipLabel,
                            color = colors.textPrimary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onRenameRequest()
                    },
                    modifier = Modifier.testTag("chat_session_rename_${conversa.id}")
                )

                DropdownMenuItem(
                    text = {
                        Text(
                            text = I18n.t(
                                if (conversa.isPinned) "drawer_unpin" else "drawer_pin",
                                currentLanguage
                            ),
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.chipLabel,
                            color = colors.textPrimary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (conversa.isPinned) Icons.Outlined.PushPin else Icons.Filled.PushPin,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onTogglePin()
                    },
                    modifier = Modifier.testTag("chat_session_pin_${conversa.id}")
                )

                if (canDelete) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = I18n.t("drawer_delete", currentLanguage),
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.chipLabel,
                                color = colors.warning
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                tint = colors.warning,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDeleteRequest()
                        },
                        modifier = Modifier.testTag("chat_session_delete_${conversa.id}")
                    )
                }
            }
        }
    }
}

/** Rodapé do drawer (P13): avatar + "Você", leva ao destino Você. Alvo >= 48dp. */
@Composable
private fun DrawerProfileFooter(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    theme: ThemeConfig,
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val shape = RoundedCornerShape(tokens.radiusPill)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = tokens.touchTargetMin)
            .clip(shape)
            .background(if (selected) colors.accentSoft else Color.Transparent)
            .bouncingClickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = if (selected) colors.accent else colors.accentSoft,
            shape = CircleShape,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = null,
                    tint = if (selected) colors.background else colors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) colors.accent else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Outlined.Settings,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}

