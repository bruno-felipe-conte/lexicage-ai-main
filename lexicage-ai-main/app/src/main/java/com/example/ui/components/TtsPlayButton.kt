package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ThemeConfig
import com.example.ui.perf.intentPrefetch
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import androidx.compose.material3.MaterialTheme

/**
 * Botão reutilizável de reprodução TTS com alvo mínimo de 48dp e suporte a prefetch (Parte B).
 */
@Composable
fun TtsPlayButton(
    textToSpeak: String,
    theme: ThemeConfig,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "Ouvir pronúncia",
    label: String? = null,
    prefetchKey: Any = textToSpeak,
    onPrefetch: ((String) -> Unit)? = null,
    testTagValue: String = "tts_play_button"
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val enabled = textToSpeak.isNotBlank()

    val prefetchModifier = if (onPrefetch != null && enabled) {
        Modifier.intentPrefetch(key = prefetchKey) { onPrefetch(textToSpeak) }
    } else {
        Modifier
    }

    if (label.isNullOrBlank()) {
        Surface(
            color = colors.accentSoft,
            shape = CircleShape,
            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.25f)),
            modifier = modifier
                .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                .clip(CircleShape)
                .then(prefetchModifier)
                .bouncingClickable(enabled = enabled) { onSpeak(textToSpeak) }
                .testTag(testTagValue)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = contentDescription,
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    } else {
        Surface(
            color = colors.accentSoft,
            shape = RoundedCornerShape(tokens.radiusPill),
            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.28f)),
            modifier = modifier
                .heightIn(min = tokens.touchTargetMin)
                .then(prefetchModifier)
                .bouncingClickable(enabled = enabled) { onSpeak(textToSpeak) }
                .testTag(testTagValue)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = contentDescription,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
