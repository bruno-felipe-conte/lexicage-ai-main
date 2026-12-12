package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ThemeConfig
import com.example.ui.theme.LocalLexiTokens

/**
 * Estado vazio exibido quando o usuário ainda não configurou um idioma de estudo (Parte A3).
 */
@Composable
fun TargetLanguageEmptyState(
    theme: ThemeConfig,
    onGoToSettings: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.study_lang_empty_title),
    description: String = stringResource(R.string.study_lang_empty_desc),
    ctaLabel: String = stringResource(R.string.study_lang_go_to_settings)
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val typo = MaterialTheme.typography

    LexiSurfaceCard(
        theme = theme,
        translucent = false,
        cornerRadius = tokens.radiusLarge,
        contentPadding = 20.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("target_language_empty_state")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = colors.accentSoft,
                shape = CircleShape,
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Text(
                text = title,
                style = typo.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )

            Text(
                text = description,
                style = typo.bodySmall,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            LexiActionButton(
                text = ctaLabel,
                icon = Icons.Default.Language,
                onClick = onGoToSettings,
                theme = theme,
                emphasis = ActionEmphasis.PRIMARY,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = tokens.touchTargetMin)
                    .testTag("btn_go_to_study_language_settings")
            )
        }
    }
}
