package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.llm.GeminiLlmBackend
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.LlmError
import com.example.data.llm.LlmRequest
import com.example.data.llm.LlmResult
import com.example.data.llm.NativeLlmManager
import com.example.data.llm.extractApiErrorDetail
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.model.Tier
import com.example.ui.AjustesScreen
import com.example.ui.lexico.quickReviewBannerItem
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-mdpi")
class LlmAndUiPolishTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun rankGeminiChatModels_ordersNewestStableFlashFirstAndFiltersNonChat() {
        val ranked = LLMManager.rankGeminiChatModels(
            listOf(
                "gemini-1.5-flash",
                "gemini-2.0-flash",
                "gemini-2.5-flash-tts",
                "gemini-2.5-pro",
                "gemini-2.5-flash",
                "gemini-flash-latest",
                "gemini-3.0-flash"
            )
        )
        assertTrue(ranked.none { it.contains("tts") })
        assertEquals("gemini-3.0-flash", ranked.first())
        assertTrue(ranked.indexOf("gemini-2.5-flash") < ranked.indexOf("gemini-2.0-flash"))
        assertTrue(ranked.indexOf("gemini-2.0-flash") < ranked.indexOf("gemini-1.5-flash"))
    }

    @Test
    fun geminiBackend_autoRecoversFromHttp404UsingDiscoveredModel() = runBlocking {
        val triedUrls = mutableListOf<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val url = chain.request().url.toString()
                triedUrls.add(url)
                if (url.contains("gemini-2.5-flash:generateContent")) {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(404)
                        .message("Not Found")
                        .body("""{"error":{"message":"models/gemini-2.5-flash is not found"}}""".toResponseBody("application/json".toMediaType()))
                        .build()
                } else {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body("""{"candidates":[{"content":{"parts":[{"text":"Ciao! Come stai?"}]}}]}""".toResponseBody("application/json".toMediaType()))
                        .build()
                }
            })
            .build()

        var switchedTo: String? = null
        val backend = GeminiLlmBackend(
            client = client,
            keyResolver = { it.geminiApiKey },
            discoveredModelsProvider = { listOf("gemini-flash-latest") },
            onModelAutoSwitched = { switchedTo = it }
        )

        val result = backend.complete(
            req = LlmRequest(system = "Tutor", turns = listOf("user" to "Ciao")),
            cfg = LLMConfig(provider = LLMProvider.GEMINI, geminiApiKey = "AIzaTestKey123", geminiSelectedModel = "gemini-2.5-flash")
        )

        assertTrue("Expected Ok after 404 fallback, got $result", result is LlmResult.Ok)
        assertEquals("Ciao! Come stai?", (result as LlmResult.Ok).text)
        assertEquals("gemini-flash-latest", switchedTo)
        assertEquals(2, triedUrls.size)
    }

    @Test
    fun geminiBackend_extractsGoogleErrorDetailWhenAll404Fail() = runBlocking {
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(404)
                    .message("Not Found")
                    .body("""{"error":{"message":"Model not found for API version v1beta"}}""".toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val backend = GeminiLlmBackend(client = client, keyResolver = { it.geminiApiKey })
        val result = backend.complete(
            req = LlmRequest(system = "Tutor", turns = listOf("user" to "Ciao")),
            cfg = LLMConfig(provider = LLMProvider.GEMINI, geminiApiKey = "AIzaTestKey123", geminiSelectedModel = "gemini-2.5-flash")
        )

        assertTrue(result is LlmResult.Fail)
        val err = (result as LlmResult.Fail).error
        assertTrue(err is LlmError.Http)
        assertEquals(404, (err as LlmError.Http).code)
        assertEquals("Model not found for API version v1beta", err.detail)
        assertNull(extractApiErrorDetail("not json"))
    }

    @Test
    fun resolveWorkingGeminiModel_skips404AndSelectsProbedWorkingModel() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = LLMManager(context)
        val result = manager.resolveWorkingGeminiModel(
            apiKey = "AIzaTestKey",
            discoveredModels = listOf("gemini-2.5-flash", "gemini-flash-latest")
        ) { _, model ->
            if (model == "gemini-flash-latest") {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("HTTP 404"))
            }
        }
        assertTrue(result.isSuccess)
        assertEquals("gemini-flash-latest", result.getOrNull()?.first)
    }

    @Test
    fun resolveWorkingGeminiModel_reachesWorkingModelBeyondEightCandidates() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = LLMManager(context)
        val discovered = listOf(
            "gemini-4-hydrogen",
            "gemini-4-neon",
            "gemini-4-argon",
            "gemini-4-carbon",
            "gemini-3.5-pro",
            "gemini-3.5-flash",
            "gemini-3-pro",
            "gemini-3-flash",
            "gemini-3.5-flash-lite",
            "gemini-2.5-flash"
        )
        val result = manager.resolveWorkingGeminiModel(
            apiKey = "AIzaTestKey",
            discoveredModels = discovered
        ) { _, model ->
            if (model == "gemini-3.5-flash-lite") {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("HTTP 429: quota"))
            }
        }
        assertTrue(result.isSuccess)
        assertEquals("gemini-3.5-flash-lite", result.getOrNull()?.first)
    }

    @Test
    fun geminiBackend_fallsBackToNextModelOn429And503() = runBlocking {
        val tried = mutableListOf<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val url = chain.request().url.toString()
                tried.add(url)
                when {
                    url.contains("gemini-3.0-flash:generateContent") -> Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(503)
                        .message("Service Unavailable")
                        .body("""{"error":{"message":"high demand"}}""".toResponseBody("application/json".toMediaType()))
                        .build()
                    url.contains("gemini-2.5-flash:generateContent") -> Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(429)
                        .message("Too Many Requests")
                        .body("""{"error":{"message":"quota exceeded"}}""".toResponseBody("application/json".toMediaType()))
                        .build()
                    else -> Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body("""{"candidates":[{"content":{"parts":[{"text":"Perfetto!"}]}}]}""".toResponseBody("application/json".toMediaType()))
                        .build()
                }
            })
            .build()

        val backend = GeminiLlmBackend(
            client = client,
            keyResolver = { it.geminiApiKey },
            discoveredModelsProvider = { listOf("gemini-2.5-flash", "gemini-2.5-flash-lite") },
            maxNon404Attempts = 3,
            delayFn = {}
        )

        val result = backend.complete(
            req = LlmRequest(system = "Tutor", turns = listOf("user" to "Ciao")),
            cfg = LLMConfig(provider = LLMProvider.GEMINI, geminiApiKey = "AIzaTestKey123", geminiSelectedModel = "gemini-3.0-flash")
        )

        assertTrue("Expected Ok after 503+429 fallback, got $result", result is LlmResult.Ok)
        assertEquals("Perfetto!", (result as LlmResult.Ok).text)
        assertEquals(3, tried.size)
    }

    @Test
    fun validateModelHeader_acceptsGgufAndLitertlmWhileRejectingZipHtml() {
        val ggufBytes = byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte(), 3, 0)
        assertTrue(NativeLlmManager.isGgufHeader(ggufBytes))
        assertNull(NativeLlmManager.validateLitertlmHeader(ggufBytes))

        val zipErr = NativeLlmManager.validateLitertlmHeader(byteArrayOf('P'.code.toByte(), 'K'.code.toByte(), 3, 4))
        assertNotNull(zipErr)

        val htmlErr = NativeLlmManager.validateLitertlmHeader("<html>401</html>".toByteArray())
        assertNotNull(htmlErr)

        val valid = NativeLlmManager.validateLitertlmHeader(byteArrayOf(0x4C, 0x54, 0x52, 0x54, 0x01, 0x00))
        assertNull(valid)
    }

    @Test
    fun quickReviewBanner_rendersFullButtonLabelsAt360dpWithTouchTargets() {
        val sampleLemma = LemmaItem(
            id = "lem_1",
            lemma = "andare",
            pos = "Verbo",
            translation = "ir",
            textShare = 4.0,
            globalUtility = 95,
            priorityScore = 90.0,
            tier = Tier.ESSENTIAL,
            retentionState = 1,
            dueAt = 0L,
            variations = emptyList(),
            exampleSentence = "Don Fabrizio andava avanti e indietro."
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                LazyColumn(modifier = Modifier.width(360.dp)) {
                    quickReviewBannerItem(
                        currentReviewItem = sampleLemma,
                        pendingCount = 2,
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        onSpeakText = {},
                        onConfirmReviewForgot = {},
                        onConfirmReviewSuccess = {},
                        onConfirmReviewEasy = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val showAnswer = composeRule.onNodeWithTag("review_show_answer_button")
        showAnswer.assertIsDisplayed()
        assertTrue(showAnswer.getUnclippedBoundsInRoot().height >= 47.9.dp)
        showAnswer.performClick()
        composeRule.waitForIdle()

        listOf("Errei", "Difícil", "Lembrei", "Fácil").forEach { label ->
            composeRule.onNodeWithText(label).assertIsDisplayed()
        }
        listOf("review_forgot_button", "review_hard_button", "review_remembered_button", "review_easy_button").forEach { tag ->
            val bounds = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            assertTrue("$tag height=${bounds.height}", bounds.height >= 47.9.dp)
        }
    }

    @Test
    fun languagePresets_provideLocalizedGreetingHintAndSampleForAllLanguages() {
        listOf("it", "en", "es", "fr", "de", "pt", "ja").forEach { code ->
            val preset = com.example.data.language.LanguagePresetRegistry.forCode(code)
            assertTrue("greeting $code", preset.welcomeGreeting.isNotBlank())
            assertTrue("sample $code", preset.sampleWritingText.isNotBlank())
            val two = preset.buildAudioHint(listOf("a1", "b2"))
            val one = preset.buildAudioHint(listOf("a1"))
            val none = preset.buildAudioHint(emptyList())
            assertTrue(two.contains("a1") && two.contains("b2"))
            assertTrue(one.contains("a1"))
            assertTrue(none.isNotBlank())
        }
        val en = com.example.data.language.LanguagePresetRegistry.forCode("en")
        assertTrue(en.welcomeGreeting.startsWith("Hello"))
        assertEquals("en-US", en.bcp47Locale)
    }

    @Test
    fun formatGgufPrompt_usesTemplateByModelFamily() {
        val qwen = NativeLlmManager.formatGgufPromptForModel("qwen3-1.7b", "sys", "oi")
        assertTrue(qwen.contains("<|im_start|>system"))

        val gemma = NativeLlmManager.formatGgufPromptForModel("gemma-3-1b", "sys", "oi")
        assertTrue(gemma.startsWith("<start_of_turn>user"))
        assertTrue(gemma.endsWith("<start_of_turn>model\n"))

        val llama = NativeLlmManager.formatGgufPromptForModel("llama-3.2", "sys", "oi")
        assertTrue(llama.contains("<|start_header_id|>assistant<|end_header_id|>"))

        val noSys = NativeLlmManager.formatGgufPromptForModel(null, "", "oi")
        assertTrue(noSys.startsWith("<|im_start|>user"))
    }

    @Test
    fun buildOcrModelCandidates_startsWithSelectedAndCapsAtEight() {
        val manager = LLMManager(ApplicationProvider.getApplicationContext<Context>())
        manager.discoveredGeminiModels = (1..12).map { "gemini-2.$it-flash" }
        val candidates = manager.buildOcrModelCandidates(
            LLMConfig(provider = LLMProvider.GEMINI, geminiSelectedModel = "gemini-2.5-pro")
        )
        assertEquals("gemini-2.5-pro", candidates.first())
        assertTrue(candidates.size <= 8)
        assertEquals(candidates.size, candidates.distinct().size)
    }

    @Test
    fun ajustesScreen_rendersAllThreeTabsWithoutClippingAt360dp() {
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                    AjustesScreen(
                        currentTheme = ThemeConfig.Default,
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
                        onResetDatabase = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Hub em categorias + sub-telas + Modo Avançado em 360dp sem clipping (ADR 0038)
        composeRule.onNodeWithTag("settings_category_ai").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_connection_status_card").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_category_appearance").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_selector_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_category_languages").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("study_languages_manager_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_category_ai").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_test_connection_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_category_data").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("data_export_unified_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun vocabularyRepository_excludesWritingLabLemmasFromParetoCoverage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = com.example.data.VocabularyRepository(context)
        val lemmas = listOf(
            LemmaItem(
                id = "lem_doc_book_essere",
                lemma = "essere",
                pos = "Verbo",
                translation = "ser",
                textShare = 10.0,
                globalUtility = 95,
                priorityScore = 80.0,
                tier = Tier.ESSENTIAL,
                retentionState = 2,
                variations = emptyList(),
                exampleSentence = "Io sono"
            ),
            LemmaItem(
                id = "lem_doc_writing_lab_test",
                lemma = "prova",
                pos = "Sostantivo",
                translation = "teste",
                textShare = 93.0,
                globalUtility = 70,
                priorityScore = 60.0,
                tier = Tier.NICHE,
                retentionState = 1,
                variations = emptyList(),
                exampleSentence = "Una prova"
            ),
            LemmaItem(
                id = "lem_doc_book_avere",
                lemma = "avere",
                pos = "Verbo",
                translation = "ter",
                textShare = 7.0,
                globalUtility = 92,
                priorityScore = 78.0,
                tier = Tier.ESSENTIAL,
                retentionState = 1,
                variations = emptyList(),
                exampleSentence = "Ho un libro"
            )
        )

        assertEquals(10.0, repo.getSolidCoverage(lemmas), 0.01)
        assertEquals(7.0, repo.getTodayCoverage(lemmas), 0.01)
    }
}
