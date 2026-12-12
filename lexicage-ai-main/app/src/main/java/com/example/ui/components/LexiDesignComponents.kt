package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLanguage
import com.example.data.I18n
import com.example.data.analytics.lexiClarityMask
import com.example.model.ThemeConfig
import com.example.ui.AppDestination
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import com.example.ui.theme.gentlePulse
import com.example.ui.theme.lexiShimmer
import androidx.compose.material3.MaterialTheme
import com.example.ui.theme.chipLabel

/**
 * No-op editorial (ADR-0007): mantido na API pública para compatibilidade com workspaces,
 * removendo o reflexo artificial de menisco de água (Liquid Glass).
 */
fun Modifier.lexiWaterMeniscus(
    theme: ThemeConfig,
    meniscusColor: Color? = null,
    insetFraction: Float = 0.10f,
    strokeWidthDp: Dp = 1.dp
): Modifier = this

/**
 * Borda hairline limpa (1.dp) para superfícies do Atelier Editorial Ancorado (ADR-0007).
 */
fun lexiVolumetricGlassBorder(
    theme: ThemeConfig,
    baseBorderColor: Color = theme.colors.border
): Brush = SolidColor(baseBorderColor)

/**
 * Contêiner modal sólido do Atelier Editorial Ancorado com raio de 20dp e borda hairline 1dp.
 */
@Composable
fun LexiGlassModalContainer(
    theme: ThemeConfig,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = LocalLexiTokens.current.radiusModal,
    contentPadding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalLexiTokens.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = theme.colors.card,
        shadowElevation = tokens.elevationFloating,
        border = BorderStroke(tokens.borderHairline, theme.colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Cartão canônico do Atelier Editorial Ancorado (ADR-0007).
 * Superfície 100% sólida (colors.card), borda hairline 1.dp e cantos contínuos de 16.dp.
 */
@Composable
fun LexiSurfaceCard(
    theme: ThemeConfig,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    highlightColor: Color = theme.colors.accent,
    containerColor: Color = theme.colors.card,
    translucent: Boolean = false,
    showMeniscus: Boolean = false,
    elevation: Dp = LocalLexiTokens.current.elevationSubtle,
    cornerRadius: Dp = LocalLexiTokens.current.radiusMedium,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalLexiTokens.current
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) highlightColor else theme.colors.border,
        animationSpec = tween(160),
        label = "cardBorder"
    )
    val effectiveElevation by animateDpAsState(
        targetValue = if (containerColor.alpha < 0.99f) {
            0.dp
        } else if (highlighted) {
            tokens.elevationCard
        } else {
            elevation
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cardElevation"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        shadowElevation = effectiveElevation,
        border = BorderStroke(if (highlighted) 1.5.dp else tokens.borderHairline, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Pílula informativa sem quebra vertical de texto.
 */
@Composable
fun LexiPillBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    leadingIcon: ImageVector? = null,
    mono: Boolean = false
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = CircleShape,
        border = borderColor?.let { BorderStroke(0.75.dp, it) }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = text,
                fontFamily = if (mono) LexiFonts.Mono else LexiFonts.Ui,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Cabeçalho editorial de seção com título em Lora e subtítulo em Plus Jakarta Sans.
 */
@Composable
fun LexiSectionHeader(
    title: String,
    theme: ThemeConfig,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    compact: Boolean = false,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = theme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = LexiFonts.Reading,
                fontSize = if (compact) 17.sp else 22.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                letterSpacing = (-0.2).sp
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(if (compact) 2.dp else 3.dp))
                Text(
                    text = subtitle,
                    fontFamily = LexiFonts.Ui,
                    fontSize = if (compact) 11.5.sp else 12.sp,
                    color = colors.textSecondary,
                    lineHeight = if (compact) 15.sp else 17.sp
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(10.dp))
            trailing()
        }
    }
}

/**
 * Seletor segmentado editorial sólido (12.dp) em escala calma (36.dp visual)
 * desacoplada de alvos mínimos WCAG 2.2 AA (>= 48dp).
 */
@Composable
fun LexiSegmentedControl(
    items: List<Pair<String, String?>>, // label to optional testTag
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    theme: ThemeConfig,
    modifier: Modifier = Modifier,
    scrollable: Boolean = false,
    translucent: Boolean = false,
    equalWidthWhenScrollable: Boolean = false
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val outerShape = MaterialTheme.shapes.small
    val itemShape = RoundedCornerShape(9.dp)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.surface,
        shape = outerShape,
        shadowElevation = 0.dp,
        border = BorderStroke(tokens.borderHairline, colors.border)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val itemCount = items.size.coerceAtLeast(1)
            val equalItemWidth = if (constraints.hasBoundedWidth && scrollable && equalWidthWhenScrollable) {
                ((maxWidth - 8.dp - (4.dp * (itemCount - 1))) / itemCount).coerceAtLeast(48.dp)
            } else {
                null
            }
            val fitsWithoutScroll = constraints.hasBoundedWidth &&
                (8.dp + (4.dp * (itemCount - 1)) + (48.dp * itemCount) <= maxWidth)
            val usesSlidingPill = constraints.hasBoundedWidth && (!scrollable || (equalItemWidth != null && fitsWithoutScroll))
            val slidingSlotWidth = if (usesSlidingPill) {
                equalItemWidth ?: ((maxWidth - 8.dp - (4.dp * (itemCount - 1))) / itemCount).coerceAtLeast(48.dp)
            } else {
                0.dp
            }
            val slidingPillOffset by animateDpAsState(
                targetValue = if (usesSlidingPill) {
                    4.dp + (slidingSlotWidth + 4.dp) * selectedIndex.coerceIn(0, itemCount - 1)
                } else {
                    0.dp
                },
                animationSpec = spring(dampingRatio = 0.84f, stiffness = 440f),
                label = "segSlidingOffset"
            )
            if (usesSlidingPill && slidingSlotWidth > 0.dp) {
                // A9: a pílula acompanha a altura real dos itens (que crescem com fontScale/quebra de
                // linha) em vez de ficar fixa em visualSecondaryControlHeight.
                Box(modifier = Modifier.matchParentSize().padding(vertical = 1.dp)) {
                    Surface(
                        color = colors.card,
                        shape = itemShape,
                        shadowElevation = 1.dp,
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = slidingPillOffset)
                            .width(slidingSlotWidth)
                            .fillMaxHeight()
                            .heightIn(min = tokens.visualSecondaryControlHeight)
                            .testTag("segmented_sliding_pill")
                    ) {}
                }
            }
            val scrollState = rememberScrollState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (scrollable) Modifier.horizontalScroll(scrollState) else Modifier)
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, (label, tag) ->
                    val isSelected = selectedIndex == index
                    val bgColor by animateColorAsState(
                        targetValue = when {
                            usesSlidingPill -> Color.Transparent
                            isSelected -> colors.card
                            else -> Color.Transparent
                        },
                        animationSpec = tween(140),
                        label = "segBg_$index"
                    )
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) colors.accent else colors.textSecondary,
                        animationSpec = tween(140),
                        label = "segText_$index"
                    )

                    val fillsAllocatedWidth = equalItemWidth != null || !scrollable
                    Box(
                        modifier = Modifier
                            .then(
                                when {
                                    equalItemWidth != null -> Modifier.width(equalItemWidth)
                                    !scrollable -> Modifier.weight(1f)
                                    else -> Modifier
                                }
                            )
                            .heightIn(min = tokens.touchTargetMin)
                            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
                            .bouncingClickable { onSelect(index) },
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = bgColor,
                            shape = itemShape,
                            shadowElevation = if (!usesSlidingPill && isSelected) 1.dp else 0.dp,
                            border = if (!usesSlidingPill && isSelected) {
                                BorderStroke(1.dp, colors.border)
                            } else {
                                null
                            },
                            modifier = Modifier
                                .then(if (fillsAllocatedWidth) Modifier.fillMaxWidth() else Modifier)
                                .heightIn(min = tokens.visualSecondaryControlHeight)
                        ) {
                            Box(
                                modifier = Modifier.padding(
                                    vertical = 7.dp,
                                    horizontal = if (scrollable && !equalWidthWhenScrollable) 14.dp else 6.dp
                                ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = textColor,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Immutable
enum class ActionEmphasis {
    PRIMARY,
    SECONDARY,
    GHOST
}

/**
 * Botão editorial com escala visual calma (42dp primário / 36dp secundário-ghost)
 * desacoplada do container clicável de >= 48dp (WCAG 2.2 AA).
 */
@Composable
fun LexiActionButton(
    text: String,
    onClick: () -> Unit,
    theme: ThemeConfig,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isLoading: Boolean = false,
    enabled: Boolean = true,
    outlined: Boolean = false,
    compact: Boolean = false,
    emphasis: ActionEmphasis? = null,
    containerColor: Color = theme.colors.accent,
    contentColor: Color = when {
        outlined || emphasis == ActionEmphasis.GHOST || emphasis == ActionEmphasis.SECONDARY -> theme.colors.textPrimary
        theme.isDark && containerColor == theme.colors.accent -> theme.colors.background
        else -> Color.White
    }
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val effectiveEmphasis = emphasis ?: if (outlined) ActionEmphasis.SECONDARY else ActionEmphasis.PRIMARY
    val isPrimary = effectiveEmphasis == ActionEmphasis.PRIMARY
    val isGhost = effectiveEmphasis == ActionEmphasis.GHOST

    val bg = when {
        isGhost -> Color.Transparent
        effectiveEmphasis == ActionEmphasis.SECONDARY -> colors.card
        !enabled -> colors.border
        else -> containerColor
    }
    val fg = when {
        !enabled -> colors.textSecondary
        else -> contentColor
    }
    val visualHeight = if (isPrimary) tokens.visualPrimaryCtaHeight else tokens.visualSecondaryControlHeight

    BoxWithConstraints(
        modifier = modifier
            .heightIn(min = tokens.touchTargetMin)
            .bouncingClickable(enabled = enabled && !isLoading, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .then(if (constraints.hasFixedWidth) Modifier.fillMaxWidth() else Modifier)
                .heightIn(min = visualHeight),
            shape = MaterialTheme.shapes.small,
            color = bg,
            shadowElevation = if (!isPrimary || !enabled) 0.dp else 1.dp,
            border = if (effectiveEmphasis == ActionEmphasis.SECONDARY) {
                BorderStroke(0.75.dp, colors.border)
            } else {
                null
            }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Row(
                    modifier = Modifier
                        .alpha(if (isLoading) 0f else 1f)
                        .padding(
                            horizontal = if (compact) 10.dp else 14.dp,
                            vertical = if (isPrimary) {
                                if (compact) 8.dp else 10.dp
                            } else {
                                6.dp
                            }
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (!isPrimary) colors.accent else fg,
                            modifier = Modifier.size(if (compact) 15.dp else 16.dp)
                        )
                        Spacer(modifier = Modifier.width(if (compact) 4.dp else 8.dp))
                    }
                    Text(
                        text = text,
                        fontFamily = LexiFonts.Ui,
                        fontSize = if (compact) 12.sp else 13.sp,
                        fontWeight = if (isGhost) FontWeight.Medium else FontWeight.SemiBold,
                        color = fg,
                        maxLines = 2,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(if (compact) 14.dp else 16.dp)
                            .testTag("action_button_loading_spinner"),
                        strokeWidth = 2.dp,
                        color = fg
                    )
                }
            }
        }
    }
}

/**
 * Empty State editorial com halo translúcido e tipografia Lora.
 */
@Composable
fun LexiEmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    theme: ThemeConfig,
    modifier: Modifier = Modifier,
    actions: @Composable ColumnScope.() -> Unit = {}
) {
    val colors = theme.colors
    LexiSurfaceCard(
        theme = theme,
        modifier = modifier,
        elevation = 3.dp,
        cornerRadius = 18.dp,
        contentPadding = 24.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                colors.accentSoft,
                                colors.accentSoft.copy(alpha = 0.25f)
                            )
                        )
                    )
                    .border(0.75.dp, colors.accent.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                fontFamily = LexiFonts.Reading,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = description,
                fontFamily = LexiFonts.Ui,
                style = MaterialTheme.typography.chipLabel,
                color = colors.textSecondary,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(22.dp))
            actions()
        }
    }
}

/**
 * Skeleton com Shimmer para cards do catálogo de plugins.
 * Mantém a mesma geometria do PluginCatalogCard evitando Cumulative Layout Shift (CLS).
 */
@Composable
fun LexiPluginCardSkeleton(
    theme: ThemeConfig,
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val shimmerBase = colors.card
    val shimmerHighlight = colors.border.copy(alpha = 0.45f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("plugin_card_skeleton"),
        shape = MaterialTheme.shapes.small,
        color = colors.card,
        border = BorderStroke(1.dp, colors.border.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header: Ícone + Título/Categoria + Badge de status
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(MaterialTheme.shapes.small)
                        .lexiShimmer(shimmerBase, shimmerHighlight)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .height(16.dp)
                            .fillMaxWidth(0.55f)
                            .clip(RoundedCornerShape(4.dp))
                            .lexiShimmer(shimmerBase, shimmerHighlight)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .height(11.dp)
                            .fillMaxWidth(0.35f)
                            .clip(RoundedCornerShape(4.dp))
                            .lexiShimmer(shimmerBase, shimmerHighlight)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(width = 68.dp, height = 24.dp)
                        .clip(CircleShape)
                        .lexiShimmer(shimmerBase, shimmerHighlight)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Linhas de descrição
            Box(
                modifier = Modifier
                    .height(13.dp)
                    .fillMaxWidth(0.92f)
                    .clip(RoundedCornerShape(4.dp))
                    .lexiShimmer(shimmerBase, shimmerHighlight)
            )
            Spacer(modifier = Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .height(13.dp)
                    .fillMaxWidth(0.65f)
                    .clip(RoundedCornerShape(4.dp))
                    .lexiShimmer(shimmerBase, shimmerHighlight)
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Linha inferior de ações
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 96.dp, height = 34.dp)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .lexiShimmer(shimmerBase, shimmerHighlight)
                )
            }
        }
    }
}

/**
 * Texto via [I18n] com fallback pt-BR quando a chave ainda não existe em `strings.xml`
 * ([I18n.t] devolve a própria chave nesse caso). Permite introduzir rótulos novos sem
 * quebrar a UI enquanto a chave não é cadastrada.
 */
fun lexiString(key: String, fallback: String, lang: AppLanguage = AppLanguage.PT): String {
    val resolved = I18n.t(key, lang)
    return if (resolved == key || resolved.isBlank()) fallback else resolved
}

/** Item do dock de destinos (P13): tag de teste, rótulo e par de ícones (selecionado/normal). */
@Immutable
private data class DockDestinationItem(
    val destination: AppDestination,
    val testTag: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

/**
 * Barra de navegação inferior ancorada silenciosa (E38 / RF-71):
 * sem bloco saturado accentSoft; diferencia a aba ativa por indicador hairline discreto (2.dp)
 * e contraste nítido em accent, preservando alvos mínimos >= 48.dp.
 *
 * P13 (navegação conversa-first): exibe 3 destinos — Conversa, Biblioteca e Você.
 * Escrita virou sub-aba da Biblioteca e Plugins (Ferramentas) sub-aba de Você; as tags
 * `tab_button_escrita`/`tab_button_plugins` passaram para os seletores de sub-aba.
 * Os itens mantêm as tags legadas: Conversa = `tab_button_conversa`, Biblioteca =
 * `tab_button_lexico`, Você = `tab_button_ajustes`.
 *
 * @param selectedTab aba legada ativa (índices de [AppDestination]); o destino é derivado dela.
 * @param onSelectTab recebe o índice legado principal do destino tocado (compatibilidade).
 * @param onSelectDestination se informado, é chamado no lugar de [onSelectTab].
 */
@Composable
fun LexiGlassBottomDock(
    selectedTab: Int,
    activePluginWorkspaceId: String?,
    onSelectTab: (Int) -> Unit,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    modifier: Modifier = Modifier,
    onSelectDestination: ((AppDestination) -> Unit)? = null
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val uiFont = LexiFonts.Ui

    val tabs = remember(currentLanguage) {
        listOf(
            DockDestinationItem(
                destination = AppDestination.CONVERSA,
                testTag = "tab_button_conversa",
                label = I18n.t("tab_conversa", currentLanguage),
                selectedIcon = Icons.Default.ChatBubble,
                unselectedIcon = Icons.Outlined.ChatBubbleOutline
            ),
            DockDestinationItem(
                destination = AppDestination.BIBLIOTECA,
                testTag = "tab_button_lexico",
                label = lexiString("tab_biblioteca", "Biblioteca", currentLanguage),
                selectedIcon = Icons.AutoMirrored.Filled.LibraryBooks,
                unselectedIcon = Icons.AutoMirrored.Outlined.LibraryBooks
            ),
            DockDestinationItem(
                destination = AppDestination.VOCE,
                testTag = "tab_button_ajustes",
                label = lexiString("tab_voce", "Você", currentLanguage),
                selectedIcon = Icons.Filled.Person,
                unselectedIcon = Icons.Outlined.Person
            )
        )
    }
    val selectedDestination = AppDestination.fromTabIndex(selectedTab)
    val selectedSlot = tabs.indexOfFirst { it.destination == selectedDestination }.coerceAtLeast(0)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.surface,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.border)
            )
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                val tabCount = tabs.size.coerceAtLeast(1)
                val slotWidth = ((maxWidth - (2.dp * (tabCount - 1))) / tabCount).coerceAtLeast(48.dp)
                val activeIndex = if (activePluginWorkspaceId == null) selectedSlot.coerceIn(0, tabCount - 1) else -1
                val slidingOffsetX by animateDpAsState(
                    targetValue = if (activeIndex >= 0) {
                        (slotWidth + 2.dp) * activeIndex + ((slotWidth - 24.dp) / 2)
                    } else {
                        0.dp
                    },
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                    label = "dockIndicatorOffsetX"
                )
                val indicatorAlpha by animateFloatAsState(
                    targetValue = if (activeIndex >= 0) 1f else 0f,
                    animationSpec = tween(140),
                    label = "dockIndicatorAlpha"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    tabs.forEachIndexed { index, item ->
                        val isSelected = selectedSlot == index && activePluginWorkspaceId == null
                        val filledIcon = item.selectedIcon
                        val outlinedIcon = item.unselectedIcon
                        val label = item.label

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = maxOf(tokens.dockVisualHeight, tokens.touchTargetMin))
                                .bouncingClickable {
                                    if (onSelectDestination != null) {
                                        onSelectDestination(item.destination)
                                    } else {
                                        onSelectTab(item.destination.tabIndex)
                                    }
                                }
                                .padding(vertical = 4.dp, horizontal = 2.dp)
                                .testTag(item.testTag),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Icon(
                                imageVector = if (isSelected) filledIcon else outlinedIcon,
                                contentDescription = label,
                                tint = if (isSelected) colors.accent else colors.textSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = label,
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) colors.accent else colors.textSecondary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = slidingOffsetX)
                        .padding(top = 4.dp)
                        .width(24.dp)
                        .height(2.dp)
                        .alpha(indicatorAlpha)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .testTag("dock_sliding_indicator")
                )
            }
        }
    }
}

/**
 * Barra ancorada de entrada de texto e voz (Atelier Editorial Ancorado — ADR-0007).
 * Superfície sólida (colors.surface), campo de entrada com cantos 12.dp (colors.card)
 * e botões táteis de 48.dp.
 */
@Composable
fun LexiGlassInputBar(
    textInput: String,
    onTextInputChange: (String) -> Unit,
    onSendMessage: () -> Unit,
    isListening: Boolean,
    onToggleListening: () -> Unit,
    isHandsFree: Boolean,
    onToggleHandsFree: () -> Unit,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val uiFont = LexiFonts.Ui
    val onAccentColor = if (theme.isDark) colors.background else Color.White
    var isInputFocused by remember { mutableStateOf(false) }
    val innerFocusBorderColor by animateColorAsState(
        targetValue = if (isInputFocused) colors.accent else colors.border,
        animationSpec = tween(180),
        label = "lexiGlassInputFocus"
    )
    val outerCorner = tokens.radiusModal + 4.dp
    val innerCorner = tokens.radiusModal

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.background,
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(outerCorner))
                    .background(colors.background)
                    .border(
                        width = 1.dp,
                        color = if (isInputFocused) {
                            colors.accent.copy(alpha = 0.45f)
                        } else {
                            colors.border.copy(alpha = 0.85f)
                        },
                        shape = RoundedCornerShape(outerCorner)
                    )
                    .padding(4.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(innerCorner))
                        .background(colors.card)
                        .border(1.dp, innerFocusBorderColor, RoundedCornerShape(innerCorner))
                ) {
                    BasicTextField(
                        value = textInput,
                        onValueChange = onTextInputChange,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontFamily = uiFont,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = colors.textPrimary
                        ),
                        singleLine = false,
                        maxLines = 5,
                        cursorBrush = SolidColor(colors.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp, max = 148.dp)
                            .onFocusChanged { isInputFocused = it.isFocused }
                            .lexiClarityMask()
                            .testTag("conversa_text_input"),
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 8.dp),
                                contentAlignment = Alignment.TopStart
                            ) {
                                if (textInput.isEmpty()) {
                                    Text(
                                        text = I18n.t("type_message", currentLanguage),
                                        fontFamily = uiFont,
                                        style = MaterialTheme.typography.chipLabel,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        if (textInput.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent)
                                    .bouncingClickable { onSendMessage() }
                                    .testTag("conversa_send_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ArrowUpward,
                                    contentDescription = "Enviar",
                                    tint = onAccentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(if (isListening) colors.warningSoft else colors.card)
                                        .bouncingClickable { onToggleListening() }
                                        .testTag("push_to_talk_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isListening) Icons.Filled.MicOff else Icons.Filled.Mic,
                                        contentDescription = if (isListening) {
                                            I18n.t("listening", currentLanguage)
                                        } else {
                                            I18n.t("tap_to_speak", currentLanguage)
                                        },
                                        tint = if (isListening) colors.warning else colors.textSecondary,
                                        modifier = Modifier.size(20.dp)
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
                                        tint = onAccentColor,
                                        modifier = Modifier.size(20.dp)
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

/**
 * Balão adaptativo editorial sólido (16.dp) com auto-dimensionamento dinâmico sem corte de texto.
 */
@Composable
fun LiquidAdaptiveBubble(
    modifier: Modifier = Modifier,
    isUser: Boolean = false,
    theme: com.example.model.ThemeConfig,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = theme.colors
    val shape = if (isUser) {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)
    } else {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp)
    }

    val background = if (isUser) {
        colors.accent
    } else {
        colors.card
    }

    val borderStroke = if (isUser) {
        BorderStroke(1.dp, colors.accent)
    } else {
        BorderStroke(1.dp, colors.border)
    }

    Surface(
        modifier = modifier.wrapContentHeight(),
        shape = shape,
        color = background,
        border = borderStroke,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .wrapContentHeight()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            content()
        }
    }
}


