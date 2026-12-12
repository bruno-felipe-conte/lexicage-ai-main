package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLanguage
import com.example.data.I18n
import com.example.data.PluginDescriptor
import com.example.model.ThemeConfig
import com.example.ui.screens.iconForPlugin
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable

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
    compactTrailingContent: (@Composable RowScope.() -> Unit)? = null,
    modifier: Modifier = Modifier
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
                    Surface(
                        color = colors.accentSoft,
                        shape = RoundedCornerShape(6.dp),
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
                    Text(
                        text = contextTitle ?: activeDocName.ifBlank { "LexiCage AI" },
                        fontFamily = LexiFonts.Reading,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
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
                    shape = RoundedCornerShape(8.dp),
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
                    fontSize = if (activeDocName.isBlank()) 16.sp else 13.5.sp,
                    fontWeight = if (activeDocName.isBlank()) FontWeight.Bold else FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${totalCoverage.toInt()}%",
                    fontFamily = monoFont,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.success
                )
                if (todayCoverage > 0.0) {
                    Text(
                        text = " ( +${todayCoverage.toInt()}% ${I18n.t("today", currentLanguage)} )",
                        fontFamily = monoFont,
                        fontSize = 10.sp,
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
                .clip(RoundedCornerShape(3.dp))
                .background(colors.border.copy(alpha = 0.5f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedSoftFraction)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.accent.copy(alpha = 0.45f))
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedSolidFraction)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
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
                            shape = RoundedCornerShape(9999.dp),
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
                                    tint = if (isActive) Color.White else colors.accent,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = plugin.shortBadge(currentLanguage),
                                    fontFamily = uiFont,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isActive) Color.White else colors.textPrimary
                                )
                            }
                        }
                    }

                    if (overflowPlugins.isNotEmpty()) {
                        item(key = "overflow_chip") {
                            Box {
                                Surface(
                                    color = colors.accentSoft,
                                    shape = RoundedCornerShape(9999.dp),
                                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .bouncingClickable { showOverflowMenu = true }
                                        .testTag("top_bar_plugin_overflow_chip")
                                ) {
                                    Text(
                                        text = "+${overflowPlugins.size}",
                                        fontFamily = monoFont,
                                        fontSize = 10.sp,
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
                                                    fontSize = 12.sp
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
