package com.example.ui.screens.plugins

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.example.data.LexiCoreBridge
import com.example.data.LexiPluginEvent
import com.example.data.LyricTrackSample
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.plugins.LyricSyncManager
import com.example.model.ThemeConfig
import com.example.ui.components.ActionEmphasis
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.components.horizontalEdgeFade
import com.example.ui.perf.intentPrefetch
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import com.example.ui.ux.HapticStyle
import com.example.ui.ux.LexiHaptics
import com.example.ui.ux.LocalLexiHapticsEnabled
import kotlinx.coroutines.delay
import com.example.ui.theme.chatBody

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LyricWordSyncWorkspace(
    bridge: LexiCoreBridge,
    currentTheme: ThemeConfig
) {
    val context = LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
    val hapticsEnabled = LocalLexiHapticsEnabled.current
    val colors = currentTheme.colors
    val tokens = LocalLexiTokens.current

    var allTracks by remember(bridge.activeTargetLanguage) {
        mutableStateOf(LyricSyncManager.getAllTracks(context, bridge.activeTargetLanguage))
    }
    if (allTracks.isEmpty()) {
        com.example.ui.components.LexiEmptyState(
            icon = Icons.Default.Audiotrack,
            title = "Nenhuma faixa lírica carregada",
            description = "Importe um áudio local com letra para sincronizar palavras no idioma em estudo.",
            theme = currentTheme
        )
        return
    }
    var selectedTrack by remember(allTracks) { mutableStateOf(allTracks.first()) }
    var isPlaying by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableFloatStateOf(0f) }
    var clozeMode by remember { mutableStateOf(true) }
    var clozeInput by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    // Launcher para importação SAF de áudio local (.mp3, .m4a, .ogg)
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }
            val title = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Áudio Importado"
            val fallbackLyrics = com.example.core.language.LanguageCatalog
                .entryOrNull(bridge.activeTargetLanguage)
                ?.sampleWritingText
                ?.ifBlank { title }
                ?: title
            val parsedTokens = LyricSyncManager.parseLyrics(fallbackLyrics)
            val newTrack = LyricTrackSample(
                id = "user_track_${System.currentTimeMillis()}",
                title = title,
                artistOrSource = "Áudio Local (SAF)",
                tokens = parsedTokens,
                audioUri = uri.toString()
            )
            LyricSyncManager.saveUserTrack(context, newTrack)
            allTracks = LyricSyncManager.getAllTracks(context, bridge.activeTargetLanguage)
            selectedTrack = newTrack
            feedback = "Faixa '$title' importada e salva localmente!"
        }
    }

    // Gerenciamento com liberação rigorosa do MediaPlayer no ciclo de vida
    DisposableEffect(selectedTrack.id) {
        mediaPlayer?.release()
        mediaPlayer = null
        val uriStr = selectedTrack.audioUri
        if (uriStr != null) {
            var created: MediaPlayer? = null
            AppErrorReporter.runCatchingReported(
                domain = ErrorDomain.PLUGIN_WORKSPACE,
                code = "ERR-PLUGIN-LYRIC-PREPARE",
                operation = "LyricWordSyncWorkspace.prepareMediaPlayer",
                userMessage = "Não foi possível carregar o áudio selecionado."
            ) {
                created = MediaPlayer().apply {
                    setDataSource(context, Uri.parse(uriStr))
                    prepare()
                    setOnCompletionListener {
                        isPlaying = false
                        elapsedSec = 0f
                    }
                }
                mediaPlayer = created
            }.onFailure { err ->
                runCatching { created?.release() }
                mediaPlayer = null
                isPlaying = false
                feedback = "Não foi possível preparar o áudio: ${err.message ?: "formato inválido"}."
            }
        }
        onDispose {
            runCatching { mediaPlayer?.release() }
            mediaPlayer = null
        }
    }

    val maxSec = remember(selectedTrack) {
        (selectedTrack.tokens.maxOfOrNull { it.t }?.toFloat() ?: 12f) + 2f
    }

    LaunchedEffect(isPlaying, mediaPlayer, selectedTrack.id) {
        while (isPlaying) {
            val player = mediaPlayer
            if (player != null) {
                val playing = runCatching { player.isPlaying }.getOrDefault(false)
                if (playing) {
                    runCatching { player.currentPosition / 1000f }
                        .onSuccess { elapsedSec = it }
                }
            } else {
                elapsedSec += 0.2f
            }
            delay(150L)
            if (player == null && elapsedSec > maxSec) {
                isPlaying = false
                elapsedSec = 0f
            }
        }
    }

    val targetBlankToken = remember(selectedTrack) {
        selectedTrack.tokens.firstOrNull { it.blank }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Seletor de faixas em cápsula editorial horizontal com edge fade e escala calma
        val tracksScrollState = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalEdgeFade(
                    showStart = tracksScrollState.canScrollBackward,
                    showEnd = tracksScrollState.canScrollForward
                )
                .horizontalScroll(tracksScrollState),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            allTracks.forEach { track ->
                val selected = selectedTrack.id == track.id
                Box(
                    modifier = Modifier
                        .heightIn(min = tokens.touchTargetMin)
                        .bouncingClickable {
                            mediaPlayer?.pause()
                            selectedTrack = track
                            isPlaying = false
                            elapsedSec = 0f
                            feedback = null
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(tokens.radiusPill),
                        color = if (selected) colors.accent else colors.surface,
                        border = BorderStroke(1.dp, if (selected) colors.accent else colors.border.copy(alpha = 0.8f)),
                        modifier = Modifier.heightIn(min = tokens.visualChipHeight)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = LexiFonts.Ui,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (selected) (if (currentTheme.isDark) colors.background else Color.White) else colors.textPrimary,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // Botão para importar áudio local (SAF)
        LexiActionButton(
            text = "Importar Áudio Local (SAF)",
            icon = Icons.Default.Add,
            onClick = { audioPickerLauncher.launch(arrayOf("audio/*", "application/ogg")) },
            theme = currentTheme,
            emphasis = ActionEmphasis.SECONDARY,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("button_import_lyric_track")
        )

        // Hero Card Liquid Glass com Letra Sincronizada em Tempo Real
        LexiSurfaceCard(
            theme = currentTheme,
            translucent = true,
            cornerRadius = 22.dp,
            elevation = tokens.elevationCard,
            contentPadding = 16.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selectedTrack.title} • ${selectedTrack.artistOrSource}",
                        fontFamily = LexiFonts.Mono,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent
                    )
                    if (selectedTrack.audioUri != null) {
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = colors.accent.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = "ÁUDIO REAL",
                                fontFamily = LexiFonts.Mono,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    selectedTrack.tokens.forEach { token ->
                        val isActive = elapsedSec >= token.t && elapsedSec < token.t + 1.1f
                        val displayWord = if (clozeMode && token.blank) "______" else token.w
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            border = if (isActive) BorderStroke(1.dp, colors.accent) else null,
                            color = when {
                                isActive -> colors.accent
                                token.blank -> colors.accentSoft
                                else -> colors.surface
                            },
                            modifier = Modifier.bouncingClickable {
                                // Pular áudio para o timestamp e capturar para o SRS (RF-60)
                                elapsedSec = token.t.toFloat()
                                mediaPlayer?.seekTo((token.t * 1000).toInt())
                                val cleanWord = token.w.trim(',', '.', '!', '?', ';', ':')
                                if (cleanWord.isNotBlank()) {
                                    // PL3: antes só publicava o evento; agora grava de fato o lema no SRS.
                                    bridge.onExtractLemmas(selectedTrack.title, listOf(cleanWord))
                                    bridge.publishEvent(
                                        LexiPluginEvent.OnVaultSyncRequested("SRS_CAPTURED_WORD", 1)
                                    )
                                    feedback = "Palavra '$cleanWord' adicionada ao SRS!"
                                }
                            }
                        ) {
                            Text(
                                text = displayWord,
                                fontFamily = LexiFonts.Reading,
                                style = MaterialTheme.typography.chatBody,
                                fontWeight = if (isActive || token.blank) FontWeight.Bold else FontWeight.Normal,
                                color = if (isActive) (if (currentTheme.isDark) colors.background else Color.White) else colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { (elapsedSec / maxSec).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.accent,
                    trackColor = colors.border
                )
                Text(
                    text = String.format(java.util.Locale.ROOT, "%.1fs / %.1fs", elapsedSec, maxSec),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = LexiFonts.Mono,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colors.textSecondary
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LexiActionButton(
                text = if (isPlaying) "Pausar" else "Reproduzir",
                icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                onClick = {
                    val nextPlay = !isPlaying
                    val player = mediaPlayer
                    if (player != null) {
                        val playResult = AppErrorReporter.runCatchingReported(
                            domain = ErrorDomain.PLUGIN_WORKSPACE,
                            code = "ERR-PLUGIN-LYRIC-PLAYBACK",
                            operation = "LyricWordSyncWorkspace.togglePlayback",
                            userMessage = "Erro ao reproduzir áudio local."
                        ) {
                            if (nextPlay) player.start() else player.pause()
                        }
                        if (playResult.isSuccess) {
                            isPlaying = nextPlay
                            LexiHaptics.perform(view, HapticStyle.SELECTION, hapticsEnabled)
                        } else {
                            isPlaying = false
                            LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                            feedback = "Falha na reprodução do áudio local."
                        }
                    } else {
                        isPlaying = nextPlay
                        LexiHaptics.perform(view, HapticStyle.SELECTION, hapticsEnabled)
                        if (nextPlay) {
                            val fullLine = selectedTrack.tokens.joinToString(" ") { it.w }
                            bridge.onSpeakText(fullLine)
                        } else {
                            bridge.onSpeakText("")
                        }
                    }
                },
                theme = currentTheme,
                emphasis = ActionEmphasis.PRIMARY,
                compact = true,
                modifier = Modifier
                    .weight(1f)
                    .intentPrefetch(key = selectedTrack.id) {
                        if (mediaPlayer == null && !isPlaying) {
                            val fullLine = selectedTrack.tokens.joinToString(" ") { it.w }
                            bridge.onPrefetchAudio(fullLine)
                        }
                    }
                    .testTag("button_lyric_play_pause")
            )

            LexiActionButton(
                text = if (clozeMode) "Modo Cloze" else "Revelar",
                icon = if (clozeMode) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                onClick = { clozeMode = !clozeMode },
                theme = currentTheme,
                emphasis = ActionEmphasis.SECONDARY,
                compact = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("button_toggle_auditory_cloze")
            )
        }

        if (clozeMode && targetBlankToken != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = clozeInput,
                    onValueChange = { clozeInput = it },
                    label = { Text("Complete a lacuna auditiva", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                LexiActionButton(
                    text = "Verificar",
                    onClick = {
                        val expected = targetBlankToken.w.trim().trim(',', '.', '!', '?')
                        val typed = clozeInput.trim().trim(',', '.', '!', '?')
                        if (typed.equals(expected, ignoreCase = true)) {
                            feedback = "Correto: '$expected'! Retenção 3+2 avançada."
                            bridge.lemmas.firstOrNull()?.let { bridge.onAdvanceRetention(it.id) }
                            clozeInput = ""
                        } else {
                            feedback = "Esperado: '$expected'. Ouça o ritmo novamente!"
                        }
                    },
                    theme = currentTheme,
                    emphasis = ActionEmphasis.SECONDARY,
                    compact = true,
                    enabled = clozeInput.isNotBlank()
                )
            }
        }

        feedback?.let { msg ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = colors.accentSoft,
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f))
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
}
