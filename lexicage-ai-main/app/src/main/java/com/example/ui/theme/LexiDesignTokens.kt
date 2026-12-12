package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.ThemeConfig

/**
 * Densidade da interface. `Comfortable` é o padrão; `Compact` (estilo IDE/Antigravity) reduz
 * espaçamentos e alturas visuais em 15%. O alvo de toque ([LexiDesignTokens.touchTargetMin])
 * nunca é escalado: continua >= 48dp (WCAG 2.2 AA).
 */
enum class LexiDensity(val scale: Float) {
    Compact(0.85f),
    Comfortable(1.0f)
}

/**
 * Tokens estruturais do Design System "Atelier Editorial Ancorado" (ADR-0007, Shape Lock revisado).
 * Superfícies 100% sólidas, escala de cantos 8/12/16/24/28dp (ver [LexiShapes]) com pílulas em
 * `CircleShape` ([LexiPillShape]) e bordas hairline de 1.dp nos 7 temas (3 claros e 4 escuros).
 *
 * Cores semânticas (favorito, Tetris, gradiente "thinking") são derivadas do tema em [fromTheme];
 * os valores padrão do construtor servem só para previews/testes sem tema.
 */
@Immutable
data class LexiDesignTokens(
    val radiusSmall: Dp = 12.dp,
    val radiusMedium: Dp = 16.dp,
    val radiusLarge: Dp = 24.dp,
    val radiusModal: Dp = 28.dp,
    /**
     * Raio de pílula. Mantido por compatibilidade de API: vale [RADIUS_PILL] (999.dp), que
     * `RoundedCornerShape` limita à metade da menor dimensão — visualmente idêntico a `CircleShape`.
     * Em código novo prefira [LexiPillShape] (`CircleShape`).
     */
    val radiusPill: Dp = RADIUS_PILL,
    /** Raio dos menores elementos (badges/tags) = `MaterialTheme.shapes.extraSmall`. */
    val radiusExtraSmall: Dp = 8.dp,
    val touchTargetMin: Dp = 48.dp,
    val visualChipHeight: Dp = 32.dp,
    val visualSecondaryControlHeight: Dp = 36.dp,
    val visualPrimaryCtaHeight: Dp = 42.dp,
    val dockVisualHeight: Dp = 48.dp,
    val spacingXs: Dp = 4.dp,
    val spacingSm: Dp = 8.dp,
    val spacingMd: Dp = 16.dp,
    val spacingLg: Dp = 24.dp,
    val elevationSubtle: Dp = 0.dp,
    val elevationCard: Dp = 1.dp,
    val elevationFloating: Dp = 4.dp,
    val borderHairline: Dp = 1.dp,
    /** Fator de densidade aplicado a espaçamentos e alturas visuais (1.0 = Comfortable). */
    val densityScale: Float = LexiDensity.Comfortable.scale,
    val surfaceTranslucent: Color = Color(0xFFF6F3ED),
    val surfaceModalTranslucent: Color = Color(0xFFFFFFFF),
    val cardElevatedBorder: Color = Color(0xFFE6DDD0),
    val meniscusHighlight: Color = Color.Transparent,
    val accentGlow: Color = Color(0x1AB45309),
    val successTint: Color = Color(0x182D6A4F),
    /** Cor de favorito: em [fromTheme] = `colorScheme.error` do tema. */
    val favorite: Color = Color(0xFFB3261E),
    /** Fundo escuro do tabuleiro Tetris (estilo GameBoy): derivado de background/surface em [fromTheme]. */
    val tetrisDarkBgStart: Color = Color(0xFF0F1226),
    val tetrisDarkBgEnd: Color = Color(0xFF1B1F3B),
    val tetrisStudiedInk: Color = Color(0xFF10142B),
    val tetrisPalette: List<Color> = DEFAULT_TETRIS_PALETTE,
    /** Gradiente do estado "pensando" (estilo Gemini). Escuro: azul/violeta/rosa; claro: derivado do tema. */
    val thinkingGradient: List<Color> = DARK_THINKING_GRADIENT
) {
    /** Aplica uma densidade a partir da escala base (Comfortable), sem acumular escalas. */
    fun withDensity(density: LexiDensity): LexiDesignTokens {
        val s = density.scale
        return copy(
            densityScale = s,
            spacingXs = BASE_SPACING_XS * s,
            spacingSm = BASE_SPACING_SM * s,
            spacingMd = BASE_SPACING_MD * s,
            spacingLg = BASE_SPACING_LG * s,
            visualChipHeight = BASE_CHIP_HEIGHT * s,
            visualSecondaryControlHeight = BASE_SECONDARY_CONTROL_HEIGHT * s,
            visualPrimaryCtaHeight = BASE_PRIMARY_CTA_HEIGHT * s,
            // Alvos de toque nunca encolhem abaixo de 48dp.
            touchTargetMin = BASE_TOUCH_TARGET_MIN,
            dockVisualHeight = BASE_DOCK_VISUAL_HEIGHT
        )
    }

    companion object {
        /** Raio "pílula" legado: grande o bastante para virar cápsula em qualquer controle. */
        val RADIUS_PILL: Dp = 999.dp

        private val BASE_SPACING_XS = 4.dp
        private val BASE_SPACING_SM = 8.dp
        private val BASE_SPACING_MD = 16.dp
        private val BASE_SPACING_LG = 24.dp
        private val BASE_CHIP_HEIGHT = 32.dp
        private val BASE_SECONDARY_CONTROL_HEIGHT = 36.dp
        private val BASE_PRIMARY_CTA_HEIGHT = 42.dp
        private val BASE_TOUCH_TARGET_MIN = 48.dp
        private val BASE_DOCK_VISUAL_HEIGHT = 48.dp

        val DEFAULT_TETRIS_PALETTE: List<Color> = listOf(
            Color(0xFF4DD0E1),
            Color(0xFFFFD23F),
            Color(0xFFC084FC),
            Color(0xFF66D17A),
            Color(0xFFFF6B6B),
            Color(0xFF6FA8FF),
            Color(0xFFFF9F43)
        )

        /** Gradiente "thinking" do Gemini para temas escuros. */
        val DARK_THINKING_GRADIENT: List<Color> = listOf(
            Color(0xFF4285F4),
            Color(0xFF9B72CB),
            Color(0xFFD96570)
        )

        private const val LIGHT_THINKING_ALPHA = 0.35f

        fun fromTheme(
            theme: ThemeConfig,
            density: LexiDensity = LexiDensity.Comfortable
        ): LexiDesignTokens {
            val c = theme.colors
            val isDark = theme.isDark
            val error = theme.resolvedErrorColor(isDark)
            // Tabuleiro GameBoy precisa ser escuro em qualquer tema: nos escuros usa background/surface;
            // nos claros usa a tinta do texto (escura) levemente tingida pelo acento.
            val tetrisStart = if (isDark) c.background else c.textPrimary
            val tetrisEnd = if (isDark) c.surface else lerp(c.textPrimary, c.accent, 0.18f)
            val thinking = if (isDark) {
                DARK_THINKING_GRADIENT
            } else {
                listOf(
                    c.accent.copy(alpha = LIGHT_THINKING_ALPHA),
                    c.success.copy(alpha = LIGHT_THINKING_ALPHA),
                    error.copy(alpha = LIGHT_THINKING_ALPHA)
                )
            }
            return LexiDesignTokens(
                surfaceTranslucent = c.surface,
                surfaceModalTranslucent = c.card,
                cardElevatedBorder = c.border,
                meniscusHighlight = Color.Transparent,
                accentGlow = c.accent.copy(alpha = 0.10f),
                successTint = c.success.copy(alpha = 0.10f),
                favorite = error,
                tetrisDarkBgStart = tetrisStart,
                tetrisDarkBgEnd = tetrisEnd,
                tetrisStudiedInk = tetrisStart,
                thinkingGradient = thinking
            ).withDensity(density)
        }
    }
}

val LocalLexiTokens = staticCompositionLocalOf { LexiDesignTokens() }
