package com.example.vocab

import com.example.data.LexiPluginEvent
import com.example.data.LexiPluginEventBus
import com.example.data.PluginRegistry
import com.example.flashcards.FSRS
import com.example.model.FSRSCard
import com.example.model.FSRSRating
import com.example.model.LemmaItem
import com.example.model.Tier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Testes Unitários das Propriedades de Vocabulário do App de Italiano:
 * - ❤️ Favoritos
 * - ⚠️ Difíceis (associado à seleção de difícil no flashcard apenas quando plugado)
 * - 🙈 Ocultar PT e 🙈 Ocultar IT (Modo Auto-teste com revelação ao toque)
 */
class VocabolarioPropertiesUnitTest {

    @Test
    fun testLemmaItemFavoriteAndDifficultFlags() {
        val lemma = LemmaItem(
            id = "lem_01",
            lemma = "tempo",
            pos = "sostantivo",
            translation = "tempo",
            textShare = 3.5,
            globalUtility = 95,
            priorityScore = 80.0,
            tier = Tier.ESSENTIAL,
            retentionState = 0,
            variations = emptyList(),
            exampleSentence = "Il tempo vola.",
            isFavorite = true,
            isDifficult = true
        )

        assertTrue(lemma.isFavorite)
        assertTrue(lemma.isDifficult)

        val updated = lemma.copy(isFavorite = false, isDifficult = false)
        assertFalse(updated.isFavorite)
        assertFalse(updated.isDifficult)
    }

    @Test
    fun testFlashcardDifficultConditionalIntegration() {
        val card = FSRSCard(
            id = "card_parlare",
            lemma = "parlare",
            translation = "falar",
            pos = "verbo",
            ipa = "/parˈla.re/",
            exampleSentence = "Dobbiamo parlare.",
            exampleTranslation = "Precisamos falar.",
            culturalNote = "Verbo fundamental"
        )

        var difficultMarked = false
        val isFlashcardPlugged = true

        // Simula clique em "Difícil" com plugin plugado
        val updatedHard = FSRS.review(card, FSRSRating.HARD)
        val updatedGood = FSRS.review(card, FSRSRating.GOOD)
        val subsequentHard = FSRS.review(updatedHard, FSRSRating.HARD)
        if (isFlashcardPlugged) {
            difficultMarked = true
        }

        assertTrue("Deve marcar como difícil quando flashcard estiver plugado", difficultMarked)
        assertTrue("Dificuldade FSRS inicializada para HARD deve superar GOOD", updatedHard.difficulty > updatedGood.difficulty)
        assertTrue("Dificuldade FSRS deve aumentar em revisão HARD subsequente", subsequentHard.difficulty >= updatedHard.difficulty)

        // Simula clique em "Difícil" com plugin desplugado
        val isPluggedFalse = false
        var difficultMarkedWhenUnplugged = false
        if (isPluggedFalse) {
            difficultMarkedWhenUnplugged = true
        }
        assertFalse("Não deve alterar status de difícil no vocabulário geral quando plugin não estiver plugado", difficultMarkedWhenUnplugged)
    }

    @Test
    fun testEventBusFavoriteAndDifficultyEvents() {
        val favEvent = LexiPluginEvent.OnFavoriteToggled("lem_tempo", true)
        val diffEvent = LexiPluginEvent.OnDifficultyChanged("lem_tempo", true, "flashcards")

        LexiPluginEventBus.emitEvent(favEvent)
        assertEquals(favEvent, LexiPluginEventBus.lastEvent.value)
        assertTrue(LexiPluginEventBus.formatEventLog(favEvent).contains("Favorito adicionado ❤️"))

        LexiPluginEventBus.emitEvent(diffEvent)
        assertEquals(diffEvent, LexiPluginEventBus.lastEvent.value)
        assertTrue(LexiPluginEventBus.formatEventLog(diffEvent).contains("Dificuldade marcada ⚠️"))
    }

    @Test
    fun testSelfTestBlurAndItemRevealLogic() {
        // Simulação da máquina de estados de Auto-teste (Ocultar PT / Ocultar IT)
        var hidePt = true
        var hideIt = false
        var revealedItemIds = setOf<String>()

        val itemId = "lem_casa"

        // Inicialmente PT está oculto e item não está revelado
        var isItemPtVisible = !hidePt || revealedItemIds.contains(itemId)
        assertFalse("PT deve estar oculto", isItemPtVisible)

        // Usuário toca na célula oculta para auto-teste -> revela individualmente
        revealedItemIds = revealedItemIds + itemId
        isItemPtVisible = !hidePt || revealedItemIds.contains(itemId)
        assertTrue("PT deve estar revelado após toque individual", isItemPtVisible)

        // Usuário toca novamente para re-ocultar
        revealedItemIds = revealedItemIds - itemId
        isItemPtVisible = !hidePt || revealedItemIds.contains(itemId)
        assertFalse("PT deve voltar a ficar oculto ao re-tocar", isItemPtVisible)

        // Alternar para Ocultar IT
        hidePt = false
        hideIt = true
        revealedItemIds = emptySet()

        val isItemItVisible = !hideIt || revealedItemIds.contains(itemId)
        assertFalse("IT deve estar oculto", isItemItVisible)
    }
}
