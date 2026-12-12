package com.example.ui.lexico

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AppLanguage
import com.example.data.I18n
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.ui.FilterPill
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiGlassModalContainer
import com.example.ui.components.LexiPillBadge
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.perf.intentPrefetch
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable

/**
 * Conteúdo modular do Palácio da Memória (5 Cômodos CEFR A1..C1) com I18n PT/IT (ADR-0009).
 */
fun LazyListScope.palaceContentItems(
    lemmasCount: Int,
    palaceRoomsMap: Map<String, List<LemmaItem>>,
    selectedPalaceRoom: String?,
    onSelectPalaceRoom: (String?) -> Unit,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onSelectLemmaId: (String) -> Unit,
    onSpeakText: (String) -> Unit
) {
    val palaceRooms = listOf(
        "A1" to "Vestíbulo A1",
        "A2" to "Biblioteca A2",
        "B1" to "Galeria B1",
        "B2" to "Observatório B2",
        "C1" to "Torre C1"
    )

    item(key = "palace_rooms_selector") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("palace_rooms_row"),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterPill(
                label = "${I18n.t("filter_all", currentLanguage)} ($lemmasCount)",
                isSelected = selectedPalaceRoom == null,
                theme = theme,
                onClick = { onSelectPalaceRoom(null) }
            )
            palaceRooms.forEach { (code, title) ->
                val count = palaceRoomsMap[code]?.size ?: 0
                Box(modifier = Modifier.testTag("palace_room_tab_$code")) {
                    FilterPill(
                        label = "$title ($count)",
                        isSelected = selectedPalaceRoom == code,
                        theme = theme,
                        onClick = {
                            onSelectPalaceRoom(if (selectedPalaceRoom == code) null else code)
                        }
                    )
                }
            }
        }
    }

    val roomsToRender = if (selectedPalaceRoom != null) {
        palaceRooms.filter { it.first == selectedPalaceRoom }
    } else {
        palaceRooms
    }

    roomsToRender.forEach { (roomCode, roomTitle) ->
        val roomWords = palaceRoomsMap[roomCode].orEmpty()
        val consolidatedCount = roomWords.count { it.clarityTier >= 3 }

        item(key = "palace_header_$roomCode") {
            val colors = theme.colors
            val tokens = LocalLexiTokens.current
            val typo = MaterialTheme.typography
            LexiSurfaceCard(
                theme = theme,
                translucent = false,
                cornerRadius = tokens.radiusLarge,
                contentPadding = 16.dp,
                modifier = Modifier.testTag("palace_room_header_$roomCode")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = roomTitle,
                            style = typo.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "${roomWords.size} palavras · $consolidatedCount consolidadas",
                            style = typo.labelMedium,
                            color = colors.textSecondary
                        )
                    }
                    LexiPillBadge(
                        text = roomCode,
                        containerColor = colors.accentSoft,
                        contentColor = colors.accent
                    )
                }
            }
        }

        if (roomWords.isEmpty() && selectedPalaceRoom == roomCode) {
            item(key = "palace_empty_$roomCode") {
                val colors = theme.colors
                val tokens = LocalLexiTokens.current
                val typo = MaterialTheme.typography
                LexiSurfaceCard(
                    theme = theme,
                    translucent = false,
                    cornerRadius = tokens.radiusLarge,
                    contentPadding = 20.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("palace_empty_state_$roomCode")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = roomTitle,
                            style = typo.titleMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Este cômodo ainda está silencioso. Conforme você conversar com o tutor na aba Conversa e explorar temas deste nível, novos lemas serão guardados aqui no seu palácio mental.",
                            style = typo.bodyMedium,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(roomWords, key = { "palace_${it.id}" }) { wordItem ->
                PalaceWordCardModular(
                    item = wordItem,
                    theme = theme,
                    currentLanguage = currentLanguage,
                    onClick = { onSelectLemmaId(wordItem.id) },
                    onSpeak = { onSpeakText(wordItem.lemma) }
                )
            }
        }
    }

    item(key = "palace_bottom_spacer") { Spacer(modifier = Modifier.height(18.dp)) }
}

@Composable
fun PalaceWordCardModular(
    item: LemmaItem,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onClick: () -> Unit,
    onSpeak: () -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val typo = MaterialTheme.typography
    val tier = item.clarityTier.coerceIn(1, 4)
    val tierLabel = when (tier) {
        1 -> I18n.t("tier_1_fog", currentLanguage)
        2 -> I18n.t("tier_2_fixing", currentLanguage)
        3 -> I18n.t("tier_3_familiar", currentLanguage)
        else -> I18n.t("tier_4_mastered", currentLanguage)
    }
    val borderColor = when (tier) {
        4 -> colors.accent
        3 -> colors.border
        else -> colors.border.copy(alpha = 0.7f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(tokens.radiusLarge))
            .background(colors.card)
            .then(
                if (tier == 1) {
                    Modifier.drawBehind {
                        drawRoundRect(
                            color = borderColor,
                            style = Stroke(
                                width = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                            ),
                            cornerRadius = CornerRadius(tokens.radiusLarge.toPx())
                        )
                    }
                } else {
                    Modifier.border(
                        width = if (tier == 4) 1.5.dp else 1.dp,
                        color = borderColor,
                        shape = RoundedCornerShape(tokens.radiusLarge)
                    )
                }
            )
            .bouncingClickable { onClick() }
            .padding(16.dp)
            .testTag("palace_word_card_${item.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(tokens.touchTargetMin)
                        .clip(CircleShape)
                        .background(colors.accentSoft)
                        .bouncingClickable { onSpeak() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = I18n.t("listen_pronunciation", currentLanguage),
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = item.lemma,
                        style = typo.titleLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = item.translation.ifBlank { I18n.t("translation_pending", currentLanguage) },
                        style = typo.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }

            LexiPillBadge(
                text = tierLabel,
                containerColor = if (tier == 4) colors.accentSoft else colors.surface,
                contentColor = if (tier == 4) colors.accent else colors.textSecondary
            )
        }
    }
}

@Composable
fun PalaceWordDetailDialogModular(
    item: LemmaItem,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onDismiss: () -> Unit,
    onSpeak: () -> Unit,
    onPracticeInChat: () -> Unit,
    onOpenEnrichedCard: (() -> Unit)? = null,
    onPrefetchAudio: (String) -> Unit = {}
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val typo = MaterialTheme.typography

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LexiGlassModalContainer(
            theme = theme,
            cornerRadius = tokens.radiusModal,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("palace_word_modal")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(tokens.touchTargetMin)
                                .clip(CircleShape)
                                .background(colors.accentSoft)
                                .intentPrefetch(item.lemma) { onPrefetchAudio(item.lemma) }
                                .bouncingClickable { onSpeak() }
                                .testTag("palace_modal_tts"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = I18n.t("listen_pronunciation", currentLanguage),
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = item.lemma,
                                style = typo.titleLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "${item.pos} • ${item.cefrRoom} • Clarity Tier ${item.clarityTier}/4",
                                style = typo.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(tokens.touchTargetMin)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = I18n.t("close", currentLanguage),
                            tint = colors.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "${I18n.t("meaning_prefix", currentLanguage)} ${item.translation.ifBlank { I18n.t("translation_pending", currentLanguage) }}",
                    style = typo.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )

                if (item.exampleSentence.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .background(colors.surface)
                            .border(1.dp, colors.border, MaterialTheme.shapes.small)
                            .padding(12.dp)
                    ) {
                        Column {
                            Text(
                                text = I18n.t("recorded_context_label", currentLanguage),
                                style = typo.labelSmall,
                                color = colors.accent
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "“${item.exampleSentence}”",
                                style = typo.bodyLarge,
                                fontStyle = FontStyle.Italic,
                                color = colors.textPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (onOpenEnrichedCard != null) {
                    LexiActionButton(
                        text = "Card completo & Verbo",
                        outlined = true,
                        contentColor = colors.accent,
                        onClick = onOpenEnrichedCard,
                        theme = theme,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("palace_open_enriched_card_btn")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                LexiActionButton(
                    text = I18n.t("practice_in_chat", currentLanguage),
                    icon = Icons.Default.AutoAwesome,
                    onClick = onPracticeInChat,
                    theme = theme,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("palace_practice_in_chat_button")
                )
            }
        }
    }
}
