package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.PluginRegistry
import com.example.data.PluginStatus
import com.example.data.language.LanguagePresetRegistry
import com.example.data.llm.GeminiLlmBackend
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.data.llm.LlmRequest
import com.example.data.llm.LlmResult
import com.example.ui.screens.hasRegisteredPluginWorkspace
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class P1ArchitectureAndResilienceTest {

    @Test
    fun geminiBackend_capsAtTwoAttemptsOutside404RespectsRetryAfterAndCachesHealthyModel() = runBlocking {
        var nowMs = 1_000_000L
        val delays = mutableListOf<Long>()
        val tried = mutableListOf<String>()
        var failAll = true

        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val url = chain.request().url.toString()
                tried.add(url)
                if (failAll) {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(429)
                        .message("Too Many Requests")
                        .header("Retry-After", "1")
                        .body("""{"error":{"message":"rate limited"}}""".toResponseBody("application/json".toMediaType()))
                        .build()
                } else {
                    Response.Builder()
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
            discoveredModelsProvider = { listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-flash-latest") },
            clockMs = { nowMs },
            delayFn = { ms -> delays.add(ms) }
        )

        val cfg = LLMConfig(
            provider = LLMProvider.GEMINI,
            geminiApiKey = "AIzaTestKey123",
            geminiSelectedModel = "gemini-3.0-flash"
        )

        // 1) Fora de 404, deve parar após no máximo 2 tentativas e aplicar backoff/cooldown
        val failRes = backend.complete(LlmRequest(system = "Tutor", turns = listOf("user" to "Ciao")), cfg)
        assertTrue(failRes is LlmResult.Fail)
        assertEquals("Máximo 2 tentativas fora de 404", 2, tried.size)
        assertTrue("Deve respeitar Retry-After curto via delayFn", delays.isNotEmpty() && delays.first() == 1_000L)
        assertTrue(backend.isModelInCooldown("gemini-3.0-flash"))
        assertTrue(backend.isModelInCooldown("gemini-2.5-flash"))

        // 2) Próxima chamada prioriza modelo fora de cooldown (gemini-2.5-flash-lite) e cacheia como saudável
        failAll = false
        tried.clear()
        val okRes = backend.complete(LlmRequest(system = "Tutor", turns = listOf("user" to "Ciao")), cfg)
        assertTrue(okRes is LlmResult.Ok)
        assertEquals(1, tried.size)
        assertTrue("Deve pular modelos em cooldown", tried.first().contains("gemini-2.5-flash-lite"))
        assertEquals("gemini-2.5-flash-lite", backend.currentHealthyModel())

        // 3) Mesmo após cooldown expirar, o modelo saudável cacheado é usado em primeiro lugar
        nowMs += 120_000L
        assertFalse(backend.isModelInCooldown("gemini-3.0-flash"))
        tried.clear()
        val cachedRes = backend.complete(LlmRequest(system = "Tutor", turns = listOf("user" to "Ciao")), cfg)
        assertTrue(cachedRes is LlmResult.Ok)
        assertTrue(tried.first().contains("gemini-2.5-flash-lite"))
    }

    @Test
    fun pluginRegistry_mapBasedCatalogHasNoSilentFallbackAndSupportsIsolatedPrefs() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val isolatedPrefs = context.getSharedPreferences("isolated_p1_test_${System.nanoTime()}", Context.MODE_PRIVATE)
        val registry = PluginRegistry(context, prefsOverride = isolatedPrefs)

        assertEquals(13, PluginRegistry.catalogById.size) // ADR-0021: 12 + connector_google_docs
        for (id in PluginRegistry.catalogById.keys) {
            assertTrue("Workspace deve estar registrado no mapa para $id", hasRegisteredPluginWorkspace(id))
            assertNotNull(registry.getPluginDescriptor(id))
        }
        assertFalse("ID desconhecido não deve cair em fallback silencioso", hasRegisteredPluginWorkspace("plugin_inexistente_xyz"))

        val storie = PluginRegistry.catalogById[PluginRegistry.PLUGIN_STORIE_STUDIO]!!
        assertEquals(setOf("it"), storie.effectiveSupportedLanguages)
        assertEquals(PluginStatus.STABLE, storie.effectiveStatus)
    }

    @Test
    fun languagePresets_allSevenPresetsAreNonEmptyAndDistinctAcrossLanguages() {
        val codes = listOf("it", "en", "es", "fr", "de", "pt", "ja")
        val presets = codes.map { LanguagePresetRegistry.forCode(it) }

        assertEquals(7, presets.map { it.bcp47Locale }.distinct().size)
        assertEquals(7, presets.map { it.welcomeGreeting }.distinct().size)
        assertEquals(7, presets.map { it.sampleWritingText }.distinct().size)
        assertEquals(7, presets.map { it.tutorLanguageDirective }.distinct().size)
        assertEquals(7, presets.map { it.buildAudioHint(listOf("alpha", "beta")) }.distinct().size)
        assertEquals(7, presets.map { it.buildAudioHint(emptyList()) }.distinct().size)
    }
}
