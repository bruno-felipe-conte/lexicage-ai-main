package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.AppLanguage
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.data.tasks.BackgroundTaskCenter
import com.example.data.tasks.TaskState
import com.example.model.ThemeConfig
import com.example.ui.AdvancedSettingsSection
import com.example.ui.AjustesScreen
import com.example.ui.ajustes.SettingsCategory
import com.example.ui.ajustes.SettingsRoute
import com.example.ui.ajustes.UiDensityPreferences
import com.example.ui.ajustes.originCategory
import com.example.ui.ajustes.parent
import com.example.ui.components.NativeDownloadTaskReporter
import com.example.ui.conversa.ChatOnboardingContent
import com.example.ui.theme.LexiDensity
import com.example.ui.theme.MyApplicationTheme
import com.example.data.llm.NativeLlmManager
import com.example.data.llm.NativeModelInstallState
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * P14 / P15:
 * - Ajustes achatado (Ferramentas + grupo "Avançado"), rota explícita e seção VOICE.
 * - Densidade Compacto/Confortável persistida.
 * - Conteúdo puro do onboarding no chat (tamanho real do modelo, mensagem sugerida).
 * - Download de modelo alimentando o sheet "Tarefas".
 */
@RunWith(RobolectricTestRunner::class)
class SettingsFlattenAndChatOnboardingP14Test {

    @get:Rule
    val composeRule = createComposeRule()

    // ---------- Rota de Ajustes ----------

    @Test
    fun settingsRoute_encodeDecode_roundTrip_eFallbackParaHome() {
        val routes = listOf(
            SettingsRoute.Home,
            SettingsRoute.Category(SettingsCategory.VOICE_AUDIO),
            SettingsRoute.Advanced(AdvancedSettingsSection.VOICE, returnTo = SettingsCategory.VOICE_AUDIO),
            SettingsRoute.Advanced(AdvancedSettingsSection.DATA_DIAGNOSTICS)
        )
        routes.forEach { route ->
            assertEquals(route, SettingsRoute.decode(SettingsRoute.encode(route)))
        }
        assertEquals(SettingsRoute.Home, SettingsRoute.decode("lixo"))
        assertEquals(SettingsRoute.Home, SettingsRoute.decode("advanced:NAO_EXISTE"))
        assertEquals(SettingsRoute.Home, SettingsRoute.decode(null))
    }

    @Test
    fun settingsRoute_parent_voltaParaCategoriaDeOrigem() {
        val voiceAdvanced = SettingsRoute.Advanced(AdvancedSettingsSection.VOICE, SettingsCategory.VOICE_AUDIO)
        assertEquals(SettingsRoute.Category(SettingsCategory.VOICE_AUDIO), voiceAdvanced.parent())
        assertEquals(SettingsRoute.Home, SettingsRoute.Category(SettingsCategory.DATA).parent())
        assertNull(SettingsRoute.Home.parent())
        assertEquals(SettingsCategory.VOICE_AUDIO, AdvancedSettingsSection.VOICE.originCategory())
        assertEquals(AdvancedSettingsSection.VOICE, AdvancedSettingsSection.fromTabIndex(3))
    }

    // ---------- Densidade ----------

    @Test
    fun uiDensity_parse_padraoConfortavel() {
        assertEquals(LexiDensity.Comfortable, UiDensityPreferences.parse(null))
        assertEquals(LexiDensity.Comfortable, UiDensityPreferences.parse("qualquer"))
        assertEquals(LexiDensity.Compact, UiDensityPreferences.parse("compact"))
        assertEquals(LexiDensity.Comfortable, UiDensityPreferences.parse("Comfortable"))
    }

    @Test
    fun uiDensity_estadoEscopadoAsPreferencias_naoVazaCompactEntreTestes() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = context.getSharedPreferences(UiDensityPreferences.PREFS_NAME, android.content.Context.MODE_PRIVATE)
        prefs.edit().remove(UiDensityPreferences.KEY_UI_DENSITY).commit()
        UiDensityPreferences.resetForTests()
        try {
            assertEquals(LexiDensity.Comfortable, UiDensityPreferences.observe(context).value)

            UiDensityPreferences.save(context, LexiDensity.Compact)
            assertEquals(LexiDensity.Compact, UiDensityPreferences.observe(context).value)
            assertEquals(LexiDensity.Compact, UiDensityPreferences.load(context))

            // Limpeza externa do disco: load() relê e sincroniza o fluxo observado.
            prefs.edit().remove(UiDensityPreferences.KEY_UI_DENSITY).commit()
            assertEquals(LexiDensity.Comfortable, UiDensityPreferences.load(context))
            assertEquals(LexiDensity.Comfortable, UiDensityPreferences.observe(context).value)

            // Reset: o estado em memória não sobrevive; a próxima leitura volta ao disco.
            UiDensityPreferences.save(context, LexiDensity.Compact)
            prefs.edit().remove(UiDensityPreferences.KEY_UI_DENSITY).commit()
            UiDensityPreferences.resetForTests()
            assertEquals(LexiDensity.Comfortable, UiDensityPreferences.observe(context).value)
        } finally {
            prefs.edit().remove(UiDensityPreferences.KEY_UI_DENSITY).commit()
            UiDensityPreferences.resetForTests()
        }
    }

    // ---------- Onboarding no chat (conteúdo puro) ----------

    @Test
    fun chatOnboarding_tamanhoRealDoCatalogo_eMensagemSugerida() {
        assertEquals("~1,1 GB", ChatOnboardingContent.formatDownloadSize(1_150_000_000L))
        assertEquals("~530 MB", ChatOnboardingContent.formatDownloadSize(555_000_000L))

        val spec = ChatOnboardingContent.defaultOfflineSpec()
        assertNotNull(spec)
        assertTrue("modelo sugerido não deve exigir token HF", !spec!!.isGated)
        assertTrue(ChatOnboardingContent.offlineOptionTitle(spec).startsWith("Offline (baixar ~"))

        val beginner = ChatOnboardingContent.suggestedFirstMessage("en-US", "A1")
        val advanced = ChatOnboardingContent.suggestedFirstMessage("en-US", "B2")
        assertTrue(beginner.isNotBlank())
        assertTrue(beginner != advanced)
        assertTrue(ChatOnboardingContent.suggestedFirstMessage("es-ES", "AUTO").startsWith("¡Hola!"))
        // Idioma sem frase pronta cai num pedido em pt-BR
        assertTrue(ChatOnboardingContent.suggestedFirstMessage("xx-custom", "A1").startsWith("Oi!"))
    }

    // ---------- Tarefas: download de modelo ----------

    @Test
    fun nativeDownloadReporter_espelhaProgressoConclusaoEFalha() {
        val center = BackgroundTaskCenter()
        val native = NativeLlmManager.getInstance(ApplicationProvider.getApplicationContext())
        val modelId = "qwen3-1.7b"
        val taskId = NativeDownloadTaskReporter.taskId(modelId)

        NativeDownloadTaskReporter.sync(
            center, native, modelId,
            NativeModelInstallState.Downloading(0.4f, 400L, 1000L, "Baixando…")
        )
        assertEquals(TaskState.RUNNING, center.get(taskId)?.state)
        assertTrue(center.get(taskId)?.canCancel == true)

        NativeDownloadTaskReporter.sync(center, native, modelId, NativeModelInstallState.Installed("/x", 1000L))
        assertEquals(TaskState.DONE, center.get(taskId)?.state)

        NativeDownloadTaskReporter.sync(
            center, native, modelId,
            NativeModelInstallState.Downloading(0f, 0L, 0L, "Reiniciando")
        )
        NativeDownloadTaskReporter.sync(center, native, modelId, NativeModelInstallState.Error("sem rede"))
        assertEquals(TaskState.FAILED, center.get(taskId)?.state)
        assertTrue(center.get(taskId)?.canRetry == true)
    }

    // ---------- Raiz de Ajustes achatada ----------

    @Test
    fun ajustesHome_ferramentasEAvancadoRecolhivel_vozAbreSecaoVoice() {
        var openedSection: AdvancedSettingsSection? = null
        var pluginStoreOpened = false
        var density by mutableStateOf(LexiDensity.Comfortable)
        composeRule.setContent {
            val llmConfig by remember { mutableStateOf(LLMConfig(provider = LLMProvider.GEMINI)) }
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                AjustesScreen(
                    currentTheme = ThemeConfig.Default,
                    useLocalServer = false,
                    llmConfig = llmConfig,
                    availableGeminiModels = listOf("gemini-2.5-flash"),
                    isFetchingModels = false,
                    consolidatedCount = 0,
                    masteredCount = 0,
                    currentLanguage = AppLanguage.PT,
                    onApplyTheme = {},
                    onToggleUseLocalServer = {},
                    onUpdateLlmProvider = {},
                    onUpdateGeminiKey = {},
                    onSelectGeminiModel = {},
                    onRefreshGeminiModels = {},
                    onUpdateCustomLlm = { _, _, _, _ -> },
                    onUpdateOllama = { _, _ -> },
                    onExportJson = { "{}" },
                    onExportAnki = { "" },
                    onResetDatabase = {},
                    isAdvancedFullscreen = false,
                    onOpenAdvancedSettings = { section -> openedSection = section },
                    onOpenPluginStore = { pluginStoreOpened = true },
                    uiDensity = density,
                    onSetUiDensity = { density = it }
                )
            }
        }
        composeRule.waitForIdle()

        // Sem as entradas antigas de camada "Avançado"
        assertTrue(composeRule.onAllNodesWithTag("advanced_settings_entry_btn").fetchSemanticsNodes().isEmpty())

        // Ferramentas -> loja de plugins
        composeRule.onNodeWithTag("settings_tools_plugin_store_row").performScrollTo().performClick()
        assertTrue(pluginStoreOpened)

        // Dados continua visível com o grupo recolhido; atalhos só ao expandir
        composeRule.onNodeWithTag("settings_category_data").performScrollTo().assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("settings_advanced_voice_row").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("settings_advanced_group_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_advanced_voice_row").performScrollTo().performClick()
        assertEquals(AdvancedSettingsSection.VOICE, openedSection)

        // Aparência > Densidade
        composeRule.onNodeWithTag("settings_category_appearance").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("appearance_density_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("density_option_compact").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(LexiDensity.Compact, density)
    }
}
