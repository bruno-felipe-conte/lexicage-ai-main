package com.example.ui.ajustes

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLanguage
import com.example.data.analytics.ClarityAnalyticsManager
import com.example.data.analytics.lexiClarityMask
import com.example.data.cache.LemmaCacheManager
import com.example.data.diagnostics.ApiHealthDiagnostic
import com.example.data.diagnostics.ApiHealthReport
import com.example.data.diagnostics.DiagnosisVerdict
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.data.llm.NativeLlmManager
import com.example.data.llm.OpenAiCompatLlmBackend
import com.example.model.ThemeColors
import com.example.model.ThemeConfig
import com.example.core.tts.HybridTtsRouter
import com.example.ui.AdvancedSettingsSection
import com.example.ui.components.DiagnosticsCenterSection
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiPillBadge
import com.example.ui.components.LexiSegmentedControl
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.components.LexicalParetoRechartsDashboard
import com.example.ui.components.NativeLlmCatalogCard
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import com.example.ui.theme.chipLabel
import com.example.ui.theme.chatBody

@Immutable
internal data class ProviderOption(
    val provider: LLMProvider,
    val title: String,
    val badge: String,
    val subtitle: String
)

/**
 * Tela cheia "Avançado" em Foco Total (ADR 0028 / RF-67).
 * Exibe barra superior minimalista (apenas seta <- + titulo "Avancado"),
 * 3 abas internas compactas e 100% dos controles tecnicos preservados.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvancedSettingsScreen(
    currentTheme: ThemeConfig,
    currentLanguage: AppLanguage,
    llmConfig: LLMConfig,
    availableGeminiModels: List<String>,
    consolidatedCount: Int,
    masteredCount: Int,
    selectedSection: AdvancedSettingsSection,
    onSelectSection: (AdvancedSettingsSection) -> Unit,
    onBack: () -> Unit,
    onUpdateLlmProvider: (LLMProvider) -> Unit,
    onSelectGeminiModel: (String) -> Unit,
    onRefreshGeminiModels: () -> Unit,
    onUpdateCustomLlm: (String, String, String, List<String>) -> Unit,
    onUpdateOllama: (String, String) -> Unit,
    onToggleOllamaEnabled: (Boolean) -> Unit,
    onToggleAllowCloudFallbackInNative: (Boolean) -> Unit,
    onToggleTwoPhaseStreaming: (Boolean) -> Unit,
    onToggleNativeLanguageRegen: (Boolean) -> Unit = {},
    onExportJson: () -> String,
    onExportAnki: () -> String,
    onRequestResetDialog: () -> Unit,
    nativeLlmManager: NativeLlmManager,
    cacheManager: LemmaCacheManager,
    hybridTtsRouter: HybridTtsRouter? = null,
    activeStudyLocale: String = com.example.core.language.NativeLanguage.BCP47_CODE,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalLexiTokens.current
    val colors = currentTheme.colors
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

    val hfTokenSaved by nativeLlmManager.hfToken.collectAsState()
    var dadosSubSegment by rememberSaveable { mutableIntStateOf(0) }

    val scrollState = rememberScrollState()
    LaunchedEffect(selectedSection, dadosSubSegment) {
        scrollState.scrollTo(0)
    }

    val density = LocalDensity.current
    val view = LocalView.current
    var outerBottomPx by remember { mutableIntStateOf(0) }
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val imeOverlapDp = remember(imeBottomPx, outerBottomPx, view.rootView.height) {
        if (imeBottomPx <= 0 || outerBottomPx <= 0) {
            0.dp
        } else {
            val keyboardTopPx = view.rootView.height - imeBottomPx
            val overlapPx = (outerBottomPx - keyboardTopPx).coerceAtLeast(0)
            with(density) { overlapPx.toDp() }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .onGloballyPositioned { coords ->
                val bottom = coords.boundsInRoot().bottom.toInt()
                if (bottom > 0 && bottom != outerBottomPx) {
                    outerBottomPx = bottom
                }
            }
            .padding(bottom = imeOverlapDp)
    ) {
        // Topo fixo minimalista: apenas seta <- (>= 48x48dp) + titulo discreto "Avancado"
        Surface(
            color = colors.surface,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("advanced_settings_top_bar")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("advanced_settings_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            tint = colors.textPrimary
                        )
                    }
                    Text(
                        text = "Avançado",
                        fontFamily = LexiFonts.Reading,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.border)
                )
            }
        }

        val sectionItems = remember {
            listOf(
                "☁️ IA & Provedores" to "ajustes_segment_0",
                "📱 Modelos Offline" to "ajustes_segment_1",
                "🗄️ Dados & Diagnóstico" to "ajustes_segment_2",
                com.example.data.I18n.tOr("advanced_segment_voice", "🔊 Voz") to "ajustes_segment_3"
            )
        }

        LexiSegmentedControl(
            items = sectionItems,
            selectedIndex = selectedSection.tabIndex,
            onSelect = { idx -> onSelectSection(AdvancedSettingsSection.fromTabIndex(idx)) },
            theme = currentTheme,
            scrollable = true,
            translucent = false,
            equalWidthWhenScrollable = false,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (selectedSection) {
                AdvancedSettingsSection.AI_PROVIDERS -> {
                    AiProvidersAdvancedSection(
                        context = context,
                        currentTheme = currentTheme,
                        colors = colors,
                        primaryColor = primaryColor,
                        mutedColor = mutedColor,
                        llmConfig = llmConfig,
                        availableGeminiModels = availableGeminiModels,
                        hfTokenSaved = hfTokenSaved,
                        textFieldColors = textFieldColors,
                        onUpdateLlmProvider = onUpdateLlmProvider,
                        onSelectGeminiModel = onSelectGeminiModel,
                        onRefreshGeminiModels = onRefreshGeminiModels,
                        onUpdateCustomLlm = onUpdateCustomLlm,
                        onUpdateOllama = onUpdateOllama,
                        onToggleOllamaEnabled = onToggleOllamaEnabled,
                        onToggleAllowCloudFallbackInNative = onToggleAllowCloudFallbackInNative,
                        onToggleNativeLanguageRegen = onToggleNativeLanguageRegen,
                        onOpenOfflineCatalog = { onSelectSection(AdvancedSettingsSection.OFFLINE_MODELS) }
                    )
                }

                AdvancedSettingsSection.OFFLINE_MODELS -> {
                    OfflineModelsAdvancedSection(
                        context = context,
                        currentTheme = currentTheme,
                        colors = colors,
                        primaryColor = primaryColor,
                        hfTokenSaved = hfTokenSaved,
                        textFieldColors = textFieldColors,
                        nativeLlmManager = nativeLlmManager
                    )
                }

                AdvancedSettingsSection.DATA_DIAGNOSTICS -> {
                    DataDiagnosticsAdvancedSection(
                        context = context,
                        currentTheme = currentTheme,
                        colors = colors,
                        primaryColor = primaryColor,
                        mutedColor = mutedColor,
                        llmConfig = llmConfig,
                        consolidatedCount = consolidatedCount,
                        masteredCount = masteredCount,
                        dadosSubSegment = dadosSubSegment,
                        onSelectDadosSubSegment = { dadosSubSegment = it },
                        cacheManager = cacheManager,
                        onExportAnki = onExportAnki,
                        onExportJson = onExportJson,
                        onRequestResetDialog = onRequestResetDialog,
                        onToggleTwoPhaseStreaming = onToggleTwoPhaseStreaming
                    )
                }

                // P14: "voz avançada" tem seção própria (antes abria IA & Provedores).
                AdvancedSettingsSection.VOICE -> {
                    VoiceCloudAdvancedCard(
                        context = context,
                        currentTheme = currentTheme,
                        colors = colors,
                        primaryColor = primaryColor,
                        mutedColor = mutedColor,
                        textFieldColors = textFieldColors,
                        router = hybridTtsRouter,
                        activeStudyLocale = activeStudyLocale
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiProvidersAdvancedSection(
    context: Context,
    currentTheme: ThemeConfig,
    colors: ThemeColors,
    primaryColor: Color,
    mutedColor: Color,
    llmConfig: LLMConfig,
    availableGeminiModels: List<String>,
    hfTokenSaved: String,
    textFieldColors: androidx.compose.material3.TextFieldColors,
    onUpdateLlmProvider: (LLMProvider) -> Unit,
    onSelectGeminiModel: (String) -> Unit,
    onRefreshGeminiModels: () -> Unit,
    onUpdateCustomLlm: (String, String, String, List<String>) -> Unit,
    onUpdateOllama: (String, String) -> Unit,
    onToggleOllamaEnabled: (Boolean) -> Unit,
    onToggleAllowCloudFallbackInNative: (Boolean) -> Unit,
    onToggleNativeLanguageRegen: (Boolean) -> Unit = {},
    onOpenOfflineCatalog: () -> Unit
) {
    val tokens = LocalLexiTokens.current
    val healthScope = rememberCoroutineScope()
    var isRunningHealthCheck by remember { mutableStateOf(false) }
    var healthReport by remember { mutableStateOf<ApiHealthReport?>(null) }

    var customBaseUrlInput by remember(llmConfig.customBaseUrl) { mutableStateOf(llmConfig.customBaseUrl) }
    var customApiKeyInput by remember(llmConfig.customApiKey) { mutableStateOf(llmConfig.customApiKey) }
    var customModelInput by remember(llmConfig.customPrimaryModel) { mutableStateOf(llmConfig.customPrimaryModel) }
    var showCustomApiKey by remember { mutableStateOf(false) }

    var ollamaBaseUrlInput by remember(llmConfig.ollamaBaseUrl) { mutableStateOf(llmConfig.ollamaBaseUrl) }
    var ollamaModelInput by remember(llmConfig.ollamaModel) { mutableStateOf(llmConfig.ollamaModel) }

    // Diagnostico 1-clique (E32)
    LexiSurfaceCard(
        theme = currentTheme,
        translucent = true,
        cornerRadius = tokens.radiusMedium,
        contentPadding = 16.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Diagnóstico de Conexão (API vs. App)",
                fontFamily = LexiFonts.Reading,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.chatBody,
                color = colors.textPrimary
            )
            Text(
                text = "Verifica em 1 clique se o provedor ativo está saudável ou retornando erro de rede/chave/modelo.",
                fontFamily = LexiFonts.Ui,
                style = MaterialTheme.typography.labelMedium,
                color = mutedColor
            )
            LexiActionButton(
                text = if (isRunningHealthCheck) {
                    "Testando API e App..."
                } else {
                    "🩺 Diagnosticar Conexão (API vs. App)"
                },
                enabled = !isRunningHealthCheck,
                onClick = {
                    isRunningHealthCheck = true
                    healthScope.launch {
                        healthReport = ApiHealthDiagnostic.runDiagnostic(
                            context = context,
                            config = llmConfig
                        )
                        isRunningHealthCheck = false
                    }
                },
                theme = currentTheme,
                outlined = true,
                contentColor = primaryColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_run_api_health_check")
            )

            healthReport?.let { report ->
                val isOk = report.verdict == DiagnosisVerdict.API_HEALTHY
                val isAppBug = report.verdict == DiagnosisVerdict.APP_PAYLOAD_OR_BUG
                val cardBg = when {
                    isOk -> colors.successSoft
                    isAppBug -> MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                    else -> colors.warningSoft
                }
                val cardAccent = when {
                    isOk -> colors.success
                    isAppBug -> MaterialTheme.colorScheme.error
                    else -> colors.warning
                }
                Surface(
                    color = cardBg,
                    shape = RoundedCornerShape(tokens.radiusSmall),
                    border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("api_health_verdict_card")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${report.verdict.badge} • ${report.providerLabel} (${report.latencyMs}ms)",
                            fontFamily = LexiFonts.Ui,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium,
                            color = cardAccent
                        )
                        Text(
                            text = "Causa: ${report.verdict.responsibilityLabel}",
                            fontFamily = LexiFonts.Ui,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textPrimary
                        )
                        Text(
                            text = report.humanSummary,
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelSmall,
                            lineHeight = 15.sp,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Modelo: ${report.modelLabel} • ${report.technicalDetail}",
                            fontFamily = LexiFonts.Mono,
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedColor
                        )
                    }
                }
            }
        }
    }

    // Provedor de IA card (4 opcoes)
    LexiSurfaceCard(
        theme = currentTheme,
        modifier = Modifier.testTag("llm_providers_card"),
        translucent = true,
        cornerRadius = tokens.radiusMedium,
        contentPadding = 16.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Provedor de Inteligência Artificial",
                fontFamily = LexiFonts.Reading,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.chatBody,
                color = colors.textPrimary
            )

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isCompact = maxWidth < 340.dp
                val providersList = remember {
                    listOf(
                        ProviderOption(
                            provider = LLMProvider.GEMINI,
                            title = "Google Gemini",
                            badge = "✨ Recomendado",
                            subtitle = "Cloud Flash/Pro"
                        ),
                        ProviderOption(
                            provider = LLMProvider.CUSTOM_API,
                            title = "OpenRouter / OpenCode / Groq",
                            badge = "⚡ OpenAI Comp.",
                            subtitle = "OpenCode, OpenRouter, Groq"
                        ),
                        ProviderOption(
                            provider = LLMProvider.OLLAMA,
                            title = "Ollama Local",
                            badge = "🦙 On-Device PC",
                            subtitle = "Llama 3, Mistral"
                        ),
                        ProviderOption(
                            provider = LLMProvider.NATIVE,
                            title = "Nativo Offline",
                            badge = "📱 Gemma3 / Qwen3",
                            subtitle = "LiteRT-LM / GGUF local"
                        )
                    )
                }

                if (isCompact) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        providersList.forEach { option ->
                            ProviderSelectCard(
                                option = option,
                                isSelected = llmConfig.provider == option.provider,
                                primaryColor = primaryColor,
                                colors = colors,
                                theme = currentTheme,
                                onSelect = { onUpdateLlmProvider(option.provider) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        providersList.chunked(2).forEach { rowOptions ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowOptions.forEach { option ->
                                    ProviderSelectCard(
                                        option = option,
                                        isSelected = llmConfig.provider == option.provider,
                                        primaryColor = primaryColor,
                                        colors = colors,
                                        theme = currentTheme,
                                        onSelect = { onUpdateLlmProvider(option.provider) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // S2 (LGPD art. 9): aviso inline de transferência a terceiros quando o provedor é em nuvem.
            if (com.example.data.privacy.PrivacyNotice.isCloudProvider(llmConfig)) {
                Text(
                    text = com.example.data.privacy.PrivacyNotice.CLOUD_INLINE_PT,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.chipLabel,
                    color = colors.textSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_cloud_privacy_notice")
                )
            }
        }
    }

    when (llmConfig.provider) {
        LLMProvider.GEMINI -> {
            var modelsMenuExpanded by remember { mutableStateOf(false) }
            val modelsToShow = availableGeminiModels.ifEmpty {
                listOf("gemini-2.5-flash", "gemini-2.5-pro")
            }
            LexiSurfaceCard(
                theme = currentTheme,
                translucent = true,
                cornerRadius = tokens.radiusMedium,
                contentPadding = 16.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Seleção Manual de Modelo Gemini",
                        fontFamily = LexiFonts.Reading,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.chatBody,
                        color = colors.textPrimary
                    )

                    LexiActionButton(
                        text = "Atualizar Modelos Disponíveis",
                        icon = Icons.Filled.Refresh,
                        onClick = onRefreshGeminiModels,
                        theme = currentTheme,
                        outlined = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("refresh_gemini_models_btn")
                    )

                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .bouncingClickable { modelsMenuExpanded = true },
                            shape = MaterialTheme.shapes.small,
                            color = colors.background.copy(alpha = if (currentTheme.isDark) 0.72f else 0.85f),
                            border = BorderStroke(1.dp, colors.border.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = llmConfig.geminiSelectedModel.ifBlank { com.example.data.llm.LlmModelDefaults.DEFAULT_GEMINI_MODEL },
                                    fontFamily = LexiFonts.Mono,
                                    style = MaterialTheme.typography.chipLabel,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textPrimary
                                )
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = mutedColor
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = modelsMenuExpanded,
                            onDismissRequest = { modelsMenuExpanded = false },
                            containerColor = colors.card,
                            border = BorderStroke(1.dp, colors.border),
                            shape = RoundedCornerShape(tokens.radiusSmall)
                        ) {
                            modelsToShow.forEach { modelName ->
                                val isSelectedModel = modelName.equals(
                                    llmConfig.geminiSelectedModel,
                                    ignoreCase = true
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = modelName,
                                            fontFamily = LexiFonts.Mono,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelectedModel) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelectedModel) primaryColor else colors.textPrimary
                                        )
                                    },
                                    modifier = Modifier.background(
                                        if (isSelectedModel) colors.accentSoft else colors.card
                                    ),
                                    onClick = {
                                        onSelectGeminiModel(modelName)
                                        modelsMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        LLMProvider.CUSTOM_API -> {
            LexiSurfaceCard(
                theme = currentTheme,
                modifier = Modifier.testTag("custom_api_card"),
                translucent = true,
                cornerRadius = tokens.radiusMedium,
                contentPadding = 16.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "OpenRouter / OpenCode / Groq (OpenAI v1)",
                            fontFamily = LexiFonts.Reading,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.chatBody,
                            color = colors.textPrimary
                        )
                    }

                    Text(
                        text = "Escolha um provedor em 1 toque (OpenCode, OpenRouter, Groq ou OpenAI), cole sua API Key e liste os modelos:",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.labelMedium,
                        color = mutedColor
                    )

                    val customApiScope = rememberCoroutineScope()
                    var customModelsDiscovered by remember { mutableStateOf<List<String>>(emptyList()) }
                    var isFetchingCustomModels by remember { mutableStateOf(false) }
                    var customModelsMenuExpanded by remember { mutableStateOf(false) }
                    var customFetchNotice by remember { mutableStateOf<String?>(null) }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LexiPresetChip(
                            label = "OpenCode",
                            theme = currentTheme,
                            onClick = {
                                customBaseUrlInput = OpenAiCompatLlmBackend.OPENCODE_BASE_URL
                                if (customModelInput.isBlank() ||
                                    customModelInput == "llama-3.3-70b-versatile" ||
                                    customModelInput == "gpt-4o-mini" ||
                                    customModelInput.startsWith("openrouter/")
                                ) {
                                    customModelInput = "big-pickle"
                                }
                                customModelsDiscovered = emptyList()
                                customModelsMenuExpanded = false
                                customFetchNotice = null
                            }
                        )
                        LexiPresetChip(
                            label = "OpenRouter",
                            theme = currentTheme,
                            onClick = {
                                customBaseUrlInput = OpenAiCompatLlmBackend.OPENROUTER_BASE_URL
                                if (customModelInput.isBlank() ||
                                    customModelInput == "llama-3.3-70b-versatile" ||
                                    customModelInput == "big-pickle"
                                ) {
                                    customModelInput = "openrouter/auto"
                                }
                                customModelsDiscovered = emptyList()
                                customModelsMenuExpanded = false
                                customFetchNotice = null
                            }
                        )
                        LexiPresetChip(
                            label = "Groq",
                            theme = currentTheme,
                            onClick = {
                                customBaseUrlInput = "https://api.groq.com/openai/v1"
                                customModelInput = "llama-3.3-70b-versatile"
                                customModelsDiscovered = emptyList()
                                customModelsMenuExpanded = false
                                customFetchNotice = null
                            }
                        )
                        LexiPresetChip(
                            label = "OpenAI",
                            theme = currentTheme,
                            onClick = {
                                customBaseUrlInput = "https://api.openai.com/v1"
                                customModelInput = "gpt-4o-mini"
                                customModelsDiscovered = emptyList()
                                customModelsMenuExpanded = false
                                customFetchNotice = null
                            }
                        )
                        LexiPresetChip(
                            label = "Hugging Face",
                            theme = currentTheme,
                            onClick = {
                                customBaseUrlInput = OpenAiCompatLlmBackend.HUGGINGFACE_BASE_URL
                                if (customModelInput.isBlank() ||
                                    customModelInput == "llama-3.3-70b-versatile" ||
                                    customModelInput == "big-pickle" ||
                                    customModelInput == "gpt-4o-mini" ||
                                    customModelInput.startsWith("openrouter/")
                                ) {
                                    customModelInput = "Qwen/Qwen2.5-7B-Instruct"
                                }
                                if (customApiKeyInput.isBlank() && hfTokenSaved.isNotBlank()) {
                                    customApiKeyInput = hfTokenSaved
                                }
                                customModelsDiscovered = emptyList()
                                customModelsMenuExpanded = false
                                customFetchNotice = null
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LexiActionButton(
                            text = "Chave OpenCode",
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://opencode.ai/console"))
                                    )
                                }
                            },
                            theme = currentTheme,
                            outlined = true,
                            contentColor = primaryColor,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_opencode_console_btn")
                        )
                        LexiActionButton(
                            text = "Chave OpenRouter",
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://openrouter.ai/keys"))
                                    )
                                }
                            },
                            theme = currentTheme,
                            outlined = true,
                            contentColor = primaryColor,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_openrouter_keys_btn")
                        )
                    }
                    LexiActionButton(
                        text = "Chave Hugging Face (hf_...)",
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://huggingface.co/settings/tokens"))
                                )
                            }
                        },
                        theme = currentTheme,
                        outlined = true,
                        contentColor = primaryColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("open_huggingface_tokens_btn")
                    )

                    OutlinedTextField(
                        value = customBaseUrlInput,
                        onValueChange = { customBaseUrlInput = it },
                        label = { Text("Base URL") },
                        placeholder = { Text("https://openrouter.ai/api/v1 ou https://opencode.ai/inference/openai/v1", style = MaterialTheme.typography.labelMedium) },
                        colors = textFieldColors,
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_api_base_url_input")
                    )

                    OutlinedTextField(
                        value = customApiKeyInput,
                        onValueChange = { customApiKeyInput = it },
                        label = { Text("API Key") },
                        placeholder = { Text("sk-or-..., oc_..., gsk_... ou sk-...", style = MaterialTheme.typography.labelMedium) },
                        visualTransformation = if (showCustomApiKey) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { showCustomApiKey = !showCustomApiKey },
                                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = if (showCustomApiKey) {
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
                            .lexiClarityMask()
                            .testTag("custom_api_key_input")
                    )

                    OutlinedTextField(
                        value = customModelInput,
                        onValueChange = { customModelInput = it },
                        label = { Text("Modelo Principal") },
                        placeholder = { Text("openrouter/auto ou llama-3.3-70b-versatile", style = MaterialTheme.typography.labelMedium) },
                        colors = textFieldColors,
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_api_model_input")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LexiPresetChip(
                            label = "openrouter/auto",
                            theme = currentTheme,
                            onClick = { customModelInput = "openrouter/auto" }
                        )
                        LexiPresetChip(
                            label = "openrouter/free",
                            theme = currentTheme,
                            onClick = { customModelInput = "openrouter/free" }
                        )
                        LexiPresetChip(
                            label = "Gemini 2.5 Flash (OR)",
                            theme = currentTheme,
                            onClick = { customModelInput = "google/gemini-2.5-flash" }
                        )
                        LexiPresetChip(
                            label = "Llama 3.3 70B",
                            theme = currentTheme,
                            onClick = { customModelInput = "llama-3.3-70b-versatile" }
                        )
                        LexiPresetChip(
                            label = "GPT-4o Mini",
                            theme = currentTheme,
                            onClick = { customModelInput = "gpt-4o-mini" }
                        )
                    }

                    Box(modifier = Modifier.fillMaxWidth()) {
                        LexiActionButton(
                            text = if (isFetchingCustomModels) {
                                "Buscando modelos..."
                            } else if (customModelsDiscovered.isNotEmpty()) {
                                "Escolher Modelo (${customModelsDiscovered.size} encontrados)"
                            } else {
                                "Listar Modelos da API"
                            },
                            icon = Icons.Filled.Refresh,
                            enabled = !isFetchingCustomModels,
                            onClick = {
                                if (customModelsDiscovered.isNotEmpty()) {
                                    customModelsMenuExpanded = true
                                } else {
                                    isFetchingCustomModels = true
                                    customFetchNotice = null
                                    customApiScope.launch {
                                        val res = OpenAiCompatLlmBackend.fetchAvailableModels(
                                            client = OkHttpClient(),
                                            baseUrl = customBaseUrlInput,
                                            apiKey = customApiKeyInput
                                        )
                                        isFetchingCustomModels = false
                                        res.onSuccess { list ->
                                            customModelsDiscovered = list
                                            customFetchNotice = "${list.size} modelos encontrados."
                                            if (list.isNotEmpty()) customModelsMenuExpanded = true
                                        }.onFailure { err ->
                                            customFetchNotice = err.message ?: "Falha ao listar modelos."
                                        }
                                    }
                                }
                            },
                            theme = currentTheme,
                            outlined = true,
                            contentColor = primaryColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_fetch_custom_models")
                        )
                        DropdownMenu(
                            expanded = customModelsMenuExpanded,
                            onDismissRequest = { customModelsMenuExpanded = false },
                            containerColor = colors.card,
                            border = BorderStroke(1.dp, colors.border),
                            shape = RoundedCornerShape(tokens.radiusSmall)
                        ) {
                            val prioritizedModels = remember(customModelsDiscovered, customModelInput) {
                                val priorityPrefixes = listOf(
                                    "openrouter/",
                                    "google/",
                                    "openai/",
                                    "anthropic/",
                                    "meta-llama/",
                                    "deepseek/",
                                    "qwen/"
                                )
                                val clean = customModelsDiscovered.filterNot {
                                    it.endsWith(":batch", ignoreCase = true)
                                }
                                val prioritized = clean.filter { id ->
                                    id.equals(customModelInput, ignoreCase = true) ||
                                        priorityPrefixes.any { prefix -> id.startsWith(prefix, ignoreCase = true) }
                                }
                                val remainder = clean.filterNot { it in prioritized }
                                (prioritized + remainder).take(150)
                            }
                            prioritizedModels.forEach { modelId ->
                                val selected = modelId.equals(customModelInput, ignoreCase = true)
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = modelId,
                                            fontFamily = LexiFonts.Mono,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selected) primaryColor else colors.textPrimary
                                        )
                                    },
                                    modifier = Modifier.background(
                                        if (selected) colors.accentSoft else colors.card
                                    ),
                                    onClick = {
                                        customModelInput = modelId
                                        customModelsMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    customFetchNotice?.let { notice ->
                        Text(
                            text = notice,
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedColor
                        )
                    }

                    LexiActionButton(
                        text = "Salvar Provedor Customizado",
                        icon = Icons.Filled.Save,
                        onClick = {
                            onUpdateCustomLlm(
                                customBaseUrlInput.trim(),
                                customApiKeyInput.trim(),
                                customModelInput.trim(),
                                llmConfig.customFallbackModels
                            )
                            Toast.makeText(
                                context,
                                "Configurações da API Customizada salvas!",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        theme = currentTheme,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        LLMProvider.OLLAMA -> {
            LexiSurfaceCard(
                theme = currentTheme,
                modifier = Modifier.testTag("ollama_card"),
                translucent = true,
                cornerRadius = tokens.radiusMedium,
                contentPadding = 16.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(text = "🦙", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Configuração Ollama Local",
                            fontFamily = LexiFonts.Reading,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.chatBody,
                            color = colors.textPrimary
                        )
                    }

                    Text(
                        text = "💡 Dica: No emulador Android, use http://10.0.2.2:11434 para acessar o Ollama rodando no PC.",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.labelSmall,
                        lineHeight = 15.sp,
                        color = primaryColor
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LexiPresetChip(
                            label = "Emulador (10.0.2.2)",
                            theme = currentTheme,
                            onClick = { ollamaBaseUrlInput = "http://10.0.2.2:11434" }
                        )
                        LexiPresetChip(
                            label = "Localhost",
                            theme = currentTheme,
                            onClick = { ollamaBaseUrlInput = "http://localhost:11434" }
                        )
                    }

                    OutlinedTextField(
                        value = ollamaBaseUrlInput,
                        onValueChange = { ollamaBaseUrlInput = it },
                        label = { Text("URL do Ollama") },
                        placeholder = { Text("http://10.0.2.2:11434", style = MaterialTheme.typography.labelMedium) },
                        colors = textFieldColors,
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = ollamaModelInput,
                        onValueChange = { ollamaModelInput = it },
                        label = { Text("Modelo Ollama") },
                        placeholder = { Text("llama3:latest", style = MaterialTheme.typography.labelMedium) },
                        colors = textFieldColors,
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LexiPresetChip(
                            label = "llama3:latest",
                            theme = currentTheme,
                            onClick = { ollamaModelInput = "llama3:latest" }
                        )
                        LexiPresetChip(
                            label = "qwen2.5:7b",
                            theme = currentTheme,
                            onClick = { ollamaModelInput = "qwen2.5:7b" }
                        )
                        LexiPresetChip(
                            label = "mistral:latest",
                            theme = currentTheme,
                            onClick = { ollamaModelInput = "mistral:latest" }
                        )
                    }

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
                                text = "Habilitar Ollama no fallback",
                                fontFamily = LexiFonts.Ui,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.chipLabel,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Evita latência de rede quando o servidor local não está ativo.",
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelSmall,
                                lineHeight = 14.sp,
                                color = mutedColor
                            )
                        }
                        Switch(
                            checked = llmConfig.ollamaEnabled,
                            onCheckedChange = onToggleOllamaEnabled,
                            modifier = Modifier.testTag("switch_ollama_enabled")
                        )
                    }

                    LexiActionButton(
                        text = "Salvar Provedor Ollama",
                        icon = Icons.Filled.Save,
                        onClick = {
                            onUpdateOllama(
                                ollamaBaseUrlInput.trim(),
                                ollamaModelInput.trim()
                            )
                            Toast.makeText(
                                context,
                                "Configurações do Ollama salvas!",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        theme = currentTheme,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        LLMProvider.NATIVE -> {
            LexiSurfaceCard(
                theme = currentTheme,
                translucent = true,
                cornerRadius = tokens.radiusMedium,
                contentPadding = 16.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                text = "Permitir nuvem como fallback",
                                fontFamily = LexiFonts.Ui,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.chipLabel,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Desativado por padrão para privacidade offline.",
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelSmall,
                                color = mutedColor
                            )
                        }
                        Switch(
                            checked = llmConfig.allowCloudFallbackInNative,
                            onCheckedChange = onToggleAllowCloudFallbackInNative,
                            modifier = Modifier.testTag("switch_allow_cloud_fallback_native")
                        )
                    }
                    // D3: downloads de modelos/vozes só em Wi-Fi por padrão.
                    val downloadsContext = LocalContext.current
                    var allowMeteredDownloads by remember {
                        mutableStateOf(com.example.data.DownloadNetworkPolicy.isMeteredAllowed(downloadsContext))
                    }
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
                                text = "Baixar modelos em dados móveis",
                                fontFamily = LexiFonts.Ui,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.chipLabel,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Desativado: downloads de até 1,5 GB esperam Wi-Fi.",
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelSmall,
                                color = mutedColor
                            )
                        }
                        Switch(
                            checked = allowMeteredDownloads,
                            onCheckedChange = { enabled ->
                                allowMeteredDownloads = enabled
                                com.example.data.DownloadNetworkPolicy.setMeteredAllowed(downloadsContext, enabled)
                            },
                            modifier = Modifier.testTag("switch_allow_metered_downloads")
                        )
                    }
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
                                text = "Corrigir idioma automaticamente (1 tentativa)",
                                fontFamily = LexiFonts.Ui,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.chipLabel,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Regenera uma vez com instrução reforçada se o modelo local sair do idioma-alvo.",
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelSmall,
                                color = mutedColor
                            )
                        }
                        Switch(
                            checked = llmConfig.nativeLanguageRegenEnabled,
                            onCheckedChange = onToggleNativeLanguageRegen,
                            modifier = Modifier.testTag("switch_native_language_regen")
                        )
                    }
                    LexiActionButton(
                        text = "Abrir Catálogo Offline (Gemma 3 / Qwen3)",
                        onClick = onOpenOfflineCatalog,
                        theme = currentTheme,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("open_native_catalog_btn")
                    )
                }
            }
        }
    }

    // P14: "Resposta em 2 fases" foi para Dados & Diagnóstico (com aviso) e
    // "Voz na nuvem" (TTS híbrido E42) ganhou a seção própria AdvancedSettingsSection.VOICE.
}

@Composable
private fun OfflineModelsAdvancedSection(
    context: Context,
    currentTheme: ThemeConfig,
    colors: ThemeColors,
    primaryColor: Color,
    hfTokenSaved: String,
    textFieldColors: androidx.compose.material3.TextFieldColors,
    nativeLlmManager: NativeLlmManager
) {
    val tokens = LocalLexiTokens.current
    var quickHfTokenInput by remember(hfTokenSaved) { mutableStateOf(hfTokenSaved) }

    LexiSurfaceCard(
        theme = currentTheme,
        translucent = true,
        cornerRadius = tokens.radiusMedium,
        contentPadding = 16.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Token Hugging Face (para baixar Gemma 3 1B-IT):",
                fontFamily = LexiFonts.Ui,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.chipLabel,
                color = colors.textPrimary
            )
            OutlinedTextField(
                value = quickHfTokenInput,
                onValueChange = { quickHfTokenInput = it },
                label = { Text("Token Hugging Face (opcional)", style = MaterialTheme.typography.labelMedium) },
                placeholder = { Text("hf_...", style = MaterialTheme.typography.labelMedium) },
                visualTransformation = PasswordVisualTransformation(),
                colors = textFieldColors,
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .lexiClarityMask()
                    .testTag("hf_token_quick_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LexiActionButton(
                    text = "Salvar Token HF",
                    icon = Icons.Filled.Save,
                    onClick = {
                        nativeLlmManager.updateHfToken(quickHfTokenInput)
                        Toast.makeText(
                            context,
                            "Token Hugging Face salvo!",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    theme = currentTheme,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = tokens.touchTargetMin)
                        .testTag("save_hf_token_quick_btn")
                )
                LexiActionButton(
                    text = "Gerar Token HF",
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://huggingface.co/settings/tokens"))
                            )
                        }
                    },
                    theme = currentTheme,
                    outlined = true,
                    contentColor = primaryColor,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = tokens.touchTargetMin)
                        .testTag("open_hf_token_quick_btn")
                )
            }
        }
    }

    NativeLlmCatalogCard(colors = colors, theme = currentTheme)
}

@Composable
private fun DataDiagnosticsAdvancedSection(
    context: Context,
    currentTheme: ThemeConfig,
    colors: ThemeColors,
    primaryColor: Color,
    mutedColor: Color,
    llmConfig: LLMConfig,
    consolidatedCount: Int,
    masteredCount: Int,
    dadosSubSegment: Int,
    onSelectDadosSubSegment: (Int) -> Unit,
    cacheManager: LemmaCacheManager,
    onExportAnki: () -> String,
    onExportJson: () -> String,
    onRequestResetDialog: () -> Unit,
    onToggleTwoPhaseStreaming: (Boolean) -> Unit = {}
) {
    val tokens = LocalLexiTokens.current
    val clipboard = LocalClipboardManager.current

    LexiSegmentedControl(
        items = listOf(
            "🗄️ Exportar & Cache" to "dados_sub_segment_0",
            "📈 Cobertura Pareto" to "dados_sub_segment_1"
        ),
        selectedIndex = dadosSubSegment,
        onSelect = onSelectDadosSubSegment,
        theme = currentTheme,
        scrollable = false,
        translucent = true
    )

    if (dadosSubSegment == 1) {
        LexicalParetoRechartsDashboard(
            colors = colors,
            cacheManager = cacheManager,
            theme = currentTheme
        )
    } else {
        // Privacidade & Telemetria Anonima (Microsoft Clarity)
        var clarityOptIn by rememberSaveable {
            mutableStateOf(ClarityAnalyticsManager.isOptInEnabled(context))
        }

        LexiSurfaceCard(
            theme = currentTheme,
            modifier = Modifier.testTag("clarity_privacy_settings_card"),
            translucent = true,
            cornerRadius = tokens.radiusMedium,
            contentPadding = 16.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Privacidade & Telemetria Anônima",
                        fontFamily = LexiFonts.Reading,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.chatBody,
                        color = colors.textPrimary
                    )
                }
                Text(
                    text = "Ajude a melhorar o LexiCage AI compartilhando dados anônimos de navegação e mapas de calor via Microsoft Clarity. Seus rascunhos de caligrafia, mensagens de chat e chaves de IA são estritamente mascarados.",
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    lineHeight = 16.sp,
                    color = mutedColor
                )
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
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.chipLabel,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (clarityOptIn) {
                                "Ativo: telemetria anônima habilitada"
                            } else {
                                "Desativado por padrão (nenhum dado coletado)"
                            },
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (clarityOptIn) colors.accent else mutedColor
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
            }
        }

        val totalCachedCount by cacheManager.totalCachedCount.collectAsState(initial = 0)
        val totalHits by cacheManager.totalHits.collectAsState()
        val lastCacheHit by cacheManager.lastCacheHit.collectAsState()

        LexiSurfaceCard(
            theme = currentTheme,
            modifier = Modifier.testTag("retention_card"),
            highlighted = false,
            highlightColor = primaryColor,
            translucent = true,
            cornerRadius = tokens.radiusMedium,
            contentPadding = 16.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Estatísticas de Retenção Léxica",
                    fontFamily = LexiFonts.Reading,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.chatBody,
                    color = colors.textPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LexiSurfaceCard(
                        theme = currentTheme,
                        modifier = Modifier.weight(1f),
                        containerColor = colors.background,
                        translucent = true,
                        showMeniscus = false,
                        cornerRadius = 10.dp,
                        contentPadding = 12.dp
                    ) {
                        Text(
                            text = consolidatedCount.toString(),
                            fontFamily = LexiFonts.Mono,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Consolidados",
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelMedium,
                            color = mutedColor
                        )
                    }
                    LexiSurfaceCard(
                        theme = currentTheme,
                        modifier = Modifier.weight(1f),
                        containerColor = colors.background,
                        translucent = true,
                        showMeniscus = false,
                        cornerRadius = 10.dp,
                        contentPadding = 12.dp
                    ) {
                        Text(
                            text = masteredCount.toString(),
                            fontFamily = LexiFonts.Mono,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = primaryColor
                        )
                        Text(
                            text = "Dominados",
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelMedium,
                            color = mutedColor
                        )
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val isNarrow = maxWidth < 340.dp
                    if (isNarrow) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LexiActionButton(
                                text = "Exportar Anki CSV",
                                icon = Icons.Filled.FileDownload,
                                onClick = {
                                    val ankiCsv = onExportAnki()
                                    clipboard.setText(AnnotatedString(ankiCsv))
                                    Toast.makeText(
                                        context,
                                        "Anki CSV copiado para a área de transferência!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                theme = currentTheme,
                                outlined = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            LexiActionButton(
                                text = "Exportar JSON",
                                icon = Icons.Filled.Code,
                                onClick = {
                                    val json = onExportJson()
                                    clipboard.setText(AnnotatedString(json))
                                    Toast.makeText(
                                        context,
                                        "JSON copiado para a área de transferência!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                theme = currentTheme,
                                outlined = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LexiActionButton(
                                text = "Exportar Anki",
                                icon = Icons.Filled.FileDownload,
                                onClick = {
                                    val ankiCsv = onExportAnki()
                                    clipboard.setText(AnnotatedString(ankiCsv))
                                    Toast.makeText(context, "Anki CSV copiado!", Toast.LENGTH_SHORT).show()
                                },
                                theme = currentTheme,
                                outlined = true,
                                modifier = Modifier.weight(1f)
                            )
                            LexiActionButton(
                                text = "Exportar JSON",
                                icon = Icons.Filled.Code,
                                onClick = {
                                    val json = onExportJson()
                                    clipboard.setText(AnnotatedString(json))
                                    Toast.makeText(context, "JSON copiado!", Toast.LENGTH_SHORT).show()
                                },
                                theme = currentTheme,
                                outlined = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Cache Room Card
                LexiSurfaceCard(
                    theme = currentTheme,
                    containerColor = colors.background,
                    highlighted = false,
                    highlightColor = primaryColor,
                    translucent = true,
                    showMeniscus = false,
                    cornerRadius = 12.dp,
                    contentPadding = 12.dp
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = "Cache Room",
                                tint = primaryColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Gerenciador de Cache Room",
                                fontFamily = LexiFonts.Ui,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary
                            )
                        }
                        Text(
                            text = "Otimiza a latência instantaneamente ao reprocessar textos repetidos, armazenando lemas extraídos no banco de dados local.",
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelMedium,
                            lineHeight = 16.sp,
                            color = mutedColor
                        )
                        if (!lastCacheHit.isNullOrBlank()) {
                            Text(
                                text = "Último hit: \"${lastCacheHit.orEmpty()}...\"",
                                fontFamily = LexiFonts.Mono,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = primaryColor
                            )
                        }

                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val isNarrow = maxWidth < 340.dp
                            if (isNarrow) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        Column {
                                            Text(
                                                text = totalCachedCount.toString(),
                                                fontFamily = LexiFonts.Mono,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = primaryColor
                                            )
                                            Text(
                                                text = "Textos em Cache",
                                                fontFamily = LexiFonts.Ui,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = mutedColor
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = totalHits.toString(),
                                                fontFamily = LexiFonts.Mono,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = colors.textPrimary
                                            )
                                            Text(
                                                text = "Hits de Cache",
                                                fontFamily = LexiFonts.Ui,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = mutedColor
                                            )
                                        }
                                    }
                                    LexiActionButton(
                                        text = "Limpar Cache Room",
                                        icon = Icons.Filled.DeleteOutline,
                                        onClick = {
                                            cacheManager.clearCache()
                                            Toast.makeText(
                                                context,
                                                "Cache de lemas limpo!",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        theme = currentTheme,
                                        outlined = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        Column {
                                            Text(
                                                text = totalCachedCount.toString(),
                                                fontFamily = LexiFonts.Mono,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = primaryColor
                                            )
                                            Text(
                                                text = "Textos em Cache",
                                                fontFamily = LexiFonts.Ui,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = mutedColor
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = totalHits.toString(),
                                                fontFamily = LexiFonts.Mono,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = colors.textPrimary
                                            )
                                            Text(
                                                text = "Hits de Cache",
                                                fontFamily = LexiFonts.Ui,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = mutedColor
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    LexiActionButton(
                                        text = "Limpar Cache",
                                        icon = Icons.Filled.DeleteOutline,
                                        onClick = {
                                            cacheManager.clearCache()
                                            Toast.makeText(
                                                context,
                                                "Cache de lemas limpo!",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        theme = currentTheme,
                                        outlined = true
                                    )
                                }
                            }
                        }
                    }
                }

                // P14: toggle técnico movido de IA & Provedores para Diagnóstico, com aviso.
                TwoPhaseStreamingDiagnosticToggle(
                    theme = currentTheme,
                    checked = llmConfig.twoPhaseStreamingEnabled,
                    onCheckedChange = onToggleTwoPhaseStreaming
                )

                DiagnosticsCenterSection(
                    theme = currentTheme,
                    extraReportContext = mapOf(
                        "Provedor IA" to llmConfig.provider.name,
                        "Modelo Gemini" to llmConfig.geminiSelectedModel,
                        "Modelo Custom" to llmConfig.customPrimaryModel,
                        "Ollama Ativo" to llmConfig.ollamaEnabled.toString()
                    )
                )

                LexiActionButton(
                    text = "Resetar Banco de Dados",
                    icon = Icons.Filled.Delete,
                    onClick = onRequestResetDialog,
                    theme = currentTheme,
                    containerColor = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))
}

@Composable
internal fun LexiPresetChip(
    label: String,
    theme: ThemeConfig,
    onClick: () -> Unit
) {
    val tokens = LocalLexiTokens.current
    val colors = theme.colors
    Box(
        modifier = Modifier
            .heightIn(min = tokens.touchTargetMin)
            .bouncingClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.heightIn(min = tokens.visualChipHeight),
            shape = RoundedCornerShape(tokens.radiusPill),
            color = tokens.surfaceTranslucent,
            border = BorderStroke(tokens.borderHairline, colors.border.copy(alpha = 0.65f))
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
internal fun ProviderSelectCard(
    option: ProviderOption,
    isSelected: Boolean,
    primaryColor: Color,
    colors: ThemeColors,
    theme: ThemeConfig,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mutedColor = colors.textSecondary
    val tokens = LocalLexiTokens.current
    LexiSurfaceCard(
        theme = theme,
        modifier = modifier
            .heightIn(min = 48.dp)
            .bouncingClickable(onClick = onSelect),
        highlighted = isSelected,
        highlightColor = primaryColor,
        containerColor = if (isSelected) colors.accentSoft else colors.surface,
        translucent = true,
        showMeniscus = isSelected,
        cornerRadius = tokens.radiusMedium,
        contentPadding = 12.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = option.title,
                fontFamily = LexiFonts.Ui,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.chipLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (isSelected) primaryColor else colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            if (isSelected) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selecionado",
                    tint = primaryColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = option.subtitle,
            fontFamily = LexiFonts.Ui,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = mutedColor
        )
        Spacer(modifier = Modifier.height(6.dp))
        LexiPillBadge(
            text = option.badge,
            containerColor = if (isSelected) colors.card else primaryColor.copy(alpha = 0.14f),
            contentColor = primaryColor,
            borderColor = if (isSelected) Color.Transparent else primaryColor.copy(alpha = 0.3f)
        )
    }
}
