package com.example.data

import androidx.compose.runtime.Composable
import com.example.model.ThemeConfig

interface LexiPluginContract {
    val id: String
    val descriptor: PluginDescriptor

    fun onInitialize(bridge: LexiCoreBridge) {}
    fun onInstall(bridge: LexiCoreBridge? = null) {}
    fun onUninstall(bridge: LexiCoreBridge? = null) {}

    @Composable
    fun Content(bridge: LexiCoreBridge, theme: ThemeConfig)
}

class RegisteredLexiPlugin(
    override val descriptor: PluginDescriptor,
    private val onInitCallback: (LexiCoreBridge) -> Unit = {},
    private val onInstallCallback: (LexiCoreBridge?) -> Unit = {},
    private val onUninstallCallback: (LexiCoreBridge?) -> Unit = {},
    private val contentRenderer: @Composable (LexiCoreBridge, ThemeConfig) -> Unit = { _, _ -> }
) : LexiPluginContract {
    override val id: String get() = descriptor.id

    override fun onInitialize(bridge: LexiCoreBridge) {
        onInitCallback(bridge)
    }

    override fun onInstall(bridge: LexiCoreBridge?) {
        onInstallCallback(bridge)
    }

    override fun onUninstall(bridge: LexiCoreBridge?) {
        onUninstallCallback(bridge)
    }

    @Composable
    override fun Content(bridge: LexiCoreBridge, theme: ThemeConfig) {
        contentRenderer(bridge, theme)
    }
}
