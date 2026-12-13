package com.example.ui.ajustes

import com.example.ui.theme.onColorFor
import android.content.Context
import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.tts.HybridTtsRouter
import com.example.core.tts.OnlineTtsProvider
import com.example.core.tts.PiperInstallState
import com.example.core.tts.TtsMode
import com.example.core.tts.TtsSettings
import com.example.core.tts.TtsSettingsRepository
import com.example.core.tts.TtsState
import com.example.core.tts.VoiceCatalog
import com.example.core.tts.engines.SherpaOnnxReflectiveRuntime
import com.example.data.analytics.lexiClarityMask
import com.example.model.ThemeColors
import com.example.model.ThemeConfig
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiGlassModalContainer
import com.example.ui.components.LexiPillBadge
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import java.util.Locale
import androidx.compose.material3.MaterialTheme
import com.example.ui.theme.chipLabel
import com.example.ui.theme.chatBody

@Composable
fun VoiceBasicSettingsCard(
    context: Context,
    currentTheme: ThemeConfig,
    router: HybridTtsRouter?,
    activeStudyLocale: String,
    onOpenVoiceAdvanced: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeRouter = router ?: remember(context) { HybridTtsRouter(context.applicationContext) }
    val settings by activeRouter.settings.collectAsState()
    val state by activeRouter.state.collectAsState()
    val colors = currentTheme.colors
    var cloudSectionExpanded by remember { mutableStateOf(false) }
    var voicePickerOpen by remember { mutableStateOf(false) }

    val availableVoices = remember(settings.onlineProvider, activeStudyLocale) {
        VoiceCatalog.voicesFor(settings.onlineProvider, activeStudyLocale)
    }
    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.textSecondary
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        VoiceBasicSettingsCardContent(
            context = context,
            currentTheme = currentTheme,
            settings = settings,
            state = state,
            activeStudyLocale = activeStudyLocale,
            onSelectMode = { activeRouter.setMode(it) },
            onSpeedChange = { activeRouter.setSpeed(it) },
            onDownloadPiper = { activeRouter.startPiperDownload(activeStudyLocale) },
            onRemovePiper = { activeRouter.removePiperModel(activeStudyLocale) },
            onTestVoice = { activeRouter.testVoice(activeStudyLocale) },
            onStopVoice = { activeRouter.stopAll() },
            onOpenVoiceAdvanced = {
                cloudSectionExpanded = !cloudSectionExpanded
                onOpenVoiceAdvanced()
            },
            onOpenVoicePicker = { voicePickerOpen = true },
            onClearCache = { activeRouter.clearCache() },
            cloudExpanded = cloudSectionExpanded
        )

        if (cloudSectionExpanded) {
            VoiceCloudAdvancedCard(
                context = context,
                currentTheme = currentTheme,
                colors = colors,
                primaryColor = colors.accent,
                mutedColor = colors.textSecondary,
                textFieldColors = textFieldColors,
                router = activeRouter,
                activeStudyLocale = activeStudyLocale
            )
        }
    }

    if (voicePickerOpen) {
        Dialog(
            onDismissRequest = { voicePickerOpen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            LexiGlassModalContainer(
                theme = currentTheme,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp)
                    .testTag("tts_voice_picker_dialog")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Escolher voz (${VoiceCatalog.normalizeLocaleTag(activeStudyLocale)})",
                        fontFamily = LexiFonts.Ui,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    availableVoices.forEach { voice ->
                        val selected = settings.voiceId == voice.id
                        Surface(
                            color = if (selected) colors.accentSoft else colors.surface,
                            shape = RoundedCornerShape(LocalLexiTokens.current.radiusSmall),
                            border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .bouncingClickable {
                                    activeRouter.setVoiceId(voice.id)
                                    voicePickerOpen = false
                                }
                                .testTag("tts_voice_option_${voice.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = voice.label,
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) colors.accent else colors.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        activeRouter.setVoiceId(voice.id)
                                        activeRouter.testVoice(activeStudyLocale)
                                    },
                                    modifier = Modifier.testTag("tts_voice_preview_${voice.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "Ouvir ${voice.label}",
                                        tint = colors.accent
                                    )
                                }
                            }
                        }
                    }
                    LexiActionButton(
                        text = "Fechar",
                        outlined = true,
                        onClick = { voicePickerOpen = false },
                        theme = currentTheme,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceBasicSettingsCardContent(
    context: Context,
    currentTheme: ThemeConfig,
    settings: TtsSettings,
    state: TtsState,
    activeStudyLocale: String,
    onSelectMode: (TtsMode) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onDownloadPiper: () -> Unit,
    onRemovePiper: () -> Unit,
    onTestVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onOpenVoiceAdvanced: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenVoicePicker: (() -> Unit)? = null,
    onClearCache: (() -> Unit)? = null,
    cloudExpanded: Boolean = false
) {
    val tokens = LocalLexiTokens.current
    val colors = currentTheme.colors
    val mutedColor = colors.textSecondary
    val piperSpec = remember(activeStudyLocale) {
        VoiceCatalog.piperModelForLocale(activeStudyLocale)
    }
    val piperState = state.piperStates[piperSpec.id] ?: PiperInstallState.NotInstalled
    val isPiperRuntimeAvailable = remember { SherpaOnnxReflectiveRuntime.isAvailable() }

    LexiSurfaceCard(
        theme = currentTheme,
        modifier = modifier.testTag("voice_settings_basic_card"),
        translucent = true,
        cornerRadius = tokens.radiusMedium,
        contentPadding = 16.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = colors.accent
                    )
                    Column {
                        Text(
                            text = "Voz & Leitura Híbrida",
                            fontFamily = LexiFonts.Ui,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.chatBody,
                            color = colors.textPrimary
                        )
                        val hasProxy = TtsSettingsRepository.normalizeProxyEndpoint(settings.proxyBaseUrl).isNotBlank()
                        val subtitleLabel = when {
                            settings.mode == TtsMode.OFFLINE_ONLY ->
                                "Offline (Piper / Android TTS) • ${VoiceCatalog.normalizeLocaleTag(activeStudyLocale)}"
                            !hasProxy && settings.onlineProvider == OnlineTtsProvider.EDGE_FREE ->
                                "Voz Neural Gratuita (Padrão) • ${VoiceCatalog.normalizeLocaleTag(activeStudyLocale)}"
                            !hasProxy && settings.onlineProvider != OnlineTtsProvider.GEMINI ->
                                "Android TTS / Offline (sem proxy) • ${VoiceCatalog.normalizeLocaleTag(activeStudyLocale)}"
                            !hasProxy && settings.onlineProvider == OnlineTtsProvider.GEMINI ->
                                "Gemini TTS / Fallback Offline • ${VoiceCatalog.normalizeLocaleTag(activeStudyLocale)}"
                            else ->
                                "${settings.onlineProvider.displayName} • ${VoiceCatalog.normalizeLocaleTag(activeStudyLocale)}"
                        }
                        Text(
                            text = subtitleLabel,
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                LexiPillBadge(
                    text = if (state.isSpeaking) state.activeLayer.label else "Híbrido",
                    containerColor = if (state.isSpeaking) colors.successSoft else colors.accentSoft,
                    contentColor = if (state.isSpeaking) colors.success else colors.accent
                )
            }

            // Modo de Voz: Automático (Online -> Offline) | Sempre Offline | Apenas Online
            Text(
                text = "Modo de Voz",
                fontFamily = LexiFonts.Ui,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val modes = listOf(
                    Triple(TtsMode.AUTO_HYBRID, "Automático", "tts_mode_auto"),
                    Triple(TtsMode.OFFLINE_ONLY, "Sempre Offline", "tts_mode_offline"),
                    Triple(TtsMode.ONLINE_ONLY, "Apenas Online", "tts_mode_online")
                )
                modes.forEach { (mode, label, tag) ->
                    val selected = settings.mode == mode
                    VoiceSelectableChip(
                        label = label,
                        theme = currentTheme,
                        selected = selected,
                        onClick = { onSelectMode(mode) },
                        modifier = Modifier.testTag(tag)
                    )
                }
            }

            // Slider de Velocidade (0.8x a 1.5x)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Velocidade da fala",
                    fontFamily = LexiFonts.Ui,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = String.format(Locale.US, "%.2fx", settings.speed),
                    fontFamily = LexiFonts.Mono,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accent,
                    modifier = Modifier.testTag("tts_speed_value")
                )
            }
            Slider(
                value = settings.speed.coerceIn(0.8f, 1.5f),
                onValueChange = onSpeedChange,
                valueRange = 0.8f..1.5f,
                steps = 6,
                colors = SliderDefaults.colors(
                    thumbColor = colors.accent,
                    activeTrackColor = colors.accent,
                    inactiveTrackColor = colors.border
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = tokens.touchTargetMin)
                    .testTag("tts_speed_slider")
            )

            // Voz Offline Neural (Piper VITS ~60 MB) — exibida apenas quando o runtime Sherpa-ONNX está empacotado (E59 / RF-188)
            if (isPiperRuntimeAvailable) {
                Surface(
                    color = colors.surface,
                    shape = RoundedCornerShape(tokens.radiusSmall),
                    border = BorderStroke(1.dp, colors.border),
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Voz Offline (${piperSpec.displayName})",
                                    fontFamily = LexiFonts.Ui,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.chipLabel,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = when (piperState) {
                                        is PiperInstallState.Installed ->
                                            "Instalado (${String.format(Locale.US, "%.1f", piperState.sizeBytes / (1024f * 1024f))} MB) • TTL 60s RAM"
                                        is PiperInstallState.Downloading ->
                                            "Baixando pacote neural: ${piperState.progressPercent}%"
                                        is PiperInstallState.Error ->
                                            "Erro: ${piperState.message}"
                                        PiperInstallState.NotInstalled ->
                                            "~${piperSpec.approxSizeMb} MB • fallback automático sem rede"
                                    },
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = mutedColor
                                )
                            }
                            when (piperState) {
                                is PiperInstallState.Installed -> {
                                    LexiActionButton(
                                        text = "Remover",
                                        icon = Icons.Filled.Delete,
                                        onClick = onRemovePiper,
                                        theme = currentTheme,
                                        outlined = true,
                                        contentColor = colors.warning,
                                        modifier = Modifier.testTag("tts_piper_remove_btn")
                                    )
                                }
                                is PiperInstallState.Downloading -> {
                                    LexiPillBadge(
                                        text = "${piperState.progressPercent}%",
                                        containerColor = colors.accentSoft,
                                        contentColor = colors.accent
                                    )
                                }
                                else -> {
                                    LexiActionButton(
                                        text = "Baixar",
                                        icon = Icons.Filled.FileDownload,
                                        onClick = onDownloadPiper,
                                        theme = currentTheme,
                                        outlined = true,
                                        contentColor = colors.accent,
                                        modifier = Modifier.testTag("tts_piper_download_btn")
                                    )
                                }
                            }
                        }
                        if (piperState is PiperInstallState.Downloading) {
                            LinearProgressIndicator(
                                progress = { (piperState.progressPercent / 100f).coerceIn(0f, 1f) },
                                color = colors.accent,
                                trackColor = colors.border,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            val cacheMb = remember(state.cacheSizeBytes) {
                String.format(Locale.US, "%.1f", state.cacheSizeBytes / (1024f * 1024f))
            }
            val selectedVoiceLabel = remember(settings.onlineProvider, settings.voiceId, activeStudyLocale) {
                VoiceCatalog.voicesFor(settings.onlineProvider, activeStudyLocale)
                    .firstOrNull { it.id == settings.voiceId }
                    ?.label
                    ?: settings.voiceId.ifBlank { "Voz padrão do dispositivo" }
            }

            if (onOpenVoicePicker != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .bouncingClickable { onOpenVoicePicker() }
                        .testTag("tts_open_voice_picker_btn"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Voz ativa",
                            fontFamily = LexiFonts.Ui,
                            fontWeight = FontWeight.Medium,
                            style = MaterialTheme.typography.chatBody,
                            color = colors.textPrimary
                        )
                        Text(
                            text = selectedVoiceLabel,
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.chipLabel,
                            maxLines = 2,
                            color = mutedColor
                        )
                    }
                    Text(
                        text = "Escolher",
                        fontFamily = LexiFonts.Ui,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.chipLabel,
                        color = colors.accent
                    )
                }
                HorizontalDivider(color = colors.border.copy(alpha = 0.4f), thickness = 0.5.dp)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LexiActionButton(
                    text = if (state.isSpeaking) "Parar Voz" else "Ouvir exemplo",
                    icon = Icons.Filled.GraphicEq,
                    onClick = {
                        if (state.isSpeaking) onStopVoice() else onTestVoice()
                    },
                    theme = currentTheme,
                    outlined = !state.isSpeaking,
                    containerColor = if (state.isSpeaking) colors.warning else colors.accent,
                    contentColor = if (state.isSpeaking) onColorFor(colors.warning) else colors.accent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tts_test_voice_btn")
                )
                LexiActionButton(
                    text = "Nuvem e proxy",
                    icon = if (cloudExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    onClick = onOpenVoiceAdvanced,
                    theme = currentTheme,
                    outlined = true,
                    contentColor = colors.textPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tts_open_cloud_advanced_btn")
                )
            }

            if (onClearCache != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cache de áudio offline",
                            fontFamily = LexiFonts.Ui,
                            fontWeight = FontWeight.Medium,
                            style = MaterialTheme.typography.chatBody,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "$cacheMb / 50 MB",
                            fontFamily = LexiFonts.Mono,
                            style = MaterialTheme.typography.chipLabel,
                            color = mutedColor
                        )
                    }
                    LexiActionButton(
                        text = "Limpar",
                        icon = Icons.Filled.Delete,
                        outlined = true,
                        contentColor = mutedColor,
                        onClick = onClearCache,
                        theme = currentTheme,
                        modifier = Modifier.testTag("tts_clear_cache_summary_btn")
                    )
                }
            }

            state.lastError?.takeIf { it.isNotBlank() }?.let { err ->
                Text(
                    text = err,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.warning
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceCloudAdvancedCard(
    context: Context,
    currentTheme: ThemeConfig,
    colors: ThemeColors,
    primaryColor: Color,
    mutedColor: Color,
    textFieldColors: TextFieldColors,
    router: HybridTtsRouter?,
    activeStudyLocale: String = com.example.core.language.NativeLanguage.BCP47_CODE,
    modifier: Modifier = Modifier
) {
    val activeRouter = router ?: remember(context) { HybridTtsRouter(context.applicationContext) }
    val settings by activeRouter.settings.collectAsState()
    val state by activeRouter.state.collectAsState()

    var proxyUrlInput by remember(settings.proxyBaseUrl) { mutableStateOf(settings.proxyBaseUrl) }
    var proxyTokenInput by remember(settings.proxyAuthToken) { mutableStateOf(settings.proxyAuthToken) }
    var stylePromptInput by remember(settings.geminiStylePrompt) { mutableStateOf(settings.geminiStylePrompt) }
    var showToken by remember { mutableStateOf(false) }
    var proxyError by remember { mutableStateOf<String?>(null) }

    val tokens = LocalLexiTokens.current
    val availableVoices = remember(settings.onlineProvider, activeStudyLocale) {
        VoiceCatalog.voicesFor(settings.onlineProvider, activeStudyLocale)
    }
    val cacheMb = remember(state.cacheSizeBytes) {
        String.format(Locale.US, "%.2f MB", state.cacheSizeBytes / (1024f * 1024f))
    }

    LexiSurfaceCard(
        theme = currentTheme,
        modifier = modifier.testTag("voice_cloud_advanced_card"),
        translucent = true,
        cornerRadius = tokens.radiusMedium,
        contentPadding = 16.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Voz na Nuvem (TTS Híbrido)",
                        fontFamily = LexiFonts.Ui,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.chatBody,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Proxy único POST /api/tts • Cache LRU: $cacheMb / 50 MB",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedColor
                    )
                }
                LexiPillBadge(
                    text = if (state.isPiperLoadedInRam) "Piper RAM" else "Otimizado",
                    containerColor = colors.accentSoft,
                    contentColor = primaryColor
                )
            }

            Text(
                text = "Provedor Online",
                fontFamily = LexiFonts.Ui,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OnlineTtsProvider.entries.forEach { provider ->
                    VoiceSelectableChip(
                        label = provider.displayName,
                        theme = currentTheme,
                        selected = settings.onlineProvider == provider,
                        onClick = { activeRouter.setOnlineProvider(provider, activeStudyLocale) },
                        modifier = Modifier.testTag("tts_provider_${provider.wireId}")
                    )
                }
            }

            Text(
                text = "Voz Selecionada (${VoiceCatalog.normalizeLocaleTag(activeStudyLocale)})",
                fontFamily = LexiFonts.Ui,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availableVoices.forEach { voice ->
                    VoiceSelectableChip(
                        label = voice.label,
                        theme = currentTheme,
                        selected = settings.voiceId == voice.id,
                        onClick = { activeRouter.setVoiceId(voice.id) },
                        modifier = Modifier.testTag("tts_voice_${voice.id}")
                    )
                }
            }

            if (settings.onlineProvider == OnlineTtsProvider.GEMINI) {
                OutlinedTextField(
                    value = stylePromptInput,
                    onValueChange = {
                        stylePromptInput = it
                        activeRouter.setGeminiStylePrompt(it)
                    },
                    label = { Text("Style Prompt (Gemini Native TTS)") },
                    placeholder = { Text("Ex.: Fale de forma clara, calma e didática") },
                    singleLine = true,
                    colors = textFieldColors,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tts_gemini_style_prompt_field")
                )
            }

            OutlinedTextField(
                value = proxyUrlInput,
                onValueChange = {
                    proxyUrlInput = it
                    proxyError = null
                },
                label = { Text("URL do Backend Proxy (POST /api/tts)") },
                placeholder = { Text("https://seu-backend.com (ou http://10.0.2.2:8000)") },
                singleLine = true,
                isError = proxyError != null,
                colors = textFieldColors,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .lexiClarityMask()
                    .testTag("tts_proxy_url_field")
            )

            OutlinedTextField(
                value = proxyTokenInput,
                onValueChange = { proxyTokenInput = it },
                label = { Text("Bearer Token do Proxy (opcional • SecretCipher)") },
                singleLine = true,
                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showToken = !showToken }) {
                        Icon(
                            imageVector = if (showToken) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = null,
                            tint = mutedColor
                        )
                    }
                },
                colors = textFieldColors,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .lexiClarityMask()
                    .testTag("tts_proxy_token_field")
            )

            proxyError?.let { err ->
                Text(
                    text = err,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.warning
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LexiActionButton(
                    text = "Salvar Proxy TTS",
                    icon = Icons.Filled.Save,
                    onClick = {
                        if (!TtsSettingsRepository.isValidProxyUrl(proxyUrlInput)) {
                            proxyError = "Use URL segura https:// (ou loopback local)."
                        } else {
                            activeRouter.setProxyConfig(proxyUrlInput, proxyTokenInput)
                            Toast.makeText(context, "Configurações de TTS salvas!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    theme = currentTheme,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tts_save_proxy_btn")
                )
                LexiActionButton(
                    text = "Testar",
                    icon = Icons.Filled.GraphicEq,
                    onClick = { activeRouter.testVoice(activeStudyLocale) },
                    theme = currentTheme,
                    outlined = true,
                    contentColor = primaryColor,
                    modifier = Modifier.testTag("tts_advanced_test_voice_btn")
                )
            }

            state.lastError?.takeIf { it.isNotBlank() }?.let { err ->
                Text(
                    text = err,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.warning
                )
            }

            LexiActionButton(
                text = "Limpar Cache de Áudio ($cacheMb)",
                icon = Icons.Filled.Delete,
                onClick = {
                    activeRouter.clearCache()
                    Toast.makeText(context, "Cache TTS limpo!", Toast.LENGTH_SHORT).show()
                },
                theme = currentTheme,
                outlined = true,
                contentColor = mutedColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tts_clear_cache_btn")
            )
        }
    }
}


@Composable
private fun VoiceSelectableChip(
    label: String,
    theme: ThemeConfig,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLexiTokens.current
    val colors = theme.colors
    Box(
        modifier = modifier
            .heightIn(min = tokens.touchTargetMin)
            .semantics {
                this.role = Role.Button
                this.selected = selected
            }
            .bouncingClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.heightIn(min = tokens.visualChipHeight),
            shape = RoundedCornerShape(tokens.radiusPill),
            color = if (selected) colors.accentSoft else tokens.surfaceTranslucent,
            border = BorderStroke(
                width = if (selected) 1.dp else tokens.borderHairline,
                color = if (selected) colors.accent else colors.border.copy(alpha = 0.65f)
            )
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) colors.accent else colors.textPrimary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
