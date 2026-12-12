package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.language.LanguageCatalog
import com.example.model.ThemeConfig
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import androidx.compose.material3.MaterialTheme
import com.example.ui.theme.chipLabel

@Immutable
data class LexiLanguageOption(
    val code: String,
    val flagEmoji: String,
    val title: String,
    val subtitle: String? = null,
    val testTag: String
)

/**
 * Seletor de idiomas em formato de gaveta expansível inline (acordeão),
 * seguindo os tokens do Design System Atelier Editorial Ancorado e alvos >= 48dp.
 */
@Composable
fun LexiLanguageDrawerSelector(
    theme: ThemeConfig,
    options: List<LexiLanguageOption>,
    selectedCode: String?,
    onSelect: (LexiLanguageOption) -> Unit,
    placeholderText: String,
    modifier: Modifier = Modifier,
    toggleTestTag: String = "language_drawer_toggle",
    listTestTag: String = "language_drawer_list",
    initiallyExpanded: Boolean = false,
    collapseOnSelect: Boolean = true,
    maxDrawerHeightDp: Int = 260
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    var expanded by rememberSaveable(toggleTestTag, initiallyExpanded) {
        mutableStateOf(initiallyExpanded)
    }

    val normalizedSelected = remember(selectedCode) {
        selectedCode?.let { LanguageCatalog.normalizeToBcp47(it) ?: it }
    }
    val selectedOption = remember(options, selectedCode, normalizedSelected) {
        if (selectedCode.isNullOrBlank()) {
            null
        } else {
            options.firstOrNull { opt ->
                val optNorm = LanguageCatalog.normalizeToBcp47(opt.code) ?: opt.code
                opt.code.equals(selectedCode, ignoreCase = true) ||
                    (normalizedSelected != null && optNorm.equals(normalizedSelected, ignoreCase = true))
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            color = if (selectedOption != null) colors.accentSoft else colors.background,
            shape = RoundedCornerShape(tokens.radiusSmall),
            border = BorderStroke(
                tokens.borderHairline,
                if (expanded || selectedOption != null) colors.accent else colors.border
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = tokens.touchTargetMin)
                .clip(RoundedCornerShape(tokens.radiusSmall))
                .bouncingClickable { expanded = !expanded }
                .testTag(toggleTestTag)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (selectedOption != null) {
                    Text(text = selectedOption.flagEmoji, style = MaterialTheme.typography.titleLarge)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedOption.title,
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.chipLabel,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!selectedOption.subtitle.isNullOrBlank()) {
                            Text(
                                text = selectedOption.subtitle,
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Icon(
                        imageVector = Icons.Filled.Language,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = placeholderText,
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.chipLabel,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Recolher idiomas" else "Expandir idiomas",
                    tint = if (expanded || selectedOption != null) colors.accent else colors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        AnimatedVisibility(visible = expanded && options.isNotEmpty()) {
            Surface(
                color = colors.card,
                shape = RoundedCornerShape(tokens.radiusSmall),
                border = BorderStroke(tokens.borderHairline, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxDrawerHeightDp.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(4.dp)
                        .testTag(listTestTag),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    options.forEachIndexed { index, option ->
                        val isOptionSelected = selectedOption?.code?.equals(option.code, ignoreCase = true) == true
                        Surface(
                            color = if (isOptionSelected) colors.accentSoft else colors.surface,
                            shape = RoundedCornerShape(tokens.radiusSmall),
                            border = BorderStroke(
                                tokens.borderHairline,
                                if (isOptionSelected) colors.accent else colors.border.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = tokens.touchTargetMin)
                                .clip(RoundedCornerShape(tokens.radiusSmall))
                                .bouncingClickable {
                                    onSelect(option)
                                    if (collapseOnSelect) {
                                        expanded = false
                                    }
                                }
                                .testTag(option.testTag)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(text = option.flagEmoji, style = MaterialTheme.typography.titleLarge)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = option.title,
                                        fontFamily = LexiFonts.Ui,
                                        style = MaterialTheme.typography.chipLabel,
                                        fontWeight = if (isOptionSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isOptionSelected) colors.accent else colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!option.subtitle.isNullOrBlank()) {
                                        Text(
                                            text = option.subtitle,
                                            fontFamily = LexiFonts.Ui,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (isOptionSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selecionado",
                                        tint = colors.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        if (index < options.lastIndex) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = colors.border.copy(alpha = 0.25f)
                            )
                        }
                    }
                }
            }
        }
    }
}
