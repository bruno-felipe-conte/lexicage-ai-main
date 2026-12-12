package com.example

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.document.DocumentContextRetriever
import com.example.data.document.DocumentTextProcessor
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.data.local.Documento
import com.example.data.local.LexiCageDatabase
import com.example.model.ThemeConfig
import com.example.ui.BaseViewModel
import com.example.ui.ChatLanguageMismatchNotice
import com.example.ui.ConversaScreen
import com.example.ui.LexicoScreen
import com.example.ui.components.AddContentSheetDialog
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/**
 * Etapa E65 (RF-220..RF-225, RNF-69..RNF-70):
 * - Correcao do callback antes de onDismiss em AddContentSheetDialog
 * - Entrada exclusiva por chat (redirecionamento do Lexico)
 * - Multiplos anexos N:N + RAG multi-documento + desvinculacao segura
 * - Reaproveitamento de documentos e remocao de LLM Externa no modal do chat
 * - Descoberta dupla em chat novo e verificacao geometrica anti-sobreposicao em 360dp
 * - Guarda de idioma e protecao do Lexico global
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h700dp-xxhdpi")
class E65ChatContentAttachmentsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private suspend fun waitUntil(timeoutMs: Long = 5_000L, condition: suspend () -> Boolean) {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < timeoutMs) {
            ShadowLooper.idleMainLooper()
            if (condition()) return
            delay(40L)
        }
        ShadowLooper.idleMainLooper()
        assertTrue("Condicao nao satisfeita dentro de ${timeoutMs}ms", condition())
    }

    private fun rectsOverlap(a: DpRect, b: DpRect): Boolean {
        val tol = 0.2.dp
        val xOverlap = a.right - tol > b.left && b.right - tol > a.left
        val yOverlap = a.bottom - tol > b.top && b.bottom - tol > a.top
        return xOverlap && yOverlap
    }

    @Test
    fun rf220_addContentSheet_runsActionBeforeDismiss_andAttachesToActiveChatWithoutOpeningNewOne() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = BaseViewModel(app)
        try {
            vm.repository.wipeAllDataSafely()
            vm.setTargetLanguage("it-IT")
            waitUntil { vm.targetLanguage.value == "it-IT" }
            val chatId = vm.chatRepository.criarConversaLivre("Chat Unico", targetLanguage = "it-IT")
            vm.chatRepository.setActiveConversaId(chatId)

            var showModal by mutableStateOf(true)
            var actionChosen by mutableStateOf(false)
            var pasteOpened = false

            composeRule.setContent {
                MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                    if (showModal) {
                        AddContentSheetDialog(
                            theme = ThemeConfig.Default,
                            currentLanguage = AppLanguage.PT,
                            onDismiss = {
                                showModal = false
                                if (!actionChosen) {
                                    vm.disarmAttachNextImport()
                                }
                            },
                            onUploadDocumentClick = {
                                actionChosen = true
                            },
                            onPasteTextClick = {
                                actionChosen = true
                                pasteOpened = true
                            },
                            onExternalLlmSyncClick = null
                        )
                    }
                }
            }
            composeRule.waitForIdle()

            // Simula toque no "+" do chat armando a conversa atual antes de clicar em "Colar Texto"
            vm.armAttachNextImportToActiveConversa()
            composeRule.onNodeWithTag("add_content_paste_text_btn").performClick()
            composeRule.waitForIdle()

            assertTrue(pasteOpened)
            assertTrue("Importacao armada nao pode ser desarmada pelo onDismiss()", vm.isAttachNextImportArmed())

            // Ingestao de texto em italiano deve anexar ao chat ativo sem criar outro chat
            vm.ingestRawText(
                rawText = "Oggi vado al mercato con mia sorella per comprare pane fresco e frutta buona.",
                title = "Lista do Mercado"
            )
            waitUntil { vm.chatRepository.activeConversaDocumentos.first().isNotEmpty() }

            val allChats = vm.chatRepository.conversasFlow.first()
            assertEquals("Nao deve criar um chat separado ao anexar pelo chat ativo", 1, allChats.size)
            assertEquals(chatId, vm.activeConversaId.value)
            val attached = vm.chatRepository.activeConversaDocumentos.first()
            assertTrue(attached.any { it.nome == "Lista do Mercado" })
        } finally {
            vm.clearForTest()
        }
    }

    @Test
    fun rf221_lexicoScreen_hasNoInlinePasteShortcut_andRedirectsEmptyCtaToChat() {
        var openAddContentCalls = 0
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                LexicoScreen(
                    lemmas = emptyList(),
                    dailySlots = emptyList(),
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    targetLanguageCode = "it-IT",
                    onSpeakText = {},
                    onConfirmReviewSuccess = {},
                    onConfirmReviewForgot = {},
                    onMarkMastered = {},
                    onRestoreLemma = {},
                    onOpenAddContent = { openAddContentCalls++ }
                )
            }
        }
        composeRule.waitForIdle()

        assertTrue(
            "Botao antigo de colar inline no Lexico deve ter sido removido",
            composeRule.onAllNodesWithTag("lexico_empty_paste_text_btn").fetchSemanticsNodes().isEmpty()
        )
        val ctaNode = composeRule.onNodeWithTag("lexico_empty_add_content_btn")
        ctaNode.assertIsDisplayed()
        assertTrue(ctaNode.getUnclippedBoundsInRoot().height >= 47.9.dp)
        ctaNode.performClick()
        composeRule.waitForIdle()
        assertEquals(1, openAddContentCalls)
    }

    @Test
    fun rf222_multipleDocumentsPerChat_retrieveBothAndDetachRestoresPrimaryOrFreeChat() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = Room.inMemoryDatabaseBuilder(app, LexiCageDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val vm = BaseViewModel(app)
        try {
            vm.repository.wipeAllDataSafely()
            vm.setTargetLanguage("it-IT")

            // 1. Valida DocumentContextRetriever.retrieveMultiple com 2 documentos
            val text1 = "Capitolo primo.\nL'astrolabio antico misura le stelle nel cielo notturno sopra Firenze."
            val text2 = "Capitolo secondo.\nIl telescopio moderno osserva le galassie lontane nello spazio profondo."
            val doc1 = Documento(
                id = "doc_multi_1",
                nome = "Astrolabio.txt",
                totalPalavras = 12,
                textoOriginal = text1,
                idiomaDetectado = "it-IT",
                resumoEstrutural = "Resumo 1",
                totalChunks = 1
            )
            val doc2 = Documento(
                id = "doc_multi_2",
                nome = "Telescopio.txt",
                totalPalavras = 12,
                textoOriginal = text2,
                idiomaDetectado = "it-IT",
                resumoEstrutural = "Resumo 2",
                totalChunks = 1
            )
            db.documentoDao().insertDocumento(doc1)
            db.documentoDao().insertDocumento(doc2)
            db.documentoChunkDao().insertChunks(DocumentTextProcessor.splitIntoChunks(doc1.id, text1))
            db.documentoChunkDao().insertChunks(DocumentTextProcessor.splitIntoChunks(doc2.id, text2))

            val retrieved = DocumentContextRetriever.retrieveMultiple(
                documentos = listOf(doc1, doc2),
                userQuery = "astrolabio telescopio",
                chunkDao = db.documentoChunkDao(),
                isLocalModel = false
            )
            assertEquals("Astrolabio.txt (+1)", retrieved.combinedTitle)
            assertTrue(retrieved.formattedContextBlock.contains("Astrolabio.txt"))
            assertTrue(retrieved.formattedContextBlock.contains("Telescopio.txt"))
            assertTrue(retrieved.formattedContextBlock.length <= 6_500)

            // 2. Valida associar 2 docs no ChatRepository + desassociar promovendo o 2o -> FREE_CHAT
            val convId = vm.chatRepository.criarConversaLivre("Estudo Multi", targetLanguage = "it-IT")
            val r1 = vm.repository.ingestRawTextSuspend(
                "Texto A",
                "Oggi studio la grammatica italiana con grande attenzione e pazienza.",
                language = "it-IT"
            )
            val r2 = vm.repository.ingestRawTextSuspend(
                "Texto B",
                "Domani leggiamo un racconto classico di letteratura moderna.",
                language = "it-IT"
            )
            val id1 = r1.getOrThrow().first
            val id2 = r2.getOrThrow().first

            vm.chatRepository.associarDocumento(convId, id1)
            vm.chatRepository.associarDocumento(convId, id2)

            val attachedBoth = vm.chatRepository.activeConversaDocumentos.first()
            assertEquals(2, attachedBoth.size)

            // Desvincula o primeiro (primaryDocumentId): deve promover id2 e manter DOCUMENT_STUDY
            vm.chatRepository.desassociarDocumento(convId, id1)
            val convAfterFirstDetach = LexiCageDatabase.getInstance(app).conversaDao().getConversaById(convId)!!
            assertEquals(id2, convAfterFirstDetach.primaryDocumentId)
            assertEquals("DOCUMENT_STUDY", convAfterFirstDetach.mode)

            // Desvincula o segundo: deve voltar para FREE_CHAT com primaryDocumentId = null
            vm.chatRepository.desassociarDocumento(convId, id2)
            val convAfterSecondDetach = LexiCageDatabase.getInstance(app).conversaDao().getConversaById(convId)!!
            assertNull(convAfterSecondDetach.primaryDocumentId)
            assertEquals("FREE_CHAT", convAfterSecondDetach.mode)
        } finally {
            db.close()
            vm.clearForTest()
        }
    }

    @Test
    fun rf223_addContentSheet_showsReusableDocsAndHidesExternalLlmWhenNull() {
        val doc = Documento(
            id = "reuse_1",
            nome = "Artigo Economia.pdf",
            totalPalavras = 420,
            tipoOrigem = "PDF",
            idiomaDetectado = "it-IT"
        )
        var pickedReuse: Documento? = null
        var dismissed = false

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                AddContentSheetDialog(
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onDismiss = { dismissed = true },
                    onUploadDocumentClick = {},
                    onPasteTextClick = {},
                    onExternalLlmSyncClick = null,
                    reusableDocuments = listOf(doc),
                    onSelectExistingDocument = { pickedReuse = it }
                )
            }
        }
        composeRule.waitForIdle()

        assertTrue(
            "LLM Externa deve ficar oculta quando onExternalLlmSyncClick = null",
            composeRule.onAllNodesWithTag("add_content_external_llm_btn").fetchSemanticsNodes().isEmpty()
        )
        composeRule.onNodeWithTag("add_content_reusable_section").assertIsDisplayed()
        val reuseBtn = composeRule.onNodeWithTag("add_content_reuse_doc_reuse_1")
        reuseBtn.assertIsDisplayed()
        assertTrue(reuseBtn.getUnclippedBoundsInRoot().height >= 47.9.dp)

        reuseBtn.performClick()
        composeRule.waitForIdle()
        assertEquals("reuse_1", pickedReuse?.id)
        assertTrue(dismissed)
    }

    @Test
    fun rf224_conversaScreen_360dp_dualVerification_emptyCtaBadgeStripAndSessionModalWithNoOverlap() {
        val doc1 = Documento(
            id = "d1",
            nome = "La Divina Commedia.pdf",
            totalPalavras = 500,
            tipoOrigem = "PDF",
            idiomaDetectado = "it-IT",
            totalChunks = 2
        )
        val doc2 = Documento(
            id = "d2",
            nome = "Notas Gramatica.txt",
            totalPalavras = 120,
            tipoOrigem = "TEXT",
            idiomaDetectado = "pt-BR",
            totalChunks = 1
        )
        var attachedState by mutableStateOf<List<Documento>>(emptyList())
        var addContentClicks = 0
        var detachedId: String? = null

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                Box(modifier = Modifier.width(360.dp).height(700.dp)) {
                    ConversaScreen(
                        dailySlots = emptyList(),
                        messages = emptyList(),
                        isListening = false,
                        isHandsFree = false,
                        speechRate = 1.0f,
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        activeDocument = attachedState.firstOrNull(),
                        attachedDocuments = attachedState,
                        onDetachDocument = { id ->
                            detachedId = id
                            attachedState = attachedState.filterNot { it.id == id }
                        },
                        targetLanguage = "it-IT",
                        llmConfig = LLMConfig(
                            provider = LLMProvider.GEMINI,
                            geminiApiKey = "test",
                            geminiSelectedModel = "gemini-2.5-flash"
                        ),
                        onSpeechRateChange = {},
                        onToggleHandsFree = {},
                        onToggleListening = {},
                        onSendMessage = {},
                        onSpeakText = {},
                        onAskHint = {},
                        onOpenAddContent = { addContentClicks++ }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // 1. Estado vazio de chat novo exibe saudacao editorial + CTA evidente >= 48dp sem colidir
        val greetingNode = composeRule.onNodeWithTag("chat_empty_editorial_greeting")
        greetingNode.assertIsDisplayed()
        val emptyAttachBtn = composeRule.onNodeWithTag("chat_empty_attach_material_btn")
        emptyAttachBtn.assertIsDisplayed()
        assertTrue(emptyAttachBtn.getUnclippedBoundsInRoot().height >= 47.9.dp)
        emptyAttachBtn.performClick()
        composeRule.waitForIdle()
        assertEquals(1, addContentClicks)

        // 2. Anexa 2 documentos -> badge = "2", faixa aparece, chip do topo exibe "(+1)"
        composeRule.runOnIdle { attachedState = listOf(doc1, doc2) }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chat_attach_count_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("2", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("chat_attached_docs_strip").assertIsDisplayed()
        composeRule.onNodeWithText("La Divina Commedia.pdf (+1)", substring = true, useUnmergedTree = true).assertExists()

        // Dual Verification geometrica em 360dp: sem sobreposicao entre controles do compositor e cabecalho
        val attachBounds = composeRule.onNodeWithTag("chat_attach_button").getUnclippedBoundsInRoot()
        val aiBounds = composeRule.onNodeWithTag("chat_ai_status_chip").getUnclippedBoundsInRoot()
        val micBounds = composeRule.onNodeWithTag("push_to_talk_button").getUnclippedBoundsInRoot()
        val hfBounds = composeRule.onNodeWithTag("hands_free_toggle_button").getUnclippedBoundsInRoot()
        val inputBounds = composeRule.onNodeWithTag("conversa_text_input").getUnclippedBoundsInRoot()
        assertTrue(inputBounds.width >= 260.dp)
        assertTrue(attachBounds.height >= 47.9.dp && attachBounds.width >= 47.9.dp)
        assertFalse(rectsOverlap(attachBounds, aiBounds))
        assertFalse(rectsOverlap(aiBounds, micBounds))
        assertFalse(rectsOverlap(micBounds, hfBounds))

        val chipBounds = composeRule.onNodeWithTag("chat_doc_language_chip").getUnclippedBoundsInRoot()
        val sessionBounds = composeRule.onNodeWithTag("chat_word_count_pill").getUnclippedBoundsInRoot()
        assertFalse(rectsOverlap(chipBounds, sessionBounds))

        // Toggle do Tetris saiu do cabeçalho: vive no sheet "Ferramentas da sessão" (aberto pelo "+")
        // e não pode colidir com o cabeçalho nem com os controles do compositor.
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        val toolsBtnBounds = composeRule.onNodeWithTag("chat_session_tools_button").getUnclippedBoundsInRoot()
        val sheetBounds = composeRule.onNodeWithTag("session_tools_sheet").getUnclippedBoundsInRoot()
        val tetrisBounds = composeRule.onNodeWithTag("chat_tetris_toggle_btn").getUnclippedBoundsInRoot()
        assertTrue(tetrisBounds.height >= 47.9.dp)
        assertTrue(tetrisBounds.left >= sheetBounds.left - 0.5.dp && tetrisBounds.right <= sheetBounds.right + 0.5.dp)
        assertTrue(tetrisBounds.top >= sheetBounds.top - 0.5.dp)
        assertFalse(rectsOverlap(sessionBounds, tetrisBounds))
        assertFalse(rectsOverlap(chipBounds, tetrisBounds))
        assertFalse(rectsOverlap(tetrisBounds, attachBounds))
        assertFalse(rectsOverlap(tetrisBounds, toolsBtnBounds))
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("session_tools_sheet").fetchSemanticsNodes().isEmpty())

        // 3. Abre modal da sessao e valida lista + botao desvincular >= 48dp + botao adicionar
        composeRule.onNodeWithTag("chat_doc_language_chip").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chat_attached_docs_section").assertIsDisplayed()
        val modalAddBtn = composeRule.onNodeWithTag("chat_session_add_content_btn")
        modalAddBtn.assertIsDisplayed()
        assertTrue(modalAddBtn.getUnclippedBoundsInRoot().height >= 47.9.dp)

        val detachBtn = composeRule.onNodeWithTag("chat_detach_doc_d2")
        detachBtn.assertIsDisplayed()
        assertTrue(detachBtn.getUnclippedBoundsInRoot().height >= 47.9.dp)
        detachBtn.performClick()
        composeRule.waitForIdle()
        assertEquals("d2", detachedId)
        assertEquals(1, attachedState.size)

        modalAddBtn.performClick()
        composeRule.waitForIdle()
        assertEquals(2, addContentClicks)
    }

    @Test
    fun rf225_languageMismatchGuard_preservesChatLanguageAndSkipsGlobalLexicon() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = BaseViewModel(app)
        try {
            vm.repository.wipeAllDataSafely()
            vm.setTargetLanguage("it-IT")
            waitUntil { vm.targetLanguage.value == "it-IT" }
            val chatId = vm.chatRepository.criarConversaLivre("Pratica Italiano", targetLanguage = "it-IT")
            vm.chatRepository.setActiveConversaId(chatId)
            val beforeLemmasCount = vm.repository.lemmasState.value.size

            // Anexa texto longo em portugues dentro de um chat em italiano
            vm.armAttachNextImportToActiveConversa()
            vm.ingestRawText(
                rawText = "Hoje pela manha fui ao supermercado comprar frutas frescas, verduras organicas e pao integral para toda a semana.",
                title = "Anotacao em Portugues"
            )
            waitUntil {
                vm.chatRepository.activeConversaDocumentos.first().isNotEmpty() &&
                    vm.chatLanguageMismatchNotice.value != null
            }

            // 1. Idioma da conversa e idioma ativo continuam it-IT
            val conv = LexiCageDatabase.getInstance(app).conversaDao().getConversaById(chatId)!!
            assertEquals("it-IT", conv.targetLanguage)
            assertEquals("it-IT", vm.targetLanguage.value)

            // 2. Nenhuma palavra portuguesa foi inserida no Lexico global de it-IT (nem de pt-BR)
            val afterLemmas = LexiCageDatabase.getInstance(app).lemaDao().getAllLemasLight().first()
            assertEquals(beforeLemmasCount, afterLemmas.size)
            assertFalse(afterLemmas.any { it.lema.equals("supermercado", ignoreCase = true) })

            // 3. Documento foi anexado ao chat e possui chunks FTS4
            val attached = vm.chatRepository.activeConversaDocumentos.first()
            assertEquals(1, attached.size)
            assertTrue(attached.first().totalChunks >= 1)

            // 4. Banner de aviso emitido e renderizavel na UI
            val notice = vm.chatLanguageMismatchNotice.value
            assertEquals("Anotacao em Portugues", notice?.documentName)
            assertEquals("pt", com.example.core.language.LanguageCatalog.normalizeIsoCode(notice?.detectedLanguageCode))

            var bannerDismissed = false
            var switchedLang: String? = null
            composeRule.setContent {
                MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                    ConversaScreen(
                        dailySlots = emptyList(),
                        messages = emptyList(),
                        isListening = false,
                        isHandsFree = false,
                        speechRate = 1.0f,
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        activeDocument = attached.first(),
                        attachedDocuments = attached,
                        languageMismatchNotice = notice,
                        onDismissLanguageMismatchNotice = { bannerDismissed = true },
                        onOverrideSessionLanguage = { switchedLang = it },
                        targetLanguage = "it-IT",
                        onSpeechRateChange = {},
                        onToggleHandsFree = {},
                        onToggleListening = {},
                        onSendMessage = {},
                        onSpeakText = {},
                        onAskHint = {}
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("chat_doc_lang_mismatch_banner").assertIsDisplayed()
            val switchBtn = composeRule.onNodeWithTag("chat_lang_mismatch_switch_btn")
            assertTrue(switchBtn.getUnclippedBoundsInRoot().height >= 47.9.dp)
            switchBtn.performClick()
            composeRule.waitForIdle()
            assertEquals(notice?.detectedLanguageCode, switchedLang)
            assertTrue(bannerDismissed)
        } finally {
            vm.clearForTest()
        }
    }
}
