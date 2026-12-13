package com.example.ui.screens.plugins

import com.example.ui.theme.onColorFor
import com.example.ui.theme.LexiFonts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.core.language.LanguageCatalog
import com.example.data.LexiCoreBridge
import com.example.data.LexiPluginEvent
import com.example.model.DialogoScenario
import com.example.model.DialogoTurno
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.ui.components.ActionEmphasis
import com.example.ui.components.ImportTextDialog
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiExpandableDrawer
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.components.TargetLanguageEmptyState
import com.example.ui.components.horizontalEdgeFade
import com.example.ui.perf.intentPrefetch
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bounceClick
import com.example.ui.theme.bouncingClickable
import com.example.ui.theme.chipLabel

/**
 * Plugin: Diálogos Contextuais Interativos (dialoghi)
 * Desafios de conversação guiados pelas palavras e frases aprendidas nos documentos do usuário.
 */
@Composable
fun DialoghiContextualWorkspace(
    bridge: LexiCoreBridge,
    theme: ThemeConfig
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val uiFont = LexiFonts.Ui
    val serifFont = LexiFonts.Reading
    val monoFont = LexiFonts.Mono

    val lemmasFromBridge by bridge.lemmasState.collectAsState()
    var showPasteDialog by remember { mutableStateOf(false) }

    val activeLangNormalized = remember(bridge.activeTargetLanguage) {
        LanguageCatalog.normalizeToBcp47(bridge.activeTargetLanguage)
    }
    if (activeLangNormalized == null) {
        TargetLanguageEmptyState(
            theme = theme,
            onGoToSettings = bridge.onGoToSettings,
            modifier = Modifier.padding(16.dp)
        )
        return
    }

    val targetPreset = remember(activeLangNormalized) {
        com.example.data.language.LanguagePresetRegistry.forCode(activeLangNormalized)
    }

    val scenarios = remember(lemmasFromBridge, targetPreset) {
        if (lemmasFromBridge.isNotEmpty()) {
            buildScenariosFromLemmas(lemmasFromBridge, targetPreset)
        } else {
            emptyList()
        }
    }

    var selectedScenarioIndex by remember { mutableIntStateOf(0) }
    val scenario = scenarios.getOrNull(
        if (scenarios.isNotEmpty()) selectedScenarioIndex % scenarios.size else 0
    )

    var revealedTurnsCount by remember(scenario?.id) { mutableIntStateOf(1) }
    var showAllTranslations by remember { mutableStateOf(false) }

    var selectedOptionIndex by remember { mutableStateOf<Int?>(null) }
    var challengeAnsweredCorrectly by remember { mutableStateOf(false) }
    var earnedXpTotal by remember { mutableIntStateOf(0) }

    val activeTurn = scenario?.turni?.getOrNull(revealedTurnsCount - 1)
    val pendingChallengeTurn = activeTurn?.takeIf { it.hasChallenge && !challengeAnsweredCorrectly }

    if (showPasteDialog) {
        ImportTextDialog(
            theme = theme,
            onDismiss = { showPasteDialog = false },
            onExtractText = { title, text ->
                bridge.onIngestRawText(title, text)
                showPasteDialog = false
            },
            targetLanguage = bridge.activeTargetLanguage
        )
    }

    if (lemmasFromBridge.isEmpty() || scenario == null) {
        val activeLangNormalized = LanguageCatalog.normalizeToBcp47(bridge.activeTargetLanguage)
        if (lemmasFromBridge.isEmpty() && activeLangNormalized == null) {
            TargetLanguageEmptyState(
                theme = theme,
                onGoToSettings = bridge.onGoToSettings,
                modifier = Modifier.padding(16.dp)
            )
            return
        }
        val langEntry = LanguageCatalog.entryOrNull(activeLangNormalized)
        val sampleSeed = LanguageCatalog.demoSeedFor(activeLangNormalized)
        LexiSurfaceCard(
            theme = theme,
            translucent = true,
            cornerRadius = 16.dp,
            contentPadding = 24.dp,
            modifier = Modifier.padding(16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = colors.accentSoft,
                    shape = CircleShape,
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Forum,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Nenhum diálogo disponível",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Os diálogos contextuais são gerados a partir do vocabulário que você extrai de livros, notícias ou textos colados!",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                LexiActionButton(
                    text = "Colar Texto para Aprender",
                    icon = Icons.Default.ContentPaste,
                    onClick = { showPasteDialog = true },
                    theme = theme,
                    emphasis = ActionEmphasis.PRIMARY,
                    modifier = Modifier.fillMaxWidth()
                )

                if (langEntry != null) {
                    Spacer(modifier = Modifier.height(10.dp))

                    LexiActionButton(
                        text = "Carregar Documento de Amostra",
                        icon = Icons.Default.AutoAwesome,
                        onClick = {
                            val words = sampleSeed?.lemmas?.map { it.lemma }?.take(6)
                                ?.ifEmpty {
                                    sampleSeed.text.split(Regex("\\s+"))
                                        .filter { it.length >= 4 }
                                        .distinct()
                                        .take(6)
                                }
                                ?: emptyList()
                            if (words.isNotEmpty()) {
                                bridge.onExtractLemmas(langEntry.sampleLiteratureTitle, words)
                                bridge.onEmitEvent(
                                    LexiPluginEvent.OnLemmaExtracted(
                                        sourceTitle = langEntry.sampleLiteratureTitle,
                                        count = words.size,
                                        words = words
                                    )
                                )
                            }
                        },
                        theme = theme,
                        emphasis = ActionEmphasis.SECONDARY,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("dialoghi_contextual_workspace")
    ) {
        // Seletor de Cenários (edge fade + escala calma)
        val scenarioScrollState = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalEdgeFade(
                    showStart = scenarioScrollState.canScrollBackward,
                    showEnd = scenarioScrollState.canScrollForward
                )
                .horizontalScroll(scenarioScrollState),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            scenarios.forEachIndexed { idx, s ->
                val isSelected = selectedScenarioIndex == idx
                Box(
                    modifier = Modifier
                        .heightIn(min = tokens.touchTargetMin)
                        .bouncingClickable {
                            selectedScenarioIndex = idx
                            revealedTurnsCount = 1
                            selectedOptionIndex = null
                            challengeAnsweredCorrectly = false
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = if (isSelected) colors.accent else colors.card,
                        shape = RoundedCornerShape(tokens.radiusSmall),
                        border = BorderStroke(1.dp, if (isSelected) colors.accent else colors.border),
                        modifier = Modifier.heightIn(min = tokens.visualChipHeight)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = s.title,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = uiFont,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (isSelected) onColorFor(colors.accent) else colors.textPrimary,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Info do Cenário
        LexiSurfaceCard(
            theme = theme,
            translucent = true,
            cornerRadius = tokens.radiusMedium,
            contentPadding = 12.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = scenario.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = serifFont),
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = scenario.context,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = uiFont, fontSize = 11.sp),
                        color = colors.textSecondary
                    )
                }

                Surface(
                    color = colors.warningSoft,
                    shape = CircleShape
                ) {
                    Text(
                        text = "+$earnedXpTotal XP",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = monoFont,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Bold,
                        color = colors.warning,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // GAVETA EXPANSÍVEL: Palavras-Alvo do Documento
        LexiExpandableDrawer(
            title = "Palavras-Alvo do Seu Documento",
            subtitle = "Vocabulário do texto exercitado nesta conversa",
            icon = Icons.Default.Psychology,
            badgeText = "${lemmasFromBridge.size} lemas",
            theme = theme
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Lemas em foco nesta conversa:",
                    fontFamily = uiFont,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.accent
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = lemmasFromBridge.take(5).joinToString(", ") { "${it.lemma} (${it.translation})" },
                    fontFamily = uiFont,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    lineHeight = 16.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Turnos da Conversa
        scenario.turni.take(revealedTurnsCount).forEachIndexed { index, turno ->
            val isUser = turno.speaker == "Você"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
            ) {
                com.example.ui.components.LiquidAdaptiveBubble(
                    modifier = Modifier.fillMaxWidth(0.9f),
                    isUser = isUser,
                    theme = theme
                ) {
                    val userTextColor = if (theme.isDark) colors.background else colors.card
                    val turnoFontSize = if (turno.fraseIt.length > 250) 12.5.sp else 14.sp
                    val turnoLineHeight = if (turno.fraseIt.length > 250) 17.5.sp else 20.sp

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${turno.speakerAvatar} ${turno.speaker}",
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isUser) userTextColor else colors.accent
                        )

                        IconButton(
                            onClick = { bridge.onSpeakText(turno.fraseIt) },
                            modifier = Modifier
                                .size(tokens.touchTargetMin)
                                .intentPrefetch(key = "${scenario.id}_$index") {
                                    bridge.onPrefetchAudio(turno.fraseIt)
                                }
                                .bounceClick()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Ouvir fala",
                                tint = if (isUser) userTextColor else colors.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = turno.fraseIt,
                        fontFamily = serifFont,
                        fontSize = turnoFontSize,
                        lineHeight = turnoLineHeight,
                        fontWeight = FontWeight.Medium,
                        color = if (isUser) userTextColor else colors.textPrimary,
                        modifier = Modifier.wrapContentHeight()
                    )

                    if (showAllTranslations) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = turno.frasePt,
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelSmall,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isUser) userTextColor.copy(alpha = 0.88f) else colors.textSecondary,
                            modifier = Modifier.wrapContentHeight()
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Desafio do Turno Ativo
        if (pendingChallengeTurn != null) {
            LexiSurfaceCard(
                theme = theme,
                translucent = true,
                highlighted = true,
                highlightColor = colors.accent,
                cornerRadius = 14.dp,
                contentPadding = 12.dp
            ) {
                Text(
                    text = "Sua Vez de Responder:",
                    fontFamily = uiFont,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.accent
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = pendingChallengeTurn.challengeQuestion ?: "Selecione a resposta ideal:",
                    fontFamily = serifFont,
                    style = MaterialTheme.typography.chipLabel,
                    color = colors.textPrimary
                )

                Spacer(modifier = Modifier.height(10.dp))

                pendingChallengeTurn.challengeOptions.forEachIndexed { optIdx, optText ->
                    val isChosen = selectedOptionIndex == optIdx
                    val isCorrect = optIdx == pendingChallengeTurn.correctOptionIndex
                    Surface(
                        color = if (isChosen && isCorrect) colors.success.copy(alpha = 0.2f)
                        else if (isChosen) colors.warning.copy(alpha = 0.2f)
                        else colors.card,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, if (isChosen && isCorrect) colors.success else colors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .heightIn(min = 48.dp)
                            .bouncingClickable {
                                selectedOptionIndex = optIdx
                                if (isCorrect) {
                                    challengeAnsweredCorrectly = true
                                    earnedXpTotal += 20
                                }
                            }
                    ) {
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = optText,
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            }
        } else if (revealedTurnsCount < scenario.turni.size) {
            LexiActionButton(
                text = "Avançar Conversa",
                onClick = {
                    revealedTurnsCount++
                    selectedOptionIndex = null
                    challengeAnsweredCorrectly = false
                },
                theme = theme,
                emphasis = ActionEmphasis.PRIMARY,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Cria cenários dinâmicos de diálogo usando as palavras e frases reais do usuário.
 */
internal fun buildScenariosFromLemmas(
    lemmas: List<LemmaItem>,
    targetPreset: com.example.data.language.LanguagePreset =
        com.example.data.language.LanguagePresetRegistry.forCode(null)
): List<DialogoScenario> {
    val topWords = lemmas.take(4)
    val word1 = topWords.getOrNull(0)?.lemma ?: "study"
    val word2 = topWords.getOrNull(1)?.lemma ?: "practice"
    val word3 = topWords.getOrNull(2)?.lemma ?: "review"
    val flag = targetPreset.flagEmoji

    val lines = com.example.core.language.LanguageCatalog.dialogueLinesFor(
        targetPreset.isoCode,
        word1,
        word2,
        word3
    )
    val t1 = lines[0]
    val t2 = lines[1]
    val t3 = lines[2]
    val opt0 = lines[3]
    val opt1 = lines[4]
    val opt2 = lines[5]

    val shuffledOptions = listOf(opt0, opt1, opt2)
        .shuffled(java.util.Random(("$word1|$word2|$word3").hashCode().toLong()))
    return listOf(
        DialogoScenario(
            id = "dial_user_doc_1_${targetPreset.isoCode}",
            title = "Prática (${targetPreset.displayNamePt}): $word1 e $word2",
            context = "Conversa inspirada no vocabulário extraído do seu documento em ${targetPreset.displayNamePt}",
            level = "Intermediário",
            location = "Salão de Estudos",
            turni = listOf(
                DialogoTurno("Interlocutor", flag, t1, "Bom dia! Teve oportunidade de usar '$word1' hoje?", false),
                DialogoTurno("Você", "🙋", t2, "Sim, com certeza. Devemos também praticar '$word2' em breve.", false),
                DialogoTurno(
                    "Interlocutor",
                    flag,
                    t3,
                    "Ótimo! Podemos explorar '$word3' juntos?",
                    true,
                    challengeQuestion = "Como confirmar que você concorda em explorar '$word3'?",
                    // PL6: a opção correta não é mais sempre a primeira (ordem estável por cenário).
                    challengeOptions = shuffledOptions,
                    correctOptionIndex = shuffledOptions.indexOf(opt0),
                    explanation = "Resposta afirmativa natural em ${targetPreset.displayNamePt}."
                ),
                DialogoTurno("Você", "🙋", opt0, "Sim, podemos fazer juntos.", false)
            )
        )
    )
}
