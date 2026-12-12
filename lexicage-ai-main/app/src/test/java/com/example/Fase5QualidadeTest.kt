package com.example

import androidx.test.core.app.ApplicationProvider
import androidx.work.NetworkType
import com.example.data.ChatRepository
import com.example.data.DownloadNetworkPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Fase 5 do relatório de análise completa (2026-12-12).
 * - C9: verificação do idioma da resposta da Fase 1 (sem falso positivo em texto curto).
 * - D3: downloads grandes só em rede não medida por padrão; toggle persistido.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Fase5QualidadeTest {

    @Test
    fun c9_detectsReplyInWrongLanguageOnlyWithEnoughConfidentText() {
        val portuguese = "Olá! Hoje vamos conversar sobre a sua rotina. Você costuma acordar cedo? " +
            "Conte para mim o que você faz pela manhã e depois do almoço, com calma e sem pressa."
        val italian = "Ciao! Oggi parliamo della tua giornata. Di solito ti svegli presto? " +
            "Raccontami cosa fai la mattina e dopo pranzo, con calma e senza fretta, per favore."

        val mismatch = ChatRepository.detectReplyLanguageMismatch(portuguese, "it-IT")
        assertNotNull("resposta em pt para conversa em it deve gerar aviso", mismatch)
        assertTrue(mismatch!!.contains("Regenerar"))

        assertNull("resposta em italiano para conversa em it não gera aviso",
            ChatRepository.detectReplyLanguageMismatch(italian, "it-IT"))
        assertNull("texto curto não é avaliado",
            ChatRepository.detectReplyLanguageMismatch("Ciao, come stai?", "it-IT"))
        assertNull("sem idioma-alvo não há verificação",
            ChatRepository.detectReplyLanguageMismatch(portuguese, null))
    }

    @Test
    fun d3_downloadsDefaultToUnmeteredAndToggleIsPersisted() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        DownloadNetworkPolicy.setMeteredAllowed(context, false)
        assertFalse(DownloadNetworkPolicy.isMeteredAllowed(context))
        assertEquals(NetworkType.UNMETERED, DownloadNetworkPolicy.constraints(context).requiredNetworkType)
        assertTrue(DownloadNetworkPolicy.constraints(context).requiresStorageNotLow())

        DownloadNetworkPolicy.setMeteredAllowed(context, true)
        assertTrue(DownloadNetworkPolicy.isMeteredAllowed(context))
        assertEquals(NetworkType.CONNECTED, DownloadNetworkPolicy.constraints(context).requiredNetworkType)
        DownloadNetworkPolicy.setMeteredAllowed(context, false)
    }
}
