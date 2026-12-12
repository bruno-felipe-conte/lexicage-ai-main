package com.example

import android.content.Context
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.LexiCoreBridge
import com.example.data.PluginRegistry
import com.example.data.plugins.AnkiNotionSyncManager
import com.example.data.plugins.AnkiSrsFilter
import com.example.data.plugins.SyncHistoryRecord
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.model.Tier
import com.example.model.VariationItem
import com.example.ui.screens.plugins.AnkiNotionConnectorWorkspace
import com.example.ui.theme.MyApplicationTheme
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AnkiNotionConnectorE26Test {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleLemmas(): List<LemmaItem> {
        val l1 = LemmaItem(
            id = "lem_0",
            lemma = "viaggio\tcomposto",
            pos = "NOUN",
            translation = "viagem\nlonga",
            textShare = 1.0,
            globalUtility = 5000,
            priorityScore = 90.0,
            tier = Tier.ESSENTIAL,
            retentionState = 0,
            variations = listOf(VariationItem("viaggio", 1)),
            exampleSentence = "Nel mezzo del cammin."
        )
        val l2 = LemmaItem(
            id = "lem_1",
            lemma = "selva",
            pos = "NOUN",
            translation = "floresta",
            textShare = 1.0,
            globalUtility = 4000,
            priorityScore = 80.0,
            tier = Tier.ESSENTIAL,
            retentionState = 2,
            variations = listOf(VariationItem("selva", 2)),
            exampleSentence = "Selva oscura."
        )
        val l3 = LemmaItem(
            id = "lem_2",
            lemma = "stella",
            pos = "NOUN",
            translation = "estrela",
            textShare = 1.0,
            globalUtility = 3000,
            priorityScore = 70.0,
            tier = Tier.NICHE,
            retentionState = 3,
            variations = listOf(VariationItem("stelle", 4)),
            exampleSentence = "L'amor che move il sole e l'altre stelle."
        )
        return listOf(l1, l2, l3)
    }

    @Test
    fun filterLemmas_correctlySeparatesSrsStages() {
        val all = sampleLemmas()
        assertEquals(3, AnkiNotionSyncManager.filterLemmas(all, AnkiSrsFilter.ALL).size)

        val due = AnkiNotionSyncManager.filterLemmas(all, AnkiSrsFilter.DUE_REVIEW)
        assertEquals(1, due.size)
        assertEquals("selva", due.first().lemma)

        val mastered = AnkiNotionSyncManager.filterLemmas(all, AnkiSrsFilter.MASTERED)
        assertEquals(1, mastered.size)
        assertEquals("stella", mastered.first().lemma)
    }

    @Test
    fun buildAnkiTsv_sanitizesTabsAndNewlinesAndGeneratesStandardHeaders() {
        val all = sampleLemmas()
        val tsv = AnkiNotionSyncManager.buildAnkiTsv(all)

        assertTrue("Deve conter cabeçalho de tabulação", tsv.contains("#separator:tab"))
        assertTrue("Deve conter cabeçalho HTML", tsv.contains("#html:true"))
        assertTrue("Deve conter cabeçalho de tags na coluna 4", tsv.contains("#tags column:4"))

        // O lema original tinha "\t" que foi sanitizado para espaço
        assertFalse("Não deve conter tabulação solta dentro do campo do lema", tsv.contains("viaggio\tcomposto\t"))
        assertTrue("Lema sanitizado deve existir", tsv.contains("viaggio composto"))
        assertTrue("Quebra de linha deve virar <br>", tsv.contains("viagem<br>longa"))
    }

    @Test
    fun testWebhook_blocksCleartextHttpAndAllowsHttps() {
        val client = OkHttpClient()
        val httpRes = AnkiNotionSyncManager.testWebhook(client, "http://insecure.example.com/webhook")
        assertTrue("HTTP em texto claro deve ser rejeitado", httpRes.isFailure)

        // Mock OkHttp client para teste de HTTPS seguro
        val mockClient = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("{\"status\":\"ok\"}".toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val httpsRes = AnkiNotionSyncManager.testWebhook(mockClient, "https://secure.example.com/webhook")
        assertTrue("HTTPS deve ser aceito", httpsRes.isSuccess)
        assertEquals(200, httpsRes.getOrNull())
    }

    @Test
    fun sendWebhookWithRetry_retriesOnServerErrorAndSucceeds() = runBlocking {
        val attempts = AtomicInteger(0)
        val mockClient = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val callCount = attempts.incrementAndGet()
                if (callCount == 1) {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(502)
                        .message("Bad Gateway")
                        .body("{}".toResponseBody("application/json".toMediaType()))
                        .build()
                } else {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body("{\"ok\":true}".toResponseBody("application/json".toMediaType()))
                        .build()
                }
            })
            .build()

        val res = AnkiNotionSyncManager.sendWebhookWithRetry(
            client = mockClient,
            url = "https://mock.webhook.test/api",
            jsonPayload = "{\"test\":true}",
            maxRetries = 2
        )

        assertTrue(res.isSuccess)
        assertEquals(200, res.getOrNull())
        assertEquals(2, attempts.get())
    }

    @Test
    fun syncHistory_persistsAndLoadsAccurately() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val record = SyncHistoryRecord(
            timestampMillis = 1732560000000L,
            count = 42,
            httpStatus = 200,
            message = "Enviado com sucesso"
        )
        AnkiNotionSyncManager.saveLastSyncHistory(context, record)

        val loaded = AnkiNotionSyncManager.loadLastSyncHistory(context)
        assertNotNull(loaded)
        assertEquals(42, loaded!!.count)
        assertEquals(200, loaded.httpStatus)
        assertEquals(1732560000000L, loaded.timestampMillis)
    }

    @Test
    fun pluginDescriptor_graduatesAnkiNotionConnectorFromExperimental() {
        val descriptor = PluginRegistry.DEFAULT_CATALOG.firstOrNull { it.id == PluginRegistry.PLUGIN_ANKI_NOTION }

        assertNotNull("Plugin Anki & Notion deve estar cadastrado", descriptor)
        assertEquals("3.0.0", descriptor!!.version)
        assertFalse("Anki & Notion deve estar graduado (isExperimental = false)", descriptor.isExperimental)
    }

    @Test
    fun workspaceUI_rendersTabsFiltersAndExportButtonsWithWcagTargets() {
        val bridge = LexiCoreBridge(
            lemmas = sampleLemmas(),
            dailySlots = emptyList(),
            currentLanguage = AppLanguage.PT,
            notionWebhookUrl = "https://hook.eu1.make.com/123456"
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                AnkiNotionConnectorWorkspace(
                    bridge = bridge,
                    currentTheme = ThemeConfig.Default
                )
            }
        }

        // Verifica abas
        composeRule.onNodeWithTag("connector_tab_anki").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("connector_tab_notion").assertIsDisplayed().assertHeightIsAtLeast(48.dp)

        // Verifica filtros SRS na aba Anki
        composeRule.onNodeWithTag("filter_anki_all").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("filter_anki_due_review").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("filter_anki_mastered").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()

        // Botões de ação
        composeRule.onNodeWithTag("button_saf_export_anki").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("button_copy_connector_payload").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    }
}
