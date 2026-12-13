package com.example.ui

import com.example.ui.theme.onColorFor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppLanguage
import com.example.data.I18n
import com.example.data.PluginDescriptor
import com.example.model.ThemeConfig
import com.example.ui.screens.iconForPlugin
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import com.example.ui.theme.chatBody
import com.example.ui.theme.chipLabel

@Immutable
enum class TopBarMode {
    FULL,
    COMPACT,
    HIDDEN
}

@Composable
fun LexiTopBar(
    activeDocName: String,
    solidCoverage: Double,
    todayCoverage: Double,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onToggleLanguage: () -> Unit = {},
    onImportDocClick: () -> Unit = {},
    installedPlugins: List<PluginDescriptor> = emptyList(),
    activePluginId: String? = null,
    onOpenPlugin: (String) -> Unit = {},
    showPinnedPluginsRow: Boolean = false,
    mode: TopBarMode = TopBarMode.FULL,
    contextTitle: String? = null,
    onOpenDrawer: (() -> Unit)? = null,
    onNavigateBack: (() -> Unit)? = null,
    compactTrailingContent: (@Composable RowScope.() -> Unit)? = null,
    modifier: Modifier = Modifier,
    /**
     * P13: conteúdo que substitui o título no modo COMPACT (ex.: chip "Modelo ▾" da Conversa).
     * Ocupa o espaço flexível do título; `null` mantém o título textual.
     */
    compactTitleContent: (@Composable RowScope.() -> Unit)? = null,
    /** P15: ações no fim da 1ª linha do modo FULL (ex.: botão "Tarefas" com badge). */
    fullTrailingContent: (@Composable RowScope.() -> Unit)? = null
) {
    if (mode == TopBarMode.HIDDEN) return

    val uiFont = LexiFonts.Ui
    val monoFont = LexiFonts.Mono
    val tokens = LocalLexiTokens.current
    val colors = theme.colors

    if (mode == TopBarMode.COMPACT) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .testTag("global_top_bar"),
            color = colors.surface,
            shadowElevation = 0.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .padding(
                            horizontal = if (onOpenDrawer != null) 4.dp else 16.dp,
                            vertical = if (onOpenDrawer != null) 0.dp else 6.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onOpenDrawer != null) {
                        DrawerHamburgerButton(
                            theme = theme,
                            currentLanguage = currentLanguage,
                            onClick = onOpenDrawer
                        )
                    }
                    if (onNavigateBack != null) {
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                                .clip(RoundedCornerShape(tokens.radiusSmall))
                                .bouncingClickable(onClick = onNavigateBack)
                                .testTag("top_bar_back_to_chat_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Voltar à conversa",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Surface(
                        color = colors.accentSoft,
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier.size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.AutoStories,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    if (compactTitleContent != null) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            compactTitleContent()
                        }
                    } else {
                        Text(
                            text = contextTitle ?: activeDocName.ifBlank { "LexiCage AI" },
                            fontFamily = LexiFonts.Reading,
                            style = MaterialTheme.typography.chatBody,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (compactTrailingContent != null) {
                        compactTrailingContent()
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = colors.border)
            }
        }
        return
    }

    val totalCoverage = (solidCoverage + todayCoverage).coerceAtMost(100.0)
    val animatedSoftFraction by animateFloatAsState(
        targetValue = (totalCoverage / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 420),
        label = "topBarSoftCoverage"
    )
    val animatedSolidFraction by animateFloatAsState(
        targetValue = (solidCoverage / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 420),
        label = "topBarSolidCoverage"
    )
    var showOverflowMenu by remember { mutableStateOf(false) }

    val pinnedVisible = remember(installedPlugins) {
        installedPlugins.filter { it.isPinnedToTopBar }.take(4)
    }
    val overflowPlugins = remember(installedPlugins, pinnedVisible) {
        val visibleIds = pinnedVisible.map { it.id }.toSet()
        installedPlugins.filter { it.id !in visibleIds }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("global_top_bar"),
        color = colors.surface,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
        // Line 1: Document name / Brand, + Importar Doc, Language Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (onOpenDrawer != null) {
                    DrawerHamburgerButton(
                        theme = theme,
                        currentLanguage = currentLanguage,
                        onClick = onOpenDrawer
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Surface(
                    color = colors.accentSoft,
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.AutoStories,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = activeDocName.ifBlank { "LexiCage AI" },
                    fontFamily = if (activeDocName.isBlank()) LexiFonts.Reading else uiFont,
                    style = if (activeDocName.isBlank()) MaterialTheme.typography.titleMedium else MaterialTheme.typography.chipLabel,
                    fontWeight = if (activeDocName.isBlank()) FontWeight.Bold else FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (fullTrailingContent != null) {
                fullTrailingContent()
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("top_bar_pareto_coverage_section")
        ) {
        Spacer(modifier = Modifier.height(6.dp))

        // Line 2: 2-Layer Pareto Coverage Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = I18n.t("real_coverage", currentLanguage),
                fontFamily = uiFont,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${totalCoverage.toInt()}%",
                    fontFamily = monoFont,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.success
                )
                if (todayCoverage > 0.0) {
                    Text(
                        text = " ( +${todayCoverage.toInt()}% ${I18n.t("today", currentLanguage)} )",
                        fontFamily = monoFont,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Normal,
                        color = colors.accent
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(5.dp))

        // 6dp Dual-Layer Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(colors.border.copy(alpha = 0.5f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedSoftFraction)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(colors.accent.copy(alpha = 0.45f))
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedSolidFraction)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(colors.success)
            )
        }
        }

        // Line 3: Pinned Quick-Access Plugin Chips + [+N] Overflow Menu (oculto por padrão - ADR 0015)
        AnimatedVisibility(
            visible = showPinnedPluginsRow && installedPlugins.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column {
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("top_bar_plugin_chips_row"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(pinnedVisible, key = { it.id }) { plugin ->
                        val isActive = activePluginId == plugin.id
                        Surface(
                            color = if (isActive) colors.accent else colors.card,
                            shape = CircleShape,
                            border = BorderStroke(
                                1.dp,
                                if (isActive) colors.accent else colors.accent.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .bouncingClickable { onOpenPlugin(plugin.id) }
                                .testTag("top_bar_plugin_chip_${plugin.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = iconForPlugin(plugin.id),
                                    contentDescription = null,
                                    tint = if (isActive) onColorFor(colors.accent) else colors.accent,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = plugin.shortBadge(currentLanguage),
                                    fontFamily = uiFont,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isActive) onColorFor(colors.accent) else colors.textPrimary
                                )
                            }
                        }
                    }

                    if (overflowPlugins.isNotEmpty()) {
                        item(key = "overflow_chip") {
                            Box {
                                Surface(
                                    color = colors.accentSoft,
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .bouncingClickable { showOverflowMenu = true }
                                        .testTag("top_bar_plugin_overflow_chip")
                                ) {
                                    Text(
                                        text = "+${overflowPlugins.size}",
                                        fontFamily = monoFont,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.accent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }

                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false }
                                ) {
                                    overflowPlugins.forEach { overflowPlugin ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "${overflowPlugin.iconGlyph} ${overflowPlugin.title(currentLanguage)}",
                                                    fontFamily = uiFont,
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                onOpenPlugin(overflowPlugin.id)
                                            }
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
        HorizontalDivider(thickness = 1.dp, color = colors.border)
    }
}
}

/**
 * Chip "Modelo ▾" da top bar da Conversa (P13 / análise §4.2): mostra o nome curto do modelo
 * ativo e, quando [tokensPerSecondFlow] é informado (diagnóstico de debug), a velocidade do
 * último streaming ("· N tok/s"). Abre o sheet de presets (LexiModelPresetSheet).
 * Alvo de toque >= 48dp com escala visual calma (visualChipHeight).
 */
@Composable
fun LexiModelChip(
    label: String,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    configured: Boolean = true,
    enabled: Boolean = true,
    tokensPerSecondFlow: kotlinx.coroutines.flow.StateFlow<Float?>? = null
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val chipShape = RoundedCornerShape(tokens.radiusPill)
    val modelWord = com.example.ui.components.lexiString("model_chip_label", "Modelo", currentLanguage)
    Box(
        modifier = modifier
            .heightIn(min = tokens.touchTargetMin)
            .clip(chipShape)
            .bouncingClickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = "$modelWord: $label" }
            .testTag("top_bar_model_chip"),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = tokens.visualChipHeight)
                .clip(chipShape)
                .background(if (configured) colors.card else colors.warningSoft)
                .border(
                    width = tokens.borderHairline,
                    color = if (configured) colors.border else colors.warning,
                    shape = chipShape
                )
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (configured) colors.success else colors.warning)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (configured) colors.textPrimary else colors.warning,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (tokensPerSecondFlow != null) {
                ModelChipTokensPerSecond(tokensPerSecondFlow = tokensPerSecondFlow, theme = theme)
            }
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Coleta tok/s aqui para que as atualizações (~500ms) recomponham só este rótulo.
 * Único ponto de exibição da telemetria tok/s (o composer não a mostra mais): o contêiner
 * carrega `chat_tokens_per_second` e o texto `top_bar_tokens_per_second`, para que ambos os
 * testTags continuem alcançáveis em builds de debug.
 */
@Composable
private fun ModelChipTokensPerSecond(
    tokensPerSecondFlow: kotlinx.coroutines.flow.StateFlow<Float?>,
    theme: ThemeConfig
) {
    val tps by tokensPerSecondFlow.collectAsStateWithLifecycle()
    val value = tps ?: return
    Box(modifier = Modifier.testTag("chat_tokens_per_second")) {
        Text(
            text = "· ${Math.round(value)} tok/s",
            style = MaterialTheme.typography.labelSmall,
            color = theme.colors.textSecondary,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.testTag("top_bar_tokens_per_second")
        )
    }
}

@Composable
private fun DrawerHamburgerButton(
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onClick: () -> Unit
) {
    val tokens = LocalLexiTokens.current
    Box(
        modifier = Modifier
            .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
            .clip(RoundedCornerShape(tokens.radiusPill))
            .bouncingClickable(onClick = onClick)
            .testTag("chat_sessions_button"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Menu,
            contentDescription = I18n.t("drawer_open_menu", currentLanguage),
            tint = theme.colors.textPrimary,
            modifier = Modifier.size(20.dp)
        )
    }
}
