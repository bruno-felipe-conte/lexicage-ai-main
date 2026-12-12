package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLanguage
import com.example.data.I18n
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.model.ThemeConfig
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable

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
        val raw = config.geminiSelectedModel.trim().ifBlank { "gemini-2.5-flash" }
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
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val configured = remember(llmConfig) { isAiProviderConfigured(llmConfig) }
    val providerLabel = remember(llmConfig) { resolveAiProviderLabel(llmConfig) }
    val shortModelLabel = remember(llmConfig) { resolveAiModelShortName(llmConfig) }
    val geminiModels = remember(availableGeminiModels, llmConfig.geminiSelectedModel) {
        val base = availableGeminiModels.ifEmpty {
            listOf(llmConfig.geminiSelectedModel.ifBlank { "gemini-2.5-flash" })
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
                .testTag("chat_ai_status_chip"),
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
                        fontSize = 12.5.sp,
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
                            fontSize = 12.sp,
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
                        fontSize = 11.5.sp,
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
                                fontSize = 13.sp,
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
                                    fontSize = 12.sp,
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
                            fontSize = 13.sp,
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
                            fontSize = 13.sp,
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
                            fontSize = 13.sp,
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
                            fontSize = 13.sp,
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
