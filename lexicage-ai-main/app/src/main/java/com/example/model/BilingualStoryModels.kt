package com.example.model

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

@Immutable
data class ParolaGlossario(
    val parola: String,
    val lemma: String,
    val traduzionePt: String,
    val ipa: String,
    val classeGramatical: String = "Sostantivo"
)

@Immutable
data class ParagrafoStoria(
    val id: String,
    val numero: Int,
    val testoIt: String,
    val testoPt: String,
    val paroleGlossario: List<ParolaGlossario>
)

@Immutable
data class StoriaItem(
    val id: String,
    val titulo: String,
    val tituloPt: String,
    val autore: String,
    val epoca: String,
    val livello: String,
    val icone: String = "🏛️",
    val isCustomUpload: Boolean = false,
    val xpRecompensa: Int = 80,
    val paragrafos: List<ParagrafoStoria>
)

@Immutable
data class StoriaEnrichmentOutcome(
    val story: StoriaItem,
    val usedOfflineFallback: Boolean,
    val providerLabel: String,
    val noticeMessage: String? = null
)

object StoriaJsonCodec {

    fun paragraphsToJson(paragrafos: List<ParagrafoStoria>): String {
        val array = JSONArray()
        paragrafos.forEach { p ->
            val pObj = JSONObject().apply {
                put("id", p.id)
                put("numero", p.numero)
                put("testo_it", p.testoIt)
                put("testo_pt", p.testoPt)
                val gArray = JSONArray()
                p.paroleGlossario.forEach { g ->
                    gArray.put(
                        JSONObject().apply {
                            put("parola", g.parola)
                            put("lemma", g.lemma)
                            put("traduzione_pt", g.traduzionePt)
                            put("ipa", g.ipa)
                            put("classe_gramatical", g.classeGramatical)
                        }
                    )
                }
                put("parole_glossario", gArray)
            }
            array.put(pObj)
        }
        return array.toString()
    }

    fun paragraphsFromJson(json: String, languageCode: String? = null): List<ParagrafoStoria> {
        val trimmed = json.trim()
        if (trimmed.isEmpty()) return emptyList()
        val array = JSONArray(trimmed)
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                add(parseParagraphObject(obj, i + 1, languageCode))
            }
        }
    }

    fun parseLlmStoryJson(
        rawJsonResponse: String,
        fallbackTitle: String,
        targetLevel: String,
        languageCode: String? = null
    ): StoriaItem? {
        val cleaned = extractJsonObjectText(rawJsonResponse) ?: return null
        val root = JSONObject(cleaned)

        val rawParagraphs = root.optJSONArray("paragrafos") ?: return null
        val parsedParagraphs = buildList {
            for (i in 0 until rawParagraphs.length()) {
                val obj = rawParagraphs.optJSONObject(i) ?: continue
                val paragraph = parseParagraphObject(obj, i + 1, languageCode)
                if (paragraph.testoIt.isNotBlank()) {
                    add(paragraph)
                }
            }
        }
        if (parsedParagraphs.isEmpty()) return null

        val titulo = root.optString("titulo", "").trim()
            .ifBlank { fallbackTitle.ifBlank { "Texto Personalizado" } }
        val tituloPt = root.optString("titulo_pt", "").trim()
            .ifBlank { fallbackTitle.ifBlank { titulo } }
        val autore = root.optString("autore", "").trim()
            .ifBlank { "Texto Personalizado" }
        val epoca = root.optString("epoca", "").trim()
            .ifBlank { "Estúdio Bilíngue" }
        val livello = root.optString("livello", "").trim()
            .uppercase(Locale.ROOT)
            .takeIf { it in setOf("A2", "B1", "B2", "C1") }
            ?: targetLevel

        return StoriaItem(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            titulo = titulo,
            tituloPt = tituloPt,
            autore = autore,
            epoca = epoca,
            livello = livello,
            icone = "📜",
            isCustomUpload = true,
            xpRecompensa = 80,
            paragrafos = parsedParagraphs
        )
    }

    fun buildOfflineSkeleton(
        rawText: String,
        targetLevel: String,
        optionalTitle: String = "",
        languageCode: String? = null
    ): StoriaItem {
        val normalized = rawText
            .replace("\r\n", "\n")
            .replace(Regex("\\s+"), " ")
            .trim()

        val sentences = Regex("(?<=[.!?])\\s+")
            .split(normalized)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { listOf(normalized) }

        val chunkSize = when {
            sentences.size <= 3 -> sentences.size
            sentences.size <= 6 -> 2
            else -> 3
        }.coerceAtLeast(1)

        val chunks = sentences.chunked(chunkSize)
        val paragraphs = chunks.mapIndexed { index, chunk ->
            val targetText = chunk.joinToString(" ").trim()
            val glossary = extractHeuristicGlossary(targetText, languageCode)
            ParagrafoStoria(
                id = "off_p_${index + 1}_${UUID.randomUUID().toString().take(4)}",
                numero = index + 1,
                testoIt = targetText,
                testoPt = "Modo offline ativo: segmentação didática concluída localmente. Conecte uma IA (Gemini, Ollama ou LLM Nativa) para gerar a tradução em espelho automática deste parágrafo.",
                paroleGlossario = glossary
            )
        }

        val cleanTitle = optionalTitle.trim().ifBlank {
            val firstWords = normalized.split(" ").filter { it.isNotBlank() }.take(5).joinToString(" ")
            firstWords.ifBlank { "Leitura Pessoal" }
        }

        return StoriaItem(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            titulo = cleanTitle,
            tituloPt = if (optionalTitle.isNotBlank()) optionalTitle.trim() else "Leitura Importada (Offline)",
            autore = "Texto Personalizado",
            epoca = "Importação Local",
            livello = targetLevel,
            icone = "📄",
            isCustomUpload = true,
            xpRecompensa = 80,
            paragrafos = paragraphs
        )
    }

    private fun parseParagraphObject(
        obj: JSONObject,
        fallbackNumero: Int,
        languageCode: String? = null
    ): ParagrafoStoria {
        val id = obj.optString("id", "").trim()
            .ifBlank { "p_${fallbackNumero}_${UUID.randomUUID().toString().take(4)}" }
        val numero = obj.optInt("numero", fallbackNumero).coerceAtLeast(1)
        val testoIt = obj.optString("testo_it", "").trim()
        val testoPt = obj.optString("testo_pt", "").trim()
            .ifBlank { "Tradução paralela indisponível para este parágrafo." }

        val gArr = obj.optJSONArray("parole_glossario")
        val glossary = buildList {
            if (gArr != null) {
                for (j in 0 until gArr.length()) {
                    val gObj = gArr.optJSONObject(j) ?: continue
                    val parola = gObj.optString("parola", "").trim()
                    val lemma = gObj.optString("lemma", parola).trim().ifBlank { parola }
                    val tradPt = gObj.optString("traduzione_pt", "").trim()
                        .ifBlank { "termo em estudo" }
                    val rawIpa = gObj.optString("ipa", "").trim()
                    val ipa = when {
                        rawIpa.isBlank() -> com.example.core.language.LanguageCatalog.approximateIpaFor(languageCode, parola)
                        rawIpa.startsWith("/") && rawIpa.endsWith("/") -> rawIpa
                        else -> "/${rawIpa.trim('/')}/"
                    }
                    val classe = gObj.optString("classe_gramatical", "Sostantivo").trim()
                        .ifBlank { "Sostantivo" }
                    if (parola.isNotBlank()) {
                        add(
                            ParolaGlossario(
                                parola = parola,
                                lemma = lemma,
                                traduzionePt = tradPt,
                                ipa = ipa,
                                classeGramatical = classe
                            )
                        )
                    }
                }
            }
        }.ifEmpty { extractHeuristicGlossary(testoIt, languageCode) }

        return ParagrafoStoria(
            id = id,
            numero = numero,
            testoIt = testoIt,
            testoPt = testoPt,
            paroleGlossario = glossary
        )
    }

    private fun extractJsonObjectText(raw: String): String? {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return trimmed.substring(start, end + 1)
    }

    private fun extractHeuristicGlossary(
        targetText: String,
        languageCode: String? = null
    ): List<ParolaGlossario> {
        val stopWords = com.example.core.language.LanguageCatalog.stopwordsFor(languageCode)
        val tokens = Regex("[A-Za-zÀ-ÖØ-öø-ÿ']{5,}")
            .findAll(targetText)
            .map { it.value.trim('\'') }
            .filter { token ->
                val lower = token.lowercase(Locale.ROOT)
                lower.length >= 5 && lower !in stopWords
            }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(3)
            .toList()

        val hints = com.example.core.language.LanguageCatalog.offlineLexiconHintsFor(languageCode)
        return tokens.map { word ->
            val known = hints[word.lowercase(Locale.ROOT)]
            ParolaGlossario(
                parola = word,
                lemma = known?.first ?: word.lowercase(Locale.ROOT),
                traduzionePt = known?.second ?: "vocábulo extraído do texto (toque para salvar no ciclo 3+2)",
                ipa = com.example.core.language.LanguageCatalog.approximateIpaFor(languageCode, word),
                classeGramatical = known?.third ?: com.example.core.language.LanguageCatalog.guessPosFor(word, languageCode)
            )
        }
    }

    fun approximateItalianIpa(word: String): String =
        com.example.core.language.LanguageCatalog.approximateIpaFor(
            com.example.core.language.LanguageCatalog.italianIsoCode,
            word
        )
}

object StoriaClassicsCatalog {
    val PRELOADED_STORIES: List<StoriaItem>
        get() = com.example.core.language.LanguageCatalog.preloadedItalianStories()
}
