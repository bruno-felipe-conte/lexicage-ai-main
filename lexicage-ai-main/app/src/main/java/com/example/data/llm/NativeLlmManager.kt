package com.example.data.llm

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.net.Uri
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class NativeLlmManager private constructor(private val appContext: Context) {

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val modelsDir = File(appContext.filesDir, "native_llms").apply {
        if (!exists()) mkdirs()
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val inferenceExecutor = Executors.newSingleThreadExecutor()
    private val inferenceDispatcher = inferenceExecutor.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + inferenceDispatcher)
    private val engineMutex = Mutex()

    private var activeEngine: Engine? = null
    private var activeGgufEngine: GgufInferenceEngine? = null
    private var loadedModelId: String? = null
    private var activeBackendName: String = "Não carregado"

    internal enum class DownloadOutcome {
        SUCCESS,
        CANCELLED,
        RETRYABLE_FAILURE,
        FATAL_FAILURE
    }

    private val activeDownloadCalls = ConcurrentHashMap<String, Call>()
    private val activeDownloadJobs = ConcurrentHashMap<String, Job>()
    private val activeImportJobs = ConcurrentHashMap<String, Job>()
    private val cancelledDownloadIds = ConcurrentHashMap.newKeySet<String>()
    private val startingDownloads = ConcurrentHashMap.newKeySet<String>()
    private val runningInferenceCount = AtomicInteger(0)

    private val _installStates = MutableStateFlow<Map<String, NativeModelInstallState>>(emptyMap())
    val installStates: StateFlow<Map<String, NativeModelInstallState>> = _installStates.asStateFlow()

    private val _activeModelId = MutableStateFlow(prefs.getString(KEY_ACTIVE_MODEL_ID, null))
    val activeModelId: StateFlow<String?> = _activeModelId.asStateFlow()

    private val _hfToken = MutableStateFlow(
        com.example.data.security.SecretCipher.decrypt(prefs.getString(KEY_HF_TOKEN, "") ?: "")
    )
    val hfToken: StateFlow<String> = _hfToken.asStateFlow()

    private val _isRunningInference = MutableStateFlow(false)
    val isRunningInference: StateFlow<Boolean> = _isRunningInference.asStateFlow()

    /**
     * Estado do pré-aquecimento do motor on-device (P3 / ADR 0058). A UI exibe
     * "Preparando modelo..." enquanto [NativeWarmupState.PREPARING].
     */
    private val _warmupState = MutableStateFlow(NativeWarmupState.IDLE)
    val warmupState: StateFlow<NativeWarmupState> = _warmupState.asStateFlow()

    /**
     * `true` enquanto o modelo local está sendo carregado na memória (por [warmUp] ou pela
     * primeira geração sem warmup). Ideal para a etapa LOADING_MODEL da UI.
     */
    private val _isPreparingModel = MutableStateFlow(false)
    val isPreparingModel: StateFlow<Boolean> = _isPreparingModel.asStateFlow()

    private val warmupMutex = Mutex()

    @Volatile
    private var warmedModelId: String? = null

    /**
     * Última barreira para falhas não capturadas no warmup agendado ([scheduleWarmUp]): registra e
     * garante que [_warmupState] nunca fique preso em [NativeWarmupState.PREPARING].
     */
    private val warmupExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        runCatching {
            android.util.Log.w("NativeLlmManager", "Warmup agendado: exceção não tratada: ${throwable.message}", throwable)
        }
        if (_warmupState.value == NativeWarmupState.PREPARING) {
            _warmupState.value = NativeWarmupState.FAILED
        }
    }

    init {
        refreshInstalledStates()
    }

    fun getTotalDeviceRamBytes(): Long {
        return runCatching {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return 0L
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            info.totalMem
        }.getOrDefault(0L)
    }

    fun getAvailableDeviceRamBytes(): Long {
        return runCatching {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return 0L
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            info.availMem
        }.getOrDefault(0L)
    }

    fun onTrimMemory(level: Int) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            scope.launch {
                engineMutex.withLock {
                    releaseEngineLocked()
                }
            }
        }
    }

    /** Interrompe imediatamente a geração nativa GGUF em andamento (RF-92 / E43). */
    fun cancelGeneration() {
        runCatching { activeGgufEngine?.cancelGeneration() }
    }

    fun refreshInstalledStates() {
        _installStates.update { currentMap ->
            val updated = linkedMapOf<String, NativeModelInstallState>()
            for (spec in NativeLlmModelSpec.CATALOG) {
                val current = currentMap[spec.id]
                if (current is NativeModelInstallState.Downloading) {
                    updated[spec.id] = current
                    continue
                }
                val file = resolveModelFile(spec)
                if (file.exists() && file.length() > MIN_VALID_MODEL_BYTES) {
                    val headerError = validateLitertlmHeader(peekFileHeader(file))
                    if (headerError != null) {
                        updated[spec.id] = NativeModelInstallState.Error(
                            message = "$headerError (${formatBytes(file.length())})",
                            requiresAuthToken = false
                        )
                    } else {
                        updated[spec.id] = NativeModelInstallState.Installed(
                            filePath = file.absolutePath,
                            fileSizeBytes = file.length()
                        )
                    }
                } else {
                    updated[spec.id] = NativeModelInstallState.NotInstalled
                }
            }
            updated
        }

        val snapshot = _installStates.value
        val activeId = _activeModelId.value
        if (activeId != null && snapshot[activeId] !is NativeModelInstallState.Installed) {
            val firstInstalled = snapshot.entries.firstOrNull {
                it.value is NativeModelInstallState.Installed
            }?.key
            setActiveModelId(firstInstalled)
        }
    }

    fun updateHfToken(token: String) {
        val cleaned = token.trim()
        _hfToken.value = cleaned
        prefs.edit().putString(KEY_HF_TOKEN, com.example.data.security.SecretCipher.encrypt(cleaned)).apply()
    }

    fun setActiveModelId(modelId: String?) {
        setActiveModelId(modelId, warmUpAfter = false)
    }

    /**
     * Define o modelo ativo e, se [warmUpAfter], agenda o pré-aquecimento em segundo plano
     * (P3 / ADR 0058) para que o 1º envio não inclua o tempo de carga.
     */
    fun setActiveModelId(modelId: String?, warmUpAfter: Boolean) {
        _activeModelId.value = modelId
        prefs.edit().putString(KEY_ACTIVE_MODEL_ID, modelId).apply()
        if (modelId == null || modelId != warmedModelId) {
            _warmupState.value = NativeWarmupState.IDLE
        }
        if (warmUpAfter && modelId != null) {
            scheduleWarmUp()
        }
    }

    /** Dispara [warmUp] sem bloquear o chamador (ex.: ao abrir a Conversa com provedor NATIVE). */
    fun scheduleWarmUp() {
        scope.launch(warmupExceptionHandler) {
            try {
                warmUp()
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                android.util.Log.w("NativeLlmManager", "Warmup agendado falhou: ${t.message}", t)
                if (_warmupState.value == NativeWarmupState.PREPARING) {
                    _warmupState.value = NativeWarmupState.FAILED
                }
            }
        }
    }

    /**
     * Pré-aquece o motor on-device (P3 / ADR 0058): sob [engineMutex] carrega o modelo ativo
     * (`ensureEngineInitializedLocked`) e, no GGUF, gera 1 token com um prompt de sistema fixo,
     * descartando a saída. Idempotente por modelo e sem execuções paralelas duplicadas: chamadas
     * concorrentes aguardam o warmup em curso e reutilizam o resultado.
     *
     * Robustez do estado: qualquer [Throwable] (exceto [CancellationException], relançada após voltar a
     * [NativeWarmupState.IDLE]) vira [NativeWarmupState.FAILED] com log — o estado nunca fica preso em
     * [NativeWarmupState.PREPARING]. Só marca [NativeWarmupState.READY] se o modelo aquecido ainda for o
     * modelo ativo ao final; se o modelo ativo mudou durante o warmup, volta para [NativeWarmupState.IDLE]
     * (ver [resolveWarmupTerminalState]) e retorna `false`, permitindo um novo warmup para o novo modelo
     * (o agendado por `setActiveModelId(..., warmUpAfter = true)` aguarda o [warmupMutex] e roda em seguida).
     *
     * @return `true` se o modelo ativo ficou carregado e aquecido.
     */
    suspend fun warmUp(): Boolean = withContext(inferenceDispatcher) {
        val preSpec = getActiveModelSpec() ?: return@withContext false
        if (_installStates.value[preSpec.id] !is NativeModelInstallState.Installed) {
            return@withContext false
        }
        if (warmedModelId == preSpec.id && loadedModelId == preSpec.id) {
            _warmupState.value = NativeWarmupState.READY
            return@withContext true
        }
        warmupMutex.withLock {
            // Relê o modelo ativo sob o lock: pode ter mudado enquanto aguardávamos outro warmup.
            val spec = getActiveModelSpec() ?: return@withLock false
            val installState = _installStates.value[spec.id] as? NativeModelInstallState.Installed
                ?: return@withLock false
            // Outro warmup pode ter concluído enquanto aguardávamos o lock.
            if (warmedModelId == spec.id && loadedModelId == spec.id) {
                _warmupState.value = NativeWarmupState.READY
                return@withLock true
            }
            _warmupState.value = NativeWarmupState.PREPARING
            val outcome: WarmupOutcome = try {
                engineMutex.withLock {
                    ensureEngineInitializedTrackedLocked(spec.id, installState.filePath)
                    val gguf = activeGgufEngine
                    if (gguf != null) {
                        val modelHint = "${spec.id} ${installState.filePath}"
                        val formatted = resolveGgufFormattedPrompt(
                            gguf = gguf,
                            modelHint = modelHint,
                            systemInstruction = WARMUP_SYSTEM_PROMPT,
                            prompt = WARMUP_USER_PROMPT
                        )
                        val startMs = System.currentTimeMillis()
                        runCatching { gguf.generate(formatted, maxTokens = WARMUP_MAX_TOKENS) }
                        com.example.data.diagnostics.AppMetricsTracker.record(
                            category = com.example.data.diagnostics.MetricCategory.MODEL_LOAD,
                            operation = "gguf.warmUp",
                            durationMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
                            success = true,
                            provider = "NATIVE_GGUF",
                            model = spec.id
                        )
                    }
                    // LiteRT-LM: o custo dominante é a inicialização do Engine, já feita acima.
                    warmedModelId = spec.id
                }
                WarmupOutcome.SUCCEEDED
            } catch (ce: CancellationException) {
                _warmupState.value = NativeWarmupState.IDLE
                throw ce
            } catch (t: Throwable) {
                // Throwable (não só Exception): UnsatisfiedLinkError/OutOfMemoryError do motor nativo
                // não podem deixar o estado preso em PREPARING.
                runCatching {
                    android.util.Log.w("NativeLlmManager", "Warmup on-device falhou (${spec.id}): ${t.message}", t)
                }
                WarmupOutcome.FAILED
            }
            val activeAtEnd = _activeModelId.value
            val terminal = resolveWarmupTerminalState(
                warmedModelId = spec.id,
                activeModelIdAtEnd = activeAtEnd,
                outcome = outcome
            )
            if (activeAtEnd != spec.id) {
                runCatching {
                    android.util.Log.i(
                        "NativeLlmManager",
                        "Warmup de ${spec.id} concluído, mas o modelo ativo mudou para $activeAtEnd; estado -> IDLE."
                    )
                }
            }
            _warmupState.value = terminal
            terminal == NativeWarmupState.READY
        }
    }

    /** Resultado bruto de uma tentativa de warmup (antes de considerar troca de modelo ativo). */
    internal enum class WarmupOutcome {
        SUCCEEDED,
        FAILED
    }

    fun getActiveModelSpec(): NativeLlmModelSpec? {
        val id = _activeModelId.value ?: return null
        val state = _installStates.value[id]
        return if (state is NativeModelInstallState.Installed) {
            NativeLlmModelSpec.findById(id)
        } else {
            null
        }
    }

    fun getInstalledModelsCount(): Int {
        return _installStates.value.values.count { it is NativeModelInstallState.Installed }
    }

    fun startDownload(spec: NativeLlmModelSpec) {
        if (!startingDownloads.add(spec.id)) return
        if (_installStates.value[spec.id] is NativeModelInstallState.Downloading) {
            startingDownloads.remove(spec.id)
            return
        }
        cancelledDownloadIds.remove(spec.id)

        // Checagem de espaço livre em disco antes de iniciar
        val requiredFreeBytes = (spec.estimatedBytes * 1.1).toLong()
        val usableBytes = modelsDir.usableSpace
        if (usableBytes in 1 until requiredFreeBytes) {
            startingDownloads.remove(spec.id)
            updateState(
                spec.id,
                NativeModelInstallState.Error(
                    "Espaço insuficiente em disco (${formatBytes(usableBytes)} livre; necessário ~${formatBytes(requiredFreeBytes)})."
                )
            )
            return
        }

        // Delega download longo ao WorkManager em foreground (ADR 0014 / BUR-08).
        // Em ambientes sem WorkManager inicializado, degrada para coroutine IO local.
        updateState(
            spec.id,
            NativeModelInstallState.Downloading(
                progress = 0f,
                downloadedBytes = 0L,
                totalBytes = spec.estimatedBytes,
                statusLabel = "Agendando download em segundo plano..."
            )
        )
        val enqueued = NativeModelDownloadWorker.enqueue(appContext, spec.id)
        if (enqueued) {
            startingDownloads.remove(spec.id)
            return
        }

        val job = CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                executeDownloadSync(spec)
            } finally {
                startingDownloads.remove(spec.id)
                activeDownloadJobs.remove(spec.id)
            }
        }
        activeDownloadJobs[spec.id] = job
    }

    internal suspend fun executeDownloadSync(
        spec: NativeLlmModelSpec,
        overrideUrl: String? = null,
        overrideExpectedSha256: String? = null,
        onProgress: ((percent: Int, statusLabel: String) -> Unit)? = null
    ): DownloadOutcome = withContext(Dispatchers.IO) {
        updateState(
            spec.id,
            NativeModelInstallState.Downloading(
                progress = 0f,
                downloadedBytes = 0L,
                totalBytes = spec.estimatedBytes,
                statusLabel = "Localizando pacote .litertlm..."
            )
        )

        val tempFile = File(modelsDir, "${spec.id}.litertlm.part")
        val targetFile = File(modelsDir, "${spec.id}.litertlm")

        try {
            val asset = if (!overrideUrl.isNullOrBlank()) {
                ResolvedModelAsset(
                    url = overrideUrl,
                    expectedSizeBytes = 0L,
                    expectedSha256 = overrideExpectedSha256
                )
            } else {
                resolveBestLitertlmAsset(spec)
            }
            val existingBytes = if (tempFile.exists() && tempFile.length() > 0L) tempFile.length() else 0L
            val reqBuilder = Request.Builder().url(asset.url)
            val token = _hfToken.value.trim()
            if (token.isNotEmpty()) {
                reqBuilder.addHeader("Authorization", "Bearer $token")
            }
            if (existingBytes > 0L) {
                reqBuilder.addHeader("Range", "bytes=$existingBytes-")
            }

            val call = httpClient.newCall(reqBuilder.build())
            activeDownloadCalls[spec.id] = call

            val response = call.execute()
            if (!response.isSuccessful) {
                val code = response.code
                response.close()
                if (cancelledDownloadIds.remove(spec.id)) {
                    if (tempFile.exists()) tempFile.delete()
                    updateState(spec.id, NativeModelInstallState.NotInstalled)
                    return@withContext DownloadOutcome.CANCELLED
                }
                return@withContext when (code) {
                    401, 403 -> {
                        updateState(
                            spec.id,
                            NativeModelInstallState.Error(
                                message = "Acesso restrito (HTTP $code). Aceite a licença em huggingface.co/${spec.hfRepoId} e informe seu Token Hugging Face ou importe o arquivo .litertlm local.",
                                requiresAuthToken = true
                            )
                        )
                        DownloadOutcome.FATAL_FAILURE
                    }
                    else -> {
                        updateState(
                            spec.id,
                            NativeModelInstallState.Error(
                                message = "Falha no download (HTTP $code). Verifique a internet ou importe o .litertlm manualmente."
                            )
                        )
                        if (code >= 500 || code == 429) DownloadOutcome.RETRYABLE_FAILURE else DownloadOutcome.FATAL_FAILURE
                    }
                }
            }

            val body = response.body
            if (body == null) {
                response.close()
                updateState(
                    spec.id,
                    NativeModelInstallState.Error("Resposta vazia do servidor.")
                )
                return@withContext DownloadOutcome.RETRYABLE_FAILURE
            }

            val isResuming = response.code == 206 && existingBytes > 0L
            val remainingLength = body.contentLength()
            val totalBytes = when {
                isResuming && remainingLength > 0L -> existingBytes + remainingLength
                remainingLength > 0L -> remainingLength
                asset.expectedSizeBytes > 0L -> asset.expectedSizeBytes
                else -> spec.estimatedBytes
            }

            body.byteStream().use { input ->
                FileOutputStream(tempFile, isResuming).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var downloaded = if (isResuming) existingBytes else 0L
                    var lastUiUpdate = 0L
                    while (true) {
                        if (cancelledDownloadIds.contains(spec.id)) {
                            throw CancellationException("Download cancelled by user")
                        }
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastUiUpdate >= 250L) {
                            lastUiUpdate = now
                            val progress = (downloaded.toFloat() / totalBytes.coerceAtLeast(1L).toFloat())
                                .coerceIn(0f, 0.99f)
                            val label = "Baixando ${formatBytes(downloaded)} / ${formatBytes(totalBytes)}"
                            updateState(
                                spec.id,
                                NativeModelInstallState.Downloading(
                                    progress = progress,
                                    downloadedBytes = downloaded,
                                    totalBytes = totalBytes,
                                    statusLabel = label
                                )
                            )
                            onProgress?.invoke((progress * 100f).toInt(), label)
                        }
                    }
                    output.flush()
                }
            }
            response.close()

            if (cancelledDownloadIds.remove(spec.id)) {
                if (tempFile.exists()) tempFile.delete()
                updateState(spec.id, NativeModelInstallState.NotInstalled)
                return@withContext DownloadOutcome.CANCELLED
            }

            val minExpected = when {
                !overrideUrl.isNullOrBlank() -> 1L
                asset.expectedSizeBytes > 0L -> (asset.expectedSizeBytes * 0.95).toLong()
                else -> MIN_VALID_MODEL_BYTES
            }
            if (tempFile.length() < minExpected) {
                updateState(
                    spec.id,
                    NativeModelInstallState.Error("Download incompleto (${formatBytes(tempFile.length())}). Tente retomar o download.")
                )
                return@withContext DownloadOutcome.RETRYABLE_FAILURE
            }

            if (!asset.expectedSha256.isNullOrBlank()) {
                val actualSha = computeFileSha256(tempFile)
                if (!actualSha.equals(asset.expectedSha256, ignoreCase = true)) {
                    tempFile.delete()
                    updateState(
                        spec.id,
                        NativeModelInstallState.Error("Falha na verificação de integridade (SHA-256 divergente). Baixe novamente.")
                    )
                    return@withContext DownloadOutcome.FATAL_FAILURE
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            updateState(
                spec.id,
                NativeModelInstallState.Installed(
                    filePath = targetFile.absolutePath,
                    fileSizeBytes = targetFile.length()
                )
            )
            onProgress?.invoke(100, "Modelo instalado")
            if (_activeModelId.value == null) {
                setActiveModelId(spec.id)
            }
            DownloadOutcome.SUCCESS
        } catch (ce: CancellationException) {
            cancelledDownloadIds.remove(spec.id)
            if (tempFile.exists()) tempFile.delete()
            updateState(spec.id, NativeModelInstallState.NotInstalled)
            DownloadOutcome.CANCELLED
        } catch (e: Exception) {
            if (cancelledDownloadIds.remove(spec.id)) {
                if (tempFile.exists()) tempFile.delete()
                updateState(spec.id, NativeModelInstallState.NotInstalled)
                DownloadOutcome.CANCELLED
            } else {
                // Preserva tempFile (.part) para permitir retomada via Range na próxima tentativa
                updateState(
                    spec.id,
                    NativeModelInstallState.Error("Erro ao baixar: ${e.localizedMessage ?: "Conexão interrompida"} (toque novamente para retomar)")
                )
                DownloadOutcome.RETRYABLE_FAILURE
            }
        } finally {
            activeDownloadCalls.remove(spec.id)
        }
    }

    fun cancelDownload(modelId: String) {
        cancelledDownloadIds.add(modelId)
        NativeModelDownloadWorker.cancel(appContext, modelId)
        activeDownloadCalls[modelId]?.cancel()
        activeDownloadJobs[modelId]?.cancel()
        activeImportJobs[modelId]?.cancel()
        val tempFile = File(modelsDir, "$modelId.litertlm.part")
        if (tempFile.exists()) tempFile.delete()
        updateState(modelId, NativeModelInstallState.NotInstalled)
    }

    @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun importLocalModel(
        spec: NativeLlmModelSpec,
        sourceUri: Uri,
        onComplete: (Boolean, String) -> Unit
    ) {
        if (activeImportJobs[spec.id]?.isActive == true ||
            _installStates.value[spec.id] is NativeModelInstallState.Downloading
        ) {
            onComplete(false, "Já existe um download ou importação em andamento para ${spec.displayName}.")
            return
        }
        cancelledDownloadIds.remove(spec.id)

        // ATOMIC: mesmo cancelado antes de despachar, o corpo roda até o 1º ponto de
        // cancelamento e entrega onComplete (a central de tarefas depende desse retorno).
        val job = CoroutineScope(SupervisorJob() + Dispatchers.IO).launch(start = CoroutineStart.ATOMIC) {
            val tempFile = File(modelsDir, "${spec.id}.litertlm.part")
            val targetFile = File(modelsDir, "${spec.id}.litertlm")
            updateState(
                spec.id,
                NativeModelInstallState.Downloading(
                    progress = 0.05f,
                    downloadedBytes = 0L,
                    totalBytes = spec.estimatedBytes,
                    statusLabel = "Importando arquivo .litertlm local..."
                )
            )

            try {
                val resolver = appContext.contentResolver
                val previewBytes = resolver.openInputStream(sourceUri)?.use { previewStream ->
                    val headerBuf = ByteArray(16)
                    val readCount = previewStream.read(headerBuf)
                    if (readCount > 0) headerBuf.copyOf(readCount) else ByteArray(0)
                } ?: throw IllegalStateException("Não foi possível abrir o arquivo selecionado.")

                validateLitertlmHeader(previewBytes)?.let { headerError ->
                    throw IllegalStateException(headerError)
                }

                val isGgufImport = isGgufHeader(previewBytes)
                val targetFile = File(
                    modelsDir,
                    if (isGgufImport) "${spec.id}.gguf" else "${spec.id}.litertlm"
                )
                val staleAltFile = File(
                    modelsDir,
                    if (isGgufImport) "${spec.id}.litertlm" else "${spec.id}.gguf"
                )

                val totalBytes = resolver.openAssetFileDescriptor(sourceUri, "r")?.use { afd ->
                    afd.length
                }?.takeIf { it > 0L } ?: spec.estimatedBytes

                val input = resolver.openInputStream(sourceUri)
                    ?: throw IllegalStateException("Não foi possível abrir o arquivo selecionado.")

                // A cópia é IO bloqueante: verifica o cancelamento (job cancelado ou
                // cancelDownload) a cada bloco, senão "Cancelar" não interrompe a importação.
                val importScope = this@launch
                val ensureImportNotCancelled: () -> Unit = {
                    if (!importScope.isActive || cancelledDownloadIds.contains(spec.id)) {
                        throw CancellationException("Import cancelled")
                    }
                }

                var copied = 0L
                input.use { stream ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var lastUiUpdate = 0L
                        while (true) {
                            ensureImportNotCancelled()
                            val read = stream.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            copied += read
                            val now = System.currentTimeMillis()
                            if (now - lastUiUpdate >= 250L) {
                                lastUiUpdate = now
                                val progress = (copied.toFloat() / totalBytes.coerceAtLeast(1L).toFloat())
                                    .coerceIn(0.05f, 0.99f)
                                // Não reemite "Importando" depois de um cancelamento (o espelho da
                                // central de tarefas reabriria a tarefa).
                                ensureImportNotCancelled()
                                updateState(
                                    spec.id,
                                    NativeModelInstallState.Downloading(
                                        progress = progress,
                                        downloadedBytes = copied,
                                        totalBytes = totalBytes,
                                        statusLabel = "Importando ${formatBytes(copied)}..."
                                    )
                                )
                            }
                        }
                        output.flush()
                    }
                }

                if (copied <= 0L || tempFile.length() <= MIN_VALID_MODEL_BYTES) {
                    tempFile.delete()
                    throw IllegalStateException("Arquivo vazio ou muito pequeno para um modelo local.")
                }

                // Último ponto de cancelamento: depois daqui o modelo é instalado e ativado.
                ensureImportNotCancelled()
                if (targetFile.exists()) targetFile.delete()
                if (staleAltFile.exists()) staleAltFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }

                updateState(
                    spec.id,
                    NativeModelInstallState.Installed(
                        filePath = targetFile.absolutePath,
                        fileSizeBytes = targetFile.length()
                    )
                )
                setActiveModelId(spec.id)

                // Instalação já concluída: entrega o resultado mesmo se um cancelamento chegar agora.
                withContext(NonCancellable + Dispatchers.Main) {
                    onComplete(true, "${spec.displayName} importado e ativado!")
                }
                if (cancelledDownloadIds.remove(spec.id)) {
                    // cancelDownload tardio marcou NotInstalled: recalcula a partir do disco.
                    refreshInstalledStates()
                }
            } catch (e: CancellationException) {
                // Precisa vir antes de `catch (Exception)`: CancellationException é uma Exception.
                if (tempFile.exists()) tempFile.delete()
                cancelledDownloadIds.remove(spec.id)
                // Força o recálculo a partir do disco (refreshInstalledStates preserva Downloading).
                updateState(spec.id, NativeModelInstallState.NotInstalled)
                refreshInstalledStates()
                withContext(NonCancellable + Dispatchers.Main) {
                    onComplete(false, IMPORT_CANCELLED_MESSAGE)
                }
                throw e
            } catch (e: Exception) {
                if (tempFile.exists()) tempFile.delete()
                cancelledDownloadIds.remove(spec.id)
                // Sem isto o estado ficaria preso em Downloading("Importando..."), pois
                // refreshInstalledStates mantém entradas Downloading.
                updateState(spec.id, NativeModelInstallState.NotInstalled)
                refreshInstalledStates()
                withContext(NonCancellable + Dispatchers.Main) {
                    onComplete(false, e.localizedMessage ?: "Falha na importação.")
                }
            } finally {
                // Só remove a própria entrada: uma nova importação pode já ter se registrado.
                coroutineContext[Job]?.let { self -> activeImportJobs.remove(spec.id, self) }
            }
        }
        activeImportJobs[spec.id] = job
    }

    fun uninstallModel(spec: NativeLlmModelSpec) {
        scope.launch {
            engineMutex.withLock {
                if (loadedModelId == spec.id) {
                    releaseEngineLocked()
                }
            }
            listOf(
                File(modelsDir, "${spec.id}.litertlm"),
                File(modelsDir, "${spec.id}.gguf")
            ).forEach { file ->
                if (file.exists()) {
                    file.delete()
                }
            }
            if (_activeModelId.value == spec.id) {
                setActiveModelId(null)
            }
            refreshInstalledStates()
        }
    }

    suspend fun generateNativeResponse(
        systemInstruction: String = "",
        prompt: String,
        temperature: Double = 0.7,
        turns: List<Pair<String, String>> = emptyList(),
        maxTokens: Int = DEFAULT_NATIVE_OUTPUT_TOKENS
    ): Result<Pair<String, String>> = withContext(inferenceDispatcher) {
        val spec = getActiveModelSpec()
            ?: return@withContext Result.failure(IllegalStateException("Nenhum modelo nativo baixado e ativado."))
        val installState = _installStates.value[spec.id] as? NativeModelInstallState.Installed
            ?: return@withContext Result.failure(IllegalStateException("Arquivo do modelo não encontrado."))

        if (runningInferenceCount.incrementAndGet() > 0) {
            _isRunningInference.value = true
        }
        val effectiveMaxTokens = maxTokens.coerceIn(64, DEFAULT_NATIVE_OUTPUT_TOKENS)
        try {
            engineMutex.withLock {
                ensureEngineInitializedTrackedLocked(spec.id, installState.filePath)
                val (trimmedSystem, trimmedPrompt) = fitSystemAndPromptToBudget(
                    systemInstruction = systemInstruction,
                    prompt = prompt,
                    maxInputTokens = ON_DEVICE_MAX_INPUT_TOKENS
                )
                val gguf = activeGgufEngine
                if (gguf != null) {
                    val modelHint = "${spec.id} ${installState.filePath}"
                    val normalizedTurns = TurnNormalizer.normalize(turns)
                    val formatted = if (normalizedTurns.size > 1) {
                        val (sysForTurns, fittedTurns) = fitSystemAndTurnsToBudget(
                            systemInstruction = systemInstruction,
                            turns = normalizedTurns,
                            maxInputTokens = ON_DEVICE_MAX_INPUT_TOKENS
                        )
                        formatGgufMultiTurnPromptForModel(modelHint, sysForTurns, fittedTurns)
                    } else {
                        resolveGgufFormattedPrompt(gguf, modelHint, trimmedSystem, trimmedPrompt)
                    }
                    val startMs = System.currentTimeMillis()
                    val raw = gguf.generate(formatted, maxTokens = effectiveMaxTokens)
                    val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                    val lastUserMsg = TurnNormalizer.normalize(turns).lastOrNull { it.first == "user" }?.second ?: trimmedPrompt
                    val cleaned = sanitizeNativeTutorReply(raw, lastUserMessage = lastUserMsg)
                    val estTokens = estimateTokens(raw)
                    val tokPerSec = estTokens * 1000.0 / elapsedMs.toDouble()
                    android.util.Log.i("NativeLlmManager", "GGUF inferência (${spec.id}): ~$estTokens tok em ${elapsedMs}ms (${String.format(Locale.US, "%.1f", tokPerSec)} tok/s)")
                    com.example.data.diagnostics.AppMetricsTracker.record(
                        category = com.example.data.diagnostics.MetricCategory.LLM_NATIVE,
                        operation = "gguf.generate",
                        durationMs = elapsedMs,
                        success = true,
                        tokensPerSec = tokPerSec,
                        provider = "NATIVE_GGUF",
                        model = spec.id,
                        detail = "tokens=~$estTokens"
                    )
                    Result.success(cleaned to "${spec.displayName} ($activeBackendName)")
                } else {
                    val engine = activeEngine
                        ?: return@withLock Result.failure<Pair<String, String>>(
                            IllegalStateException("Falha ao inicializar motor on-device.")
                        )
                    val convConfig = buildConversationConfig(trimmedSystem, temperature)
                    val responseText = engine.createConversation(convConfig).use { conversation ->
                        conversation.sendMessage(trimmedPrompt).toString().trim()
                    }
                    val lastUserMsg = TurnNormalizer.normalize(turns).lastOrNull { it.first == "user" }?.second ?: trimmedPrompt
                    Result.success(
                        sanitizeNativeTutorReply(responseText, lastUserMessage = lastUserMsg) to "${spec.displayName} ($activeBackendName)"
                    )
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            if (runningInferenceCount.decrementAndGet() <= 0) {
                runningInferenceCount.set(0)
                _isRunningInference.value = false
            }
        }
    }

    /**
     * Streaming nativo on-device via LiteRT-LM `Conversation.sendMessageAsync` (ADR 0014 / Slot E14).
     */
    suspend fun streamNativeResponse(
        systemInstruction: String = "",
        prompt: String,
        temperature: Double = 0.7,
        turns: List<Pair<String, String>> = emptyList(),
        maxTokens: Int = DEFAULT_NATIVE_OUTPUT_TOKENS,
        onDelta: (String) -> Unit
    ): Result<Pair<String, String>> = withContext(inferenceDispatcher) {
        val spec = getActiveModelSpec()
            ?: return@withContext Result.failure(IllegalStateException("Nenhum modelo nativo baixado e ativado."))
        val installState = _installStates.value[spec.id] as? NativeModelInstallState.Installed
            ?: return@withContext Result.failure(IllegalStateException("Arquivo do modelo não encontrado."))

        if (runningInferenceCount.incrementAndGet() > 0) {
            _isRunningInference.value = true
        }
        val effectiveMaxTokens = maxTokens.coerceIn(64, DEFAULT_NATIVE_OUTPUT_TOKENS)
        try {
            engineMutex.withLock {
                ensureEngineInitializedTrackedLocked(spec.id, installState.filePath)
                val (trimmedSystem, trimmedPrompt) = fitSystemAndPromptToBudget(
                    systemInstruction = systemInstruction,
                    prompt = prompt,
                    maxInputTokens = ON_DEVICE_MAX_INPUT_TOKENS
                )
                val gguf = activeGgufEngine
                if (gguf != null) {
                    val modelHint = "${spec.id} ${installState.filePath}"
                    val normalizedTurns = TurnNormalizer.normalize(turns)
                    val formatted = if (normalizedTurns.size > 1) {
                        val (sysForTurns, fittedTurns) = fitSystemAndTurnsToBudget(
                            systemInstruction = systemInstruction,
                            turns = normalizedTurns,
                            maxInputTokens = ON_DEVICE_MAX_INPUT_TOKENS
                        )
                        formatGgufMultiTurnPromptForModel(modelHint, sysForTurns, fittedTurns)
                    } else {
                        resolveGgufFormattedPrompt(gguf, modelHint, trimmedSystem, trimmedPrompt)
                    }
                    val filter = ThinkTagStreamFilter()
                    val fullText = StringBuilder()
                    val rawAccum = StringBuilder()
                    val startMs = System.currentTimeMillis()
                    var firstTokenMs: Long? = null
                    try {
                        gguf.streamGenerate(formatted, maxTokens = effectiveMaxTokens).collect { rawDelta ->
                            if (rawDelta.isNotEmpty()) {
                                if (firstTokenMs == null) firstTokenMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                                rawAccum.append(rawDelta)
                                val cleanDelta = filter.feed(rawDelta)
                                if (cleanDelta.isNotEmpty()) {
                                    fullText.append(cleanDelta)
                                    onDelta(cleanDelta)
                                }
                            }
                        }
                    } catch (ce: CancellationException) {
                        gguf.cancelGeneration()
                        throw ce
                    }
                    val tail = filter.flush()
                    if (tail.isNotEmpty()) {
                        fullText.append(tail)
                        onDelta(tail)
                    }
                    val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                    val estTokens = estimateTokens(rawAccum.toString())
                    val tokPerSec = estTokens * 1000.0 / elapsedMs.toDouble()
                    android.util.Log.i("NativeLlmManager", "GGUF stream (${spec.id}): ~$estTokens tok em ${elapsedMs}ms (${String.format(Locale.US, "%.1f", tokPerSec)} tok/s)")
                    com.example.data.diagnostics.AppMetricsTracker.record(
                        category = com.example.data.diagnostics.MetricCategory.LLM_NATIVE,
                        operation = "gguf.stream",
                        durationMs = elapsedMs,
                        success = true,
                        ttftMs = firstTokenMs,
                        tokensPerSec = tokPerSec,
                        provider = "NATIVE_GGUF",
                        model = spec.id,
                        detail = "tokens=~$estTokens"
                    )
                    val lastUserMsg = TurnNormalizer.normalize(turns).lastOrNull { it.first == "user" }?.second ?: trimmedPrompt
                    val sanitizedGgufFinal = sanitizeNativeTutorReply(fullText.toString(), lastUserMessage = lastUserMsg)
                    Result.success(sanitizedGgufFinal to "${spec.displayName} ($activeBackendName)")
                } else {
                    val engine = activeEngine
                        ?: return@withLock Result.failure<Pair<String, String>>(
                            IllegalStateException("Falha ao inicializar motor on-device.")
                        )
                    val convConfig = buildConversationConfig(trimmedSystem, temperature)
                    val filter = ThinkTagStreamFilter()
                    val fullText = StringBuilder()

                    engine.createConversation(convConfig).use { conversation ->
                        try {
                            conversation.sendMessageAsync(trimmedPrompt).collect { chunk ->
                                val rawDelta = chunk.toString()
                                if (rawDelta.isNotEmpty()) {
                                    val cleanDelta = filter.feed(rawDelta)
                                    if (cleanDelta.isNotEmpty()) {
                                        fullText.append(cleanDelta)
                                        onDelta(cleanDelta)
                                    }
                                }
                            }
                        } catch (ce: CancellationException) {
                            runCatching { conversation.cancelProcess() }
                            throw ce
                        }
                    }
                    val tail = filter.flush()
                    if (tail.isNotEmpty()) {
                        fullText.append(tail)
                        onDelta(tail)
                    }
                    val lastUserMsg = TurnNormalizer.normalize(turns).lastOrNull { it.first == "user" }?.second ?: trimmedPrompt
                    val sanitizedEngineFinal = sanitizeNativeTutorReply(fullText.toString(), lastUserMessage = lastUserMsg)
                    Result.success(sanitizedEngineFinal to "${spec.displayName} ($activeBackendName)")
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            if (runningInferenceCount.decrementAndGet() <= 0) {
                runningInferenceCount.set(0)
                _isRunningInference.value = false
            }
        }
    }

    private fun buildConversationConfig(
        systemInstruction: String,
        temperature: Double
    ): ConversationConfig {
        val safeSys = systemInstruction.trim()
        val sampler = SamplerConfig(
            topK = 40,
            topP = 0.95,
            temperature = temperature.coerceIn(0.0, 2.0)
        )
        return if (safeSys.isNotBlank()) {
            ConversationConfig(
                systemInstruction = Contents.of(safeSys),
                samplerConfig = sampler
            )
        } else {
            ConversationConfig(samplerConfig = sampler)
        }
    }

    /**
     * Igual a [ensureEngineInitializedLocked], mas sinaliza [isPreparingModel] enquanto o modelo
     * precisa ser carregado (chamar sempre sob [engineMutex]).
     */
    private fun ensureEngineInitializedTrackedLocked(modelId: String, modelPath: String) {
        val alreadyLoaded = (activeEngine != null || activeGgufEngine != null) && loadedModelId == modelId
        if (alreadyLoaded) return
        _isPreparingModel.value = true
        try {
            ensureEngineInitializedLocked(modelId, modelPath)
        } finally {
            _isPreparingModel.value = false
        }
    }

    private fun ensureEngineInitializedLocked(modelId: String, modelPath: String) {
        if ((activeEngine != null || activeGgufEngine != null) && loadedModelId == modelId) return
        val modelFile = File(modelPath)
        validateLitertlmHeader(peekFileHeader(modelFile))?.let { headerError ->
            throw IllegalStateException(headerError)
        }
        releaseEngineLocked()

        if (GgufInferenceEngine.isValidGgufHeader(modelFile)) {
            checkGgufMemoryBudget(
                modelFileBytes = modelFile.length(),
                availableRamBytes = getAvailableDeviceRamBytes(),
                contextTokens = ON_DEVICE_MAX_TOKENS
            )?.let { ramError ->
                throw IllegalStateException(ramError)
            }
            val loadStartMs = System.currentTimeMillis()
            val gguf = GgufInferenceEngine(appContext.applicationInfo?.nativeLibraryDir)
            val loaded = gguf.loadModel(modelFile, ON_DEVICE_MAX_TOKENS)
            val loadElapsedMs = (System.currentTimeMillis() - loadStartMs).coerceAtLeast(1L)
            com.example.data.diagnostics.AppMetricsTracker.record(
                category = com.example.data.diagnostics.MetricCategory.MODEL_LOAD,
                operation = "gguf.loadModel",
                durationMs = loadElapsedMs,
                success = loaded,
                provider = "NATIVE_GGUF",
                model = modelId,
                detail = "size=${formatBytes(modelFile.length())}, availRam=${formatBytes(getAvailableDeviceRamBytes())}"
            )
            if (!loaded) {
                val nativeDetail = gguf.lastNativeError().trim()
                gguf.close()
                val suffix = if (nativeDetail.isNotBlank()) " Detalhe: $nativeDetail" else ""
                throw IllegalStateException(
                    "Falha ao inicializar GGUF via llama.cpp (verifique RAM disponível ou integridade de ${modelFile.name}).$suffix"
                )
            }
            activeGgufEngine = gguf
            activeBackendName = "llama.cpp GGUF"
            loadedModelId = modelId
            return
        }

        // Proteção contra crash nativo de GPU (ADR 0011 + ADR 0014):
        // se flag ficou true de crash anterior, pula direto para CPU
        val previousGpuCrash = prefs.getBoolean(KEY_GPU_INIT_IN_PROGRESS, false)
        val gpuEngine = if (!previousGpuCrash) {
            prefs.edit().putBoolean(KEY_GPU_INIT_IN_PROGRESS, true).commit()
            try {
                val gpuConfig = EngineConfig(
                    modelPath = modelPath,
                    backend = Backend.GPU(),
                    maxNumTokens = ON_DEVICE_MAX_TOKENS
                )
                Engine(gpuConfig).also { engine ->
                    engine.initialize()
                    activeBackendName = "GPU"
                    prefs.edit().putBoolean(KEY_GPU_INIT_IN_PROGRESS, false).commit()
                }
            } catch (_: Exception) {
                prefs.edit().putBoolean(KEY_GPU_INIT_IN_PROGRESS, false).commit()
                null
            }
        } else {
            null
        }

        if (gpuEngine != null) {
            activeEngine = gpuEngine
            loadedModelId = modelId
            return
        }

        val cpuConfig = EngineConfig(
            modelPath = modelPath,
            backend = Backend.CPU(),
            maxNumTokens = ON_DEVICE_MAX_TOKENS
        )
        activeEngine = Engine(cpuConfig).also { it.initialize() }
        activeBackendName = "CPU"
        loadedModelId = modelId
    }

    private fun releaseEngineLocked() {
        try {
            activeEngine?.close()
        } catch (_: Exception) {
        }
        try {
            activeGgufEngine?.close()
        } catch (_: Exception) {
        }
        activeEngine = null
        activeGgufEngine = null
        loadedModelId = null
        warmedModelId = null
        // Durante um warmup em curso (PREPARING) o estado é conduzido por warmUp().
        if (_warmupState.value == NativeWarmupState.READY) {
            _warmupState.value = NativeWarmupState.IDLE
        }
        activeBackendName = "Não carregado"
    }

    private fun resolveGgufFormattedPrompt(
        gguf: GgufInferenceEngine,
        modelHint: String?,
        systemInstruction: String,
        prompt: String
    ): String = resolveGgufPromptWithFallback(
        modelHint = modelHint,
        systemInstruction = systemInstruction,
        prompt = prompt,
        nativeTemplateFormatter = { sys, usr -> gguf.formatChatTemplate(sys, usr) }
    )

    private fun formatGgufPrompt(
        systemInstruction: String,
        prompt: String,
        modelHint: String? = loadedModelId
    ): String = formatGgufPromptForModel(modelHint, systemInstruction, prompt)

    internal data class ResolvedModelAsset(
        val url: String,
        val expectedSizeBytes: Long = 0L,
        val expectedSha256: String? = null
    )

    private fun resolveBestLitertlmAsset(spec: NativeLlmModelSpec): ResolvedModelAsset {
        return try {
            val apiUrl = "https://huggingface.co/api/models/${spec.hfRepoId}/tree/main"
            val reqBuilder = Request.Builder().url(apiUrl)
            val token = _hfToken.value.trim()
            if (token.isNotEmpty()) {
                reqBuilder.addHeader("Authorization", "Bearer $token")
            }
            val resp = httpClient.newCall(reqBuilder.build()).execute()
            if (!resp.isSuccessful) {
                resp.close()
                return ResolvedModelAsset(spec.fallbackDirectUrl, spec.estimatedBytes, null)
            }
            val bodyStr = resp.body?.string().orEmpty()
            resp.close()

            selectPreferredAssetFromHfTree(spec, bodyStr)
        } catch (_: Exception) {
            ResolvedModelAsset(spec.fallbackDirectUrl, spec.estimatedBytes, null)
        }
    }

    private fun resolveModelFile(spec: NativeLlmModelSpec): File {
        val gguf = File(modelsDir, "${spec.id}.gguf")
        if (gguf.exists() && gguf.length() > MIN_VALID_MODEL_BYTES) return gguf
        return File(modelsDir, "${spec.id}.litertlm")
    }

    private fun updateState(modelId: String, state: NativeModelInstallState) {
        _installStates.update { current ->
            current.toMutableMap().apply { put(modelId, state) }
        }
    }

    companion object {
        private const val PREFS_NAME = "lexicage_native_llm_prefs"
        private const val KEY_ACTIVE_MODEL_ID = "active_native_model_id"
        private const val KEY_HF_TOKEN = "hf_token"
        internal const val KEY_GPU_INIT_IN_PROGRESS = "gpu_init_in_progress"
        private const val MIN_VALID_MODEL_BYTES = 1_000_000L
        internal const val ON_DEVICE_MAX_TOKENS = 2048
        internal const val ON_DEVICE_MAX_INPUT_TOKENS = 1536
        internal const val DEFAULT_NATIVE_OUTPUT_TOKENS = 512
        private const val CHARS_PER_TOKEN_ESTIMATE = 3.5

        /**
         * Mensagem entregue a `onComplete(false, ...)` de [importLocalModel] quando a importação é
         * cancelada (central de tarefas ou botão do card); distingue cancelamento de falha.
         */
        const val IMPORT_CANCELLED_MESSAGE = "Importação cancelada."

        /** Prompt fixo e curto do warmup (P3 / ADR 0058); a saída é descartada. */
        internal const val WARMUP_SYSTEM_PROMPT = "Você é um tutor de idiomas. Responda de forma breve."
        internal const val WARMUP_USER_PROMPT = "Olá"
        internal const val WARMUP_MAX_TOKENS = 1

        /**
         * Estado final de um warmup (função pura, testável na JVM). Só é [NativeWarmupState.READY] se o
         * modelo aquecido ainda for o ativo; troca de modelo durante o warmup -> [NativeWarmupState.IDLE]
         * (permite novo warmup para o novo modelo); falha com o mesmo modelo -> [NativeWarmupState.FAILED].
         * Nunca retorna [NativeWarmupState.PREPARING].
         */
        internal fun resolveWarmupTerminalState(
            warmedModelId: String,
            activeModelIdAtEnd: String?,
            outcome: WarmupOutcome
        ): NativeWarmupState = when {
            activeModelIdAtEnd != warmedModelId -> NativeWarmupState.IDLE
            outcome == WarmupOutcome.SUCCEEDED -> NativeWarmupState.READY
            else -> NativeWarmupState.FAILED
        }

        /**
         * `true` quando um warmup que não resultou em READY deve ser repetido para o NOVO modelo ativo:
         * o modelo ativo mudou durante a tentativa, o estado voltou a IDLE e ainda há tentativas.
         * A verificação de provedor NATIVE fica a cargo do chamador (`LLMManager.warmUpNativeModel`).
         */
        internal fun shouldRetryWarmUpForNewModel(
            modelIdBefore: String?,
            modelIdAfter: String?,
            stateAfter: NativeWarmupState,
            attemptsSoFar: Int,
            maxAttempts: Int = MAX_WARMUP_ATTEMPTS
        ): Boolean = attemptsSoFar < maxAttempts &&
            modelIdAfter != null &&
            modelIdAfter != modelIdBefore &&
            stateAfter == NativeWarmupState.IDLE

        internal const val MAX_WARMUP_ATTEMPTS = 2

        internal fun selectPreferredAssetFromHfTree(
            spec: NativeLlmModelSpec,
            treeJson: String
        ): ResolvedModelAsset {
            val array = runCatching { JSONArray(treeJson) }.getOrNull()
                ?: return ResolvedModelAsset(spec.fallbackDirectUrl, spec.estimatedBytes, null)
            data class TreeEntry(val path: String, val size: Long, val sha256: String?)
            val candidates = mutableListOf<TreeEntry>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val path = obj.optString("path")
                val size = obj.optLong("size", 0L)
                val sha = obj.optJSONObject("lfs")?.optString("oid", "")
                    ?.takeIf { it.length == 64 }
                if (path.endsWith(".litertlm", ignoreCase = true) ||
                    path.endsWith(".task", ignoreCase = true)
                ) {
                    candidates.add(TreeEntry(path, size, sha))
                }
            }
            val preferred = candidates.firstOrNull { it.path.equals(spec.defaultFileName, ignoreCase = true) }
                ?: candidates.firstOrNull { it.path.contains("q4", ignoreCase = true) || it.path.contains("int4", ignoreCase = true) }
                ?: candidates.minByOrNull { it.size }

            return if (preferred != null) {
                ResolvedModelAsset(
                    url = "https://huggingface.co/${spec.hfRepoId}/resolve/main/${preferred.path}",
                    expectedSizeBytes = preferred.size,
                    expectedSha256 = preferred.sha256
                )
            } else {
                ResolvedModelAsset(spec.fallbackDirectUrl, spec.estimatedBytes, null)
            }
        }

        internal fun computeFileSha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { fis ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val r = fis.read(buf)
                    if (r == -1) break
                    digest.update(buf, 0, r)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        internal fun peekFileHeader(file: File, maxBytes: Int = 16): ByteArray {
            if (!file.exists() || !file.canRead()) return ByteArray(0)
            return runCatching {
                FileInputStream(file).use { fis ->
                    val buf = ByteArray(maxBytes)
                    val read = fis.read(buf)
                    if (read > 0) buf.copyOf(read) else ByteArray(0)
                }
            }.getOrDefault(ByteArray(0))
        }

        internal fun isGgufHeader(firstBytes: ByteArray): Boolean {
            return firstBytes.size >= 4 &&
                firstBytes[0] == 'G'.code.toByte() &&
                firstBytes[1] == 'G'.code.toByte() &&
                firstBytes[2] == 'U'.code.toByte() &&
                firstBytes[3] == 'F'.code.toByte()
        }

        internal fun validateLitertlmHeader(firstBytes: ByteArray): String? {
            if (firstBytes.isEmpty()) {
                return "Arquivo vazio ou ilegível."
            }
            if (isGgufHeader(firstBytes)) {
                return null
            }
            if (firstBytes.size >= 2 &&
                firstBytes[0] == 'P'.code.toByte() &&
                firstBytes[1] == 'K'.code.toByte()
            ) {
                return "Arquivo .zip/.apk compactado detectado. Extraia o arquivo .litertlm ou .gguf antes de importar."
            }
            val headText = runCatching {
                String(firstBytes.copyOf(firstBytes.size.coerceAtMost(16)), Charsets.US_ASCII)
            }.getOrDefault("").trimStart()
            if (headText.startsWith("<") || headText.startsWith("{")) {
                return "Arquivo HTML/JSON inválido em vez de modelo .litertlm ou .gguf."
            }
            return null
        }

        internal fun estimateTokens(text: String): Int {
            if (text.isEmpty()) return 0
            return kotlin.math.ceil(text.length / CHARS_PER_TOKEN_ESTIMATE).toInt()
        }

        /**
         * Garante que systemInstruction + prompt caibam no orçamento de tokens de entrada
         * (deixando espaço para os tokens de saída dentro da janela de 2048 tokens do modelo).
         * Em caso de excesso, preserva o final do prompt (mensagem atual do aluno) e limita
         * a instrução de sistema proporcionalmente.
         */
        internal fun fitPromptToTokenBudget(
            systemInstruction: String,
            prompt: String,
            maxInputTokens: Int = ON_DEVICE_MAX_INPUT_TOKENS
        ): String {
            val sys = systemInstruction.trim()
            val usr = prompt.trim()
            val combined = if (sys.isNotBlank()) "$sys\n\n$usr" else usr
            if (estimateTokens(combined) <= maxInputTokens) return combined

            val maxChars = (maxInputTokens * CHARS_PER_TOKEN_ESTIMATE).toInt().coerceAtLeast(256)
            if (sys.isBlank()) {
                return usr.takeLast(maxChars)
            }
            val sysBudget = (maxChars * 0.55).toInt()
            val usrBudget = (maxChars - sysBudget - 2).coerceAtLeast(128)
            val trimmedSys = if (sys.length > sysBudget) sys.take(sysBudget) else sys
            val trimmedUsr = if (usr.length > usrBudget) usr.takeLast(usrBudget) else usr
            return "$trimmedSys\n\n$trimmedUsr"
        }

        /**
         * Contabiliza o tamanho real de `systemInstruction` + `prompt` juntos dentro de
         * `maxInputTokens` (deixando reserva garantida de saída dentro da janela de 2048 tokens)
         * e retorna ambos ajustados para passar separados ao ConversationConfig + sendMessage.
         */
        internal fun fitSystemAndPromptToBudget(
            systemInstruction: String,
            prompt: String,
            maxInputTokens: Int = ON_DEVICE_MAX_INPUT_TOKENS
        ): Pair<String, String> {
            val sys = systemInstruction.trim()
            val usr = prompt.trim()
            if (estimateTokens(sys) + estimateTokens(usr) <= maxInputTokens) {
                return sys to usr
            }

            val totalCharsBudget = (maxInputTokens * CHARS_PER_TOKEN_ESTIMATE).toInt().coerceAtLeast(256)
            if (sys.isBlank()) {
                return "" to usr.takeLast(totalCharsBudget)
            }
            val maxSysChars = (totalCharsBudget * 0.55).toInt().coerceAtLeast(128)
            val trimmedSys = if (sys.length > maxSysChars) sys.take(maxSysChars) else sys
            val remainingForUsr = (totalCharsBudget - trimmedSys.length).coerceAtLeast(128)
            val trimmedUsr = if (usr.length > remainingForUsr) usr.takeLast(remainingForUsr) else usr
            return trimmedSys to trimmedUsr
        }

        internal fun fitSystemAndTurnsToBudget(
            systemInstruction: String,
            turns: List<Pair<String, String>>,
            maxInputTokens: Int = ON_DEVICE_MAX_INPUT_TOKENS
        ): Pair<String, List<Pair<String, String>>> {
            val sys = systemInstruction.trim()
            val normalized = TurnNormalizer.normalize(turns)
            if (normalized.isEmpty()) return sys to emptyList()

            val totalCharsBudget = (maxInputTokens * CHARS_PER_TOKEN_ESTIMATE).toInt().coerceAtLeast(320)
            val maxSysChars = (totalCharsBudget * 0.50).toInt().coerceAtLeast(128)
            val trimmedSys = if (sys.length > maxSysChars) sys.take(maxSysChars) else sys
            val turnsCharBudget = (totalCharsBudget - trimmedSys.length).coerceAtLeast(160)

            val kept = ArrayDeque<Pair<String, String>>()
            var usedChars = 0
            for (idx in normalized.indices.reversed()) {
                val (role, rawText) = normalized[idx]
                val isLast = idx == normalized.lastIndex
                val text = rawText.trim()
                val remaining = turnsCharBudget - usedChars
                if (isLast) {
                    val clipped = if (text.length > turnsCharBudget) text.takeLast(turnsCharBudget) else text
                    kept.addFirst(role to clipped)
                    usedChars += clipped.length
                } else if (remaining > 40) {
                    if (text.length <= remaining) {
                        kept.addFirst(role to text)
                        usedChars += text.length + 20
                    } else {
                        break
                    }
                } else {
                    break
                }
            }
            val resultTurns = kept.toList()
            val fixedStart = if (resultTurns.firstOrNull()?.first == "model" && resultTurns.size > 1) {
                resultTurns.drop(1)
            } else {
                resultTurns
            }
            return trimmedSys to fixedStart
        }

        internal fun formatGgufMultiTurnPromptForModel(
            modelHint: String?,
            systemInstruction: String,
            turns: List<Pair<String, String>>
        ): String {
            val normalized = TurnNormalizer.normalize(turns)
            if (normalized.size <= 1) {
                return formatGgufPromptForModel(modelHint, systemInstruction, normalized.firstOrNull()?.second.orEmpty())
            }
            val sys = systemInstruction.trim()
            val hint = modelHint.orEmpty().lowercase(Locale.ROOT)
            return when {
                hint.contains("gemma") -> {
                    buildString {
                        normalized.forEachIndexed { idx, (role, text) ->
                            val gemmaRole = if (role == "user") "user" else "model"
                            val content = if (idx == 0 && gemmaRole == "user" && sys.isNotBlank()) {
                                "$sys\n\n$text"
                            } else {
                                text
                            }
                            append("<start_of_turn>").append(gemmaRole).append('\n')
                            append(content).append("<end_of_turn>\n")
                        }
                        append("<start_of_turn>model\n")
                    }
                }
                hint.contains("llama") -> {
                    buildString {
                        append("<|begin_of_text|>")
                        if (sys.isNotBlank()) {
                            append("<|start_header_id|>system<|end_header_id|>\n\n")
                            append(sys).append("<|eot_id|>")
                        }
                        for ((role, text) in normalized) {
                            val llamaRole = if (role == "user") "user" else "assistant"
                            append("<|start_header_id|>").append(llamaRole).append("<|end_header_id|>\n\n")
                            append(text).append("<|eot_id|>")
                        }
                        append("<|start_header_id|>assistant<|end_header_id|>\n\n")
                    }
                }
                else -> {
                    val isQwen3 = hint.contains("qwen3")
                    val allTextHasDirective = sys.contains("/no_think") || sys.contains("/think") ||
                        normalized.any { it.second.contains("/no_think") || it.second.contains("/think") }
                    val effectiveSys = if (isQwen3 && !allTextHasDirective) {
                        if (sys.isNotBlank()) "/no_think\n$sys" else "/no_think"
                    } else {
                        sys
                    }
                    buildString {
                        if (effectiveSys.isNotBlank()) {
                            append("<|im_start|>system\n").append(effectiveSys).append("<|im_end|>\n")
                        }
                        for ((role, text) in normalized) {
                            val chatRole = if (role == "user") "user" else "assistant"
                            append("<|im_start|>").append(chatRole).append('\n')
                            append(text).append("<|im_end|>\n")
                        }
                        append("<|im_start|>assistant\n")
                    }
                }
            }
        }

        @Volatile
        private var INSTANCE: NativeLlmManager? = null

        fun getInstance(context: Context): NativeLlmManager {
            val appCtx = context.applicationContext
            val existing = INSTANCE
            if (existing != null && existing.appContext === appCtx) return existing
            return synchronized(this) {
                val current = INSTANCE
                if (current != null && current.appContext === appCtx) {
                    current
                } else {
                    NativeLlmManager(appCtx).also { INSTANCE = it }
                }
            }
        }

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 MB"
            val mb = bytes.toDouble() / 1_048_576.0
            return if (mb >= 1024.0) {
                String.format(Locale.US, "%.2f GB", mb / 1024.0)
            } else {
                String.format(Locale.US, "%.0f MB", mb)
            }
        }

        private const val GGUF_RAM_SAFETY_MULTIPLIER = 1.4

        internal fun estimateRequiredGgufRamBytes(
            modelFileBytes: Long,
            contextTokens: Int = ON_DEVICE_MAX_TOKENS
        ): Long {
            val safeModelBytes = modelFileBytes.coerceAtLeast(0L)
            val multiplierFloorBytes = (safeModelBytes.toDouble() * GGUF_RAM_SAFETY_MULTIPLIER).toLong()
            val kvCacheBytes = (contextTokens.toLong() * 128L * 1024L).coerceAtLeast(128L * 1024L * 1024L)
            val runtimeOverheadBytes = 128L * 1024L * 1024L
            return maxOf(multiplierFloorBytes, safeModelBytes + kvCacheBytes + runtimeOverheadBytes)
        }

        internal fun checkGgufMemoryBudget(
            modelFileBytes: Long,
            availableRamBytes: Long,
            contextTokens: Int = ON_DEVICE_MAX_TOKENS
        ): String? {
            if (availableRamBytes <= 0L || modelFileBytes <= 0L) return null
            val requiredBytes = estimateRequiredGgufRamBytes(modelFileBytes, contextTokens)
            return if (availableRamBytes < requiredBytes) {
                "RAM livre insuficiente para carregar este modelo GGUF " +
                    "(disponível: ${formatBytes(availableRamBytes)}, estimado necessário: ${formatBytes(requiredBytes)}). " +
                    "Feche outros aplicativos ou use uma quantização menor (ex: Q4_0, mais rápido em ARM, ou Q4_K_M)."
            } else {
                null
            }
        }

        internal fun resolveGgufPromptWithFallback(
            modelHint: String?,
            systemInstruction: String,
            prompt: String,
            nativeTemplateFormatter: (systemPrompt: String, userPrompt: String) -> String?
        ): String {
            val sys = systemInstruction.trim()
            val usr = prompt.trim()
            val nativeFormatted = runCatching {
                nativeTemplateFormatter(sys, usr)?.takeIf { it.isNotBlank() }
            }.getOrNull()
            return nativeFormatted ?: formatGgufPromptForModel(modelHint, sys, usr)
        }

        internal fun stripThinkBlocks(raw: String): String {
            if (raw.isEmpty()) return ""
            return raw
                .replace(Regex("(?is)<think>.*?</think>"), "")
                .replace(Regex("(?is)<think>.*$"), "")
                .replace(Regex("(?i)</think>"), "")
                .trim()
        }

        private val META_PREAMBLE_REGEX = Regex(
            pattern = """^(?:(?:certo|certamente|claro|sicuro|ok|okay|va bene|perfetto|ottimo|bene|sure|of course)[!.,\s]*)?(?:ecco(?:\s+una|\s+la|\s+il)?\s+(?:mia\s+)?risposta(?:\s+in\s+[\p{L}-]+)?|aqui\s+est[áa]\s+(?:uma\s+|a\s+)?(?:minha\s+)?resposta(?:\s+em\s+[\p{L}-]+)?|risposta(?:\s+del\s+tutor)?|here(?:'s| is)\s+(?:a\s+|my\s+)?(?:response|reply)|tutor|lexicage\s+ai|assistente|assistant)\s*:\s*""",
            option = RegexOption.IGNORE_CASE
        )

        private val USER_QUOTE_INTRO_REGEX = Regex(
            pattern = """^(?:hai\s+detto|tu\s+hai\s+detto|l['’]alunno\s+ha\s+detto|você\s+disse|aluno\s+disse|aluno|studente)\s*:\s*""",
            option = RegexOption.IGNORE_CASE
        )

        private val AFFIRMATIVE_FILLER_REGEX = Regex(
            pattern = """^(?:certo|certamente|claro|sicuro|va bene|perfetto|ok|okay|sure|of course)[!.,\s]+""",
            option = RegexOption.IGNORE_CASE
        )

        /**
         * Higieniza respostas de modelos GGUF compactos (`0.5B–1.7B`):
         * - Remove blocos `<think>...</think>` residuais;
         * - Remove preâmbulos meta (ex.: `"Certo! Ecco una risposta in italiano: ..."`), preservando payloads JSON;
         * - Remove eco verbatim no início quando a resposta repete a fala multi-palavra do aluno (inclusive após `"Certo!"` / `"Claro!"`).
         */
        internal fun sanitizeNativeTutorReply(
            raw: String,
            lastUserMessage: String = ""
        ): String {
            var current = stripThinkBlocks(raw)
            if (current.isBlank()) return ""
            // Nunca mutila payloads estruturados (JSON da Fase 2 ou hints)
            if (current.startsWith("{") || current.startsWith("[") || current.startsWith("```")) {
                return current
            }

            // 1. Remove preâmbulo meta no início, se restar conteúdo real
            var preambleRemoved = false
            val preambleMatch = META_PREAMBLE_REGEX.find(current)
            if (preambleMatch != null) {
                val afterPreamble = current.substring(preambleMatch.range.last + 1).trim()
                if (afterPreamble.isNotBlank()) {
                    current = afterPreamble
                    preambleRemoved = true
                }
            }

            // Desembrulha aspas externas deixadas após preâmbulo (ex.: `"Ieri sono andato..."`)
            if (preambleRemoved && current.length >= 2) {
                val unwrapped = unwrapMatchingQuotes(current)
                if (unwrapped.isNotBlank()) {
                    current = unwrapped
                }
            }

            // 2. Remove marcador explícito de citação do aluno se vier antes de eco/resposta
            val userIntroMatch = USER_QUOTE_INTRO_REGEX.find(current)
            if (userIntroMatch != null) {
                val afterIntro = current.substring(userIntroMatch.range.last + 1).trim()
                if (afterIntro.isNotBlank()) {
                    current = afterIntro
                }
            }

            // 3. Remove eco verbatim da última mensagem do aluno (inclusive precedido por "Certo!" / "Claro!")
            val normalizedUserCore = lastUserMessage
                .trim()
                .trim('"', '”', '“', '\'', '’', '.', '!', '?')
                .replace(Regex("\\s+"), " ")
                .trim()
            val wordCount = normalizedUserCore.split(' ').count { it.isNotBlank() }
            if (normalizedUserCore.length >= 8 && wordCount >= 2) {
                val directStart = current.trimStart('"', '“', '\'', '‘', ' ')
                val afterFiller = AFFIRMATIVE_FILLER_REGEX.find(directStart)?.let { m ->
                    directStart.substring(m.range.last + 1).trimStart('"', '“', '\'', '‘', ' ')
                }
                val candidateAndEnd = listOfNotNull(
                    findNormalizedPrefixEnd(directStart, normalizedUserCore).takeIf { it > 0 }?.let { directStart to it },
                    afterFiller?.let { stripped ->
                        findNormalizedPrefixEnd(stripped, normalizedUserCore).takeIf { it > 0 }?.let { stripped to it }
                    }
                ).firstOrNull()

                if (candidateAndEnd != null) {
                    val (matchedSource, matchPrefix) = candidateAndEnd
                    val remainder = matchedSource
                        .substring(matchPrefix)
                        .trimStart('"', '”', '\'', '’', '.', ',', ':', ';', '!', '?', ' ', '\n', '\r', '-', '—')
                    val meaningfulChars = remainder.count { it.isLetterOrDigit() }
                    if (meaningfulChars >= 6) {
                        current = remainder.replaceFirstChar { ch ->
                            if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
                        }
                    }
                }
            }

            return current.trim()
        }

        private fun unwrapMatchingQuotes(text: String): String {
            val trimmed = text.trim()
            val pairs = listOf('"' to '"', '“' to '”', '\'' to '\'')
            for ((open, close) in pairs) {
                if (trimmed.length >= 2 && trimmed.first() == open && trimmed.last() == close) {
                    val inner = trimmed.substring(1, trimmed.length - 1).trim()
                    if (!inner.contains(close)) {
                        return inner
                    }
                }
            }
            return trimmed
        }

        private fun findNormalizedPrefixEnd(text: String, expectedCore: String): Int {
            var ti = 0
            var ei = 0
            while (ei < expectedCore.length) {
                val ec = expectedCore[ei]
                if (ec.isWhitespace()) {
                    if (ti >= text.length || !text[ti].isWhitespace()) return -1
                    while (ti < text.length && text[ti].isWhitespace()) ti++
                    ei++
                } else {
                    if (ti >= text.length) return -1
                    if (!text[ti].equals(ec, ignoreCase = true)) return -1
                    ti++
                    ei++
                }
            }
            if (ti < text.length && text[ti].isLetterOrDigit()) return -1
            return ti
        }

        internal fun formatGgufPromptForModel(
            modelHint: String?,
            systemInstruction: String,
            prompt: String
        ): String {
            val sys = systemInstruction.trim()
            val usr = prompt.trim()
            val hint = modelHint.orEmpty().lowercase(Locale.ROOT)
            return when {
                hint.contains("gemma") -> {
                    val combinedUser = if (sys.isNotBlank()) "$sys\n\n$usr" else usr
                    "<start_of_turn>user\n$combinedUser<end_of_turn>\n<start_of_turn>model\n"
                }
                hint.contains("llama") -> {
                    if (sys.isNotBlank()) {
                        "<|begin_of_text|><|start_header_id|>system<|end_header_id|>\n\n$sys<|eot_id|><|start_header_id|>user<|end_header_id|>\n\n$usr<|eot_id|><|start_header_id|>assistant<|end_header_id|>\n\n"
                    } else {
                        "<|begin_of_text|><|start_header_id|>user<|end_header_id|>\n\n$usr<|eot_id|><|start_header_id|>assistant<|end_header_id|>\n\n"
                    }
                }
                else -> {
                    val isQwen3 = hint.contains("qwen3")
                    val alreadyHasThinkDirective = sys.contains("/no_think") || sys.contains("/think") ||
                        usr.contains("/no_think") || usr.contains("/think")
                    val effectiveSys = if (isQwen3 && !alreadyHasThinkDirective) {
                        if (sys.isNotBlank()) "/no_think\n$sys" else "/no_think"
                    } else {
                        sys
                    }
                    if (effectiveSys.isNotBlank()) {
                        "<|im_start|>system\n$effectiveSys<|im_end|>\n<|im_start|>user\n$usr<|im_end|>\n<|im_start|>assistant\n"
                    } else {
                        "<|im_start|>user\n$usr<|im_end|>\n<|im_start|>assistant\n"
                    }
                }
            }
        }
    }
}
