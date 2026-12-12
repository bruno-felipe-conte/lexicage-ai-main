package com.example.data

import com.example.core.language.LanguageCatalog
import com.example.model.VariationItem
import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToInt

data class AnalyzedLemmaCandidate(
    val lemma: String,
    val pos: String,
    val translation: String,
    val textShare: Double,
    val globalUtility: Int,
    val priorityScore: Double,
    val tier: String,
    val cefrRoom: String,
    val exampleSentence: String,
    val clozeSentence: String,
    val variations: List<VariationItem>,
    val totalOccurrences: Int
)

data class TextAnalysisResult(
    val totalWords: Int,
    val candidates: List<AnalyzedLemmaCandidate>,
    val rejectedReason: String? = null
)

/**
 * Motor puro, determinístico e O(V) de análise lexical e lematização (ADR-0008).
 * - Rejeita arquivos binários/PDF brutos e dumps XML.
 * - Trata elisões e regras morfológicas configuradas no [LanguageCatalog].
 * - Evita falsos positivos de startsWith e pontua todos os candidatos antes dos top N.
 * - Nunca grava placeholders falsos ("termo: xyz") nem frases inventadas.
 */
object TextAnalyzer {

    /**
     * Detecta se o conteúdo bruto é binário/PDF bruto ou dump XML estrutural (ex.: window_dump.xml),
     * impedindo a ingestão de lixo ("false", "true", "node", "obj").
     */
    fun detectInvalidDocumentContent(rawText: String, fileName: String = ""): String? {
        val sample = rawText.take(2048)
        if (sample.isBlank()) return "Documento vazio."
        if (sample.startsWith("%PDF-")) {
            return "Arquivo PDF binário detectado. Converta para texto (.txt) ou cole o trecho no modal 'Colar Texto'."
        }
        val controlChars = sample.count { it.code < 32 && it != '\n' && it != '\r' && it != '\t' }
        if (controlChars > sample.length * 0.05) {
            return "Arquivo binário não suportado ($fileName)."
        }
        val trimmed = sample.trimStart()
        if (trimmed.startsWith("<?xml", ignoreCase = true) ||
            trimmed.contains("<hierarchy", ignoreCase = true) ||
            trimmed.contains("<node index=", ignoreCase = true)
        ) {
            return "Arquivo XML técnico/UI dump detectado e ignorado."
        }
        return null
    }

    /**
     * Remove prefixo de elisão configurado para [language] (ex.: apóstrofo antes do radical).
     */
    fun stripElision(token: String, language: String): String {
        val trimmed = token.trim()
        val pattern = LanguageCatalog.entryOrNull(language)?.elisionPrefixPattern
        val match = pattern?.matchEntire(trimmed)
        return if (match != null) {
            match.groupValues[1].lowercase(Locale.ROOT)
        } else {
            trimmed.lowercase(Locale.ROOT)
        }
    }

    /**
     * Resolve o lema de uma palavra sem falsos positivos de startsWith,
     * consultando as regras morfológicas de [language] no [LanguageCatalog].
     */
    fun resolveLemma(word: String, language: String = ""): String {
        val entry = LanguageCatalog.entryOrNull(language) ?: return word.trim().lowercase(Locale.ROOT)
        val cleaned = stripElision(word, entry.bcp47Code)
        entry.morphologyForms[cleaned]?.let { return it }
        return cleaned
    }

    /**
     * Analisa um texto em O(V), preservando frases originais, tratando elisões configuradas,
     * filtrando stopwords do idioma no [LanguageCatalog] e pontuando todos os lemas antes do corte Top N.
     */
    fun analyzeText(
        rawText: String,
        fileName: String = "",
        language: String = "",
        maxLemmas: Int = 25,
        knownMasteredLemmas: Set<String> = emptySet()
    ): TextAnalysisResult {
        detectInvalidDocumentContent(rawText, fileName)?.let { reason ->
            return TextAnalysisResult(totalWords = 0, candidates = emptyList(), rejectedReason = reason)
        }

        val entry = LanguageCatalog.entryOrNull(language)
        val resolvedLang = entry?.bcp47Code ?: language
        val stopwords = entry?.stopwords.orEmpty()

        // Mantém texto original com pontuação e apóstrofos para extrair frases reais intactas
        val dehyphenatedOriginal = rawText.replace(Regex("""(\p{L}+)-\s*\n\s*(\p{L}+)"""), "$1$2")
        val originalSentences = dehyphenatedOriginal
            .split(Regex("""(?<=[.!?])\s+|\n+"""))
            .map { it.trim() }
            .filter { it.length >= 4 }

        // Tokenização preservando apóstrofos internos para tratar elisões
        val rawTokens = Regex("""[\p{L}]+(?:['’][\p{L}]+)*""")
            .findAll(dehyphenatedOriginal)
            .map { it.value }
            .toList()

        val normalizedWords = rawTokens
            .map { token -> if (entry?.elisionPrefixPattern != null) stripElision(token, entry.bcp47Code) else token.lowercase(Locale.ROOT) }
            .filter { w ->
                w.length > 2 &&
                    w.all { it.isLetter() } &&
                    w !in stopwords
            }

        if (normalizedWords.isEmpty()) {
            return TextAnalysisResult(totalWords = 0, candidates = emptyList())
        }

        val totalWords = normalizedWords.size
        val wordFreq = HashMap<String, Int>(normalizedWords.size)
        for (w in normalizedWords) {
            wordFreq[w] = (wordFreq[w] ?: 0) + 1
        }

        // Agrupamento O(V) por lema resolvido
        val formsByLemma: Map<String, List<String>> = wordFreq.keys.groupBy { resolveLemma(it, resolvedLang) }
        val maxOccur = formsByLemma.values.maxOfOrNull { forms -> forms.sumOf { wordFreq[it] ?: 0 } } ?: 1
        val normalizedMastered = knownMasteredLemmas.map { it.lowercase(Locale.ROOT) }.toSet()

        val scoredCandidates = mutableListOf<AnalyzedLemmaCandidate>()

        for ((baseLemma, forms) in formsByLemma) {
            if (baseLemma in normalizedMastered) continue
            if (baseLemma in stopwords) continue

            val variations = forms
                .map { form -> VariationItem(form, wordFreq[form] ?: 1) }
                .sortedByDescending { it.count }
            val totalOccur = variations.sumOf { it.count }
            val share = ((totalOccur.toDouble() / totalWords) * 1000.0).roundToInt() / 10.0
            val globalUtility = estimateGlobalUtility(baseLemma, resolvedLang)
            val tier = if (globalUtility >= 50) "ESSENTIAL" else "NICHE"
            val cefrRoom = com.example.model.LemmaItem.computeCefrRoom(globalUtility)
            val normTextFreq = (totalOccur.toDouble() / maxOccur.coerceAtLeast(1)) * 100.0
            val priority = ((normTextFreq * 0.4) + (globalUtility * 0.6))
            val primaryForm = variations.first().form

            val sentence = findOriginalSentence(originalSentences, primaryForm, baseLemma)
            val cloze = if (sentence.isNotBlank()) {
                sentence.replace(Regex("""\b${Regex.escape(primaryForm)}\b""", RegexOption.IGNORE_CASE), "[...]")
            } else {
                ""
            }

            val translation = entry?.localDictionaryPt?.get(baseLemma).orEmpty()

            scoredCandidates.add(
                AnalyzedLemmaCandidate(
                    lemma = baseLemma,
                    pos = guessPos(baseLemma, resolvedLang),
                    translation = translation,
                    textShare = share.coerceAtLeast(0.1),
                    globalUtility = globalUtility,
                    priorityScore = (priority * 10.0).roundToInt() / 10.0,
                    tier = tier,
                    cefrRoom = cefrRoom,
                    exampleSentence = sentence,
                    clozeSentence = cloze,
                    variations = variations,
                    totalOccurrences = totalOccur
                )
            )
        }

        // Seleciona os Top N somente após pontuar TODOS os candidatos
        val topCandidates = scoredCandidates
            .sortedByDescending { it.priorityScore }
            .take(maxLemmas)

        return TextAnalysisResult(totalWords = totalWords, candidates = topCandidates)
    }

    fun estimateGlobalUtility(lemma: String, language: String = ""): Int {
        LanguageCatalog.entryOrNull(language)?.frequencyRank?.get(lemma.lowercase(Locale.ROOT))?.let { return it }
        // Fallback neutro B1/B2 conservador quando fora do ranking de frequência real
        return 45
    }

    fun guessPos(lemma: String, language: String = ""): String {
        return LanguageCatalog.guessPosFor(lemma, language)
    }

    private fun findOriginalSentence(sentences: List<String>, form: String, lemma: String): String {
        val formRegex = Regex("""(?i)(?:^|[^\p{L}])${Regex.escape(form)}(?:[^\p{L}]|$)""")
        sentences.firstOrNull { formRegex.containsMatchIn(it) }?.let { return it }
        val lemmaRegex = Regex("""(?i)(?:^|[^\p{L}])${Regex.escape(lemma)}(?:[^\p{L}]|$)""")
        return sentences.firstOrNull { lemmaRegex.containsMatchIn(it) }.orEmpty()
    }

    /**
     * Gera slug Unicode seguro (NFD + \p{L}\p{N}) preservando distinção em alfabetos não-latinos e acentos.
     */
    fun slugify(word: String): String {
        val clean = Normalizer.normalize(word.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("""\p{Mn}+"""), "")
            .replace(Regex("""[^\p{L}\p{N}]+"""), "_")
            .trim('_')
        return clean.ifBlank { word.hashCode().toUInt().toString(16) }
    }

    /**
     * Normaliza texto para comparação de fala/STT removendo acentos e pontuação com fronteira de palavra.
     */
    fun normalizeForBoundaryMatch(text: String): String {
        val stripped = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("""\p{Mn}+"""), "")
            .replace(Regex("""[^\p{L}\p{N}\s]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return " $stripped "
    }

    /**
     * Verifica correspondência exata por fronteira de palavra (ex.: "casa" NÃO casa com "casalinga").
     */
    fun matchesSpokenInput(spokenText: String, targetLemma: String, variations: List<VariationItem> = emptyList()): Boolean {
        if (spokenText.isBlank()) return false
        val paddedSpoken = normalizeForBoundaryMatch(spokenText)
        val paddedLemma = normalizeForBoundaryMatch(targetLemma)
        if (paddedLemma.length > 2 && paddedSpoken.contains(paddedLemma)) return true
        return variations.any { v ->
            val paddedVar = normalizeForBoundaryMatch(v.form)
            paddedVar.length > 2 && paddedSpoken.contains(paddedVar)
        }
    }

    /**
     * Escapa corretamente um campo CSV (delimitador ';', aspas duplas e quebras de linha -> <br>).
     */
    fun escapeCsvField(raw: String): String {
        val singleLine = raw.replace("\r\n", "<br>").replace("\n", "<br>").replace("\r", "<br>")
        return if (singleLine.contains(';') || singleLine.contains('"')) {
            "\"${singleLine.replace("\"", "\"\"")}\""
        } else {
            singleLine
        }
    }
}
