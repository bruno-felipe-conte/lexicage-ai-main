package com.example.ui.screens.plugins

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LexiCoreBridge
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
import com.example.ui.perf.intentPrefetch
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.ux.HapticStyle
import com.example.ui.ux.LexiHaptics
import com.example.ui.ux.LocalLexiHapticsEnabled
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun GradedStorytellerWorkspace(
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
    val targetLemmas = remember(bridge.lemmas, launchContext?.recentWords) {
        val requested = launchContext?.recentWords.orEmpty().map { it.trim() }.filter { it.isNotBlank() }.take(5)
        if (requested.isNotEmpty()) {
            requested.map { word ->
                bridge.lemmas.firstOrNull { it.lemma.equals(word, ignoreCase = true) } ?: LemmaItem(
                    id = "intent_${word.lowercase()}",
                    lemma = word,
                    pos = "termo",
                    translation = word,
                    textShare = 0.0,
                    globalUtility = 0,
                    priorityScore = 0.0,
                    tier = com.example.model.Tier.ESSENTIAL,
                    retentionState = 0,
                    variations = emptyList(),
                    exampleSentence = ""
                )
            }
        } else {
            bridge.lemmas
                .sortedWith(
                    compareBy<LemmaItem> { it.retentionState }
                        .thenByDescending { it.lapses }
                        .thenBy { it.dueAt }
                )
                .take(5)
        }
    }

    var storyIt by remember(targetLemmas, bridge.activeTargetLanguage) {
        mutableStateOf(buildLocalGradedStoryIt(targetLemmas, bridge.activeTargetLanguage))
    }
    var storyPt by remember(targetLemmas, bridge.activeTargetLanguage) {
        mutableStateOf(buildLocalGradedStoryPt(targetLemmas, bridge.activeTargetLanguage))
    }
    var providerLabel by remember { mutableStateOf("Template Local") }
    var isGenerating by remember { mutableStateOf(false) }
    var generationJob by remember { mutableStateOf<Job?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    val llmManager = remember(bridge.sharedLlmManager) { bridge.sharedLlmManager ?: LLMManager() }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = "Microconto costurado com seus ${targetLemmas.size} lemas prioritários ($providerLabel)",
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = LexiFonts.Mono,
                fontFeatureSettings = "tnum"
            ),
            fontWeight = FontWeight.SemiBold,
            color = colors.accent
        )

        // Hero Card Liquid Glass
        LexiSurfaceCard(
            theme = currentTheme,
            translucent = true,
            cornerRadius = tokens.radiusModal,
            elevation = tokens.elevationCard,
            contentPadding = 16.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = storyIt,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary
                )
                HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
                Text(
                    text = storyPt,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 21.sp),
                    color = colors.textSecondary
                )
            }
        }

        if (isGenerating) {
            LexiBreathingStatusRow(
                label = "Tecendo microconto graduado...",
                theme = currentTheme
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LexiActionButton(
                text = "Ouvir Conto (${com.example.data.language.LanguagePresetRegistry.forCode(bridge.activeTargetLanguage).isoCode.uppercase()})",
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                onClick = { bridge.onSpeakText(storyIt) },
                theme = currentTheme,
                emphasis = ActionEmphasis.SECONDARY,
                compact = true,
                modifier = Modifier
                    .weight(1f)
                    .intentPrefetch(key = storyIt) { bridge.onPrefetchAudio(storyIt) }
                    .testTag("button_listen_graded_story")
            )

            LexiActionButton(
                text = if (isGenerating) "Gerando..." else "Gerar Novo Conto",
                icon = Icons.Default.AutoAwesome,
                isLoading = isGenerating,
                enabled = !isGenerating,
                theme = currentTheme,
                emphasis = ActionEmphasis.PRIMARY,
                compact = true,
                onClick = {
                    if (!isGenerating) {
                        isGenerating = true
                        statusNotice = null
                        generationJob = scope.launch {
                            try {
                                val targetPreset = com.example.data.language.LanguagePresetRegistry.forCode(bridge.activeTargetLanguage)
                                val words = targetLemmas.joinToString(", ") { it.lemma }
                                val sys = "You are a literary ${targetPreset.nativeName} (${targetPreset.bcp47Locale}) micro-fiction author. Return JSON {\"target\":\"...\",\"pt\":\"...\"} with a 3-sentence story strictly in ${targetPreset.nativeName} using [$words] and its Brazilian Portuguese translation."
                                val res = llmManager.generateFreeformPrompt(
                                    systemInstruction = sys,
                                    userPrompt = "Generate a fresh 3-sentence microstory in ${targetPreset.nativeName} using: $words",
                                    config = LLMManager.resolveEffectiveConfig(),
                                    temperature = 0.7
                                )
                                val pair = res.getOrNull()
                                if (pair != null) {
                                    val parsed = runCatching {
                                        val cleaned = pair.first.trim()
                                            .removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
                                        val obj = JSONObject(cleaned)
                                        val storyTarget = obj.optString("target", "").ifBlank { obj.optString("it", "") }
                                        storyTarget to obj.optString("pt", "")
                                    }.getOrNull()
                                    if (parsed != null && parsed.first.isNotBlank()) {
                                        storyIt = parsed.first
                                        storyPt = parsed.second
                                        providerLabel = pair.second
                                        LexiHaptics.perform(view, HapticStyle.SUCCESS, hapticsEnabled)
                                    } else {
                                        val lang = bridge.activeTargetLanguage
                                        storyIt = buildLocalGradedStoryIt(targetLemmas.reversed(), lang)
                                        storyPt = buildLocalGradedStoryPt(targetLemmas.reversed(), lang)
                                        providerLabel = "Template Local"
                                        statusNotice = "Resposta inválida da IA; exibindo conto local."
                                        LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                                    }
                                } else {
                                    val err = res.exceptionOrNull()
                                    AppErrorReporter.report(
                                        domain = ErrorDomain.PLUGIN_WORKSPACE,
                                        code = "ERR-PLUGIN-STORYTELLER-FALLBACK",
                                        operation = "GradedStorytellerWorkspace.generate",
                                        throwable = err,
                                        userMessage = "IA indisponível; exibindo conto local.",
                                        severity = ErrorSeverity.WARN
                                    )
                                    val lang = bridge.activeTargetLanguage
                                    storyIt = buildLocalGradedStoryIt(targetLemmas.reversed(), lang)
                                    storyPt = buildLocalGradedStoryPt(targetLemmas.reversed(), lang)
                                    providerLabel = "Template Local"
                                    statusNotice = "IA indisponível; exibindo conto local."
                                    LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                                }
                            } catch (ce: CancellationException) {
                                statusNotice = "Geração cancelada."
                                throw ce
                            } catch (e: Exception) {
                                AppErrorReporter.report(
                                    domain = ErrorDomain.PLUGIN_WORKSPACE,
                                    code = "ERR-PLUGIN-STORYTELLER",
                                    operation = "GradedStorytellerWorkspace.generate",
                                    throwable = e,
                                    userMessage = "Falha ao gerar conto; exibindo template local."
                                )
                                val lang = bridge.activeTargetLanguage
                                storyIt = buildLocalGradedStoryIt(targetLemmas.reversed(), lang)
                                storyPt = buildLocalGradedStoryPt(targetLemmas.reversed(), lang)
                                providerLabel = "Template Local"
                                statusNotice = "IA indisponível; exibindo conto local."
                                LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                            } finally {
                                isGenerating = false
                                generationJob = null
                            }
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("button_generate_graded_story")
            )

            if (isGenerating) {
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
                    modifier = Modifier.testTag("button_stop_graded_story")
                )
            }
        }

        statusNotice?.let { notice ->
            Surface(
                shape = RoundedCornerShape(tokens.radiusSmall),
                color = colors.warningSoft,
                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("graded_storyteller_status_notice")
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

fun buildLocalGradedStoryIt(
    lemmas: List<LemmaItem>,
    languageCode: String? = null
): String = com.example.core.language.LanguageCatalog
    .buildLocalGradedStoryPair(languageCode, lemmas.map { it.lemma }).first

fun buildLocalGradedStoryPt(
    lemmas: List<LemmaItem>,
    languageCode: String? = null
): String = com.example.core.language.LanguageCatalog
    .buildLocalGradedStoryPair(languageCode, lemmas.map { it.lemma }).second
