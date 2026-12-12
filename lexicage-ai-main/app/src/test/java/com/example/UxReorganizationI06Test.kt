package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.ParetoAnalysisResult
import com.example.data.RetentionStats
import com.example.data.VocabularyRepository
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.data.local.Conversa
import com.example.data.local.Documento
import com.example.model.ChatMessage
import com.example.model.GeminiConnectionState
import com.example.model.LemmaItem
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.model.Tier
import com.example.ui.AjustesScreen
import com.example.ui.BaseViewModel
import com.example.ui.ConversaScreen
import com.example.ui.GlobalUiState
import com.example.ui.components.AddContentSheetDialog
import com.example.ui.components.ImportTextDialog
import com.example.ui.screens.DrawingCanvas
import com.example.ui.screens.VocabularyProgressDashboard
import com.example.ui.theme.MyApplicationTheme
import org.junit.After
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

private fun ComposeContentTestRule.assertMin48dp(node: SemanticsNodeInteraction, label: String) {
    val h = node.getUnclippedBoundsInRoot().height
    assertTrue("WCAG 2.2 AA touch target '$label' was $h (< 48.dp)", h >= 47.9.dp)
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class UxReorganizationI06Test {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("lexicage_storage", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("lexicage_chats_storage", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("lexicage_llm_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("lexicage_ui_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        // SharedPreferences cleaned in setUp()
    }

    @Test
    fun baseViewModel_startsOnConversaTab1_andDoesNotFireGeminiApiOnKeystroke() {
        assertEquals(1, GlobalUiState().activeTab)
        val vm = BaseViewModel(context as Application)
        try {
            assertEquals(1, vm.activeTab.value)

            // Digitar uma chave longa não dispara fetchAvailableGeminiModels automaticamente
            vm.updateGeminiApiKey("AIzaSyFakeKeyTypedInField1234567890")
            assertEquals("AIzaSyFakeKeyTypedInField1234567890", vm.llmConfig.value.geminiApiKey)
            assertEquals(false, vm.isFetchingModels.value)
            assertEquals(false, vm.geminiConnectionState.value.isTesting)

            // Testar chave vazia emite erro legível sem chamada de rede
            vm.connectAndTestGeminiKey("   ")
            assertTrue(vm.geminiConnectionState.value.isError)
            assertTrue(!vm.geminiConnectionState.value.statusMessage.isNullOrBlank())
        } finally {
            vm.clearForTest()
        }
    }

    @Test
    fun vocabularyRepository_getDailyTargetSlots_respectsConfiguredDailyWordGoal() {
        val repo = VocabularyRepository(context)
        val lemmas = (1..12).map { i ->
            LemmaItem(
                id = "lem_$i",
                lemma = "parola$i",
                pos = "Sostantivo",
                translation = "palavra$i",
                textShare = 1.0,
                globalUtility = 90 - i,
                priorityScore = (100 - i).toDouble(),
                tier = Tier.ESSENTIAL,
                retentionState = if (i <= 3) 1 else 0,
                dueAt = if (i <= 3) System.currentTimeMillis() - 60_000L else System.currentTimeMillis() + 86_400_000L,
                variations = emptyList(),
                exampleSentence = "Questa è una frase di esempio."
            )
        }
        assertEquals(3, repo.getDailyTargetSlots(lemmas, totalGoal = 3).size)
        assertEquals(5, repo.getDailyTargetSlots(lemmas, totalGoal = 5).size)
        assertEquals(10, repo.getDailyTargetSlots(lemmas, totalGoal = 10).size)

        // Valida ingestDocumentSuspend com arquivo vazio/curto retornando falha legível
        val emptyRes = kotlinx.coroutines.runBlocking {
            repo.ingestDocumentSuspend("vazio.txt", ByteArrayInputStream(ByteArray(0)))
        }
        assertTrue(emptyRes.isFailure)
    }

    @Test
    fun addContentSheet_and_importTextDialog_areDualAndLanguageAgnostic() {
        var uploadClicked = false
        var pasteClicked = false
        var showSheet by mutableStateOf(true)
        var showPaste by mutableStateOf(false)

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                if (showSheet) {
                    AddContentSheetDialog(
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        onDismiss = { showSheet = false },
                        onUploadDocumentClick = { uploadClicked = true },
                        onPasteTextClick = { pasteClicked = true }
                    )
                }
                if (showPaste) {
                    ImportTextDialog(
                        theme = ThemeConfig.Default,
                        onDismiss = { showPaste = false },
                        onExtractText = { _, _ -> }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("add_content_sheet").assertIsDisplayed()
        composeRule.assertMin48dp(
            composeRule.onNodeWithTag("add_content_upload_file_btn"),
            "add_content_upload_file_btn"
        )
        composeRule.assertMin48dp(
            composeRule.onNodeWithTag("add_content_paste_text_btn"),
            "add_content_paste_text_btn"
        )
        composeRule.onNodeWithTag("add_content_paste_text_btn").performClick()
        composeRule.waitForIdle()
        assertTrue(pasteClicked)
        assertEquals(false, uploadClicked)

        // Exibe ImportTextDialog e verifica rótulos verdadeiros e agnósticos de idioma
        composeRule.runOnUiThread {
            showSheet = false
            showPaste = true
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("Conteúdo em Italiano:", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Extrair Vocabulário com IA", substring = true).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("Processar Texto").assertIsDisplayed()
        composeRule.assertMin48dp(
            composeRule.onNodeWithTag("import_text_submit_btn"),
            "import_text_submit_btn"
        )
        composeRule.runOnUiThread { showPaste = false }
        composeRule.waitForIdle()
    }

    @Test
    fun conversaScreen_sessionsLanguageOverrideLegacyBannerAndOnDemandAnalysis() {
        val legacyDoc = Documento(
            id = "doc_legacy",
            nome = "Le Monde Article.txt",
            totalPalavras = 220,
            textoOriginal = null,
            idiomaDetectado = "fr",
            idiomaConfianca = 0.92f,
            resumoEstrutural = "Resumo estrutural do artigo em francês",
            totalChunks = 0
        )
        val sessions = listOf(
            Conversa(id = "c1", titulo = "Le Monde Article.txt", primaryDocumentId = "doc_legacy", targetLanguage = "fr"),
            Conversa(id = "c2", titulo = "Conversa livre", primaryDocumentId = null, targetLanguage = "es")
        )
        val aiMsgSkipped = ChatMessage(
            id = "a_skip",
            sender = MessageSender.AI,
            text = "Bonjour ! Que pensez-vous de cet article ?",
            analysisStatus = "SKIPPED"
        )
        var selectedSessionId: String? = null
        var createdFreeChat = false
        var overriddenLang: String? = null
        var analyzedId: String? = null

        composeRule.setContent {
            val drawerState = androidx.compose.material3.rememberDrawerState(
                initialValue = androidx.compose.material3.DrawerValue.Closed
            )
            val drawerScope = androidx.compose.runtime.rememberCoroutineScope()
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                androidx.compose.material3.ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        androidx.compose.material3.ModalDrawerSheet {
                            com.example.ui.components.LexiNavigationDrawerContent(
                                theme = ThemeConfig.Default,
                                currentLanguage = AppLanguage.PT,
                                activeTab = 1,
                                conversas = sessions,
                                activeConversaId = "c1",
                                searchQuery = "",
                                searchResultIds = null,
                                isPermanentMode = false,
                                onSearchQueryChange = {},
                                onClearSearch = {},
                                onCollapseDrawer = {},
                                onNewFreeConversa = {
                                    createdFreeChat = true
                                    drawerScope.launch { drawerState.close() }
                                },
                                onSelectTab = {},
                                onSelectConversa = {
                                    selectedSessionId = it
                                    drawerScope.launch { drawerState.close() }
                                },
                                onRenameConversa = { _, _ -> },
                                onTogglePinConversa = { _, _ -> },
                                onDeleteConversa = {}
                            )
                        }
                    }
                ) {
                    androidx.compose.foundation.layout.Column {
                        com.example.ui.LexiTopBar(
                            activeDocName = legacyDoc.nome,
                            solidCoverage = 0.0,
                            todayCoverage = 0.0,
                            theme = ThemeConfig.Default,
                            currentLanguage = AppLanguage.PT,
                            onImportDocClick = {},
                            mode = com.example.ui.TopBarMode.COMPACT,
                            contextTitle = "Conversa",
                            onOpenDrawer = { drawerScope.launch { drawerState.open() } }
                        )
                        ConversaScreen(
                            dailySlots = emptyList(),
                            messages = listOf(aiMsgSkipped),
                            isListening = false,
                            isHandsFree = false,
                            speechRate = 1.0f,
                            theme = ThemeConfig.Default,
                            currentLanguage = AppLanguage.PT,
                            conversas = sessions,
                            activeConversaId = "c1",
                            activeDocument = legacyDoc,
                            activeSessionTargetLanguage = "fr",
                            aiProviderLabel = "Offline",
                            isAiConfigured = true,
                            onOverrideSessionLanguage = { overriddenLang = it },
                            onAnalyzeMessageOnDemand = { analyzedId = it },
                            onSpeechRateChange = {},
                            onToggleHandsFree = {},
                            onToggleListening = {},
                            onSendMessage = {},
                            onSpeakText = {},
                            onAskHint = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        // Banner legado visível porque totalChunks == 0 e textoOriginal == null
        composeRule.onNodeWithTag("chat_legacy_doc_banner").assertIsDisplayed()

        // Botão Analisar turno visível em bolha SKIPPED (>= 48dp)
        composeRule.assertMin48dp(
            composeRule.onNodeWithTag("chat_analyze_on_demand_a_skip"),
            "chat_analyze_on_demand_a_skip"
        )
        composeRule.onNodeWithTag("chat_analyze_on_demand_a_skip").performClick()
        assertEquals("a_skip", analyzedId)

        // Abre modal de documento + idioma e aplica USER_OVERRIDE para Espanhol
        composeRule.onNodeWithTag("chat_doc_language_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_doc_language_modal").assertIsDisplayed()
        composeRule.onNodeWithText("Resumo estrutural do artigo em francês").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_lang_override_drawer_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_lang_override_es").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("es-ES", overriddenLang)

        // Abre drawer pelo hambúrguer da TopBar, alterna sessão ou cria nova conversa livre
        composeRule.onNodeWithTag("chat_sessions_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_session_item_c2").performClick()
        composeRule.waitForIdle()
        assertEquals("c2", selectedSessionId)

        composeRule.onNodeWithTag("chat_sessions_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_new_free_session_btn").performClick()
        composeRule.waitForIdle()
        assertTrue(createdFreeChat)
    }

    @Test
    fun ajustesScreen_3CleanGroups_noFastApiNoKeystrokeFireAndErrorHandling() {
        var testedKey: String? = null
        var keyChangeCalls = 0
        var selectedTargetLang: String? = null

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                AjustesScreen(
                    currentTheme = ThemeConfig.Default,
                    useLocalServer = false,
                    llmConfig = LLMConfig(provider = LLMProvider.GEMINI),
                    availableGeminiModels = listOf("gemini-2.5-flash"),
                    isFetchingModels = false,
                    consolidatedCount = 0,
                    masteredCount = 0,
                    currentLanguage = AppLanguage.PT,
                    onApplyTheme = {},
                    onToggleUseLocalServer = {},
                    onUpdateLlmProvider = {},
                    onUpdateGeminiKey = { keyChangeCalls++ },
                    onSelectGeminiModel = {},
                    onRefreshGeminiModels = {},
                    onUpdateCustomLlm = { _, _, _, _ -> },
                    onUpdateOllama = { _, _ -> },
                    onExportJson = { "{}" },
                    onExportAnki = { "" },
                    onResetDatabase = {},
                    geminiConnectionState = GeminiConnectionState(
                        isConnected = false,
                        statusMessage = "API Key inválida (401)",
                        isError = true
                    ),
                    onConnectAndTestGeminiKey = { testedKey = it },
                    selectedTargetLanguage = selectedTargetLang,
                    onSelectTargetLanguage = { selectedTargetLang = it }
                )
            }
        }
        composeRule.waitForIdle()

        // Sem FastAPI nem TopLanguagesSelectorCard
        assertTrue(composeRule.onAllNodesWithText("Conexões", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Idiomas Globais", substring = true).fetchSemanticsNodes().isEmpty())

        // Avançado recolhido por padrão
        assertTrue(composeRule.onAllNodesWithTag("llm_providers_card").fetchSemanticsNodes().isEmpty())

        // Navega para categoria IA (ADR 0038 / RF-120)
        composeRule.onNodeWithTag("settings_category_ai").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Digitar não chama onUpdateGeminiKey / rede; só Conectar e Testar dispara
        composeRule.onNodeWithTag("gemini_api_key_field").performTextReplacement("AIzaTest1234567890123456")
        composeRule.waitForIdle()
        assertEquals(0, keyChangeCalls)

        composeRule.onNodeWithTag("gemini_connection_error_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("save_gemini_key_btn").performScrollTo().performClick()
        assertEquals("AIzaTest1234567890123456", testedKey)

        // Volta ao Hub e navega para Idiomas para validar seletor de idioma de estudo
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_category_languages").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("study_languages_manager_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("study_add_language_drawer_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.assertMin48dp(composeRule.onNodeWithTag("add_builtin_lang_it").performScrollTo(), "add_builtin_lang_it")
        composeRule.onNodeWithTag("add_builtin_lang_it").performScrollTo().performClick()
        assertEquals("it-IT", selectedTargetLang)
    }

    @Test
    fun drawingCanvas_and_vocabularyDashboard_meet48dpTouchTargets() {
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    DrawingCanvas(
                        strokes = emptyList(),
                        onAddStroke = {},
                        onUndo = {},
                        onRedo = {},
                        onClear = {},
                        canUndo = false,
                        canRedo = false,
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        onExportAndPerformOcr = {},
                        isPerformingOcr = false
                    )
                    VocabularyProgressDashboard(
                        paretoResult = ParetoAnalysisResult.Empty,
                        retentionStats = RetentionStats(
                            novasCount = 1,
                            emRevisaoCount = 0,
                            consolidadasCount = 0,
                            dominadasCount = 0,
                            totalCount = 1
                        ),
                        dailySnapshots = listOf(
                            com.example.data.local.DailyRetentionSnapshot(
                                snapshotKey = "it_today",
                                languageCode = "it",
                                dayLabel = "Hoje",
                                dayEpoch = 1L,
                                newCount = 1,
                                reviewingCount = 0,
                                consolidatedCount = 0,
                                masteredCount = 0,
                                coveragePercent = 12.0
                            )
                        ),
                        theme = ThemeConfig.Default,
                        onSyncOfflineToRoom = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        listOf(
            "button_pen_mode",
            "button_eraser_mode",
            "button_toggle_stylus_only",
            "button_toggle_ruled_lines",
            "button_undo",
            "button_redo",
            "button_clear",
            "button_convert_ocr",
            "button_sync_offline_room",
            "cage_chart_day_Hoje"
        ).forEach { tag ->
            composeRule.assertMin48dp(composeRule.onNodeWithTag(tag).performScrollTo(), tag)
        }
    }
}

