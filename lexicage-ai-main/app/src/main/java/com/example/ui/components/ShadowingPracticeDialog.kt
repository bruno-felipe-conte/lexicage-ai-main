package com.example.ui.components

import com.example.ui.theme.onColorFor
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.language.LanguageCatalog
import com.example.core.language.StudyLanguageSettings
import com.example.model.ThemeConfig
import com.example.speech.ShadowingEvaluation
import com.example.speech.ShadowingEvaluator
import com.example.speech.ShadowingWordStatus
import com.example.speech.VoiceConversationManager
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import kotlin.math.roundToInt
import com.example.ui.theme.chipLabel

/**
 * Modal de prática de Shadowing genérico no idioma-alvo ativo (D1 / RF-154).
 * Compara a transcrição capturada via STT (ou callback simulado em teste) com [referenceText],
 * exibe nota 0..100, WER e destaque palavra a palavra.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShadowingPracticeDialog(
    referenceText: String,
    targetLanguageCode: String?,
    theme: ThemeConfig,
    onSpeakReference: (String) -> Unit,
    onDismiss: () -> Unit,
    initialEvaluation: ShadowingEvaluation? = null,
    onRequestSpokenEvaluation: ((onSpoken: (String) -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val resolvedCode = LanguageCatalog.normalizeToBcp47(targetLanguageCode)
        ?: StudyLanguageSettings.getInstance(context).getTargetLanguageSync()
    val languageDisplayName = LanguageCatalog.nameOf(resolvedCode)

    var evaluation by remember(referenceText, initialEvaluation) { mutableStateOf(initialEvaluation) }
    var statusError by remember { mutableStateOf<String?>(null) }

    val voiceManager = remember(context) {
        VoiceConversationManager(
            context = context,
            onVoiceCaptured = { spoken ->
                if (spoken.isNotBlank()) {
                    evaluation = ShadowingEvaluator.evaluate(referenceText, spoken)
                    statusError = null
                }
            },
            onPartialVoiceCaptured = {}
        )
    }

    val isRecording by voiceManager.isListening.collectAsState()
    val voiceError by voiceManager.errorMessage.collectAsState()

    val startShadowingCapture = {
        val code = resolvedCode
        if (code != null) {
            val sttTag = LanguageCatalog.entryOrNull(code)?.sttLocaleTag ?: code
            statusError = null
            voiceManager.startListening(sttTag) { spoken ->
                evaluation = ShadowingEvaluator.evaluate(referenceText, spoken)
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startShadowingCapture()
        } else {
            statusError = "Permissão de microfone necessária para praticar pronúncia."
        }
    }

    DisposableEffect(voiceManager) {
        onDispose { voiceManager.destroy() }
    }

    Dialog(
        onDismissRequest = {
            voiceManager.stopListening()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LexiGlassModalContainer(
            theme = theme,
            modifier = Modifier.padding(horizontal = 20.dp)
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("shadowing_practice_dialog"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.shadowing_dialog_title, languageDisplayName),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = LexiFonts.Reading,
                        fontWeight = FontWeight.Bold
                    ),
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        voiceManager.stopListening()
                        onDismiss()
                    },
                    modifier = Modifier
                        .size(tokens.touchTargetMin)
                        .testTag("shadowing_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.flashcard_cancel),
                        tint = colors.textSecondary
                    )
                }
            }

            if (resolvedCode == null) {
                Text(
                    text = stringResource(R.string.shadowing_no_target_lang),
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.chipLabel,
                    color = colors.warning
                )
            }

            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(tokens.radiusMedium),
                border = BorderStroke(tokens.borderHairline, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.shadowing_reference_label),
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary
                        )
                        TtsPlayButton(
                            textToSpeak = referenceText,
                            theme = theme,
                            onSpeak = onSpeakReference,
                            contentDescription = stringResource(R.string.shadowing_listen_reference),
                            testTagValue = "shadowing_listen_ref_btn"
                        )
                    }

                    val eval = evaluation
                    if (eval == null) {
                        Text(
                            text = referenceText,
                            fontFamily = LexiFonts.Reading,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textPrimary
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            eval.wordTokens.forEachIndexed { idx, token ->
                                val bg = when (token.status) {
                                    ShadowingWordStatus.MATCH -> colors.successSoft
                                    ShadowingWordStatus.SUBSTITUTION -> colors.warningSoft
                                    ShadowingWordStatus.MISSING -> MaterialTheme.colorScheme.errorContainer
                                }
                                val fg = when (token.status) {
                                    ShadowingWordStatus.MATCH -> colors.success
                                    ShadowingWordStatus.SUBSTITUTION -> colors.warning
                                    ShadowingWordStatus.MISSING -> MaterialTheme.colorScheme.error
                                }
                                Surface(
                                    color = bg,
                                    shape = RoundedCornerShape(tokens.radiusSmall),
                                    border = BorderStroke(tokens.borderHairline, fg.copy(alpha = 0.45f)),
                                    modifier = Modifier.testTag("shadowing_word_$idx")
                                ) {
                                    Text(
                                        text = token.displayWord,
                                        fontFamily = LexiFonts.Reading,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = fg,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            evaluation?.let { eval ->
                val werPercent = (eval.wer * 100.0).roundToInt()
                Surface(
                    color = if (eval.score >= 80) colors.successSoft else colors.warningSoft,
                    shape = RoundedCornerShape(tokens.radiusSmall),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shadowing_score_badge")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.shadowing_score_label, eval.score, werPercent),
                            fontFamily = LexiFonts.Mono,
                            style = MaterialTheme.typography.chipLabel,
                            fontWeight = FontWeight.Bold,
                            color = if (eval.score >= 80) colors.success else colors.warning
                        )
                        if (eval.spokenText.isNotBlank()) {
                            Text(
                                text = "${stringResource(R.string.shadowing_spoken_label)} ${eval.spokenText}",
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            val effectiveError = statusError ?: voiceError.takeIf { it.isNotBlank() }
            effectiveError?.let { err ->
                Text(
                    text = err,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = {
                    val override = onRequestSpokenEvaluation
                    if (override != null) {
                        override { spoken ->
                            evaluation = ShadowingEvaluator.evaluate(referenceText, spoken)
                        }
                    } else if (isRecording) {
                        voiceManager.stopListening()
                    } else if (resolvedCode != null) {
                        val hasMicPermission = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasMicPermission) {
                            startShadowingCapture()
                        } else {
                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                },
                enabled = resolvedCode != null || onRequestSpokenEvaluation != null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRecording) colors.warning else colors.accent,
                    contentColor = onColorFor(if (isRecording) colors.warning else colors.accent)
                ),
                shape = RoundedCornerShape(tokens.radiusPill),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = tokens.touchTargetMin)
                    .testTag("shadowing_record_btn")
            ) {
                Icon(
                    imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isRecording) {
                        stringResource(R.string.shadowing_stop_recording)
                    } else {
                        stringResource(R.string.shadowing_start_recording)
                    },
                    fontFamily = LexiFonts.Ui,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
    }
}
