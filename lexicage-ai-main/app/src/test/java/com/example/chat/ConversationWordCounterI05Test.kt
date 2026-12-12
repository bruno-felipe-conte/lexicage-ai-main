package com.example.chat

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.ChatRepository
import com.example.data.VocabularyRepository
import com.example.data.WordCounter
import com.example.data.llm.LLMManager
import com.example.data.local.LexiCageDatabase
import com.example.data.local.MensagemEntity
import com.example.model.ChatMessage
import com.example.model.ConversationWordStats
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.ui.BaseViewModel
import com.example.ui.ConversaScreen
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
class ConversationWordCounterI05Test {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    private fun resetDbSingleton() {
        runCatching {
            val field = LexiCageDatabase::class.java.getDeclaredField("INSTANCE")
            field.isAccessible = true
            (field.get(null) as? RoomDatabase)?.close()
            field.set(null, null)
        }
    }

    @Test
    fun wordCounter_handlesSpaceDelimitedPunctuationEmojisAndNoSpaceScripts() {
        assertEquals(0, WordCounter.count("", "it"))
        assertEquals(0, WordCounter.count("   ... !!! 😊🚀  ", "pt"))
        assertEquals(4, WordCounter.count("L'amico bem-vindo, não é?", "pt"))
        assertEquals(3, WordCounter.count("Ciao amico mio! 😊", "it"))

        // Idiomas sem espaço e texto misto via java.text.BreakIterator (sem getRuleStatus)
        val jaCount = WordCounter.count("私は毎日日本語を勉強しています。", "ja")
        assertTrue("Japonês deve contar múltiplos segmentos alfanuméricos ($jaCount)", jaCount >= 4)

        val thCount = WordCounter.count("สวัสดีครับ เพื่อนรัก", "th")
        assertTrue("Tailandês deve contar segmentos válidos ($thCount)", thCount >= 2)

        val mixedCount = WordCounter.count("Olá 世界! こんにちは, amico?", "pt")
        assertTrue("Texto misto deve contar palavras de todos os scripts ($mixedCount)", mixedCount >= 4)
    }

    @Test
    fun sqlWordStats_backfillsLegacySentinelAndIsolatesConversationsDocumentsAndWelcome() = runBlocking {
        resetDbSingleton()
        val db = LexiCageDatabase.getInstance(context)
        val vocab = VocabularyRepository(context)

        // Documento com centenas de palavras NÃO pode contaminar o contador da conversa
        val docId = vocab.processAndSaveTextSuspend(
            "Fonte.txt",
            "Questa frase lunghissima nel documento contiene tantissime parole importanti per il lessico italiano. ".repeat(10),
            language = "it"
        )!!

        val repo = ChatRepository(context, db, LLMManager(context), vocab)
        delay(300)
        val convA = repo.openOrCreateDocumentSession(docId)
        val convB = repo.criarNovaConversa("Outra Conversa", targetLanguage = "it-IT")

        // Mensagens legadas com sentinela wordCount == -1
        db.mensagemDao().insertMensagem(
            MensagemEntity(
                id = "leg_u1",
                conversaId = convA,
                autor = "USER",
                texto = "Ciao, come stai oggi?",
                criadaEm = 100L,
                wordCount = -1
            )
        )
        db.mensagemDao().insertMensagem(
            MensagemEntity(
                id = "leg_a1",
                conversaId = convA,
                autor = "AI",
                texto = "Sto molto bene, grazie!",
                criadaEm = 200L,
                wordCount = -1
            )
        )
        db.mensagemDao().insertMensagem(
            MensagemEntity(
                id = "other_u",
                conversaId = convB,
                autor = "USER",
                texto = "Uno due tre quattro cinque",
                criadaEm = 300L,
                wordCount = 5
            )
        )

        // Executa backfill único da sentinela -1
        val migratedCount = repo.backfillLegacyWordCounts()
        assertEquals(2, migratedCount)
        assertEquals(4, db.mensagemDao().getMensagemById("leg_u1")!!.wordCount)
        assertEquals(4, db.mensagemDao().getMensagemById("leg_a1")!!.wordCount)

        repo.setActiveConversaId(convA)
        val statsA = repo.activeConversationWordStatsFlow.first()
        assertEquals(4, statsA.userWords)
        assertEquals(4, statsA.aiWords)
        assertEquals(8, statsA.totalWords) // Não inclui doc nem convB nem defaultWelcomeMessages

        // Edição e exclusão atualizam automaticamente a soma SQL
        repo.updateMensagemTexto("leg_u1", "Ciao!")
        val afterEdit = repo.activeConversationWordStatsFlow.first()
        assertEquals(1, afterEdit.userWords)
        assertEquals(5, afterEdit.totalWords)

        repo.deleteMensagem("leg_a1")
        val afterDelete = repo.activeConversationWordStatsFlow.first()
        assertEquals(0, afterDelete.aiWords)
        assertEquals(1, afterDelete.totalWords)
    }

    @Test
    fun streamingWordStatsMerge_hasZeroFlickerAndZeroDoubleCount() {
        // Frame 1: streaming ao vivo antes de persistir no Room
        val liveOnly = BaseViewModel.mergePersistedAndStreamingWordStats(
            persistedStats = ConversationWordStats(userWords = 5, aiWords = 10, totalWords = 15),
            persistedMessageIds = setOf("u1", "a1", "u2"),
            activeConversaId = "conv_1",
            liveState = BaseViewModel.LiveStreamingWordState(
                conversaId = "conv_1",
                liveWords = 7,
                persistedAiMsgId = null
            )
        )
        assertEquals(ConversationWordStats(userWords = 5, aiWords = 17, totalWords = 22), liveOnly)

        // Frame 2: AI persistida com ID "a2", mas Flow do Room ainda não emitiu "a2" -> mantém soma sem flicker
        val awaitingFlow = BaseViewModel.mergePersistedAndStreamingWordStats(
            persistedStats = ConversationWordStats(userWords = 5, aiWords = 10, totalWords = 15),
            persistedMessageIds = setOf("u1", "a1", "u2"),
            activeConversaId = "conv_1",
            liveState = BaseViewModel.LiveStreamingWordState(
                conversaId = "conv_1",
                liveWords = 7,
                persistedAiMsgId = "a2"
            )
        )
        assertEquals(22, awaitingFlow.totalWords)

        // Frame 3: Flow do Room já confirmou "a2" -> não soma liveWords novamente (zero dupla contagem)
        val confirmedInFlow = BaseViewModel.mergePersistedAndStreamingWordStats(
            persistedStats = ConversationWordStats(userWords = 5, aiWords = 17, totalWords = 22),
            persistedMessageIds = setOf("u1", "a1", "u2", "a2"),
            activeConversaId = "conv_1",
            liveState = BaseViewModel.LiveStreamingWordState(
                conversaId = "conv_1",
                liveWords = 7,
                persistedAiMsgId = "a2"
            )
        )
        assertEquals(ConversationWordStats(userWords = 5, aiWords = 17, totalWords = 22), confirmedInFlow)

        // Frame 4: troca de conversa -> não vaza liveWords de conv_1 para conv_2
        val switchedChat = BaseViewModel.mergePersistedAndStreamingWordStats(
            persistedStats = ConversationWordStats(userWords = 2, aiWords = 3, totalWords = 5),
            persistedMessageIds = setOf("x1", "x2"),
            activeConversaId = "conv_2",
            liveState = BaseViewModel.LiveStreamingWordState(
                conversaId = "conv_1",
                liveWords = 7,
                persistedAiMsgId = null
            )
        )
        assertEquals(ConversationWordStats(userWords = 2, aiWords = 3, totalWords = 5), switchedChat)
    }

    @Test
    fun conversaScreen_wordCountPillMeets48dpAndExpandsBreakdownOnTap() {
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = listOf(
                        ChatMessage(id = "w1", sender = MessageSender.AI, text = "Ciao!"),
                        ChatMessage(id = "u1", sender = MessageSender.USER, text = "Buongiorno tutor")
                    ),
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    conversationWordStats = ConversationWordStats(userWords = 12, aiWords = 18, totalWords = 30),
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = {},
                    onAskHint = {}
                )
            }
        }

        val pill = composeRule.onNodeWithTag("chat_word_count_pill")
        pill.assertIsDisplayed()
        assertTrue(
            "Alvo de toque da pílula deve ser >= 48dp",
            pill.getUnclippedBoundsInRoot().height >= 48.dp
        )
        composeRule.onNodeWithText("2 palavras").assertIsDisplayed()

        pill.performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chat_word_count_breakdown").assertIsDisplayed()
        composeRule.onNodeWithText("Você: 12").assertIsDisplayed()
        composeRule.onNodeWithText("Assistente: 18").assertIsDisplayed()
        composeRule.onNodeWithText("Total: 30").assertIsDisplayed()
    }
}

