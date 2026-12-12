package com.example.data.cache

import android.content.Context
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Collections
import java.util.Locale

class LemmaCacheManager private constructor(context: Context) {
    private val db = LemmaCacheDatabase.getInstance(context)
    private val dao = db.cachedLemmaDao()
    private val scope = CoroutineScope(Dispatchers.IO)
    private val memoryCache: MutableMap<String, List<CachedLemmaItem>> = Collections.synchronizedMap(
        object : LinkedHashMap<String, List<CachedLemmaItem>>(64, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<CachedLemmaItem>>?): Boolean {
                return size > 64
            }
        }
    )

    private val _totalHits = MutableStateFlow(0)
    val totalHits: StateFlow<Int> = _totalHits.asStateFlow()

    private val _lastCacheHit = MutableStateFlow<String?>(null)
    val lastCacheHit: StateFlow<String?> = _lastCacheHit.asStateFlow()

    val recentExtractions: Flow<List<CachedLemmaExtraction>> = dao.getRecentExtractions(limit = 15)
    val totalCachedCount: Flow<Int> = dao.getCacheCount()

    fun computeHash(text: String, languageCode: String): String {
        val normalized = languageCode.trim().lowercase(Locale.ROOT) + ":" +
            text.trim().replace(Regex("\\s+"), " ")
        val bytes = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    suspend fun getCachedLemmas(text: String, languageCode: String): List<CachedLemmaItem>? =
        withContext(Dispatchers.IO) {
            if (text.isBlank()) return@withContext null
            val hash = computeHash(text, languageCode)
            memoryCache[hash]?.let { memHit ->
                _totalHits.value = _totalHits.value + 1
                _lastCacheHit.value = text.take(60).replace("\n", " ").trim()
                scope.launch {
                    try {
                        dao.incrementHit(hash)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        AppErrorReporter.report(
                            domain = ErrorDomain.STORAGE_SECURITY,
                            code = "ERR-LEMMA-CACHE-IO",
                            operation = "LemmaCacheManager.incrementHit",
                            throwable = t,
                            userMessage = "Falha ao atualizar contador do cache de lemas.",
                            severity = ErrorSeverity.WARN
                        )
                    }
                }
                return@withContext memHit
            }
            val cached = dao.getCachedExtraction(hash) ?: return@withContext null
            dao.incrementHit(hash)
            _totalHits.value = _totalHits.value + 1
            _lastCacheHit.value = cached.textSnippet
            val parsed = parseJsonToLemmas(cached.lemasJson)
            if (parsed.isNotEmpty()) {
                memoryCache[hash] = parsed
            }
            parsed
        }

    suspend fun putCachedLemmas(
        text: String,
        languageCode: String,
        lemmas: List<CachedLemmaItem>
    ) = withContext(Dispatchers.IO) {
        if (text.isBlank() || lemmas.isEmpty()) return@withContext
        val hash = computeHash(text, languageCode)
        memoryCache[hash] = lemmas
        val snippet = text.take(60).replace("\n", " ").trim()
        val json = serializeLemmasToJson(lemmas)
        val entry = CachedLemmaExtraction(
            textHash = hash,
            textSnippet = snippet,
            languageCode = languageCode,
            lemasJson = json,
            lemmaCount = lemmas.size,
            timestamp = System.currentTimeMillis(),
            hitCount = 1
        )
        dao.insertCache(entry)
    }

    fun clearCache() {
        memoryCache.clear()
        scope.launch {
            try {
                dao.clearCache()
                _totalHits.value = 0
                _lastCacheHit.value = null
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                AppErrorReporter.report(
                    domain = ErrorDomain.STORAGE_SECURITY,
                    code = "ERR-LEMMA-CACHE-IO",
                    operation = "LemmaCacheManager.clearCache",
                    throwable = t,
                    userMessage = "Falha ao limpar cache de lemas no banco.",
                    severity = ErrorSeverity.WARN
                )
            }
        }
    }

    private fun serializeLemmasToJson(lemmas: List<CachedLemmaItem>): String {
        val array = JSONArray()
        for (item in lemmas) {
            val obj = JSONObject()
            obj.put("lemma", item.lemma)
            obj.put("pos", item.pos)
            obj.put("translation", item.translation)
            obj.put("count", item.count)
            array.put(obj)
        }
        return array.toString()
    }

    private fun parseJsonToLemmas(json: String): List<CachedLemmaItem> {
        val list = mutableListOf<CachedLemmaItem>()
        try {
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val lemma = obj.optString("lemma")
                val pos = obj.optString("pos", "NOUN")
                val translation = obj.optString("translation", "")
                val count = obj.optInt("count", 1)
                list.add(CachedLemmaItem(lemma = lemma, pos = pos, translation = translation, count = count))
            }
        } catch (e: Exception) {
            AppErrorReporter.report(
                domain = ErrorDomain.STORAGE_SECURITY,
                code = "ERR-LEMMA-CACHE-PARSE",
                operation = "LemmaCacheManager.parseJsonToLemmas",
                throwable = e,
                userMessage = "Registro corrompido no cache de lemas.",
                severity = ErrorSeverity.WARN
            )
        }
        return list
    }

    companion object {
        @Volatile
        private var INSTANCE: LemmaCacheManager? = null

        fun getInstance(context: Context): LemmaCacheManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LemmaCacheManager(context.applicationContext).also { INSTANCE = it }
            }
        }

        fun resetForTesting() {
            synchronized(this) {
                INSTANCE = null
            }
        }
    }
}
