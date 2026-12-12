package com.example

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.core.study.StudyPreferences
import com.example.core.study.StudyPreferencesRepository
import com.example.core.tts.HybridTtsRouter
import com.example.data.AppLanguage
import com.example.data.InstallState
import com.example.data.PluginCategory
import com.example.data.PluginDescriptor
import com.example.data.PluginRegistry
import com.example.data.llm.ApiKeyAutoDetector
import com.example.data.llm.InputClassification
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.data.llm.ProbeHttpExecutor
import com.example.data.llm.ProbeHttpResponse
import com.example.data.sync.ExternalLlmPromptBuilder
import com.example.model.ThemeConfig
import com.example.ui.AjustesScreen
import com.example.ui.ajustes.SettingsCategory
import com.example.ui.components.LexiNavigationDrawerContent
import com.example.ui.screens.PluginStoreScreen
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class E60SettingsDrawerAndAutoDetectTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun apiKeyAutoDetector_detectsKnownAndNewPrefixesWithoutRegexRejection() = runBlocking {
        val fakeGeminiBody = """
            {"models":[{"name":"models/gemini-2.5-flash","supportedGenerationMethods":["generateContent"]}]}
        """.trimIndent()
        val fakeOpenAiBody = """{"data":[{"id":"gpt-4o-mini"}]}"""
        val fakeOllamaBody = """{"models":[{"name":"llama3.2:latest"}]}"""

        val executor = ProbeHttpExecutor { url, _ ->
            when {
                url.contains("generativelanguage.googleapis.com") -> ProbeHttpResponse(200, fakeGeminiBody)
                url.contains(":11434/api/tags") -> ProbeHttpResponse(200, fakeOllamaBody)
                url.contains("openrouter.ai") || url.contains("anthropic.com") ||
                    url.contains("groq.com") || url.contains("api.x.ai") ||
                    url.contains("perplexity.ai") || url.contains("api.openai.com") -> ProbeHttpResponse(200, fakeOpenAiBody)
                else -> ProbeHttpResponse(404, "{}")
            }
        }

        // Prefixos Gemini AIza e AQ.
        val resAiza = ApiKeyAutoDetector.detectAndValidate("AIzaSyFakeKeyExample123456", executor)
        assertTrue(resAiza.isConnected)
        assertEquals(LLMProvider.GEMINI, resAiza.detectedProvider)
        assertEquals("gemini-2.5-flash", resAiza.selectedModel)

        val resAq = ApiKeyAutoDetector.detectAndValidate("AQ.AbCdEfGhIjKlMnOpQrStUvWx", executor)
        assertTrue(resAq.isConnected)
        assertEquals(LLMProvider.GEMINI, resAq.detectedProvider)

        // OpenRouter, Anthropic, Groq, xAI, Perplexity
        val or = ApiKeyAutoDetector.detectAndValidate("sk-or-v1-secret-sample", executor)
        assertEquals("OpenRouter", or.detectedProviderLabel)
        assertEquals("https://openrouter.ai/api/v1", or.detectedBaseUrl)

        val ant = ApiKeyAutoDetector.detectAndValidate("sk-ant-api03-secret", executor)
        assertEquals("Anthropic", ant.detectedProviderLabel)

        val groq = ApiKeyAutoDetector.detectAndValidate("gsk_secret_1234567890", executor)
        assertEquals("Groq", groq.detectedProviderLabel)

        val xai = ApiKeyAutoDetector.detectAndValidate("xai-secret-1234567890", executor)
        assertEquals("xAI (Grok)", xai.detectedProviderLabel)

        val pplx = ApiKeyAutoDetector.detectAndValidate("pplx-secret-1234567890", executor)
        assertEquals("Perplexity", pplx.detectedProviderLabel)

        // Prefixo desconhecido não é rejeitado e consegue sondar candidatos
        val unknown = ApiKeyAutoDetector.classifyInput("custom_future_prefix_abc12345")
        assertTrue(unknown is InputClassification.ApiKey)
        val resUnknown = ApiKeyAutoDetector.detectAndValidate("custom_future_prefix_abc12345", executor)
        assertTrue(resUnknown.isConnected)

        // HTTP remoto bloqueado, loopback Ollama permitido
        val blockedRemoteHttp = ApiKeyAutoDetector.detectAndValidate("http://remote-insecure.example.com/v1", executor)
        assertTrue(blockedRemoteHttp.isError)
        assertFalse(blockedRemoteHttp.isConnected)

        val localOllama = ApiKeyAutoDetector.detectAndValidate("http://localhost:11434", executor)
        assertTrue(localOllama.isConnected)
        assertEquals(LLMProvider.OLLAMA, localOllama.detectedProvider)

        // Chave nunca vaza em erro
        val leakingExecutor = ProbeHttpExecutor { _, _ ->
            ProbeHttpResponse(401, "Invalid key AIzaSyLeakSecret999999")
        }
        val errState = ApiKeyAutoDetector.detectAndValidate("AIzaSyLeakSecret999999", leakingExecutor)
        assertTrue(errState.isError)
        assertFalse(errState.statusMessage.orEmpty().contains("AIzaSyLeakSecret999999"))
    }

    @Test
    fun settingsHome_hasExactlySixCategories_withoutAdvanced() {
        val theme = ThemeConfig.fromJson(ThemeConfig.CUPERTINO_PURE_LIGHT_JSON)
        composeRule.setContent {
            MyApplicationTheme(themeConfig = theme) {
                AjustesScreen(
                    currentTheme = theme,
                    useLocalServer = false,
                    llmConfig = LLMConfig(),
                    availableGeminiModels = emptyList(),
                    isFetchingModels = false,
                    consolidatedCount = 12,
                    masteredCount = 4,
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
                    onResetDatabase = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_categories_home").assertIsDisplayed()
        SettingsCategory.entries.forEach { category ->
            composeRule.onNodeWithTag(category.testTag).assertExists()
        }
        composeRule.onAllNodesWithTag("advanced_settings_entry_btn").assertCountEquals(0)
        composeRule.onAllNodesWithTag("ai_advanced_toggle").assertCountEquals(0)
    }

    @Test
    fun appearance_shows3x2ThemeGridWithoutDescriptions_and_practiceShowsCefrList() {
        val theme = ThemeConfig.fromJson(ThemeConfig.CUPERTINO_PURE_LIGHT_JSON)
        composeRule.setContent {
            MyApplicationTheme(themeConfig = theme) {
                AjustesScreen(
                    currentTheme = theme,
                    useLocalServer = false,
                    llmConfig = LLMConfig(),
                    availableGeminiModels = emptyList(),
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
                    initialCategory = SettingsCategory.APPEARANCE
                )
            }
        }

        composeRule.onNodeWithTag("theme_grid_3x2").assertExists()
        composeRule.onNodeWithTag("theme_tile_Cupertino Pure").assertExists()
        composeRule.onNodeWithTag("theme_tile_Floresta Nórdica").assertExists()
        // Sem legenda descritiva dentro da grade 3x2
        composeRule.onNodeWithText("Apple HIG Minimal").assertDoesNotExist()
        composeRule.onNodeWithText("Papel & Café Quente").assertDoesNotExist()

        // Voltar e abrir Prática para validar lista CEFR vertical
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(SettingsCategory.PRACTICE.testTag).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pedagogy_cefr_list").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("pedagogy_cefr_auto").assertExists()
        composeRule.onNodeWithTag("pedagogy_cefr_c1").assertExists()
    }

    @Test
    fun ai_voice_and_data_categories_consolidateUnifiedControls() {
        val theme = ThemeConfig.fromJson(ThemeConfig.CUPERTINO_PURE_LIGHT_JSON)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val router = HybridTtsRouter(context)

        composeRule.setContent {
            MyApplicationTheme(themeConfig = theme) {
                AjustesScreen(
                    currentTheme = theme,
                    useLocalServer = false,
                    llmConfig = LLMConfig(),
                    availableGeminiModels = listOf("gemini-2.5-flash"),
                    isFetchingModels = false,
                    consolidatedCount = 5,
                    masteredCount = 2,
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
                    hybridTtsRouter = router,
                    onOpenExternalLlmSync = {},
                    initialCategory = SettingsCategory.AI_TUTOR
                )
            }
        }
        composeRule.waitForIdle()

        // IA em tela única
        composeRule.onNodeWithTag("ai_test_connection_btn").assertExists()
        composeRule.onNodeWithTag("ai_external_llm_sync_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("ai_custom_server_toggle").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("open_native_catalog_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("ai_more_options_toggle").performScrollTo().assertIsDisplayed()

        // Voz & Áudio em tela única (sem cartão Piper sem runtime)
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(SettingsCategory.VOICE_AUDIO.testTag).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tts_open_voice_picker_btn").assertExists()
        composeRule.onNodeWithTag("tts_test_voice_btn").assertExists()
        composeRule.onNodeWithTag("tts_open_cloud_advanced_btn").assertExists()
        composeRule.onNodeWithTag("tts_clear_cache_summary_btn").assertExists()
        composeRule.onAllNodesWithTag("tts_piper_download_btn").assertCountEquals(0)

        // Dados consolidados
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(SettingsCategory.DATA.testTag).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("data_export_unified_card").performScrollTo().assertExists()
        composeRule.onNodeWithTag("btn_backup_export_json").performScrollTo().assertExists()
        composeRule.onNodeWithTag("btn_backup_restore_json").performScrollTo().assertExists()
        composeRule.onNodeWithTag("data_privacy_retention_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("switch_clarity_opt_in").performScrollTo().assertExists()
        composeRule.onNodeWithTag("data_wipe_all_btn").performScrollTo().assertExists()
    }

    @Test
    fun compactDrawer_and_pluginFilter_respectActiveLanguage() {
        val theme = ThemeConfig.fromJson(ThemeConfig.CUPERTINO_PURE_LIGHT_JSON)
        val italianInstalled = PluginDescriptor(
            id = PluginRegistry.PLUGIN_STORIE_STUDIO,
            namePt = "Estúdio de Histórias Italianas",
            shortBadgePt = "Storie",
            descriptionPt = "Histórias graduadas em italiano",
            iconGlyph = "📖",
            category = PluginCategory.STUDY_TOOL,
            version = "1.0.0",
            sizeKb = 120,
            permissions = emptySet(),
            installState = InstallState.INSTALLED,
            isCuratedItalianOnly = true,
            isPinnedToTopBar = true
        )
        val generalInstalled = PluginDescriptor(
            id = PluginRegistry.PLUGIN_ANKI_NOTION,
            namePt = "Anki & Notion",
            shortBadgePt = "Anki",
            descriptionPt = "Exportador de baralhos",
            iconGlyph = "🗂",
            category = PluginCategory.CONNECTOR,
            version = "1.0.0",
            sizeKb = 80,
            permissions = emptySet(),
            installState = InstallState.INSTALLED,
            isCuratedItalianOnly = false,
            isPinnedToTopBar = true
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = theme) {
                LexiNavigationDrawerContent(
                    theme = theme,
                    currentLanguage = AppLanguage.PT,
                    activeTab = 1,
                    conversas = emptyList(),
                    activeConversaId = "",
                    searchQuery = "",
                    searchResultIds = emptyList(),
                    isPermanentMode = false,
                    useCanonicalTabTags = true,
                    onSearchQueryChange = {},
                    onClearSearch = {},
                    onCollapseDrawer = {},
                    onNewFreeConversa = {},
                    onSelectTab = {},
                    onSelectConversa = {},
                    onRenameConversa = { _, _ -> },
                    onTogglePinConversa = { _, _ -> },
                    onDeleteConversa = {},
                    installedPlugins = listOf(italianInstalled, generalInstalled),
                    activeTargetLanguage = "en-US"
                )
            }
        }

        composeRule.onNodeWithTag("drawer_search_toggle").assertExists()
        composeRule.onNodeWithTag("chat_new_free_session_btn").assertExists()
        composeRule.onNodeWithTag("tab_button_lexico").assertExists()
        // P13: Escrita é sub-aba da Biblioteca (seletor no destino), não mais atalho do drawer;
        // o drawer mantém Biblioteca (tab_button_lexico) e o avatar Você (tab_button_ajustes).
        composeRule.onNodeWithTag("tab_button_ajustes").assertExists()
        composeRule.onNodeWithTag("tab_button_escrita").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_plugins_strip").assertExists()
        composeRule.onNodeWithTag("drawer_plugins_expand_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_plugin_item_${PluginRegistry.PLUGIN_ANKI_NOTION}").assertExists()
        // Mesmo instalado e fixado, plugin exclusivo de italiano fica oculto com ativo = en-US
        composeRule.onAllNodesWithTag("drawer_plugin_item_${PluginRegistry.PLUGIN_STORIE_STUDIO}").assertCountEquals(0)
    }

    @Test
    fun pluginStore_hidesInstalledItalianPlugin_whenActiveLanguageIsEnglish() {
        val theme = ThemeConfig.fromJson(ThemeConfig.CUPERTINO_PURE_LIGHT_JSON)
        val italianInstalled = PluginDescriptor(
            id = PluginRegistry.PLUGIN_STORIE_STUDIO,
            namePt = "Estúdio de Histórias Italianas",
            shortBadgePt = "Storie",
            descriptionPt = "Histórias graduadas em italiano",
            iconGlyph = "📖",
            category = PluginCategory.STUDY_TOOL,
            version = "1.0.0",
            sizeKb = 120,
            permissions = emptySet(),
            installState = InstallState.INSTALLED,
            isCuratedItalianOnly = true
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = theme) {
                PluginStoreScreen(
                    plugins = listOf(italianInstalled),
                    currentTheme = theme,
                    currentLanguage = AppLanguage.PT,
                    onDownloadPlugin = {},
                    onOpenPlugin = {},
                    onTogglePinPlugin = {},
                    onUninstallPlugin = {},
                    activeTargetLanguage = "en-US"
                )
            }
        }

        composeRule.onNodeWithText("Estúdio de Histórias Italianas").assertDoesNotExist()
    }

    @Test
    fun studyPreferences_removedDailyGoalTarget_and_migratesLegacyReminderOnce() = runBlocking {
        val hasDailyGoalTarget = StudyPreferences::class.java.declaredFields.any { it.name == "dailyGoalTarget" }
        assertFalse("dailyGoalTarget deve ter sido removido na E60", hasDailyGoalTarget)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = StudyPreferencesRepository.getInstance(context)
        repo.resetForTest()
        val legacyPrefs = context.getSharedPreferences("lexicage_study_rhythm", Context.MODE_PRIVATE)
        legacyPrefs.edit()
            .putBoolean("reminder_enabled", true)
            .putInt("reminder_hour", 19)
            .commit()

        val method = StudyPreferencesRepository::class.java.getDeclaredMethod("migrateLegacyRhythmReminderIfNeeded")
        method.isAccessible = true
        method.invoke(repo)

        assertTrue(repo.current.dailyReminderEnabled)
        assertEquals(19, repo.current.dailyReminderHour)

        // Idempotente: desabilitar manualmente não é revertido na chamada seguinte
        repo.setDailyReminder(enabled = false, hour = 19, minute = 0)
        method.invoke(repo)
        assertFalse(repo.current.dailyReminderEnabled)
    }

    @Test
    fun externalPromptBuilder_doesNotFallbackToItalianOrSostantivo() {
        val prompt = ExternalLlmPromptBuilder.buildPrompt(
            targetLanguageCode = "",
            targetLanguageName = ""
        )
        assertFalse(prompt.contains("Sostantivo"))
        assertFalse(prompt.contains("(\"it\")"))
        assertTrue(prompt.contains("\"language\": \"und\""))
    }
}
