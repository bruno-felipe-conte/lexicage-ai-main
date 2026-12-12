package com.example.data.wordcard

import androidx.compose.runtime.Immutable
import com.example.core.language.LanguageCatalog
import com.example.core.language.NativeLanguage
import com.example.core.language.PtBrPhoneticFallback
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.language.UserLanguageProfileRepository
import com.example.data.llm.TutorTurnParser
import com.example.data.local.WordCardCacheDao
import com.example.data.local.WordCardCacheEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

@Immutable
data class ConjugationRow(
    val personOrLabel: String,
    val form: String,
    val isHighlighted: Boolean = false
)

@Immutable
data class ConjugationSection(
    val tenseOrAspect: String,
    val rows: List<ConjugationRow>
)

@Immutable
data class EnrichedWordCard(
    val cacheKey: String,
    val word: String,
    val languageCode: String,
    val nativeLanguageCode: String,
    val conceptStudied: String,
    val conceptNative: String,
    val translation: String,
    val meaning: String,
    val pronunciation: String,
    val exampleSentence: String,
    val exampleTranslation: String,
    val isVerb: Boolean,
    val verbInfinitive: String,
    val conjugationGroup: String,
    val currentFormLabel: String,
    val conjugationSections: List<ConjugationSection>,
    val supportsConjugationTable: Boolean,
    val source: String,
    val lemmaId: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val pronunciationPtBr: String = "",
    val articulationTipPtBr: String = ""
)

@Immutable
sealed interface EnrichedWordCardUiState {
    @Immutable
    data class Loading(val word: String) : EnrichedWordCardUiState

    @Immutable
    data class Loaded(
        val card: EnrichedWordCard,
        val notice: String? = null,
        val needsBackgroundPtBrRefresh: Boolean = false
    ) : EnrichedWordCardUiState

    @Immutable
    data class Error(
        val word: String,
        val message: String,
        val fallbackCard: EnrichedWordCard? = null
    ) : EnrichedWordCardUiState
}

/**
 * Serviço de enriquecimento de Cards de Palavra e Tabelas de Conjugação Verbal com cache local Room (E50 / E60 / RF-124..126, RF-206..209).
 */
class WordCardEnrichmentService(
    private val dao: WordCardCacheDao,
    private val aiFetcher: suspend (
        word: String,
        languageCode: String,
        nativeLanguageCode: String,
        posHint: String,
        supportsConjugationTable: Boolean
    ) -> Result<String>,
    private val contextualAiFetcher: (suspend (
        word: String,
        languageCode: String,
        nativeLanguageCode: String,
        posHint: String,
        supportsConjugationTable: Boolean,
        sentenceContext: String
    ) -> Result<String>)? = null
) {

    suspend fun getOrEnrich(
        word: String,
        languageCode: String,
        nativeLanguageCode: String = NativeLanguage.BCP47_CODE,
        lemmaId: String? = null,
        posHint: String = "",
        translationHint: String = "",
        exampleHint: String = "",
        forceRefresh: Boolean = false,
        sentenceContext: String = "",
        allowCloudFetch: Boolean = true
    ): EnrichedWordCardUiState = withContext(Dispatchers.IO) {
        val cleanWord = word.trim().take(MAX_FIELD_LENGTH)
        val normalizedLang = normalizeStudyLanguage(languageCode)
        val normalizedNative = normalizeNativeLanguage(nativeLanguageCode)
        val entry = LanguageCatalog.entryOrNull(normalizedLang)
        val supportsConjugation = entry?.supportsConjugationTable ?: true
        val key = buildCacheKey(normalizedLang, cleanWord, normalizedNative)

        val cachedEntity = AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.STORAGE_SECURITY,
            code = "ERR-WORDCARD-CACHE-READ",
            operation = "WordCardEnrichmentService.getByKey",
            userMessage = "Falha ao ler cache local de card."
        ) {
            dao.getByKey(key)
        }.getOrNull()

        val cachedCard = cachedEntity?.let { entityToModel(it, supportsConjugation) }
        if (cachedCard != null && !forceRefresh) {
            if (cachedCard.pronunciationPtBr.isNotBlank()) {
                return@withContext EnrichedWordCardUiState.Loaded(cachedCard)
            }
            val withPtBr = enrichLegacyWithLocalPtBr(cachedCard)
            return@withContext EnrichedWordCardUiState.Loaded(
                card = withPtBr,
                needsBackgroundPtBrRefresh = allowCloudFetch
            )
        }

        if (!allowCloudFetch) {
            if (cachedCard != null) {
                return@withContext EnrichedWordCardUiState.Loaded(
                    card = enrichLegacyWithLocalPtBr(cachedCard),
                    notice = "Offline/local: exibindo versão salva em cache."
                )
            }
            val localFallback = buildLocalFallbackCard(
                word = cleanWord,
                languageCode = normalizedLang,
                nativeLanguageCode = normalizedNative,
                lemmaId = lemmaId,
                posHint = posHint,
                translationHint = translationHint,
                exampleHint = exampleHint,
                supportsConjugationTable = supportsConjugation
            )
            return@withContext EnrichedWordCardUiState.Loaded(
                card = localFallback,
                notice = "Modo offline/local: pronúncia aproximada para PT-BR. Toque em 'Enriquecer com IA' quando estiver online."
            )
        }

        val aiResult = try {
            contextualAiFetcher?.invoke(
                cleanWord,
                normalizedLang,
                normalizedNative,
                posHint,
                supportsConjugation,
                sentenceContext
            ) ?: aiFetcher(cleanWord, normalizedLang, normalizedNative, posHint, supportsConjugation)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            AppErrorReporter.report(
                domain = ErrorDomain.LLM_CLOUD,
                code = "ERR-WORDCARD-AI-FETCH",
                operation = "WordCardEnrichmentService.aiFetcher($cleanWord)",
                throwable = e,
                userMessage = "Não foi possível consultar a IA para o card de '$cleanWord'."
            )
            Result.failure(e)
        }

        aiResult.onSuccess { rawJson ->
            val parsed = parseAiResponseToCard(
                rawText = rawJson,
                word = cleanWord,
                languageCode = normalizedLang,
                nativeLanguageCode = normalizedNative,
                lemmaId = lemmaId,
                supportsConjugationTable = supportsConjugation,
                fallbackTranslation = translationHint,
                fallbackExample = exampleHint
            )
            if (parsed != null) {
                AppErrorReporter.runCatchingReported(
                    domain = ErrorDomain.STORAGE_SECURITY,
                    code = "ERR-WORDCARD-CACHE-WRITE",
                    operation = "WordCardEnrichmentService.upsert",
                    userMessage = "Card exibido, mas não foi possível salvar no cache."
                ) {
                    dao.upsert(modelToEntity(parsed))
                }
                return@withContext EnrichedWordCardUiState.Loaded(parsed)
            }
        }

        val errMsg = aiResult.exceptionOrNull()?.message
            ?.takeIf { it.isNotBlank() }
            ?: "Sem conexão ou provedor de IA indisponível no momento."

        if (cachedCard != null) {
            return@withContext EnrichedWordCardUiState.Loaded(
                card = cachedCard,
                notice = "Offline/IA indisponível: exibindo última versão salva."
            )
        }

        val fallback = buildLocalFallbackCard(
            word = cleanWord,
            languageCode = normalizedLang,
            nativeLanguageCode = normalizedNative,
            lemmaId = lemmaId,
            posHint = posHint,
            translationHint = translationHint,
            exampleHint = exampleHint,
            supportsConjugationTable = supportsConjugation
        )
        EnrichedWordCardUiState.Error(
            word = cleanWord,
            message = errMsg,
            fallbackCard = fallback
        )
    }

    companion object {
        const val MAX_FIELD_LENGTH = 500
        private const val MAX_SECTIONS = 6
        private const val MAX_ROWS_PER_SECTION = 12
        private val HTML_TAG_REGEX = Regex("<[^>]{1,120}>")
        private val THINK_BLOCK_REGEX = Regex("""<think>[\s\S]*?</think>""", RegexOption.IGNORE_CASE)

        private fun normalizeStudyLanguage(rawCode: String): String {
            LanguageCatalog.normalizeToBcp47(rawCode)?.let { return it }
            val bcp47 = UserLanguageProfileRepository.normalizeBcp47Tag(rawCode)
            if (bcp47.isNotBlank() && UserLanguageProfileRepository.isValidBcp47(bcp47)) {
                return bcp47
            }
            return rawCode.trim()
        }

        private fun normalizeNativeLanguage(rawCode: String): String {
            val cleaned = rawCode.trim().replace('_', '-').lowercase(Locale.ROOT)
            return when {
                cleaned.isBlank() || cleaned == "pt" || cleaned == "pt-br" -> NativeLanguage.BCP47_CODE
                else -> UserLanguageProfileRepository.normalizeBcp47Tag(cleaned).ifBlank { NativeLanguage.BCP47_CODE }
            }
        }

        fun buildCacheKey(
            languageCode: String,
            word: String,
            nativeLanguageCode: String = NativeLanguage.BCP47_CODE
        ): String {
            val lang = normalizeStudyLanguage(languageCode)
            val cleanWord = word.trim().lowercase(Locale.ROOT)
            val nativeLang = normalizeNativeLanguage(nativeLanguageCode)
            return "$lang|$cleanWord|$nativeLang"
        }

        private fun sanitizeText(raw: String?): String {
            if (raw.isNullOrBlank()) return ""
            return HTML_TAG_REGEX.replace(raw, "")
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(MAX_FIELD_LENGTH)
        }

        fun serializeConjugations(sections: List<ConjugationSection>): String {
            val arr = JSONArray()
            sections.take(MAX_SECTIONS).forEach { section ->
                val obj = JSONObject().apply {
                    put("tenseOrAspect", sanitizeText(section.tenseOrAspect))
                    val rowsArr = JSONArray()
                    section.rows.take(MAX_ROWS_PER_SECTION).forEach { row ->
                        rowsArr.put(
                            JSONObject().apply {
                                put("personOrLabel", sanitizeText(row.personOrLabel))
                                put("form", sanitizeText(row.form))
                                put("isHighlighted", row.isHighlighted)
                            }
                        )
                    }
                    put("rows", rowsArr)
                }
                arr.put(obj)
            }
            return arr.toString()
        }

        fun parseConjugations(rawJson: String): List<ConjugationSection> {
            if (rawJson.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(rawJson)
                buildList {
                    for (i in 0 until minOf(arr.length(), MAX_SECTIONS)) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val tense = sanitizeText(
                            obj.optString("tenseOrAspect", "").ifBlank {
                                obj.optString("tense", "").ifBlank {
                                    obj.optString("aspect", "").ifBlank {
                                        obj.optString("name", "")
                                    }
                                }
                            }
                        )
                        val rowsArr = obj.optJSONArray("rows")
                            ?: obj.optJSONArray("conjugations")
                            ?: obj.optJSONArray("forms")
                            ?: obj.optJSONArray("items")
                            ?: JSONArray()
                        val rows = buildList {
                            for (j in 0 until minOf(rowsArr.length(), MAX_ROWS_PER_SECTION)) {
                                val rObj = rowsArr.optJSONObject(j) ?: continue
                                val person = sanitizeText(
                                    rObj.optString("personOrLabel", "").ifBlank {
                                        rObj.optString("person", "").ifBlank {
                                            rObj.optString("label", "").ifBlank {
                                                rObj.optString("pronoun", "")
                                            }
                                        }
                                    }
                                )
                                val form = sanitizeText(
                                    rObj.optString("form", "").ifBlank {
                                        rObj.optString("value", "").ifBlank {
                                            rObj.optString("conjugation", "")
                                        }
                                    }
                                )
                                if (person.isNotBlank() || form.isNotBlank()) {
                                    add(
                                        ConjugationRow(
                                            personOrLabel = person,
                                            form = form,
                                            isHighlighted = rObj.optBoolean("isHighlighted", false) ||
                                                rObj.optBoolean("highlighted", false)
                                        )
                                    )
                                }
                            }
                        }
                        if (tense.isNotBlank() && rows.isNotEmpty()) {
                            add(ConjugationSection(tenseOrAspect = tense, rows = rows))
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun parseAiResponseToCard(
            rawText: String,
            word: String,
            languageCode: String,
            nativeLanguageCode: String,
            lemmaId: String?,
            supportsConjugationTable: Boolean,
            fallbackTranslation: String = "",
            fallbackExample: String = ""
        ): EnrichedWordCard? {
            val withoutThink = THINK_BLOCK_REGEX.replace(rawText, "").trim()
            val cleaned = stripCodeFences(withoutThink)
            val startIdx = cleaned.indexOf('{')
            val endIdx = cleaned.lastIndexOf('}')
            val jsonSlice = if (startIdx >= 0 && endIdx > startIdx) {
                cleaned.substring(startIdx, endIdx + 1)
            } else {
                TutorTurnParser.repairJsonObject(withoutThink).takeIf { it.startsWith("{") } ?: return null
            }

            return runCatching {
                val obj = runCatching { JSONObject(jsonSlice) }
                    .getOrElse { JSONObject(TutorTurnParser.repairJsonObject(withoutThink)) }
                val cleanWord = sanitizeText(word)
                val conceptStudied = sanitizeText(obj.optString("conceptStudied", "")).ifBlank { cleanWord }
                val conceptNative = sanitizeText(obj.optString("conceptNative", ""))
                    .ifBlank { sanitizeText(fallbackTranslation) }
                val translation = sanitizeText(obj.optString("translation", ""))
                    .ifBlank { sanitizeText(fallbackTranslation) }
                    .ifBlank { conceptNative }
                val meaning = sanitizeText(obj.optString("meaning", ""))
                    .ifBlank { translation }
                val pronunciation = sanitizeText(obj.optString("pronunciation", ""))
                val rawPtBrPron = sanitizeText(obj.optString("pronunciationPtBr", ""))
                val rawPtBrTip = sanitizeText(obj.optString("articulationTipPtBr", ""))
                val normalizedLang = normalizeStudyLanguage(languageCode)
                val normalizedNative = normalizeNativeLanguage(nativeLanguageCode)
                val localEstimate = if (rawPtBrPron.isBlank()) {
                    PtBrPhoneticFallback.estimate(normalizedLang, cleanWord)
                } else {
                    null
                }
                val pronunciationPtBr = rawPtBrPron.ifBlank { localEstimate?.syllabicPtBr.orEmpty() }
                val articulationTipPtBr = rawPtBrTip.ifBlank { localEstimate?.articulationTipPtBr.orEmpty() }
                val exampleSentence = sanitizeText(obj.optString("exampleSentence", ""))
                    .ifBlank { sanitizeText(fallbackExample) }
                val exampleTranslation = sanitizeText(obj.optString("exampleTranslation", ""))
                val isVerb = obj.optBoolean("isVerb", false)
                val verbInfinitive = sanitizeText(obj.optString("verbInfinitive", ""))
                val conjugationGroup = sanitizeText(obj.optString("conjugationGroup", ""))
                val currentFormLabel = sanitizeText(obj.optString("currentFormLabel", ""))

                val rawSections = obj.optJSONArray("conjugationSections")?.toString().orEmpty()
                var sections = if (isVerb && supportsConjugationTable) {
                    parseConjugations(rawSections)
                } else {
                    emptyList()
                }
                if (isVerb && sections.isNotEmpty() && sections.none { s -> s.rows.any { it.isHighlighted } }) {
                    val needle = cleanWord.lowercase(Locale.ROOT)
                    sections = sections.map { section ->
                        section.copy(
                            rows = section.rows.map { row ->
                                val matches = row.form.trim().lowercase(Locale.ROOT) == needle ||
                                    row.form.lowercase(Locale.ROOT).split(' ', '’', '\'')
                                        .any { it == needle }
                                row.copy(isHighlighted = matches)
                            }
                        )
                    }
                }

                EnrichedWordCard(
                    cacheKey = buildCacheKey(normalizedLang, cleanWord, normalizedNative),
                    word = cleanWord,
                    languageCode = normalizedLang,
                    nativeLanguageCode = normalizedNative,
                    conceptStudied = conceptStudied,
                    conceptNative = conceptNative,
                    translation = translation,
                    meaning = meaning,
                    pronunciation = pronunciation,
                    exampleSentence = exampleSentence,
                    exampleTranslation = exampleTranslation,
                    isVerb = isVerb,
                    verbInfinitive = verbInfinitive,
                    conjugationGroup = conjugationGroup,
                    currentFormLabel = currentFormLabel,
                    conjugationSections = sections,
                    supportsConjugationTable = supportsConjugationTable,
                    source = "AI",
                    lemmaId = lemmaId,
                    updatedAt = System.currentTimeMillis(),
                    pronunciationPtBr = pronunciationPtBr,
                    articulationTipPtBr = articulationTipPtBr
                )
            }.getOrNull()
        }

        fun buildLocalFallbackCard(
            word: String,
            languageCode: String,
            nativeLanguageCode: String = NativeLanguage.BCP47_CODE,
            lemmaId: String? = null,
            posHint: String = "",
            translationHint: String = "",
            exampleHint: String = "",
            supportsConjugationTable: Boolean = true
        ): EnrichedWordCard {
            val cleanWord = sanitizeText(word)
            val normalizedLang = normalizeStudyLanguage(languageCode)
            val normalizedNative = normalizeNativeLanguage(nativeLanguageCode)
            val cleanTranslation = sanitizeText(translationHint).ifBlank { "Tradução pendente (offline)" }
            val cleanExample = sanitizeText(exampleHint)
            val looksVerb = posHint.contains("verb", ignoreCase = true)
            val estimate = PtBrPhoneticFallback.estimate(normalizedLang, cleanWord)
            return EnrichedWordCard(
                cacheKey = buildCacheKey(normalizedLang, cleanWord, normalizedNative),
                word = cleanWord,
                languageCode = normalizedLang,
                nativeLanguageCode = normalizedNative,
                conceptStudied = cleanWord,
                conceptNative = cleanTranslation,
                translation = cleanTranslation,
                meaning = cleanTranslation,
                pronunciation = LanguageCatalog.approximateIpaFor(normalizedLang, cleanWord),
                exampleSentence = cleanExample,
                exampleTranslation = "",
                isVerb = looksVerb,
                verbInfinitive = "",
                conjugationGroup = posHint,
                currentFormLabel = "",
                conjugationSections = emptyList(),
                supportsConjugationTable = supportsConjugationTable,
                source = "LOCAL_FALLBACK",
                lemmaId = lemmaId,
                updatedAt = System.currentTimeMillis(),
                pronunciationPtBr = estimate.syllabicPtBr,
                articulationTipPtBr = estimate.articulationTipPtBr
            )
        }

        private fun enrichLegacyWithLocalPtBr(card: EnrichedWordCard): EnrichedWordCard {
            if (card.pronunciationPtBr.isNotBlank()) return card
            val estimate = PtBrPhoneticFallback.estimate(card.languageCode, card.word)
            return card.copy(
                pronunciationPtBr = estimate.syllabicPtBr,
                articulationTipPtBr = card.articulationTipPtBr.ifBlank { estimate.articulationTipPtBr }
            )
        }

        private fun entityToModel(
            entity: WordCardCacheEntity,
            supportsConjugationTable: Boolean
        ): EnrichedWordCard {
            return EnrichedWordCard(
                cacheKey = entity.cacheKey,
                word = entity.word,
                languageCode = entity.languageCode,
                nativeLanguageCode = entity.nativeLanguageCode,
                conceptStudied = entity.conceptStudied,
                conceptNative = entity.conceptNative,
                translation = entity.translation,
                meaning = entity.meaning,
                pronunciation = entity.pronunciation,
                exampleSentence = entity.exampleSentence,
                exampleTranslation = entity.exampleTranslation,
                isVerb = entity.isVerb,
                verbInfinitive = entity.verbInfinitive,
                conjugationGroup = entity.conjugationGroup,
                currentFormLabel = entity.currentFormLabel,
                conjugationSections = parseConjugations(entity.conjugationTableJson),
                supportsConjugationTable = supportsConjugationTable,
                source = entity.source,
                lemmaId = entity.lemmaId,
                updatedAt = entity.updatedAt,
                pronunciationPtBr = entity.pronunciationPtBr,
                articulationTipPtBr = entity.articulationTipPtBr
            )
        }

        private fun modelToEntity(model: EnrichedWordCard): WordCardCacheEntity {
            return WordCardCacheEntity(
                cacheKey = model.cacheKey,
                lemmaId = model.lemmaId,
                word = model.word,
                languageCode = model.languageCode,
                nativeLanguageCode = model.nativeLanguageCode,
                conceptStudied = model.conceptStudied,
                conceptNative = model.conceptNative,
                translation = model.translation,
                meaning = model.meaning,
                pronunciation = model.pronunciation,
                exampleSentence = model.exampleSentence,
                exampleTranslation = model.exampleTranslation,
                isVerb = model.isVerb,
                verbInfinitive = model.verbInfinitive,
                conjugationGroup = model.conjugationGroup,
                currentFormLabel = model.currentFormLabel,
                conjugationTableJson = serializeConjugations(model.conjugationSections),
                source = model.source,
                updatedAt = model.updatedAt,
                pronunciationPtBr = model.pronunciationPtBr,
                articulationTipPtBr = model.articulationTipPtBr
            )
        }

        private fun stripCodeFences(raw: String): String {
            return raw.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
        }
    }
}
