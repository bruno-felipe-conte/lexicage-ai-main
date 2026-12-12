package com.example.ui.screens.plugins

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.LexiCoreBridge
import com.example.data.PluginRegistry
import com.example.model.ThemeConfig
import com.example.ui.components.ActionEmphasis
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.perf.intentPrefetch
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens

@Composable
fun ShadowingProsodyLabWorkspace(
    bridge: LexiCoreBridge,
    currentTheme: ThemeConfig
) {
    val context = LocalContext.current
    val colors = currentTheme.colors
    val tokens = LocalLexiTokens.current
    val activeLangNormalized = com.example.core.language.LanguageCatalog.normalizeToBcp47(bridge.activeTargetLanguage)
    if (activeLangNormalized == null) {
        com.example.ui.components.TargetLanguageEmptyState(
            theme = currentTheme,
            onGoToSettings = bridge.onGoToSettings
        )
        return
    }
    val drills = remember(activeLangNormalized) {
        com.example.core.language.LanguageCatalog
            .shadowingDrillsFor(activeLangNormalized)
            .map { d ->
                com.example.data.ShadowingDrill(
                    id = d.id,
                    focusTitle = d.focusTitle,
                    minimalPair = d.minimalPair,
                    phoneticTip = d.phoneticTip,
                    italianSentence = d.targetSentence,
                    targetLemma = d.targetLemma
                )
            }
    }
    if (drills.isEmpty()) {
        com.example.ui.components.LexiEmptyState(
            icon = Icons.AutoMirrored.Filled.VolumeUp,
            title = "Laboratório fonético curado para italiano",
            description = "Este módulo curado traz exercícios específicos para o idioma italiano.",
            theme = currentTheme
        )
        return
    }
    var idx by remember { mutableIntStateOf(0) }
    val drill = drills[idx % drills.size]
    var localEvalText by remember { mutableStateOf<String?>(null) }

    val service = bridge.imitazioneService
    val isRecording by (service?.isRecording?.collectAsState() ?: remember { mutableStateOf(false) })
    val audioRms by (service?.audioVolumeRms?.collectAsState() ?: remember { mutableFloatStateOf(0f) })
    val serviceError by (service?.errorMessage?.collectAsState() ?: remember { mutableStateOf("") })
    val lastEval by (service?.lastEvaluation?.collectAsState() ?: remember { mutableStateOf(null) })

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val startDrillRecording = {
        localEvalText = null
        if (service != null) {
            service.startListening(drill.italianSentence, drill.minimalPair)
        } else {
            localEvalText = "Reconhecimento de fala indisponível neste dispositivo."
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            startDrillRecording()
        } else {
            localEvalText = "Permissão de microfone necessária para o Laboratório de Prosódia."
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Hero Liquid Glass Card com Menisco Luminoso Superior
        LexiSurfaceCard(
            theme = currentTheme,
            translucent = true,
            cornerRadius = 22.dp,
            elevation = tokens.elevationCard,
            contentPadding = 16.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = drill.focusTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp),
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )

                    Surface(
                        shape = RoundedCornerShape(tokens.radiusSmall),
                        color = colors.accentSoft
                    ) {
                        Text(
                            text = "Drill ${(idx % drills.size) + 1}/${drills.size}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = LexiFonts.Mono,
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = drill.minimalPair,
                    fontFamily = LexiFonts.Mono,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.accent
                )

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.border.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = drill.italianSentence,
                        fontFamily = LexiFonts.Reading,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Text(
                    text = drill.phoneticTip,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
            }
        }

        // Forma de Onda Acústica Contínua Bézier (substituindo LinearProgressIndicator estático)
        AnimatedVisibility(visible = isRecording) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Onda Acústica em Tempo Real (RMS):",
                    fontFamily = LexiFonts.Mono,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accent
                )
                ContinuousAcousticWaveform(
                    theme = currentTheme,
                    userRms = audioRms,
                    isRecording = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LexiActionButton(
                text = "1. Modelo IT",
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                onClick = { bridge.onSpeakText(drill.italianSentence) },
                theme = currentTheme,
                emphasis = ActionEmphasis.SECONDARY,
                compact = true,
                modifier = Modifier
                    .weight(1f)
                    .intentPrefetch(key = drill.id) {
                        bridge.onPrefetchAudio(drill.italianSentence)
                    }
                    .testTag("button_shadowing_listen_model")
            )

            LexiActionButton(
                text = if (isRecording) "Parar" else "2. Gravar",
                icon = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                onClick = {
                    if (isRecording) {
                        service?.stopListening()
                    } else if (hasMicPermission) {
                        startDrillRecording()
                    } else {
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                theme = currentTheme,
                emphasis = ActionEmphasis.PRIMARY,
                compact = true,
                containerColor = if (isRecording) colors.warning else colors.accent,
                modifier = Modifier
                    .weight(1f)
                    .testTag("button_shadowing_record")
            )
        }

        LexiActionButton(
            text = "Próximo Exercício de Geminação",
            icon = Icons.AutoMirrored.Filled.NavigateNext,
            onClick = {
                idx++
                localEvalText = null
            },
            theme = currentTheme,
            emphasis = ActionEmphasis.SECONDARY,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("button_shadowing_next_drill")
        )

        val evalResult = lastEval
        val message = when {
            localEvalText != null -> localEvalText
            evalResult != null -> {
                val score = evalResult.score
                "Concordância Acústica: $score% • ${if (score >= 80) "Excelente geminação!" else "Alongue a consoante dupla."}"
            }
            !serviceError.isNullOrBlank() -> serviceError
            else -> null
        }

        message?.let { msg ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = colors.accentSoft,
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = msg,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}
