package com.example

import androidx.compose.ui.graphics.Color
import com.example.model.ThemeConfig
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Validação automatizada de acessibilidade visual WCAG 2.2 AA (BUR-03).
 * Testa o cálculo matemático da razão de luminância relativa entre texto e superfícies
 * para os 6 temas dinâmicos oficiais do LexiCage AI.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ThemeContrastAccessibilityTest {

    private fun linearize(channel: Float): Double {
        val c = channel.toDouble()
        return if (c <= 0.04045) {
            c / 12.92
        } else {
            ((c + 0.055) / 1.055).pow(2.4)
        }
    }

    private fun relativeLuminance(color: Color): Double {
        val r = linearize(color.red)
        val g = linearize(color.green)
        val b = linearize(color.blue)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun contrastRatio(colorA: Color, colorB: Color): Double {
        val lumA = relativeLuminance(colorA)
        val lumB = relativeLuminance(colorB)
        val lighter = max(lumA, lumB)
        val darker = min(lumA, lumB)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private val allThemes = listOf(
        ThemeConfig.fromJson(ThemeConfig.CUPERTINO_PURE_LIGHT_JSON),
        ThemeConfig.fromJson(ThemeConfig.PARCHMENT_AMBER_LIGHT_JSON),
        ThemeConfig.fromJson(ThemeConfig.NORDIC_SAGE_LIGHT_JSON),
        ThemeConfig.fromJson(ThemeConfig.ESPRESSO_DARK_JSON),
        ThemeConfig.fromJson(ThemeConfig.MIDNIGHT_OBSIDIAN_DARK_JSON),
        ThemeConfig.fromJson(ThemeConfig.NORDIC_FOREST_DARK_JSON),
        ThemeConfig.fromJson(ThemeConfig.AGENT_DARK_JSON)
    )

    @Test
    fun testTextPrimaryContrastAgainstBackgroundAndSurface() {
        for (theme in allThemes) {
            val ratioBg = contrastRatio(theme.colors.textPrimary, theme.colors.background)
            val ratioSurface = contrastRatio(theme.colors.textPrimary, theme.colors.surface)
            val ratioCard = contrastRatio(theme.colors.textPrimary, theme.colors.card)

            assertTrue(
                "Theme ${theme.themeName}: textPrimary on background ratio is $ratioBg (expected >= 4.5)",
                ratioBg >= 4.5
            )
            assertTrue(
                "Theme ${theme.themeName}: textPrimary on surface ratio is $ratioSurface (expected >= 4.5)",
                ratioSurface >= 4.5
            )
            assertTrue(
                "Theme ${theme.themeName}: textPrimary on card ratio is $ratioCard (expected >= 4.5)",
                ratioCard >= 4.5
            )
        }
    }

    @Test
    fun testUserSpeechBubbleContrast() {
        for (theme in allThemes) {
            val userTextColor = if (theme.isDark) theme.colors.background else theme.colors.card
            val ratioUserBubble = contrastRatio(userTextColor, theme.colors.accent)

            assertTrue(
                "Theme ${theme.themeName}: userTextColor on accent ratio is $ratioUserBubble (expected >= 4.5)",
                ratioUserBubble >= 4.5
            )
        }
    }

    @Test
    fun testActiveComponentsAndBorderContrast() {
        for (theme in allThemes) {
            val borderRatio = contrastRatio(theme.colors.border, theme.colors.background)
            assertTrue(
                "Theme ${theme.themeName}: border on background ratio is $borderRatio (expected >= 1.05)",
                borderRatio >= 1.05
            )
        }
    }

    @Test
    fun testTextSecondaryAndSemanticColorsMeetWcagAA() {
        for (theme in allThemes) {
            val c = theme.colors
            val checks = listOf(
                "textSecondary on background" to contrastRatio(c.textSecondary, c.background),
                "textSecondary on surface" to contrastRatio(c.textSecondary, c.surface),
                "textSecondary on card" to contrastRatio(c.textSecondary, c.card),
                "accent on background" to contrastRatio(c.accent, c.background),
                "accent on card" to contrastRatio(c.accent, c.card),
                "accent on accentSoft" to contrastRatio(c.accent, c.accentSoft),
                "success on background" to contrastRatio(c.success, c.background),
                "success on successSoft" to contrastRatio(c.success, c.successSoft),
                "warning on background" to contrastRatio(c.warning, c.background),
                "warning on card" to contrastRatio(c.warning, c.card),
                "warning on warningSoft" to contrastRatio(c.warning, c.warningSoft)
            )
            for ((label, ratio) in checks) {
                assertTrue(
                    "Theme ${theme.themeName}: $label ratio is $ratio (expected >= 4.5)",
                    ratio >= 4.5
                )
            }
        }
    }
}
