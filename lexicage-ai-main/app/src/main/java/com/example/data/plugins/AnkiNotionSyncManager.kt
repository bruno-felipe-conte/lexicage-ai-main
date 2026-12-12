package com.example.data.plugins

import android.content.Context
import androidx.compose.runtime.Immutable
import com.example.model.LemmaItem
import kotlinx.coroutines.delay
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException

@Immutable
enum class AnkiSrsFilter(val labelPt: String, val labelIt: String) {
    ALL("Todos", "Tutti"),
    DUE_REVIEW("Para Revisão (1-2)", "Da Ripetere (1-2)"),
    MASTERED("Dominados (3+)", "Padroneggiati (3+)")
}

@Immutable
data class SyncHistoryRecord(
    val timestampMillis: Long,
    val count: Int,
    val httpStatus: Int,
    val message: String
)

/**
 * Gerenciador desacoplado de sincronização e exportação para Anki e Notion (E26 / RF-57, RF-58).
 */
object AnkiNotionSyncManager {

    private const val PREFS_NAME = "lexicage_plugins_store_v2"
    private const val KEY_LAST_SYNC_TS = "anki_notion_last_sync_ts"
    private const val KEY_LAST_SYNC_COUNT = "anki_notion_last_sync_count"
    private const val KEY_LAST_SYNC_STATUS = "anki_notion_last_sync_status"
    private const val KEY_LAST_SYNC_MSG = "anki_notion_last_sync_msg"

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    fun filterLemmas(lemmas: List<LemmaItem>, filter: AnkiSrsFilter): List<LemmaItem> {
        return when (filter) {
            AnkiSrsFilter.ALL -> lemmas
            AnkiSrsFilter.DUE_REVIEW -> lemmas.filter { it.retentionState in 1..2 }
            AnkiSrsFilter.MASTERED -> lemmas.filter { it.retentionState >= 3 }
        }
    }

    /**
     * Gera arquivo .tsv compatível com AnkiDroid e Anki Desktop.
     * Escapa tabulações e quebras de linha para evitar corrupção de campos.
     */
    fun buildAnkiTsv(lemmas: List<LemmaItem>): String = buildString {
        appendLine("#separator:tab")
        appendLine("#html:true")
        appendLine("#tags column:4")
        for (item in lemmas) {
            val safeLemma = sanitizeTsvField(item.lemma)
            val safeTranslation = sanitizeTsvField(item.translation)
            val safeExample = sanitizeTsvField(item.exampleSentence)
            val safePos = sanitizeTsvField(item.pos)
            val variations = sanitizeTsvField(item.variations.joinToString(", ") { it.form })

            val backHtml = buildString {
                append(safeTranslation)
                if (safeExample.isNotBlank()) append("<br><i>$safeExample</i>")
                if (variations.isNotBlank()) append("<br><small>$variations</small>")
            }

            val tags = "LexiCage_Stage${item.retentionState} LexiCage_${item.tier.name}"
            appendLine("$safeLemma\t$backHtml\t$safePos\t$tags")
        }
    }

    fun sanitizeTsvField(value: String): String {
        return value.trim()
            .replace("\t", " ")
            .replace("\r\n", "<br>")
            .replace("\n", "<br>")
            .replace("\r", "<br>")
    }

    /**
     * Valida conexão e endpoint de Webhook com probe leve (RF-58).
     * Rejeita estritamente conexões sem HTTPS.
     */
    fun testWebhook(client: OkHttpClient, url: String): Result<Int> {
        val trimmed = url.trim()
        val parsed = trimmed.toHttpUrlOrNull()
        if (parsed == null || parsed.scheme != "https" || parsed.host.isBlank()) {
            return Result.failure(IllegalArgumentException("Apenas URLs com protocolo seguro 'https://' são permitidas."))
        }

        return runCatching {
            val pingPayload = JSONObject().apply {
                put("ping", true)
                put("source", "LexiCageAI_Test")
                put("timestamp", System.currentTimeMillis())
            }
            val request = Request.Builder()
                .url(trimmed)
                .post(pingPayload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful || response.code in 200..299) {
                    response.code
                } else {
                    throw IOException("Servidor retornou status HTTP ${response.code}")
                }
            }
        }
    }

    /**
     * Envia payload com retry exponencial automático para erros transitórios (5xx e falhas de I/O).
     */
    suspend fun sendWebhookWithRetry(
        client: OkHttpClient,
        url: String,
        jsonPayload: String,
        maxRetries: Int = 2
    ): Result<Int> {
        val trimmed = url.trim()
        val parsed = trimmed.toHttpUrlOrNull()
        if (parsed == null || parsed.scheme != "https" || parsed.host.isBlank()) {
            return Result.failure(IllegalArgumentException("Protocolo 'https://' é obrigatório."))
        }

        var attempt = 0
        var lastException: Throwable = IOException("Erro desconhecido de envio")

        while (attempt <= maxRetries) {
            try {
                val request = Request.Builder()
                    .url(trimmed)
                    .post(jsonPayload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                val code = client.newCall(request).execute().use { response ->
                    if (response.isSuccessful || response.code in 200..299) {
                        return Result.success(response.code)
                    } else if (response.code >= 500) {
                        throw IOException("Erro do servidor remoto: HTTP ${response.code}")
                    } else {
                        // 4xx não deve ser retentado
                        return Result.failure(IOException("Erro cliente no webhook: HTTP ${response.code}"))
                    }
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                // PL7: cancelamento do chamador não é falha de rede — não retenta nem engole.
                throw ce
            } catch (e: Exception) {
                lastException = e
                attempt++
                if (attempt <= maxRetries) {
                    delay(500L * attempt)
                }
            }
        }
        return Result.failure(lastException)
    }

    fun saveLastSyncHistory(context: Context, record: SyncHistoryRecord) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong(KEY_LAST_SYNC_TS, record.timestampMillis)
            .putInt(KEY_LAST_SYNC_COUNT, record.count)
            .putInt(KEY_LAST_SYNC_STATUS, record.httpStatus)
            .putString(KEY_LAST_SYNC_MSG, record.message)
            .apply()
    }

    fun loadLastSyncHistory(context: Context): SyncHistoryRecord? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val ts = prefs.getLong(KEY_LAST_SYNC_TS, 0L)
        if (ts == 0L) return null
        return SyncHistoryRecord(
            timestampMillis = ts,
            count = prefs.getInt(KEY_LAST_SYNC_COUNT, 0),
            httpStatus = prefs.getInt(KEY_LAST_SYNC_STATUS, 0),
            message = prefs.getString(KEY_LAST_SYNC_MSG, "") ?: ""
        )
    }
}
