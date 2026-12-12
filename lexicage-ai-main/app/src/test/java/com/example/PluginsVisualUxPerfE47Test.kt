package com.example

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.down
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.data.LexiCoreBridge
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.plugins.AnkiNotionSyncManager
import com.example.model.FSRSRating
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.model.Tier
import com.example.ui.components.LexiInlineConfirmButton
import com.example.ui.screens.plugins.AnkiNotionConnectorWorkspace
import com.example.ui.screens.plugins.DialoghiContextualWorkspace
import com.example.ui.screens.plugins.FSRSFlashcardsWorkspace
import com.example.ui.screens.plugins.GoogleDocsConnectorWorkspace
import com.example.ui.screens.plugins.GradedStorytellerWorkspace
import com.example.ui.screens.plugins.ImitazioneShadowingWorkspace
import com.example.ui.screens.plugins.ItalianArticleReaderWorkspace
import com.example.ui.screens.plugins.LyricWordSyncWorkspace
import com.example.ui.screens.plugins.ObsidianVaultSyncWorkspace
import com.example.ui.screens.plugins.ShadowingProsodyLabWorkspace
import com.example.ui.screens.plugins.SocraticCageRoleplayWorkspace
import com.example.ui.screens.plugins.StorieFilosofiaWorkspace
import com.example.ui.screens.plugins.VocabolarioExplorerWorkspace
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class PluginsVisualUxPerfE47Test {

    @get:Rule
    val composeRule = createComposeRule()

    private val lightTheme by lazy { ThemeConfig.fromJson(ThemeConfig.CUPERTINO_PURE_LIGHT_JSON) }
    private val darkTheme by lazy { ThemeConfig.fromJson(ThemeConfig.ESPRESSO_DARK_JSON) }

    @Before
    fun setUp() {
        AppErrorReporter.clearAll()
    }

    @After
    fun tearDown() {
        AppErrorReporter.clearAll()
    }

    private fun sampleLemmas(): List<LemmaItem> = listOf(
        LemmaItem(
            id = "tempo_1",
            lemma = "tempo",
            pos = "Sostantivo",
            translation = "tempo",
            textShare = 1.8,
            globalUtility = 90,
            priorityScore = 85.0,
            tier = Tier.ESSENTIAL,
            retentionState = 1,
            variations = emptyList(),
            exampleSentence = "Il tempo passa veloce."
        ),
        LemmaItem(
            id = "casa_2",
            lemma = "casa",
            pos = "Sostantivo",
            translation = "casa",
            textShare = 1.5,
            globalUtility = 84,
            priorityScore = 78.0,
            tier = Tier.ESSENTIAL,
            retentionState = 0,
            variations = emptyList(),
            exampleSentence = "La nostra casa è luminosa."
        )
    )

    @Test
    fun intentPrefetch_triggersOnPressAcrossAudioPlugins() {
        val prefetched = mutableListOf<String>()
        val bridge = LexiCoreBridge(
            lemmas = sampleLemmas(),
            dailySlots = sampleLemmas(),
            currentLanguage = AppLanguage.PT,
            activeTargetLanguage = "it-IT",
            onPrefetchAudio = { prefetched += it }
        )
        var step by mutableIntStateOf(0)

        composeRule.setContent {
            MyApplicationTheme(themeConfig = lightTheme) {
                when (step) {
                    0 -> GradedStorytellerWorkspace(bridge = bridge, currentTheme = lightTheme)
                    1 -> ItalianArticleReaderWorkspace(bridge = bridge, currentTheme = lightTheme)
                    else -> FSRSFlashcardsWorkspace(bridge = bridge, theme = lightTheme)
                }
            }
        }

        composeRule.onNodeWithTag("button_listen_graded_story")
            .assertHeightIsAtLeast(48.dp)
            .performTouchInput { down(center) }
        composeRule.waitForIdle()
        assertTrue("GradedStoryteller deve pré-aquecer áudio no Press", prefetched.isNotEmpty())
        composeRule.onNodeWithTag("button_listen_graded_story").performTouchInput { up() }

        prefetched.clear()
        composeRule.runOnUiThread { step = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("button_listen_italian_article")
            .assertHeightIsAtLeast(48.dp)
            .performTouchInput { down(center) }
        composeRule.waitForIdle()
        assertTrue("ItalianArticleReader deve pré-aquecer áudio no Press", prefetched.isNotEmpty())
        composeRule.onNodeWithTag("button_listen_italian_article").performTouchInput { up() }

        prefetched.clear()
        composeRule.runOnUiThread { step = 2 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("🎧 Escuta (Áudio 1º)").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_fsrs_listening_speak")
            .assertHeightIsAtLeast(48.dp)
            .performTouchInput { down(center) }
        composeRule.waitForIdle()
        assertTrue("FSRS Escuta deve pré-aquecer áudio no Press", prefetched.contains("tempo"))
        composeRule.onNodeWithTag("btn_fsrs_listening_speak").performTouchInput { up() }
    }

    @Test
    fun fsrsFlashcards_optimisticQueueAdvancesAndRollsBackOnError() {
        var settledCallback: (() -> Unit)? = null
        var errorCallback: ((Throwable) -> Unit)? = null
        val reviewedPairs = mutableListOf<Pair<String, FSRSRating>>()

        val bridge = LexiCoreBridge(
            lemmas = sampleLemmas(),
            dailySlots = sampleLemmas(),
            currentLanguage = AppLanguage.PT,
            onReviewLemmaOptimistic = { lemmaId, rating, onSettled, onError ->
                reviewedPairs += lemmaId to rating
                settledCallback = onSettled
                errorCallback = onError
            }
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = lightTheme) {
                FSRSFlashcardsWorkspace(bridge = bridge, theme = lightTheme)
            }
        }
        composeRule.waitForIdle()

        // Estado inicial mostra card "tempo"
        composeRule.onNodeWithText("tempo").assertIsDisplayed()

        // Fluxo Parte B: clicar "Mostrar resposta" antes de avaliar
        composeRule.onNodeWithTag("btn_fsrs_show_answer")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        // Avança otimisticamente no frame 0 para "casa" antes de onSettled
        composeRule.onNodeWithTag("btn_fsrs_good")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("tempo_1" to FSRSRating.GOOD), reviewedPairs)
        composeRule.onNodeWithText("casa").assertIsDisplayed()

        // Simula falha -> rollback restaura "tempo" e reporta ERR-PLUGIN-FSRS-REVIEW
        composeRule.runOnUiThread {
            errorCallback?.invoke(IllegalStateException("Simulated SQLite write failure"))
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("tempo").assertIsDisplayed()
        assertTrue(AppErrorReporter.events.value.any { it.code == "ERR-PLUGIN-FSRS-REVIEW" })

        // Novo ciclo e liquidação limpa
        composeRule.onNodeWithTag("btn_fsrs_show_answer").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_fsrs_easy").performClick()
        composeRule.runOnUiThread { settledCallback?.invoke() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("casa").assertIsDisplayed()
    }

    @Test
    fun storieFilosofia_inlineDeleteConfirm_and_ttsPrefetch_workWith48dpTargets() {
        var deleteConfirmations = 0
        var step by mutableIntStateOf(0)
        val prefetched = mutableListOf<String>()
        val bridge = LexiCoreBridge(
            lemmas = sampleLemmas(),
            dailySlots = sampleLemmas(),
            currentLanguage = AppLanguage.PT,
            activeTargetLanguage = "it-IT",
            onPrefetchAudio = { prefetched += it }
        )

        composeRule.setContent {
            if (step == 0) {
                MyApplicationTheme(themeConfig = lightTheme) {
                    LexiInlineConfirmButton(
                        icon = Icons.Default.DeleteOutline,
                        confirmLabel = "Excluir?",
                        onConfirm = { deleteConfirmations++ },
                        theme = lightTheme,
                        contentDescription = "Excluir texto personalizado",
                        modifier = Modifier.testTag("storie_delete_custom_button")
                    )
                }
            } else {
                MyApplicationTheme(themeConfig = darkTheme) {
                    StorieFilosofiaWorkspace(bridge = bridge, theme = darkTheme)
                }
            }
        }

        // 1º toque apenas abre confirmação inline sem apagar
        composeRule.onNodeWithTag("storie_delete_custom_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        assertEquals(0, deleteConfirmations)
        composeRule.onNodeWithText("Excluir?").assertIsDisplayed()

        // 2º toque confirma exclusão
        composeRule.onNodeWithTag("storie_delete_custom_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, deleteConfirmations)

        // Renderiza StorieFilosofiaWorkspace completo validando prefetch + CTA >= 48dp
        composeRule.runOnUiThread { step = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("storie_complete_study_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("storie_tts_button_1")
            .assertHeightIsAtLeast(48.dp)
            .performTouchInput { down(center) }
        composeRule.waitForIdle()
        assertTrue("Storie TTS deve pré-aquecer parágrafo no Press", prefetched.isNotEmpty())
        composeRule.onNodeWithTag("storie_tts_button_1").performTouchInput { up() }
    }

    @Test
    fun connectors_preserveTags_useMorphCopy_andRejectCleartextHttp() = runTest {
        val bridge = LexiCoreBridge(
            lemmas = sampleLemmas(),
            dailySlots = sampleLemmas(),
            currentLanguage = AppLanguage.PT,
            activeTargetLanguage = "it-IT"
        )
        var step by mutableIntStateOf(0)

        composeRule.setContent {
            when (step) {
                0 -> MyApplicationTheme(themeConfig = lightTheme) {
                    AnkiNotionConnectorWorkspace(bridge = bridge, currentTheme = lightTheme)
                }
                1 -> MyApplicationTheme(themeConfig = darkTheme) {
                    ObsidianVaultSyncWorkspace(bridge = bridge, currentTheme = darkTheme)
                }
                else -> MyApplicationTheme(themeConfig = lightTheme) {
                    GoogleDocsConnectorWorkspace(bridge = bridge, currentTheme = lightTheme)
                }
            }
        }

        composeRule.onNodeWithTag("button_copy_connector_payload").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("button_saf_export_anki").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("anki_copy_morph_btn")
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeRule.runOnUiThread { step = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("button_pick_obsidian_vault").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("button_saf_export_obsidian").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("button_sync_obsidian_vault").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("obsidian_copy_morph_btn")
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeRule.runOnUiThread { step = 2 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gdocs_oauth_connect_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("gdocs_import_button").assertHeightIsAtLeast(48.dp)

        // Valida rejeição de HTTP em texto claro na borda do conector
        val httpRes = AnkiNotionSyncManager.testWebhook(OkHttpClient(), "http://insecure.example.com/hook")
        assertTrue("Webhook HTTP sem TLS deve ser rejeitado", httpRes.isFailure)
    }

    @Test
    fun allRemainingWorkspaces_renderCleanlyInLightAndDarkWithReducedMotion() {
        val bridge = LexiCoreBridge(
            lemmas = sampleLemmas(),
            dailySlots = sampleLemmas(),
            currentLanguage = AppLanguage.PT,
            activeTargetLanguage = "it-IT"
        )
        var step by mutableIntStateOf(0)

        composeRule.setContent {
            when (step) {
                0 -> MyApplicationTheme(themeConfig = lightTheme, reducedMotion = true, hapticsEnabled = false) {
                    DialoghiContextualWorkspace(bridge = bridge, theme = lightTheme)
                }
                1 -> MyApplicationTheme(themeConfig = darkTheme, reducedMotion = true, hapticsEnabled = false) {
                    ImitazioneShadowingWorkspace(bridge = bridge, theme = darkTheme)
                }
                2 -> MyApplicationTheme(themeConfig = lightTheme, reducedMotion = true) {
                    ShadowingProsodyLabWorkspace(bridge = bridge, currentTheme = lightTheme)
                }
                3 -> MyApplicationTheme(themeConfig = darkTheme, reducedMotion = true) {
                    LyricWordSyncWorkspace(bridge = bridge, currentTheme = darkTheme)
                }
                4 -> MyApplicationTheme(themeConfig = lightTheme, reducedMotion = true) {
                    SocraticCageRoleplayWorkspace(bridge = bridge, currentTheme = lightTheme)
                }
                else -> MyApplicationTheme(themeConfig = darkTheme, reducedMotion = true) {
                    VocabolarioExplorerWorkspace(bridge = bridge, theme = darkTheme)
                }
            }
        }

        composeRule.onNodeWithTag("dialoghi_contextual_workspace").assertIsDisplayed()

        composeRule.runOnUiThread { step = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_imitazione_play_native").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("btn_imitazione_record_voice").assertHeightIsAtLeast(48.dp)

        composeRule.runOnUiThread { step = 2 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("button_shadowing_record").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("button_shadowing_next_drill").assertHeightIsAtLeast(48.dp)

        composeRule.runOnUiThread { step = 3 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("button_import_lyric_track").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("button_lyric_play_pause").assertHeightIsAtLeast(48.dp)

        composeRule.runOnUiThread { step = 4 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("button_socratic_send").assertHeightIsAtLeast(48.dp)

        composeRule.runOnUiThread { step = 5 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vocabolario_explorer_workspace").assertIsDisplayed()
        composeRule.onNodeWithTag("filter_favoritos").performScrollTo().assertHeightIsAtLeast(48.dp)
    }
}
