package com.example.chat

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.Conversa
import com.example.data.local.ConversaDao
import com.example.data.local.LexiCageDatabase
import com.example.data.local.UsoPalavra
import com.example.data.local.UsoPalavraDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LearnedWordsRuleTest {

    private lateinit var db: LexiCageDatabase
    private lateinit var usoDao: UsoPalavraDao
    private lateinit var conversaDao: ConversaDao

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LexiCageDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        usoDao = db.usoPalavraDao()
        conversaDao = db.conversaDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun testWordUsed3TimesOnSameDayIsNotLearned() = runBlocking {
        // 3 usos corretos no mesmo dia (diaEpoch = 20000)
        val epochDay = 20000L
        usoDao.insertUso(UsoPalavra(lemma = "mangiare", mensagemId = "m1", diaEpoch = epochDay, veredito = "CORRETO"))
        usoDao.insertUso(UsoPalavra(lemma = "mangiare", mensagemId = "m2", diaEpoch = epochDay, veredito = "CORRETO"))
        usoDao.insertUso(UsoPalavra(lemma = "mangiare", mensagemId = "m3", diaEpoch = epochDay, veredito = "CORRETO"))

        val aprendidas = usoDao.getPalavrasAprendidasFlow().first()
        val count = usoDao.countPalavrasAprendidas()

        assertEquals("Não deve ser considerada aprendida com apenas 1 dia de prática", 0, count)
        assertTrue(aprendidas.isEmpty())
    }

    @Test
    fun testWordUsed3TimesAcrossAtLeast2DifferentDaysIsLearned() = runBlocking {
        val day1 = 20000L
        val day2 = 20001L

        // 2 usos no dia 1 e 1 uso no dia 2
        usoDao.insertUso(UsoPalavra(lemma = "parlare", mensagemId = "m1", diaEpoch = day1, veredito = "CORRETO"))
        usoDao.insertUso(UsoPalavra(lemma = "parlare", mensagemId = "m2", diaEpoch = day1, veredito = "CORRETO"))
        usoDao.insertUso(UsoPalavra(lemma = "parlare", mensagemId = "m3", diaEpoch = day2, veredito = "CORRETO"))

        val aprendidas: List<String> = usoDao.getPalavrasAprendidasFlow().first()
        val count: Int = usoDao.countPalavrasAprendidas()

        assertEquals("Deve ser considerada aprendida após 3 usos em >= 2 dias", 1, count)
        assertEquals("parlare", aprendidas.first())
    }

    @Test
    fun testIncorrectVerdictsDoNotCountTowardsLearning() = runBlocking {
        val day1 = 20000L
        val day2 = 20001L

        // 1 correto e 2 incorretos
        usoDao.insertUso(UsoPalavra(lemma = "andare", mensagemId = "m1", diaEpoch = day1, veredito = "CORRETO"))
        usoDao.insertUso(UsoPalavra(lemma = "andare", mensagemId = "m2", diaEpoch = day1, veredito = "INCORRETO"))
        usoDao.insertUso(UsoPalavra(lemma = "andare", mensagemId = "m3", diaEpoch = day2, veredito = "INCORRETO"))

        val count = usoDao.countPalavrasAprendidas()
        assertEquals(0, count)
    }

    @Test
    fun testChatDeletionPreservesGlobalLearnedWords() = runBlocking {
        val conv = Conversa(id = "conv_temp", titulo = "Conversa Temporária", targetLanguage = "it-IT")
        conversaDao.insertConversa(conv)

        val day1 = 20000L
        val day2 = 20001L

        usoDao.insertUso(UsoPalavra(conversaId = conv.id, mensagemId = "m1", lemma = "sapere", diaEpoch = day1, veredito = "CORRETO"))
        usoDao.insertUso(UsoPalavra(conversaId = conv.id, mensagemId = "m2", lemma = "sapere", diaEpoch = day1, veredito = "CORRETO"))
        usoDao.insertUso(UsoPalavra(conversaId = conv.id, mensagemId = "m3", lemma = "sapere", diaEpoch = day2, veredito = "CORRETO"))

        assertEquals(1, usoDao.countPalavrasAprendidas())

        // Excluir a conversa
        conversaDao.deleteConversaById(conv.id)

        // As palavras aprendidas globais continuam vivas
        val countAposExcluir = usoDao.countPalavrasAprendidas()
        assertEquals("Excluir o chat não pode apagar o aprendizado global de vocabulário", 1, countAposExcluir)
    }
}
