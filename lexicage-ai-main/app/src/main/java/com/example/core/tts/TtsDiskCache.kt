package com.example.core.tts

import android.content.Context
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import java.io.File
import java.security.MessageDigest
import java.util.Locale

/**
 * Cache LRU em disco em `cacheDir/tts_cache` com teto estrito de 50 MB
 * e poda automática para abaixo de 40 MB (Parte C - Passo 2).
 */
class TtsDiskCache(
    private val cacheDir: File,
    private val maxSizeBytes: Long = DEFAULT_MAX_SIZE_BYTES,
    private val trimTargetBytes: Long = DEFAULT_TRIM_TARGET_BYTES
) {
    constructor(context: Context) : this(
        File(context.cacheDir, "tts_cache")
    )

    init {
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }
    }

    companion object {
        const val DEFAULT_MAX_SIZE_BYTES: Long = 50L * 1024L * 1024L
        const val DEFAULT_TRIM_TARGET_BYTES: Long = 40L * 1024L * 1024L

        fun computeKey(provider: String, voiceId: String, speed: Float, cleanSentence: String): String =
            computeKey(
                provider = provider,
                voiceId = voiceId,
                speed = speed,
                cleanSentence = cleanSentence,
                locale = "",
                stylePrompt = ""
            )

        fun computeKey(
            provider: String,
            voiceId: String,
            speed: Float,
            cleanSentence: String,
            locale: String,
            stylePrompt: String
        ): String {
            val formattedSpeed = String.format(Locale.US, "%.2f", speed)
            val payload = "$provider|$voiceId|$formattedSpeed|$locale|$stylePrompt|$cleanSentence"
            val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
            val sb = StringBuilder(digest.size * 2)
            for (b in digest) {
                sb.append(String.format(Locale.US, "%02x", b))
            }
            return sb.toString()
        }

        fun extensionForMime(mimeType: String?): String {
            val clean = mimeType.orEmpty().lowercase(Locale.ROOT)
            return when {
                "mpeg" in clean || "mp3" in clean -> "mp3"
                "wav" in clean || "pcm" in clean || "l16" in clean -> "wav"
                else -> "ogg"
            }
        }
    }

    @Synchronized
    fun get(key: String): File? {
        val candidates = listOf("ogg", "mp3", "wav")
        for (ext in candidates) {
            val file = File(cacheDir, "$key.$ext")
            if (file.exists() && file.length() > 0L) {
                file.setLastModified(System.currentTimeMillis())
                return file
            }
        }
        return null
    }

    @Synchronized
    fun putAtomic(key: String, extension: String, bytes: ByteArray): File {
        if (!cacheDir.exists()) cacheDir.mkdirs()
        val ext = extension.trim().trimStart('.').ifBlank { "ogg" }
        val tmpFile = File(cacheDir, "$key.$ext.tmp.${System.nanoTime()}")
        val finalFile = File(cacheDir, "$key.$ext")
        return try {
            tmpFile.writeBytes(bytes)
            if (finalFile.exists()) {
                finalFile.delete()
            }
            if (!tmpFile.renameTo(finalFile)) {
                tmpFile.copyTo(finalFile, overwrite = true)
                tmpFile.delete()
            }
            finalFile.setLastModified(System.currentTimeMillis())
            evictIfNeeded()
            finalFile
        } catch (t: Throwable) {
            runCatching { tmpFile.delete() }
            AppErrorReporter.report(
                domain = ErrorDomain.STORAGE_SECURITY,
                code = "ERR-TTS-CACHE-IO",
                operation = "TtsDiskCache.putAtomic",
                throwable = t,
                userMessage = "Falha ao gravar áudio no cache LRU em disco.",
                severity = ErrorSeverity.WARN
            )
            throw t
        }
    }

    @Synchronized
    fun promoteTempFileAtomic(key: String, extension: String, tempFile: File): File {
        if (!cacheDir.exists()) cacheDir.mkdirs()
        val ext = extension.trim().trimStart('.').ifBlank { "ogg" }
        val finalFile = File(cacheDir, "$key.$ext")
        return try {
            if (finalFile.exists()) {
                finalFile.delete()
            }
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }
            finalFile.setLastModified(System.currentTimeMillis())
            evictIfNeeded()
            finalFile
        } catch (t: Throwable) {
            AppErrorReporter.report(
                domain = ErrorDomain.STORAGE_SECURITY,
                code = "ERR-TTS-CACHE-IO",
                operation = "TtsDiskCache.promoteTempFileAtomic",
                throwable = t,
                userMessage = "Falha ao promover arquivo temporário no cache TTS.",
                severity = ErrorSeverity.WARN
            )
            throw t
        }
    }

    @Synchronized
    fun currentSizeBytes(): Long {
        return cacheDir.listFiles()
            ?.filter { it.isFile && !it.name.contains(".tmp.") }
            ?.sumOf { it.length() }
            ?: 0L
    }

    @Synchronized
    fun evictIfNeeded() {
        val files = cacheDir.listFiles()
            ?.filter { it.isFile && !it.name.contains(".tmp.") }
            ?: return
        var total = files.sumOf { it.length() }
        if (total <= maxSizeBytes) return

        val ordered = files.sortedBy { it.lastModified() }
        for (file in ordered) {
            val size = file.length()
            if (file.delete()) {
                total -= size
                if (total <= trimTargetBytes) break
            }
        }
    }

    @Synchronized
    fun clear() {
        cacheDir.listFiles()?.forEach { runCatching { it.delete() } }
    }
}
