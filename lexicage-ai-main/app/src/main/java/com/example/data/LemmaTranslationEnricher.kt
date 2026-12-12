package com.example.data

import android.util.Log
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.local.LemaDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.util.Locale

/**
 * Serviço de enriquecimento assíncrono em lote de traduções pendentes (traducao == "") via LLM (ADR-0009).
 * Mitigações STRIDE (Prompt Injection & Information Disclosure):
 * - Envia somente lemas sanitizados (<= 32 chars, máx 20 por lote), nunca trechos brutos de documentos.
 * - Valida estritamente o JSON de retorno descartando chaves fora do lote e valores > 80 chars ou placeholders.
 * - Falha silenciosamente quando offline ou sem provedor LLM configurado.
 */
object LemmaTranslationEnricher {
    private const val TAG = "LemmaTranslationEnricher"
    const val MAX_BATCH_SIZE = 20
    const val NATIVE_BATCH_SIZE = 4
    const val MAX_LEMMA_LENGTH = 32
    const val MAX_TRANSLATION_LENGTH = 80
    private const val ENRICH_TIMEOUT_MS = 20_000L
    private val validLemmaRegex = Regex("""^[\p{L}\s'\-]{2,32}$""")

    fun batchSizeFor(config: LLMConfig): Int =
        if (config.provider == LLMProvider.NATIVE) NATIVE_BATCH_SIZE else MAX_BATCH_SIZE

    fun sanitizeBatch(rawLemmas: List<String>, maxSize: Int = MAX_BATCH_SIZE): List<String> {
        return rawLemmas
            .map { it.trim() }
            .filter { it.length in 2..MAX_LEMMA_LENGTH && validLemmaRegex.matches(it) }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(maxSize)
    }

    fun buildBatchPrompt(lemmas: List<String>, sourceLanguage: String = ""): String {
        val langLabel = com.example.core.language.LanguageCatalog.entryOrNull(sourceLanguage)?.namePtBr
            ?: sourceLanguage.ifBlank { "idioma de estudo" }
        val listStr = lemmas.joinToString(", ") { "\"$it\"" }
        return """
            Traduza para português do Brasil cada palavra em $langLabel da lista abaixo (tradução concisa de 1 a 4 palavras).
            Responda EXCLUSIVAMENTE com um JSON válido no formato:
            {"translations": {"palavra": "tradução concisa"}}
            Lista: [$listStr]
        """.trimIndent()
    }

    /**
     * Faz parse estrito do JSON retornado pelo LLM, aceitando apenas chaves que pertencem ao lote original
     * e descartando placeholders ("termo:...") ou respostas excessivamente longas.
     */
    fun parseStrictTranslationsJson(rawResponse: String, requestedLemmas: List<String>): Map<String, String> {
        if (rawResponse.isBlank() || requestedLemmas.isEmpty()) return emptyMap()
        val allowedByLower = requestedLemmas.associateBy { it.lowercase(Locale.ROOT) }
        val jsonSlice = extractJsonObject(rawResponse) ?: return emptyMap()

        return runCatching {
            val root = JSONObject(jsonSlice)
            val translationsObj = root.optJSONObject("translations") ?: root
            val result = LinkedHashMap<String, String>()
            val keys = translationsObj.keys()
            while (keys.hasNext()) {
                val rawKey = keys.next().trim()
                val matchedCanonical = allowedByLower[rawKey.lowercase(Locale.ROOT)] ?: continue
                val value = translationsObj.optString(rawKey, "").trim()
                if (value.isBlank() ||
                    value.length > MAX_TRANSLATION_LENGTH ||
                    value.startsWith("termo:", ignoreCase = true)
                ) {
                    continue
                }
                result[matchedCanonical] = value
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun extractJsonObject(raw: String): String? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return raw.substring(start, end + 1)
    }

    /**
     * Executa o enriquecimento assíncrono para lemas com tradução vazia no Room.
     * Retorna a quantidade de lemas atualizados com sucesso.
     */
    suspend fun enrichMissingTranslations(
        lemaDao: LemaDao,
        llmManager: LLMManager,
        config: LLMConfig = LLMManager.resolveEffectiveConfig(),
        sourceLanguage: String = "",
        languageFilter: String? = null
    ): Int = withContext(Dispatchers.IO) {
        val hasCloudOrLocalProvider = when (config.provider) {
            LLMProvider.GEMINI -> llmManager.resolveGeminiKey(config).isNotBlank()
            LLMProvider.CUSTOM_API -> config.customApiKey.isNotBlank() && config.customBaseUrl.isNotBlank()
            LLMProvider.OLLAMA -> config.ollamaEnabled && config.ollamaBaseUrl.isNotBlank()
            LLMProvider.NATIVE -> llmManager.hasNativeModelInstalled() ||
                (config.allowCloudFallbackInNative && llmManager.resolveGeminiKey(config).isNotBlank())
        }
        if (!hasCloudOrLocalProvider) return@withContext 0

        // Evita disputa de CPU/RAM pausando enriquecimento durante turno ativo no motor nativo (ADR 0019 / E20)
        if (config.provider == LLMProvider.NATIVE && llmManager.isNativeInferenceRunning()) {
            Log.i(TAG, "Enriquecimento pausado: inferência nativa em andamento.")
            return@withContext 0
        }

        val normalizedFilter = com.example.core.language.LanguageCatalog.normalizeToBcp47(languageFilter)
        val pendingEntities = if (normalizedFilter != null) {
            lemaDao.getLemasWithoutTranslationByLanguage(normalizedFilter, MAX_BATCH_SIZE)
        } else {
            lemaDao.getLemasWithoutTranslation(MAX_BATCH_SIZE)
        }
        if (pendingEntities.isEmpty()) return@withContext 0

        val batchSize = batchSizeFor(config)
        var totalUpdated = 0

        // Agrupa estritamente por idioma para nunca misturar idiomas no mesmo prompt de tradução
        val groupedByLang = pendingEntities.groupBy { entity ->
            com.example.core.language.LanguageCatalog.normalizeToBcp47(entity.language).orEmpty()
        }

        for ((langCode, groupEntities) in groupedByLang) {
            val resolvedSourceLanguage = if (langCode.isNotBlank()) {
                com.example.core.language.LanguageCatalog.nameOf(langCode)
            } else {
                sourceLanguage.ifBlank { "idioma de estudo" }
            }

            for (chunk in groupEntities.chunked(batchSize)) {
                if (config.provider == LLMProvider.NATIVE && llmManager.isNativeInferenceRunning()) {
                    Log.i(TAG, "Enriquecimento interrompido entre lotes: inferência nativa iniciada.")
                    return@withContext totalUpdated
                }

                val sanitizedWords = sanitizeBatch(chunk.map { it.lema }, maxSize = batchSize)
                if (sanitizedWords.isEmpty()) continue

                val prompt = buildBatchPrompt(sanitizedWords, resolvedSourceLanguage)
                val rawReply = withTimeoutOrNull(ENRICH_TIMEOUT_MS) {
                    runCatching {
                        llmManager.generateFreeformPrompt(
                            systemInstruction = "Você é um dicionário bilíngue rigoroso. Retorne apenas JSON válido.",
                            userPrompt = prompt,
                            config = config,
                            temperature = 0.1,
                            maxTokens = if (config.provider == LLMProvider.NATIVE) 250 else 600
                        ).getOrNull()?.first
                    }.getOrNull()
                } ?: continue

                val parsed = parseStrictTranslationsJson(rawReply, sanitizedWords)
                if (parsed.isEmpty()) continue

                for (entity in chunk) {
                    val trans = parsed[entity.lema]
                        ?: parsed.entries.firstOrNull { it.key.equals(entity.lema, ignoreCase = true) }?.value
                    if (!trans.isNullOrBlank()) {
                        lemaDao.updateTranslation(entity.id, trans)
                        totalUpdated++
                    }
                }
            }
        }
        Log.i(TAG, "Enriquecimento em lote concluído: $totalUpdated/${pendingEntities.size} traduções atualizadas.")
        totalUpdated
    }
}
