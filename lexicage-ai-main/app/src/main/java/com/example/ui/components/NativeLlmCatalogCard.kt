package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.llm.NativeLlmManager
import com.example.data.llm.NativeLlmModelSpec
import com.example.data.llm.NativeModelInstallState
import com.example.data.tasks.BackgroundTaskCenter
import com.example.data.tasks.TaskState
import com.example.model.ThemeColors
import com.example.model.ThemeConfig
import com.example.ui.BaseViewModel
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiThemeConfig
import com.example.ui.theme.LocalLexiTokens
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import com.example.ui.theme.chipLabel
import com.example.ui.theme.chatBody

/**
 * Ponte entre o download de modelos on-device e a central de tarefas (P15, sheet "Tarefas").
 *
 * Usa o mesmo id de tarefa do espelhamento do [BaseViewModel]
 * ([BaseViewModel.nativeDownloadTaskId]); por isso registrar aqui e lá é idempotente.
 * Cancelar chama [NativeLlmManager.cancelDownload]; tentar de novo chama
 * [NativeLlmManager.startDownload].
 */
object NativeDownloadTaskReporter {

    /**
     * O download/importação emite estados a cada ~200 ms; a central recebe no máximo ~4
     * atualizações de progresso por segundo por modelo. Início/fim/falha nunca são limitados.
     */
    private val progressThrottle = TaskProgressThrottle()

    /**
     * Modelos com importação local em curso (entre [startImport] e [finishImport]). Enquanto
     * presentes, [sync] não fecha nem reabre a tarefa: quem a conclui é [finishImport], com a
     * mensagem real (falha, cancelamento ou sucesso).
     */
    private val importsInFlight = ConcurrentHashMap<String, Boolean>()

    /**
     * Se o último estado visto por [sync] para cada modelo era Downloading. Uma tarefa já
     * encerrada (falha/cancelada/concluída) só é reaberta numa *nova* entrada em Downloading,
     * nunca em emissões repetidas do mesmo download.
     */
    private val lastSeenDownloading = ConcurrentHashMap<String, Boolean>()

    fun taskId(modelId: String): String = BaseViewModel.nativeDownloadTaskId(modelId)

    /** Registra (ou reinicia) a tarefa no instante do toque em "Baixar", antes do 1º progresso. */
    fun start(center: BackgroundTaskCenter, native: NativeLlmManager, spec: NativeLlmModelSpec) {
        progressThrottle.reset(taskId(spec.id))
        center.start(
            title = spec.displayName,
            id = taskId(spec.id),
            progress = null,
            detail = com.example.data.I18n.formatOr(
                "task_native_download_preparing",
                "Preparando download (${spec.sizeLabel})",
                spec.sizeLabel
            ),
            onCancel = { native.cancelDownload(spec.id) },
            onRetry = { native.startDownload(spec) }
        )
    }

    /**
     * Registra a importação de um arquivo local (.litertlm/.gguf) como tarefa cancelável.
     * Sem "tentar de novo" pela central: reimportar exige escolher o arquivo de novo.
     */
    fun startImport(center: BackgroundTaskCenter, native: NativeLlmManager, spec: NativeLlmModelSpec) {
        progressThrottle.reset(taskId(spec.id))
        importsInFlight[spec.id] = true
        center.start(
            title = spec.displayName,
            id = taskId(spec.id),
            progress = null,
            detail = com.example.data.I18n.tOr("task_native_import_running", "Importando arquivo local…"),
            onCancel = { native.cancelDownload(spec.id) },
            onRetry = null
        )
    }

    /**
     * Conclui a tarefa de importação a partir do callback de [NativeLlmManager.importLocalModel].
     * Uma falha de importação volta o estado do modelo para "não instalado" (que o espelhamento
     * trata como cancelamento); aqui a tarefa é marcada como falha com a mensagem real.
     * [cancelled] (por padrão, quando [message] é [NativeLlmManager.IMPORT_CANCELLED_MESSAGE])
     * encerra a tarefa como cancelada, nunca como falha.
     */
    fun finishImport(
        center: BackgroundTaskCenter,
        modelId: String,
        success: Boolean,
        message: String,
        cancelled: Boolean = !success && message == NativeLlmManager.IMPORT_CANCELLED_MESSAGE
    ) {
        val id = taskId(modelId)
        importsInFlight.remove(modelId)
        progressThrottle.reset(id)
        val existing = center.get(id)
        if (success) {
            if (existing?.state == TaskState.RUNNING) center.finish(id, detail = message)
            return
        }
        if (cancelled) {
            // Cancelado pela central (já CANCELED) ou pelo botão do card (ainda RUNNING).
            if (existing?.state == TaskState.RUNNING) center.cancel(id, invokeCallback = false)
            return
        }
        when (existing?.state) {
            TaskState.RUNNING -> center.fail(id, message)
            TaskState.CANCELED, null -> {
                // Reabre só para registrar a falha (sem ações: o usuário escolhe o arquivo de novo).
                center.start(title = existing?.title ?: modelId, id = id, detail = message)
                center.fail(id, message)
            }
            else -> Unit
        }
    }

    /** Baixa [spec] reportando à central: registra a tarefa e dispara o download existente. */
    fun startDownload(center: BackgroundTaskCenter, native: NativeLlmManager, spec: NativeLlmModelSpec) {
        start(center, native, spec)
        native.startDownload(spec)
    }

    /** Reflete um estado de instalação na tarefa correspondente (progresso/conclusão/falha/cancelamento). */
    fun sync(
        center: BackgroundTaskCenter,
        native: NativeLlmManager,
        modelId: String,
        state: NativeModelInstallState
    ) {
        val id = taskId(modelId)
        val existing = center.get(id)
        val wasDownloading = lastSeenDownloading.put(
            modelId,
            state is NativeModelInstallState.Downloading
        ) == true
        if (importsInFlight.containsKey(modelId)) {
            // Importação local: só reflete o progresso; início/fim ficam com startImport/finishImport
            // (evita concluir como "Instalado" uma reimportação que falhou, ou reabrir uma tarefa
            // que o usuário acabou de cancelar).
            if (state is NativeModelInstallState.Downloading &&
                existing?.state == TaskState.RUNNING &&
                progressThrottle.tryAcquire(id)
            ) {
                center.update(id, progress = state.progress.takeIf { it > 0f }, detail = state.statusLabel)
            }
            return
        }
        when (state) {
            is NativeModelInstallState.Downloading -> {
                val progress = state.progress.takeIf { it > 0f }
                // Reabre uma tarefa encerrada só numa nova entrada em Downloading; emissões
                // repetidas do mesmo download não ressuscitam tarefas falhas/canceladas.
                if (existing == null || (existing.state != TaskState.RUNNING && !wasDownloading)) {
                    val spec = NativeLlmModelSpec.findById(modelId)
                    progressThrottle.tryAcquire(id, force = true)
                    center.start(
                        title = spec?.displayName ?: modelId,
                        id = id,
                        progress = progress,
                        detail = state.statusLabel,
                        onCancel = { native.cancelDownload(modelId) },
                        onRetry = spec?.let { s -> { native.startDownload(s) } }
                    )
                } else if (progressThrottle.tryAcquire(id)) {
                    center.update(id, progress = progress, detail = state.statusLabel)
                }
            }
            is NativeModelInstallState.Installed -> {
                progressThrottle.reset(id)
                if (existing?.state == TaskState.RUNNING) {
                    val sizeLabel = NativeLlmManager.formatBytes(state.fileSizeBytes)
                    center.finish(
                        id,
                        detail = com.example.data.I18n.formatOr("task_native_installed", "Instalado ($sizeLabel)", sizeLabel)
                    )
                }
            }
            is NativeModelInstallState.Error -> {
                progressThrottle.reset(id)
                if (existing?.state == TaskState.RUNNING) center.fail(id, state.message)
            }
            NativeModelInstallState.NotInstalled -> {
                progressThrottle.reset(id)
                if (existing?.state == TaskState.RUNNING) center.cancel(id, invokeCallback = false)
            }
        }
    }

    /** [sync] para todos os modelos de um snapshot de [NativeLlmManager.installStates]. */
    fun syncAll(
        center: BackgroundTaskCenter,
        native: NativeLlmManager,
        states: Map<String, NativeModelInstallState>
    ) {
        for ((modelId, state) in states) {
            sync(center, native, modelId, state)
        }
    }
}

@Composable
fun NativeLlmCatalogCard(
    colors: ThemeColors,
    modifier: Modifier = Modifier,
    theme: ThemeConfig = LocalLexiThemeConfig.current,
    // P15: downloads reportam progresso/conclusão/falha ao sheet "Tarefas".
    // Mesma instância de BaseViewModel.backgroundTaskCenter (BackgroundTaskCenter.global).
    taskCenter: BackgroundTaskCenter = BackgroundTaskCenter.global
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tokens = LocalLexiTokens.current
    val nativeManager = remember(context) { NativeLlmManager.getInstance(context) }

    val primaryColor = colors.accent
    val mutedColor = colors.textSecondary
    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.textSecondary,
        focusedPlaceholderColor = colors.textSecondary,
        unfocusedPlaceholderColor = colors.textSecondary,
        cursorColor = colors.accent
    )

    val installStates by nativeManager.installStates.collectAsState()
    val activeModelId by nativeManager.activeModelId.collectAsState()
    val hfTokenSaved by nativeManager.hfToken.collectAsState()
    val isRunningInference by nativeManager.isRunningInference.collectAsState()

    var selectedStoreTab by remember { mutableIntStateOf(0) }
    var showTokenConfig by remember { mutableStateOf(false) }
    var hfTokenInput by remember(hfTokenSaved) { mutableStateOf(hfTokenSaved) }
    var showTokenText by remember { mutableStateOf(false) }
    var pendingImportSpec by remember { mutableStateOf<NativeLlmModelSpec?>(null) }
    var testResultText by remember { mutableStateOf<String?>(null) }

    val installedModels = remember(installStates) {
        NativeLlmModelSpec.CATALOG.filter { spec ->
            installStates[spec.id] is NativeModelInstallState.Installed
        }
    }

    // Mantém a tarefa do sheet "Tarefas" em dia enquanto o catálogo está visível
    // (idempotente com o espelhamento do BaseViewModel).
    LaunchedEffect(installStates, taskCenter) {
        NativeDownloadTaskReporter.syncAll(taskCenter, nativeManager, installStates)
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val spec = pendingImportSpec
        pendingImportSpec = null
        if (uri != null && spec != null) {
            // Importações longas aparecem no sheet "Tarefas" (cancelável). Se já houver um
            // download/importação em curso, o gerenciador recusa e a tarefa atual não é tocada.
            val busy = nativeManager.installStates.value[spec.id] is NativeModelInstallState.Downloading
            if (!busy) {
                NativeDownloadTaskReporter.startImport(taskCenter, nativeManager, spec)
            }
            nativeManager.importLocalModel(spec, uri) { ok, msg ->
                if (!busy) {
                    NativeDownloadTaskReporter.finishImport(taskCenter, spec.id, ok, msg)
                }
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    LexiSurfaceCard(
        theme = theme,
        modifier = modifier.testTag("native_llm_catalog_card"),
        highlighted = true,
        highlightColor = primaryColor,
        translucent = true,
        cornerRadius = tokens.radiusMedium,
        contentPadding = 16.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = primaryColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.OfflineBolt,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Loja de LLMs Nativas (Offline)",
                        fontFamily = LexiFonts.Reading,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.chatBody,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Baixe modelos LiteRT-LM para rodar 100% no aparelho",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.labelMedium,
                        color = mutedColor
                    )
                }
            }
            IconButton(
                onClick = { showTokenConfig = !showTokenConfig },
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("toggle_hf_token_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.Key,
                    contentDescription = "Token Hugging Face (opcional)",
                    tint = if (hfTokenSaved.isNotBlank()) primaryColor else mutedColor
                )
            }
        }

        AnimatedVisibility(visible = showTokenConfig) {
            LexiSurfaceCard(
                theme = theme,
                modifier = Modifier.padding(top = 12.dp),
                containerColor = colors.background,
                translucent = true,
                showMeniscus = false,
                cornerRadius = 12.dp,
                contentPadding = 12.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Token Hugging Face (para Gemma 3 1B-IT)",
                        fontFamily = LexiFonts.Ui,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.chipLabel,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "O Qwen3-1.7B baixa direto sem conta. Para baixar o Gemma 3 1B-IT direto pelo app, aceite a licença gratuita no Hugging Face e cole seu Token de leitura (hf_...) ou use 'Importar .litertlm'.",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.labelSmall,
                        lineHeight = 15.sp,
                        color = mutedColor
                    )
                    OutlinedTextField(
                        value = hfTokenInput,
                        onValueChange = { hfTokenInput = it },
                        placeholder = { Text("hf_...", style = MaterialTheme.typography.labelMedium) },
                        visualTransformation = if (showTokenText) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { showTokenText = !showTokenText },
                                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = if (showTokenText) {
                                        Icons.Filled.VisibilityOff
                                    } else {
                                        Icons.Filled.Visibility
                                    },
                                    contentDescription = null,
                                    tint = mutedColor
                                )
                            }
                        },
                        colors = textFieldColors,
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hf_token_input")
                    )
                    LexiActionButton(
                        text = "Gerar Token no Hugging Face",
                        onClick = {
                            runCatching {
                                val intent = android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://huggingface.co/settings/tokens")
                                )
                                context.startActivity(intent)
                            }
                        },
                        theme = theme,
                        outlined = true,
                        contentColor = primaryColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_hf_tokens_page_btn")
                    )
                    LexiActionButton(
                        text = "Salvar Token",
                        onClick = {
                            nativeManager.updateHfToken(hfTokenInput)
                            showTokenConfig = false
                            Toast.makeText(context, "Token Hugging Face salvo!", Toast.LENGTH_SHORT).show()
                        },
                        theme = theme,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_hf_token_btn")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LexiSegmentedControl(
            items = listOf(
                "🛍️ Catálogo (${NativeLlmModelSpec.CATALOG.size})" to "native_catalog_tab",
                "📦 Instalados (${installedModels.size})" to "native_installed_tab"
            ),
            selectedIndex = selectedStoreTab,
            onSelect = { selectedStoreTab = it },
            theme = theme,
            scrollable = false,
            translucent = true
        )

        Spacer(modifier = Modifier.height(12.dp))

        val modelsToShow = if (selectedStoreTab == 0) {
            NativeLlmModelSpec.CATALOG
        } else {
            installedModels
        }

        if (modelsToShow.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudDownload,
                    contentDescription = null,
                    tint = mutedColor,
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = "Nenhum modelo nativo baixado ainda",
                    fontFamily = LexiFonts.Reading,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textPrimary
                )
                Text(
                    text = "Acesse a aba Catálogo para baixar Gemma 3 1B-IT ou Qwen3-1.7B e rodar offline.",
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    color = mutedColor
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                modelsToShow.forEach { spec ->
                    val state = installStates[spec.id] ?: NativeModelInstallState.NotInstalled
                    val isActive = activeModelId == spec.id
                    NativeModelStoreItemCard(
                        spec = spec,
                        installState = state,
                        isActive = isActive,
                        isTesting = isRunningInference && isActive,
                        colors = colors,
                        theme = theme,
                        onDownload = {
                            NativeDownloadTaskReporter.startDownload(taskCenter, nativeManager, spec)
                        },
                        onCancelDownload = { nativeManager.cancelDownload(spec.id) },
                        onImportLocal = {
                            pendingImportSpec = spec
                            filePickerLauncher.launch(arrayOf("*/*"))
                        },
                        onActivate = {
                            // Warm-up fica a cargo de BaseViewModel.requestNativeWarmUp(), que só
                            // pré-carrega com provedor NATIVE ativo e sem geração em curso.
                            nativeManager.setActiveModelId(spec.id)
                            Toast.makeText(
                                context,
                                "${spec.displayName} ativado como motor nativo!",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onTestModel = {
                            nativeManager.setActiveModelId(spec.id)
                            scope.launch {
                                testResultText = "Executando teste local em ${spec.displayName}..."
                                val start = System.currentTimeMillis()
                                var firstTokenElapsedMs: Long? = null
                                val partialBuffer = StringBuilder()
                                val res = nativeManager.streamNativeResponse(
                                    systemInstruction = "Você é o assistente de estudos do LexiCage.",
                                    prompt = "Explique em português brasileiro, em 1 frase curta, como a repetição espaçada ajuda na memorização de vocabulário.",
                                    maxTokens = 96,
                                    onDelta = { delta ->
                                        if (delta.isNotEmpty()) {
                                            if (firstTokenElapsedMs == null) {
                                                firstTokenElapsedMs = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                                            }
                                            partialBuffer.append(delta)
                                            val preview = partialBuffer.toString()
                                            scope.launch {
                                                testResultText = "⏳ [${spec.displayName} • gerando...]\n$preview"
                                            }
                                        }
                                    }
                                )
                                val elapsed = System.currentTimeMillis() - start
                                val ttftLabel = firstTokenElapsedMs?.let { " • TTFT ${it}ms" } ?: ""
                                testResultText = res.fold(
                                    onSuccess = { (output, backend) ->
                                        "✅ [$backend • ${elapsed}ms$ttftLabel]\n$output"
                                    },
                                    onFailure = { err ->
                                        "❌ Erro ao rodar ${spec.displayName}: ${err.localizedMessage ?: "Falha na inferência"}"
                                    }
                                )
                            }
                        },
                        onUninstall = {
                            nativeManager.uninstallModel(spec)
                            Toast.makeText(
                                context,
                                "${spec.displayName} removido do aparelho.",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onOpenTokenBox = { showTokenConfig = true }
                    )
                }
            }
        }

        if (testResultText != null) {
            Spacer(modifier = Modifier.height(12.dp))
            LexiSurfaceCard(
                theme = theme,
                modifier = Modifier.testTag("native_test_result_box"),
                containerColor = colors.background,
                translucent = true,
                showMeniscus = false,
                cornerRadius = 10.dp,
                contentPadding = 12.dp
            ) {
                Text(
                    text = testResultText.orEmpty(),
                    fontFamily = LexiFonts.Mono,
                    style = MaterialTheme.typography.labelMedium,
                    lineHeight = 16.sp,
                    color = colors.textPrimary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NativeModelStoreItemCard(
    spec: NativeLlmModelSpec,
    installState: NativeModelInstallState,
    isActive: Boolean,
    isTesting: Boolean,
    colors: ThemeColors,
    theme: ThemeConfig,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onImportLocal: () -> Unit,
    onActivate: () -> Unit,
    onTestModel: () -> Unit,
    onUninstall: () -> Unit,
    onOpenTokenBox: () -> Unit
) {
    val primaryColor = colors.accent
    val mutedColor = colors.textSecondary

    LexiSurfaceCard(
        theme = theme,
        modifier = Modifier.testTag("native_model_card_${spec.id}"),
        highlighted = isActive,
        highlightColor = primaryColor,
        containerColor = if (isActive) primaryColor.copy(alpha = 0.12f) else colors.background,
        translucent = true,
        showMeniscus = isActive,
        cornerRadius = 14.dp,
        contentPadding = 14.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = spec.displayName,
                    fontFamily = LexiFonts.Reading,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.chatBody,
                    color = colors.textPrimary
                )
                Text(
                    text = spec.shortBadge,
                    fontFamily = LexiFonts.Mono,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryColor
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            LexiPillBadge(
                text = when {
                    isActive -> "✓ Em Uso"
                    installState is NativeModelInstallState.Installed -> "Instalado"
                    else -> spec.categoryTag
                },
                containerColor = when {
                    isActive -> colors.success.copy(alpha = 0.15f)
                    installState is NativeModelInstallState.Installed -> primaryColor.copy(alpha = 0.14f)
                    else -> colors.surface
                },
                contentColor = if (isActive) colors.success else primaryColor,
                borderColor = (if (isActive) colors.success else primaryColor).copy(alpha = 0.3f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ModelMetaChip(text = "💾 ${spec.sizeLabel}", colors = colors)
            ModelMetaChip(text = "🧠 ${spec.ramRequirementLabel}", colors = colors)
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "${spec.speedLabel} • ${spec.multilingualFocus}",
            fontFamily = LexiFonts.Ui,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = spec.description,
            fontFamily = LexiFonts.Ui,
            style = MaterialTheme.typography.labelMedium,
            lineHeight = 16.sp,
            color = mutedColor
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (spec.isGated && installState !is NativeModelInstallState.Installed) {
            val itemContext = LocalContext.current
            val licenseTargetUrl = spec.licenseUrl.ifBlank { "https://huggingface.co/${spec.hfRepoId}" }
            LexiSurfaceCard(
                theme = theme,
                containerColor = colors.accentSoft,
                highlighted = false,
                translucent = true,
                showMeniscus = false,
                cornerRadius = 10.dp,
                contentPadding = 10.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Licença Hugging Face necessária (${spec.hfRepoId}): aceite os termos na página do modelo e informe seu token gratuito antes de baixar.",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.labelSmall,
                        lineHeight = 15.sp,
                        color = colors.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LexiActionButton(
                            text = "1. Aceitar Licença",
                            onClick = {
                                runCatching {
                                    val intent = android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse(licenseTargetUrl)
                                    )
                                    itemContext.startActivity(intent)
                                }
                            },
                            theme = theme,
                            outlined = true,
                            contentColor = primaryColor,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("accept_hf_license_btn_${spec.id}")
                        )
                        LexiActionButton(
                            text = "2. Token HF",
                            onClick = onOpenTokenBox,
                            theme = theme,
                            outlined = true,
                            contentColor = primaryColor,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_hf_token_btn_${spec.id}")
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        when (installState) {
            is NativeModelInstallState.Downloading -> {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(
                        progress = { installState.progress },
                        color = primaryColor,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${installState.statusLabel} (${(installState.progress * 100).toInt()}%)",
                            fontFamily = LexiFonts.Mono,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        LexiActionButton(
                            text = "Cancelar",
                            icon = Icons.Filled.Close,
                            onClick = onCancelDownload,
                            theme = theme,
                            outlined = true,
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            is NativeModelInstallState.Error -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LexiSurfaceCard(
                        theme = theme,
                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        highlighted = true,
                        highlightColor = MaterialTheme.colorScheme.error,
                        translucent = true,
                        showMeniscus = false,
                        cornerRadius = 8.dp,
                        contentPadding = 10.dp
                    ) {
                        Text(
                            text = installState.message,
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelSmall,
                            lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                        if (installState.requiresAuthToken) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LexiActionButton(
                                text = "Inserir Token Hugging Face",
                                onClick = onOpenTokenBox,
                                theme = theme,
                                outlined = true,
                                contentColor = primaryColor,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (
                            installState.message.contains(".gguf", ignoreCase = true) ||
                            installState.message.contains("incompatível", ignoreCase = true)
                        ) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LexiActionButton(
                                text = "Remover arquivo incompatível",
                                icon = Icons.Filled.DeleteOutline,
                                onClick = onUninstall,
                                theme = theme,
                                outlined = true,
                                contentColor = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("uninstall_incompatible_btn_${spec.id}")
                            )
                        }
                    }
                    DownloadAndImportButtonsRow(
                        specId = spec.id,
                        theme = theme,
                        onDownload = onDownload,
                        onImportLocal = onImportLocal
                    )
                }
            }

            is NativeModelInstallState.Installed -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Arquivo salvo no aparelho (${NativeLlmManager.formatBytes(installState.fileSizeBytes)})",
                        fontFamily = LexiFonts.Mono,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.success
                    )

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isNarrow = maxWidth < 330.dp
                        if (isNarrow) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!isActive) {
                                    LexiActionButton(
                                        text = "Ativar Modelo",
                                        icon = Icons.Filled.CheckCircle,
                                        onClick = onActivate,
                                        theme = theme,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("activate_model_btn_${spec.id}")
                                    )
                                }
                                LexiActionButton(
                                    text = if (isTesting) "Testando..." else "Testar Offline",
                                    icon = Icons.Filled.PlayArrow,
                                    isLoading = isTesting,
                                    enabled = !isTesting,
                                    onClick = onTestModel,
                                    theme = theme,
                                    outlined = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("test_model_btn_${spec.id}")
                                )
                                LexiActionButton(
                                    text = "Desinstalar",
                                    icon = Icons.Filled.DeleteOutline,
                                    onClick = onUninstall,
                                    theme = theme,
                                    outlined = true,
                                    contentColor = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("uninstall_model_btn_${spec.id}")
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!isActive) {
                                    LexiActionButton(
                                        text = "Ativar",
                                        icon = Icons.Filled.CheckCircle,
                                        onClick = onActivate,
                                        theme = theme,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("activate_model_btn_${spec.id}")
                                    )
                                }
                                LexiActionButton(
                                    text = if (isTesting) "Testando..." else "Testar",
                                    icon = Icons.Filled.PlayArrow,
                                    isLoading = isTesting,
                                    enabled = !isTesting,
                                    onClick = onTestModel,
                                    theme = theme,
                                    outlined = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("test_model_btn_${spec.id}")
                                )
                                LexiActionButton(
                                    text = "Desinstalar",
                                    icon = Icons.Filled.DeleteOutline,
                                    onClick = onUninstall,
                                    theme = theme,
                                    outlined = true,
                                    contentColor = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("uninstall_model_btn_${spec.id}")
                                )
                            }
                        }
                    }
                }
            }

            NativeModelInstallState.NotInstalled -> {
                DownloadAndImportButtonsRow(
                    specId = spec.id,
                    theme = theme,
                    onDownload = onDownload,
                    onImportLocal = onImportLocal
                )
            }
        }
    }
}

@Composable
private fun DownloadAndImportButtonsRow(
    specId: String,
    theme: ThemeConfig,
    onDownload: () -> Unit,
    onImportLocal: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val isNarrow = maxWidth < 330.dp
        if (isNarrow) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LexiActionButton(
                    text = "Baixar & Instalar",
                    icon = Icons.Filled.Download,
                    onClick = onDownload,
                    theme = theme,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("download_model_btn_$specId")
                )
                LexiActionButton(
                    text = "Importar .litertlm / .gguf",
                    icon = Icons.Filled.FolderOpen,
                    onClick = onImportLocal,
                    theme = theme,
                    outlined = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_model_btn_$specId")
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LexiActionButton(
                    text = "Baixar",
                    icon = Icons.Filled.Download,
                    onClick = onDownload,
                    theme = theme,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("download_model_btn_$specId")
                )
                LexiActionButton(
                    text = "Importar",
                    icon = Icons.Filled.FolderOpen,
                    onClick = onImportLocal,
                    theme = theme,
                    outlined = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("import_model_btn_$specId")
                )
            }
        }
    }
}

@Composable
private fun ModelMetaChip(
    text: String,
    colors: ThemeColors
) {
    LexiPillBadge(
        text = text,
        containerColor = colors.surface.copy(alpha = 0.72f),
        contentColor = colors.textPrimary,
        borderColor = colors.border.copy(alpha = 0.4f),
        mono = true
    )
}
