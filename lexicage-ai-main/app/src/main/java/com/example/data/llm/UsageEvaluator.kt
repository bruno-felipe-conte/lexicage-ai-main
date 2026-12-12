package com.example.data.llm

import java.text.Normalizer
import java.util.Locale
import java.util.TimeZone

/**
 * UsageEvaluator
 * Avaliador local, leve e de custo zero em tokens para detecção de uso autêntico de vocabulário
 * na mensagem do estudante.
 */
object UsageEvaluator {

    private val PUNCTUATION_AND_SYMBOLS_REGEX = Regex("""[\p{P}\p{S}]""")
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val DIACRITICS_REGEX = Regex("""\p{Mn}+""")

    /**
     * Calcula o dia epoch civil no fuso horário local do dispositivo.
     */
    fun currentEpochDay(timestamp: Long = System.currentTimeMillis()): Long {
        val offset = TimeZone.getDefault().getOffset(timestamp)
        return (timestamp + offset) / 86_400_000L
    }

    internal fun normalizeForDetection(text: String): String {
        val lower = text.lowercase(Locale.ROOT)
        val decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(decomposed, "")
    }

    /**
     * Constrói índice invertido forma normalizada (sem diacríticos) -> conjunto de lemas canônicos
     * para consulta O(tokens) em mensagens de chat.
     */
    fun buildInvertedIndex(lemmaToFormsMap: Map<String, List<String>>): Map<String, Set<String>> {
        if (lemmaToFormsMap.isEmpty()) return emptyMap()
        val index = HashMap<String, MutableSet<String>>(lemmaToFormsMap.size * 2)
        for ((lemma, forms) in lemmaToFormsMap) {
            val lemmaKey = normalizeForDetection(lemma).trim()
            if (lemmaKey.isNotEmpty()) {
                index.getOrPut(lemmaKey) { linkedSetOf() }.add(lemma)
            }
            for (form in forms) {
                val formKey = normalizeForDetection(form).trim()
                if (formKey.isNotEmpty()) {
                    index.getOrPut(formKey) { linkedSetOf() }.add(lemma)
                }
            }
        }
        return index
    }

    /**
     * Detecta localmente quais lemas (do vocabulário do aluno ou dos documentos) foram
     * acionados na mensagem do usuário, usando fronteira de palavras Unicode e comparação
     * tolerante a diacríticos (ex: "perche" aciona "perché"; "l’amico" aciona "amico").
     */
    fun detectLemmaCandidates(
        userText: String,
        lemmaToFormsMap: Map<String, List<String>>
    ): List<String> {
        if (userText.isBlank() || lemmaToFormsMap.isEmpty()) return emptyList()
        return detectLemmaCandidatesWithIndex(userText, buildInvertedIndex(lemmaToFormsMap))
    }

    /**
     * Variante O(tokens) utilizando índice invertido pré-construído via [buildInvertedIndex].
     */
    fun detectLemmaCandidatesWithIndex(
        userText: String,
        invertedIndex: Map<String, Set<String>>
    ): List<String> {
        if (userText.isBlank() || invertedIndex.isEmpty()) return emptyList()

        val tokens = tokenize(userText, minLength = 1, stripDiacritics = true)
        if (tokens.isEmpty()) return emptyList()

        val detected = linkedSetOf<String>()
        for (token in tokens) {
            invertedIndex[token]?.let { detected.addAll(it) }
        }
        return detected.toList()
    }

    /**
     * Detecta se o usuário está apenas papagaiando/copiando a resposta imediatamente anterior da IA
     * (sobreposição >= 80% das palavras), evitando que repetições passivas inflem o contador.
     */
    fun isEchoOrParrot(userText: String, lastAiText: String?): Boolean {
        if (lastAiText.isNullOrBlank() || userText.isBlank()) return false

        val userTokens = extractWordTokens(userText)
        if (userTokens.size < 3) return false // Frases ultracurtas como "sì, grazie" não caracterizam trapaça

        val aiTokens = extractWordTokens(lastAiText)
        if (aiTokens.isEmpty()) return false

        val overlap = userTokens.count { aiTokens.contains(it) }
        val ratio = overlap.toFloat() / userTokens.size.toFloat()

        return ratio >= 0.80f
    }

    private fun extractWordTokens(text: String): Set<String> {
        return tokenize(text, minLength = 3, stripDiacritics = true)
    }

    private fun tokenize(text: String, minLength: Int, stripDiacritics: Boolean): Set<String> {
        val base = if (stripDiacritics) normalizeForDetection(text) else text.lowercase(Locale.ROOT)
        return PUNCTUATION_AND_SYMBOLS_REGEX.replace(base, " ")
            .split(WHITESPACE_REGEX)
            .filter { it.length >= minLength }
            .toSet()
    }
}
