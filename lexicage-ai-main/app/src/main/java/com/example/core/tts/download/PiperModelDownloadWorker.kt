package com.example.core.tts.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.core.tts.PiperInstallState
import com.example.core.tts.PiperModelSpec
import com.example.core.tts.VoiceCatalog
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import okhttp3.Request
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

/**
 * Gerenciador de armazenamento em disco para modelos Piper (`filesDir/tts_models/<modelId>`),
 * com download via pasta `.downloading`, verificação SHA-256 e promoção atômica.
 */
class PiperModelStorageManager(context: Context) {

    private val rootDir = File(context.applicationContext.filesDir, "tts_models").apply {
        if (!exists()) mkdirs()
    }

    fun modelDir(modelId: String): File = File(rootDir, modelId)

    fun downloadingDir(modelId: String): File = File(rootDir, "$modelId.downloading")

    fun isInstalled(spec: PiperModelSpec): Boolean {
        val dir = modelDir(spec.id)
        if (!dir.exists() || !dir.isDirectory) return false
        val modelFile = File(dir, spec.modelFileName)
        val tokensFile = File(dir, spec.tokensFileName)
        return modelFile.exists() && modelFile.length() > 0L && tokensFile.exists() && tokensFile.length() > 0L
    }

    fun getInstalledSizeBytes(spec: PiperModelSpec): Long {
        if (!isInstalled(spec)) return 0L
        return directorySizeBytes(modelDir(spec.id))
    }

    fun snapshotInstallStates(): Map<String, PiperInstallState> {
        return VoiceCatalog.piperModels.associate { spec ->
            val state = if (isInstalled(spec)) {
                PiperInstallState.Installed(getInstalledSizeBytes(spec))
            } else {
                PiperInstallState.NotInstalled
            }
            spec.id to state
        }
    }

    fun deleteModel(modelId: String): Boolean {
        val d1 = modelDir(modelId).deleteRecursively()
        val d2 = downloadingDir(modelId).deleteRecursively()
        return d1 || d2
    }

    fun extractArchiveToStaging(
        archiveFile: File,
        sourceUrl: String,
        spec: PiperModelSpec,
        stagingDir: File
    ): Boolean {
        if (!archiveFile.exists() || !archiveFile.isFile || archiveFile.length() <= 0L) {
            return false
        }
        val urlLower = sourceUrl.substringBefore('?').lowercase(Locale.ROOT)
        val header = readMagicBytes(archiveFile, 4)

        val isBzip2 = (header.size >= 3 && header[0] == 'B'.code.toByte() && header[1] == 'Z'.code.toByte() && header[2] == 'h'.code.toByte()) ||
            urlLower.endsWith(".tar.bz2") || urlLower.endsWith(".tbz2") || urlLower.endsWith(".bz2")
        val isGzip = (header.size >= 2 && header[0] == 0x1F.toByte() && header[1] == 0x8B.toByte()) ||
            urlLower.endsWith(".tar.gz") || urlLower.endsWith(".tgz")
        val isZip = (header.size >= 2 && header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte()) ||
            urlLower.endsWith(".zip")

        val extracted = when {
            isBzip2 -> runCatching {
                FileInputStream(archiveFile).use { fis ->
                    BufferedInputStream(fis).use { bis ->
                        BZip2CompressorInputStream(bis).use { bzIn ->
                            TarArchiveInputStream(bzIn).use { tarIn ->
                                extractTarStream(tarIn, stagingDir)
                            }
                        }
                    }
                }
            }.getOrDefault(false)
            isGzip -> runCatching {
                FileInputStream(archiveFile).use { fis ->
                    BufferedInputStream(fis).use { bis ->
                        GZIPInputStream(bis).use { gzIn ->
                            TarArchiveInputStream(gzIn).use { tarIn ->
                                extractTarStream(tarIn, stagingDir)
                            }
                        }
                    }
                }
            }.getOrDefault(false)
            isZip -> runCatching {
                FileInputStream(archiveFile).use { fis ->
                    BufferedInputStream(fis).use { bis ->
                        ZipInputStream(bis).use { zipIn ->
                            extractZipStream(zipIn, stagingDir)
                        }
                    }
                }
            }.getOrDefault(false)
            urlLower.endsWith(".onnx") || spec.modelFileName.endsWith(".onnx", ignoreCase = true) -> {
                val target = File(stagingDir, spec.modelFileName)
                if (target.exists()) target.delete()
                archiveFile.renameTo(target)
            }
            else -> false
        }

        if (!extracted) return false

        if (archiveFile.exists()) {
            archiveFile.delete()
        }
        flattenSingleNestedModelDir(spec, stagingDir)
        return true
    }

    private fun extractTarStream(tarIn: TarArchiveInputStream, stagingDir: File): Boolean {
        val canonicalRoot = canonicalDirPrefix(stagingDir)
        var entries = 0
        var totalBytes = 0L
        val buffer = ByteArray(16 * 1024)

        while (true) {
            val entry = tarIn.nextEntry ?: break
            entries++
            if (entries > MAX_ARCHIVE_ENTRIES) return false
            if (entry.isSymbolicLink || entry.isLink) continue

            val relPath = normalizeArchiveRelativePath(entry.name) ?: return false
            if (relPath.isEmpty()) continue

            val destFile = File(stagingDir, relPath)
            val canonicalDest = destFile.canonicalPath
            if (!canonicalDest.startsWith(canonicalRoot)) return false

            if (entry.isDirectory) {
                destFile.mkdirs()
                continue
            }

            destFile.parentFile?.mkdirs()
            FileOutputStream(destFile).use { out ->
                while (true) {
                    val read = tarIn.read(buffer)
                    if (read == -1) break
                    totalBytes += read
                    if (totalBytes > MAX_EXTRACTED_BYTES) return false
                    out.write(buffer, 0, read)
                }
            }
        }
        return entries > 0
    }

    private fun extractZipStream(zipIn: ZipInputStream, stagingDir: File): Boolean {
        val canonicalRoot = canonicalDirPrefix(stagingDir)
        var entries = 0
        var totalBytes = 0L
        val buffer = ByteArray(16 * 1024)

        while (true) {
            val entry = zipIn.nextEntry ?: break
            entries++
            if (entries > MAX_ARCHIVE_ENTRIES) return false

            val relPath = normalizeArchiveRelativePath(entry.name) ?: return false
            if (relPath.isEmpty()) {
                zipIn.closeEntry()
                continue
            }

            val destFile = File(stagingDir, relPath)
            val canonicalDest = destFile.canonicalPath
            if (!canonicalDest.startsWith(canonicalRoot)) return false

            if (entry.isDirectory) {
                destFile.mkdirs()
            } else {
                destFile.parentFile?.mkdirs()
                FileOutputStream(destFile).use { out ->
                    while (true) {
                        val read = zipIn.read(buffer)
                        if (read == -1) break
                        totalBytes += read
                        if (totalBytes > MAX_EXTRACTED_BYTES) return false
                        out.write(buffer, 0, read)
                    }
                }
            }
            zipIn.closeEntry()
        }
        return entries > 0
    }

    private fun flattenSingleNestedModelDir(spec: PiperModelSpec, stagingDir: File) {
        val directModel = File(stagingDir, spec.modelFileName)
        if (directModel.exists() && directModel.length() > 0L) return

        val foundModel = stagingDir.walkTopDown()
            .firstOrNull { it.isFile && it.name == spec.modelFileName && it.length() > 0L }
            ?: return
        val sourceRoot = foundModel.parentFile ?: return
        if (sourceRoot.canonicalPath == stagingDir.canonicalPath) return

        sourceRoot.listFiles()?.forEach { child ->
            val target = File(stagingDir, child.name)
            if (target.exists()) target.deleteRecursively()
            if (!child.renameTo(target)) {
                child.copyRecursively(target, overwrite = true)
                child.deleteRecursively()
            }
        }
        if (sourceRoot.exists() && sourceRoot.listFiles().isNullOrEmpty()) {
            sourceRoot.deleteRecursively()
        }
    }

    fun promoteArchiveOrDirectoryFromStaging(
        spec: PiperModelSpec,
        stagingDir: File,
        expectedSha256: String? = spec.expectedSha256,
        downloadedFileForChecksum: File? = null
    ): Boolean {
        if (!expectedSha256.isNullOrBlank() && downloadedFileForChecksum != null) {
            val actual = computeSha256(downloadedFileForChecksum)
            if (!actual.equals(expectedSha256.trim(), ignoreCase = true)) {
                stagingDir.deleteRecursively()
                return false
            }
        }
        val modelExists = File(stagingDir, spec.modelFileName).let { it.exists() && it.length() > 0L }
        val tokensExists = File(stagingDir, spec.tokensFileName).let { it.exists() && it.length() > 0L }
        if (!modelExists || !tokensExists) {
            stagingDir.deleteRecursively()
            return false
        }

        val finalDir = modelDir(spec.id)
        if (finalDir.exists()) {
            finalDir.deleteRecursively()
        }
        val promoted = stagingDir.renameTo(finalDir)
        if (!promoted) {
            stagingDir.copyRecursively(finalDir, overwrite = true)
            stagingDir.deleteRecursively()
        }
        return isInstalled(spec)
    }

    companion object {
        private const val MAX_ARCHIVE_ENTRIES = 2048
        private const val MAX_EXTRACTED_BYTES = 250L * 1024L * 1024L

        internal fun canonicalDirPrefix(dir: File): String {
            val path = dir.canonicalPath
            return if (path.endsWith(File.separator)) path else path + File.separator
        }

        internal fun normalizeArchiveRelativePath(rawName: String): String? {
            val unixPath = rawName.replace('\\', '/').trim()
            if (unixPath.isEmpty()) return ""
            if (unixPath.startsWith("/")) return null
            val rawSegments = unixPath.split('/').filter { it.isNotEmpty() && it != "." }
            if (rawSegments.any { it == ".." }) return null
            return rawSegments.joinToString("/")
        }

        private fun readMagicBytes(file: File, count: Int): ByteArray {
            return runCatching {
                FileInputStream(file).use { fis ->
                    val buf = ByteArray(count)
                    val read = fis.read(buf)
                    if (read > 0) buf.copyOf(read) else ByteArray(0)
                }
            }.getOrDefault(ByteArray(0))
        }

        fun computeSha256(file: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buffer = ByteArray(8192)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    md.update(buffer, 0, read)
                }
            }
            return md.digest().joinToString("") { String.format(Locale.US, "%02x", it) }
        }

        private fun directorySizeBytes(dir: File): Long {
            if (!dir.exists()) return 0L
            return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
    }
}

class PiperModelDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    override suspend fun doWork(): Result {
        val modelId = inputData.getString(KEY_MODEL_ID)?.trim().orEmpty()
        val spec = VoiceCatalog.piperModels.firstOrNull { it.id == modelId } ?: return Result.failure()
        val url = inputData.getString(KEY_OVERRIDE_URL)?.takeIf { it.isNotBlank() } ?: spec.downloadUrl
        val expectedSha = inputData.getString(KEY_EXPECTED_SHA256) ?: spec.expectedSha256

        val notificationId = NOTIFICATION_BASE_ID + (modelId.hashCode() and 0x0FFF)
        runCatching {
            setForeground(createForegroundInfo(notificationId, spec.displayName, 0, "Baixando voz offline..."))
        }

        val storage = PiperModelStorageManager(applicationContext)
        val stagingDir = storage.downloadingDir(spec.id).apply {
            if (!exists()) mkdirs()
        }
        clearNonPartFiles(stagingDir)
        val archivePartFile = File(stagingDir, PART_FILE_NAME)

        return try {
            val existingBytes = if (archivePartFile.exists() && archivePartFile.isFile) {
                archivePartFile.length().coerceAtLeast(0L)
            } else {
                0L
            }
            val reqBuilder = Request.Builder().url(url)
            if (existingBytes > 0L) {
                reqBuilder.header("Range", "bytes=$existingBytes-")
            }
            val req = reqBuilder.build()

            client.newCall(req).execute().use { resp ->
                if (resp.code == 416) {
                    archivePartFile.delete()
                    return Result.retry()
                }
                if (!resp.isSuccessful) {
                    AppErrorReporter.report(
                        domain = ErrorDomain.SPEECH_AUDIO,
                        code = "ERR-TTS-PIPER-HTTP",
                        operation = "PiperModelDownloadWorker.doWork($modelId)",
                        throwable = IllegalStateException("HTTP ${resp.code} ao baixar Piper $modelId"),
                        userMessage = "Servidor retornou HTTP ${resp.code} ao baixar voz offline ${spec.displayName}.",
                        severity = ErrorSeverity.WARN
                    )
                    return Result.retry()
                }
                val body = resp.body ?: run {
                    AppErrorReporter.report(
                        domain = ErrorDomain.SPEECH_AUDIO,
                        code = "ERR-TTS-PIPER-HTTP",
                        operation = "PiperModelDownloadWorker.doWork($modelId)",
                        throwable = IllegalStateException("Corpo HTTP vazio ao baixar Piper $modelId"),
                        userMessage = "Resposta vazia ao baixar voz offline ${spec.displayName}.",
                        severity = ErrorSeverity.WARN
                    )
                    return Result.retry()
                }

                val isPartialResume = resp.code == 206 && existingBytes > 0L
                val baseOffset = if (isPartialResume) existingBytes else 0L
                val bodyLength = body.contentLength()
                val totalBytes = if (bodyLength > 0L) baseOffset + bodyLength else -1L
                var downloaded = baseOffset
                var lastPct = -1

                body.byteStream().use { input ->
                    FileOutputStream(archivePartFile, isPartialResume).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            if (isStopped) {
                                return Result.retry()
                            }
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 88L) / totalBytes).toInt().coerceIn(0, 88)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    setProgress(
                                        Data.Builder()
                                            .putString(KEY_MODEL_ID, modelId)
                                            .putInt(KEY_PROGRESS_PERCENT, pct)
                                            .build()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!expectedSha.isNullOrBlank()) {
                val actual = PiperModelStorageManager.computeSha256(archivePartFile)
                if (!actual.equals(expectedSha.trim(), ignoreCase = true)) {
                    AppErrorReporter.report(
                        domain = ErrorDomain.SPEECH_AUDIO,
                        code = "ERR-TTS-PIPER-CHECKSUM",
                        operation = "PiperModelDownloadWorker.doWork($modelId)",
                        throwable = IllegalStateException("SHA-256 divergente para pacote Piper $modelId"),
                        userMessage = "Falha de integridade (SHA-256) ao baixar voz offline ${spec.displayName}."
                    )
                    stagingDir.deleteRecursively()
                    return Result.failure(
                        Data.Builder()
                            .putString(KEY_MODEL_ID, modelId)
                            .putString(KEY_ERROR_REASON, "checksum_mismatch")
                            .build()
                    )
                }
            }

            setProgress(
                Data.Builder()
                    .putString(KEY_MODEL_ID, modelId)
                    .putInt(KEY_PROGRESS_PERCENT, 92)
                    .build()
            )
            clearNonPartFiles(stagingDir)
            val extracted = storage.extractArchiveToStaging(
                archiveFile = archivePartFile,
                sourceUrl = url,
                spec = spec,
                stagingDir = stagingDir
            )
            val promoted = extracted && storage.promoteArchiveOrDirectoryFromStaging(
                spec = spec,
                stagingDir = stagingDir,
                expectedSha256 = null
            )
            if (!promoted) {
                AppErrorReporter.report(
                    domain = ErrorDomain.SPEECH_AUDIO,
                    code = "ERR-TTS-PIPER-PACKAGE",
                    operation = "PiperModelDownloadWorker.doWork($modelId)",
                    throwable = IllegalStateException("Pacote Piper incompleto após extração: $modelId"),
                    userMessage = "Pacote de voz offline ${spec.displayName} incompleto."
                )
                stagingDir.deleteRecursively()
                return Result.failure(
                    Data.Builder()
                        .putString(KEY_MODEL_ID, modelId)
                        .putString(KEY_ERROR_REASON, "incomplete_model_package")
                        .build()
                )
            }

            setProgress(
                Data.Builder()
                    .putString(KEY_MODEL_ID, modelId)
                    .putInt(KEY_PROGRESS_PERCENT, 100)
                    .build()
            )
            Result.success(
                Data.Builder()
                    .putString(KEY_MODEL_ID, modelId)
                    .putInt(KEY_PROGRESS_PERCENT, 100)
                    .build()
            )
        } catch (ce: CancellationException) {
            stagingDir.deleteRecursively()
            throw ce
        } catch (e: Exception) {
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-PIPER-DOWNLOAD",
                operation = "PiperModelDownloadWorker.doWork($modelId)",
                throwable = e,
                userMessage = "Erro ao baixar voz offline ${spec.displayName}; nova tentativa agendada.",
                severity = ErrorSeverity.WARN
            )
            clearNonPartFiles(stagingDir)
            Result.retry()
        }
    }

    private fun clearNonPartFiles(stagingDir: File) {
        stagingDir.listFiles()?.forEach { child ->
            if (child.name != PART_FILE_NAME) {
                child.deleteRecursively()
            }
        }
    }

    private fun createForegroundInfo(
        notificationId: Int,
        modelName: String,
        progress: Int,
        status: String
    ): ForegroundInfo {
        ensureNotificationChannel()
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Baixando $modelName")
            .setContentText(status)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress.coerceIn(0, 100), progress <= 0)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ForegroundInfo(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Voz Offline Piper",
                    NotificationManager.IMPORTANCE_LOW
                )
                nm.createNotificationChannel(channel)
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "lexicage_piper_tts_downloads"
        const val KEY_MODEL_ID = "model_id"
        const val KEY_PROGRESS_PERCENT = "progress_percent"
        const val KEY_ERROR_REASON = "error_reason"
        internal const val PART_FILE_NAME = "package.download.part"
        internal const val KEY_OVERRIDE_URL = "override_url"
        internal const val KEY_EXPECTED_SHA256 = "expected_sha256"
        private const val NOTIFICATION_BASE_ID = 43_000

        fun uniqueWorkName(modelId: String): String = "piper_tts_download_$modelId"

        fun enqueueForTargetLanguage(context: Context, targetLanguageCode: String?): Boolean {
            val spec = com.example.core.tts.PiperVoiceResolver.recommendedModelFor(targetLanguageCode)
                ?: return false
            return enqueue(context, spec)
        }

        fun enqueue(context: Context, spec: PiperModelSpec): Boolean {
            return AppErrorReporter.runCatchingReported(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-PIPER-ENQUEUE",
                operation = "PiperModelDownloadWorker.enqueue(${spec.id})",
                userMessage = "Não foi possível agendar o download da voz offline ${spec.displayName}.",
                severity = ErrorSeverity.WARN
            ) {
                val req = OneTimeWorkRequestBuilder<PiperModelDownloadWorker>()
                    .setInputData(Data.Builder().putString(KEY_MODEL_ID, spec.id).build())
                    // D3: Wi-Fi por padrão (UNMETERED) + armazenamento não crítico + backoff exponencial.
                    .setConstraints(com.example.data.DownloadNetworkPolicy.constraints(context))
                    .setBackoffCriteria(
                        androidx.work.BackoffPolicy.EXPONENTIAL,
                        com.example.data.DownloadNetworkPolicy.BACKOFF_INITIAL_SECONDS,
                        java.util.concurrent.TimeUnit.SECONDS
                    )
                    .build()
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniqueWork(uniqueWorkName(spec.id), ExistingWorkPolicy.KEEP, req)
                true
            }.getOrDefault(false)
        }

        fun cancel(context: Context, modelId: String) {
            AppErrorReporter.runCatchingReported(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-PIPER-ENQUEUE",
                operation = "PiperModelDownloadWorker.cancel($modelId)",
                userMessage = "Falha ao cancelar download da voz offline.",
                severity = ErrorSeverity.WARN
            ) {
                WorkManager.getInstance(context.applicationContext).cancelUniqueWork(uniqueWorkName(modelId))
            }
        }

        fun observeProgressFlow(context: Context, modelId: String) =
            WorkManager.getInstance(context.applicationContext)
                .getWorkInfosForUniqueWorkFlow(uniqueWorkName(modelId))

        fun mapWorkInfosToState(
            infos: List<WorkInfo>,
            spec: PiperModelSpec,
            storage: PiperModelStorageManager
        ): PiperInstallState {
            if (storage.isInstalled(spec)) {
                return PiperInstallState.Installed(storage.getInstalledSizeBytes(spec))
            }
            val latest = infos.firstOrNull() ?: return PiperInstallState.NotInstalled
            return when (latest.state) {
                WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING -> {
                    val pct = latest.progress.getInt(KEY_PROGRESS_PERCENT, 0)
                    PiperInstallState.Downloading(pct)
                }
                WorkInfo.State.FAILED -> {
                    val reason = latest.outputData.getString(KEY_ERROR_REASON) ?: "Falha no download."
                    PiperInstallState.Error(reason)
                }
                else -> PiperInstallState.NotInstalled
            }
        }
    }
}
