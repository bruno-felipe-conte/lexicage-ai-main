package com.example.ui.ajustes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLanguage
import com.example.data.TetrisBackgroundStyle
import com.example.data.TetrisBoardSize
import com.example.data.WritingPracticeMode
import com.example.data.language.LanguagePresetRegistry
import com.example.data.language.UserLanguagesState
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.model.ThemeConfig
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import com.example.ui.theme.chipLabel

/**
 * Categorias principais da tela de Configurações estilo Android (E49 / RF-120).
 */
@Immutable
enum class SettingsCategory(
    val testTag: String,
    val icon: ImageVector
) {
    PRACTICE(
        testTag = "settings_category_practice",
        icon = Icons.Filled.EditNote
    ),
    LANGUAGES(
        testTag = "settings_category_languages",
        icon = Icons.Filled.Translate
    ),
    APPEARANCE(
        testTag = "settings_category_appearance",
        icon = Icons.Filled.Palette
    ),
    VOICE_AUDIO(
        testTag = "settings_category_voice",
        icon = Icons.Filled.RecordVoiceOver
    ),
    AI_TUTOR(
        testTag = "settings_category_ai",
        icon = Icons.Filled.AutoAwesome
    ),
    DATA(
        testTag = "settings_category_data",
        icon = Icons.Filled.Storage
    )
}

/**
 * Ajustes achatado (P14): 5 categorias principais na raiz, nesta ordem.
 * [SettingsCategory.DATA] fica no grupo recolhível "Avançado" junto dos atalhos técnicos.
 */
val PRIMARY_SETTINGS_CATEGORIES: List<SettingsCategory> = listOf(
    SettingsCategory.PRACTICE,
    SettingsCategory.LANGUAGES,
    SettingsCategory.AI_TUTOR,
    SettingsCategory.VOICE_AUDIO,
    SettingsCategory.APPEARANCE
)

/** Categorias exibidas no grupo "Avançado" da raiz de Ajustes. */
val ADVANCED_GROUP_SETTINGS_CATEGORIES: List<SettingsCategory> = listOf(SettingsCategory.DATA)

/** `true` para as 5 categorias principais da raiz de Ajustes. */
val SettingsCategory.isPrimary: Boolean
    get() = this in PRIMARY_SETTINGS_CATEGORIES

@Immutable
data class SettingsCategoryUiModel(
    val category: SettingsCategory,
    val title: String,
    val summary: String
)

fun buildSettingsCategorySummaries(
    currentLanguage: AppLanguage,
    writingPracticeMode: WritingPracticeMode,
    dailyWordGoal: Int,
    userLanguagesState: UserLanguagesState,
    currentTheme: ThemeConfig,
    tetrisBoardSize: TetrisBoardSize,
    llmConfig: LLMConfig,
    consolidatedCount: Int,
    masteredCount: Int,
    activeNativeModelId: String? = null
): List<SettingsCategoryUiModel> {
    val writingModeLabel = when (writingPracticeMode) {
        WritingPracticeMode.TYPED -> "digitada"
        WritingPracticeMode.HANDWRITING -> "à mão"
    }
    val practiceSummary = com.example.data.I18n.formatOr(
        "settings_category_practice_summary",
        "Meta $dailyWordGoal palavras/dia · Revisões · Escrita $writingModeLabel",
        dailyWordGoal,
        writingModeLabel
    )

    val activePreset = userLanguagesState.activeLanguageCode?.let {
        com.example.core.language.LanguageCatalog.entryOrNull(it)
    }
    val count = userLanguagesState.addedLanguageCodes.size
    val languagesSummary = if (activePreset == null) {
        "Nenhum idioma selecionado · escolha o que quer estudar"
    } else {
        "${activePreset.displayNamePt} ativo · $count idioma(s)"
    }

    val boardDimLabel = "${tetrisBoardSize.cols}×${tetrisBoardSize.rows}"
    val appearanceSummary = "${currentTheme.themeName} · Tetris $boardDimLabel"

    val voiceSummary = "Velocidade de leitura, escolha de voz e cache offline"

    val nativeLabel = activeNativeModelId?.takeIf { it.isNotBlank() } ?: "No aparelho"
    val geminiLabel = llmConfig.geminiSelectedModel.ifBlank { com.example.data.llm.LlmModelDefaults.DEFAULT_GEMINI_MODEL }
    val aiSummary = when (llmConfig.provider) {
        LLMProvider.NATIVE -> "Offline no aparelho · $nativeLabel"
        LLMProvider.GEMINI -> "Nuvem · Gemini ($geminiLabel)"
        LLMProvider.CUSTOM_API -> "Nuvem · OpenAI-compat (${llmConfig.customPrimaryModel})"
        LLMProvider.OLLAMA -> "Local · Ollama (${llmConfig.ollamaModel})"
    }

    val dataSummary = com.example.data.I18n.formatOr(
        "settings_category_data_summary",
        "Consolidadas: $consolidatedCount · Dominadas: $masteredCount · Backup e diagnóstico",
        consolidatedCount,
        masteredCount
    )

    // Ordem da raiz achatada (P14): Progresso, Idiomas, IA e Modelos, Voz, Aparência; Dados no grupo Avançado.
    return listOf(
        SettingsCategoryUiModel(
            category = SettingsCategory.PRACTICE,
            title = com.example.data.I18n.tOr("settings_category_practice_title", "Progresso", currentLanguage),
            summary = practiceSummary
        ),
        SettingsCategoryUiModel(
            category = SettingsCategory.LANGUAGES,
            title = "Idiomas",
            summary = languagesSummary
        ),
        SettingsCategoryUiModel(
            category = SettingsCategory.AI_TUTOR,
            title = com.example.data.I18n.tOr("settings_category_ai_title", "IA e Modelos", currentLanguage),
            summary = aiSummary
        ),
        SettingsCategoryUiModel(
            category = SettingsCategory.VOICE_AUDIO,
            title = com.example.data.I18n.tOr("settings_category_voice_title", "Voz", currentLanguage),
            summary = voiceSummary
        ),
        SettingsCategoryUiModel(
            category = SettingsCategory.APPEARANCE,
            title = "Aparência",
            summary = appearanceSummary
        ),
        SettingsCategoryUiModel(
            category = SettingsCategory.DATA,
            title = com.example.data.I18n.tOr("settings_category_data_title", "Dados e backup", currentLanguage),
            summary = dataSummary
        )
    )
}

@Composable
fun SettingsCategoryRow(
    item: SettingsCategoryUiModel,
    theme: ThemeConfig,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SettingsNavigationRow(
        title = item.title,
        summary = item.summary,
        icon = item.category.icon,
        testTag = item.category.testTag,
        theme = theme,
        onClick = onClick,
        modifier = modifier
    )
}

/**
 * Linha de navegação da raiz de Ajustes (ícone + título + resumo + chevron), alvo >= 48dp.
 * Base visual de [SettingsCategoryRow]; usada também em "Ferramentas" e nos atalhos de "Avançado".
 */
@Composable
fun SettingsNavigationRow(
    title: String,
    summary: String,
    icon: ImageVector,
    testTag: String,
    theme: ThemeConfig,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = tokens.touchTargetMin)
                .clip(RoundedCornerShape(tokens.radiusSmall))
                .bouncingClickable(
                    role = Role.Button,
                    onClick = onClick
                )
                .padding(horizontal = 6.dp, vertical = 10.dp)
                .testTag(testTag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = colors.accentSoft,
                shape = RoundedCornerShape(tokens.radiusSmall),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 2
                )
                Text(
                    text = summary,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.chipLabel,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
        HorizontalDivider(
            color = colors.border.copy(alpha = 0.4f),
            thickness = 0.5.dp
        )
    }
}

/** Rótulo discreto de grupo na raiz de Ajustes (ex.: "Ferramentas"). */
@Composable
fun SettingsGroupLabel(
    title: String,
    theme: ThemeConfig,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = theme.colors.textSecondary,
        modifier = modifier.padding(top = 10.dp, start = 6.dp)
    )
}

/**
 * Cabeçalho recolhível de grupo (ex.: "Avançado"), alvo >= 48dp, com semântica de botão.
 */
@Composable
fun SettingsCollapsibleGroupHeader(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    theme: ThemeConfig,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .heightIn(min = tokens.touchTargetMin)
            .clip(RoundedCornerShape(tokens.radiusSmall))
            .bouncingClickable(
                role = Role.Button,
                onClick = onToggle
            )
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = if (expanded) {
                com.example.data.I18n.formatOr("settings_group_collapse_a11y", "Recolher $title", title)
            } else {
                com.example.data.I18n.formatOr("settings_group_expand_a11y", "Expandir $title", title)
            },
            tint = colors.textSecondary,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun SettingsCategorySubScreenHeader(
    title: String,
    backContentDescription: String,
    theme: ThemeConfig,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .testTag("settings_category_top_bar"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .clip(RoundedCornerShape(tokens.radiusMedium))
                .bouncingClickable(
                    role = Role.Button,
                    onClick = onBack
                )
                .testTag("settings_category_back_btn"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = backContentDescription,
                tint = colors.textPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
