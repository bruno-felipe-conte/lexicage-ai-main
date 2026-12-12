package com.example.data.plugins

import android.content.Context
import com.example.data.LyricTimedToken
import com.example.data.LyricTrackSample
import com.example.data.PluginRegistry
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * Motor de sincronia lírica, parser polimórfico (.lrc e JSON word_timestamps)
 * e persistência local de faixas de áudio importadas (E27 / RF-59, RF-60).
 */
object LyricSyncManager {

    private const val TRACKS_FILENAME = "user_lyric_tracks.json"

    /**
     * Identifica e faz o parse polimórfico de texto de legendas sincronizadas.
     * Suporta JSON de timestamps (Whisper/faster-whisper), formato .lrc padrão e fallback em texto plano.
     */
    fun parseLyrics(content: String): List<LyricTimedToken> {
        val trimmed = content.trim()
        if (trimmed.isBlank()) return emptyList()

        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            val jsonTokens = runCatching { parseJsonWordTimestamps(trimmed) }.getOrNull()
            if (!jsonTokens.isNullOrEmpty()) return jsonTokens
        }

        val lrcTokens = runCatching { parseLrc(trimmed) }.getOrNull()
        if (!lrcTokens.isNullOrEmpty()) return lrcTokens

        return parsePlainTextFallback(trimmed)
    }

    /**
     * Parser para formato padrão .lrc: `[mm:ss.xx] Texto da frase`
     */
    fun parseLrc(lrcText: String): List<LyricTimedToken> {
        val tokens = mutableListOf<LyricTimedToken>()
        val lrcRegex = Regex("""\[(\d{1,2}):(\d{2}(?:\.\d{1,3})?)\](.*)""")

        val lines = lrcText.lines()
        for (line in lines) {
            val match = lrcRegex.matchEntire(line.trim()) ?: continue
            val min = match.groupValues[1].toDoubleOrNull() ?: 0.0
            val sec = match.groupValues[2].toDoubleOrNull() ?: 0.0
            val lineStartTime = min * 60.0 + sec
            val text = match.groupValues[3].trim()
            if (text.isBlank()) continue

            val words = text.split(Regex("""\s+""")).filter { it.isNotBlank() }
            if (words.isEmpty()) continue

            val step = 0.45 // aproximação de duração por palavra na linha
            for ((idx, word) in words.withIndex()) {
                val tokenTime = lineStartTime + (idx * step)
                val isBlank = word.length > 5 && (idx % 3 == 0)
                tokens.add(
                    LyricTimedToken(
                        w = word,
                        t = Math.round(tokenTime * 100.0) / 100.0,
                        blank = isBlank
                    )
                )
            }
        }
        return tokens.sortedBy { it.t }
    }

    /**
     * Parser para JSON word_timestamps (saída compatível com Whisper e music-lyrics-transcriber).
     */
    fun parseJsonWordTimestamps(jsonText: String): List<LyricTimedToken> {
        val tokens = mutableListOf<LyricTimedToken>()

        if (jsonText.startsWith("[")) {
            val array = JSONArray(jsonText)
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val word = item.optString("w").ifBlank { item.optString("word") }
                val time = if (item.has("t")) item.optDouble("t") else item.optDouble("start", 0.0)
                val blank = item.optBoolean("blank", false)
                if (word.isNotBlank()) {
                    tokens.add(LyricTimedToken(word, Math.round(time * 100.0) / 100.0, blank))
                }
            }
            return tokens.sortedBy { it.t }
        }

        val root = JSONObject(jsonText)
        if (root.has("segments")) {
            val segments = root.getJSONArray("segments")
            for (s in 0 until segments.length()) {
                val seg = segments.getJSONObject(s)
                if (seg.has("words")) {
                    val wordsArr = seg.getJSONArray("words")
                    for (w in 0 until wordsArr.length()) {
                        val wordObj = wordsArr.getJSONObject(w)
                        val word = wordObj.optString("word").trim()
                        val start = wordObj.optDouble("start", 0.0)
                        if (word.isNotBlank()) {
                            tokens.add(LyricTimedToken(word, Math.round(start * 100.0) / 100.0, false))
                        }
                    }
                }
            }
        }
        return tokens.sortedBy { it.t }
    }

    private fun parsePlainTextFallback(text: String): List<LyricTimedToken> {
        val words = text.split(Regex("""\s+""")).filter { it.isNotBlank() }
        var currentT = 0.5
        return words.mapIndexed { idx, w ->
            val token = LyricTimedToken(w, Math.round(currentT * 100.0) / 100.0, idx % 4 == 0 && w.length > 4)
            currentT += 0.5
            token
        }
    }

    /**
     * Salva faixa de áudio e letra do usuário localmente em JSON (`filesDir`).
     */
    fun saveUserTrack(context: Context, track: LyricTrackSample) {
        val existing = loadUserTracks(context).toMutableList()
        existing.removeAll { it.id == track.id }
        existing.add(0, track)

        val array = JSONArray()
        for (t in existing) {
            val obj = JSONObject().apply {
                put("id", t.id)
                put("title", t.title)
                put("artistOrSource", t.artistOrSource)
                put("audioUri", t.audioUri ?: "")
                val tokensArr = JSONArray()
                for (tok in t.tokens) {
                    tokensArr.put(
                        JSONObject().apply {
                            put("w", tok.w)
                            put("t", tok.t)
                            put("blank", tok.blank)
                        }
                    )
                }
                put("tokens", tokensArr)
            }
            array.put(obj)
        }

        val targetFile = File(context.filesDir, TRACKS_FILENAME)
        targetFile.writeText(array.toString(), Charsets.UTF_8)
    }

    /**
     * Carrega faixas importadas pelo usuário salvas localmente.
     */
    fun loadUserTracks(context: Context): List<LyricTrackSample> {
        val targetFile = File(context.filesDir, TRACKS_FILENAME)
        if (!targetFile.exists()) return emptyList()

        return runCatching {
            val content = targetFile.readText(Charsets.UTF_8)
            val array = JSONArray(content)
            val list = mutableListOf<LyricTrackSample>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.getString("id")
                val title = obj.getString("title")
                val artist = obj.optString("artistOrSource", "Áudio Local")
                val audioUri = obj.optString("audioUri").ifBlank { null }
                val tokensArr = obj.getJSONArray("tokens")
                val tokens = mutableListOf<LyricTimedToken>()
                for (j in 0 until tokensArr.length()) {
                    val tokObj = tokensArr.getJSONObject(j)
                    tokens.add(
                        LyricTimedToken(
                            w = tokObj.getString("w"),
                            t = tokObj.getDouble("t"),
                            blank = tokObj.optBoolean("blank", false)
                        )
                    )
                }
                list.add(LyricTrackSample(id, title, artist, tokens, audioUri))
            }
            list
        }.getOrDefault(emptyList())
    }

    fun getAllTracks(
        context: Context,
        targetLanguage: String? = null
    ): List<LyricTrackSample> {
        val user = loadUserTracks(context)
        val curated = targetLanguage
            ?.takeIf { it.isNotBlank() }
            ?.let { com.example.core.language.LanguageCatalog.curatedLyricsFor(it) }
            .orEmpty()
            .map { c ->
                LyricTrackSample(
                    id = c.id,
                    title = c.title,
                    artistOrSource = c.subtitle,
                    tokens = c.tokens.map { LyricTimedToken(w = it.word, t = it.timestampSec, blank = it.blank) }
                )
            }
        return user + curated
    }
}
