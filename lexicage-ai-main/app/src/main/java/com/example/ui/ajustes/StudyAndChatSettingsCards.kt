package com.example.ui.ajustes

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.study.CorrectionRigor
import com.example.core.study.DailyReviewReminderWorker
import com.example.core.study.ResponseLength
import com.example.core.study.StudyPreferences
import com.example.data.backup.LocalBackupManager
import com.example.model.ThemeConfig
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.example.ui.theme.chipLabel
import com.example.ui.theme.chatBody

/**
 * Cartão de Limites FSRS, Retenção Desejada e Lembrete Diário (C2, C7, C8).
 */
@Composable
fun SrsLimitsAndReminderSettingsCard(
    currentTheme: ThemeConfig,
    studyPrefs: StudyPreferences,
    onSetNewCardsPerDay: (Int) -> Unit,
    onSetReviewsPerDay: (Int) -> Unit,
    onSetDesiredRetention: (Double) -> Unit,
    onSetDailyReminder: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = currentTheme.colors
    val tokens = LocalLexiTokens.current
    val onAccentColor = if (currentTheme.isDark) colors.background else Color.White

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onSetDailyReminder(true, studyPrefs.dailyReminderHour, studyPrefs.dailyReminderMinute)
        }
    }

    LexiSurfaceCard(
        theme = currentTheme,
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_srs_limits_card"),
        translucent = true,
        cornerRadius = tokens.radiusMedium,
        contentPadding = 16.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Limites Diários & Retenção FSRS",
                fontFamily = LexiFonts.Reading,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.chatBody,
                color = colors.textPrimary
            )

            StepperSettingRow(
                title = "Novos cartões por dia",
                valueText = "${studyPrefs.newCardsPerDay}",
                onDecrement = { onSetNewCardsPerDay((studyPrefs.newCardsPerDay - 5).coerceAtLeast(1)) },
                onIncrement = { onSetNewCardsPerDay((studyPrefs.newCardsPerDay + 5).coerceAtMost(200)) },
                theme = currentTheme,
                minusTag = "srs_new_minus_btn",
                plusTag = "srs_new_plus_btn",
                valueTag = "srs_new_per_day_value"
            )

            StepperSettingRow(
                title = "Revisões por dia",
                valueText = "${studyPrefs.reviewsPerDay}",
                onDecrement = { onSetReviewsPerDay((studyPrefs.reviewsPerDay - 10).coerceAtLeast(5)) },
                onIncrement = { onSetReviewsPerDay((studyPrefs.reviewsPerDay + 10).coerceAtMost(1000)) },
                theme = currentTheme,
                minusTag = "srs_rev_minus_btn",
                plusTag = "srs_rev_plus_btn",
                valueTag = "srs_rev_per_day_value"
            )

            Text(
                text = "Retenção desejada (FSRS)",
                fontFamily = LexiFonts.Ui,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0.85, 0.90, 0.95).forEach { targetR ->
                    val pct = (targetR * 100).roundToInt()
                    val selected = kotlin.math.abs(studyPrefs.desiredRetention - targetR) < 0.01
                    Surface(
                        color = if (selected) colors.accent else colors.card,
                        shape = RoundedCornerShape(tokens.radiusSmall),
                        border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = tokens.touchTargetMin)
                            .bouncingClickable { onSetDesiredRetention(targetR) }
                            .testTag("srs_retention_$pct")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "$pct%",
                                fontFamily = LexiFonts.Mono,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) onAccentColor else colors.textPrimary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Lembrete diário",
                        fontFamily = LexiFonts.Ui,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = String.format(
                            "Horário: %02d:%02d (silencioso se 0 vencidos)",
                            studyPrefs.dailyReminderHour,
                            studyPrefs.dailyReminderMinute
                        ),
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
                Switch(
                    checked = studyPrefs.dailyReminderEnabled,
                    onCheckedChange = { enable ->
                        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !DailyReviewReminderWorker.hasNotificationPermission(context)
                        ) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onSetDailyReminder(enable, studyPrefs.dailyReminderHour, studyPrefs.dailyReminderMinute)
                        }
                    },
                    modifier = Modifier.testTag("switch_fsrs_daily_reminder")
                )
            }

            if (studyPrefs.dailyReminderEnabled) {
                StepperSettingRow(
                    title = "Hora do lembrete",
                    valueText = String.format("%02d:00", studyPrefs.dailyReminderHour),
                    onDecrement = {
                        val nextH = if (studyPrefs.dailyReminderHour == 0) 23 else studyPrefs.dailyReminderHour - 1
                        onSetDailyReminder(true, nextH, 0)
                    },
                    onIncrement = {
                        val nextH = (studyPrefs.dailyReminderHour + 1) % 24
                        onSetDailyReminder(true, nextH, 0)
                    },
                    theme = currentTheme,
                    minusTag = "srs_reminder_hour_minus",
                    plusTag = "srs_reminder_hour_plus",
                    valueTag = "srs_reminder_hour_value"
                )
            }
        }
    }
}

/**
 * Controles Pedagógicos do Chat (C12): rigor, tamanho de resposta e nível manual.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatPedagogySettingsCard(
    currentTheme: ThemeConfig,
    studyPrefs: StudyPreferences,
    onSetCorrectionRigor: (CorrectionRigor) -> Unit,
    onSetResponseLength: (ResponseLength) -> Unit,
    onSetManualCefrLevel: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = currentTheme.colors
    val tokens = LocalLexiTokens.current
    val onAccentColor = if (currentTheme.isDark) colors.background else Color.White

    LexiSurfaceCard(
        theme = currentTheme,
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_chat_pedagogy_card"),
        translucent = true,
        cornerRadius = tokens.radiusMedium,
        contentPadding = 16.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Controles Pedagógicos do Tutor",
                fontFamily = LexiFonts.Reading,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.chatBody,
                color = colors.textPrimary
            )

            Text(
                text = "Rigor da correção",
                fontFamily = LexiFonts.Ui,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CorrectionRigor.entries.forEach { rigor ->
                    val selected = studyPrefs.correctionRigor == rigor
                    Surface(
                        color = if (selected) colors.accent else colors.card,
                        shape = RoundedCornerShape(tokens.radiusSmall),
                        border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
                        modifier = Modifier
                            .heightIn(min = tokens.touchTargetMin)
                            .bouncingClickable { onSetCorrectionRigor(rigor) }
                            .testTag("pedagogy_rigor_${rigor.name.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = rigor.labelPt,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) onAccentColor else colors.textPrimary
                            )
                        }
                    }
                }
            }

            Text(
                text = "Tamanho da resposta",
                fontFamily = LexiFonts.Ui,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ResponseLength.entries.forEach { len ->
                    val selected = studyPrefs.responseLength == len
                    Surface(
                        color = if (selected) colors.accent else colors.card,
                        shape = RoundedCornerShape(tokens.radiusSmall),
                        border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = tokens.touchTargetMin)
                            .bouncingClickable { onSetResponseLength(len) }
                            .testTag("pedagogy_length_${len.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = len.labelPt,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) onAccentColor else colors.textPrimary
                            )
                        }
                    }
                }
            }

            Text(
                text = "Nível CEFR do tutor",
                fontFamily = LexiFonts.Ui,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary
            )
            val cefrOptions = listOf(
                "AUTO" to "Automático (adapta ao seu vocabulário)",
                "A1" to "A1 · Iniciante",
                "A2" to "A2 · Básico",
                "B1" to "B1 · Intermediário",
                "B2" to "B2 · Intermediário avançado",
                "C1" to "C1 · Avançado"
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pedagogy_cefr_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                cefrOptions.forEach { (lvl, label) ->
                    val selected = studyPrefs.manualCefrLevel.equals(lvl, ignoreCase = true)
                    Surface(
                        color = if (selected) colors.accentSoft else colors.card,
                        shape = RoundedCornerShape(tokens.radiusSmall),
                        border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = tokens.touchTargetMin)
                            .bouncingClickable { onSetManualCefrLevel(lvl) }
                            .testTag("pedagogy_cefr_${lvl.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) colors.accent else colors.textPrimary,
                                maxLines = 2,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Text(
                                    text = "Ativo",
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepperSettingRow(
    title: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    theme: ThemeConfig,
    minusTag: String,
    plusTag: String,
    valueTag: String
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontFamily = LexiFonts.Ui,
            fontWeight = FontWeight.Medium,
            style = MaterialTheme.typography.chipLabel,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = colors.card,
                shape = RoundedCornerShape(tokens.radiusSmall),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .widthIn(min = tokens.touchTargetMin)
                    .heightIn(min = tokens.touchTargetMin)
                    .bouncingClickable { onDecrement() }
                    .testTag(minusTag)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Text("-", fontFamily = LexiFonts.Mono, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                }
            }
            Text(
                text = valueText,
                fontFamily = LexiFonts.Mono,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.chipLabel,
                color = colors.accent,
                modifier = Modifier.testTag(valueTag)
            )
            Surface(
                color = colors.card,
                shape = RoundedCornerShape(tokens.radiusSmall),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .widthIn(min = tokens.touchTargetMin)
                    .heightIn(min = tokens.touchTargetMin)
                    .bouncingClickable { onIncrement() }
                    .testTag(plusTag)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Text("+", fontFamily = LexiFonts.Mono, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                }
            }
        }
    }
}

/**
 * Cartão de Exportação CSV e Backup/Restore Local via SAF (D3 / RF-156 / RNF-49).
 */
@Composable
fun BackupAndExportSettingsCard(
    currentTheme: ThemeConfig,
    onAfterImport: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = currentTheme.colors
    val tokens = LocalLexiTokens.current
    val scope = rememberCoroutineScope()
    val backupManager = remember(context) { LocalBackupManager(context) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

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

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupManager.exportBackupToUri(uri).fold(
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

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupManager.importBackupFromUri(uri).fold(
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

    LexiSurfaceCard(
        theme = currentTheme,
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_backup_export_card"),
        translucent = true,
        cornerRadius = tokens.radiusMedium,
        contentPadding = 16.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.backup_section_title),
                fontFamily = LexiFonts.Reading,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.chatBody,
                color = colors.textPrimary
            )
            Text(
                text = stringResource(R.string.backup_section_desc),
                fontFamily = LexiFonts.Ui,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LexiActionButton(
                    text = stringResource(R.string.backup_export_csv),
                    onClick = { exportCsvLauncher.launch("lexicage_vocabulario.csv") },
                    theme = currentTheme,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = tokens.touchTargetMin)
                        .testTag("btn_backup_export_csv")
                )
                LexiActionButton(
                    text = stringResource(R.string.backup_import_csv),
                    onClick = { importCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")) },
                    theme = currentTheme,
                    outlined = true,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = tokens.touchTargetMin)
                        .testTag("btn_backup_import_csv")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LexiActionButton(
                    text = stringResource(R.string.backup_export_json),
                    onClick = { exportBackupLauncher.launch("lexicage_backup_local.json") },
                    theme = currentTheme,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = tokens.touchTargetMin)
                        .testTag("btn_backup_export_json")
                )
                LexiActionButton(
                    text = stringResource(R.string.backup_restore_json),
                    onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                    theme = currentTheme,
                    outlined = true,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = tokens.touchTargetMin)
                        .testTag("btn_backup_restore_json")
                )
            }

            statusMessage?.let { msg ->
                Text(
                    text = msg,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (statusIsError) colors.warning else colors.success,
                    modifier = Modifier.testTag("backup_status_message")
                )
            }
        }
    }
}
