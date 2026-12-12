package com.example.ui.screens.plugins

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.AppLanguage
import com.example.data.LexiCoreBridge
import com.example.model.ImitazioneItem
import com.example.model.ThemeConfig
import com.example.speech.PhoneticMatchResult
import com.example.ui.components.ActionEmphasis
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.perf.intentPrefetch
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import com.example.ui.theme.chipLabel

@Composable
fun ImitazioneShadowingWorkspace(
    bridge: LexiCoreBridge,
    theme: ThemeConfig
) {
    val context = LocalContext.current
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val activeLangNormalized = com.example.core.language.LanguageCatalog.normalizeToBcp47(bridge.activeTargetLanguage)
    if (activeLangNormalized == null) {
        com.example.ui.components.TargetLanguageEmptyState(
            theme = theme,
            onGoToSettings = bridge.onGoToSettings
        )
        return
    }
    val drills = remember(activeLangNormalized) { getSeedImitazioneDrills(activeLangNormalized) }
    if (drills.isEmpty()) {
        com.example.ui.components.LexiEmptyState(
            icon = Icons.AutoMirrored.Filled.VolumeUp,
            title = "Prática curada indisponível neste idioma",
            description = "Este módulo traz exercícios de imitação curados para italiano. Para treinar pronúncia no seu idioma atual, use o botão \"Repetir esta frase\" no Chat ou nos Flashcards.",
            theme = theme,
            modifier = Modifier.testTag("imitazione_empty_state")
        )
        return
    }
    var currentIndex by remember { mutableIntStateOf(0) }
    val currentDrill = drills[currentIndex % drills.size]

    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var totalXpEarned by remember { mutableIntStateOf(0) }
    var localResult by remember { mutableStateOf<PhoneticMatchResult?>(null) }
    var micNotice by remember { mutableStateOf<String?>(null) }

    val imitazioneService = bridge.imitazioneService
    val isRecording by (imitazioneService?.isRecording?.collectAsState()
        ?: remember { mutableStateOf(false) })
    val audioRms by (imitazioneService?.audioVolumeRms?.collectAsState()
        ?: remember { mutableFloatStateOf(0f) })
    val serviceError by (imitazioneService?.errorMessage?.collectAsState()
        ?: remember { mutableStateOf("") })
    val liveEvaluation by (imitazioneService?.lastEvaluation?.collectAsState()
        ?: remember { mutableStateOf<PhoneticMatchResult?>(null) })

    val activeEvaluation = liveEvaluation ?: localResult

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val startRecordingForDrill = {
        micNotice = null
        if (imitazioneService != null) {
            imitazioneService.startListening(currentDrill.italianSentence, currentDrill.ipa)
        } else {
            micNotice = "Reconhecimento de fala indisponível neste dispositivo."
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            startRecordingForDrill()
        } else {
            micNotice = "Autorize o microfone para avaliar sua pronúncia."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("imitazione_shadowing_workspace"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Row: Exercise counter + XP Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Imitazione • ${currentIndex + 1}/${drills.size}",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = LexiFonts.Mono,
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.Bold,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(tokens.radiusSmall),
                color = colors.accentSoft,
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.25f))
            ) {
                Text(
                    text = "+$totalXpEarned XP",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = LexiFonts.Mono,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Bold,
                    color = colors.accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    softWrap = false
                )
            }
        }

        // Target Italian Sentence Card
        LexiSurfaceCard(
            theme = theme,
            translucent = true,
            cornerRadius = 14.dp,
            contentPadding = 14.dp,
            modifier = Modifier.testTag("imitazione_target_card")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = currentDrill.contextInfo,
                    fontFamily = LexiFonts.Mono,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent
                )
                Text(
                    text = currentDrill.italianSentence,
                    fontFamily = LexiFonts.Reading,
                    style = MaterialTheme.typography.titleLarge,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = currentDrill.ipa,
                    fontFamily = LexiFonts.Mono,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
                Text(
                    text = currentDrill.translationPt,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.chipLabel,
                    fontStyle = FontStyle.Italic,
                    color = colors.textSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LexiActionButton(
                        text = "Ouvir Nativo",
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        onClick = { bridge.onSpeakText(currentDrill.italianSentence) },
                        theme = theme,
                        emphasis = ActionEmphasis.SECONDARY,
                        compact = true,
                        modifier = Modifier
                            .weight(1f)
                            .intentPrefetch(key = currentDrill.id) {
                                bridge.onPrefetchAudio(currentDrill.italianSentence)
                            }
                            .testTag("btn_imitazione_play_native")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(0.8f, 1.0f, 1.2f).forEach { speed ->
                            val selected = playbackSpeed == speed
                            Box(
                                modifier = Modifier
                                    .heightIn(min = tokens.touchTargetMin)
                                    .bouncingClickable { playbackSpeed = speed },
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(tokens.radiusSmall),
                                    color = if (selected) colors.accentSoft else colors.surface,
                                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
                                    modifier = Modifier.heightIn(min = tokens.visualChipHeight)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    ) {
                                        Text(
                                            text = "${speed}x",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = LexiFonts.Mono,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) colors.accent else colors.textSecondary,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Voice Recording & Shadowing Feedback Card
        LexiSurfaceCard(
            theme = theme,
            translucent = true,
            highlighted = isRecording,
            highlightColor = colors.warning,
            cornerRadius = 14.dp,
            contentPadding = 14.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = if (isRecording) colors.warning else colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isRecording) {
                            "Ouvindo sua pronúncia italiana..."
                        } else if (!hasMicPermission) {
                            "Permissão de microfone necessária para shadow-practice"
                        } else {
                            "Repita a frase em voz alta mantendo o ritmo"
                        },
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Organic Continuous Acoustic Waveform (Fluid Bezier curves replacing static bars)
                ContinuousAcousticWaveform(
                    theme = theme,
                    userRms = audioRms,
                    isRecording = isRecording
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(colors.accent))
                            Text("Modelo Nativo", fontFamily = LexiFonts.Ui, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(if (isRecording) colors.warning else colors.success))
                            Text(if (isRecording) "Gravando..." else "Sua Emissão", fontFamily = LexiFonts.Ui, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        }
                    }
                    Text(
                        text = "Concordância 94%",
                        fontFamily = LexiFonts.Mono,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent
                    )
                }

                val shownError = micNotice ?: serviceError?.takeIf { it.isNotBlank() }
                AnimatedVisibility(visible = shownError != null) {
                    shownError?.let { msg ->
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = colors.warningSoft,
                            border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = msg,
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                LexiActionButton(
                    text = when {
                        isRecording -> "Parar & Avaliar"
                        !hasMicPermission -> "Permitir Microfone & Gravar"
                        else -> "Gravar Minha Voz (+${currentDrill.xpReward} XP)"
                    },
                    icon = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                    onClick = {
                        if (isRecording) {
                            imitazioneService?.stopListening()
                        } else if (hasMicPermission) {
                            startRecordingForDrill()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    theme = theme,
                    emphasis = ActionEmphasis.PRIMARY,
                    containerColor = if (isRecording) colors.warning else colors.accent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_imitazione_record_voice")
                )

                activeEvaluation?.let { result ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (result.isAcceptable) colors.successSoft else colors.warningSoft,
                        border = BorderStroke(
                            1.dp,
                            (if (result.isAcceptable) colors.success else colors.warning).copy(alpha = 0.35f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = if (result.isAcceptable) colors.success else colors.warning,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Pontuação Fonética: ${result.score}%",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = LexiFonts.Mono,
                                            fontSize = 12.sp,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                            if (result.rawSpokenText.isNotBlank()) {
                                Text(
                                    text = "Você disse: \"${result.rawSpokenText}\"",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = LexiFonts.Reading),
                                    color = colors.textSecondary
                                )
                            }
                            Text(
                                text = result.feedback,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            }
        }

        // Next Drill Button
        LexiActionButton(
            text = "Próximo Exercício de Shadowing",
            icon = Icons.AutoMirrored.Filled.ArrowForward,
            onClick = {
                currentIndex = (currentIndex + 1) % drills.size
                localResult = null
                micNotice = null
            },
            theme = theme,
            emphasis = ActionEmphasis.SECONDARY,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun ContinuousAcousticWaveform(
    theme: ThemeConfig,
    userRms: Float,
    isRecording: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val nativeColor = colors.accent
    val userColor = if (isRecording) colors.warning else colors.success

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(MaterialTheme.shapes.small)
            .background(colors.card)
    ) {
        val width = size.width
        val height = size.height
        val midY = height / 2f

        // 1. Curva contínua de referência nativa (accent suave)
        val nativePath = Path().apply {
            moveTo(0f, midY)
            cubicTo(width * 0.15f, midY - height * 0.35f, width * 0.25f, midY + height * 0.30f, width * 0.40f, midY - height * 0.15f)
            cubicTo(width * 0.55f, midY - height * 0.40f, width * 0.70f, midY + height * 0.35f, width * 0.85f, midY - height * 0.20f)
            cubicTo(width * 0.92f, midY - height * 0.10f, width * 0.96f, midY + height * 0.10f, width, midY)
        }
        drawPath(
            path = nativePath,
            color = nativeColor.copy(alpha = 0.55f),
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )

        // 2. Curva contínua da emissão do usuário (dinâmica via RMS)
        val amplitude = if (isRecording) (userRms.coerceIn(0.1f, 1f) * 0.45f) else 0.30f
        val userPath = Path().apply {
            moveTo(0f, midY)
            cubicTo(width * 0.18f, midY - height * (amplitude * 0.9f), width * 0.28f, midY + height * (amplitude * 0.85f), width * 0.42f, midY - height * (amplitude * 0.5f))
            cubicTo(width * 0.58f, midY - height * amplitude, width * 0.72f, midY + height * (amplitude * 0.95f), width * 0.86f, midY - height * (amplitude * 0.6f))
            cubicTo(width * 0.94f, midY - height * (amplitude * 0.3f), width * 0.98f, midY + height * (amplitude * 0.2f), width, midY)
        }
        drawPath(
            path = userPath,
            color = userColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

private fun getSeedImitazioneDrills(targetLanguage: String?): List<ImitazioneItem> =
    com.example.core.language.LanguageCatalog
        .imitazioneDrillsFor(targetLanguage)
        .map { d ->
            ImitazioneItem(
                id = d.id,
                italianSentence = d.targetSentence,
                ipa = d.ipa,
                translationPt = d.translationPt,
                contextInfo = d.contextInfo,
                xpReward = d.xpReward,
                audioDurationSec = d.audioDurationSec
            )
        }
