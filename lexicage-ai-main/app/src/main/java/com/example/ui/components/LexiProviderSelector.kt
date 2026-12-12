package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLanguage
import com.example.data.I18n
import androidx.activity.ComponentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.data.llm.NativeLlmManager
import com.example.data.llm.NativeLlmModelSpec
import com.example.data.llm.NativeModelInstallState
import com.example.model.ThemeConfig
import com.example.ui.BaseViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import com.example.ui.theme.chipLabel

fun isAiProviderConfigured(config: LLMConfig): Boolean = when (config.provider) {
    LLMProvider.GEMINI -> config.geminiApiKey.isNotBlank()
    LLMProvider.CUSTOM_API -> config.customApiKey.isNotBlank()
    LLMProvider.OLLAMA -> config.ollamaBaseUrl.isNotBlank()
    LLMProvider.NATIVE -> true
}

/**
 * Indica se um provedor específico está conectado para exibição rápida no compositor do Chat (E59 / RF-191).
 */
fun isAiProviderConnectedForQuickSwitch(
    config: LLMConfig,
    provider: LLMProvider,
    hasInstalledNativeModel: Boolean = false
): Boolean = when (provider) {
    LLMProvider.GEMINI -> config.provider == LLMProvider.GEMINI || config.geminiApiKey.isNotBlank()
    LLMProvider.CUSTOM_API -> config.provider == LLMProvider.CUSTOM_API || config.customApiKey.isNotBlank()
    LLMProvider.OLLAMA -> config.provider == LLMProvider.OLLAMA ||
        (config.ollamaEnabled && config.ollamaBaseUrl.isNotBlank())
    LLMProvider.NATIVE -> config.provider == LLMProvider.NATIVE || hasInstalledNativeModel
}

fun resolveAiProviderLabel(config: LLMConfig): String = when (config.provider) {
    LLMProvider.GEMINI -> "Gemini"
    LLMProvider.CUSTOM_API -> when {
        config.customBaseUrl.contains("openrouter.ai", ignoreCase = true) -> "OpenRouter"
        config.customBaseUrl.contains("groq.com", ignoreCase = true) -> "Groq"
        config.customBaseUrl.contains("api.openai.com", ignoreCase = true) -> "OpenAI"
        else -> "Custom"
    }
    LLMProvider.OLLAMA -> "Ollama"
    LLMProvider.NATIVE -> "Offline"
}

/**
 * Formata um rótulo curto e público de modelo para exibição compacta no composer (E48).
 * Nunca expõe chaves de API.
 */
fun resolveAiModelShortName(config: LLMConfig): String? = when (config.provider) {
    LLMProvider.GEMINI -> {
        val raw = config.geminiSelectedModel.trim().ifBlank { com.example.data.llm.LlmModelDefaults.DEFAULT_GEMINI_MODEL }
        raw.removePrefix("gemini-")
            .trim()
            .split("-")
            .filter { it.isNotBlank() }
            .joinToString(" ") { part ->
                part.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(java.util.Locale.ROOT) else ch.toString()
                }
            }
            .ifBlank { null }
    }
    LLMProvider.CUSTOM_API -> config.customPrimaryModel
        .trim()
        .substringAfterLast('/')
        .ifBlank { null }
    LLMProvider.OLLAMA -> config.ollamaModel.trim().ifBlank { null }
    LLMProvider.NATIVE -> "Local"
}

/**
 * Seletor compacto de provedor de IA (E46 na TopBar; E48 embutido via `composerMode = true`).
 * Preserva hitbox >= 48.dp, escala visual calma (32.dp) e desabilita troca durante geração ativa.
 */
@Composable
fun LexiProviderSelector(
    llmConfig: LLMConfig,
    availableGeminiModels: List<String>,
    isGenerating: Boolean,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onSelectProvider: (LLMProvider) -> Unit,
    onSelectGeminiModel: (String) -> Unit,
    onOpenAiSettings: () -> Unit,
    composerMode: Boolean = false,
    modifier: Modifier = Modifier,
    chipTestTag: String = "chat_ai_status_chip"
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val configured = remember(llmConfig) { isAiProviderConfigured(llmConfig) }
    val providerLabel = remember(llmConfig) { resolveAiProviderLabel(llmConfig) }
    val shortModelLabel = remember(llmConfig) { resolveAiModelShortName(llmConfig) }
    val geminiModels = remember(availableGeminiModels, llmConfig.geminiSelectedModel) {
        val base = availableGeminiModels.ifEmpty {
            listOf(llmConfig.geminiSelectedModel.ifBlank { com.example.data.llm.LlmModelDefaults.DEFAULT_GEMINI_MODEL })
        }
        base.distinct().take(6)
    }

    var expanded by remember { mutableStateOf(false) }
    var geminiModelsExpanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .widthIn(max = if (composerMode) 184.dp else 128.dp)
                .heightIn(min = tokens.touchTargetMin)
                .alpha(if (isGenerating) 0.55f else 1f)
                .bouncingClickable(enabled = !isGenerating) {
                    geminiModelsExpanded = false
                    expanded = true
                }
                .testTag(chipTestTag),
            contentAlignment = Alignment.Center
        ) {
            if (composerMode) {
                Row(
                    modifier = Modifier
                        .heightIn(min = tokens.visualChipHeight)
                        .clip(RoundedCornerShape(tokens.radiusPill))
                        .then(
                            if (configured) {
                                Modifier
                            } else {
                                Modifier
                                    .background(colors.warningSoft)
                                    .border(
                                        width = tokens.borderHairline,
                                        color = colors.warning,
                                        shape = RoundedCornerShape(tokens.radiusPill)
                                    )
                            }
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (configured) colors.success else colors.warning)
                    )
                    Text(
                        text = providerLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (configured) colors.textPrimary else colors.warning,
                        fontFamily = LexiFonts.Ui,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!shortModelLabel.isNullOrBlank()) {
                        Text(
                            text = shortModelLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Normal,
                            color = if (configured) colors.textSecondary else colors.warning,
                            fontFamily = LexiFonts.Ui,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = I18n.t("provider_selector_title", currentLanguage),
                        tint = if (configured) colors.textSecondary else colors.warning,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .heightIn(min = tokens.visualChipHeight)
                        .clip(RoundedCornerShape(tokens.radiusPill))
                        .background(if (configured) colors.card else colors.warningSoft)
                        .border(
                            width = tokens.borderHairline,
                            color = if (configured) colors.border else colors.warning,
                            shape = RoundedCornerShape(tokens.radiusPill)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (configured) colors.success else colors.warning)
                    )
                    Text(
                        text = providerLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = if (configured) colors.textPrimary else colors.warning,
                        fontFamily = LexiFonts.Ui,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = I18n.t("provider_selector_title", currentLanguage),
                        tint = if (configured) colors.textSecondary else colors.warning,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        DropdownMenu(
            expanded = expanded && !isGenerating,
            onDismissRequest = {
                expanded = false
                geminiModelsExpanded = false
            },
            modifier = Modifier.background(colors.card)
        ) {
            val showGemini = !composerMode || isAiProviderConnectedForQuickSwitch(llmConfig, LLMProvider.GEMINI)
            val showCustom = !composerMode || isAiProviderConnectedForQuickSwitch(llmConfig, LLMProvider.CUSTOM_API)
            val showOllama = !composerMode || isAiProviderConnectedForQuickSwitch(llmConfig, LLMProvider.OLLAMA)
            val showNative = !composerMode || isAiProviderConnectedForQuickSwitch(llmConfig, LLMProvider.NATIVE)

            if (showGemini) {
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Gemini",
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.chipLabel,
                                fontWeight = if (llmConfig.provider == LLMProvider.GEMINI) FontWeight.Bold else FontWeight.Medium,
                                color = if (llmConfig.provider == LLMProvider.GEMINI) colors.accent else colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = if (geminiModelsExpanded) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = I18n.t("provider_gemini_models", currentLanguage),
                                tint = colors.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    },
                    leadingIcon = if (llmConfig.provider == LLMProvider.GEMINI) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        if (llmConfig.provider != LLMProvider.GEMINI) {
                            onSelectProvider(LLMProvider.GEMINI)
                        }
                        geminiModelsExpanded = !geminiModelsExpanded
                    },
                    modifier = Modifier.testTag("provider_option_gemini")
                )

                if (geminiModelsExpanded) {
                    geminiModels.forEach { modelId ->
                        val isModelSelected = llmConfig.provider == LLMProvider.GEMINI &&
                            llmConfig.geminiSelectedModel == modelId
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "  $modelId",
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isModelSelected) colors.accent else colors.textSecondary,
                                    maxLines = 2
                                )
                            },
                            trailingIcon = if (isModelSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else {
                                null
                            },
                            onClick = {
                                onSelectProvider(LLMProvider.GEMINI)
                                onSelectGeminiModel(modelId)
                                expanded = false
                                geminiModelsExpanded = false
                            },
                            modifier = Modifier.testTag("provider_gemini_model_$modelId")
                        )
                    }
                }
            }

            if (showCustom) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Custom",
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.chipLabel,
                            fontWeight = if (llmConfig.provider == LLMProvider.CUSTOM_API) FontWeight.Bold else FontWeight.Medium,
                            color = if (llmConfig.provider == LLMProvider.CUSTOM_API) colors.accent else colors.textPrimary
                        )
                    },
                    leadingIcon = if (llmConfig.provider == LLMProvider.CUSTOM_API) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        onSelectProvider(LLMProvider.CUSTOM_API)
                        expanded = false
                    },
                    modifier = Modifier.testTag("provider_option_custom")
                )
            }

            if (showOllama) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Ollama",
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.chipLabel,
                            fontWeight = if (llmConfig.provider == LLMProvider.OLLAMA) FontWeight.Bold else FontWeight.Medium,
                            color = if (llmConfig.provider == LLMProvider.OLLAMA) colors.accent else colors.textPrimary
                        )
                    },
                    leadingIcon = if (llmConfig.provider == LLMProvider.OLLAMA) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        onSelectProvider(LLMProvider.OLLAMA)
                        expanded = false
                    },
                    modifier = Modifier.testTag("provider_option_ollama")
                )
            }

            if (showNative) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Offline",
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.chipLabel,
                            fontWeight = if (llmConfig.provider == LLMProvider.NATIVE) FontWeight.Bold else FontWeight.Medium,
                            color = if (llmConfig.provider == LLMProvider.NATIVE) colors.accent else colors.textPrimary
                        )
                    },
                    leadingIcon = if (llmConfig.provider == LLMProvider.NATIVE) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        onSelectProvider(LLMProvider.NATIVE)
                        expanded = false
                    },
                    modifier = Modifier.testTag("provider_option_native")
                )
            }

            if (!composerMode) {
                HorizontalDivider(color = colors.border)

                DropdownMenuItem(
                    text = {
                        Text(
                            text = I18n.t("provider_configure_more", currentLanguage),
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.chipLabel,
                            color = colors.accent
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    onClick = {
                        expanded = false
                        onOpenAiSettings()
                    },
                    modifier = Modifier.testTag("provider_option_settings")
                )
            }
        }
    }
}

// --- P13 / §5.2: presets de velocidade (Rápido / Equilibrado / Qualidade) -------------------

/** Presets de velocidade do chip "Modelo ▾" da top bar da Conversa (análise §5.2). */
@Immutable
enum class LexiModelPreset(val testTag: String) {
    FAST("model_preset_fast"),
    BALANCED("model_preset_balanced"),
    QUALITY("model_preset_quality")
}

/** Textos de um preset: título e o que ele significa na nuvem e no aparelho (análise §5.2). */
@Immutable
data class LexiModelPresetSpec(
    val preset: LexiModelPreset,
    val title: String,
    val cloudDescription: String,
    val onDeviceDescription: String
)

/** Ação concreta que um preset aplica sobre as configurações existentes do provedor ativo. */
sealed interface ModelPresetAction {
    /** Gemini: troca o modelo via `BaseViewModel.selectGeminiModel`. */
    @Immutable
    data class SelectGeminiModel(val model: String) : ModelPresetAction

    /**
     * API OpenAI-compatível (somente Groq): troca modelo principal e fallbacks via
     * `BaseViewModel.updateCustomLlmSettings`, mantendo a mesma `baseUrl` (fallbacks
     * isolados por provedor — AGENTS.md).
     */
    @Immutable
    data class SetCustomModels(val primaryModel: String, val fallbackModels: List<String>) : ModelPresetAction

    /**
     * On-device: ativa [modelId] pela API de ativação do motor nativo e, se [phase2Enabled] não
     * for `null`, liga/desliga a Fase 2 on-device (`null` = mantém a escolha atual).
     */
    @Immutable
    data class ActivateNativeModel(val modelId: String, val phase2Enabled: Boolean?) : ModelPresetAction
}

/** Modelo on-device instalado, candidato aos presets (tamanho real do arquivo em disco). */
@Immutable
data class NativeModelPresetCandidate(
    val modelId: String,
    val sizeBytes: Long,
    /** `true` se o modelo usa a quantização recomendada (Q4_0, mais rápida em ARM). */
    val recommendedQuantization: Boolean = true
)

/** Folga fixa de RAM (sistema + app + runtime) usada para decidir se um modelo cabe no aparelho. */
const val NATIVE_PRESET_RAM_OVERHEAD_BYTES: Long = 1_536L * 1024L * 1024L

/**
 * `true` se um modelo de [sizeBytes] cabe na RAM total do aparelho ([totalRamBytes], de
 * `ActivityManager.MemoryInfo.totalMem`): pesos + KV-cache/ativações (~2x o arquivo) + folga.
 * RAM desconhecida (`<= 0`) não bloqueia.
 */
fun nativeModelFitsDeviceRam(sizeBytes: Long, totalRamBytes: Long): Boolean {
    if (totalRamBytes <= 0L) return true
    return sizeBytes.coerceAtLeast(0L) * 2L + NATIVE_PRESET_RAM_OVERHEAD_BYTES <= totalRamBytes
}

/**
 * Presets on-device (análise §5.2) sobre os modelos INSTALADOS:
 * - Rápido: o menor modelo (preferindo a quantização recomendada Q4_0) e Fase 2 desligada;
 * - Equilibrado: o de tamanho intermediário entre os que cabem na RAM;
 * - Qualidade: o maior que cabe na RAM total do aparelho.
 *
 * @return `null` quando não há modelo instalado (o usuário baixa um em Ajustes › IA).
 */
fun resolveNativeModelPreset(
    preset: LexiModelPreset,
    installedModels: List<NativeModelPresetCandidate>,
    totalRamBytes: Long
): ModelPresetAction.ActivateNativeModel? {
    if (installedModels.isEmpty()) return null
    val bySize = installedModels.sortedWith(compareBy({ it.sizeBytes }, { it.modelId }))
    val fitting = bySize.filter { nativeModelFitsDeviceRam(it.sizeBytes, totalRamBytes) }
        .ifEmpty { listOf(bySize.first()) }
    return when (preset) {
        LexiModelPreset.FAST -> {
            val pool = fitting.filter { it.recommendedQuantization }.ifEmpty { fitting }
            ModelPresetAction.ActivateNativeModel(pool.first().modelId, phase2Enabled = false)
        }
        LexiModelPreset.BALANCED ->
            ModelPresetAction.ActivateNativeModel(fitting[fitting.size / 2].modelId, phase2Enabled = null)
        LexiModelPreset.QUALITY ->
            ModelPresetAction.ActivateNativeModel(fitting.last().modelId, phase2Enabled = null)
    }
}

/**
 * Modelo Gemini da Fase 2 (análise) para cada preset: Rápido/Equilibrado usam o leve padrão;
 * Qualidade usa `gemini-2.5-flash` — assim "Qualidade" difere de "Equilibrado" mesmo quando a
 * conta não lista `gemini-2.5-pro`.
 */
fun resolveGeminiPresetAnalysisModel(preset: LexiModelPreset): String = when (preset) {
    LexiModelPreset.FAST, LexiModelPreset.BALANCED -> com.example.data.llm.LlmModelDefaults.DEFAULT_GEMINI_ANALYSIS_MODEL
    LexiModelPreset.QUALITY -> PRESET_GEMINI_BALANCED_MODEL
}

/** Preset escolhido pelo usuário, persistido com a "assinatura" da configuração que ele gerou. */
@Immutable
data class StoredModelPresetChoice(
    val provider: LLMProvider,
    val preset: LexiModelPreset,
    val signature: String
)

/**
 * Assinatura da configuração atual do provedor ativo; um preset salvo só vale enquanto ela não
 * mudar (ex.: o usuário trocou o modelo à mão em Ajustes › IA).
 */
fun modelPresetSignature(config: LLMConfig, nativeActiveModelId: String? = null): String = when (config.provider) {
    LLMProvider.GEMINI -> normalizeGeminiModelId(config.geminiSelectedModel).lowercase()
    LLMProvider.CUSTOM_API -> "${config.customBaseUrl.trim().lowercase()}|${config.customPrimaryModel.trim()}"
    LLMProvider.OLLAMA -> config.ollamaModel.trim()
    LLMProvider.NATIVE -> "${nativeActiveModelId.orEmpty()}|p2=${config.onDevicePhase2Enabled}"
}

/** Assinatura que a configuração terá depois de aplicar [action] sobre [config]. */
fun modelPresetSignatureAfter(action: ModelPresetAction, config: LLMConfig): String = when (action) {
    is ModelPresetAction.SelectGeminiModel ->
        modelPresetSignature(config.copy(provider = LLMProvider.GEMINI, geminiSelectedModel = action.model))
    is ModelPresetAction.SetCustomModels ->
        modelPresetSignature(
            config.copy(
                provider = LLMProvider.CUSTOM_API,
                customPrimaryModel = action.primaryModel,
                customFallbackModels = action.fallbackModels
            )
        )
    is ModelPresetAction.ActivateNativeModel ->
        modelPresetSignature(
            config.copy(
                provider = LLMProvider.NATIVE,
                onDevicePhase2Enabled = action.phase2Enabled ?: config.onDevicePhase2Enabled
            ),
            nativeActiveModelId = action.modelId
        )
}

/**
 * Persistência do preset escolhido no chip "Modelo ▾", por provedor, nas preferências visuais
 * existentes (`lexicage_ui_prefs`). Formato: `PRESET|assinatura`.
 */
object ModelPresetPreferences {
    internal const val PREFS_NAME = "lexicage_ui_prefs"
    private const val KEY_PREFIX = "model_preset_choice::"

    internal fun encode(choice: StoredModelPresetChoice): String = "${choice.preset.name}|${choice.signature}"

    internal fun decode(provider: LLMProvider, raw: String?): StoredModelPresetChoice? {
        val value = raw?.takeIf { it.isNotBlank() } ?: return null
        val presetName = value.substringBefore('|')
        val signature = value.substringAfter('|', missingDelimiterValue = "")
        val preset = LexiModelPreset.entries.firstOrNull { it.name == presetName } ?: return null
        return StoredModelPresetChoice(provider = provider, preset = preset, signature = signature)
    }

    fun load(context: android.content.Context, provider: LLMProvider): StoredModelPresetChoice? = runCatching {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .getString(KEY_PREFIX + provider.name, null)
        decode(provider, raw)
    }.getOrNull()

    fun save(context: android.content.Context, choice: StoredModelPresetChoice) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PREFIX + choice.provider.name, encode(choice))
                .apply()
        }
    }
}

const val PRESET_GEMINI_FAST_MODEL = "gemini-2.5-flash-lite"
const val PRESET_GEMINI_BALANCED_MODEL = "gemini-2.5-flash"
const val PRESET_GEMINI_QUALITY_PRO_MODEL = "gemini-2.5-pro"
const val PRESET_GROQ_FAST_MODEL = "llama-3.1-8b-instant"
const val PRESET_GROQ_BALANCED_MODEL = "llama-3.3-70b-versatile"

/** Textos dos presets, conforme a tabela da análise §5.2. */
fun lexiModelPresetSpecs(currentLanguage: AppLanguage = AppLanguage.PT): List<LexiModelPresetSpec> = listOf(
    LexiModelPresetSpec(
        preset = LexiModelPreset.FAST,
        title = lexiString("model_preset_fast", "Rápido", currentLanguage),
        cloudDescription = lexiString(
            "model_preset_fast_cloud_desc",
            "gemini-2.5-flash-lite, thinking 0, ou Groq llama-3.1-8b-instant",
            currentLanguage
        ),
        onDeviceDescription = lexiString(
            "model_preset_fast_device_desc",
            "gemma-3-1b Q4_0, n_ctx 2048, Fase 2 off",
            currentLanguage
        )
    ),
    LexiModelPresetSpec(
        preset = LexiModelPreset.BALANCED,
        title = lexiString("model_preset_balanced", "Equilibrado", currentLanguage),
        cloudDescription = lexiString(
            "model_preset_balanced_cloud_desc",
            "gemini-2.5-flash, thinking 0 na Fase 1",
            currentLanguage
        ),
        onDeviceDescription = lexiString(
            "model_preset_balanced_device_desc",
            "~1.5–2B Q4_0/Q4_K_M",
            currentLanguage
        )
    ),
    LexiModelPresetSpec(
        preset = LexiModelPreset.QUALITY,
        title = lexiString("model_preset_quality", "Qualidade", currentLanguage),
        cloudDescription = lexiString(
            "model_preset_quality_cloud_desc",
            "gemini-2.5-flash, thinking padrão",
            currentLanguage
        ),
        onDeviceDescription = lexiString(
            "model_preset_quality_device_desc",
            "3–4B Q4_K_M (com 8 GB de RAM ou mais)",
            currentLanguage
        )
    )
)

private fun normalizeGeminiModelId(raw: String): String = raw.trim().removePrefix("models/")

private fun isGroqBaseUrl(config: LLMConfig): Boolean =
    config.customBaseUrl.contains("groq.com", ignoreCase = true)

/**
 * Converte um preset na ação a aplicar para o provedor ATIVO, sem trocar de provedor.
 * Retorna `null` quando o preset não se aplica automaticamente (on-device, Ollama ou
 * OpenAI-compatível fora do Groq): nesses casos a escolha fica em Ajustes › IA.
 *
 * Qualidade no Gemini usa `gemini-2.5-pro` somente se a conta listar esse modelo; caso
 * contrário cai em `gemini-2.5-flash`.
 */
fun resolveModelPresetAction(
    preset: LexiModelPreset,
    config: LLMConfig,
    availableGeminiModels: List<String> = emptyList(),
    // On-device: modelos instalados e RAM total (ActivityManager.MemoryInfo.totalMem).
    nativeInstalledModels: List<NativeModelPresetCandidate> = emptyList(),
    totalDeviceRamBytes: Long = 0L
): ModelPresetAction? = when (config.provider) {
    LLMProvider.GEMINI -> {
        val model = when (preset) {
            LexiModelPreset.FAST -> PRESET_GEMINI_FAST_MODEL
            LexiModelPreset.BALANCED -> PRESET_GEMINI_BALANCED_MODEL
            LexiModelPreset.QUALITY -> {
                val hasPro = availableGeminiModels.any {
                    normalizeGeminiModelId(it).equals(PRESET_GEMINI_QUALITY_PRO_MODEL, ignoreCase = true)
                }
                if (hasPro) PRESET_GEMINI_QUALITY_PRO_MODEL else PRESET_GEMINI_BALANCED_MODEL
            }
        }
        ModelPresetAction.SelectGeminiModel(model)
    }
    LLMProvider.CUSTOM_API -> if (isGroqBaseUrl(config)) {
        when (preset) {
            LexiModelPreset.FAST -> ModelPresetAction.SetCustomModels(
                primaryModel = PRESET_GROQ_FAST_MODEL,
                fallbackModels = listOf(PRESET_GROQ_BALANCED_MODEL)
            )
            LexiModelPreset.BALANCED, LexiModelPreset.QUALITY -> ModelPresetAction.SetCustomModels(
                primaryModel = PRESET_GROQ_BALANCED_MODEL,
                fallbackModels = listOf(PRESET_GROQ_FAST_MODEL)
            )
        }
    } else {
        null
    }
    LLMProvider.NATIVE -> resolveNativeModelPreset(preset, nativeInstalledModels, totalDeviceRamBytes)
    LLMProvider.OLLAMA -> null
}

/**
 * Preset ativo para marcar o card: o preset salvo ([storedChoice]) enquanto a assinatura da
 * configuração não mudou — assim "Qualidade" no Gemini sem `gemini-2.5-pro` continua marcado,
 * embora use o mesmo modelo de "Equilibrado" —, senão a inferência pelo modelo ativo.
 */
fun detectActiveModelPreset(
    config: LLMConfig,
    storedChoice: StoredModelPresetChoice?,
    nativeActiveModelId: String? = null,
    nativeInstalledModels: List<NativeModelPresetCandidate> = emptyList(),
    totalDeviceRamBytes: Long = 0L
): LexiModelPreset? {
    if (storedChoice != null &&
        storedChoice.provider == config.provider &&
        storedChoice.signature == modelPresetSignature(config, nativeActiveModelId)
    ) {
        return storedChoice.preset
    }
    if (config.provider == LLMProvider.NATIVE) {
        val activeId = nativeActiveModelId ?: return null
        // Ordem: Rápido (exige Fase 2 desligada), Equilibrado, Qualidade.
        return LexiModelPreset.entries.firstOrNull { preset ->
            val action = resolveNativeModelPreset(preset, nativeInstalledModels, totalDeviceRamBytes)
                ?: return@firstOrNull false
            action.modelId == activeId &&
                (action.phase2Enabled == null || action.phase2Enabled == config.onDevicePhase2Enabled)
        }
    }
    return detectActiveModelPreset(config)
}

/** Preset inferido só pela configuração atual (modelo ativo), ou `null`. */
fun detectActiveModelPreset(config: LLMConfig): LexiModelPreset? = when (config.provider) {
    LLMProvider.GEMINI -> when (normalizeGeminiModelId(config.geminiSelectedModel).lowercase()) {
        PRESET_GEMINI_FAST_MODEL -> LexiModelPreset.FAST
        PRESET_GEMINI_BALANCED_MODEL -> LexiModelPreset.BALANCED
        PRESET_GEMINI_QUALITY_PRO_MODEL -> LexiModelPreset.QUALITY
        else -> null
    }
    LLMProvider.CUSTOM_API -> if (isGroqBaseUrl(config)) {
        when (config.customPrimaryModel.trim()) {
            PRESET_GROQ_FAST_MODEL -> LexiModelPreset.FAST
            PRESET_GROQ_BALANCED_MODEL -> LexiModelPreset.BALANCED
            else -> null
        }
    } else {
        null
    }
    LLMProvider.OLLAMA, LLMProvider.NATIVE -> null
}

/** Rótulo curto do chip "Modelo ▾": modelo ativo (ou provedor quando não há nome de modelo). */
fun resolveModelChipLabel(config: LLMConfig): String = when (config.provider) {
    LLMProvider.NATIVE -> resolveAiProviderLabel(config)
    else -> resolveAiModelShortName(config) ?: resolveAiProviderLabel(config)
}

/**
 * Bottom sheet do chip "Modelo ▾" (P13): presets Rápido / Equilibrado / Qualidade sobre o
 * provedor ativo, o [LexiProviderSelector] para trocar de provedor e um atalho para Ajustes › IA.
 * Os presets usam apenas as funções existentes do ViewModel, recebidas como callbacks.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LexiModelPresetSheet(
    llmConfig: LLMConfig,
    availableGeminiModels: List<String>,
    isGenerating: Boolean,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onDismiss: () -> Unit,
    onSelectProvider: (LLMProvider) -> Unit,
    onSelectGeminiModel: (String) -> Unit,
    onUpdateCustomModels: (primaryModel: String, fallbackModels: List<String>) -> Unit,
    onOpenAiSettings: () -> Unit,
    // On-device: ativa o modelo e aplica a Fase 2 (BaseViewModel.applyNativeModelPreset).
    // null = resolve o BaseViewModel da Activity (mesma instância de `by viewModels()`).
    onApplyNativePreset: ((modelId: String, phase2Enabled: Boolean?) -> Unit)? = null,
    // Gemini: modelo da Fase 2 do preset (BaseViewModel.setAnalysisModel). null = idem acima.
    onSetAnalysisModel: ((String?) -> Unit)? = null
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val context = LocalContext.current
    val viewModelStoreOwner = LocalViewModelStoreOwner.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val specs = remember(currentLanguage) { lexiModelPresetSpecs(currentLanguage) }
    val isOnDevice = llmConfig.provider == LLMProvider.NATIVE

    // Motor on-device só é consultado com o provedor NATIVE ativo.
    val nativeManager = remember(context, isOnDevice) {
        if (isOnDevice) runCatching { NativeLlmManager.getInstance(context) }.getOrNull() else null
    }
    val emptyInstallStates = remember { MutableStateFlow<Map<String, NativeModelInstallState>>(emptyMap()) }
    val noActiveModelId = remember { MutableStateFlow<String?>(null) }
    val nativeInstallStates by (nativeManager?.installStates ?: emptyInstallStates).collectAsState()
    val nativeActiveModelId by (nativeManager?.activeModelId ?: noActiveModelId).collectAsState()
    val totalDeviceRamBytes = remember(nativeManager) { nativeManager?.getTotalDeviceRamBytes() ?: 0L }
    val nativeCandidates = remember(nativeInstallStates) {
        nativeInstallStates.mapNotNull { (modelId, state) ->
            val installed = state as? NativeModelInstallState.Installed ?: return@mapNotNull null
            val spec = NativeLlmModelSpec.findById(modelId)
            NativeModelPresetCandidate(
                modelId = modelId,
                sizeBytes = installed.fileSizeBytes.takeIf { it > 0L } ?: (spec?.estimatedBytes ?: 0L),
                recommendedQuantization = spec?.recommendedGgufQuantization ==
                    NativeLlmModelSpec.RECOMMENDED_GGUF_QUANTIZATION
            )
        }
    }

    // Preset salvo (lexicage_ui_prefs) tem prioridade sobre a inferência pelo modelo.
    var storedChoice by remember(llmConfig.provider) {
        mutableStateOf(ModelPresetPreferences.load(context, llmConfig.provider))
    }
    val activePreset = remember(llmConfig, storedChoice, nativeActiveModelId, nativeCandidates, totalDeviceRamBytes) {
        detectActiveModelPreset(
            config = llmConfig,
            storedChoice = storedChoice,
            nativeActiveModelId = nativeActiveModelId,
            nativeInstalledModels = nativeCandidates,
            totalDeviceRamBytes = totalDeviceRamBytes
        )
    }

    fun activityViewModel(): BaseViewModel? {
        val activity = viewModelStoreOwner as? ComponentActivity ?: return null
        return runCatching { ViewModelProvider(activity)[BaseViewModel::class.java] }.getOrNull()
    }

    fun applyNative(action: ModelPresetAction.ActivateNativeModel) {
        val explicit = onApplyNativePreset
        if (explicit != null) {
            explicit(action.modelId, action.phase2Enabled)
            return
        }
        val applied = activityViewModel()?.applyNativeModelPreset(action.modelId, action.phase2Enabled) == true
        if (!applied) {
            // Sem ViewModel acessível: ao menos ativa o modelo pela API do motor nativo.
            nativeManager?.setActiveModelId(action.modelId)
        }
    }

    fun applyAnalysisModel(model: String) {
        val explicit = onSetAnalysisModel
        if (explicit != null) explicit(model) else activityViewModel()?.setAnalysisModel(model)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = tokens.radiusModal, topEnd = tokens.radiusModal)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = tokens.spacingMd)
                .padding(bottom = tokens.spacingMd)
                .testTag("model_preset_sheet"),
            verticalArrangement = Arrangement.spacedBy(tokens.spacingSm)
        ) {
            Text(
                text = lexiString("model_sheet_title", "Modelo", currentLanguage),
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary
            )
            Text(
                text = "${resolveAiProviderLabel(llmConfig)} · ${resolveModelChipLabel(llmConfig)}",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            specs.forEach { spec ->
                val action = resolveModelPresetAction(
                    preset = spec.preset,
                    config = llmConfig,
                    availableGeminiModels = availableGeminiModels,
                    nativeInstalledModels = nativeCandidates,
                    totalDeviceRamBytes = totalDeviceRamBytes
                )
                val enabled = action != null && !isGenerating
                val selected = spec.preset == activePreset
                val nativeTargetLabel = (action as? ModelPresetAction.ActivateNativeModel)?.let { native ->
                    NativeLlmModelSpec.findById(native.modelId)?.displayName ?: native.modelId
                }
                LexiModelPresetCard(
                    spec = spec,
                    selected = selected,
                    enabled = enabled,
                    highlightOnDevice = isOnDevice,
                    showManualHint = action == null,
                    theme = theme,
                    currentLanguage = currentLanguage,
                    targetLabel = nativeTargetLabel,
                    manualHint = if (isOnDevice) {
                        lexiString(
                            "model_preset_native_hint",
                            "Baixe um modelo offline em Ajustes › IA para usar este preset.",
                            currentLanguage
                        )
                    } else {
                        null
                    },
                    onClick = {
                        when (action) {
                            is ModelPresetAction.SelectGeminiModel -> {
                                onSelectGeminiModel(action.model)
                                applyAnalysisModel(resolveGeminiPresetAnalysisModel(spec.preset))
                            }
                            is ModelPresetAction.SetCustomModels ->
                                onUpdateCustomModels(action.primaryModel, action.fallbackModels)
                            is ModelPresetAction.ActivateNativeModel -> applyNative(action)
                            null -> Unit
                        }
                        if (action != null) {
                            // Guarda o preset escolhido: dois presets podem gerar o mesmo modelo
                            // (ex.: Qualidade sem gemini-2.5-pro), então não basta inferir pelo id.
                            val choice = StoredModelPresetChoice(
                                provider = llmConfig.provider,
                                preset = spec.preset,
                                signature = modelPresetSignatureAfter(action, llmConfig)
                            )
                            ModelPresetPreferences.save(context, choice)
                            storedChoice = choice
                        }
                        onDismiss()
                    }
                )
            }

            HorizontalDivider(
                thickness = tokens.borderHairline,
                color = colors.border,
                modifier = Modifier.padding(vertical = tokens.spacingXs)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm)
            ) {
                Text(
                    text = lexiString("model_sheet_provider", "Provedor", currentLanguage),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary,
                    modifier = Modifier.weight(1f)
                )
                LexiProviderSelector(
                    llmConfig = llmConfig,
                    availableGeminiModels = availableGeminiModels,
                    isGenerating = isGenerating,
                    theme = theme,
                    currentLanguage = currentLanguage,
                    onSelectProvider = onSelectProvider,
                    onSelectGeminiModel = onSelectGeminiModel,
                    onOpenAiSettings = {
                        onDismiss()
                        onOpenAiSettings()
                    },
                    chipTestTag = "model_sheet_provider_selector"
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = tokens.touchTargetMin)
                    .clip(RoundedCornerShape(tokens.radiusSmall))
                    .bouncingClickable {
                        onDismiss()
                        onOpenAiSettings()
                    }
                    .padding(horizontal = tokens.spacingXs)
                    .testTag("model_sheet_open_settings"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = I18n.t("provider_configure_more", currentLanguage),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.accent
                )
            }
        }
    }
}

@Composable
private fun LexiModelPresetCard(
    spec: LexiModelPresetSpec,
    selected: Boolean,
    enabled: Boolean,
    highlightOnDevice: Boolean,
    showManualHint: Boolean,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onClick: () -> Unit,
    /** Modelo que o preset vai ativar (on-device), exibido abaixo das descrições. */
    targetLabel: String? = null,
    /** Texto da dica quando o preset não se aplica automaticamente (null = dica genérica). */
    manualHint: String? = null
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val cloudLabel = lexiString("model_preset_cloud", "Nuvem", currentLanguage)
    val deviceLabel = lexiString("model_preset_on_device", "No aparelho", currentLanguage)
    Surface(
        color = if (selected) colors.accentSoft else colors.card,
        shape = RoundedCornerShape(tokens.radiusMedium),
        border = BorderStroke(tokens.borderHairline, if (selected) colors.accent else colors.border),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = tokens.touchTargetMin)
            .clip(RoundedCornerShape(tokens.radiusMedium))
            .alpha(if (enabled || showManualHint) 1f else 0.55f)
            .bouncingClickable(enabled = enabled, onClick = onClick)
            .testTag(spec.preset.testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = tokens.spacingMd, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) colors.accent else colors.textPrimary
                )
                Text(
                    text = "$cloudLabel: ${spec.cloudDescription}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (highlightOnDevice) colors.textSecondary else colors.textPrimary
                )
                Text(
                    text = "$deviceLabel: ${spec.onDeviceDescription}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (highlightOnDevice) colors.textPrimary else colors.textSecondary
                )
                if (!targetLabel.isNullOrBlank()) {
                    Text(
                        text = "${lexiString("model_preset_uses", "Usará", currentLanguage)}: $targetLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) colors.accent else colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (showManualHint) {
                    Text(
                        text = manualHint ?: lexiString(
                            "model_preset_manual_hint",
                            "Para este provedor, escolha o modelo em Ajustes › IA.",
                            currentLanguage
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
