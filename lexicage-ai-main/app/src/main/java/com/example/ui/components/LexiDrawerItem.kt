package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ThemeConfig
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import androidx.compose.material3.MaterialTheme

/**
 * Item canônico de navegação do Drawer (Atelier Editorial Ancorado).
 * Preserva alvo mínimo >= 48.dp, feedback tátil `bouncingClickable` e destaque `accentSoft`/`accent` em `radiusPill`.
 */
@Composable
fun LexiDrawerItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    theme: ThemeConfig,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    leadingEmoji: String? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val shape = RoundedCornerShape(tokens.radiusPill)
    val bgColor = if (selected) colors.accentSoft else Color.Transparent
    val contentColor = if (selected) colors.accent else colors.textPrimary
    val iconColor = if (selected) colors.accent else colors.textSecondary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = tokens.touchTargetMin)
            .clip(shape)
            .background(bgColor)
            .bouncingClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
        } else if (!leadingEmoji.isNullOrBlank()) {
            Text(
                text = leadingEmoji,
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.width(10.dp))
        }

        Text(
            text = label,
            fontFamily = LexiFonts.Ui,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(4.dp))
            trailingContent()
        }
    }
}
