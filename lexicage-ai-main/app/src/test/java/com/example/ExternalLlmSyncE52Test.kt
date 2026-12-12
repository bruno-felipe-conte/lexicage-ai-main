package com.example

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.llm.LLMConfig
import com.example.data.local.Documento
import com.example.data.local.Lema
import com.example.data.local.LexiCageDatabase
import com.example.data.local.RegraErroRecorrenteDto
import com.example.data.sync.ExternalLlmPromptBuilder
import com.example.data.sync.ExternalLlmSyncParser
import com.example.data.sync.ExternalPromptOptions
import com.example.model.FSRSRating
import com.example.model.RetentionLevel
import com.example.model.ThemeConfig
import com.example.ui.AjustesScreen
import com.example.ui.BaseViewModel
import com.example.ui.ajustes.SettingsCategory
import com.example.ui.components.AddContentSheetDialog
import com.example.ui.components.ExternalLlmSyncDialog
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ExternalLlmSyncE52Test {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun rf133_promptBuilder_injectsContextOptions_andRedactsSecrets() {
        val fullPrompt = ExternalLlmPromptBuilder.buildPrompt(
            targetLanguageCode = "it",
            targetLanguageName = "Italiano",
            customDirective = "Praticar com chave secreta AIzaSyFakeSecret1234567890",
            uiLanguage = AppLanguage.PT,
            options = ExternalPromptOptions(
                includeDailySlots = true,
                includeDifficultWords = true,
                includeGrammarErrors = true,
                topicHint = "Pedir café em Roma"
            ),
            dailyWords = listOf("andare", "prendere", "andare"),
            difficultWords = listOf("magari", "sk-1234567890abcdef1234"),
            recurringErrors = listOf(
                RegraErroRecorrenteDto(
                    regra = "AUSILIARE",
                    contagem = 3,
                    ultimoTrecho = "ho andato",
                    ultimaCorrecao = "sono andato",
                    ultimaExplicacao = "andare usa essere"
                )
            )
        )

        assertTrue(fullPrompt.contains("Italiano (it-IT)"))
        assertTrue(fullPrompt.contains("/exportar"))
        assertTrue(fullPrompt.contains("lexicage_sync_v1"))
        assertTrue(fullPrompt.contains("Pedir café em Roma"))
        assertTrue(fullPrompt.contains("andare, prendere"))
        assertTrue(fullPrompt.contains("magari"))
        assertTrue(fullPrompt.contains("AUSILIARE (andare usa essere)"))
        assertFalse("Chave Gemini deve ser redigida", fullPrompt.contains("AIzaSyFakeSecret1234567890"))
        assertFalse("Chave OpenAI deve ser redigida", fullPrompt.contains("sk-1234567890abcdef1234"))

        val minimalPrompt = ExternalLlmPromptBuilder.buildPrompt(
            targetLanguageCode = "en",
            targetLanguageName = "Inglês",
            options = ExternalPromptOptions(
                includeDailySlots = false,
                includeDifficultWords = false,
                includeGrammarErrors = false,
                topicHint = ""
            ),
            dailyWords = listOf("should_not_appear"),
            difficultWords = listOf("diff_not_appear"),
            recurringErrors = listOf(
                RegraErroRecorrenteDto("TENSE", 2, "a", "b", "c")
            )
        )
        assertFalse(minimalPrompt.contains("should_not_appear"))
        assertFalse(minimalPrompt.contains("diff_not_appear"))
        assertFalse(minimalPrompt.contains("TENSE"))
    }

    @Test
    fun rf134_parser_handlesMarkdownFences_trailingCommas_andRejectsInvalidOrOversized() {
        val messyLlmReply = """
            Claro! Aqui está o resumo da nossa conversa para o seu aplicativo:
            ```json
            {
              "schema": "lexicage_sync_v1",
              "session_id": "2026-12-01-cinema",
              "language": "IT",
              "title": "Cinema <b>Italiano</b>",
              "summary": "Praticamos passato prossimo com ótimo ritmo.",
              "session_date": "2026-12-01",
              "words": [
                {
                  "lemma": "scena",
                  "pos": "Sostantivo",
                  "translation": "cena",
                  "example": "Questa scena è bella.",
                  "rating": "good",
                  "used_correctly": true,
                },
                {
                  "lemma": "SCENA",
                  "translation": "duplicada",
                },
              ],
              "grammar_errors": [
                {
                  "rule": "ausiliare",
                  "snippet": "ho andato",
                  "correction": "sono andato",
                  "explanation": "Andare usa essere.",
                },
              ],
            }
            ```
            Bons estudos!
        """.trimIndent()

        val parsed = ExternalLlmSyncParser.parse(messyLlmReply).getOrThrow()
        assertEquals("lexicage_sync_v1", parsed.schema)
        assertEquals("it-IT", parsed.language)
        assertEquals("Cinema Italiano", parsed.title)
        assertEquals(1, parsed.words.size)
        assertEquals("scena", parsed.words.first().lemma)
        assertEquals(FSRSRating.GOOD, parsed.words.first().rating)
        assertEquals(true, parsed.words.first().usedCorrectly)
        assertEquals(1, parsed.grammarErrors.size)
        assertEquals("AUSILIARE", parsed.grammarErrors.first().rule)

        val missingLangWithoutDefault = """{"schema": "lexicage_sync_v1", "words": [{"lemma": "casa"}]}"""
        assertTrue(ExternalLlmSyncParser.parse(missingLangWithoutDefault).isFailure)

        val wrongSchema = """{"schema": "lexicage_sync_v99", "words": [{"lemma": "casa"}]}"""
        assertTrue(ExternalLlmSyncParser.parse(wrongSchema).isFailure)

        val emptyRes = ExternalLlmSyncParser.parse("   ")
        assertTrue(emptyRes.isFailure)

        val oversized = "{" + "\"summary\":\"" + "a".repeat(ExternalLlmSyncParser.MAX_PAYLOAD_BYTES + 100) + "\"}"
        assertTrue(ExternalLlmSyncParser.parse(oversized).isFailure)
    }

    @Test
    fun rf135_commitSync_conservativeMerge_protectsMastered_recordsUsageErrorsAndTetris_andPreventsDuplicates() =
        runBlocking {
            val vm = BaseViewModel(app)
            val db = LexiCageDatabase.getInstance(app)
            vm.repository.wipeAllDataSafely()
            vm.externalLlmSyncManager.clearImportedHistory()

            val docId = "doc_seed_e52"
            db.documentoDao().insertDocumento(
                Documento(
                    id = docId,
                    nome = "Seed E52",
                    totalPalavras = 2,
                    idiomaDetectado = "it-IT"
                )
            )
            // Palavra já dominada com tradução curada: NÃO pode ser rebaixada nem ter tradução sobrescrita
            db.lemaDao().insertLema(
                Lema(
                    id = "lem_mastered_e52",
                    documentoId = docId,
                    lema = "andare",
                    classeGramatical = "Verbo",
                    traducao = "ir (curada)",
                    textShare = 1.0,
                    globalUtility = 95,
                    priorityScore = 95.0,
                    tier = "ESSENTIAL",
                    retentionState = RetentionLevel.MASTERED.code,
                    fraseExemplo = "Vado a casa.",
                    fraseLacuna = "[...] a casa.",
                    language = "it-IT",
                    stability = 45.0,
                    repetitions = 5
                )
            )
            // Palavra existente com tradução vazia: deve preencher tradução vazia
            db.lemaDao().insertLema(
                Lema(
                    id = "lem_empty_trans_e52",
                    documentoId = docId,
                    lema = "magari",
                    classeGramatical = "Avverbio",
                    traducao = "",
                    textShare = 0.5,
                    globalUtility = 60,
                    priorityScore = 60.0,
                    tier = "ESSENTIAL",
                    retentionState = RetentionLevel.LEARNING.code,
                    fraseExemplo = "",
                    fraseLacuna = "",
                    language = "it-IT"
                )
            )

            val json = """
                {
                  "schema": "lexicage_sync_v1",
                  "session_id": "sess-e52-merge-01",
                  "language": "it",
                  "title": "Viagem a Nápoles",
                  "summary": "Treinou verbos de movimento e expressões.",
                  "session_date": "2026-12-01",
                  "words": [
                    {
                      "lemma": "andare",
                      "pos": "Verbo",
                      "translation": "sobrescrita_indevida",
                      "rating": "again",
                      "used_correctly": true
                    },
                    {
                      "lemma": "magari",
                      "pos": "Avverbio",
                      "translation": "tomara / quem dera",
                      "rating": "good",
                      "used_correctly": true
                    },
                    {
                      "lemma": "traghetto",
                      "pos": "Sostantivo",
                      "translation": "balsa",
                      "example": "Prendiamo il traghetto per Capri.",
                      "rating": "good",
                      "used_correctly": true
                    }
                  ],
                  "grammar_errors": [
                    {
                      "rule": "PREPOSIZIONE",
                      "snippet": "vado in Napoli",
                      "correction": "vado a Napoli",
                      "explanation": "Cidades usam a preposição 'a'."
                    }
                  ]
                }
            """.trimIndent()

            val preview = vm.previewExternalLlmJsonSuspend(json).getOrThrow()
            assertFalse(preview.isDuplicateSession)
            assertEquals(3, preview.wordPreviews.size)
            assertTrue(preview.wordPreviews[0].isMasteredProtected)
            assertTrue(preview.wordPreviews[1].willFillEmptyTranslation)
            assertFalse(preview.wordPreviews[2].existsInDb)

            val result = vm.commitExternalLlmSyncSuspend(
                preview = preview,
                selectedWordIndices = setOf(0, 1, 2),
                selectedErrorIndices = setOf(0),
                saveConversation = true
            ).getOrThrow()

            assertFalse(result.skippedAsDuplicate)
            assertEquals(1, result.newWordsInserted)
            assertEquals(2, result.existingWordsUpdated)
            assertEquals(3, result.fsrsReviewsApplied)
            assertEquals(3, result.usagesRecorded)
            assertEquals(1, result.grammarErrorsRecorded)
            assertEquals(3, result.practicedWordsCount)
            assertNotNull(result.conversationId)

            val masteredAfter = db.lemaDao().getLemaByLanguageAndWord("it-IT", "andare")!!
            assertEquals(RetentionLevel.MASTERED.code, masteredAfter.retentionState)
            assertEquals("ir (curada)", masteredAfter.traducao)
            assertEquals(1, masteredAfter.practiceUses)

            val filledAfter = db.lemaDao().getLemaByLanguageAndWord("it-IT", "magari")!!
            assertEquals("tomara / quem dera", filledAfter.traducao)
            assertEquals(1, filledAfter.practiceUses)

            val newAfter = db.lemaDao().getLemaByLanguageAndWord("it-IT", "traghetto")!!
            assertEquals("balsa", newAfter.traducao)
            assertEquals(1, newAfter.practiceUses)

            val conv = db.conversaDao().getConversaById(result.conversationId!!)
            assertNotNull(conv)
            assertEquals("EXTERNAL_SYNC", conv!!.mode)

            val errors = db.erroGramaticaDao().getUltimosErrosForConversa(result.conversationId!!, 10)
            assertEquals(1, errors.size)
            assertEquals("PREPOSIZIONE", errors.first().regra)

            val usoAndare = db.usoPalavraDao().getProgressoLemma("andare")
            assertNotNull(usoAndare)
            assertTrue(usoAndare!!.totalUsos >= 1)

            // Reimportar o mesmo JSON deve sinalizar duplicata e bloquear por padrão
            val secondPreview = vm.previewExternalLlmJsonSuspend(json).getOrThrow()
            assertTrue(secondPreview.isDuplicateSession)
            val secondCommit = vm.commitExternalLlmSyncSuspend(
                preview = secondPreview,
                selectedWordIndices = setOf(0, 1, 2),
                selectedErrorIndices = setOf(0),
                saveConversation = true,
                allowDuplicateOverride = false
            ).getOrThrow()
            assertTrue(secondCommit.skippedAsDuplicate)
        }

    @Test
    fun rf136_addContentEntryPoint_rendersExternalLlmOption_with48dpTarget() {
        var addContentTriggered = false

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                AddContentSheetDialog(
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onDismiss = {},
                    onUploadDocumentClick = {},
                    onPasteTextClick = {},
                    onExternalLlmSyncClick = { addContentTriggered = true }
                )
            }
        }
        composeRule.onNodeWithTag("add_content_external_llm_btn").assertIsDisplayed()
        val addBtnHeight = composeRule.onNodeWithTag("add_content_external_llm_btn")
            .getUnclippedBoundsInRoot().height
        assertTrue(addBtnHeight >= 48.dp)
        composeRule.onNodeWithTag("add_content_external_llm_btn").performClick()
        assertTrue(addContentTriggered)
    }

    @Test
    fun rf136_uiEntryPoints_andDryRunDialog_checkboxDeselection_andTouchTargets() {
        var dataSettingsTriggered = false
        val vm = BaseViewModel(app)
        runBlocking {
            vm.repository.wipeAllDataSafely()
        }
        vm.externalLlmSyncManager.clearImportedHistory()

        composeRule.setContent {
            var showSyncDialog by remember { mutableStateOf(false) }
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                AjustesScreen(
                    currentTheme = ThemeConfig.Default,
                    useLocalServer = false,
                    llmConfig = LLMConfig(),
                    availableGeminiModels = emptyList(),
                    isFetchingModels = false,
                    consolidatedCount = 2,
                    masteredCount = 1,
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
                    onOpenExternalLlmSync = {
                        dataSettingsTriggered = true
                        showSyncDialog = true
                    },
                    initialCategory = SettingsCategory.AI_TUTOR
                )
                if (showSyncDialog) {
                    ExternalLlmSyncDialog(
                        theme = ThemeConfig.Default,
                        activeLanguageLabel = "Italiano (IT)",
                        onBuildPrompt = { options -> vm.buildExternalLlmPrompt(options) },
                        onAnalyzeJson = { raw, cb -> vm.previewExternalLlmJson(raw, cb) },
                        onCommitSync = { preview, words, errors, saveConv, allowDup, cb ->
                            vm.commitExternalLlmSync(preview, words, errors, saveConv, allowDup, cb)
                        },
                        onDismiss = { showSyncDialog = false }
                    )
                }
            }
        }

        val syncBtnNode = composeRule.onNodeWithTag("ai_external_llm_sync_btn").performScrollTo()
        val dataBtnHeight = syncBtnNode.getUnclippedBoundsInRoot().height
        assertTrue(dataBtnHeight >= 48.dp)
        syncBtnNode.performClick()
        composeRule.waitForIdle()
        assertTrue(dataSettingsTriggered)

        composeRule.onNodeWithTag("external_llm_sync_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("external_prompt_copy_btn").performScrollTo().assertIsDisplayed()
        assertTrue(composeRule.onNodeWithTag("external_prompt_copy_btn").getUnclippedBoundsInRoot().height >= 48.dp)

        // Trocar para aba Importar JSON
        composeRule.onNodeWithTag("external_sync_tab_import").performClick()
        val sampleJson = """
            {
              "schema": "lexicage_sync_v1",
              "session_id": "ui-dryrun-01",
              "language": "it",
              "title": "UI Test",
              "summary": "Sessão de teste de interface.",
              "words": [
                {"lemma": "finestra", "translation": "janela", "rating": "good", "used_correctly": true},
                {"lemma": "scartare", "translation": "descartar", "rating": "good", "used_correctly": true}
              ],
              "grammar_errors": []
            }
        """.trimIndent()
        composeRule.onNodeWithTag("external_sync_json_input").performTextInput(sampleJson)
        composeRule.onNodeWithTag("external_sync_analyze_btn").performScrollTo().performClick()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("external_sync_preview_card").fetchSemanticsNodes().isNotEmpty()
        }

        // Desmarcar a segunda palavra ("scartare") antes de oficializar
        composeRule.onNodeWithTag("external_sync_word_cb_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("external_sync_commit_btn").performScrollTo().performClick()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("external_sync_success_banner").fetchSemanticsNodes().isNotEmpty()
        }

        runBlocking {
            val db = LexiCageDatabase.getInstance(app)
            assertNotNull(db.lemaDao().getLemaByLanguageAndWord("it-IT", "finestra"))
            assertEquals(null, db.lemaDao().getLemaByLanguageAndWord("it-IT", "scartare"))
        }
    }
}
