package com.example.data.diagnostics

import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * Central 100% local de observabilidade, tratamento estruturado de erros e diagnóstico pós-crash.
 * - Mantém os últimos [MAX_MEMORY_EVENTS] eventos em memória via [StateFlow] para inspeção na UI.
 * - Persiste em `filesDir/diagnostics/error_log.jsonl` com rotação automática em [MAX_LOG_FILE_BYTES].
 * - Captura crashes fatais não tratados via [Thread.UncaughtExceptionHandler] em `last_crash.json`.
 * - Redige automaticamente segredos e chaves de API via [SensitiveDataRedactor].
 */
object AppErrorReporter {

    private const val TAG = "LexiDiagnostics"
    const val MAX_MEMORY_EVENTS = 100
    const val MAX_LOG_FILE_BYTES = 256 * 1024L // 256 KB
    private const val DEDUP_WINDOW_MS = 2_000L

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()

    private val _events = MutableStateFlow<List<DiagnosticEvent>>(emptyList())
    val events: StateFlow<List<DiagnosticEvent>> = _events.asStateFlow()

    private val _lastErrorEvent = MutableStateFlow<DiagnosticEvent?>(null)
    val lastErrorEvent: StateFlow<DiagnosticEvent?> = _lastErrorEvent.asStateFlow()

    private val _lastFatalCrash = MutableStateFlow<DiagnosticEvent?>(null)
    val lastFatalCrash: StateFlow<DiagnosticEvent?> = _lastFatalCrash.asStateFlow()

    @Volatile
    private var diagnosticsDir: File? = null

    @Volatile
    private var uncaughtHandlerInstalled = false

    @Volatile
    private var lastDedupeSignature: String = ""

    @Volatile
    private var lastDedupeTimestampMs: Long = 0L

    fun init(context: Context, installUncaughtHandler: Boolean = true) {
        val dir = File(context.applicationContext.filesDir, "diagnostics")
        initWithDirectory(dir, installUncaughtHandler)
    }

    fun initWithDirectory(dir: File, installUncaughtHandler: Boolean = false) {
        synchronized(lock) {
            if (!dir.exists()) {
                dir.mkdirs()
            }
            diagnosticsDir = dir
            loadPersistedEventsLocked(dir)
            loadPreviousFatalCrashLocked(dir)
            if (installUncaughtHandler && !uncaughtHandlerInstalled) {
                installGlobalUncaughtExceptionHandler()
                uncaughtHandlerInstalled = true
            }
        }
    }

    private fun installGlobalUncaughtExceptionHandler() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                recordFatalCrashSynchronously(thread.name, throwable)
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    fun recordFatalCrashSynchronously(threadName: String, throwable: Throwable): DiagnosticEvent {
        val event = buildEvent(
            severity = ErrorSeverity.FATAL,
            domain = ErrorDomain.CRASH_UNCAUGHT,
            code = "ERR-CRASH-UNCAUGHT",
            operation = "Thread: $threadName",
            userMessage = "O aplicativo encontrou um erro fatal inesperado na sessão anterior.",
            throwable = throwable,
            metadata = mapOf("thread" to threadName)
        )
        synchronized(lock) {
            val dir = diagnosticsDir
            if (dir != null) {
                runCatching {
                    val crashFile = File(dir, "last_crash.json")
                    crashFile.writeText(serializeEventToJson(event).toString())
                    appendEventToLogFileLocked(dir, event)
                }
            }
            _lastFatalCrash.value = event
            _lastErrorEvent.value = event
            _events.value = (listOf(event) + _events.value).take(MAX_MEMORY_EVENTS)
        }
        return event
    }

    /**
     * Registra um erro ou aviso estruturado.
     * Se [throwable] for [CancellationException], ignora e retorna null para não poluir diagnósticos
     * com cancelamentos normais de coroutines.
     */
    fun report(
        domain: ErrorDomain,
        code: String,
        operation: String,
        throwable: Throwable? = null,
        userMessage: String = "",
        severity: ErrorSeverity = ErrorSeverity.ERROR,
        metadata: Map<String, String> = emptyMap(),
        nowMs: Long = System.currentTimeMillis()
    ): DiagnosticEvent? {
        if (throwable is CancellationException || throwable?.cause is CancellationException) {
            return null
        }

        val event = buildEvent(
            severity = severity,
            domain = domain,
            code = code,
            operation = operation,
            userMessage = userMessage,
            throwable = throwable,
            metadata = metadata,
            nowMs = nowMs
        )

        synchronized(lock) {
            val signature = "${event.code}|${event.operation}|${event.technicalMessage}"
            if (signature == lastDedupeSignature && (nowMs - lastDedupeTimestampMs) in 0 until DEDUP_WINDOW_MS) {
                return _events.value.firstOrNull()
            }
            lastDedupeSignature = signature
            lastDedupeTimestampMs = nowMs

            val updated = (listOf(event) + _events.value).take(MAX_MEMORY_EVENTS)
            _events.value = updated
            if (severity == ErrorSeverity.ERROR || severity == ErrorSeverity.FATAL) {
                _lastErrorEvent.value = event
            }

            val dir = diagnosticsDir
            if (dir != null) {
                ioScope.launch {
                    synchronized(lock) {
                        appendEventToLogFileLocked(dir, event)
                    }
                }
            }
        }

        runCatching {
            val logLine = "[${event.code}] op=${event.operation} msg=${event.technicalMessage} root=${event.rootCauseMessage}"
            when (severity) {
                ErrorSeverity.WARN -> Log.w(TAG, logLine)
                ErrorSeverity.ERROR, ErrorSeverity.FATAL -> Log.e(TAG, logLine)
            }
        }

        return event
    }

    /**
     * Substituto estruturado para `runCatching` que:
     * 1. Relança [CancellationException] para preservar o cancelamento estruturado de coroutines.
     * 2. Registra automaticamente qualquer outra exceção no [AppErrorReporter] com código e contexto.
     */
    inline fun <T> runCatchingReported(
        domain: ErrorDomain,
        code: String,
        operation: String,
        userMessage: String = "",
        severity: ErrorSeverity = ErrorSeverity.ERROR,
        metadata: Map<String, String> = emptyMap(),
        block: () -> T
    ): Result<T> {
        return try {
            Result.success(block())
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            report(
                domain = domain,
                code = code,
                operation = operation,
                throwable = t,
                userMessage = userMessage,
                severity = severity,
                metadata = metadata
            )
            Result.failure(t)
        }
    }

    fun findEventById(id: String?): DiagnosticEvent? {
        if (id.isNullOrBlank()) return _lastErrorEvent.value
        return _events.value.firstOrNull { it.id == id } ?: _lastErrorEvent.value
    }

    fun dismissLastFatalCrash() {
        synchronized(lock) {
            _lastFatalCrash.value = null
            diagnosticsDir?.let { dir ->
                runCatching { File(dir, "last_crash.json").delete() }
            }
        }
    }

    fun clearAll() {
        synchronized(lock) {
            _events.value = emptyList()
            _lastErrorEvent.value = null
            _lastFatalCrash.value = null
            lastDedupeSignature = ""
            lastDedupeTimestampMs = 0L
            diagnosticsDir?.let { dir ->
                runCatching { File(dir, "error_log.jsonl").delete() }
                runCatching { File(dir, "last_crash.json").delete() }
            }
        }
    }

    fun buildDiagnosticReport(extraContext: Map<String, String> = emptyMap()): String {
        val currentEvents = _events.value
        val fatalCrash = _lastFatalCrash.value
        val runtime = Runtime.getRuntime()
        val usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
        val maxMb = runtime.maxMemory() / (1024 * 1024)
        val sanitizedExtra = SensitiveDataRedactor.redactMap(extraContext)

        return buildString {
            appendLine("=== RELATÓRIO DE DIAGNÓSTICO LEXICAGE AI ===")
            appendLine("Gerado em: ${formatIsoTimestamp(System.currentTimeMillis())}")
            appendLine("Android SDK: ${Build.VERSION.SDK_INT} (${Build.MANUFACTURER} ${Build.MODEL})")
            appendLine("Memória JVM Heap: ${usedMb}MB / ${maxMb}MB")
            if (sanitizedExtra.isNotEmpty()) {
                sanitizedExtra.forEach { (k, v) ->
                    appendLine("$k: $v")
                }
            }
            appendLine("Total de eventos registrados: ${currentEvents.size}")
            appendLine()

            if (fatalCrash != null) {
                appendLine("!!! CRASH FATAL DA SESSÃO ANTERIOR !!!")
                appendLine(fatalCrash.formatDetailedBlock())
                appendLine("--------------------------------------------")
            }

            if (currentEvents.isEmpty()) {
                appendLine("Nenhum erro ou aviso registrado nesta sessão.")
            } else {
                currentEvents.forEachIndexed { index, ev ->
                    appendLine("#${index + 1} ----------------------------------------")
                    append(ev.formatDetailedBlock())
                    appendLine()
                }
            }
        }
    }

    private fun buildEvent(
        severity: ErrorSeverity,
        domain: ErrorDomain,
        code: String,
        operation: String,
        userMessage: String,
        throwable: Throwable?,
        metadata: Map<String, String>,
        nowMs: Long = System.currentTimeMillis()
    ): DiagnosticEvent {
        val rootCause = findRootCause(throwable)
        val rawTechMsg = throwable?.message?.takeIf { it.isNotBlank() }
            ?: rootCause?.message?.takeIf { it.isNotBlank() }
            ?: userMessage.ifBlank { "Falha sem mensagem detalhada na exceção." }

        val sanitizedTechMsg = SensitiveDataRedactor.redact(rawTechMsg).take(400)
        val sanitizedUserMsg = SensitiveDataRedactor.redact(userMessage).take(300)
        val sanitizedRootMsg = SensitiveDataRedactor.redact(
            rootCause?.message?.takeIf { it.isNotBlank() } ?: sanitizedTechMsg
        ).take(400)
        val excClass = throwable?.javaClass?.simpleName
            ?.takeIf { it.isNotBlank() }
            ?: "DiagnosticCondition"

        val stackSnippet = extractRelevantStackTrace(throwable, rootCause)

        return DiagnosticEvent(
            id = "diag_${UUID.randomUUID().toString().take(8)}",
            timestampMs = nowMs,
            timestampIso = formatIsoTimestamp(nowMs),
            severity = severity,
            domain = domain,
            code = code.trim().ifBlank { "ERR-${domain.shortCode}-UNKNOWN" },
            operation = SensitiveDataRedactor.redact(operation).take(140),
            userMessage = sanitizedUserMsg,
            technicalMessage = sanitizedTechMsg,
            exceptionClass = excClass,
            rootCauseMessage = sanitizedRootMsg,
            stackTraceSnippet = stackSnippet,
            metadata = SensitiveDataRedactor.redactMap(metadata)
        )
    }

    private fun findRootCause(throwable: Throwable?): Throwable? {
        var current = throwable
        var depth = 0
        while (current?.cause != null && current.cause !== current && depth < 10) {
            current = current.cause
            depth++
        }
        return current
    }

    private fun extractRelevantStackTrace(throwable: Throwable?, rootCause: Throwable?): String {
        if (throwable == null) return ""
        val primaryFrames = throwable.stackTrace.orEmpty()
        val rootFrames = if (rootCause != null && rootCause !== throwable) rootCause.stackTrace.orEmpty() else emptyArray()

        val appFrames = (primaryFrames.toList() + rootFrames.toList())
            .filter { it.className.startsWith("com.example.") }
            .distinctBy { "${it.className}.${it.methodName}:${it.lineNumber}" }
            .take(6)

        val fallbackFrames = if (appFrames.isEmpty()) {
            primaryFrames.take(5)
        } else {
            appFrames
        }

        val rawSnippet = fallbackFrames.joinToString("\n") { frame ->
            "  at ${frame.className}.${frame.methodName}(${frame.fileName ?: "Unknown"}:${frame.lineNumber})"
        }
        return SensitiveDataRedactor.redact(rawSnippet)
    }

    private fun formatIsoTimestamp(ms: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(ms))
    }

    private fun serializeEventToJson(event: DiagnosticEvent): JSONObject {
        val metaObj = JSONObject()
        event.metadata.forEach { (k, v) -> metaObj.put(k, v) }
        return JSONObject().apply {
            put("id", event.id)
            put("timestampMs", event.timestampMs)
            put("timestampIso", event.timestampIso)
            put("severity", event.severity.name)
            put("domain", event.domain.name)
            put("code", event.code)
            put("operation", event.operation)
            put("userMessage", event.userMessage)
            put("technicalMessage", event.technicalMessage)
            put("exceptionClass", event.exceptionClass)
            put("rootCauseMessage", event.rootCauseMessage)
            put("stackTraceSnippet", event.stackTraceSnippet)
            put("metadata", metaObj)
        }
    }

    private fun deserializeEventFromJson(json: JSONObject): DiagnosticEvent? {
        return runCatching {
            val metaMap = mutableMapOf<String, String>()
            val metaObj = json.optJSONObject("metadata")
            if (metaObj != null) {
                val keys = metaObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    metaMap[k] = metaObj.optString(k, "")
                }
            }
            val severity = runCatching {
                ErrorSeverity.valueOf(json.optString("severity", "ERROR"))
            }.getOrDefault(ErrorSeverity.ERROR)
            val domain = runCatching {
                ErrorDomain.valueOf(json.optString("domain", "STORAGE_SECURITY"))
            }.getOrDefault(ErrorDomain.STORAGE_SECURITY)

            DiagnosticEvent(
                id = json.optString("id", "diag_loaded"),
                timestampMs = json.optLong("timestampMs", 0L),
                timestampIso = json.optString("timestampIso", ""),
                severity = severity,
                domain = domain,
                code = json.optString("code", "ERR-UNKNOWN"),
                operation = json.optString("operation", ""),
                userMessage = json.optString("userMessage", ""),
                technicalMessage = json.optString("technicalMessage", ""),
                exceptionClass = json.optString("exceptionClass", ""),
                rootCauseMessage = json.optString("rootCauseMessage", ""),
                stackTraceSnippet = json.optString("stackTraceSnippet", ""),
                metadata = metaMap
            )
        }.getOrNull()
    }

    private fun appendEventToLogFileLocked(dir: File, event: DiagnosticEvent) {
        runCatching {
            val file = File(dir, "error_log.jsonl")
            val line = serializeEventToJson(event).toString() + "\n"
            file.appendText(line)
            if (file.length() > MAX_LOG_FILE_BYTES) {
                val lines = file.readLines()
                val kept = lines.takeLast(MAX_MEMORY_EVENTS / 2)
                file.writeText(kept.joinToString("\n") + "\n")
            }
        }
    }

    private fun loadPersistedEventsLocked(dir: File) {
        runCatching {
            val file = File(dir, "error_log.jsonl")
            if (!file.exists()) return
            val loaded = file.readLines()
                .asReversed()
                .mapNotNull { line ->
                    val trimmed = line.trim()
                    if (trimmed.isEmpty()) null else deserializeEventFromJson(JSONObject(trimmed))
                }
                .take(MAX_MEMORY_EVENTS)
            if (loaded.isNotEmpty()) {
                _events.value = loaded
                _lastErrorEvent.value = loaded.firstOrNull {
                    it.severity == ErrorSeverity.ERROR || it.severity == ErrorSeverity.FATAL
                }
            }
        }
    }

    private fun loadPreviousFatalCrashLocked(dir: File) {
        runCatching {
            val crashFile = File(dir, "last_crash.json")
            if (!crashFile.exists()) return
            val json = JSONObject(crashFile.readText())
            val event = deserializeEventFromJson(json)
            if (event != null) {
                _lastFatalCrash.value = event
                if (_events.value.none { it.id == event.id }) {
                    _events.value = (listOf(event) + _events.value).take(MAX_MEMORY_EVENTS)
                }
            }
        }
    }
}
