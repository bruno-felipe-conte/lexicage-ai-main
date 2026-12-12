package com.example.ui.ajustes

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppLanguage
import com.example.data.TetrisBackgroundStyle
import com.example.data.TetrisBoardSize
import com.example.data.WritingPracticeMode
import com.example.data.analytics.ClarityAnalyticsManager
import com.example.data.backup.LocalBackupManager
import com.example.data.cache.LemmaCacheManager
import com.example.data.diagnostics.AppErrorReporter
import com.example.model.ThemeConfig
import com.example.ui.AdvancedSettingsSection
import com.example.ui.components.DiagnosticsCenterSection
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import kotlinx.coroutines.launch
import com.example.ui.theme.chipLabel
import com.example.ui.theme.chatBody

/**
 * Opção selecionável reutilizável com alvo >= 48dp e tokens Liquid Glass.
 */
@Composable
fun SettingsSelectableOptionPill(
    label: String,
    selected: Boolean,
    theme: ThemeConfig,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    Box(
        modifier = modifier
            .heightIn(min = tokens.touchTargetMin)
            .bouncingClickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = if (selected) colors.accentSoft else colors.background,
            shape = RoundedCornerShape(tokens.radiusSmall),
            border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = tokens.visualSecondaryControlHeight)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = label,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) colors.accent else colors.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) colors.accent else colors.textSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

/**
 * Seletor exclusivo de modo de prática escrita (E49 / RF-121).
 */
@Composable
fun WritingPracticeModeCard(
    currentTheme: ThemeConfig,
    currentLanguage: AppLanguage,
    writingPracticeMode: WritingPracticeMode,
    onSetWritingPracticeMode: (WritingPracticeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = currentTheme.colors
    val tokens = LocalLexiTokens.current

    LexiSurfaceCard(
        theme = currentTheme,
        modifier = modifier
            .fillMaxWidth()
            .testTag("writing_practice_mode_card"),
        translucent = true,
        cornerRadius = tokens.radiusMedium,
        contentPadding = 16.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Modo exclusivo da aba Escrita",
                fontFamily = LexiFonts.Reading,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.chatBody,
                color = colors.textPrimary
            )
            Text(
                text = "Define qual modo fica disponível na aba Escrita sem distrações: Escrita Digitada (padrão) ou Escrita à Mão.",
                fontFamily = LexiFonts.Ui,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsSelectableOptionPill(
                    label = "Escrita Digitada",
                    selected = writingPracticeMode == WritingPracticeMode.TYPED,
                    theme = currentTheme,
                    testTag = "writing_mode_typed_btn",
                    onClick = { onSetWritingPracticeMode(WritingPracticeMode.TYPED) },
                    modifier = Modifier.weight(1f)
                )
                SettingsSelectableOptionPill(
                    label = "Escrita à Mão",
                    selected = writingPracticeMode == WritingPracticeMode.HANDWRITING,
                    theme = currentTheme,
                    testTag = "writing_mode_handwriting_btn",
                    onClick = { onSetWritingPracticeMode(WritingPracticeMode.HANDWRITING) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Slot previsto para E51: preferências do Tetris de Vocabulário em Aparência.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TetrisAppearanceSlotCard(
    currentTheme: ThemeConfig,
    tetrisBoardSize: TetrisBoardSize,
    onSetTetrisBoardSize: (TetrisBoardSize) -> Unit,
    tetrisBackgroundStyle: TetrisBackgroundStyle,
    onSetTetrisBackgroundStyle: (TetrisBackgroundStyle) -> Unit,
    tetrisFadeEnabled: Boolean,
    onSetTetrisFadeEnabled: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    tetrisLiquidGravityEnabled: Boolean = true,
    onSetTetrisLiquidGravityEnabled: (Boolean) -> Unit = {}
) {
    val colors = currentTheme.colors
    val tokens = LocalLexiTokens.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("tetris_appearance_slot_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Tetris",
            fontFamily = LexiFonts.Ui,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelLarge,
            color = colors.textSecondary
        )
        HorizontalDivider(color = colors.border.copy(alpha = 0.45f), thickness = 0.5.dp)

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Tamanho",
                fontFamily = LexiFonts.Ui,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.chipLabel,
                color = colors.textPrimary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsSelectableOptionPill(
                    label = "Compacto",
                    subtitle = "8×6 · 12 palavras",
                    selected = tetrisBoardSize == TetrisBoardSize.COMPACT_8X6,
                    theme = currentTheme,
                    testTag = "tetris_size_compact_btn",
                    onClick = { onSetTetrisBoardSize(TetrisBoardSize.COMPACT_8X6) },
                    modifier = Modifier.weight(1f)
                )
                SettingsSelectableOptionPill(
                    label = "Padrão",
                    subtitle = "8×8 · 16 palavras",
                    selected = tetrisBoardSize == TetrisBoardSize.STANDARD_8X8,
                    theme = currentTheme,
                    testTag = "tetris_size_standard_btn",
                    onClick = { onSetTetrisBoardSize(TetrisBoardSize.STANDARD_8X8) },
                    modifier = Modifier.weight(1f)
                )
                SettingsSelectableOptionPill(
                    label = "Amplo",
                    subtitle = "8×12 · 24 palavras",
                    selected = tetrisBoardSize == TetrisBoardSize.WIDE_8X12,
                    theme = currentTheme,
                    testTag = "tetris_size_wide_btn",
                    onClick = { onSetTetrisBoardSize(TetrisBoardSize.WIDE_8X12) },
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "Fundo",
                fontFamily = LexiFonts.Ui,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.chipLabel,
                color = colors.textPrimary
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsSelectableOptionPill(
                    label = "Escuro",
                    selected = tetrisBackgroundStyle == TetrisBackgroundStyle.DARK_GAMEBOY,
                    theme = currentTheme,
                    testTag = "tetris_bg_dark_btn",
                    onClick = { onSetTetrisBackgroundStyle(TetrisBackgroundStyle.DARK_GAMEBOY) }
                )
                SettingsSelectableOptionPill(
                    label = "Tema",
                    selected = tetrisBackgroundStyle == TetrisBackgroundStyle.FOLLOW_THEME,
                    theme = currentTheme,
                    testTag = "tetris_bg_theme_btn",
                    onClick = { onSetTetrisBackgroundStyle(TetrisBackgroundStyle.FOLLOW_THEME) }
                )
                SettingsSelectableOptionPill(
                    label = "Translúcido",
                    selected = tetrisBackgroundStyle == TetrisBackgroundStyle.TRANSLUCENT_CHAT,
                    theme = currentTheme,
                    testTag = "tetris_bg_translucent_btn",
                    onClick = { onSetTetrisBackgroundStyle(TetrisBackgroundStyle.TRANSLUCENT_CHAT) }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = tokens.touchTargetMin),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        text = "Esmaecer",
                        fontFamily = LexiFonts.Ui,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Peças sem prática recente perdem cor gradualmente",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.chipLabel,
                        lineHeight = 17.sp,
                        maxLines = 2,
                        color = colors.textSecondary
                    )
                }
                Switch(
                    checked = tetrisFadeEnabled,
                    onCheckedChange = onSetTetrisFadeEnabled,
                    modifier = Modifier.testTag("switch_tetris_fade_enabled")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = tokens.touchTargetMin),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        text = "Líquido com gravidade",
                        fontFamily = LexiFonts.Ui,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Preenchimento das peças acompanha a inclinação do aparelho",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.chipLabel,
                        lineHeight = 17.sp,
                        maxLines = 2,
                        color = colors.textSecondary
                    )
                }
                Switch(
                    checked = tetrisLiquidGravityEnabled,
                    onCheckedChange = onSetTetrisLiquidGravityEnabled,
                    modifier = Modifier.testTag("switch_tetris_liquid_gravity_enabled")
                )
            }
        }
    }
}

private enum class DataExportFormat(val label: String) {
    JSON("JSON"),
    ANKI_TSV("Anki TSV"),
    CSV("CSV")
}

/**
 * Resumo e ações da categoria Dados consolidados (RF-197 / E60):
 * um cartão único Exportar (JSON | Anki TSV | CSV), Backup/Restaurar, Privacidade/Retenção e Apagar dados.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DataSettingsSummaryCard(
    currentTheme: ThemeConfig,
    consolidatedCount: Int,
    masteredCount: Int,
    onExportJson: () -> Unit,
    onExportAnki: () -> Unit,
    onOpenAdvancedDiagnostics: (AdvancedSettingsSection) -> Unit,
    onRequestResetDialog: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenExternalLlmSync: (() -> Unit)? = null,
    onAfterImport: () -> Unit = {},
    diagnosticReportContext: Map<String, String> = emptyMap(),
    // P14: toggle técnico "Resposta em 2 fases" movido de IA para Diagnóstico (null = oculto).
    twoPhaseStreamingEnabled: Boolean? = null,
    onToggleTwoPhaseStreaming: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val colors = currentTheme.colors
    val tokens = LocalLexiTokens.current
    val scope = rememberCoroutineScope()
    val backupManager = remember(context) { LocalBackupManager(context) }
    val cacheManager = remember(context) { LemmaCacheManager.getInstance(context) }
    val totalCachedCount by cacheManager.totalCachedCount.collectAsState(initial = 0)
    val totalHits by cacheManager.totalHits.collectAsState()
    val diagnosticEvents by AppErrorReporter.events.collectAsState()
    val lastFatalCrash by AppErrorReporter.lastFatalCrash.collectAsState()

    var selectedFormat by rememberSaveable { mutableStateOf(DataExportFormat.JSON) }
    var privacyExpanded by rememberSaveable { mutableStateOf(false) }
    var diagnosticsExpanded by rememberSaveable { mutableStateOf(false) }
    var clarityOptIn by rememberSaveable { mutableStateOf(ClarityAnalyticsManager.isOptInEnabled(context)) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    val exportAnkiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/tab-separated-values")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupManager.exportCsvToUri(uri).fold(
                    onSuccess = { count ->
                        statusIsError = false
                        statusMessage = context.getString(R.string.backup_status_exported, count)
                    },
                    onFailure = { err ->
                        statusIsError = true
                        statusMessage = context.getString(R.string.backup_status_error, err.message ?: "")
                    }
                )
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupManager.exportCsvToUri(uri).fold(
                    onSuccess = { count ->
                        statusIsError = false
                        statusMessage = context.getString(R.string.backup_status_exported, count)
                    },
                    onFailure = { err ->
                        statusIsError = true
                        statusMessage = context.getString(R.string.backup_status_error, err.message ?: "")
                    }
                )
            }
        }
    }

    val importCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupManager.importCsvFromUri(uri).fold(
                    onSuccess = { report ->
                        statusIsError = false
                        statusMessage = context.getString(
                            R.string.backup_status_imported,
                            report.inserted,
                            report.updated,
                            report.skipped
                        )
                        com.example.widget.LexiDueCardsWidgetProvider.requestRefresh(context)
                        onAfterImport()
                    },
                    onFailure = { err ->
                        statusIsError = true
                        statusMessage = context.getString(R.string.backup_status_error, err.message ?: "")
                    }
                )
            }
        }
    }

    // S3: o arquivo é escolhido via SAF e, antes de gravar, o usuário decide senha/escopo.
    var pendingExportUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var pendingImportUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var importPasswordError by remember { mutableStateOf<String?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) pendingExportUri = uri
    }

    fun runImport(uri: android.net.Uri, password: CharArray?) {
        scope.launch {
            backupManager.importBackupFromUri(uri, password).fold(
                onSuccess = { report ->
                    pendingImportUri = null
                    importPasswordError = null
                    statusIsError = false
                    statusMessage = context.getString(
                        R.string.backup_status_imported,
                        report.inserted,
                        report.updated,
                        report.skipped
                    )
                    com.example.widget.LexiDueCardsWidgetProvider.requestRefresh(context)
                    onAfterImport()
                },
                onFailure = { err ->
                    if (err is com.example.data.backup.BackupPasswordRequiredException) {
                        // Backup cifrado: pede (ou repete) a senha em vez de falhar.
                        importPasswordError = if (password == null) null else err.message
                        pendingImportUri = uri
                    } else {
                        pendingImportUri = null
                        statusIsError = true
                        statusMessage = context.getString(R.string.backup_status_error, err.message ?: "")
                    }
                }
            )
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) runImport(uri, password = null)
    }

    pendingExportUri?.let { uri ->
        com.example.ui.components.BackupExportOptionsDialog(
            theme = currentTheme,
            onDismiss = { pendingExportUri = null },
            onConfirm = { password, includeConversations ->
                pendingExportUri = null
                scope.launch {
                    backupManager.exportBackupToUri(uri, password, includeConversations).fold(
                        onSuccess = { count ->
                            statusIsError = false
                            statusMessage = context.getString(R.string.backup_status_exported, count)
                        },
                        onFailure = { err ->
                            statusIsError = true
                            statusMessage = context.getString(R.string.backup_status_error, err.message ?: "")
                        }
                    )
                    password?.fill('\u0000')
                }
            }
        )
    }
    pendingImportUri?.let { uri ->
        com.example.ui.components.BackupPasswordPromptDialog(
            theme = currentTheme,
            errorMessage = importPasswordError,
            onDismiss = { pendingImportUri = null; importPasswordError = null },
            onConfirm = { password -> runImport(uri, password) }
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("data_settings_card"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Consolidadas: $consolidatedCount · Dominadas: $masteredCount",
            fontFamily = LexiFonts.Mono,
            style = MaterialTheme.typography.chipLabel,
            color = colors.textSecondary
        )

        // Cartão único "Exportar" (seletor: JSON, Anki TSV, CSV) + Importar CSV
        LexiSurfaceCard(
            theme = currentTheme,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("data_export_unified_card"),
            translucent = true,
            cornerRadius = tokens.radiusMedium,
            contentPadding = 16.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Exportar",
                    fontFamily = LexiFonts.Ui,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DataExportFormat.entries.forEach { format ->
                        SettingsSelectableOptionPill(
                            label = format.label,
                            selected = selectedFormat == format,
                            theme = currentTheme,
                            testTag = "data_export_format_${format.name.lowercase()}",
                            onClick = { selectedFormat = format }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LexiActionButton(
                        text = "Exportar",
                        icon = Icons.Filled.Download,
                        onClick = {
                            when (selectedFormat) {
                                DataExportFormat.JSON -> exportBackupLauncher.launch("lexicage_vocabulario.json")
                                DataExportFormat.ANKI_TSV -> exportAnkiLauncher.launch("lexicage_anki.tsv")
                                DataExportFormat.CSV -> exportCsvLauncher.launch("lexicage_vocabulario.csv")
                            }
                        },
                        theme = currentTheme,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("data_export_action_btn")
                    )
                    LexiActionButton(
                        text = "Importar",
                        outlined = true,
                        contentColor = colors.accent,
                        onClick = {
                            importCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                        },
                        theme = currentTheme,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("btn_backup_import_csv")
                    )
                }
            }
        }

        // Linha Backup e restaurar
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Backup e restaurar",
                fontFamily = LexiFonts.Ui,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary
            )
            HorizontalDivider(color = colors.border.copy(alpha = 0.45f), thickness = 0.5.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LexiActionButton(
                    text = "Backup",
                    onClick = { exportBackupLauncher.launch("lexicage_backup_local.json") },
                    theme = currentTheme,
                    outlined = true,
                    contentColor = colors.accent,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = tokens.touchTargetMin)
                        .testTag("btn_backup_export_json")
                )
                LexiActionButton(
                    text = "Restaurar",
                    onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                    theme = currentTheme,
                    outlined = true,
                    contentColor = colors.accent,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = tokens.touchTargetMin)
                        .testTag("btn_backup_restore_json")
                )
            }
        }

        statusMessage?.let { msg ->
            Text(
                text = msg,
                fontFamily = LexiFonts.Ui,
                style = MaterialTheme.typography.chipLabel,
                color = if (statusIsError) colors.warning else colors.success,
                modifier = Modifier.testTag("backup_status_message")
            )
        }

        // Linha Privacidade e retenção (recolhível inline, sem abrir tela Avançado)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = tokens.touchTargetMin)
                    .bouncingClickable { privacyExpanded = !privacyExpanded }
                    .testTag("data_privacy_retention_row"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Privacidade e retenção",
                        fontFamily = LexiFonts.Ui,
                        fontWeight = FontWeight.Medium,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Telemetria anônima, cache léxico ($totalCachedCount itens) e retenção",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.chipLabel,
                        maxLines = 2,
                        color = colors.textSecondary
                    )
                }
                androidx.compose.material3.Icon(
                    imageVector = if (privacyExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = colors.textSecondary
                )
            }
            if (privacyExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = "Diagnóstico de usabilidade (Clarity)",
                            fontFamily = LexiFonts.Ui,
                            fontWeight = FontWeight.Medium,
                            style = MaterialTheme.typography.chatBody,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (clarityOptIn) {
                                "Ativo com mascaramento de chat e chaves"
                            } else {
                                "Desativado por padrão (nenhum dado coletado)"
                            },
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.chipLabel,
                            maxLines = 2,
                            color = if (clarityOptIn) colors.accent else colors.textSecondary
                        )
                    }
                    Switch(
                        checked = clarityOptIn,
                        onCheckedChange = { newState ->
                            clarityOptIn = newState
                            ClarityAnalyticsManager.setOptInEnabled(context, newState)
                        },
                        modifier = Modifier.testTag("switch_clarity_opt_in")
                    )
                }
                Text(
                    text = "Cache léxico local: $totalCachedCount lemas em cache · $totalHits hits.",
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.chipLabel,
                    color = colors.textSecondary
                )
                // S2 (LGPD art. 9 / MASVS-PRIVACY): o que sai do aparelho, para quem e como apagar.
                Text(
                    text = "Para onde seus dados vão",
                    fontFamily = LexiFonts.Ui,
                    fontWeight = FontWeight.Medium,
                    style = MaterialTheme.typography.chatBody,
                    color = colors.textPrimary
                )
                Text(
                    text = com.example.data.privacy.PrivacyNotice.SUMMARY_PT,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.chipLabel,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("privacy_notice_summary")
                )
                LexiActionButton(
                    text = "Ler a política de privacidade completa",
                    onClick = {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(com.example.data.privacy.PrivacyNotice.PRIVACY_POLICY_URL)
                                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    theme = currentTheme,
                    outlined = true,
                    contentColor = colors.accent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = tokens.touchTargetMin)
                        .testTag("btn_open_privacy_policy")
                )
            }
            HorizontalDivider(color = colors.border.copy(alpha = 0.45f), thickness = 0.5.dp)
        }

        // Registro de problemas e diagnóstico (RF-230, recolhível inline em Ajustes > Dados)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = tokens.touchTargetMin)
                    .bouncingClickable { diagnosticsExpanded = !diagnosticsExpanded }
                    .testTag("data_diagnostics_log_row"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Registro de problemas",
                        fontFamily = LexiFonts.Ui,
                        fontWeight = FontWeight.Medium,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = when {
                            lastFatalCrash != null ->
                                "1 crash recente · ${diagnosticEvents.size} registro(s) de diagnóstico"
                            diagnosticEvents.isNotEmpty() ->
                                "${diagnosticEvents.size} evento(s) registrado(s) · toque para ver ou copiar relatório"
                            else ->
                                "Nenhum problema registrado · ver métricas e diagnóstico"
                        },
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.chipLabel,
                        maxLines = 2,
                        color = if (lastFatalCrash != null) colors.warning else colors.textSecondary
                    )
                }
                androidx.compose.material3.Icon(
                    imageVector = if (diagnosticsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = colors.textSecondary
                )
            }
            if (diagnosticsExpanded) {
                if (twoPhaseStreamingEnabled != null) {
                    TwoPhaseStreamingDiagnosticToggle(
                        theme = currentTheme,
                        checked = twoPhaseStreamingEnabled,
                        onCheckedChange = onToggleTwoPhaseStreaming
                    )
                }
                DiagnosticsCenterSection(
                    theme = currentTheme,
                    extraReportContext = diagnosticReportContext
                )
                ReportedRepliesDiagnosticSection(theme = currentTheme)
            }
            HorizontalDivider(color = colors.border.copy(alpha = 0.45f), thickness = 0.5.dp)
        }

        // Apagar dados com confirmação
        LexiActionButton(
            text = "Apagar dados",
            icon = Icons.Filled.Delete,
            containerColor = MaterialTheme.colorScheme.error,
            onClick = onRequestResetDialog,
            theme = currentTheme,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = tokens.touchTargetMin)
                .testTag("data_wipe_all_btn")
        )
    }
}

/** Texto de aviso exibido junto do toggle técnico "Resposta em 2 fases" (Diagnóstico). */
const val TWO_PHASE_STREAMING_WARNING =
    "Opção técnica de diagnóstico. Desligar faz o tutor esperar a análise completa antes de " +
        "responder (respostas mais lentas). Mantenha ligada, a menos que o suporte peça."

/**
 * Toggle "Resposta em 2 fases" em Diagnóstico (P14): opção técnica movida de IA, com aviso.
 * Mantém o testTag `switch_two_phase_streaming`.
 */
@Composable
fun TwoPhaseStreamingDiagnosticToggle(
    theme: ThemeConfig,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("diagnostics_two_phase_streaming_row"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = tokens.touchTargetMin),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            ) {
                Text(
                    text = "Resposta em 2 fases (Streaming + Análise)",
                    fontFamily = LexiFonts.Ui,
                    fontWeight = FontWeight.Medium,
                    style = MaterialTheme.typography.chatBody,
                    color = colors.textPrimary
                )
                Text(
                    text = com.example.data.I18n.tOr(
                        "two_phase_streaming_summary",
                        "Mostra a resposta na hora e processa tradução/dicas depois."
                    ),
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.chipLabel,
                    maxLines = 2,
                    color = colors.textSecondary
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag("switch_two_phase_streaming")
            )
        }
        Surface(
            color = colors.warningSoft,
            shape = RoundedCornerShape(tokens.radiusSmall),
            border = BorderStroke(1.dp, colors.warning),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("two_phase_streaming_warning")
        ) {
            Text(
                text = com.example.data.I18n.tOr("two_phase_streaming_warning", TWO_PHASE_STREAMING_WARNING),
                fontFamily = LexiFonts.Ui,
                style = MaterialTheme.typography.labelMedium,
                lineHeight = 16.sp,
                color = colors.textPrimary,
                modifier = Modifier.padding(10.dp)
            )
        }
    }
}

@Composable
private fun ReportedRepliesDiagnosticSection(theme: ThemeConfig) {
    val context = LocalContext.current
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
    var reported by remember { mutableStateOf<List<com.example.data.local.MensagemEntity>>(emptyList()) }
    var expanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        reported = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                com.example.data.local.LexiCageDatabase.getInstance(context).mensagemDao().getReported()
            }.getOrDefault(emptyList())
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(tokens.spacingXs)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = tokens.touchTargetMin)
                .bouncingClickable { expanded = !expanded }
                .testTag("data_reported_replies_row"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Respostas reportadas (${reported.size})",
                fontFamily = LexiFonts.Ui,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            androidx.compose.material3.Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = colors.textSecondary
            )
        }
        if (expanded) {
            if (reported.isEmpty()) {
                Text(
                    text = "Nenhuma resposta reportada até o momento.",
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
            } else {
                val dateFmt = remember { java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault()) }
                reported.forEach { m ->
                    Surface(
                        color = colors.surface,
                        shape = RoundedCornerShape(tokens.radiusSmall),
                        border = BorderStroke(1.dp, colors.border.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(tokens.spacingSm),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${dateFmt.format(java.util.Date(m.reportedAt))} · ${m.reportReason}",
                                fontFamily = LexiFonts.Mono,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.warning
                            )
                            Text(
                                text = m.texto.take(80),
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
                LexiActionButton(
                    text = "Copiar tudo",
                    onClick = {
                        val payload = reported.joinToString("\n---\n") { m ->
                            "[${m.reportedAt}] (${m.reportReason}) id=${m.id}\n${m.texto}"
                        }
                        clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(payload))
                    },
                    theme = theme,
                    outlined = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = tokens.touchTargetMin)
                        .testTag("data_reported_replies_copy_all")
                )
            }
        }
    }
}
