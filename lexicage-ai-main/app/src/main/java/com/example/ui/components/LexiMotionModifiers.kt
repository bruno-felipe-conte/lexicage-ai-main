package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.data.LexiCoreBridge
import com.example.model.ThemeConfig
import com.example.ui.screens.plugins.StorieFilosofiaWorkspace
import com.example.ui.theme.bouncingClickable as themeBouncingClickable

fun storiePluginRenderer(): @Composable (LexiCoreBridge, ThemeConfig) -> Unit = { bridge, theme ->
    StorieFilosofiaWorkspace(bridge = bridge, theme = theme)
}

fun emptyPluginRenderer(): @Composable (LexiCoreBridge, ThemeConfig) -> Unit = { _, _ -> }

fun Modifier.bouncingClickable(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = themeBouncingClickable(enabled = enabled, onClick = onClick)
