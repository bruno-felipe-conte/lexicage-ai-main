package com.example.data.intent

import androidx.compose.runtime.Immutable
import com.example.data.PluginRegistry
import com.example.data.language.LanguageDetector
import java.text.Normalizer
import java.util.Locale

@Immutable
data class ChatPluginIntent(
    val pluginId: String,
    val labelPt: String,
    val confidence: Float,
    val topic: String? = null,
    val words: List<String> = emptyList()
)

object ChatIntentDetector {
    const val MIN_CONFIDENCE = 0.6f

    private val requestVerbRegex = Regex(
        """\b(faz|faca|fazer|cria|crie|criar|gera|gere|gerar|monta|monte|montar|quero|queria|pode|poderia|me da|me mostra|mostra|mostre|abre|abra|abrir|vamos|bora|praticar|treinar|inicia|inicie|make|create|generate|build|open|quiero|haz|crea|abre|fammi|crea|apri|fais|cree|ouvre)\b"""
    )

    private val tutorQuestionRegex = Regex(
        """\b(o que e|o que significa|como se diz|significa|qual a diferenca|por que|como funciona)\b"""
    )

    private val pastNarrativeRegex = Regex(
        """\b(ontem|anteontem|semana passada|fiz|criei|joguei|estudei|usei|abri|gostei)\b"""
    )

    private data class ObjectRule(
        val regex: Regex,
        val pluginId: String,
        val defaultLabel: String
    )

    private val objectRules = listOf(
        ObjectRule(
            Regex("""\b(flashcards?|flash cards?|cartoes|cartao|revisao espacada|srs|anki)\b"""),
            PluginRegistry.PLUGIN_FLASHCARDS,
            "Abrir Flashcards com as palavras desta conversa"
        ),
        ObjectRule(
            Regex("""\b(roleplay|role play|simulacao|simular|encenar|cenario|conversa (no|na|nos|nas|em|sobre)\s+\p{L}+)\b"""),
            PluginRegistry.PLUGIN_SOCRATIC_CAGE,
            "Abrir Roleplay Socrático"
        ),
        ObjectRule(
            Regex("""\b(historias?|contos?|microcontos?|narrativas?|storytelling)\b"""),
            PluginRegistry.PLUGIN_GRADED_STORY,
            "Abrir Contos Graduados com seu vocabulário"
        ),
        ObjectRule(
            Regex("""\b(dialogos?)\b"""),
            PluginRegistry.PLUGIN_DIALOGHI,
            "Abrir Diálogos Contextuais"
        ),
        ObjectRule(
            Regex("""\b(vocabulario|lista de palavras|explorar palavras|dicionario)\b"""),
            PluginRegistry.PLUGIN_VOCABOLARIO,
            "Abrir Explorador de Vocabulário"
        ),
        ObjectRule(
            Regex("""\b(imitar|imitacao|copiar o estilo|sombra)\b"""),
            PluginRegistry.PLUGIN_IMITAZIONE,
            "Abrir Sombra & Imitação de Pronúncia"
        ),
        ObjectRule(
            Regex("""\b(shadowing|prosodia|geminacao|repetir em voz|repetir falando|treinar pronuncia|pronuncia)\b"""),
            PluginRegistry.PLUGIN_SHADOWING_LAB,
            "Abrir Laboratório de Prosódia & Shadowing"
        ),
        ObjectRule(
            Regex("""\b(artigos?|noticias?|ler um texto|ler algum texto|ler um artigo)\b"""),
            PluginRegistry.PLUGIN_ITALIAN_READER,
            "Abrir Leitor de Artigos Curados"
        ),
        ObjectRule(
            Regex("""\b(musicas?|letras?|karaoke|lirico)\b"""),
            PluginRegistry.PLUGIN_LYRIC_SYNC,
            "Abrir Karaokê & Sincronizador Lírico"
        )
    )

    private val quotedWordRegex = Regex("""['"“”‘’]([^'"“”‘’]{1,40})['"“”‘’]""")
    private val afterWordsClauseRegex = Regex(
        """\b(?:com as palavras|usando as palavras|com os termos|usando)\s+(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val topicRegex = Regex(
        """\b(?:no|na|nos|nas|em|num|numa|sobre)\s+(?:o\s+|a\s+|os\s+|as\s+|um\s+|uma\s+)?([a-zA-ZÀ-ÿ][a-zA-ZÀ-ÿ0-9\s-]{1,36}?)(?=\s+(?:com|usando|por favor)\b|[,.!?]|$)""",
        RegexOption.IGNORE_CASE
    )

    /** Retorna null quando a frase é conversa normal. Puro, offline, < 1 ms. */
    fun detect(text: String, @Suppress("UNUSED_PARAMETER") uiLanguage: String = "pt"): ChatPluginIntent? {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > 260) return null

        val norm = normalizeForMatching(trimmed)
        val wordList = norm.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (wordList.isEmpty()) return null

        if (trimmed.endsWith("?") && tutorQuestionRegex.containsMatchIn(norm)) return null

        if (wordList.size > 15) {
            val langRes = LanguageDetector.detect(trimmed)
            if (!langRes.isLowConfidence && langRes.isoCode != "und" &&
                !langRes.isoCode.substringBefore('-').equals("pt", ignoreCase = true)
            ) {
                return null
            }
        }

        val hasRequestVerb = requestVerbRegex.containsMatchIn(norm)
        if (!hasRequestVerb && pastNarrativeRegex.containsMatchIn(norm)) return null
        if (pastNarrativeRegex.containsMatchIn(norm) && !Regex("""\b(quero|queria|pode|poderia|faz|faca|cria|crie|abre|abra|vamos|bora|gera|gere)\b""").containsMatchIn(norm)) {
            return null
        }

        val matchedRule = objectRules.firstOrNull { it.regex.containsMatchIn(norm) } ?: return null
        val objMatch = matchedRule.regex.find(norm)!!

        val confidence: Float = if (hasRequestVerb) {
            val verbMatch = requestVerbRegex.find(norm)!!
            val between = if (verbMatch.range.first <= objMatch.range.first) {
                norm.substring(verbMatch.range.first, objMatch.range.last + 1)
            } else {
                norm.substring(objMatch.range.first, verbMatch.range.last + 1)
            }
            val wordsBetween = between.trim().split(Regex("\\s+")).size
            if (wordsBetween <= 13) 0.9f else return null
        } else if (wordList.size <= 6) {
            0.7f
        } else {
            return null
        }

        val words = extractWords(trimmed)
        val topic = if (matchedRule.pluginId == PluginRegistry.PLUGIN_SOCRATIC_CAGE ||
            matchedRule.pluginId == PluginRegistry.PLUGIN_DIALOGHI ||
            matchedRule.pluginId == PluginRegistry.PLUGIN_GRADED_STORY
        ) {
            extractTopic(trimmed)
        } else {
            null
        }

        val label = if (matchedRule.pluginId == PluginRegistry.PLUGIN_SOCRATIC_CAGE && !topic.isNullOrBlank()) {
            "Abrir Roleplay Socrático: $topic"
        } else {
            matchedRule.defaultLabel
        }

        return ChatPluginIntent(
            pluginId = matchedRule.pluginId,
            labelPt = label,
            confidence = confidence,
            topic = topic,
            words = words
        )
    }

    private fun normalizeForMatching(raw: String): String {
        val decomposed = Normalizer.normalize(raw.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9\\s?!'\"]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun extractWords(raw: String): List<String> {
        val quoted = quotedWordRegex.findAll(raw)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotBlank() }
            .toList()
        if (quoted.isNotEmpty()) return quoted.distinct()

        val clause = afterWordsClauseRegex.find(raw)?.groupValues?.getOrNull(1) ?: return emptyList()
        return clause
            .replace(Regex("[.!?]+$"), "")
            .split(Regex("""\s*,\s*|\s+e\s+""", RegexOption.IGNORE_CASE))
            .map { it.trim().trim('\'', '"', '“', '”') }
            .filter { it.isNotBlank() && it.length <= 40 }
            .distinct()
    }

    private fun extractTopic(raw: String): String? {
        val match = topicRegex.find(raw) ?: return null
        val candidate = match.groupValues[1].trim()
        if (candidate.equals("disso", ignoreCase = true) ||
            candidate.equals("isso", ignoreCase = true) ||
            candidate.equals("italiano", ignoreCase = true)
        ) {
            return null
        }
        return candidate.takeIf { it.isNotBlank() }
    }
}