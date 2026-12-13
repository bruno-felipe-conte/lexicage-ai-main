package com.example.ui.components

import com.example.ui.theme.onColorFor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.analytics.lexiClarityMask
import com.example.data.sync.ExternalPromptOptions
import com.example.data.sync.ExternalSyncCommitResult
import com.example.data.sync.ExternalSyncDryRunPreview
import com.example.data.tasks.BackgroundTaskCenter
import com.example.model.ThemeConfig
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bounceClick
import com.example.ui.theme.bouncingClickable
import kotlinx.coroutines.delay
import androidx.compose.material3.MaterialTheme

/** Ids estáveis das tarefas da sincronização com LLM externa no sheet "Tarefas" (P15). */
const val EXTERNAL_SYNC_ANALYZE_TASK_ID = "external-llm-sync:analyze"
const val EXTERNAL_SYNC_COMMIT_TASK_ID = "external-llm-sync:commit"
private const val EXTERNAL_SYNC_TASK_TITLE = "Sincronizar LLM externa"

/**
 * Modal Liquid Glass da Ponte de Estudo em LLM Externa (E52 / RF-133..136).
 *
 * - Aba 0 ("Copiar Prompt"): configura contexto seguro e copia instrução pronta com `/exportar`.
 * - Aba 1 ("Importar JSON"): cola ou carrega `.json`, valida `lexicage_sync_v1`, exibe pré-visualização
 *   revisável (dry-run com checkboxes por item) e oficializa no Room sob confirmação explícita.
 */
@Composable
fun ExternalLlmSyncDialog(
    theme: ThemeConfig,
    activeLanguageLabel: String,
    onBuildPrompt: (ExternalPromptOptions) -> String,
    onAnalyzeJson: (String, (Result<ExternalSyncDryRunPreview>) -> Unit) -> Unit,
    onCommitSync: (
        preview: ExternalSyncDryRunPreview,
        selectedWordIndices: Set<Int>,
        selectedErrorIndices: Set<Int>,
        saveConversation: Boolean,
        allowDuplicateOverride: Boolean,
        onResult: (Result<ExternalSyncCommitResult>) -> Unit
    ) -> Unit,
    onDismiss: () -> Unit,
    initialTabIndex: Int = 0,
    externalJsonFromPicker: String? = null,
    onConsumeExternalJsonFromPicker: () -> Unit = {},
    onPickJsonFile: (() -> Unit)? = null,
    // P15: análise e oficialização reportam progresso/conclusão/falha ao sheet "Tarefas".
    // Mesma instância de BaseViewModel.backgroundTaskCenter; null desliga o relatório.
    taskCenter: BackgroundTaskCenter? = BackgroundTaskCenter.global
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val uiFont = LexiFonts.Ui
    val serifFont = LexiFonts.Reading
    val monoFont = LexiFonts.Mono
    val clipboardManager = LocalClipboardManager.current
    val onAccentTextColor = onColorFor(colors.accent)

    var selectedTab by rememberSaveable { mutableIntStateOf(initialTabIndex.coerceIn(0, 1)) }

    // Aba 0: Opções do Prompt
    var includeDailySlots by rememberSaveable { mutableStateOf(true) }
    var includeDifficultWords by rememberSaveable { mutableStateOf(true) }
    var includeGrammarErrors by rememberSaveable { mutableStateOf(true) }
    var topicHint by rememberSaveable { mutableStateOf("") }
    var copiedFeedback by remember { mutableStateOf(false) }

    val promptOptions = remember(includeDailySlots, includeDifficultWords, includeGrammarErrors, topicHint) {
        ExternalPromptOptions(
            includeDailySlots = includeDailySlots,
            includeDifficultWords = includeDifficultWords,
            includeGrammarErrors = includeGrammarErrors,
            topicHint = topicHint
        )
    }
    val generatedPrompt = remember(promptOptions, activeLanguageLabel) {
        onBuildPrompt(promptOptions)
    }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(2500L)
            copiedFeedback = false
        }
    }

    // Aba 1: Importação JSON & Dry-Run
    var rawJsonInput by rememberSaveable { mutableStateOf("") }
    var isAnalyzing by remember { mutableStateOf(false) }
    var isCommitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var dryRunPreview by remember { mutableStateOf<ExternalSyncDryRunPreview?>(null) }
    var selectedWordIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var selectedErrorIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var saveConversation by rememberSaveable { mutableStateOf(true) }
    var allowDuplicateOverride by remember { mutableStateOf(false) }
    var commitResult by remember { mutableStateOf<ExternalSyncCommitResult?>(null) }

    // P15: execução de análise atual; resultados de execuções canceladas no sheet "Tarefas"
    // (ou substituídas por uma nova análise) são descartados.
    var analyzeGeneration by remember { mutableIntStateOf(0) }

    fun runAnalyze(json: String) {
        val generation = analyzeGeneration + 1
        analyzeGeneration = generation
        isAnalyzing = true
        errorMessage = null
        commitResult = null
        allowDuplicateOverride = false
        taskCenter?.start(
            title = com.example.data.I18n.tOr("task_external_sync_title", EXTERNAL_SYNC_TASK_TITLE),
            id = EXTERNAL_SYNC_ANALYZE_TASK_ID,
            detail = com.example.data.I18n.tOr("task_external_sync_analyzing", "Analisando JSON da LLM externa…"),
            onCancel = {
                if (analyzeGeneration == generation) {
                    analyzeGeneration = generation + 1
                    isAnalyzing = false
                }
            },
            onRetry = { runAnalyze(json) }
        )
        val onAnalyzeResult: (Result<ExternalSyncDryRunPreview>) -> Unit = analyzeResult@{ result ->
            if (analyzeGeneration != generation) return@analyzeResult
            isAnalyzing = false
            result.onSuccess { preview ->
                dryRunPreview = preview
                selectedWordIndices = preview.wordPreviews.map { it.index }.toSet()
                selectedErrorIndices = preview.payload.grammarErrors.indices.toSet()
                saveConversation = preview.payload.summary.isNotBlank() ||
                    preview.payload.grammarErrors.isNotEmpty() ||
                    preview.wordPreviews.isNotEmpty()
                taskCenter?.finish(
                    EXTERNAL_SYNC_ANALYZE_TASK_ID,
                    detail = com.example.data.I18n.formatOr(
                        "task_external_sync_preview_ready",
                        "Pré-visualização pronta: ${preview.wordPreviews.size} palavra(s), " +
                            "${preview.payload.grammarErrors.size} erro(s)",
                        preview.wordPreviews.size,
                        preview.payload.grammarErrors.size
                    )
                )
            }.onFailure { err ->
                dryRunPreview = null
                errorMessage = err.message ?: "JSON inválido."
                taskCenter?.fail(EXTERNAL_SYNC_ANALYZE_TASK_ID, errorMessage)
            }
        }
        // Falha síncrona do callback também fecha a tarefa (nenhuma saída deixa "em execução").
        try {
            onAnalyzeJson(json, onAnalyzeResult)
        } catch (e: Exception) {
            onAnalyzeResult(Result.failure(e))
        }
    }

    fun runCommit(
        preview: ExternalSyncDryRunPreview,
        wordIndices: Set<Int>,
        errorIndices: Set<Int>,
        saveSession: Boolean,
        allowDuplicate: Boolean
    ) {
        isCommitting = true
        errorMessage = null
        taskCenter?.start(
            title = com.example.data.I18n.tOr("task_external_sync_title", EXTERNAL_SYNC_TASK_TITLE),
            id = EXTERNAL_SYNC_COMMIT_TASK_ID,
            detail = com.example.data.I18n.formatOr(
                "task_external_sync_committing",
                "Oficializando ${wordIndices.size} palavra(s) e ${errorIndices.size} erro(s)…",
                wordIndices.size,
                errorIndices.size
            ),
            // A oficialização é uma transação curta no Room: sem cancelamento, só "tentar de novo".
            onCancel = null,
            onRetry = { runCommit(preview, wordIndices, errorIndices, saveSession, allowDuplicate) }
        )
        // O progresso real (itens gravados) é reportado pelo BaseViewModel.commitExternalLlmSync
        // sob o mesmo id; aqui a tarefa é aberta e fechada em toda saída.
        var commitSettled = false
        val onCommitResult: (Result<ExternalSyncCommitResult>) -> Unit = onCommit@{ res ->
            if (commitSettled) return@onCommit
            commitSettled = true
            isCommitting = false
            res.onSuccess { outcome ->
                commitResult = outcome
                if (!outcome.skippedAsDuplicate) {
                    dryRunPreview = null
                }
                taskCenter?.finish(
                    EXTERNAL_SYNC_COMMIT_TASK_ID,
                    detail = if (outcome.skippedAsDuplicate) {
                        com.example.data.I18n.tOr(
                            "task_external_sync_duplicate",
                            "Sessão já importada anteriormente (nada alterado)"
                        )
                    } else {
                        com.example.data.I18n.formatOr(
                            "task_external_sync_done",
                            "${outcome.newWordsInserted} nova(s), ${outcome.existingWordsUpdated} atualizada(s)",
                            outcome.newWordsInserted,
                            outcome.existingWordsUpdated
                        )
                    }
                )
            }.onFailure { err ->
                errorMessage = err.message ?: "Falha ao oficializar."
                taskCenter?.fail(EXTERNAL_SYNC_COMMIT_TASK_ID, errorMessage)
            }
        }
        try {
            onCommitSync(
                preview,
                wordIndices,
                errorIndices,
                saveSession,
                allowDuplicate,
                onCommitResult
            )
        } catch (e: Exception) {
            onCommitResult(Result.failure(e))
        }
    }

    LaunchedEffect(externalJsonFromPicker) {
        val incoming = externalJsonFromPicker
        if (!incoming.isNullOrBlank()) {
            rawJsonInput = incoming
            selectedTab = 1
            errorMessage = null
            dryRunPreview = null
            commitResult = null
            onConsumeExternalJsonFromPicker()
        }
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.border,
        focusedContainerColor = colors.surface.copy(alpha = if (theme.isDark) 0.55f else 0.65f),
        unfocusedContainerColor = colors.surface.copy(alpha = if (theme.isDark) 0.45f else 0.50f),
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.textSecondary,
        focusedPlaceholderColor = colors.textSecondary,
        unfocusedPlaceholderColor = colors.textSecondary,
        cursorColor = colors.accent
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background.copy(alpha = if (theme.isDark) 0.58f else 0.42f))
                .pointerInput(onDismiss) {
                    detectTapGestures { onDismiss() }
                }
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            LexiGlassModalContainer(
                theme = theme,
                cornerRadius = tokens.radiusModal,
                contentPadding = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .testTag("external_llm_sync_dialog")
                    .pointerInput(Unit) {
                        detectTapGestures { /* Consome toques internos */ }
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Cabeçalho
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = colors.accentSoft,
                                shape = RoundedCornerShape(tokens.radiusSmall),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "LLM Externa (Prompt / JSON)",
                                    fontFamily = serifFont,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Idioma ativo: $activeLanguageLabel · Contrato v1",
                                    fontFamily = uiFont,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                                .bounceClick()
                                .testTag("external_sync_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Fechar",
                                tint = colors.textSecondary
                            )
                        }
                    }

                    // Seletor de Abas
                    LexiSegmentedControl(
                        items = listOf(
                            "Copiar Prompt" to "external_sync_tab_prompt",
                            "Importar JSON" to "external_sync_tab_import"
                        ),
                        selectedIndex = selectedTab,
                        onSelect = { selectedTab = it },
                        theme = theme
                    )

                    if (selectedTab == 0) {
                        // ABA 1: COPIAR PROMPT
                        Text(
                            text = "Escolha o contexto que a LLM externa deve receber para continuar seu estudo:",
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )

                        SyncCheckboxRow(
                            label = "Incluir meta diária (até 10 palavras)",
                            checked = includeDailySlots,
                            onCheckedChange = { includeDailySlots = it },
                            theme = theme,
                            testTag = "external_prompt_opt_daily"
                        )
                        SyncCheckboxRow(
                            label = "Incluir palavras difíceis ou vencidas",
                            checked = includeDifficultWords,
                            onCheckedChange = { includeDifficultWords = it },
                            theme = theme,
                            testTag = "external_prompt_opt_difficult"
                        )
                        SyncCheckboxRow(
                            label = "Incluir top 5 erros gramaticais recorrentes",
                            checked = includeGrammarErrors,
                            onCheckedChange = { includeGrammarErrors = it },
                            theme = theme,
                            testTag = "external_prompt_opt_errors"
                        )

                        OutlinedTextField(
                            value = topicHint,
                            onValueChange = { topicHint = it },
                            label = { Text("Tema da conversa externa (opcional)", style = MaterialTheme.typography.labelMedium) },
                            placeholder = { Text("Ex: café em Roma, entrevista de trabalho", style = MaterialTheme.typography.labelMedium) },
                            singleLine = true,
                            shape = RoundedCornerShape(tokens.radiusMedium),
                            colors = textFieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .lexiClarityMask()
                                .testTag("external_prompt_topic_field")
                        )

                        Surface(
                            color = colors.surface,
                            shape = RoundedCornerShape(tokens.radiusSmall),
                            border = BorderStroke(0.75.dp, colors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Privacidade: nenhuma chave de API ou histórico completo é incluído no prompt. Ao encerrar fora do app, peça `/exportar`.",
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }

                        Surface(
                            color = colors.surface.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(tokens.radiusMedium),
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 110.dp, max = 180.dp)
                                .testTag("external_prompt_preview_box")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = generatedPrompt,
                                    fontFamily = monoFont,
                                    style = MaterialTheme.typography.labelSmall,
                                    lineHeight = 16.sp,
                                    color = colors.textPrimary
                                )
                            }
                        }

                        LexiActionButton(
                            text = if (copiedFeedback) "Prompt copiado!" else "Copiar Prompt",
                            icon = if (copiedFeedback) Icons.Default.Check else Icons.Default.ContentCopy,
                            containerColor = if (copiedFeedback) colors.success else colors.accent,
                            contentColor = onAccentTextColor,
                            onClick = {
                                clipboardManager.setText(AnnotatedString(generatedPrompt))
                                copiedFeedback = true
                            },
                            theme = theme,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = tokens.touchTargetMin)
                                .testTag("external_prompt_copy_btn")
                        )
                    } else {
                        // ABA 2: IMPORTAR JSON
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LexiActionButton(
                                text = "Colar",
                                icon = Icons.Default.ContentPaste,
                                outlined = true,
                                contentColor = colors.accent,
                                onClick = {
                                    clipboardManager.getText()?.text?.let { pasted ->
                                        rawJsonInput = pasted
                                        errorMessage = null
                                        dryRunPreview = null
                                        commitResult = null
                                    }
                                },
                                theme = theme,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("external_sync_paste_btn")
                            )
                            if (onPickJsonFile != null) {
                                LexiActionButton(
                                    text = "Arquivo .json",
                                    icon = Icons.Default.UploadFile,
                                    outlined = true,
                                    contentColor = colors.accent,
                                    onClick = onPickJsonFile,
                                    theme = theme,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = tokens.touchTargetMin)
                                        .testTag("external_sync_pick_file_btn")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = rawJsonInput,
                            onValueChange = {
                                rawJsonInput = it
                                errorMessage = null
                                dryRunPreview = null
                                commitResult = null
                            },
                            label = { Text("JSON `lexicage_sync_v1` da LLM externa", style = MaterialTheme.typography.labelMedium) },
                            placeholder = {
                                Text(
                                    "Cole aqui o bloco JSON gerado ao digitar /exportar...",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            shape = RoundedCornerShape(tokens.radiusMedium),
                            colors = textFieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 190.dp)
                                .lexiClarityMask()
                                .testTag("external_sync_json_input")
                        )

                        LexiActionButton(
                            text = if (isAnalyzing) "Analisando..." else "Analisar JSON",
                            icon = Icons.Default.AutoAwesome,
                            isLoading = isAnalyzing,
                            enabled = rawJsonInput.isNotBlank() && !isAnalyzing && !isCommitting,
                            onClick = { runAnalyze(rawJsonInput) },
                            theme = theme,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = tokens.touchTargetMin)
                                .testTag("external_sync_analyze_btn")
                        )

                        errorMessage?.let { errText ->
                            Surface(
                                color = colors.warningSoft,
                                shape = RoundedCornerShape(tokens.radiusSmall),
                                border = BorderStroke(1.dp, colors.warning),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("external_sync_error_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = colors.warning,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = errText,
                                        fontFamily = uiFont,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }

                        dryRunPreview?.let { preview ->
                            if (preview.isDuplicateSession) {
                                Surface(
                                    color = colors.warningSoft,
                                    shape = RoundedCornerShape(tokens.radiusSmall),
                                    border = BorderStroke(1.dp, colors.warning),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("external_sync_duplicate_banner")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Sessão já importada anteriormente (idempotência).",
                                            fontFamily = uiFont,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.textPrimary
                                        )
                                        SyncCheckboxRow(
                                            label = "Importar mesmo assim",
                                            checked = allowDuplicateOverride,
                                            onCheckedChange = { allowDuplicateOverride = it },
                                            theme = theme,
                                            testTag = "external_sync_allow_duplicate_cb"
                                        )
                                    }
                                }
                            }

                            val newCount = preview.wordPreviews.count { !it.existsInDb && it.index in selectedWordIndices }
                            val updateCount = preview.wordPreviews.count { it.existsInDb && it.index in selectedWordIndices }
                            val errCount = selectedErrorIndices.size

                            LexiSurfaceCard(
                                theme = theme,
                                translucent = false,
                                cornerRadius = tokens.radiusMedium,
                                contentPadding = 12.dp,
                                modifier = Modifier.testTag("external_sync_preview_card")
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Pré-visualização: ${preview.payload.title}",
                                        fontFamily = serifFont,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = "$newCount nova(s) · $updateCount atualização(ões) · $errCount erro(s) · idioma ${preview.payload.language.uppercase()}",
                                        fontFamily = monoFont,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.accent
                                    )
                                    if (preview.payload.summary.isNotBlank()) {
                                        Text(
                                            text = preview.payload.summary,
                                            fontFamily = uiFont,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.textSecondary,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    SyncCheckboxRow(
                                        label = "Salvar resumo na aba Conversa",
                                        checked = saveConversation,
                                        onCheckedChange = { saveConversation = it },
                                        theme = theme,
                                        testTag = "external_sync_save_session_cb"
                                    )

                                    if (preview.wordPreviews.isNotEmpty()) {
                                        Text(
                                            text = "Palavras detectadas:",
                                            fontFamily = uiFont,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.textPrimary
                                        )
                                        preview.wordPreviews.forEach { wp ->
                                            val checked = wp.index in selectedWordIndices
                                            val badge = when {
                                                wp.isMasteredProtected -> "Dominada protegida"
                                                wp.existsInDb -> "Atualizar"
                                                else -> "Nova"
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = tokens.touchTargetMin)
                                                    .clip(RoundedCornerShape(tokens.radiusSmall))
                                                    .bouncingClickable {
                                                        selectedWordIndices = if (checked) {
                                                            selectedWordIndices - wp.index
                                                        } else {
                                                            selectedWordIndices + wp.index
                                                        }
                                                    }
                                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                                                    .testTag("external_sync_word_cb_${wp.index}"),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Checkbox(
                                                    checked = checked,
                                                    onCheckedChange = null,
                                                    colors = CheckboxDefaults.colors(checkedColor = colors.accent)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = buildString {
                                                            append(wp.input.lemma)
                                                            if (wp.input.translation.isNotBlank()) {
                                                                append(" — ${wp.input.translation}")
                                                            }
                                                        },
                                                        fontFamily = uiFont,
                                                        fontWeight = FontWeight.Medium,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = colors.textPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (wp.input.example.isNotBlank()) {
                                                        Text(
                                                            text = wp.input.example,
                                                            fontFamily = uiFont,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = colors.textSecondary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                LexiPillBadge(
                                                    text = badge,
                                                    containerColor = if (wp.existsInDb) colors.surface else colors.accentSoft,
                                                    contentColor = if (wp.isMasteredProtected) colors.success else colors.accent,
                                                    borderColor = colors.border
                                                )
                                            }
                                        }
                                    }

                                    if (preview.payload.grammarErrors.isNotEmpty()) {
                                        Text(
                                            text = "Erros gramaticais:",
                                            fontFamily = uiFont,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.textPrimary
                                        )
                                        preview.payload.grammarErrors.forEachIndexed { idx, errItem ->
                                            val checked = idx in selectedErrorIndices
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = tokens.touchTargetMin)
                                                    .clip(RoundedCornerShape(tokens.radiusSmall))
                                                    .bouncingClickable {
                                                        selectedErrorIndices = if (checked) {
                                                            selectedErrorIndices - idx
                                                        } else {
                                                            selectedErrorIndices + idx
                                                        }
                                                    }
                                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                                                    .testTag("external_sync_error_cb_$idx"),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Checkbox(
                                                    checked = checked,
                                                    onCheckedChange = null,
                                                    colors = CheckboxDefaults.colors(checkedColor = colors.accent)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "${errItem.rule}: ${errItem.snippet} → ${errItem.correction}",
                                                        fontFamily = uiFont,
                                                        fontWeight = FontWeight.Medium,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = colors.textPrimary,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (errItem.explanation.isNotBlank()) {
                                                        Text(
                                                            text = errItem.explanation,
                                                            fontFamily = uiFont,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = colors.textSecondary,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    val canCommit = !isCommitting &&
                                        (!preview.isDuplicateSession || allowDuplicateOverride) &&
                                        (selectedWordIndices.isNotEmpty() || selectedErrorIndices.isNotEmpty() ||
                                            (saveConversation && preview.payload.summary.isNotBlank()))

                                    LexiActionButton(
                                        text = if (isCommitting) "Oficializando..." else "Oficializar no App",
                                        icon = Icons.Default.CheckCircle,
                                        isLoading = isCommitting,
                                        enabled = canCommit,
                                        onClick = {
                                            runCommit(
                                                preview,
                                                selectedWordIndices,
                                                selectedErrorIndices,
                                                saveConversation,
                                                allowDuplicateOverride
                                            )
                                        },
                                        theme = theme,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = tokens.touchTargetMin)
                                            .testTag("external_sync_commit_btn")
                                    )
                                }
                            }
                        }

                        commitResult?.let { outcome ->
                            if (!outcome.skippedAsDuplicate) {
                                Surface(
                                    color = colors.successSoft,
                                    shape = RoundedCornerShape(tokens.radiusMedium),
                                    border = BorderStroke(1.dp, colors.success),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("external_sync_success_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = colors.success,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "Oficializado! ${outcome.newWordsInserted} nova(s), ${outcome.existingWordsUpdated} atualizada(s), ${outcome.fsrsReviewsApplied} FSRS, ${outcome.grammarErrorsRecorded} erro(s).",
                                            fontFamily = uiFont,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    theme: ThemeConfig,
    testTag: String
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = tokens.touchTargetMin)
            .clip(RoundedCornerShape(tokens.radiusSmall))
            .bouncingClickable { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(checkedColor = colors.accent)
        )
        Text(
            text = label,
            fontFamily = LexiFonts.Ui,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}
