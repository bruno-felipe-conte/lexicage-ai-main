package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.ThemeConfig

/**
 * Tokens estruturais do Design System "Atelier Editorial Ancorado" (ADR-0007).
 * Superfícies 100% sólidas, escala de cantos travada (Shape Lock: 8/12/16/20dp)
 * e bordas hairline de 1.dp nos 6 temas (3 claros e 3 escuros).
 */
@Immutable
data class LexiDesignTokens(
    val radiusSmall: Dp = 8.dp,
    val radiusMedium: Dp = 16.dp,
    val radiusLarge: Dp = 16.dp,
    val radiusModal: Dp = 20.dp,
    val radiusPill: Dp = 12.dp,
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
    val surfaceTranslucent: Color = Color(0xFFF6F3ED),
    val surfaceModalTranslucent: Color = Color(0xFFFFFFFF),
    val cardElevatedBorder: Color = Color(0xFFE6DDD0),
    val meniscusHighlight: Color = Color.Transparent,
    val accentGlow: Color = Color(0x1AB45309),
    val successTint: Color = Color(0x182D6A4F),
    val favorite: Color = Color(0xFFE74C3C),
    val tetrisDarkBgStart: Color = Color(0xFF0F1226),
    val tetrisDarkBgEnd: Color = Color(0xFF1B1F3B),
    val tetrisStudiedInk: Color = Color(0xFF10142B),
    val tetrisPalette: List<Color> = DEFAULT_TETRIS_PALETTE
) {
    companion object {
        val DEFAULT_TETRIS_PALETTE: List<Color> = listOf(
            Color(0xFF4DD0E1),
            Color(0xFFFFD23F),
            Color(0xFFC084FC),
            Color(0xFF66D17A),
            Color(0xFFFF6B6B),
            Color(0xFF6FA8FF),
            Color(0xFFFF9F43)
        )

        fun fromTheme(theme: ThemeConfig): LexiDesignTokens {
            val c = theme.colors
            return LexiDesignTokens(
                surfaceTranslucent = c.surface,
                surfaceModalTranslucent = c.card,
                cardElevatedBorder = c.border,
                meniscusHighlight = Color.Transparent,
                accentGlow = c.accent.copy(alpha = 0.10f),
                successTint = c.success.copy(alpha = 0.10f)
            )
        }
    }
}

val LocalLexiTokens = staticCompositionLocalOf { LexiDesignTokens() }
