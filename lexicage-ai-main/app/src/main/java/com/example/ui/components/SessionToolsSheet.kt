package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.I18n
import com.example.data.PluginDescriptor
import com.example.model.ThemeConfig
import com.example.ui.theme.LocalLexiTokens

/**
 * Uma ação do sheet "Ferramentas da sessão" (P15).
 * [isToggle] = liga/desliga (mostra um Switch e anuncia o estado ao TalkBack);
 * caso contrário é uma ação única (abre algo e normalmente fecha o sheet).
 * [testTag] (opcional) é aplicada ao nó clicável da linha; nesse caso a tag padrão
 * `session_tool_<id>` passa a ficar num contêiner externo, para que ambas existam uma única vez
 * (ex.: controles que migraram do cabeçalho da Conversa mantêm `chat_tetris_toggle_btn` etc.).
 */
@Immutable
data class SessionToolItem(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val subtitle: String? = null,
    val isToggle: Boolean = false,
    val isActive: Boolean = false,
    val enabled: Boolean = true,
    val testTag: String? = null
)

/** Grupo rotulado de ferramentas (ex.: "Prática", "Dicas", "Áudio e leitura"). */
@Immutable
data class SessionToolGroup(
    val title: String,
    val items: List<SessionToolItem>
)

/**
 * Sheet não modal "Ferramentas da sessão", aberto pelo "+" do composer da Conversa (P15).
 * Reúne num só lugar o que antes competia como overlays/toggles soltos: Tetris, dicas, áudio
 * e os plugins instalados. Segue a regra de 1 painel por vez da Conversa: quem chama decide
 * onde alinhá-lo (normalmente `Alignment.BottomCenter`, acima do composer) via [modifier].
 */
@Composable
fun SessionToolsSheet(
    theme: ThemeConfig,
    groups: List<SessionToolGroup>,
    plugins: List<PluginDescriptor>,
    onToolClick: (SessionToolItem) -> Unit,
    onPluginClick: (PluginDescriptor) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = I18n.tOr("session_tools_title", "Ferramentas da sessão"),
    pluginsTitle: String = I18n.tOr("session_tools_plugins_title", "Plugins instalados"),
    emptyPluginsLabel: String = I18n.tOr(
        "session_tools_plugins_empty",
        "Nenhum plugin instalado. Instale na loja de Ferramentas."
    ),
    mentionHint: String = I18n.tOr("session_tools_mention_hint", "Dica: digite @nome no campo para abrir um plugin.")
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    Surface(
        color = colors.card,
        shape = RoundedCornerShape(topStart = tokens.radiusModal, topEnd = tokens.radiusModal),
        border = BorderStroke(tokens.borderHairline, colors.border),
        shadowElevation = tokens.elevationFloating,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp)
            .semantics { paneTitle = title }
            .testTag("session_tools_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = tokens.spacingMd, vertical = tokens.spacingSm),
            verticalArrangement = Arrangement.spacedBy(tokens.spacingXs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                        .testTag("session_tools_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = I18n.tOr("session_tools_close_a11y", "Fechar ferramentas"),
                        tint = colors.textSecondary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(tokens.spacingXs)
            ) {
                groups.filter { it.items.isNotEmpty() }.forEach { group ->
                    SessionToolsSectionLabel(text = group.title, theme = theme)
                    group.items.forEach { item ->
                        SessionToolRow(
                            item = item,
                            theme = theme,
                            onClick = { onToolClick(item) }
                        )
                    }
                }

                SessionToolsSectionLabel(text = pluginsTitle, theme = theme)
                if (plugins.isEmpty()) {
                    Text(
                        text = emptyPluginsLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier
                            .padding(horizontal = tokens.spacingSm, vertical = tokens.spacingXs)
                            .testTag("session_tools_plugins_empty")
                    )
                } else {
                    plugins.forEach { plugin ->
                        SessionPluginRow(
                            plugin = plugin,
                            theme = theme,
                            onClick = { onPluginClick(plugin) }
                        )
                    }
                    Text(
                        text = mentionHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = tokens.spacingSm, vertical = tokens.spacingXs)
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionToolsSectionLabel(text: String, theme: ThemeConfig) {
    val tokens = LocalLexiTokens.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = theme.colors.textSecondary,
        modifier = Modifier.padding(start = tokens.spacingSm, top = tokens.spacingSm, bottom = tokens.spacingXs)
    )
}

@Composable
private fun SessionToolRow(
    item: SessionToolItem,
    theme: ThemeConfig,
    onClick: () -> Unit
) {
    val stateLabel = if (item.isActive) {
        I18n.tOr("session_tool_state_on", "Ativado")
    } else {
        I18n.tOr("session_tool_state_off", "Desativado")
    }
    val defaultTag = "session_tool_${item.id}"
    val customTag = item.testTag
    if (customTag != null) {
        // Contêiner externo preserva a tag padrão; o nó clicável recebe a tag customizada.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(defaultTag)
        ) {
            SessionToolRowContent(
                item = item,
                theme = theme,
                stateLabel = stateLabel,
                rowTag = customTag,
                onClick = onClick
            )
        }
    } else {
        SessionToolRowContent(
            item = item,
            theme = theme,
            stateLabel = stateLabel,
            rowTag = defaultTag,
            onClick = onClick
        )
    }
}

@Composable
private fun SessionToolRowContent(
    item: SessionToolItem,
    theme: ThemeConfig,
    stateLabel: String,
    rowTag: String,
    onClick: () -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = tokens.touchTargetMin)
            .clip(RoundedCornerShape(tokens.radiusSmall))
            .background(if (item.isToggle && item.isActive) colors.accentSoft else Color.Transparent)
            .bouncingClickable(
                enabled = item.enabled,
                role = if (item.isToggle) Role.Switch else Role.Button,
                onClick = onClick
            )
            .then(
                if (item.isToggle) {
                    Modifier.semantics {
                        stateDescription = stateLabel
                        toggleableState = ToggleableState(item.isActive)
                    }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = tokens.spacingSm, vertical = tokens.spacingXs)
            .testTag(rowTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm + tokens.spacingXs)
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = when {
                !item.enabled -> colors.textSecondary.copy(alpha = 0.5f)
                item.isActive -> colors.accent
                else -> colors.textSecondary
            },
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelLarge,
                color = if (item.enabled) colors.textPrimary else colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            item.subtitle?.takeIf { it.isNotBlank() }?.let { subtitle ->
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (item.isToggle) {
            // Somente visual: o clique é tratado pela linha inteira (alvo >= 48dp).
            Switch(
                checked = item.isActive,
                onCheckedChange = null,
                enabled = item.enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.card,
                    checkedTrackColor = colors.accent,
                    uncheckedThumbColor = colors.textSecondary,
                    uncheckedTrackColor = colors.surface,
                    uncheckedBorderColor = colors.border
                )
            )
        }
    }
}

@Composable
private fun SessionPluginRow(
    plugin: PluginDescriptor,
    theme: ThemeConfig,
    onClick: () -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = tokens.touchTargetMin)
            .clip(RoundedCornerShape(tokens.radiusSmall))
            .bouncingClickable(onClick = onClick)
            .padding(horizontal = tokens.spacingSm, vertical = tokens.spacingXs)
            .testTag("session_tool_plugin_${plugin.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm + tokens.spacingXs)
    ) {
        Text(
            text = plugin.iconGlyph,
            style = MaterialTheme.typography.titleMedium,
            color = colors.accent
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = plugin.namePt,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (plugin.shortBadgePt.isNotBlank()) {
                Text(
                    text = plugin.shortBadgePt,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
