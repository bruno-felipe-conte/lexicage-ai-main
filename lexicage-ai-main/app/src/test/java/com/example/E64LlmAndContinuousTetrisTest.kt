package com.example

import android.app.Application
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.TetrisBackgroundStyle
import com.example.data.llm.ContextBudgetProfile
import com.example.data.llm.ContextPackBuilder
import com.example.data.llm.FallbackChain
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.LlmBackend
import com.example.data.llm.LlmError
import com.example.data.llm.LlmRequest
import com.example.data.llm.LlmResult
import com.example.data.llm.NativeLlmManager
import com.example.data.llm.NativeOnDeviceLlmBackend
import com.example.data.llm.OpenAiCompatLlmBackend
import com.example.data.tetris.TetrisBoardState
import com.example.data.tetris.TetrisCell
import com.example.data.tetris.TetrisViewportSize
import com.example.data.tetris.TetrominoType
import com.example.data.tetris.VocabTetrisEngine
import com.example.model.ThemeConfig
import com.example.ui.conversa.VocabTetrisBoardGrid
import com.example.ui.conversa.VocabTetrisMiniStrip
import com.example.ui.conversa.WidestHorizontalRun
import com.example.ui.conversa.buildContinuousTetrisPieces
import com.example.ui.theme.MyApplicationTheme
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class E64LlmAndContinuousTetrisTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun parte1_sanitizeNativeTutorReply_stripsThinkPreamblesAndUserEcho() {
        // 1. Remove <think> vazio ou com raciocínio antes da resposta
        assertEquals(
            "Ciao! Come stai oggi?",
            NativeLlmManager.sanitizeNativeTutorReply(
                raw = "<think>\n\n</think>\n\nCiao! Come stai oggi?",
                lastUserMessage = "Ciao!"
            )
        )
        assertEquals(
            "",
            NativeLlmManager.sanitizeNativeTutorReply(
                raw = "<think>ragionamento incompleto",
                lastUserMessage = "Come stai?"
            )
        )

        // 2. Remove preâmbulo meta + aspas externas + eco verbatim da fala do aluno
        val userTurn = "Ieri sono andato al cinema con Marco."
        val gemmaEchoAndPreamble =
            "Certo! Ecco una risposta in italiano: \"Ieri sono andato al cinema con Marco. Che bel film avete visto insieme?\""
        assertEquals(
            "Che bel film avete visto insieme?",
            NativeLlmManager.sanitizeNativeTutorReply(gemmaEchoAndPreamble, lastUserMessage = userTurn)
        )

        // 3. Remove eco verbatim direto ou precedido por "Certo!" / "Claro!" (estilo Qwen3-1.7B) e capitaliza
        val qwenDirectEcho =
            "<think>\n\n</think>\nCerto! Ieri sono andato al cinema con Marco. Vi è piaciuto molto il film?"
        assertEquals(
            "Vi è piaciuto molto il film?",
            NativeLlmManager.sanitizeNativeTutorReply(qwenDirectEcho, lastUserMessage = userTurn)
        )
        assertEquals(
            "Un film divertente! Mi è piaciuto molto.",
            NativeLlmManager.sanitizeNativeTutorReply(
                raw = "Ieri sono andato al cinema con Marco, un film divertente! Mi è piaciuto molto.",
                lastUserMessage = userTurn
            )
        )

        // 4. Preserva saudação curta natural quando usuário diz apenas 1 palavra ("Ciao!")
        assertEquals(
            "Ciao! Di cosa vuoi parlare oggi?",
            NativeLlmManager.sanitizeNativeTutorReply(
                raw = "Ciao! Di cosa vuoi parlare oggi?",
                lastUserMessage = "Ciao!"
            )
        )

        // 5. Preserva JSON estruturado sem truncar
        val jsonPayload = """{"hints":[{"target":"Va bene!","translation_pt":"Tudo bem!"}]}"""
        assertEquals(
            jsonPayload,
            NativeLlmManager.sanitizeNativeTutorReply("<think>ok</think>\n$jsonPayload", userTurn)
        )

        // 6. ContextPack compactOnDevice respeita limite (<480) e proíbe eco/preâmbulos
        val pack = ContextPackBuilder.build(
            learnedWordsGlobal = listOf("casa", "strada"),
            chatDocumentLemmas = emptyList(),
            candidateLemmasDetected = listOf("casa"),
            frequentErrors = emptyList(),
            rollingSummary = "",
            recentHistory = emptyList(),
            targetLanguage = "it-IT",
            budgetProfile = ContextBudgetProfile.ON_DEVICE
        )
        assertTrue(pack.conversationSystemInstruction.length < 480)
        assertTrue(pack.conversationSystemInstruction.contains("Nunca repita"))
        assertTrue(pack.conversationSystemInstruction.contains("Comece direto no diálogo"))

        val multiPrompt = NativeOnDeviceLlmBackend.buildCompactNativeUserPrompt(
            listOf("user" to "Ciao!", "model" to "Buongiorno!", "user" to "Come va oggi?")
        )
        assertFalse(multiPrompt.contains("Messaggio attuale dello studente"))
        assertFalse(multiPrompt.endsWith("\nTutor:"))
    }

    @Test
    fun parte1_generateReplyHints_enforcesPtBrPromptAndParsesThinkFencesAndTopLevelArray() = runBlocking {
        val capturedBodies = mutableListOf<String>()
        val nextResponse = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val reqBody = exchange.requestBody.readBytes().toString(Charsets.UTF_8)
            capturedBodies.add(reqBody)
            val idx = nextResponse.getAndIncrement()
            val contentWithThinkAndFence = if (idx == 0) {
                """
                <think>
                Sto preparando due risposte adatte al livello A1.
                </think>
                ```json
                {
                  "hints": [
                    {"target": "Sì, mi piace moltissimo la musica!", "translation_pt": "Sim, eu gosto muito de música!"},
                    {"target": "Preferisco ascoltare musica calma.", "translation_pt": "Eu prefiro ouvir música calma."}
                  ]
                }
                ```
                """.trimIndent()
            } else {
                """
                ```json
                [
                  {"target": "Dove hai visto il film?", "translation_pt": "Onde você viu o filme?"},
                  {"target": "Con chi sei andato?", "translation_pt": "Com quem você foi?"}
                ]
                ```
                """.trimIndent()
            }
            val payload = JSONObject().put(
                "choices",
                JSONArray().put(
                    JSONObject().put(
                        "message",
                        JSONObject().put("content", contentWithThinkAndFence)
                    )
                )
            ).toString().toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, payload.size.toLong())
            exchange.responseBody.use { it.write(payload) }
        }
        server.start()
        try {
            val app = ApplicationProvider.getApplicationContext<Application>()
            val mgr = LLMManager(app)
            val cfg = LLMConfig(
                provider = LLMProvider.CUSTOM_API,
                customBaseUrl = "http://127.0.0.1:${server.address.port}/v1",
                customApiKey = "unit-test-token",
                customPrimaryModel = "google/gemma-4-26b-a4b-it:free",
                customFallbackModels = emptyList()
            )
            val result = mgr.generateReplyHints(
                lastTutorMessage = "Ti piace la musica?",
                targetLanguage = "it-IT",
                cefrLevel = "A1",
                config = cfg
            )
            assertTrue("Esperava sucesso em generateReplyHints: $result", result.isSuccess)
            val hints = result.getOrThrow()
            assertEquals(2, hints.size)
            assertEquals("Sì, mi piace moltissimo la musica!", hints[0].first)
            assertEquals("Sim, eu gosto muito de música!", hints[0].second)
            assertEquals("Eu prefiro ouvir música calma.", hints[1].second)

            assertTrue(capturedBodies.isNotEmpty())
            val messages = JSONObject(capturedBodies.first()).getJSONArray("messages")
            val sysText = messages.getJSONObject(0).getString("content")
            assertTrue(sysText.contains("Português do Brasil"))
            assertTrue(sysText.contains("translation_pt"))

            // Segunda chamada simulando gemma-3-1B devolvendo array JSON top-level em PT-BR
            val arrayResult = mgr.generateReplyHints(
                lastTutorMessage = "Che bel film hai visto al cinema?",
                targetLanguage = "it-IT",
                cefrLevel = "A1",
                config = cfg
            )
            assertTrue("Esperava sucesso no array top-level de hints: $arrayResult", arrayResult.isSuccess)
            val arrayHints = arrayResult.getOrThrow()
            assertEquals(2, arrayHints.size)
            assertEquals("Onde você viu o filme?", arrayHints[0].second)
            assertEquals("Com quem você foi?", arrayHints[1].second)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun parte1_openAiCompatBackend_http200EmptyOrThinkOnly_advancesFallbackAndPreservesPrimaryFailure() = runBlocking {
        val calls = mutableListOf<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val raw = exchange.requestBody.readBytes().toString(Charsets.UTF_8)
            val reqJson = JSONObject(raw)
            val model = reqJson.getString("model")
            val isStream = reqJson.optBoolean("stream", false)
            calls.add(model)

            if (isStream) {
                val sse = when (model) {
                    "empty-model:free" -> "data: {\"choices\":[{\"delta\":{\"content\":\"\"}}]}\n\ndata: [DONE]\n\n"
                    "think-only-model:free" -> "data: {\"choices\":[{\"delta\":{\"content\":\"<think>quiet</think>\"}}]}\n\ndata: [DONE]\n\n"
                    else -> "data: {\"choices\":[{\"delta\":{\"content\":\"Buongiorno! Come posso aiutarti?\"}}]}\n\ndata: [DONE]\n\n"
                }.toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "text/event-stream")
                exchange.sendResponseHeaders(200, sse.size.toLong())
                exchange.responseBody.use { it.write(sse) }
            } else {
                val content = when (model) {
                    "empty-model:free" -> ""
                    "think-only-model:free" -> "<think>\n\n</think>"
                    else -> "Buongiorno! Parliamo un po' insieme."
                }
                val json = JSONObject().put(
                    "choices",
                    JSONArray().put(
                        JSONObject().put("message", JSONObject().put("content", content))
                    )
                ).toString().toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, json.size.toLong())
                exchange.responseBody.use { it.write(json) }
            }
        }
        server.start()
        try {
            val backend = OpenAiCompatLlmBackend(OkHttpClient())
            val cfg = LLMConfig(
                provider = LLMProvider.CUSTOM_API,
                customBaseUrl = "http://127.0.0.1:${server.address.port}/v1",
                customApiKey = "unit-test-token",
                customPrimaryModel = "empty-model:free",
                customFallbackModels = listOf("think-only-model:free", "healthy-model:free")
            )
            val completeRes = backend.complete(
                req = LlmRequest(system = "Tutor", turns = listOf("user" to "Buongiorno"), json = false),
                cfg = cfg
            )
            assertTrue("Esperava fallback bem-sucedido no complete: $completeRes", completeRes is LlmResult.Ok)
            assertEquals("Buongiorno! Parliamo un po' insieme.", (completeRes as LlmResult.Ok).text)
            assertEquals(listOf("empty-model:free", "think-only-model:free", "healthy-model:free"), calls)

            calls.clear()
            val streamedChunks = StringBuilder()
            val streamRes = backend.stream(
                req = LlmRequest(system = "Tutor", turns = listOf("user" to "Buongiorno"), json = false),
                cfg = cfg
            ) { delta -> streamedChunks.append(delta) }
            assertTrue("Esperava fallback bem-sucedido no stream: $streamRes", streamRes is LlmResult.Ok)
            assertEquals("Buongiorno! Parliamo un po' insieme.".take(0).let { "Buongiorno! Come posso aiutarti?" }, streamedChunks.toString())
            assertEquals(listOf("empty-model:free", "think-only-model:free", "healthy-model:free"), calls)

            // FallbackChain preserva primaryFailure real mesmo se secundário devolver conteúdo vazio
            val primaryFailBackend = object : LlmBackend {
                override val id = LlmBackend.ID_GEMINI
                override val isOnline = false
                override fun isConfigured(cfg: LLMConfig) = true
                override suspend fun complete(req: LlmRequest, cfg: LLMConfig) =
                    LlmResult.Fail(LlmError.Http(503, "Primary overloaded"), id)
            }
            val emptySecondaryBackend = object : LlmBackend {
                override val id = LlmBackend.ID_CUSTOM
                override val isOnline = false
                override fun isConfigured(cfg: LLMConfig) = true
                override suspend fun complete(req: LlmRequest, cfg: LLMConfig) =
                    LlmResult.Ok("<think>\n\n</think>", "Custom", id)
            }
            val chain = FallbackChain(
                backends = mapOf(
                    LlmBackend.ID_GEMINI to primaryFailBackend,
                    LlmBackend.ID_CUSTOM to emptySecondaryBackend
                )
            )
            val chainResult = chain.run(
                req = LlmRequest(system = "s", turns = listOf("user" to "hi")),
                cfg = LLMConfig(),
                order = listOf(LlmBackend.ID_GEMINI, LlmBackend.ID_CUSTOM)
            )
            assertTrue(chainResult is LlmResult.Fail)
            val fail = chainResult as LlmResult.Fail
            assertEquals(LlmBackend.ID_GEMINI, fail.backendId)
            assertEquals(LlmError.Http(503, "Primary overloaded"), fail.error)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun parte2_continuousTetrisGeometry_hasZeroInternalSeamsAndChoosesWidestRun() {
        val cells = listOf(
            // Peça O (2x2) em (0..1, 0..1)
            TetrisCell(0, 0, "p_o", "casa", TetrominoType.O),
            TetrisCell(0, 1, "p_o", "casa", TetrominoType.O),
            TetrisCell(1, 0, "p_o", "casa", TetrominoType.O),
            TetrisCell(1, 1, "p_o", "casa", TetrominoType.O),
            // Peça T em (0,2),(0,3),(0,4),(1,3) -> maior run horizontal é row 0, cols 2..4 (span 3)
            TetrisCell(0, 2, "p_t", "strada", TetrominoType.T),
            TetrisCell(0, 3, "p_t", "strada", TetrominoType.T),
            TetrisCell(0, 4, "p_t", "strada", TetrominoType.T),
            TetrisCell(1, 3, "p_t", "strada", TetrominoType.T),
            // Peça L em (2,0),(3,0),(3,1),(3,2) -> maior run horizontal é row 3, cols 0..2 (span 3)
            TetrisCell(2, 0, "p_l", "tempo", TetrominoType.L),
            TetrisCell(3, 0, "p_l", "tempo", TetrominoType.L),
            TetrisCell(3, 1, "p_l", "tempo", TetrominoType.L),
            TetrisCell(3, 2, "p_l", "tempo", TetrominoType.L),
            // Peça partida (2 ilhas desconexas após queda de linha) com mesmo pieceId
            TetrisCell(0, 6, "p_split", "amici", TetrominoType.I),
            TetrisCell(2, 6, "p_split", "amici", TetrominoType.I)
        )
        val board = TetrisBoardState(
            languageCode = "it-IT",
            levelNumber = 1,
            cols = 8,
            rows = 4,
            cells = cells,
            wordUses = mapOf("casa" to 12, "strada" to 6, "tempo" to 2, "amici" to 0),
            wordLastPracticedAt = emptyMap()
        )
        val continuous = buildContinuousTetrisPieces(board).associateBy { it.pieceId }

        val oPiece = continuous.getValue("p_o")
        assertEquals(4, oPiece.internalSharedEdgesCount)
        assertEquals(8, oPiece.outerBoundaryEdgesCount)
        assertEquals(1, oPiece.loops.size)
        assertEquals(4, oPiece.loops.single().vertices.size)
        assertTrue(oPiece.loops.single().turns.all { it > 0 })

        val tPiece = continuous.getValue("p_t")
        assertEquals(3, tPiece.internalSharedEdgesCount)
        assertEquals(10, tPiece.outerBoundaryEdgesCount)
        assertEquals(1, tPiece.loops.size)
        assertEquals(8, tPiece.loops.single().vertices.size)
        assertEquals(6, tPiece.loops.single().turns.count { it > 0 }) // 6 cantos convexos externos
        assertEquals(2, tPiece.loops.single().turns.count { it < 0 }) // 2 junções côncavas internas
        assertEquals(WidestHorizontalRun(row = 0, startCol = 2, endCol = 4), tPiece.widestRun)

        val lPiece = continuous.getValue("p_l")
        assertEquals(WidestHorizontalRun(row = 3, startCol = 0, endCol = 2), lPiece.widestRun)

        val splitPiece = continuous.getValue("p_split")
        assertEquals(0, splitPiece.internalSharedEdgesCount)
        assertEquals(2, splitPiece.loops.size)
    }

    @Test
    fun parte2_continuousTetrisUi_rendersBoardAndMiniStrip_preservesTestTagsAndTapActions() {
        val words = VocabTetrisEngine.essentialFallbackWordsFor("it-IT").take(16)
        val cells = VocabTetrisEngine.generateFullBoard(rows = 8, cols = 8, words = words, levelNumber = 1, seed = 42L)
        val firstWord = cells.first().word
        val normFirst = firstWord.lowercase()
        val uses = words.mapIndexed { idx, w ->
            w.lowercase() to when (idx) {
                0 -> 12
                1 -> 6
                else -> 0
            }
        }.toMap()
        val board = TetrisBoardState(
            languageCode = "it-IT",
            levelNumber = 2,
            cols = 8,
            rows = 8,
            cells = cells,
            wordUses = uses,
            wordLastPracticedAt = emptyMap(),
            suggestedWord = VocabTetrisEngine.suggestNextWord(cells, 8, uses),
            lastPulsedWords = setOf(normFirst)
        )
        val tappedWords = mutableListOf<String>()
        val expanded = AtomicInteger(0)
        val darkTheme = ThemeConfig.fromJson(ThemeConfig.MIDNIGHT_OBSIDIAN_DARK_JSON)

        composeRule.setContent {
            MyApplicationTheme(themeConfig = darkTheme) {
                androidx.compose.foundation.layout.Column {
                    VocabTetrisMiniStrip(
                        board = board,
                        backgroundStyle = TetrisBackgroundStyle.DARK_GAMEBOY,
                        fadeEnabled = true,
                        theme = darkTheme,
                        onExpandSheet = { expanded.incrementAndGet() }
                    )
                    VocabTetrisBoardGrid(
                        board = board,
                        viewportSize = TetrisViewportSize.MEDIUM,
                        backgroundStyle = TetrisBackgroundStyle.FOLLOW_THEME,
                        fadeEnabled = true,
                        theme = darkTheme,
                        onTapWord = { tappedWords.add(it) }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tetris_mini_board_trigger").assertIsDisplayed().performClick()
        assertEquals(1, expanded.get())

        composeRule.onNodeWithTag("tetris_board_grid").assertIsDisplayed()
        composeRule.onNodeWithText(firstWord).assertIsDisplayed()
        val pieceNode = composeRule.onNodeWithTag("tetris_piece_$normFirst")
        pieceNode.assertIsDisplayed()
        pieceNode.assertContentDescriptionContains("$firstWord, 12 de 12 usos")
        pieceNode.performClick()
        assertEquals(listOf(firstWord), tappedWords)
    }
}
