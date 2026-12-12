package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import com.example.model.ThemeConfig
import com.example.ui.ux.LocalLexiHapticsEnabled
import com.example.ui.ux.LocalReducedMotion

val LocalLexiThemeConfig = staticCompositionLocalOf { ThemeConfig.Default }

/** Erro neutro (M3 baseline) para temas que não definem `error` no JSON. */
private val DefaultErrorLight = Color(0xFFB3261E)
private val DefaultErrorContainerLight = Color(0xFFF9DEDC)
private val DefaultErrorDark = Color(0xFFF2B8B5)
private val DefaultErrorContainerDark = Color(0xFF601410)

/**
 * Limiar de luminância relativa acima do qual o conteúdo sobre a cor deve ser escuro.
 * 0.179 é o ponto em que preto e branco têm o mesmo contraste WCAG ((L+0.05)/0.05 == 1.05/(L+0.05)),
 * então a escolha sempre maximiza o contraste. Para os acentos dos 7 temas oficiais o resultado é
 * idêntico ao do limiar 0.4 sugerido no relatório (todos ficam < 0.13 ou > 0.43), mas cores
 * intermediárias como `textSecondary` escuro (≈0.36) recebem preto em vez de um branco de baixo contraste.
 */
private const val ON_COLOR_LUMINANCE_THRESHOLD = 0.179f

/**
 * Cor de conteúdo legível sobre [background], calculada pela luminância relativa.
 * Fundos claros recebem preto; fundos escuros recebem branco.
 * Preserva o contrato dos 6 temas originais (onPrimary preto nos escuros e branco nos claros,
 * coberto por `AccessibilityAndThemesE2ETest`).
 */
fun onColorFor(background: Color): Color =
    if (background.luminance() > ON_COLOR_LUMINANCE_THRESHOLD) Color.Black else Color.White

/** Cor de erro efetiva do tema: a definida no JSON ou o erro neutro M3 da polaridade. */
fun ThemeConfig.resolvedErrorColor(isDark: Boolean = this.isDark): Color {
    val custom = colors.error
    return if (custom.isSpecified) custom else if (isDark) DefaultErrorDark else DefaultErrorLight
}

/** Container de erro efetivo: derivado do erro customizado ou o container neutro M3. */
fun ThemeConfig.resolvedErrorContainerColor(isDark: Boolean = this.isDark): Color {
    val custom = colors.error
    return if (custom.isSpecified) {
        lerp(colors.background, custom, if (isDark) 0.24f else 0.16f)
    } else if (isDark) {
        DefaultErrorContainerDark
    } else {
        DefaultErrorContainerLight
    }
}

/** Camada `surfaceVariant` efetiva: a definida no JSON ou `card` (comportamento original). */
fun ThemeConfig.resolvedSurfaceVariant(): Color {
    val custom = colors.surfaceVariant
    return if (custom.isSpecified) custom else colors.card
}

/**
 * Mapeamento completo ThemeConfig → ColorScheme M3 (nenhum slot fica com o roxo padrão do M3:
 * error, tertiary, surfaceContainer*, outlineVariant, inverse* e surfaceTint são todos derivados do tema).
 */
fun ThemeConfig.toMaterialColorScheme(isDark: Boolean): ColorScheme {
    val c = this.colors
    val surfaceVariant = resolvedSurfaceVariant()
    val error = resolvedErrorColor(isDark)
    val errorContainer = resolvedErrorContainerColor(isDark)
    return if (isDark) {
        darkColorScheme(
            primary = c.accent,
            onPrimary = onColorFor(c.accent),
            primaryContainer = c.accentSoft,
            onPrimaryContainer = c.textPrimary,
            inversePrimary = c.accentSoft,
            secondary = c.textSecondary,
            onSecondary = onColorFor(c.textSecondary),
            secondaryContainer = surfaceVariant,
            onSecondaryContainer = c.textPrimary,
            tertiary = c.success,
            onTertiary = onColorFor(c.success),
            tertiaryContainer = c.successSoft,
            onTertiaryContainer = c.textPrimary,
            background = c.background,
            onBackground = c.textPrimary,
            surface = c.surface,
            onSurface = c.textPrimary,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = c.textSecondary,
            surfaceTint = Color.Transparent,
            inverseSurface = c.textPrimary,
            inverseOnSurface = c.background,
            error = error,
            onError = onColorFor(error),
            errorContainer = errorContainer,
            onErrorContainer = c.textPrimary,
            outline = c.border,
            outlineVariant = c.border.copy(alpha = 0.5f),
            surfaceBright = surfaceVariant,
            surfaceDim = c.background,
            surfaceContainerLowest = c.background,
            surfaceContainerLow = c.surface,
            surfaceContainer = c.card,
            surfaceContainerHigh = c.card,
            surfaceContainerHighest = surfaceVariant
        )
    } else {
        lightColorScheme(
            primary = c.accent,
            onPrimary = onColorFor(c.accent),
            primaryContainer = c.accentSoft,
            onPrimaryContainer = c.textPrimary,
            inversePrimary = c.accentSoft,
            secondary = c.textSecondary,
            onSecondary = onColorFor(c.textSecondary),
            secondaryContainer = surfaceVariant,
            onSecondaryContainer = c.textPrimary,
            tertiary = c.success,
            onTertiary = onColorFor(c.success),
            tertiaryContainer = c.successSoft,
            onTertiaryContainer = c.textPrimary,
            background = c.background,
            onBackground = c.textPrimary,
            surface = c.surface,
            onSurface = c.textPrimary,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = c.textSecondary,
            surfaceTint = Color.Transparent,
            inverseSurface = c.textPrimary,
            inverseOnSurface = c.background,
            error = error,
            onError = onColorFor(error),
            errorContainer = errorContainer,
            onErrorContainer = c.textPrimary,
            outline = c.border,
            outlineVariant = c.border.copy(alpha = 0.5f),
            surfaceBright = c.background,
            surfaceDim = c.surface,
            surfaceContainerLowest = c.background,
            surfaceContainerLow = c.surface,
            surfaceContainer = c.card,
            surfaceContainerHigh = c.card,
            surfaceContainerHighest = surfaceVariant
        )
    }
}

/**
 * Tema raiz do app.
 *
 * @param themeConfig tema escolhido pelo usuário (um dos 7 oficiais ou personalizado).
 * @param darkTheme polaridade do sistema. Só é aplicada quando [followSystem] é `true`:
 *   nesse modo ("Seguir sistema") o tema é trocado pelo par oficial de polaridade oposta
 *   ([ThemeConfig.resolveForSystem]). Com [followSystem] = `false` (padrão), o tema escolhido
 *   mantém sempre a própria polaridade — os 7 temas não são invertidos pelo sistema.
 * @param density densidade da interface (Comfortable padrão; Compact reduz espaços e alturas
 *   visuais, nunca o alvo de toque de 48dp).
 */
@Composable
fun MyApplicationTheme(
    themeConfig: ThemeConfig = ThemeConfig.Default,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    reducedMotion: Boolean = false,
    hapticsEnabled: Boolean = true,
    followSystem: Boolean = false,
    density: LexiDensity = LexiDensity.Comfortable,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    // "Seguir sistema" (Ajustes > Aparência): publica a polaridade do sistema para o BaseViewModel,
    // que resolve o tema claro/escuro escolhido e o devolve em `themeConfig`.
    androidx.compose.runtime.SideEffect {
        SystemDarkThemeState.update(darkTheme)
    }
    val effectiveTheme = remember(themeConfig, followSystem, darkTheme) {
        if (followSystem) themeConfig.resolveForSystem(darkTheme) else themeConfig
    }
    val isThemeDark = effectiveTheme.isDark

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isThemeDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> remember(effectiveTheme, isThemeDark) { effectiveTheme.toMaterialColorScheme(isThemeDark) }
    }

    val tokens = remember(effectiveTheme, density) { LexiDesignTokens.fromTheme(effectiveTheme, density) }
    val view = androidx.compose.ui.platform.LocalView.current
    if (!view.isInEditMode) {
        androidx.compose.runtime.SideEffect {
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            val insetsController = androidx.core.view.WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isThemeDark
            insetsController.isAppearanceLightNavigationBars = !isThemeDark
        }
    }

    CompositionLocalProvider(
        LocalLexiThemeConfig provides effectiveTheme,
        LocalLexiTokens provides tokens,
        LocalReducedMotion provides reducedMotion,
        LocalLexiHapticsEnabled provides hapticsEnabled
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = LexiShapes,
            typography = Typography,
            content = content
        )
    }
}
