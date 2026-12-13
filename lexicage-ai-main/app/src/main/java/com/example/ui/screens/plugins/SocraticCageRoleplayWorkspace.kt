package com.example.ui.screens.plugins

import com.example.ui.theme.onColorFor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LexiCoreBridge
import com.example.data.PluginRegistry
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import com.example.data.llm.LLMManager
import com.example.data.llm.NativeLlmManager
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.ui.components.ActionEmphasis
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiBreathingStatusRow
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.components.horizontalEdgeFade
import com.example.ui.perf.intentPrefetch
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bounceClick
import com.example.ui.theme.bouncingClickable
import com.example.ui.ux.HapticStyle
import com.example.ui.ux.LexiHaptics
import com.example.ui.ux.LocalLexiHapticsEnabled
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.example.ui.theme.chatBody

@Composable
fun SocraticCageRoleplayWorkspace(
    bridge: LexiCoreBridge,
    currentTheme: ThemeConfig,
    launchContext: com.example.model.PluginLaunchContext? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    val hapticsEnabled = LocalLexiHapticsEnabled.current
    val scope = rememberCoroutineScope()
    val colors = currentTheme.colors
    val tokens = LocalLexiTokens.current
    val activeEntry = remember(bridge.activeTargetLanguage) {
        com.example.core.language.LanguageCatalog.entryOrNull(bridge.activeTargetLanguage)
    }
    if (bridge.activeTargetLanguage.isNullOrBlank() || activeEntry == null) {
        com.example.ui.components.TargetLanguageEmptyState(
            theme = currentTheme,
            onGoToSettings = bridge.onGoToSettings
        )
        return
    }
    val scenarios = remember(bridge.activeTargetLanguage, activeEntry, launchContext?.topicHint) {
        val raw = com.example.core.language.LanguageCatalog.socraticScenariosFor(bridge.activeTargetLanguage)
        val baseList = if (raw.isNotEmpty()) {
            raw.map { s ->
                com.example.data.SocraticScenario(
                    id = s.id,
                    titlePt = s.titlePt,
                    titleIt = s.titleTarget,
                    personaName = s.personaName,
                    openingPromptIt = s.openingPromptTarget,
                    openingTranslationPt = s.openingTranslationPt
                )
            }
        } else {
            listOf(
                com.example.data.SocraticScenario(
                    id = "scen_${activeEntry.isoCode}",
                    titlePt = "Diálogo Socrático (${activeEntry.displayNamePt})",
                    titleIt = activeEntry.sampleLiteratureTitle,
                    personaName = "Tutor ${activeEntry.displayNamePt}",
                    openingPromptIt = activeEntry.welcomeGreeting,
                    openingTranslationPt = "Olá! Sou seu tutor em ${activeEntry.namePtBr}. Sobre o que você gostaria de conversar hoje?"
                )
            )
        }
        val hint = launchContext?.topicHint?.trim()?.takeIf { it.isNotBlank() }
        if (hint != null) {
            val titled = hint.replaceFirstChar { it.uppercase() }
            val existing = baseList.firstOrNull { it.titlePt.contains(hint, ignoreCase = true) || it.titleIt.contains(hint, ignoreCase = true) }
            if (existing != null) {
                listOf(existing) + baseList.filter { it.id != existing.id }
            } else {
                val customScenario = com.example.data.SocraticScenario(
                    id = "scen_intent_${hint.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
                    titlePt = titled,
                    titleIt = titled,
                    personaName = "Tutor ${activeEntry.displayNamePt}",
                    openingPromptIt = activeEntry.welcomeGreeting,
                    openingTranslationPt = "Vamos praticar a situação: $titled."
                )
                listOf(customScenario) + baseList
            }
        } else {
            baseList
        }
    }
    var activeScenario by remember(scenarios) { mutableStateOf(scenarios.first()) }
    var userInput by remember { mutableStateOf("") }
    var isThinking by remember { mutableStateOf(false) }
    var generationJob by remember { mutableStateOf<Job?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val dialogueTurns = remember(activeScenario.id) {
        mutableStateListOf(
            activeScenario.personaName to activeScenario.openingPromptIt
        )
    }

    val allowedLemmas = remember(bridge.lemmas, launchContext?.recentWords) {
        val hintSet = launchContext?.recentWords.orEmpty().map { it.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
        if (hintSet.isEmpty()) {
            bridge.lemmas.take(30)
        } else {
            val prioritized = bridge.lemmas.filter { it.lemma.trim().lowercase() in hintSet }
            val rest = bridge.lemmas.filterNot { it.lemma.trim().lowercase() in hintSet }
            (prioritized + rest).take(30)
        }
    }
    var usedLemmaIds by remember(activeScenario.id) { mutableStateOf(emptySet<String>()) }

    val llmManager = remember(bridge.sharedLlmManager) { bridge.sharedLlmManager ?: LLMManager() }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        val scenariosScrollState = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalEdgeFade(
                    showStart = scenariosScrollState.canScrollBackward,
                    showEnd = scenariosScrollState.canScrollForward
                )
                .horizontalScroll(scenariosScrollState),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            scenarios.forEach { scenario ->
                val selected = scenario.id == activeScenario.id
                Box(
                    modifier = Modifier
                        .heightIn(min = tokens.touchTargetMin)
                        .bouncingClickable { activeScenario = scenario },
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
                                text = scenario.titlePt,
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

        val totalTargets = allowedLemmas.size
        val usedCount = usedLemmaIds.size
        val coveragePct = if (totalTargets > 0) (usedCount * 100) / totalTargets else 0
        Text(
            text = "Cobertura lexical na sessão: $usedCount/$totalTargets ($coveragePct%)",
            fontFamily = LexiFonts.Mono,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            modifier = Modifier.testTag("socratic_coverage_badge")
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            dialogueTurns.forEach { (speaker, line) ->
                val isTutor = speaker == activeScenario.personaName
                LexiSurfaceCard(
                    theme = currentTheme,
                    translucent = true,
                    showMeniscus = isTutor,
                    containerColor = if (isTutor) colors.card else colors.accentSoft,
                    highlighted = !isTutor,
                    highlightColor = colors.accent,
                    cornerRadius = 18.dp,
                    elevation = 3.dp,
                    contentPadding = 14.dp
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = speaker,
                                fontFamily = LexiFonts.Mono,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent
                            )
                            IconButton(
                                onClick = { bridge.onSpeakText(line) },
                                modifier = Modifier
                                    .size(tokens.touchTargetMin)
                                    .intentPrefetch(key = line) { bridge.onPrefetchAudio(line) }
                                    .bounceClick()
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Ouvir turno em italiano",
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = line,
                            fontFamily = LexiFonts.Reading,
                            style = MaterialTheme.typography.chatBody,
                            lineHeight = 22.sp,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }

        if (isThinking) {
            LexiBreathingStatusRow(
                label = "${activeScenario.personaName} pensando...",
                theme = currentTheme
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val targetPreset = remember(bridge.activeTargetLanguage) {
                com.example.data.language.LanguagePresetRegistry.forCode(bridge.activeTargetLanguage)
            }
            OutlinedTextField(
                value = userInput,
                onValueChange = { userInput = it },
                enabled = !isThinking,
                label = { Text("Sua resposta em ${targetPreset.displayNamePt}", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("socratic_cage_input")
            )

            LexiActionButton(
                text = if (isThinking) "..." else "Enviar",
                icon = Icons.AutoMirrored.Filled.Send,
                isLoading = isThinking,
                enabled = userInput.isNotBlank() && !isThinking,
                theme = currentTheme,
                emphasis = ActionEmphasis.PRIMARY,
                compact = true,
                onClick = {
                    val sent = userInput.trim()
                    if (sent.isNotEmpty() && !isThinking) {
                        dialogueTurns.add("Você" to sent)
                        userInput = ""
                        isThinking = true
                        statusNotice = null
                        generationJob = scope.launch {
                            try {
                                val allowedListStr = allowedLemmas.take(25).joinToString(", ") { it.lemma }
                                val sysPrompt = """
                                    You are ${activeScenario.personaName} in a Socratic ${targetPreset.nativeName} (${targetPreset.bcp47Locale}) roleplay: '${activeScenario.titleIt}'.
                                    Reply strictly in 1-2 short natural ${targetPreset.nativeName} sentences using mostly these allowed lemmas: [$allowedListStr].
                                    Ask a thoughtful follow-up question in ${targetPreset.nativeName}.
                                """.trimIndent()
                                val res = llmManager.generateFreeformPrompt(
                                    systemInstruction = sysPrompt,
                                    userPrompt = sent,
                                    config = LLMManager.resolveEffectiveConfig(),
                                    temperature = 0.55
                                )
                                val aiReply = res.getOrNull()?.first?.takeIf { it.isNotBlank() }
                                val tutorReply = if (aiReply != null) {
                                    LexiHaptics.perform(view, HapticStyle.SUCCESS, hapticsEnabled)
                                    aiReply
                                } else {
                                    AppErrorReporter.report(
                                        domain = ErrorDomain.PLUGIN_WORKSPACE,
                                        code = "ERR-PLUGIN-SOCRATIC-FALLBACK",
                                        operation = "SocraticCageRoleplayWorkspace.send",
                                        throwable = res.exceptionOrNull(),
                                        userMessage = "Tutor IA indisponível; usando resposta guiada local.",
                                        severity = ErrorSeverity.WARN
                                    )
                                    statusNotice = "Tutor IA indisponível; usando resposta guiada local."
                                    LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                                    buildLocalSocraticReply(sent, allowedLemmas, bridge.activeTargetLanguage)
                                }
                                dialogueTurns.add(activeScenario.personaName to tutorReply)
                                allowedLemmas.filter { sent.contains(it.lemma, ignoreCase = true) }
                                    .forEach { matched ->
                                        usedLemmaIds = usedLemmaIds + matched.id
                                        bridge.onAdvanceRetention(matched.id)
                                    }
                            } catch (ce: CancellationException) {
                                statusNotice = "Geração cancelada."
                                throw ce
                            } catch (e: Exception) {
                                AppErrorReporter.report(
                                    domain = ErrorDomain.PLUGIN_WORKSPACE,
                                    code = "ERR-PLUGIN-SOCRATIC",
                                    operation = "SocraticCageRoleplayWorkspace.send",
                                    throwable = e,
                                    userMessage = "Erro no roleplay; usando resposta guiada local."
                                )
                                statusNotice = "Tutor IA indisponível; usando resposta guiada local."
                                LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                                dialogueTurns.add(activeScenario.personaName to buildLocalSocraticReply(sent, allowedLemmas, bridge.activeTargetLanguage))
                            } finally {
                                isThinking = false
                                generationJob = null
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("button_socratic_send")
            )

            if (isThinking) {
                LexiActionButton(
                    text = "Parar",
                    icon = Icons.Default.Stop,
                    theme = currentTheme,
                    emphasis = ActionEmphasis.SECONDARY,
                    compact = true,
                    contentColor = colors.warning,
                    onClick = {
                        NativeLlmManager.getInstance(context).cancelGeneration()
                        generationJob?.cancel()
                        LexiHaptics.perform(view, HapticStyle.MEDIUM, hapticsEnabled)
                    },
                    modifier = Modifier.testTag("button_stop_socratic")
                )
            }
        }

        statusNotice?.let { notice ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = colors.warningSoft,
                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("socratic_status_notice")
            ) {
                Text(
                    text = notice,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

fun buildLocalSocraticReply(
    userText: String,
    lemmas: List<LemmaItem>,
    targetLanguage: String? = null
): String {
    val nextTarget = lemmas.firstOrNull { !userText.contains(it.lemma, ignoreCase = true) }?.lemma ?: "..."
    return com.example.core.language.LanguageCatalog.buildLocalSocraticReply(targetLanguage, nextTarget)
}
