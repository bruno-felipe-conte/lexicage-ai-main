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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.model.ThemeConfig
import com.example.ui.ux.LocalLexiHapticsEnabled
import com.example.ui.ux.LocalReducedMotion

val LocalLexiThemeConfig = staticCompositionLocalOf { ThemeConfig.Default }

fun ThemeConfig.toMaterialColorScheme(isDark: Boolean): ColorScheme {
    val c = this.colors
    return if (isDark) {
        darkColorScheme(
            primary = c.accent,
            onPrimary = Color.Black,
            primaryContainer = c.accentSoft,
            onPrimaryContainer = c.accent,
            secondary = c.accent,
            onSecondary = Color.Black,
            background = c.background,
            onBackground = c.textPrimary,
            surface = c.surface,
            onSurface = c.textPrimary,
            surfaceVariant = c.card,
            onSurfaceVariant = c.textSecondary,
            outline = c.border
        )
    } else {
        lightColorScheme(
            primary = c.accent,
            onPrimary = Color.White,
            primaryContainer = c.accentSoft,
            onPrimaryContainer = c.accent,
            secondary = c.accent,
            onSecondary = Color.White,
            background = c.background,
            onBackground = c.textPrimary,
            surface = c.surface,
            onSurface = c.textPrimary,
            surfaceVariant = c.card,
            onSurfaceVariant = c.textSecondary,
            outline = c.border
        )
    }
}

@Composable
fun MyApplicationTheme(
    themeConfig: ThemeConfig = ThemeConfig.Default,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    reducedMotion: Boolean = false,
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val isThemeDark = themeConfig.isDark

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isThemeDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> themeConfig.toMaterialColorScheme(isThemeDark)
    }

    val tokens = LexiDesignTokens.fromTheme(themeConfig)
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
        LocalLexiThemeConfig provides themeConfig,
        LocalLexiTokens provides tokens,
        LocalReducedMotion provides reducedMotion,
        LocalLexiHapticsEnabled provides hapticsEnabled
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
