package com.example

import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.data.local.Conversa
import com.example.ui.AppDestination
import com.example.ui.components.DrawerRecencyBucket
import com.example.ui.components.LexiModelPreset
import com.example.ui.components.ModelPresetAction
import com.example.ui.components.detectActiveModelPreset
import com.example.ui.components.drawerRecencyBucketOf
import com.example.ui.components.groupConversasByRecency
import com.example.ui.components.resolveModelPresetAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * P13: agrupamento do histórico do drawer por data, presets do chip "Modelo ▾" e o mapeamento
 * dos destinos (3 no dock) para as abas legadas.
 */
class P13NavigationAndModelPresetsTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun utcMs(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        Calendar.getInstance(utc).apply {
            clear()
            set(year, month - 1, day, hour, 0, 0)
        }.timeInMillis

    private fun conversa(id: String, updatedAt: Long) = Conversa(
        id = id,
        titulo = "Chat $id",
        criadaEm = updatedAt,
        atualizadaEm = updatedAt,
        targetLanguage = "it"
    )

    @Test
    fun drawerRecencyBucket_classifiesTodayYesterdayLast7AndOlder() {
        val now = utcMs(2026, 3, 15, hour = 10)
        assertEquals(DrawerRecencyBucket.TODAY, drawerRecencyBucketOf(utcMs(2026, 3, 15, hour = 0), now, utc))
        assertEquals(DrawerRecencyBucket.YESTERDAY, drawerRecencyBucketOf(utcMs(2026, 3, 14, hour = 23), now, utc))
        assertEquals(DrawerRecencyBucket.LAST_7_DAYS, drawerRecencyBucketOf(utcMs(2026, 3, 9), now, utc))
        assertEquals(DrawerRecencyBucket.OLDER, drawerRecencyBucketOf(utcMs(2026, 2, 1), now, utc))
    }

    @Test
    fun groupConversasByRecency_keepsBucketOrderAndSkipsEmptyBuckets() {
        val now = utcMs(2026, 3, 15, hour = 10)
        val groups = groupConversasByRecency(
            listOf(
                conversa("old", utcMs(2026, 1, 2)),
                conversa("today", utcMs(2026, 3, 15, hour = 8)),
                conversa("yesterday", utcMs(2026, 3, 14))
            ),
            nowMs = now,
            timeZone = utc
        )
        assertEquals(
            listOf(DrawerRecencyBucket.TODAY, DrawerRecencyBucket.YESTERDAY, DrawerRecencyBucket.OLDER),
            groups.map { it.first }
        )
        assertEquals(listOf("today"), groups[0].second.map { it.id })
        assertEquals(listOf("old"), groups[2].second.map { it.id })
    }

    @Test
    fun geminiPresets_neverSwitchProvider_andQualityUsesProOnlyWhenListed() {
        val config = LLMConfig(provider = LLMProvider.GEMINI)
        assertEquals(
            ModelPresetAction.SelectGeminiModel("gemini-2.5-flash-lite"),
            resolveModelPresetAction(LexiModelPreset.FAST, config)
        )
        assertEquals(
            ModelPresetAction.SelectGeminiModel("gemini-2.5-flash"),
            resolveModelPresetAction(LexiModelPreset.BALANCED, config)
        )
        assertEquals(
            ModelPresetAction.SelectGeminiModel("gemini-2.5-flash"),
            resolveModelPresetAction(LexiModelPreset.QUALITY, config, availableGeminiModels = listOf("gemini-2.5-flash"))
        )
        assertEquals(
            ModelPresetAction.SelectGeminiModel("gemini-2.5-pro"),
            resolveModelPresetAction(LexiModelPreset.QUALITY, config, availableGeminiModels = listOf("models/gemini-2.5-pro"))
        )
        assertEquals(
            LexiModelPreset.BALANCED,
            detectActiveModelPreset(config.copy(geminiSelectedModel = "gemini-2.5-flash"))
        )
    }

    @Test
    fun customAndLocalPresets_onlyApplyAutomaticallyForGroq() {
        val groq = LLMConfig(
            provider = LLMProvider.CUSTOM_API,
            customBaseUrl = "https://api.groq.com/openai/v1"
        )
        val fast = resolveModelPresetAction(LexiModelPreset.FAST, groq) as ModelPresetAction.SetCustomModels
        assertEquals("llama-3.1-8b-instant", fast.primaryModel)
        // Fallback do mesmo provedor (isolamento de provedor preservado).
        assertEquals(listOf("llama-3.3-70b-versatile"), fast.fallbackModels)

        val otherCustom = groq.copy(customBaseUrl = "https://example.invalid/v1")
        assertNull(resolveModelPresetAction(LexiModelPreset.FAST, otherCustom))
        assertNull(resolveModelPresetAction(LexiModelPreset.QUALITY, LLMConfig(provider = LLMProvider.NATIVE)))
        assertNull(resolveModelPresetAction(LexiModelPreset.BALANCED, LLMConfig(provider = LLMProvider.OLLAMA)))
    }

    @Test
    fun appDestinations_mapLegacyTabsToThreeDockDestinations() {
        assertEquals(AppDestination.BIBLIOTECA, AppDestination.fromTabIndex(AppDestination.TAB_LEXICO))
        assertEquals(AppDestination.BIBLIOTECA, AppDestination.fromTabIndex(AppDestination.TAB_ESCRITA))
        assertEquals(AppDestination.CONVERSA, AppDestination.fromTabIndex(AppDestination.TAB_CONVERSA))
        assertEquals(AppDestination.VOCE, AppDestination.fromTabIndex(AppDestination.TAB_AJUSTES))
        assertEquals(AppDestination.VOCE, AppDestination.fromTabIndex(AppDestination.TAB_PLUGINS))
        assertEquals(3, AppDestination.values().size)
    }
}
