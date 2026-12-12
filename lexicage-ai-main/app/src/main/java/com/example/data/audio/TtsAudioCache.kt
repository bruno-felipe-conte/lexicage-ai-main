package com.example.data.audio

import android.content.Context
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import java.io.File
import java.security.MessageDigest

/**
 * Cache em duas camadas para amostras de áudio TTS (BUR-04 + E41):
 * - L1 RAM (LRU puro em memória, teto de 4 MB) para resposta em < 1ms sem tocar o disco;
 * - L2 Disco LRU (teto padrão de 20 MB) em `cacheDir/audio_tts`.
 */
class TtsAudioCache(
    private val cacheDir: File,
    private val maxSizeBytes: Long = 20 * 1024 * 1024L // 20 MB padrão
) {
    constructor(context: Context, maxSizeBytes: Long = 20 * 1024 * 1024L) : this(
        File(context.cacheDir, "audio_tts"),
        maxSizeBytes
    )

    private val maxMemoryBytes: Long = 4L * 1024L * 1024L
    private var currentMemoryBytes: Long = 0L
    private val memoryCache = LinkedHashMap<String, ByteArray>(32, 0.75f, true)

    private fun putInMemoryLocked(key: String, bytes: ByteArray) {
        if (bytes.isEmpty() || bytes.size > maxMemoryBytes) return
        val prev = memoryCache.remove(key)
        if (prev != null) {
            currentMemoryBytes -= prev.size
        }
        memoryCache[key] = bytes
        currentMemoryBytes += bytes.size
        val iter = memoryCache.entries.iterator()
        while (currentMemoryBytes > maxMemoryBytes && iter.hasNext()) {
            val eldest = iter.next()
            currentMemoryBytes -= eldest.value.size
            iter.remove()
        }
    }

    private fun removeFromMemoryLocked(key: String) {
        memoryCache.remove(key)?.let { currentMemoryBytes -= it.size }
    }

    private fun clearMemoryLocked() {
        memoryCache.clear()
        currentMemoryBytes = 0L
    }

    init {
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }
    }

    companion object {
        fun computeKey(text: String, rate: Float = 1.0f, pitch: Float = 1.0f, locale: String = ""): String {
            val cleanLocale = locale.trim()
            val input = if (cleanLocale.isBlank()) {
                "$text|$rate|$pitch"
            } else {
                "$text|$rate|$pitch|$cleanLocale"
            }
            val md = MessageDigest.getInstance("SHA-256")
            val digest = md.digest(input.toByteArray(Charsets.UTF_8))
            return digest.fold("") { str, it -> str + "%02x".format(it) }
        }
    }

    @Synchronized
    fun hasInMemory(key: String): Boolean = memoryCache.containsKey(key)

    @Synchronized
    fun getAudioBytes(key: String): ByteArray? {
        memoryCache[key]?.let { return it }
        val diskFile = getAudio(key) ?: return null
        val bytes = AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.STORAGE_SECURITY,
            code = "ERR-AUDIO-CACHE-IO",
            operation = "TtsAudioCache.getAudioBytes",
            userMessage = "Falha ao ler arquivo de áudio em cache.",
            severity = ErrorSeverity.WARN
        ) {
            diskFile.readBytes()
        }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
        putInMemoryLocked(key, bytes)
        return bytes
    }

    @Synchronized
    fun warmMemory(key: String): Boolean {
        if (memoryCache.containsKey(key)) return true
        return getAudioBytes(key) != null
    }

    @Synchronized
    fun trimMemory() {
        clearMemoryLocked()
    }

    @Synchronized
    fun hasAudio(key: String): Boolean {
        if (memoryCache.containsKey(key)) return true
        val file = File(cacheDir, "$key.wav")
        return file.exists() && file.length() > 0
    }

    @Synchronized
    fun getAudio(key: String): File? {
        val file = File(cacheDir, "$key.wav")
        return if (file.exists() && file.length() > 0) {
            file.setLastModified(System.currentTimeMillis())
            file
        } else {
            null
        }
    }

    @Synchronized
    fun saveAudio(key: String, audioBytes: ByteArray): File {
        return try {
            trimToSize(maxSizeBytes - audioBytes.size)
            val file = File(cacheDir, "$key.wav")
            file.writeBytes(audioBytes)
            file.setLastModified(System.currentTimeMillis())
            putInMemoryLocked(key, audioBytes)
            file
        } catch (t: Throwable) {
            AppErrorReporter.report(
                domain = ErrorDomain.STORAGE_SECURITY,
                code = "ERR-AUDIO-CACHE-IO",
                operation = "TtsAudioCache.saveAudio",
                throwable = t,
                userMessage = "Falha ao salvar áudio TTS no cache.",
                severity = ErrorSeverity.WARN
            )
            throw t
        }
    }

    @Synchronized
    fun currentSizeBytes(): Long {
        return cacheDir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    @Synchronized
    fun trimToSize(targetBytes: Long) {
        val files = cacheDir.listFiles() ?: return
        var currentSize = files.sumOf { it.length() }
        if (currentSize <= targetBytes) return

        val sortedFiles = files.sortedBy { it.lastModified() }
        for (f in sortedFiles) {
            val length = f.length()
            if (f.delete()) {
                removeFromMemoryLocked(f.nameWithoutExtension)
                currentSize -= length
                if (currentSize <= targetBytes) break
            }
        }
    }

    @Synchronized
    fun clear() {
        clearMemoryLocked()
        cacheDir.listFiles()?.forEach { it.delete() }
    }
}
