package com.example

import com.example.data.TextAnalyzer
import com.example.flashcards.FSRS
import com.example.model.FSRSCard
import com.example.model.FSRSRating
import com.example.model.VariationItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class FsrsAndTextAnalyzerUnitTest {

    private fun newCard(): FSRSCard = FSRSCard(
        id = "c1",
        lemma = "andare",
        translation = "ir",
        pos = "Verbo",
        ipa = "",
        exampleSentence = "Vado a casa.",
        exampleTranslation = "Vou para casa.",
        culturalNote = "",
        stability = 0.0,
        difficulty = 5.0,
        reps = 0,
        lapses = 0,
        lastReview = 0L,
        nextReview = 0L
    )

    @Test
    fun fsrs_firstReviewAgain_usesInitStabilityW0NotMinStability() {
        val now = 1_700_000_000_000L
        val reviewed = FSRS.review(newCard(), FSRSRating.AGAIN, now = now)
        assertEquals(FSRS.initStability(1), reviewed.stability, 1e-6)
        assertTrue("Stability inicial no primeiro Errei deve ser w[0] (~0.4872), não 0.1", reviewed.stability > 0.4)
        assertEquals(1, reviewed.reps)
        assertEquals(1, reviewed.lapses)
        assertEquals(now + FSRS.LAPSE_RETRY_DELAY_MS, reviewed.nextReview)
        assertEquals(1, FSRS.deriveRetentionState(reviewed.reps, reviewed.stability))
    }

    @Test
    fun fsrs_nextRecallStability_multipliesByS() {
        val s = 10.0
        val nextS = FSRS.nextRecallStability(difficulty = 5.0, stability = s, retrievability = 0.9, rating = 3)
        // S' = S * (1 + growth): para S=10, D=5, R=0.9, GOOD, o fator multiplicativo eleva S significativamente (> 20)
        assertTrue("Esperado crescimento multiplicativo S*(1+growth) > 20.0, obtido: $nextS", nextS > 20.0)
    }

    @Test
    fun fsrs_nextForgetStability_usesOfficialLapseFormulaAndBoundedByS() {
        val s = 15.0
        val forgotten = FSRS.nextForgetStability(difficulty = 5.0, stability = s, retrievability = 0.85)
        assertTrue("Estabilidade pós-lapso deve ser menor que S", forgotten < s)
        assertTrue("Estabilidade pós-lapso deve respeitar MIN_STABILITY", forgotten >= FSRS.MIN_STABILITY)
        // Não deve ser o atalho antigo s * 0.5 (7.5)
        assertNotEquals(s * 0.5, forgotten, 0.05)
    }

    @Test
    fun fsrs_review_preservesDoublePrecisionWithoutRoundingDrift() {
        val now = 1_700_000_000_000L
        val first = FSRS.review(newCard(), FSRSRating.GOOD, now = now)
        // w[2] = 3.7145 não deve ser truncado para 3.7
        assertEquals(FSRS.initStability(3), first.stability, 1e-6)
        assertTrue("Precisão Double deve ser mantida sem arredondar para 1 casa", kotlin.math.abs(first.stability - 3.7) > 0.001)
    }

    @Test
    fun fsrs_computeNextDueAt_alignsToLocal4AM() {
        val tz = TimeZone.getTimeZone("America/Sao_Paulo")
        val cal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.NOVEMBER, 23, 15, 47, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dueAt = FSRS.computeNextDueAt(now = cal.timeInMillis, intervalDays = 3, isLapse = false, timeZone = tz)
        val resultCal = Calendar.getInstance(tz).apply { timeInMillis = dueAt }
        assertEquals(26, resultCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(4, resultCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, resultCal.get(Calendar.MINUTE))
    }

    @Test
    fun fsrs_deriveRetentionState_unifiedScale0To3() {
        assertEquals(0, FSRS.deriveRetentionState(reps = 0, stability = 0.0))
        assertEquals(1, FSRS.deriveRetentionState(reps = 1, stability = 1.4))
        assertEquals(2, FSRS.deriveRetentionState(reps = 2, stability = 7.5))
        assertEquals(3, FSRS.deriveRetentionState(reps = 4, stability = 25.0))
    }

    @Test
    fun textAnalyzer_handlesElisionsStopwordsAndNoFalseStartsWith() {
        val text = """
            L'odore del vento saliva sulla faccia dell'uomo vicino al parlamento.
            La vedova aveva un sapore amaro mentre andava e vedeva il salone.
        """.trimIndent()

        val result = TextAnalyzer.analyzeText(text, fileName = "capitolo.txt", language = "it")
        assertNull(result.rejectedReason)

        val lemmas = result.candidates.map { it.lemma }.toSet()
        // Elisões tratadas sem gerar "dell", "sull"
        assertFalse(lemmas.contains("dell"))
        assertFalse(lemmas.contains("sull"))
        assertTrue("dell'uomo deve virar 'uomo'", lemmas.contains("uomo"))
        assertTrue("L'odore deve virar 'odore'", lemmas.contains("odore"))

        // Sem falsos positivos de startsWith
        assertTrue("faccia NÃO deve virar fare", lemmas.contains("faccia"))
        assertTrue("vento NÃO deve virar venire", lemmas.contains("vento"))
        assertTrue("sapore NÃO deve virar sapere", lemmas.contains("sapore"))
        assertTrue("vedova NÃO deve virar vedere", lemmas.contains("vedova"))
        assertTrue("parlamento NÃO deve virar parlare", lemmas.contains("parlamento"))

        // Verbos irregulares conjugados resolvidos corretamente
        assertTrue("andava deve virar andare", lemmas.contains("andare"))
        assertTrue("vedeva deve virar vedere", lemmas.contains("vedere"))

        // Nenhum placeholder "termo: xyz" nem frase inventada
        result.candidates.forEach { cand ->
            assertFalse("Não deve conter placeholder 'termo:'", cand.translation.startsWith("termo:"))
            assertFalse("Não deve conter frase inventada", cand.exampleSentence.contains("Nel palazzo regnava il silenzio"))
        }
    }

    @Test
    fun textAnalyzer_rejectsBinaryPdfAndXmlDump() {
        val pdfRes = TextAnalyzer.analyzeText("%PDF-1.7\n1 0 obj << /Type /Catalog >>", fileName = "livro.pdf")
        assertNotNull(pdfRes.rejectedReason)
        assertTrue(pdfRes.candidates.isEmpty())

        val xmlRes = TextAnalyzer.analyzeText("<?xml version=\"1.0\"?><hierarchy><node index=\"0\" text=\"false\"/></hierarchy>", fileName = "window_dump.xml")
        assertNotNull(xmlRes.rejectedReason)
        assertTrue(xmlRes.candidates.isEmpty())
    }

    @Test
    fun textAnalyzer_matchesSpokenInput_respectsWordBoundariesAndAccents() {
        assertFalse("casa NÃO deve casar com casalinga", TextAnalyzer.matchesSpokenInput("Una casalinga felice", "casa"))
        assertFalse("tempo NÃO deve casar com contemporaneo", TextAnalyzer.matchesSpokenInput("Arte contemporaneo", "tempo"))
        assertTrue("casa deve casar como palavra isolada", TextAnalyzer.matchesSpokenInput("Torno a casa presto.", "casa"))
        assertTrue("buon giorno deve casar como expressão", TextAnalyzer.matchesSpokenInput("Un buon giorno a tutti", "buon giorno"))
        assertTrue(
            "variação deve casar com normalização de acento",
            TextAnalyzer.matchesSpokenInput("Lui parlo molto bene", "parlare", listOf(VariationItem("parlò", 2)))
        )
    }

    @Test
    fun textAnalyzer_slugifyAndEscapeCsv() {
        assertEquals("perche", TextAnalyzer.slugify("perché"))
        assertEquals("日本語", TextAnalyzer.slugify("日本語"))
        assertEquals("\"a;b<br>\"\"c\"\"\"", TextAnalyzer.escapeCsvField("a;b\n\"c\""))
    }
}
