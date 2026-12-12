package com.example.data.llm

import android.util.Log
import com.example.BuildConfig
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import org.json.JSONException
import org.json.JSONObject

/**
 * Parser resiliente para a resposta estruturada do turno de conversação do Tutor LexiCage.
 * Suporta sinônimos de chaves geradas por diferentes modelos de LLM e garante que
 * o usuário final nunca veja código JSON cru na interface nem tenha falas sintéticas
 * injetadas no histórico em caso de falha de parse.
 */
object TutorTurnParser {

    private const val TAG = "TutorTurnParser"

    private val REPLY_CANDIDATE_KEYS = listOf(
        "reply",
        "reply_text",
        "response",
        "message",
        "text",
        "content",
        "chatResponse"
    ) + com.example.core.language.LanguageCatalog.extraReplyJsonKeys

    private val TRIVIAL_GLOSS_WORDS: Set<String>
        get() = com.example.core.language.LanguageCatalog.allTrivialGlossWords()

    private val STREAMING_KEY_REGEX by lazy {
        val keysPattern = REPLY_CANDIDATE_KEYS.joinToString("|") { Regex.escape(it) }
        Regex(
            """\"(?:$keysPattern)\"\s*:\s*\"""",
            RegexOption.IGNORE_CASE
        )
    }

    private val PUNCT_SYMBOL_REGEX = Regex("""[\p{P}\p{S}]""")
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val THINK_BLOCK_REGEX = Regex("""<think>[\s\S]*?</think>""", RegexOption.IGNORE_CASE)

    fun normalizeForComparison(text: String): String {
        return text.lowercase()
            .replace(PUNCT_SYMBOL_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
    }

    private fun JSONObject.str(vararg keys: String): String {
        for (k in keys) {
            if (!has(k) || isNull(k)) continue
            (opt(k) as? String)?.trim()
                ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                ?.let { return it }
        }
        return ""
    }

    /**
     * Extrai em tempo real o texto da resposta do tutor durante a transmissão em streaming.
     * Funciona tanto com JSON incompleto quanto com texto corrido, decodificando escapes
     * padrão e sequências Unicode (\uXXXX) sem exibir escapes incompletos.
     */
    fun extractStreamingReply(rawText: String): String {
        if (rawText.isBlank()) return ""

        var trimmed = rawText.replace(THINK_BLOCK_REGEX, "").trimStart()
        if (trimmed.startsWith("```json", ignoreCase = true)) {
            trimmed = trimmed.substring(7)
        } else if (trimmed.startsWith("```")) {
            trimmed = trimmed.substring(3)
        }
        trimmed = trimmed.trimStart()

        val match = STREAMING_KEY_REGEX.find(trimmed)
        if (match != null) {
            val startIndex = match.range.last + 1
            val sb = StringBuilder()
            var escaped = false
            var i = startIndex
            while (i < trimmed.length) {
                val c = trimmed[i]
                when {
                    escaped -> {
                        when (c) {
                            'n' -> sb.append('\n')
                            't' -> sb.append('\t')
                            'r' -> sb.append('\r')
                            '"', '\\', '/' -> sb.append(c)
                            'u' -> {
                                if (i + 4 >= trimmed.length) return sb.toString() // escape \uXXXX ainda incompleto
                                val code = trimmed.substring(i + 1, i + 5).toIntOrNull(16)
                                if (code != null) {
                                    sb.append(code.toChar())
                                    i += 4
                                } else {
                                    sb.append("\\u")
                                }
                            }
                            else -> sb.append('\\').append(c)
                        }
                        escaped = false
                    }
                    c == '\\' -> escaped = true
                    c == '"' -> break
                    else -> sb.append(c)
                }
                i++
            }
            return sb.toString()
        }

        // Se o texto não se parece com um bloco estruturado JSON/código
        if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) {
            return if (trimmed.endsWith("```")) trimmed.dropLast(3).trimEnd() else trimmed
        }

        // Se iniciou a abertura do JSON mas ainda não gerou a chave de resposta
        return ""
    }

    fun parse(
        rawOutput: String,
        candidateLemmasSent: List<String>,
        userInput: String = ""
    ): TutorTurnResult {
        if (rawOutput.isBlank()) {
            return TutorTurnResult(replyText = "", parseFailed = true)
        }

        val cleaned = repairJsonObject(rawOutput)
        val validCandidateSet = candidateLemmasSent.map { it.lowercase() }.toSet()

        return try {
            val json = runCatching { JSONObject(cleanJsonString(rawOutput)) }.getOrElse { JSONObject(cleaned) }

            val reply = extractReplyText(json, cleaned).trim()

            val replyTranslation = json.str(
                "reply_translation",
                "replyTranslation",
                "translation_pt",
                "translationPt",
                "traducao_pt",
                "traducao",
                "tradução",
                "translation"
            )

            val correctedText = json.str(
                "corrected_text",
                "correctedText",
                "userCorrection"
            )

            val hasFlag = (json.has("needs_correction") && !json.isNull("needs_correction")) ||
                (json.has("needsCorrection") && !json.isNull("needsCorrection"))
            val explicitNeedsCorrection = when {
                json.has("needs_correction") && !json.isNull("needs_correction") -> json.optBoolean("needs_correction", false)
                json.has("needsCorrection") && !json.isNull("needsCorrection") -> json.optBoolean("needsCorrection", false)
                else -> false
            }

            val differs = userInput.isNotBlank() &&
                normalizeForComparison(correctedText) != normalizeForComparison(userInput)
            val needsCorrection = correctedText.isNotBlank() && differs && (!hasFlag || explicitNeedsCorrection)

            // 1. Novas palavras / glossário: filtra triviais A1 e descarta glosas sem tradução
            val newWordsList = mutableListOf<BonusWordItem>()
            val newWordsArr = json.optJSONArray("new_words")
                ?: json.optJSONArray("newWords")
                ?: json.optJSONArray("bonusWords")
                ?: json.optJSONArray("bonus_words")
                ?: json.optJSONArray("word_glosses")
                ?: json.optJSONArray("wordGlosses")
                ?: json.optJSONArray("glossary")
                ?: json.optJSONArray("glossario")
                ?: json.optJSONArray("glossário")
                ?: json.optJSONArray("vocabulary")
                ?: json.optJSONArray("palavras")
            if (newWordsArr != null) {
                for (i in 0 until newWordsArr.length()) {
                    val item = newWordsArr.optJSONObject(i) ?: continue
                    val word = item.str("word", "termo", "palavra", "term", "expression", "phrase")
                    val trans = item.str(
                        "translation_pt",
                        "translationPt",
                        "traducao_pt",
                        "traducao",
                        "tradução",
                        "translation",
                        "meaning",
                        "pt",
                        "pt_br",
                        "significado"
                    )
                    if (word.isNotBlank() && trans.isNotBlank() && !TRIVIAL_GLOSS_WORDS.contains(word.lowercase())) {
                        newWordsList.add(BonusWordItem(word, trans))
                    }
                }
            }

            // 2. Vereditos de uso dos candidatos: só registra quando a chave booleana existe explicitamente
            val verdictsList = mutableListOf<TutorVerdict>()
            val verdictsArr = json.optJSONArray("verdicts")
                ?: json.optJSONArray("wordUseCheck")
                ?: json.optJSONArray("checks")
                ?: json.optJSONArray("evaluations")
            if (verdictsArr != null) {
                for (i in 0 until verdictsArr.length()) {
                    val item = verdictsArr.optJSONObject(i) ?: continue
                    val lemma = item.str("lemma", "word")
                    val hasCorrectKey = (item.has("correct") && !item.isNull("correct")) ||
                        (item.has("isCorrect") && !item.isNull("isCorrect"))
                    if (hasCorrectKey && lemma.isNotBlank() && validCandidateSet.contains(lemma.lowercase())) {
                        val correct = if (item.has("correct") && !item.isNull("correct")) {
                            item.optBoolean("correct", false)
                        } else {
                            item.optBoolean("isCorrect", false)
                        }
                        verdictsList.add(TutorVerdict(lemma, correct))
                    }
                }
            }

            // 3. Conselho de gramática (no máximo 1 por mensagem)
            val tipRaw = listOf("grammar_tip", "grammarTip", "main_tip", "mainTip", "grammarAdvice", "consiglioGrammaticale")
                .firstOrNull { json.has(it) && !json.isNull(it) }
                ?.let { json.opt(it) }
            val grammarAdvice = when (tipRaw) {
                is JSONObject -> parseAdviceObject(tipRaw, fallbackSnippet = userInput)
                is String -> tipRaw.trim()
                    .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                    ?.let {
                        GrammarAdvice(
                            rule = GrammarRule.ALTRO,
                            snippet = userInput.ifBlank { "Frase do turno" },
                            correction = correctedText,
                            explanationPt = it
                        )
                    }
                else -> null
            }

            val suggestedVocabList = mutableListOf<String>()
            val suggestedArr = json.optJSONArray("suggested_vocabulary") ?: json.optJSONArray("suggestedVocabulary")
            if (suggestedArr != null) {
                for (i in 0 until suggestedArr.length()) {
                    if (suggestedArr.isNull(i)) continue
                    val w = (suggestedArr.opt(i) as? String)?.trim().orEmpty()
                    if (w.isNotBlank() && !w.equals("null", ignoreCase = true) && !TRIVIAL_GLOSS_WORDS.contains(w.lowercase())) {
                        suggestedVocabList.add(w)
                    }
                }
            }

            val summary = json.str("summary", "currentTopic", "topic", "resumo")
                .takeIf { it.isNotBlank() }

            val usageFeedback = json.str(
                "usage_feedback",
                "usageFeedback",
                "dica",
                "tip",
                "feedback",
                "pedagogical_tip",
                "study_tip",
                "learning_tip"
            )

            TutorTurnResult(
                replyText = reply,
                replyTranslation = replyTranslation,
                correctedText = if (needsCorrection) correctedText else "",
                needsCorrection = needsCorrection,
                newWords = newWordsList,
                verdicts = verdictsList,
                grammarTip = grammarAdvice,
                rollingSummary = summary,
                suggestedVocabulary = suggestedVocabList.take(4),
                parseFailed = reply.isBlank(),
                usageFeedback = usageFeedback
            )
        } catch (e: JSONException) {
            if (BuildConfig.DEBUG) {
                runCatching {
                    Log.w(TAG, "JSONException no TutorTurnParser (prefixo): ${cleaned.take(120)}", e)
                }
            }
            val fallbackReply = sanitizeFallback(cleaned)
            AppErrorReporter.report(
                domain = ErrorDomain.LLM_CLOUD,
                code = if (fallbackReply.isBlank()) "ERR-LLM-JSON-UNRECOVERABLE" else "ERR-LLM-JSON-FALLBACK",
                operation = "TutorTurnParser.parse",
                throwable = e,
                userMessage = if (fallbackReply.isBlank()) {
                    "O modelo retornou JSON truncado ou inválido sem resposta legível."
                } else {
                    "JSON incompleto recuperado parcialmente via streaming fallback."
                },
                severity = if (fallbackReply.isBlank()) ErrorSeverity.ERROR else ErrorSeverity.WARN,
                metadata = mapOf("rawPrefix" to cleaned.take(80))
            )
            TutorTurnResult(
                replyText = fallbackReply,
                newWords = emptyList(),
                verdicts = emptyList(),
                grammarTip = null,
                rollingSummary = null,
                parseFailed = fallbackReply.isBlank()
            )
        }
    }

    private fun parseAdviceObject(grammarObj: JSONObject, fallbackSnippet: String = ""): GrammarAdvice? {
        val ruleCode = grammarObj.str("rule", "regola")
        val snippet = grammarObj.str("snippet", "trecho", "userText")
        val correction = grammarObj.str("correction", "correzione", "correcao")
        val explanation = grammarObj.str("explanation_pt", "explanationPt", "explanation", "spiegazione", "explicacao", "dica")
        return if (explanation.isNotBlank() || correction.isNotBlank()) {
            GrammarAdvice(
                rule = GrammarRule.fromString(ruleCode),
                snippet = snippet.ifBlank { fallbackSnippet.ifBlank { "Dica do turno" } },
                correction = correction,
                explanationPt = explanation
            )
        } else null
    }

    private fun extractReplyText(json: JSONObject, cleanedFallback: String): String {
        for (key in REPLY_CANDIDATE_KEYS) {
            val candidate = json.str(key)
            if (candidate.isNotBlank() && !candidate.startsWith("{") && !candidate.startsWith("[")) {
                return candidate
            }
        }
        val msgObj = json.optJSONObject("message") ?: json.optJSONObject("response")
        if (msgObj != null) {
            for (key in REPLY_CANDIDATE_KEYS) {
                val candidate = msgObj.str(key)
                if (candidate.isNotBlank() && !candidate.startsWith("{") && !candidate.startsWith("[")) {
                    return candidate
                }
            }
        }
        return ""
    }

    private fun cleanJsonString(raw: String): String {
        var trimmed = raw.replace(THINK_BLOCK_REGEX, "").trim()
        if (trimmed.startsWith("```json", ignoreCase = true)) {
            trimmed = trimmed.substring(7)
        } else if (trimmed.startsWith("```")) {
            trimmed = trimmed.substring(3)
        }
        if (trimmed.endsWith("```")) {
            trimmed = trimmed.substring(0, trimmed.length - 3)
        }
        trimmed = trimmed.trim()
        val firstBrace = trimmed.indexOf('{')
        val lastBrace = trimmed.lastIndexOf('}')
        if (firstBrace != -1 && lastBrace != -1 && lastBrace > firstBrace) {
            return trimmed.substring(firstBrace, lastBrace + 1).trim()
        }
        return trimmed
    }

    /**
     * Repara de forma linear (O(n)) respostas JSON da LLM com ruído, comentários `//`,
     * vírgulas finais sobrando (trailing commas) ou truncamento no meio de strings/estruturas.
     */
    internal fun repairJsonObject(raw: String): String {
        val maxLen = 64 * 1024
        val bounded = if (raw.length > maxLen) raw.take(maxLen) else raw
        var stripped = bounded.replace(THINK_BLOCK_REGEX, "").trim()
        if (stripped.startsWith("```json", ignoreCase = true)) {
            stripped = stripped.substring(7)
        } else if (stripped.startsWith("```")) {
            stripped = stripped.substring(3)
        }
        val endFence = stripped.lastIndexOf("```")
        if (endFence > 0 && stripped.substring(endFence).trim() == "```") {
            stripped = stripped.substring(0, endFence)
        }
        stripped = stripped.trim()
        val firstBrace = stripped.indexOf('{')
        if (firstBrace < 0) return stripped
        stripped = stripped.substring(firstBrace)

        // 1) Remove comentários `//...` fora de strings (scan linear sem backtracking)
        val noComments = StringBuilder(stripped.length)
        var inStr = false
        var esc = false
        var idx = 0
        while (idx < stripped.length) {
            val ch = stripped[idx]
            when {
                inStr -> {
                    noComments.append(ch)
                    if (esc) {
                        esc = false
                    } else if (ch == '\\') {
                        esc = true
                    } else if (ch == '"') {
                        inStr = false
                    }
                }
                ch == '"' -> {
                    inStr = true
                    noComments.append(ch)
                }
                ch == '/' && idx + 1 < stripped.length && stripped[idx + 1] == '/' -> {
                    idx += 2
                    while (idx < stripped.length && stripped[idx] != '\n') idx++
                    continue
                }
                else -> noComments.append(ch)
            }
            idx++
        }

        // 2) Remove trailing commas antes de `}` ou `]` fora de strings
        val source = noComments.toString()
        val noTrailingCommas = StringBuilder(source.length)
        inStr = false
        esc = false
        for (i in source.indices) {
            val ch = source[i]
            if (inStr) {
                noTrailingCommas.append(ch)
                if (esc) esc = false
                else if (ch == '\\') esc = true
                else if (ch == '"') inStr = false
            } else if (ch == '"') {
                inStr = true
                noTrailingCommas.append(ch)
            } else if (ch == ',') {
                var j = i + 1
                while (j < source.length && source[j].isWhitespace()) j++
                if (j < source.length && (source[j] == '}' || source[j] == ']')) {
                    continue
                }
                noTrailingCommas.append(ch)
            } else {
                noTrailingCommas.append(ch)
            }
        }

        val pass1 = noTrailingCommas.toString().trim()
        if (runCatching { JSONObject(pass1) }.isSuccess) {
            return pass1
        }

        // 3) Fecha strings/estruturas truncadas de forma determinística
        return closeTruncatedJson(pass1)
    }

    private fun closeTruncatedJson(input: String): String {
        val out = StringBuilder(input.length + 16)
        val stack = ArrayDeque<Char>()
        // Para cada `{` aberto, rastreia se aguardamos ':' após chave
        var inStr = false
        var esc = false
        var lastSignificantOutOfStr = '\u0000'
        var lastObjectCommaIndex = -1
        var currentObjExpectingColon = false
        var currentObjExpectingKey = false

        for (ch in input) {
            out.append(ch)
            if (inStr) {
                if (esc) {
                    esc = false
                } else if (ch == '\\') {
                    esc = true
                } else if (ch == '"') {
                    inStr = false
                    if (stack.lastOrNull() == '{' && currentObjExpectingKey) {
                        currentObjExpectingKey = false
                        currentObjExpectingColon = true
                    }
                }
            } else {
                when (ch) {
                    '"' -> inStr = true
                    '{' -> {
                        stack.addLast('{')
                        currentObjExpectingKey = true
                        currentObjExpectingColon = false
                        lastSignificantOutOfStr = ch
                    }
                    '[' -> {
                        stack.addLast('[')
                        currentObjExpectingKey = false
                        currentObjExpectingColon = false
                        lastSignificantOutOfStr = ch
                    }
                    '}' -> {
                        if (stack.lastOrNull() == '{') stack.removeLast()
                        currentObjExpectingKey = false
                        currentObjExpectingColon = false
                        lastSignificantOutOfStr = ch
                    }
                    ']' -> {
                        if (stack.lastOrNull() == '[') stack.removeLast()
                        currentObjExpectingKey = false
                        currentObjExpectingColon = false
                        lastSignificantOutOfStr = ch
                    }
                    ':' -> {
                        currentObjExpectingColon = false
                        currentObjExpectingKey = false
                        lastSignificantOutOfStr = ch
                    }
                    ',' -> {
                        if (stack.lastOrNull() == '{') {
                            currentObjExpectingKey = true
                            currentObjExpectingColon = false
                            lastObjectCommaIndex = out.length - 1
                        }
                        lastSignificantOutOfStr = ch
                    }
                    else -> if (!ch.isWhitespace()) {
                        lastSignificantOutOfStr = ch
                        if (stack.lastOrNull() == '{') currentObjExpectingColon = false
                    }
                }
            }
        }

        // Remove barra invertida pendente no fim de string aberta e fecha aspas
        if (inStr) {
            if (esc && out.isNotEmpty() && out.last() == '\\') {
                out.deleteCharAt(out.length - 1)
            }
            out.append('"')
            if (stack.lastOrNull() == '{' && currentObjExpectingKey) {
                currentObjExpectingKey = false
                currentObjExpectingColon = true
            }
        }

        // Se estávamos dentro de objeto `{` e uma chave acabou sem `:`, descarta o fragmento após a última `,`
        if (stack.lastOrNull() == '{' && currentObjExpectingColon && lastObjectCommaIndex >= 0) {
            out.setLength(lastObjectCommaIndex)
            lastSignificantOutOfStr = out.toString().trimEnd().lastOrNull() ?: '\u0000'
        } else {
            // Trim whitespace e vírgula pendente no fim
            while (out.isNotEmpty() && out.last().isWhitespace()) {
                out.deleteCharAt(out.length - 1)
            }
            if (out.isNotEmpty() && out.last() == ',') {
                out.deleteCharAt(out.length - 1)
                while (out.isNotEmpty() && out.last().isWhitespace()) {
                    out.deleteCharAt(out.length - 1)
                }
            }
            if (out.isNotEmpty() && out.last() == ':') {
                out.append("null")
            }
        }

        while (stack.isNotEmpty()) {
            val open = stack.removeLast()
            out.append(if (open == '{') '}' else ']')
        }
        return out.toString()
    }

    private fun sanitizeFallback(raw: String): String {
        return extractStreamingReply(raw).trim()
    }
}
