package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.example.data.LexiCoreBridge
import com.example.model.ThemeConfig
import com.example.ui.screens.plugins.StorieFilosofiaWorkspace
import com.example.ui.theme.bouncingClickable as themeBouncingClickable

fun storiePluginRenderer(): @Composable (LexiCoreBridge, ThemeConfig) -> Unit = { bridge, theme ->
    StorieFilosofiaWorkspace(bridge = bridge, theme = theme)
}

fun emptyPluginRenderer(): @Composable (LexiCoreBridge, ThemeConfig) -> Unit = { _, _ -> }

/**
 * Atalho de `com.example.ui.theme.bouncingClickable` para o pacote de componentes.
 * Repassa o [role] (padrão `Role.Button`) para não perder a semântica do TalkBack;
 * a escala ao pressionar (97%), a mola calma e o respeito a `LocalReducedMotion` vêm de `LexiMotion`.
 */
fun Modifier.bouncingClickable(
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onClick: () -> Unit
): Modifier = themeBouncingClickable(enabled = enabled, role = role, onClick = onClick)
