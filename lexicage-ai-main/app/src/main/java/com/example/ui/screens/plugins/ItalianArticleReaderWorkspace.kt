package com.example.ui.screens.plugins

import com.example.ui.theme.onColorFor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LexiCoreBridge
import com.example.data.PluginRegistry
import com.example.model.ThemeConfig
import com.example.ui.components.ActionEmphasis
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.components.horizontalEdgeFade
import com.example.ui.perf.intentPrefetch
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItalianArticleReaderWorkspace(
    bridge: LexiCoreBridge,
    currentTheme: ThemeConfig
) {
    val colors = currentTheme.colors
    val tokens = LocalLexiTokens.current
    if (bridge.activeTargetLanguage.isNullOrBlank()) {
        com.example.ui.components.TargetLanguageEmptyState(
            theme = currentTheme,
            onGoToSettings = bridge.onGoToSettings
        )
        return
    }
    val articles = remember(bridge.activeTargetLanguage) {
        com.example.core.language.LanguageCatalog
            .curatedArticlesFor(bridge.activeTargetLanguage)
            .map { c ->
                com.example.data.ItalianArticleSample(
                    id = c.id,
                    title = c.title,
                    level = c.level,
                    category = c.category,
                    content = c.content
                )
            }
    }
    if (articles.isEmpty()) {
        com.example.ui.components.LexiEmptyState(
            icon = Icons.Default.AutoAwesome,
            title = "Leitor curado disponível apenas para italiano",
            description = "Use + Importar Doc para importar artigos e livros no idioma de estudo ativo.",
            theme = currentTheme
        )
        return
    }
    var selectedArticle by remember(articles) { mutableStateOf(articles.first()) }
    var extractedWords by remember { mutableStateOf<List<String>>(emptyList()) }

    val knownSet = remember(bridge.lemmas) {
        bridge.lemmas.map { it.lemma.lowercase(Locale.ROOT) }.toSet()
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        val articlesScrollState = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalEdgeFade(
                    showStart = articlesScrollState.canScrollBackward,
                    showEnd = articlesScrollState.canScrollForward
                )
                .horizontalScroll(articlesScrollState),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            articles.forEach { article ->
                val selected = selectedArticle.id == article.id
                Box(
                    modifier = Modifier
                        .heightIn(min = tokens.touchTargetMin)
                        .bouncingClickable {
                            selectedArticle = article
                            extractedWords = emptyList()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(tokens.radiusPill),
                        color = if (selected) colors.accent else colors.surface,
                        border = BorderStroke(1.dp, if (selected) colors.accent else colors.border.copy(alpha = 0.8f)),
                        modifier = Modifier.heightIn(min = tokens.visualChipHeight)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "${article.level} • ${article.title.take(22)}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = LexiFonts.Ui,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (selected) onColorFor(colors.accent) else colors.textPrimary,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // Hero Card Liquid Glass com Artigo Italiano
        LexiSurfaceCard(
            theme = currentTheme,
            translucent = true,
            cornerRadius = tokens.radiusModal,
            elevation = tokens.elevationCard,
            contentPadding = 16.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = selectedArticle.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = "${selectedArticle.level} • ${selectedArticle.category}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent
                )
                Text(
                    text = selectedArticle.content,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 24.sp),
                    color = colors.textPrimary
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LexiActionButton(
                text = "Ouvir Artigo",
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                onClick = { bridge.onSpeakText(selectedArticle.content) },
                theme = currentTheme,
                emphasis = ActionEmphasis.SECONDARY,
                compact = true,
                modifier = Modifier
                    .weight(1f)
                    .intentPrefetch(key = selectedArticle.id) {
                        bridge.onPrefetchAudio(selectedArticle.content)
                    }
                    .testTag("button_listen_italian_article")
            )

            LexiActionButton(
                text = "Extrair Lemas",
                icon = Icons.Default.AutoAwesome,
                onClick = {
                    val extracted = selectedArticle.content
                        .lowercase(Locale.ROOT)
                        .split(Regex("[^\\p{L}]+"))
                        .filter { it.length > 3 && !knownSet.contains(it) }
                        .distinct()
                        .take(10)
                    extractedWords = extracted
                    bridge.onExtractLemmas(selectedArticle.title, extracted)
                },
                theme = currentTheme,
                emphasis = ActionEmphasis.PRIMARY,
                compact = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("button_extract_article_1click")
            )
        }

        if (extractedWords.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                extractedWords.forEach { w ->
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = colors.accentSoft,
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.3f))
                    ) {
                        Text(
                            text = w,
                            fontFamily = LexiFonts.Mono,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
