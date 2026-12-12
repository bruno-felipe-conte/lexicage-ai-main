package com.example.data.connectors

import com.example.model.LemmaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.min

/**
 * Slot de extensão OAuth 2.0 (ADR-0021): permite plugar Google Play Services `AuthorizationClient`
 * sem alterar o cliente REST [GoogleDocsApiClient].
 */
interface GoogleDocsAuthProvider {
    suspend fun getAccessToken(): String?
}

data class GoogleDocContent(
    val documentId: String,
    val title: String,
    val revisionId: String?,
    val plainText: String,
    val tabCount: Int
)

data class GoogleDocExportResult(
    val documentId: String,
    val title: String,
    val webUrl: String,
    val lemmasExported: Int
)

/**
 * Cliente REST nativo (OkHttp) para Google Docs API v1 (`https://docs.googleapis.com`).
 * - Suporta leitura multi-abas (`includeTabsContent=true`) com fallback para `body`.
 * - Cria e popula documentos atomicamente via `documents.create` + `documents.batchUpdate`
 *   com `writeControl.requiredRevisionId` e `updateTextStyle`.
 * - Implementa backoff exponencial com jitter para `HTTP 429` (cotas oficiais Google Docs API).
 * - Nunca registra o token Bearer em logs e valida `documentId` na borda contra SSRF/path traversal.
 */
class GoogleDocsApiClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15L, TimeUnit.SECONDS)
        .readTimeout(20L, TimeUnit.SECONDS)
        .build(),
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val max429Retries: Int = 3,
    private val delayFn: suspend (Long) -> Unit = { delay(it) },
    private val jitterMsProvider: () -> Long = { System.currentTimeMillis() % 250L }
) {

    suspend fun fetchDocument(
        rawDocumentIdOrUrl: String,
        accessToken: String
    ): Result<GoogleDocContent> = withContext(Dispatchers.IO) {
        val token = accessToken.trim()
        if (token.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Token OAuth 2.0 não configurado (escopo $GOOGLE_DOCS_SCOPE_DRIVE_FILE).")
            )
        }
        val docId = extractDocumentId(rawDocumentIdOrUrl)
            ?: return@withContext Result.failure(
                IllegalArgumentException("ID ou URL de Google Doc inválido.")
            )

        val url = "${baseUrl.trimEnd('/')}/v1/documents/$docId?includeTabsContent=true"
        executeWithBackoff(
            buildRequest = {
                Request.Builder()
                    .url(url)
                    .addHeader("Authorization", "Bearer $token")
                    .get()
                    .build()
            },
            onSuccess = { bodyStr ->
                parseDocumentResponse(docId, bodyStr)
            }
        )
    }

    suspend fun createAndPopulateVocabularyDoc(
        title: String,
        lemmas: List<LemmaItem>,
        accessToken: String
    ): Result<GoogleDocExportResult> = withContext(Dispatchers.IO) {
        val token = accessToken.trim()
        if (token.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Token OAuth 2.0 não configurado (escopo $GOOGLE_DOCS_SCOPE_DRIVE_FILE).")
            )
        }
        val safeTitle = title.trim().ifBlank { "LexiCage AI — Vocabulário" }.take(120)

        // 1. POST /v1/documents (cria documento em branco)
        val createPayload = JSONObject().put("title", safeTitle).toString()
        val createResult = executeWithBackoff(
            buildRequest = {
                Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/v1/documents")
                    .addHeader("Authorization", "Bearer $token")
                    .post(createPayload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            },
            onSuccess = { bodyStr ->
                val json = JSONObject(bodyStr)
                val createdId = json.optString("documentId", "").trim()
                val revId = json.optString("revisionId", "").takeIf { it.isNotBlank() }
                if (createdId.isBlank()) {
                    throw IllegalStateException("Resposta de documents.create sem documentId.")
                }
                createdId to revId
            }
        )

        val (createdDocId, revisionId) = createResult.getOrElse { return@withContext Result.failure(it) }

        // 2. POST /v1/documents/{documentId}:batchUpdate (insere conteúdo + estilo com writeControl)
        val exportItems = lemmas.take(150)
        val (fullText, headingLength) = buildVocabularyDocumentBody(safeTitle, exportItems)
        val batchPayload = buildBatchUpdatePayload(fullText, headingLength, revisionId)

        val batchResult = executeWithBackoff(
            buildRequest = {
                Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/v1/documents/$createdDocId:batchUpdate")
                    .addHeader("Authorization", "Bearer $token")
                    .post(batchPayload.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            },
            onSuccess = { Unit }
        )

        batchResult.map {
            GoogleDocExportResult(
                documentId = createdDocId,
                title = safeTitle,
                webUrl = "https://docs.google.com/document/d/$createdDocId/edit",
                lemmasExported = exportItems.size
            )
        }
    }

    private suspend fun <T> executeWithBackoff(
        buildRequest: () -> Request,
        onSuccess: (String) -> T
    ): Result<T> {
        var attempt = 0
        while (true) {
            try {
                val request = buildRequest()
                client.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        return runCatching { onSuccess(raw) }
                    }
                    if (response.code == 429 && attempt < max429Retries) {
                        val backoffMs = computeBackoffMs(attempt, response.header("Retry-After"))
                        attempt++
                        delayFn(backoffMs)
                        // segue para próxima tentativa
                    } else {
                        return Result.failure(IllegalStateException(mapHttpError(response.code, raw)))
                    }
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                return Result.failure(e)
            }
        }
    }

    private fun computeBackoffMs(attempt: Int, retryAfterHeader: String?): Long {
        val retryAfterSec = retryAfterHeader?.trim()?.toLongOrNull()
        if (retryAfterSec != null && retryAfterSec > 0L) {
            return (retryAfterSec * 1_000L).coerceIn(200L, MAX_BACKOFF_MS)
        }
        val expMs = (1L shl attempt.coerceAtMost(4)) * 500L
        val jitter = jitterMsProvider().coerceIn(0L, 500L)
        return min(expMs + jitter, MAX_BACKOFF_MS)
    }

    private fun mapHttpError(code: Int, rawBody: String): String {
        val apiMsg = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message")?.trim()
        }.getOrNull().orEmpty()
        return when (code) {
            401 -> "Token OAuth 2.0 inválido ou expirado (HTTP 401). Gere um novo token com escopo drive.file."
            403 -> "Sem permissão para acessar este Google Doc (HTTP 403). Com o escopo drive.file, só arquivos criados ou autorizados para o app podem ser lidos."
            404 -> "Google Doc não encontrado (HTTP 404). Verifique o link ou documentId."
            429 -> "Limite de cota da Google Docs API atingido (HTTP 429). Tente novamente em instantes."
            else -> if (apiMsg.isNotBlank()) "Erro Google Docs API (HTTP $code): $apiMsg" else "Erro Google Docs API (HTTP $code)."
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://docs.googleapis.com"
        const val GOOGLE_DOCS_SCOPE_DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"
        private const val MAX_BACKOFF_MS = 8_000L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val DOC_ID_REGEX = Regex("^[a-zA-Z0-9_-]{10,120}$")
        private val DOC_URL_REGEX = Regex("""https?://docs\.google\.com/document/(?:u/\d+/)?d/([a-zA-Z0-9_-]{10,120})""")

        /**
         * Extrai e valida o `documentId` a partir de uma URL do Google Docs ou ID puro.
         * Rejeita entradas com caracteres de path traversal ou formatos inválidos.
         */
        fun extractDocumentId(rawInput: String): String? {
            val trimmed = rawInput.trim()
            if (trimmed.isBlank()) return null
            val urlMatch = DOC_URL_REGEX.find(trimmed)
            if (urlMatch != null) {
                return urlMatch.groupValues[1]
            }
            return if (DOC_ID_REGEX.matches(trimmed)) trimmed else null
        }

        internal fun parseDocumentResponse(fallbackDocId: String, rawJson: String): GoogleDocContent {
            val root = JSONObject(rawJson)
            val docId = root.optString("documentId", fallbackDocId).ifBlank { fallbackDocId }
            val title = root.optString("title", "Google Doc").ifBlank { "Google Doc" }
            val revisionId = root.optString("revisionId", "").takeIf { it.isNotBlank() }

            val tabsArray = root.optJSONArray("tabs")
            val textParts = mutableListOf<String>()
            var tabCount = 0

            if (tabsArray != null && tabsArray.length() > 0) {
                tabCount = extractTabsRecursively(tabsArray, textParts)
            } else {
                val body = root.optJSONObject("body")
                val bodyText = extractBodyText(body)
                if (bodyText.isNotBlank()) {
                    textParts.add(bodyText)
                }
                tabCount = 1
            }

            return GoogleDocContent(
                documentId = docId,
                title = title,
                revisionId = revisionId,
                plainText = textParts.joinToString("\n\n").trim(),
                tabCount = tabCount.coerceAtLeast(1)
            )
        }

        private fun extractTabsRecursively(tabsArray: JSONArray, outParts: MutableList<String>): Int {
            var count = 0
            for (i in 0 until tabsArray.length()) {
                val tabObj = tabsArray.optJSONObject(i) ?: continue
                count++
                val props = tabObj.optJSONObject("tabProperties")
                val tabTitle = props?.optString("title", "")?.trim().orEmpty()
                val docTab = tabObj.optJSONObject("documentTab")
                val tabText = extractBodyText(docTab?.optJSONObject("body"))
                if (tabText.isNotBlank()) {
                    if (tabTitle.isNotBlank()) {
                        outParts.add("## $tabTitle\n$tabText")
                    } else {
                        outParts.add(tabText)
                    }
                }
                val childTabs = tabObj.optJSONArray("childTabs")
                if (childTabs != null && childTabs.length() > 0) {
                    count += extractTabsRecursively(childTabs, outParts)
                }
            }
            return count
        }

        private fun extractBodyText(bodyObj: JSONObject?): String {
            if (bodyObj == null) return ""
            val content = bodyObj.optJSONArray("content") ?: return ""
            val sb = StringBuilder()
            for (i in 0 until content.length()) {
                val elem = content.optJSONObject(i) ?: continue
                val paragraph = elem.optJSONObject("paragraph")
                if (paragraph != null) {
                    val elements = paragraph.optJSONArray("elements") ?: continue
                    for (j in 0 until elements.length()) {
                        val run = elements.optJSONObject(j)?.optJSONObject("textRun") ?: continue
                        val txt = run.optString("content", "")
                        if (txt.isNotEmpty()) sb.append(txt)
                    }
                }
            }
            return sb.toString().trim()
        }

        internal fun buildVocabularyDocumentBody(
            title: String,
            lemmas: List<LemmaItem>
        ): Pair<String, Int> {
            val header = "$title\n"
            val sb = StringBuilder(header)
            sb.append("Exportado pelo LexiCage AI (${lemmas.size} lemas)\n\n")
            for (item in lemmas) {
                val trans = item.translation.ifBlank { "—" }
                sb.append("• ${item.lemma} (${item.pos}) — $trans [SRS ${item.retentionState}/3]\n")
                if (item.exampleSentence.isNotBlank()) {
                    sb.append("  Exemplo: ${item.exampleSentence.trim()}\n")
                }
            }
            return sb.toString() to header.length
        }

        internal fun buildBatchUpdatePayload(
            fullText: String,
            headingLength: Int,
            requiredRevisionId: String?
        ): JSONObject {
            val requests = JSONArray().apply {
                put(
                    JSONObject().put(
                        "insertText",
                        JSONObject().apply {
                            put("location", JSONObject().put("index", 1))
                            put("text", fullText)
                        }
                    )
                )
                if (headingLength > 1) {
                    put(
                        JSONObject().put(
                            "updateTextStyle",
                            JSONObject().apply {
                                put(
                                    "range",
                                    JSONObject().apply {
                                        put("startIndex", 1)
                                        put("endIndex", 1 + headingLength)
                                    }
                                )
                                put(
                                    "textStyle",
                                    JSONObject().apply {
                                        put("bold", true)
                                        put(
                                            "fontSize",
                                            JSONObject().apply {
                                                put("magnitude", 16)
                                                put("unit", "PT")
                                            }
                                        )
                                    }
                                )
                                put("fields", "bold,fontSize")
                            }
                        )
                    )
                }
            }
            return JSONObject().apply {
                put("requests", requests)
                if (!requiredRevisionId.isNullOrBlank()) {
                    put(
                        "writeControl",
                        JSONObject().put("requiredRevisionId", requiredRevisionId)
                    )
                }
            }
        }
    }
}
