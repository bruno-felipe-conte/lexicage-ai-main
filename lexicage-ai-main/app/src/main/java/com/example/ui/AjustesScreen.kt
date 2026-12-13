package com.example.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AppLanguage
import com.example.data.I18n
import com.example.data.StudyRhythmSnapshot
import com.example.data.TetrisBackgroundStyle
import com.example.data.TetrisBoardSize
import com.example.data.WritingPracticeMode
import com.example.data.analytics.lexiClarityMask
import com.example.data.cache.LemmaCacheManager
import com.example.data.diagnostics.ApiHealthDiagnostic
import com.example.data.diagnostics.ApiHealthReport
import com.example.data.diagnostics.DiagnosisVerdict
import com.example.data.language.CustomLanguageProfile
import com.example.data.language.UserLanguagesState
import com.example.data.llm.ApiKeyAutoDetector
import com.example.data.llm.AutoDetectUiState
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.NativeLlmManager
import com.example.data.llm.OpenAiCompatLlmBackend
import com.example.model.GeminiConnectionState
import com.example.model.ThemeConfig
import com.example.core.tts.HybridTtsRouter
import com.example.ui.ajustes.ADVANCED_GROUP_SETTINGS_CATEGORIES
import com.example.ui.ajustes.AdvancedSettingsScreen
import com.example.ui.ajustes.DataSettingsSummaryCard
import com.example.ui.ajustes.ChatPedagogySettingsCard
import com.example.ui.ajustes.PRIMARY_SETTINGS_CATEGORIES
import com.example.ui.ajustes.SettingsCategory
import com.example.ui.ajustes.SettingsCategoryRow
import com.example.ui.ajustes.SettingsCategorySubScreenHeader
import com.example.ui.ajustes.SettingsCollapsibleGroupHeader
import com.example.ui.ajustes.SettingsGroupLabel
import com.example.ui.ajustes.SettingsNavigationRow
import com.example.ui.ajustes.SettingsSelectableOptionPill
import com.example.ui.ajustes.UiDensityPreferences
import com.example.ui.ajustes.SrsLimitsAndReminderSettingsCard
import com.example.ui.ajustes.StudyLanguagesManagerCard
import com.example.ui.ajustes.TetrisAppearanceSlotCard
import com.example.ui.ajustes.VoiceBasicSettingsCard
import com.example.ui.ajustes.WritingPracticeModeCard
import com.example.ui.ajustes.buildSettingsCategorySummaries
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiGlassModalContainer
import com.example.ui.components.LexiPillBadge
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.components.NativeLlmCatalogCard
import com.example.ui.theme.LexiDensity
import com.example.ui.theme.ThemeModePreferences
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import kotlinx.coroutines.launch
import com.example.ui.theme.chipLabel
import com.example.ui.theme.chatBody

/**
 * Seções da tela cheia "Avançado". Ajustes é achatado (P14): não há mais camadas
 * Preferências/Avançado; a raiz tem 5 categorias + Ferramentas + grupo recolhível "Avançado"
 * que abre estas seções diretamente.
 */
@Immutable
enum class AdvancedSettingsSection(val tabIndex: Int) {
    AI_PROVIDERS(0),
    OFFLINE_MODELS(1),
    DATA_DIAGNOSTICS(2),

    /** Voz na nuvem / TTS híbrido (antes o atalho "voz avançada" abria AI_PROVIDERS por engano). */
    VOICE(3);

    companion object {
        fun fromTabIndex(index: Int): AdvancedSettingsSection =
            entries.firstOrNull { it.tabIndex == index } ?: AI_PROVIDERS
    }
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun AjustesScreen(
    currentTheme: ThemeConfig,
    useLocalServer: Boolean,
    llmConfig: LLMConfig,
    availableGeminiModels: List<String>,
    isFetchingModels: Boolean,
    consolidatedCount: Int,
    masteredCount: Int,
    currentLanguage: AppLanguage,
    onApplyTheme: (ThemeConfig) -> Unit,
    onToggleUseLocalServer: (Boolean) -> Unit,
    onUpdateLlmProvider: (LLMProvider) -> Unit,
    onUpdateGeminiKey: (String) -> Unit,
    onSelectGeminiModel: (String) -> Unit,
    onRefreshGeminiModels: () -> Unit,
    onUpdateCustomLlm: (String, String, String, List<String>) -> Unit,
    onUpdateOllama: (String, String) -> Unit,
    onExportJson: () -> String,
    onExportAnki: () -> String,
    onResetDatabase: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleOllamaEnabled: (Boolean) -> Unit = {},
    onToggleAllowCloudFallbackInNative: (Boolean) -> Unit = {},
    onToggleNativeLanguageRegen: (Boolean) -> Unit = {},
    studyRhythm: StudyRhythmSnapshot = StudyRhythmSnapshot(),
    onUpdateDailyWordGoal: (Int) -> Unit = {},
    onToggleDailyReminder: (Boolean) -> Unit = {},
    geminiConnectionState: GeminiConnectionState = GeminiConnectionState(),
    onConnectAndTestGeminiKey: (String) -> Unit = { key ->
        onUpdateGeminiKey(key)
        onRefreshGeminiModels()
    },
    onToggleTwoPhaseStreaming: (Boolean) -> Unit = {},
    onSelectAppLanguage: (AppLanguage) -> Unit = {},
    onWipeAllData: () -> Unit = onResetDatabase,
    isAdvancedFullscreen: Boolean? = null,
    advancedSection: AdvancedSettingsSection = AdvancedSettingsSection.AI_PROVIDERS,
    onOpenAdvancedSettings: ((AdvancedSettingsSection) -> Unit)? = null,
    onCloseAdvancedSettings: (() -> Unit)? = null,
    onSelectAdvancedSection: ((AdvancedSettingsSection) -> Unit)? = null,
    hybridTtsRouter: HybridTtsRouter? = null,
    activeStudyLocale: String = com.example.core.language.NativeLanguage.BCP47_CODE,
    selectedTargetLanguage: String? = null,
    onSelectTargetLanguage: (String) -> Unit = {},
    uxSensoryPrefs: com.example.ui.ux.UxSensoryPrefs = com.example.ui.ux.UxSensoryPrefs(),
    onSetReducedMotionOverride: (Boolean?) -> Unit = {},
    onSetHapticsEnabled: (Boolean) -> Unit = {},
    onSetQuietHoursEnabled: (Boolean) -> Unit = {},
    navStyle: com.example.data.NavStyle = com.example.data.NavStyle.DRAWER,
    onSetNavStyle: (com.example.data.NavStyle) -> Unit = {},
    drawerPluginsLayout: com.example.data.DrawerPluginsLayout = com.example.data.DrawerPluginsLayout.EXPANDABLE_DRAWER,
    onSetDrawerPluginsLayout: (com.example.data.DrawerPluginsLayout) -> Unit = {},
    initialCategory: SettingsCategory? = null,
    /**
     * N2: quando fornecido, a MainActivity (via `SettingsRoute`) é a única fonte de verdade da categoria
     * ativa — [initialCategory] passa a ser o valor corrente e toda mudança (toque, Voltar) sai por aqui.
     */
    onCategoryChange: ((SettingsCategory?) -> Unit)? = null,
    writingPracticeMode: WritingPracticeMode = WritingPracticeMode.TYPED,
    onSetWritingPracticeMode: (WritingPracticeMode) -> Unit = {},
    userLanguagesState: UserLanguagesState = UserLanguagesState(),
    onAddStudyLanguage: (String) -> Unit = {},
    onSelectActiveStudyLanguage: (String) -> Unit = {},
    onRemoveStudyLanguage: (String, Boolean) -> Unit = { _, _ -> },
    onSaveCustomStudyLanguage: (String, String, String, String, String, String) -> Result<CustomLanguageProfile> = { _, _, _, _, _, _ ->
        Result.failure(UnsupportedOperationException("Indisponível"))
    },
    onGenerateCustomLanguageDirective: (String, String, (Result<String>) -> Unit) -> Unit = { _, _, cb ->
        cb(Result.failure(UnsupportedOperationException("Indisponível")))
    },
    tetrisBoardSize: TetrisBoardSize = TetrisBoardSize.STANDARD_8X8,
    onSetTetrisBoardSize: (TetrisBoardSize) -> Unit = {},
    tetrisBackgroundStyle: TetrisBackgroundStyle = TetrisBackgroundStyle.DARK_GAMEBOY,
    onSetTetrisBackgroundStyle: (TetrisBackgroundStyle) -> Unit = {},
    tetrisFadeEnabled: Boolean = false,
    onSetTetrisFadeEnabled: (Boolean) -> Unit = {},
    tetrisLiquidGravityEnabled: Boolean = true,
    onSetTetrisLiquidGravityEnabled: (Boolean) -> Unit = {},
    audioWordHighlightEnabled: Boolean = true,
    onSetAudioWordHighlightEnabled: (Boolean) -> Unit = {},
    onOpenExternalLlmSync: (() -> Unit)? = null,
    studyPrefs: com.example.core.study.StudyPreferences = com.example.core.study.StudyPreferences(),
    onSetNewCardsPerDay: (Int) -> Unit = {},
    onSetReviewsPerDay: (Int) -> Unit = {},
    onSetDesiredRetention: (Double) -> Unit = {},
    onSetDailyReminder: (Boolean, Int, Int) -> Unit = { _, _, _ -> },
    onSetCorrectionRigor: (com.example.core.study.CorrectionRigor) -> Unit = {},
    onSetResponseLength: (com.example.core.study.ResponseLength) -> Unit = {},
    onSetManualCefrLevel: (String) -> Unit = {},
    autoDetectState: AutoDetectUiState = AutoDetectUiState(),
    customAvailableModels: List<String> = emptyList(),
    onAutoDetectAndSaveApiKey: (String) -> Unit = {},
    // P14: entrada "Ferramentas" (loja de plugins); oculta quando null.
    onOpenPluginStore: (() -> Unit)? = null,
    // Aparência > Densidade. null = usa/persiste via UiDensityPreferences (lexicage_ui_prefs).
    uiDensity: LexiDensity? = null,
    onSetUiDensity: ((LexiDensity) -> Unit)? = null
) {
    val context = LocalContext.current
    val tokens = LocalLexiTokens.current
    val colors = currentTheme.colors
    val mutedColor = colors.textSecondary

    val storedDensity by remember(context) { UiDensityPreferences.observe(context) }.collectAsState()
    val effectiveDensity = uiDensity ?: storedDensity
    val setDensity: (LexiDensity) -> Unit = { density ->
        if (onSetUiDensity != null) {
            onSetUiDensity(density)
        } else {
            UiDensityPreferences.save(context, density)
        }
    }

    val cacheManager = remember(context) { LemmaCacheManager.getInstance(context) }
    val nativeLlmManager = remember(context) { NativeLlmManager.getInstance(context) }

    LaunchedEffect(context, llmConfig) {
        LLMManager.bindContext(context)
        LLMManager.persistConfig(context, llmConfig)
    }

    var localAdvancedFullscreen by rememberSaveable { mutableStateOf(false) }
    var localAdvancedSectionName by rememberSaveable { mutableStateOf(advancedSection.name) }
    var localCategoryName by rememberSaveable(initialCategory) { mutableStateOf(initialCategory?.name) }
    val activeCategory = if (onCategoryChange != null) {
        initialCategory
    } else {
        remember(localCategoryName) {
            localCategoryName?.let { name -> runCatching { SettingsCategory.valueOf(name) }.getOrNull() }
        }
    }
    val setActiveCategory: (SettingsCategory?) -> Unit = { category ->
        if (onCategoryChange != null) onCategoryChange(category) else localCategoryName = category?.name
    }
    val effectiveIsAdvanced = isAdvancedFullscreen ?: localAdvancedFullscreen
    val effectiveSection = if (isAdvancedFullscreen != null) {
        advancedSection
    } else {
        runCatching { AdvancedSettingsSection.valueOf(localAdvancedSectionName) }
            .getOrDefault(AdvancedSettingsSection.AI_PROVIDERS)
    }

    val openAdvanced: (AdvancedSettingsSection) -> Unit = { section ->
        if (onOpenAdvancedSettings != null) {
            onOpenAdvancedSettings(section)
        } else {
            localAdvancedSectionName = section.name
            localAdvancedFullscreen = true
        }
    }
    val closeAdvanced: () -> Unit = {
        if (onCloseAdvancedSettings != null) {
            onCloseAdvancedSettings()
        } else {
            localAdvancedFullscreen = false
        }
    }
    val selectAdvancedSection: (AdvancedSettingsSection) -> Unit = { section ->
        if (onSelectAdvancedSection != null) {
            onSelectAdvancedSection(section)
        } else {
            localAdvancedSectionName = section.name
        }
    }

    // P14: "Avançado" é uma rota real — o Voltar do sistema sempre fecha a tela cheia, tanto
    // hospedada isoladamente (estado local) quanto pela MainActivity (onCloseAdvancedSettings).
    // Registrado depois do BackHandler da raiz do app, portanto tem prioridade sobre ele.
    BackHandler(enabled = effectiveIsAdvanced) {
        closeAdvanced()
    }
    BackHandler(enabled = !effectiveIsAdvanced && activeCategory != null) {
        setActiveCategory(null)
    }

    var showResetDialog by rememberSaveable { mutableStateOf(false) }

    if (effectiveIsAdvanced) {
        AdvancedSettingsScreen(
            currentTheme = currentTheme,
            currentLanguage = currentLanguage,
            llmConfig = llmConfig,
            availableGeminiModels = availableGeminiModels,
            consolidatedCount = consolidatedCount,
            masteredCount = masteredCount,
            selectedSection = effectiveSection,
            onSelectSection = selectAdvancedSection,
            onBack = closeAdvanced,
            onUpdateLlmProvider = onUpdateLlmProvider,
            onSelectGeminiModel = onSelectGeminiModel,
            onRefreshGeminiModels = onRefreshGeminiModels,
            onUpdateCustomLlm = onUpdateCustomLlm,
            onUpdateOllama = onUpdateOllama,
            onToggleOllamaEnabled = onToggleOllamaEnabled,
            onToggleAllowCloudFallbackInNative = onToggleAllowCloudFallbackInNative,
            onToggleTwoPhaseStreaming = onToggleTwoPhaseStreaming,
            onToggleNativeLanguageRegen = onToggleNativeLanguageRegen,
            onExportJson = onExportJson,
            onExportAnki = onExportAnki,
            onRequestResetDialog = { showResetDialog = true },
            nativeLlmManager = nativeLlmManager,
            cacheManager = cacheManager,
            hybridTtsRouter = hybridTtsRouter,
            activeStudyLocale = activeStudyLocale,
            modifier = modifier
        )
    } else {
        CategorizedSettingsContent(
            currentTheme = currentTheme,
            currentLanguage = currentLanguage,
            llmConfig = llmConfig,
            availableGeminiModels = availableGeminiModels,
            isFetchingModels = isFetchingModels,
            studyRhythm = studyRhythm,
            consolidatedCount = consolidatedCount,
            masteredCount = masteredCount,
            geminiConnectionState = geminiConnectionState,
            autoDetectState = autoDetectState,
            customAvailableModels = customAvailableModels,
            nativeLlmManager = nativeLlmManager,
            hybridTtsRouter = hybridTtsRouter,
            activeStudyLocale = activeStudyLocale,
            selectedTargetLanguage = selectedTargetLanguage,
            onSelectTargetLanguage = onSelectTargetLanguage,
            uxSensoryPrefs = uxSensoryPrefs,
            onSetReducedMotionOverride = onSetReducedMotionOverride,
            onSetHapticsEnabled = onSetHapticsEnabled,
            onSetQuietHoursEnabled = onSetQuietHoursEnabled,
            navStyle = navStyle,
            onSetNavStyle = onSetNavStyle,
            drawerPluginsLayout = drawerPluginsLayout,
            onSetDrawerPluginsLayout = onSetDrawerPluginsLayout,
            activeCategory = activeCategory,
            onSelectCategory = { setActiveCategory(it) },
            writingPracticeMode = writingPracticeMode,
            onSetWritingPracticeMode = onSetWritingPracticeMode,
            userLanguagesState = userLanguagesState,
            onAddStudyLanguage = onAddStudyLanguage,
            onSelectActiveStudyLanguage = onSelectActiveStudyLanguage,
            onRemoveStudyLanguage = onRemoveStudyLanguage,
            onSaveCustomStudyLanguage = onSaveCustomStudyLanguage,
            onGenerateCustomLanguageDirective = onGenerateCustomLanguageDirective,
            tetrisBoardSize = tetrisBoardSize,
            onSetTetrisBoardSize = onSetTetrisBoardSize,
            tetrisBackgroundStyle = tetrisBackgroundStyle,
            onSetTetrisBackgroundStyle = onSetTetrisBackgroundStyle,
            tetrisFadeEnabled = tetrisFadeEnabled,
            onSetTetrisFadeEnabled = onSetTetrisFadeEnabled,
            tetrisLiquidGravityEnabled = tetrisLiquidGravityEnabled,
            onSetTetrisLiquidGravityEnabled = onSetTetrisLiquidGravityEnabled,
            audioWordHighlightEnabled = audioWordHighlightEnabled,
            onSetAudioWordHighlightEnabled = onSetAudioWordHighlightEnabled,
            onApplyTheme = onApplyTheme,
            onUpdateLlmProvider = onUpdateLlmProvider,
            onUpdateGeminiKey = onUpdateGeminiKey,
            onConnectAndTestGeminiKey = onConnectAndTestGeminiKey,
            onAutoDetectAndSaveApiKey = onAutoDetectAndSaveApiKey,
            onSelectGeminiModel = onSelectGeminiModel,
            onRefreshGeminiModels = onRefreshGeminiModels,
            onUpdateCustomLlm = onUpdateCustomLlm,
            onUpdateOllama = onUpdateOllama,
            onToggleOllamaEnabled = onToggleOllamaEnabled,
            onToggleAllowCloudFallbackInNative = onToggleAllowCloudFallbackInNative,
            onToggleTwoPhaseStreaming = onToggleTwoPhaseStreaming,
            onSelectAppLanguage = onSelectAppLanguage,
            onUpdateDailyWordGoal = onUpdateDailyWordGoal,
            onToggleDailyReminder = onToggleDailyReminder,
            onExportJson = {
                onExportJson()
                Toast.makeText(context, "Vocabulário exportado em JSON.", Toast.LENGTH_SHORT).show()
            },
            onExportAnki = {
                onExportAnki()
                Toast.makeText(context, "Baralho exportado em Anki TSV.", Toast.LENGTH_SHORT).show()
            },
            onRequestResetDialog = { showResetDialog = true },
            onOpenAdvanced = openAdvanced,
            onOpenExternalLlmSync = onOpenExternalLlmSync,
            studyPrefs = studyPrefs,
            onSetNewCardsPerDay = onSetNewCardsPerDay,
            onSetReviewsPerDay = onSetReviewsPerDay,
            onSetDesiredRetention = onSetDesiredRetention,
            onSetDailyReminder = onSetDailyReminder,
            onSetCorrectionRigor = onSetCorrectionRigor,
            onSetResponseLength = onSetResponseLength,
            onSetManualCefrLevel = onSetManualCefrLevel,
            onOpenPluginStore = onOpenPluginStore,
            uiDensity = effectiveDensity,
            onSetUiDensity = setDensity,
            modifier = modifier
        )
    }

    if (showResetDialog) {
        Dialog(
            onDismissRequest = { showResetDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            LexiGlassModalContainer(
                theme = currentTheme,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp)
                    .widthIn(max = 460.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = "Resetar Dados?",
                        fontFamily = LexiFonts.Reading,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Escolha se deseja zerar apenas o progresso de repetição espaçada (mantendo documentos e conversas) ou apagar todos os dados do aplicativo.",
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.chipLabel,
                    lineHeight = 19.sp,
                    color = mutedColor
                )

                Spacer(modifier = Modifier.height(16.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LexiActionButton(
                        text = "Zerar progresso de revisão (SRS)",
                        onClick = {
                            onResetDatabase()
                            showResetDialog = false
                            Toast.makeText(context, "Progresso de revisão (SRS) zerado.", Toast.LENGTH_SHORT).show()
                        },
                        theme = currentTheme,
                        outlined = true,
                        contentColor = colors.warning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("confirm_reset_srs_btn")
                    )
                    LexiActionButton(
                        text = "Apagar todos os dados",
                        onClick = {
                            onWipeAllData()
                            showResetDialog = false
                            Toast.makeText(context, "Todos os dados locais foram apagados.", Toast.LENGTH_SHORT).show()
                        },
                        theme = currentTheme,
                        containerColor = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("confirm_wipe_all_data_btn")
                    )
                    LexiActionButton(
                        text = "Cancelar",
                        onClick = { showResetDialog = false },
                        theme = currentTheme,
                        outlined = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("cancel_reset_dialog_btn")
                    )
                }
            }
        }
    }
}

/**
 * Hub de Configurações estilo Android em 6 categorias (E49 / ADR 0038 / RF-120)
 * com sub-telas focadas e entrada destacada para o Modo Avançado.
 */
@Composable
private fun CategorizedSettingsContent(
    currentTheme: ThemeConfig,
    currentLanguage: AppLanguage,
    llmConfig: LLMConfig,
    availableGeminiModels: List<String>,
    isFetchingModels: Boolean,
    studyRhythm: StudyRhythmSnapshot,
    consolidatedCount: Int,
    masteredCount: Int,
    geminiConnectionState: GeminiConnectionState,
    autoDetectState: AutoDetectUiState,
    customAvailableModels: List<String>,
    nativeLlmManager: NativeLlmManager,
    hybridTtsRouter: HybridTtsRouter?,
    activeStudyLocale: String,
    selectedTargetLanguage: String? = null,
    onSelectTargetLanguage: (String) -> Unit = {},
    uxSensoryPrefs: com.example.ui.ux.UxSensoryPrefs,
    onSetReducedMotionOverride: (Boolean?) -> Unit,
    onSetHapticsEnabled: (Boolean) -> Unit,
    onSetQuietHoursEnabled: (Boolean) -> Unit,
    navStyle: com.example.data.NavStyle,
    onSetNavStyle: (com.example.data.NavStyle) -> Unit,
    drawerPluginsLayout: com.example.data.DrawerPluginsLayout,
    onSetDrawerPluginsLayout: (com.example.data.DrawerPluginsLayout) -> Unit,
    activeCategory: SettingsCategory?,
    onSelectCategory: (SettingsCategory?) -> Unit,
    writingPracticeMode: WritingPracticeMode,
    onSetWritingPracticeMode: (WritingPracticeMode) -> Unit,
    userLanguagesState: UserLanguagesState,
    onAddStudyLanguage: (String) -> Unit,
    onSelectActiveStudyLanguage: (String) -> Unit,
    onRemoveStudyLanguage: (String, Boolean) -> Unit,
    onSaveCustomStudyLanguage: (String, String, String, String, String, String) -> Result<CustomLanguageProfile>,
    onGenerateCustomLanguageDirective: (String, String, (Result<String>) -> Unit) -> Unit,
    tetrisBoardSize: TetrisBoardSize,
    onSetTetrisBoardSize: (TetrisBoardSize) -> Unit,
    tetrisBackgroundStyle: TetrisBackgroundStyle,
    onSetTetrisBackgroundStyle: (TetrisBackgroundStyle) -> Unit,
    tetrisFadeEnabled: Boolean,
    onSetTetrisFadeEnabled: (Boolean) -> Unit,
    tetrisLiquidGravityEnabled: Boolean = true,
    onSetTetrisLiquidGravityEnabled: (Boolean) -> Unit = {},
    audioWordHighlightEnabled: Boolean = true,
    onSetAudioWordHighlightEnabled: (Boolean) -> Unit = {},
    onApplyTheme: (ThemeConfig) -> Unit,
    onUpdateLlmProvider: (LLMProvider) -> Unit,
    onUpdateGeminiKey: (String) -> Unit,
    onConnectAndTestGeminiKey: (String) -> Unit,
    onAutoDetectAndSaveApiKey: (String) -> Unit,
    onSelectGeminiModel: (String) -> Unit,
    onRefreshGeminiModels: () -> Unit,
    onUpdateCustomLlm: (String, String, String, List<String>) -> Unit,
    onUpdateOllama: (String, String) -> Unit,
    onToggleOllamaEnabled: (Boolean) -> Unit,
    onToggleAllowCloudFallbackInNative: (Boolean) -> Unit,
    onToggleTwoPhaseStreaming: (Boolean) -> Unit,
    onSelectAppLanguage: (AppLanguage) -> Unit,
    onUpdateDailyWordGoal: (Int) -> Unit,
    onToggleDailyReminder: (Boolean) -> Unit,
    onExportJson: () -> Unit,
    onExportAnki: () -> Unit,
    onRequestResetDialog: () -> Unit,
    onOpenAdvanced: (AdvancedSettingsSection) -> Unit,
    onOpenExternalLlmSync: (() -> Unit)? = null,
    studyPrefs: com.example.core.study.StudyPreferences = com.example.core.study.StudyPreferences(),
    onSetNewCardsPerDay: (Int) -> Unit = {},
    onSetReviewsPerDay: (Int) -> Unit = {},
    onSetDesiredRetention: (Double) -> Unit = {},
    onSetDailyReminder: (Boolean, Int, Int) -> Unit = { _, _, _ -> },
    onSetCorrectionRigor: (com.example.core.study.CorrectionRigor) -> Unit = {},
    onSetResponseLength: (com.example.core.study.ResponseLength) -> Unit = {},
    onSetManualCefrLevel: (String) -> Unit = {},
    onOpenPluginStore: (() -> Unit)? = null,
    uiDensity: LexiDensity = LexiDensity.Comfortable,
    onSetUiDensity: (LexiDensity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = LocalLexiTokens.current
    val colors = currentTheme.colors
    val primaryColor = colors.accent
    val mutedColor = colors.textSecondary
    var advancedGroupExpanded by rememberSaveable { mutableStateOf(false) }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.textSecondary,
        focusedPlaceholderColor = colors.textSecondary,
        unfocusedPlaceholderColor = colors.textSecondary,
        cursorColor = colors.accent
    )

    val activeNativeId by nativeLlmManager.activeModelId.collectAsState()
    val installStates by nativeLlmManager.installStates.collectAsState()
    val installedCount = remember(installStates) {
        nativeLlmManager.getInstalledModelsCount()
    }
    var geminiKeyInput by remember(llmConfig.geminiApiKey) { mutableStateOf(llmConfig.geminiApiKey) }
    var showApiKeyText by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState(initial = 0)
    LaunchedEffect(activeCategory) {
        scrollState.scrollTo(0)
    }

    val density = LocalDensity.current
    val view = LocalView.current
    var outerBottomPx by remember { mutableIntStateOf(0) }
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val imeOverlapDp = remember(imeBottomPx, outerBottomPx, view.rootView.height) {
        if (imeBottomPx <= 0 || outerBottomPx <= 0) {
            0.dp
        } else {
            val keyboardTopPx = view.rootView.height - imeBottomPx
            val overlapPx = (outerBottomPx - keyboardTopPx).coerceAtLeast(0)
            with(density) { overlapPx.toDp() }
        }
    }

    val categorySummaries = remember(
        currentLanguage,
        writingPracticeMode,
        studyRhythm.dailyWordGoal,
        userLanguagesState,
        currentTheme.themeName,
        tetrisBoardSize,
        llmConfig,
        consolidatedCount,
        masteredCount,
        activeNativeId
    ) {
        buildSettingsCategorySummaries(
            currentLanguage = currentLanguage,
            writingPracticeMode = writingPracticeMode,
            dailyWordGoal = studyRhythm.dailyWordGoal,
            userLanguagesState = userLanguagesState,
            currentTheme = currentTheme,
            tetrisBoardSize = tetrisBoardSize,
            llmConfig = llmConfig,
            consolidatedCount = consolidatedCount,
            masteredCount = masteredCount,
            activeNativeModelId = activeNativeId
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .onGloballyPositioned { coords ->
                val bottom = coords.boundsInRoot().bottom.toInt()
                if (bottom > 0 && bottom != outerBottomPx) {
                    outerBottomPx = bottom
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = imeOverlapDp)
        ) {
            if (activeCategory != null) {
                val activeTitle = categorySummaries.firstOrNull { it.category == activeCategory }?.title
                    ?: "Configurações"
                SettingsCategorySubScreenHeader(
                    title = activeTitle,
                    backContentDescription = "Voltar às categorias",
                    theme = currentTheme,
                    onBack = { onSelectCategory(null) },
                    modifier = Modifier.padding(start = 12.dp, end = 16.dp, top = 8.dp)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = if (activeCategory == null) 12.dp else 4.dp,
                        bottom = 24.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (activeCategory == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_categories_home"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Configurações",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = I18n.tOr(
                            "settings_home_subtitle",
                            "Progresso, idiomas, IA e modelos, voz e aparência em um só lugar.",
                            currentLanguage
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor
                    )

                    // P14: raiz achatada — 5 categorias principais.
                    PRIMARY_SETTINGS_CATEGORIES.forEach { category ->
                        categorySummaries.firstOrNull { it.category == category }?.let { categoryModel ->
                            SettingsCategoryRow(
                                item = categoryModel,
                                theme = currentTheme,
                                onClick = { onSelectCategory(categoryModel.category) }
                            )
                        }
                    }

                    // Ferramentas: entrada para a loja de plugins.
                    if (onOpenPluginStore != null) {
                        SettingsGroupLabel(
                            title = I18n.tOr("settings_group_tools", "Ferramentas", currentLanguage),
                            theme = currentTheme
                        )
                        SettingsNavigationRow(
                            title = I18n.tOr("settings_tools_store_title", "Loja de ferramentas", currentLanguage),
                            summary = I18n.tOr(
                                "settings_tools_store_summary",
                                "Plugins de estudo: flashcards, leitura, shadowing e mais",
                                currentLanguage
                            ),
                            icon = Icons.Filled.Extension,
                            testTag = "settings_tools_plugin_store_row",
                            theme = currentTheme,
                            onClick = onOpenPluginStore
                        )
                    }

                    // Avançado (recolhível): Dados e backup sempre à mão; atalhos técnicos ao expandir.
                    SettingsCollapsibleGroupHeader(
                        title = I18n.tOr("settings_group_advanced", "Avançado", currentLanguage),
                        subtitle = if (advancedGroupExpanded) {
                            I18n.tOr(
                                "settings_group_advanced_expanded_summary",
                                "Provedores, modelos offline, voz na nuvem e diagnóstico",
                                currentLanguage
                            )
                        } else {
                            I18n.tOr(
                                "settings_group_advanced_collapsed_summary",
                                "Dados, backup e opções técnicas",
                                currentLanguage
                            )
                        },
                        expanded = advancedGroupExpanded,
                        onToggle = { advancedGroupExpanded = !advancedGroupExpanded },
                        theme = currentTheme,
                        testTag = "settings_advanced_group_toggle"
                    )
                    ADVANCED_GROUP_SETTINGS_CATEGORIES.forEach { category ->
                        categorySummaries.firstOrNull { it.category == category }?.let { categoryModel ->
                            SettingsCategoryRow(
                                item = categoryModel,
                                theme = currentTheme,
                                onClick = { onSelectCategory(categoryModel.category) }
                            )
                        }
                    }
                    if (advancedGroupExpanded) {
                        AdvancedShortcutRows(
                            theme = currentTheme,
                            onOpenAdvanced = onOpenAdvanced
                        )
                    }
                }
            } else {
                when (activeCategory) {
                    SettingsCategory.PRACTICE -> {
                        WritingPracticeModeCard(
                            currentTheme = currentTheme,
                            currentLanguage = currentLanguage,
                            writingPracticeMode = writingPracticeMode,
                            onSetWritingPracticeMode = onSetWritingPracticeMode
                        )
                        StudyRhythmCard(
                            currentTheme = currentTheme,
                            studyRhythm = studyRhythm,
                            onUpdateDailyWordGoal = onUpdateDailyWordGoal,
                            onSetQuietHoursEnabled = onSetQuietHoursEnabled
                        )
                        SrsLimitsAndReminderSettingsCard(
                            currentTheme = currentTheme,
                            studyPrefs = studyPrefs,
                            onSetNewCardsPerDay = onSetNewCardsPerDay,
                            onSetReviewsPerDay = onSetReviewsPerDay,
                            onSetDesiredRetention = onSetDesiredRetention,
                            onSetDailyReminder = onSetDailyReminder
                        )
                        ChatPedagogySettingsCard(
                            currentTheme = currentTheme,
                            studyPrefs = studyPrefs,
                            onSetCorrectionRigor = onSetCorrectionRigor,
                            onSetResponseLength = onSetResponseLength,
                            onSetManualCefrLevel = onSetManualCefrLevel
                        )
                    }

                    SettingsCategory.LANGUAGES -> {
                        StudyLanguagesManagerCard(
                            currentTheme = currentTheme,
                            userLanguagesState = userLanguagesState,
                            onAddStudyLanguage = { code ->
                                onAddStudyLanguage(code)
                                if (selectedTargetLanguage == null) {
                                    onSelectTargetLanguage(code)
                                }
                            },
                            onSelectActiveStudyLanguage = { code ->
                                onSelectActiveStudyLanguage(code)
                            },
                            onRemoveStudyLanguage = onRemoveStudyLanguage,
                            onSaveCustomStudyLanguage = { display, native, bcp47, inkTag, directive, flag ->
                                onSaveCustomStudyLanguage(display, native, bcp47, inkTag, directive, flag)
                            },
                            onGenerateCustomLanguageDirective = onGenerateCustomLanguageDirective
                        )
                    }

                    SettingsCategory.APPEARANCE -> {
                        ThemeSelectorCard(
                            currentTheme = currentTheme,
                            onApplyTheme = onApplyTheme
                        )
                        DensitySelectorCard(
                            currentTheme = currentTheme,
                            density = uiDensity,
                            onSelectDensity = onSetUiDensity
                        )
                        AppearanceSensoryAndNavCard(
                            currentTheme = currentTheme,
                            currentLanguage = currentLanguage,
                            uxSensoryPrefs = uxSensoryPrefs,
                            onSetReducedMotionOverride = onSetReducedMotionOverride,
                            onSetHapticsEnabled = onSetHapticsEnabled,
                            audioWordHighlightEnabled = audioWordHighlightEnabled,
                            onSetAudioWordHighlightEnabled = onSetAudioWordHighlightEnabled,
                            navStyle = navStyle,
                            onSetNavStyle = onSetNavStyle,
                            drawerPluginsLayout = drawerPluginsLayout,
                            onSetDrawerPluginsLayout = onSetDrawerPluginsLayout
                        )
                        TetrisAppearanceSlotCard(
                            currentTheme = currentTheme,
                            tetrisBoardSize = tetrisBoardSize,
                            onSetTetrisBoardSize = onSetTetrisBoardSize,
                            tetrisBackgroundStyle = tetrisBackgroundStyle,
                            onSetTetrisBackgroundStyle = onSetTetrisBackgroundStyle,
                            tetrisFadeEnabled = tetrisFadeEnabled,
                            onSetTetrisFadeEnabled = onSetTetrisFadeEnabled,
                            tetrisLiquidGravityEnabled = tetrisLiquidGravityEnabled,
                            onSetTetrisLiquidGravityEnabled = onSetTetrisLiquidGravityEnabled
                        )
                    }

                    SettingsCategory.VOICE_AUDIO -> {
                        VoiceBasicSettingsCard(
                            context = LocalContext.current,
                            currentTheme = currentTheme,
                            router = hybridTtsRouter,
                            activeStudyLocale = activeStudyLocale,
                            // P14: abre a seção própria de voz (antes caía em AI_PROVIDERS).
                            onOpenVoiceAdvanced = { onOpenAdvanced(AdvancedSettingsSection.VOICE) }
                        )
                    }

                    SettingsCategory.AI_TUTOR -> {
                        AiTutorBasicCategoryContent(
                            currentTheme = currentTheme,
                            currentLanguage = currentLanguage,
                            llmConfig = llmConfig,
                            availableGeminiModels = availableGeminiModels,
                            customAvailableModels = customAvailableModels,
                            isFetchingModels = isFetchingModels,
                            geminiConnectionState = geminiConnectionState,
                            autoDetectState = autoDetectState,
                            nativeLlmManager = nativeLlmManager,
                            activeNativeId = activeNativeId,
                            installedCount = installedCount,
                            geminiKeyInput = geminiKeyInput,
                            onGeminiKeyInputChange = { geminiKeyInput = it },
                            showApiKeyText = showApiKeyText,
                            onToggleShowApiKey = { showApiKeyText = !showApiKeyText },
                            textFieldColors = textFieldColors,
                            onUpdateLlmProvider = onUpdateLlmProvider,
                            onUpdateGeminiKey = onUpdateGeminiKey,
                            onConnectAndTestGeminiKey = onConnectAndTestGeminiKey,
                            onAutoDetectAndSaveApiKey = onAutoDetectAndSaveApiKey,
                            onSelectGeminiModel = onSelectGeminiModel,
                            onRefreshGeminiModels = onRefreshGeminiModels,
                            onUpdateCustomLlm = onUpdateCustomLlm,
                            onUpdateOllama = onUpdateOllama,
                            onToggleOllamaEnabled = onToggleOllamaEnabled,
                            onToggleAllowCloudFallbackInNative = onToggleAllowCloudFallbackInNative,
                            onOpenExternalLlmSync = onOpenExternalLlmSync
                        )
                    }

                    SettingsCategory.DATA -> {
                        DataSettingsSummaryCard(
                            currentTheme = currentTheme,
                            consolidatedCount = consolidatedCount,
                            masteredCount = masteredCount,
                            onExportJson = onExportJson,
                            onExportAnki = onExportAnki,
                            onOpenAdvancedDiagnostics = onOpenAdvanced,
                            onRequestResetDialog = onRequestResetDialog,
                            diagnosticReportContext = mapOf(
                                "Provedor IA" to llmConfig.provider.name,
                                "Modelo Gemini" to llmConfig.geminiSelectedModel,
                                "Modelo Custom" to llmConfig.customPrimaryModel,
                                "Ollama Ativo" to llmConfig.ollamaEnabled.toString()
                            ),
                            // P14: "Resposta em 2 fases" mora em Diagnóstico, com aviso.
                            twoPhaseStreamingEnabled = llmConfig.twoPhaseStreamingEnabled,
                            onToggleTwoPhaseStreaming = onToggleTwoPhaseStreaming
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    theme: ThemeConfig,
    testTag: String
) {
    val colors = theme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                fontFamily = LexiFonts.Ui,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.chipLabel,
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                fontFamily = LexiFonts.Ui,
                style = MaterialTheme.typography.labelSmall,
                lineHeight = 14.sp,
                color = colors.textSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudyRhythmCard(
    currentTheme: ThemeConfig,
    studyRhythm: StudyRhythmSnapshot,
    onUpdateDailyWordGoal: (Int) -> Unit,
    onSetQuietHoursEnabled: (Boolean) -> Unit
) {
    val tokens = LocalLexiTokens.current
    val colors = currentTheme.colors
    LexiSurfaceCard(
        theme = currentTheme,
        modifier = Modifier.testTag("study_rhythm_settings_card"),
        translucent = true,
        cornerRadius = tokens.radiusMedium,
        contentPadding = 16.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Meta Diária de Palavras & Ritmo",
                fontFamily = LexiFonts.Reading,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.chatBody,
                color = colors.textPrimary
            )
            Text(
                text = "Meta diária (${studyRhythm.dailyWordGoal} palavras/dia) • ${studyRhythm.daysStudiedLast7}/${studyRhythm.weeklyGoalDays} dias nos últimos 7 dias.",
                fontFamily = LexiFonts.Ui,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(3 to "Leve (3)", 5 to "Equilibrada (5)", 10 to "Imersiva (10)").forEach { (goal, label) ->
                    val selected = studyRhythm.dailyWordGoal == goal
                    Box(
                        modifier = Modifier
                            .heightIn(min = tokens.touchTargetMin)
                            .bouncingClickable { onUpdateDailyWordGoal(goal) }
                            .testTag("daily_goal_chip_$goal"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = if (selected) colors.accentSoft else colors.background,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
                            modifier = Modifier.heightIn(min = tokens.visualChipHeight)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) colors.accent else colors.textPrimary,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }
            SettingsSwitchRow(
                title = "Horário de silêncio (22h–07h)",
                subtitle = "Impede notificações noturnas respeitando seu descanso.",
                checked = studyRhythm.quietHoursEnabled,
                onCheckedChange = onSetQuietHoursEnabled,
                theme = currentTheme,
                testTag = "switch_quiet_hours"
            )
        }
    }
}

@Composable
private fun AppearanceSensoryAndNavCard(
    currentTheme: ThemeConfig,
    currentLanguage: AppLanguage,
    uxSensoryPrefs: com.example.ui.ux.UxSensoryPrefs,
    onSetReducedMotionOverride: (Boolean?) -> Unit,
    onSetHapticsEnabled: (Boolean) -> Unit,
    audioWordHighlightEnabled: Boolean = true,
    onSetAudioWordHighlightEnabled: (Boolean) -> Unit = {},
    navStyle: com.example.data.NavStyle,
    onSetNavStyle: (com.example.data.NavStyle) -> Unit,
    drawerPluginsLayout: com.example.data.DrawerPluginsLayout,
    onSetDrawerPluginsLayout: (com.example.data.DrawerPluginsLayout) -> Unit
) {
    val tokens = LocalLexiTokens.current
    val colors = currentTheme.colors
    val systemReducedMotion = com.example.ui.ux.isSystemReducedMotion(LocalContext.current)
    val effectiveReducedMotion = com.example.ui.ux.resolveReducedMotion(
        systemReduced = systemReducedMotion,
        userOverride = uxSensoryPrefs.reducedMotionOverride
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("appearance_sensory_nav_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Conforto",
            fontFamily = LexiFonts.Ui,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelLarge,
            color = colors.textSecondary
        )
        HorizontalDivider(color = colors.border.copy(alpha = 0.45f), thickness = 0.5.dp)
        SettingsSwitchRow(
            title = "Reduzir movimento",
            subtitle = "Desativa pulsos e animações contínuas.",
            checked = effectiveReducedMotion,
            onCheckedChange = { checked -> onSetReducedMotionOverride(checked) },
            theme = currentTheme,
            testTag = "switch_reduced_motion"
        )
        SettingsSwitchRow(
            title = "Feedback tátil (vibração)",
            subtitle = "Resposta tátil leve em ações principais.",
            checked = uxSensoryPrefs.hapticsEnabled,
            onCheckedChange = onSetHapticsEnabled,
            theme = currentTheme,
            testTag = "switch_haptics_enabled"
        )
        SettingsSwitchRow(
            title = "Destacar palavra durante áudio",
            subtitle = "Ilumina suavemente a palavra falada na cor do tema.",
            checked = audioWordHighlightEnabled,
            onCheckedChange = onSetAudioWordHighlightEnabled,
            theme = currentTheme,
            testTag = "switch_audio_word_highlight_enabled"
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = I18n.t("nav_style_title", currentLanguage),
                fontFamily = LexiFonts.Ui,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.chipLabel,
                color = colors.textPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    com.example.data.NavStyle.DRAWER to "nav_style_drawer" to "nav_style_drawer_btn",
                    com.example.data.NavStyle.DOCK to "nav_style_dock" to "nav_style_dock_btn"
                ).forEach { (stylePair, btnTag) ->
                    val (styleOption, labelKey) = stylePair
                    val isSelected = navStyle == styleOption
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = tokens.touchTargetMin)
                            .bouncingClickable { onSetNavStyle(styleOption) }
                            .testTag(btnTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = if (isSelected) colors.accentSoft else colors.background,
                            shape = RoundedCornerShape(tokens.radiusSmall),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) colors.accent else colors.border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = tokens.visualSecondaryControlHeight)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = I18n.t(labelKey, currentLanguage),
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.chipLabel,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) colors.accent else colors.textPrimary,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .testTag("drawer_plugins_layout_section"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Plugins no menu lateral (Drawer)",
                fontFamily = LexiFonts.Ui,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.chipLabel,
                color = colors.textPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple(
                        com.example.data.DrawerPluginsLayout.EXPANDABLE_DRAWER,
                        "Gaveta de seleção",
                        "drawer_plugins_layout_expandable_btn"
                    ),
                    Triple(
                        com.example.data.DrawerPluginsLayout.HORIZONTAL_SCROLL,
                        "Rolagem horizontal",
                        "drawer_plugins_layout_horizontal_btn"
                    ),
                    Triple(
                        com.example.data.DrawerPluginsLayout.VERTICAL_SCROLL,
                        "Rolagem vertical",
                        "drawer_plugins_layout_vertical_btn"
                    )
                ).forEach { (layoutOption, label, btnTag) ->
                    com.example.ui.ajustes.SettingsSelectableOptionPill(
                        label = label,
                        selected = drawerPluginsLayout == layoutOption,
                        theme = currentTheme,
                        testTag = btnTag,
                        onClick = { onSetDrawerPluginsLayout(layoutOption) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeSelectorCard(
    currentTheme: ThemeConfig,
    onApplyTheme: (ThemeConfig) -> Unit
) {
    val tokens = LocalLexiTokens.current
    val colors = currentTheme.colors
    val primaryColor = colors.accent
    val context = LocalContext.current
    // "Seguir sistema": estado de processo compartilhado com o BaseViewModel (lexicage_ui_prefs).
    val themeMode by remember(context) { ThemeModePreferences.observe(context) }.collectAsState()
    val followSystem = themeMode.followSystem
    val followLightName = remember(themeMode) { themeMode.lightTheme.themeName }
    val followDarkName = remember(themeMode) { themeMode.darkTheme.themeName }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("theme_selector_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Tema",
            fontFamily = LexiFonts.Ui,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelLarge,
            color = colors.textSecondary
        )
        HorizontalDivider(color = colors.border.copy(alpha = 0.45f), thickness = 0.5.dp)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm)
        ) {
            SettingsSelectableOptionPill(
                label = I18n.tOr("theme_mode_fixed_label", "Tema fixo"),
                selected = !followSystem,
                theme = currentTheme,
                testTag = "theme_mode_fixed",
                onClick = {
                    if (followSystem) {
                        // Mantém como tema fixo o que está na tela agora.
                        ThemeModePreferences.setFollowSystem(context, false)
                        onApplyTheme(currentTheme)
                    }
                },
                modifier = Modifier.weight(1f)
            )
            SettingsSelectableOptionPill(
                label = I18n.tOr("theme_mode_follow_system_label", "Seguir sistema"),
                selected = followSystem,
                theme = currentTheme,
                testTag = "theme_mode_follow_system",
                onClick = {
                    if (!followSystem) {
                        // O tema atual vira a escolha da sua polaridade; a outra fica no padrão
                        // (Cupertino Pure / Midnight Obsidian) ou na escolha anterior.
                        ThemeModePreferences.rememberThemeForPolarity(context, currentTheme)
                        ThemeModePreferences.setFollowSystem(context, true)
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
        if (followSystem) {
            Text(
                text = I18n.formatOr(
                    "theme_follow_system_summary",
                    "Claro: $followLightName · Escuro: $followDarkName. " +
                        "Toque num tema claro ou escuro para trocar a escolha daquela aparência.",
                    followLightName,
                    followDarkName
                ),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.testTag("theme_follow_system_summary")
            )
        }

        val allThemes = remember {
            listOf(
                "Cupertino Pure" to ThemeConfig.fromJson(ThemeConfig.CUPERTINO_PURE_LIGHT_JSON),
                "Pergaminho & Âmbar" to ThemeConfig.fromJson(ThemeConfig.PARCHMENT_AMBER_LIGHT_JSON),
                "Sálvia Nórdico" to ThemeConfig.fromJson(ThemeConfig.NORDIC_SAGE_LIGHT_JSON),
                "Espresso Dark" to ThemeConfig.fromJson(ThemeConfig.ESPRESSO_DARK_JSON),
                "Midnight Obsidian" to ThemeConfig.fromJson(ThemeConfig.MIDNIGHT_OBSIDIAN_DARK_JSON),
                "Floresta Nórdica" to ThemeConfig.fromJson(ThemeConfig.NORDIC_FOREST_DARK_JSON),
                "Agent Dark" to ThemeConfig.fromJson(ThemeConfig.AGENT_DARK_JSON)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("theme_grid_3x2"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            allThemes.chunked(3).forEach { rowThemes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowThemes.forEach { (name, themeConfig) ->
                        val isSelected = if (followSystem) {
                            themeConfig.themeName == followLightName || themeConfig.themeName == followDarkName
                        } else {
                            currentTheme.themeName == themeConfig.themeName
                        }
                        Surface(
                            color = if (isSelected) colors.accentSoft else colors.card,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(
                                if (isSelected) 1.5.dp else 1.dp,
                                if (isSelected) primaryColor else colors.border
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 76.dp)
                                .bouncingClickable {
                                    if (followSystem) {
                                        ThemeModePreferences.rememberThemeForPolarity(context, themeConfig)
                                    }
                                    onApplyTheme(themeConfig)
                                }
                                .testTag("theme_tile_${themeConfig.themeName}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = name,
                                    fontFamily = LexiFonts.Ui,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelMedium,
                                    lineHeight = 15.sp,
                                    maxLines = 2,
                                    textAlign = TextAlign.Center,
                                    color = if (isSelected) primaryColor else colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .background(themeConfig.colors.background)
                                            .border(0.5.dp, colors.border, CircleShape)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .background(themeConfig.colors.surface)
                                            .border(0.5.dp, colors.border, CircleShape)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .background(themeConfig.colors.accent)
                                    )
                                }
                            }
                        }
                    }
                    // Mantém a grade de 3 colunas quando a última linha está incompleta (7º tema).
                    repeat(3 - rowThemes.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * Aparência > Densidade (P14 / análise §3.6): Compacto (0.85) ou Confortável (1.0, padrão).
 * Escala espaçamentos e alturas visuais via [LexiDensity]; alvos de toque continuam >= 48dp.
 */
@Composable
private fun DensitySelectorCard(
    currentTheme: ThemeConfig,
    density: LexiDensity,
    onSelectDensity: (LexiDensity) -> Unit
) {
    val tokens = LocalLexiTokens.current
    val colors = currentTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("appearance_density_card"),
        verticalArrangement = Arrangement.spacedBy(tokens.spacingSm)
    ) {
        Text(
            text = I18n.tOr("density_title", "Densidade"),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = colors.textSecondary
        )
        HorizontalDivider(color = colors.border.copy(alpha = 0.45f), thickness = 0.5.dp)
        Text(
            text = I18n.tOr("density_description", "Compacto mostra mais conteúdo por tela; os botões mantêm a área de toque."),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm)
        ) {
            listOf(
                Triple(LexiDensity.Compact, I18n.tOr("density_option_compact", "Compacto"), "density_option_compact"),
                Triple(LexiDensity.Comfortable, I18n.tOr("density_option_comfortable", "Confortável"), "density_option_comfortable")
            ).forEach { (option, label, tag) ->
                SettingsSelectableOptionPill(
                    label = label,
                    selected = density == option,
                    theme = currentTheme,
                    testTag = tag,
                    onClick = { onSelectDensity(option) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** Atalhos do grupo recolhível "Avançado" para cada seção da tela cheia técnica. */
@Composable
private fun AdvancedShortcutRows(
    theme: ThemeConfig,
    onOpenAdvanced: (AdvancedSettingsSection) -> Unit
) {
    SettingsNavigationRow(
        title = I18n.tOr("settings_advanced_ai_providers_title", "Provedores de IA"),
        summary = I18n.tOr("settings_advanced_ai_providers_summary", "Diagnóstico de conexão, Gemini, OpenAI-compatível e Ollama"),
        icon = Icons.Filled.CloudDone,
        testTag = "settings_advanced_ai_providers_row",
        theme = theme,
        onClick = { onOpenAdvanced(AdvancedSettingsSection.AI_PROVIDERS) }
    )
    SettingsNavigationRow(
        title = I18n.tOr("settings_advanced_offline_models_title", "Modelos offline"),
        summary = I18n.tOr("settings_advanced_offline_models_summary", "Token Hugging Face e catálogo de modelos no aparelho"),
        icon = Icons.Filled.PhoneAndroid,
        testTag = "settings_advanced_offline_models_row",
        theme = theme,
        onClick = { onOpenAdvanced(AdvancedSettingsSection.OFFLINE_MODELS) }
    )
    SettingsNavigationRow(
        title = I18n.tOr("settings_advanced_voice_title", "Voz avançada"),
        summary = I18n.tOr("settings_advanced_voice_summary", "Voz na nuvem, provedores TTS e proxy seguro"),
        icon = Icons.Filled.RecordVoiceOver,
        testTag = "settings_advanced_voice_row",
        theme = theme,
        onClick = { onOpenAdvanced(AdvancedSettingsSection.VOICE) }
    )
    SettingsNavigationRow(
        title = I18n.tOr("settings_advanced_diagnostics_title", "Dados e diagnóstico"),
        summary = I18n.tOr("settings_advanced_diagnostics_summary", "Privacidade, cache, cobertura Pareto e registro técnico"),
        icon = Icons.Filled.NetworkCheck,
        testTag = "settings_advanced_diagnostics_row",
        theme = theme,
        onClick = { onOpenAdvanced(AdvancedSettingsSection.DATA_DIAGNOSTICS) }
    )
}

@Composable
private fun AiTutorBasicCategoryContent(
    currentTheme: ThemeConfig,
    currentLanguage: AppLanguage,
    llmConfig: LLMConfig,
    availableGeminiModels: List<String>,
    customAvailableModels: List<String>,
    isFetchingModels: Boolean,
    geminiConnectionState: GeminiConnectionState,
    autoDetectState: AutoDetectUiState,
    nativeLlmManager: NativeLlmManager,
    activeNativeId: String?,
    installedCount: Int,
    geminiKeyInput: String,
    onGeminiKeyInputChange: (String) -> Unit,
    showApiKeyText: Boolean,
    onToggleShowApiKey: () -> Unit,
    textFieldColors: androidx.compose.material3.TextFieldColors,
    onUpdateLlmProvider: (LLMProvider) -> Unit,
    onUpdateGeminiKey: (String) -> Unit,
    onConnectAndTestGeminiKey: (String) -> Unit,
    onAutoDetectAndSaveApiKey: (String) -> Unit,
    onSelectGeminiModel: (String) -> Unit,
    onRefreshGeminiModels: () -> Unit,
    onUpdateCustomLlm: (String, String, String, List<String>) -> Unit,
    onUpdateOllama: (String, String) -> Unit,
    onToggleOllamaEnabled: (Boolean) -> Unit,
    onToggleAllowCloudFallbackInNative: (Boolean) -> Unit,
    onOpenExternalLlmSync: (() -> Unit)?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tokens = LocalLexiTokens.current
    val colors = currentTheme.colors
    val primaryColor = colors.accent
    val mutedColor = colors.textSecondary

    val isOfflineMode = llmConfig.provider == LLMProvider.NATIVE
    val isConnected = when (llmConfig.provider) {
        LLMProvider.GEMINI -> ApiKeyAutoDetector.isProviderConfigured(llmConfig, LLMProvider.GEMINI) &&
            !geminiConnectionState.isError
        LLMProvider.CUSTOM_API -> ApiKeyAutoDetector.isProviderConfigured(llmConfig, LLMProvider.CUSTOM_API)
        LLMProvider.OLLAMA -> ApiKeyAutoDetector.isProviderConfigured(llmConfig, LLMProvider.OLLAMA)
        LLMProvider.NATIVE -> activeNativeId != null && installedCount > 0
    }

    var unifiedKeyOrUrlInput by rememberSaveable(llmConfig.geminiApiKey, llmConfig.customApiKey) {
        mutableStateOf(
            when (llmConfig.provider) {
                LLMProvider.CUSTOM_API -> llmConfig.customApiKey.ifBlank { llmConfig.geminiApiKey }
                else -> llmConfig.geminiApiKey
            }
        )
    }
    LaunchedEffect(geminiKeyInput) {
        if (geminiKeyInput.isNotBlank() && unifiedKeyOrUrlInput.isBlank()) {
            unifiedKeyOrUrlInput = geminiKeyInput
        }
    }

    var isTestingHealth by remember { mutableStateOf(false) }
    var healthReport by remember { mutableStateOf<ApiHealthReport?>(null) }
    var modelsMenuExpanded by remember { mutableStateOf(false) }
    var customServerExpanded by rememberSaveable {
        mutableStateOf(
            llmConfig.provider == LLMProvider.CUSTOM_API || llmConfig.provider == LLMProvider.OLLAMA
        )
    }
    var offlineCatalogExpanded by rememberSaveable { mutableStateOf(false) }
    var moreOptionsExpanded by rememberSaveable { mutableStateOf(false) }

    var customBaseUrlInput by rememberSaveable(llmConfig.customBaseUrl) {
        mutableStateOf(llmConfig.customBaseUrl)
    }
    var customApiKeyInput by rememberSaveable(llmConfig.customApiKey) {
        mutableStateOf(llmConfig.customApiKey)
    }
    var customModelInput by rememberSaveable(llmConfig.customPrimaryModel) {
        mutableStateOf(llmConfig.customPrimaryModel)
    }
    var ollamaUrlInput by rememberSaveable(llmConfig.ollamaBaseUrl) {
        mutableStateOf(llmConfig.ollamaBaseUrl)
    }
    var ollamaModelInput by rememberSaveable(llmConfig.ollamaModel) {
        mutableStateOf(llmConfig.ollamaModel)
    }
    var customServerError by remember { mutableStateOf<String?>(null) }

    val classifiedPreview = remember(unifiedKeyOrUrlInput) {
        ApiKeyAutoDetector.classifyInput(unifiedKeyOrUrlInput)
    }
    val detectedLabel = autoDetectState.detectedProviderLabel ?: when (classifiedPreview) {
        is com.example.data.llm.InputClassification.ApiKey -> classifiedPreview.primaryLabel
        is com.example.data.llm.InputClassification.ServerUrl ->
            if (classifiedPreview.looksLikeOllama) "Ollama Local" else "Servidor Próprio"
        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_single_screen_root"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Status + alternância Nuvem / Offline
        LexiSurfaceCard(
            theme = currentTheme,
            modifier = Modifier.testTag("ai_connection_status_card"),
            highlighted = isConnected,
            highlightColor = if (isConnected) colors.success else colors.warning,
            translucent = true,
            cornerRadius = tokens.radiusMedium,
            contentPadding = 16.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isOfflineMode) Icons.Filled.PhoneAndroid else Icons.Filled.CloudDone,
                        contentDescription = null,
                        tint = if (isConnected) colors.success else colors.warning,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isOfflineMode && isConnected -> "Offline ativo • ${activeNativeId ?: "LiteRT-LM"}"
                                isOfflineMode -> "Offline selecionado (gerencie um modelo abaixo)"
                                llmConfig.provider == LLMProvider.GEMINI && isConnected ->
                                    "Conectado • ${llmConfig.geminiSelectedModel.ifBlank { com.example.data.llm.LlmModelDefaults.DEFAULT_GEMINI_MODEL }}"
                                llmConfig.provider == LLMProvider.CUSTOM_API && isConnected ->
                                    "${OpenAiCompatLlmBackend.resolveProviderDisplayName(llmConfig.customBaseUrl)} • ${llmConfig.customPrimaryModel}"
                                llmConfig.provider == LLMProvider.OLLAMA && isConnected ->
                                    "Ollama ativo • ${llmConfig.ollamaModel}"
                                else -> "Assistente não conectado"
                            },
                            fontFamily = LexiFonts.Ui,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.chatBody,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (isOfflineMode) {
                                "Processamento local no aparelho sem depender da nuvem."
                            } else {
                                "Cole qualquer chave API ou URL abaixo — detecção automática."
                            },
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.chipLabel,
                            maxLines = 2,
                            color = mutedColor
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isCloudMode = llmConfig.provider != LLMProvider.NATIVE
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = tokens.touchTargetMin)
                            .bouncingClickable {
                                if (!isCloudMode) onUpdateLlmProvider(LLMProvider.GEMINI)
                            }
                            .testTag("ai_mode_cloud_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = if (isCloudMode) colors.accentSoft else colors.background,
                            shape = RoundedCornerShape(tokens.radiusSmall),
                            border = BorderStroke(1.dp, if (isCloudMode) colors.accent else colors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = tokens.visualSecondaryControlHeight)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "Nuvem",
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.chipLabel,
                                    fontWeight = if (isCloudMode) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isCloudMode) colors.accent else colors.textPrimary,
                                    maxLines = 2
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = tokens.touchTargetMin)
                            .bouncingClickable { onUpdateLlmProvider(LLMProvider.NATIVE) }
                            .testTag("ai_mode_offline_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = if (isOfflineMode) colors.accentSoft else colors.background,
                            shape = RoundedCornerShape(tokens.radiusSmall),
                            border = BorderStroke(1.dp, if (isOfflineMode) colors.accent else colors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = tokens.visualSecondaryControlHeight)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "Offline",
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.chipLabel,
                                    fontWeight = if (isOfflineMode) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isOfflineMode) colors.accent else colors.textPrimary,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Chave API com autodetecção + Modelo + Testar conexão
        LexiSurfaceCard(
            theme = currentTheme,
            modifier = Modifier.testTag("gemini_settings_card"),
            translucent = true,
            cornerRadius = tokens.radiusMedium,
            contentPadding = 16.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Chave de API",
                        fontFamily = LexiFonts.Ui,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    if (!detectedLabel.isNullOrBlank()) {
                        LexiPillBadge(
                            text = detectedLabel,
                            containerColor = colors.accentSoft,
                            contentColor = primaryColor,
                            modifier = Modifier.testTag("ai_detected_provider_badge")
                        )
                    }
                }

                OutlinedTextField(
                    value = unifiedKeyOrUrlInput,
                    onValueChange = { next ->
                        unifiedKeyOrUrlInput = next
                        onGeminiKeyInputChange(next)
                    },
                    placeholder = {
                        Text(
                            text = "Cole chave (AIza, AQ., sk-, gsk_, xai-) ou URL https://",
                            style = MaterialTheme.typography.chipLabel
                        )
                    },
                    visualTransformation = if (showApiKeyText) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = onToggleShowApiKey,
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = if (showApiKeyText) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showApiKeyText) "Ocultar chave" else "Mostrar chave",
                                tint = mutedColor
                            )
                        }
                    },
                    colors = textFieldColors,
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .lexiClarityMask()
                        .testTag("gemini_api_key_field")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val busy = geminiConnectionState.isTesting || isFetchingModels || autoDetectState.isDetecting
                    LexiActionButton(
                        text = if (busy) "Detectando..." else I18n.t("connect_and_test", currentLanguage),
                        icon = Icons.Filled.Save,
                        isLoading = busy,
                        enabled = !busy,
                        onClick = {
                            val trimmed = unifiedKeyOrUrlInput.trim()
                            onAutoDetectAndSaveApiKey(trimmed)
                            val looksGemini = trimmed.startsWith("AIza") || trimmed.startsWith("AQ.")
                            if (looksGemini || trimmed.isBlank()) {
                                onUpdateGeminiKey(trimmed)
                                onConnectAndTestGeminiKey(trimmed)
                            }
                        },
                        theme = currentTheme,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("save_gemini_key_btn")
                    )
                    LexiActionButton(
                        text = if (isTestingHealth) "Testando..." else "Testar conexão",
                        icon = Icons.Filled.NetworkCheck,
                        isLoading = isTestingHealth,
                        enabled = !isTestingHealth,
                        outlined = true,
                        contentColor = primaryColor,
                        onClick = {
                            scope.launch {
                                isTestingHealth = true
                                healthReport = runCatching {
                                    ApiHealthDiagnostic.runDiagnostic(context = context, config = llmConfig)
                                }.getOrNull()
                                isTestingHealth = false
                            }
                        },
                        theme = currentTheme,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("ai_test_connection_btn")
                    )
                }

                // Seletor de modelo para o provedor ativo
                val modelList = when (llmConfig.provider) {
                    LLMProvider.GEMINI -> availableGeminiModels.ifEmpty {
                        listOf("gemini-2.5-flash", "gemini-2.5-pro")
                    }
                    LLMProvider.CUSTOM_API -> customAvailableModels.ifEmpty {
                        listOf(llmConfig.customPrimaryModel).filter { it.isNotBlank() }
                    }
                    else -> emptyList()
                }
                val activeModelName = when (llmConfig.provider) {
                    LLMProvider.GEMINI -> llmConfig.geminiSelectedModel.ifBlank { com.example.data.llm.LlmModelDefaults.DEFAULT_GEMINI_MODEL }
                    LLMProvider.CUSTOM_API -> llmConfig.customPrimaryModel.ifBlank { "Selecione um modelo" }
                    LLMProvider.OLLAMA -> llmConfig.ollamaModel
                    LLMProvider.NATIVE -> activeNativeId ?: "Nenhum instalado"
                }

                if (modelList.isNotEmpty() && !isOfflineMode) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .bouncingClickable { modelsMenuExpanded = true }
                                .testTag("ai_model_selector_btn"),
                            shape = MaterialTheme.shapes.small,
                            color = colors.background,
                            border = BorderStroke(1.dp, colors.border)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Modelo ativo",
                                        fontFamily = LexiFonts.Ui,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = mutedColor
                                    )
                                    Text(
                                        text = activeModelName,
                                        fontFamily = LexiFonts.Mono,
                                        style = MaterialTheme.typography.chipLabel,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.textPrimary
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Filled.ExpandMore,
                                    contentDescription = null,
                                    tint = primaryColor
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = modelsMenuExpanded,
                            onDismissRequest = { modelsMenuExpanded = false },
                            containerColor = colors.card
                        ) {
                            modelList.take(40).forEach { modelId ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = modelId,
                                            fontFamily = LexiFonts.Mono,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.textPrimary
                                        )
                                    },
                                    onClick = {
                                        modelsMenuExpanded = false
                                        when (llmConfig.provider) {
                                            LLMProvider.GEMINI -> onSelectGeminiModel(modelId)
                                            LLMProvider.CUSTOM_API -> {
                                                customModelInput = modelId
                                                onUpdateCustomLlm(
                                                    llmConfig.customBaseUrl,
                                                    llmConfig.customApiKey,
                                                    modelId,
                                                    llmConfig.customFallbackModels
                                                )
                                            }
                                            else -> Unit
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                val bannerMessage = autoDetectState.statusMessage ?: geminiConnectionState.statusMessage
                val bannerIsError = if (autoDetectState.statusMessage != null) {
                    autoDetectState.isError
                } else {
                    geminiConnectionState.isError
                }
                if (!bannerMessage.isNullOrBlank()) {
                    Surface(
                        color = if (bannerIsError) colors.warningSoft else colors.successSoft,
                        shape = RoundedCornerShape(tokens.radiusSmall),
                        border = BorderStroke(1.dp, if (bannerIsError) colors.warning else colors.success),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(if (bannerIsError) "gemini_connection_error_banner" else "gemini_connection_ok_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (bannerIsError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = if (bannerIsError) colors.warning else colors.success,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = bannerMessage,
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.chipLabel,
                                color = colors.textPrimary
                            )
                        }
                    }
                }

                healthReport?.let { report ->
                    val ok = report.verdict == DiagnosisVerdict.API_HEALTHY
                    Surface(
                        color = if (ok) colors.successSoft else colors.warningSoft,
                        shape = RoundedCornerShape(tokens.radiusSmall),
                        border = BorderStroke(1.dp, if (ok) colors.success else colors.warning),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_health_diagnostic_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${report.verdict.badge} · ${report.providerLabel} (${report.latencyMs} ms)",
                                fontFamily = LexiFonts.Ui,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.chipLabel,
                                color = colors.textPrimary
                            )
                            Text(
                                text = report.humanSummary,
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // 3. Sincronizar LLM (migrado de Dados)
        if (onOpenExternalLlmSync != null) {
            LexiActionButton(
                text = "Sincronizar LLM",
                icon = Icons.Filled.Sync,
                onClick = onOpenExternalLlmSync,
                theme = currentTheme,
                outlined = true,
                contentColor = primaryColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = tokens.touchTargetMin)
                    .testTag("ai_external_llm_sync_btn")
            )
        }

        // 4. Servidor próprio (OpenAI-compat / Ollama)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = tokens.touchTargetMin)
                    .bouncingClickable { customServerExpanded = !customServerExpanded }
                    .testTag("ai_custom_server_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Servidor próprio",
                        fontFamily = LexiFonts.Ui,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "OpenAI-compatível (https://) e Ollama local",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.chipLabel,
                        maxLines = 2,
                        color = mutedColor
                    )
                }
                Icon(
                    imageVector = if (customServerExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = mutedColor
                )
            }
            if (customServerExpanded) {
                OutlinedTextField(
                    value = customBaseUrlInput,
                    onValueChange = {
                        customBaseUrlInput = it
                        customServerError = null
                    },
                    label = { Text("URL da API (https://)") },
                    singleLine = true,
                    colors = textFieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = customApiKeyInput,
                    onValueChange = { customApiKeyInput = it },
                    label = { Text("Chave da API Custom") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    colors = textFieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .lexiClarityMask()
                )
                OutlinedTextField(
                    value = customModelInput,
                    onValueChange = { customModelInput = it },
                    label = { Text("Modelo principal") },
                    singleLine = true,
                    colors = textFieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                customServerError?.let { err ->
                    Text(text = err, style = MaterialTheme.typography.labelMedium, color = colors.warning)
                }
                LexiActionButton(
                    text = "Usar servidor próprio",
                    onClick = {
                        val cleanedUrl = customBaseUrlInput.trim()
                        if (!OpenAiCompatLlmBackend.isAllowedCustomEndpointUrl(cleanedUrl)) {
                            customServerError = "Use URL https:// (ou localhost/loopback)."
                        } else {
                            onUpdateCustomLlm(
                                cleanedUrl,
                                customApiKeyInput.trim(),
                                customModelInput.trim(),
                                llmConfig.customFallbackModels
                            )
                            onUpdateLlmProvider(LLMProvider.CUSTOM_API)
                            Toast.makeText(context, "Servidor próprio salvo!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    theme = currentTheme,
                    outlined = true,
                    contentColor = primaryColor,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ollama Local",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.chatBody,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = llmConfig.ollamaEnabled,
                        onCheckedChange = onToggleOllamaEnabled
                    )
                }
                if (llmConfig.ollamaEnabled) {
                    OutlinedTextField(
                        value = ollamaUrlInput,
                        onValueChange = { ollamaUrlInput = it },
                        label = { Text("URL do Ollama") },
                        singleLine = true,
                        colors = textFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = ollamaModelInput,
                        onValueChange = { ollamaModelInput = it },
                        label = { Text("Modelo Ollama") },
                        singleLine = true,
                        colors = textFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LexiActionButton(
                        text = "Usar Ollama",
                        onClick = {
                            onUpdateOllama(ollamaUrlInput.trim(), ollamaModelInput.trim())
                            onUpdateLlmProvider(LLMProvider.OLLAMA)
                        },
                        theme = currentTheme,
                        outlined = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            HorizontalDivider(color = colors.border.copy(alpha = 0.45f), thickness = 0.5.dp)
        }

        // 5. Modelos offline inline
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = tokens.touchTargetMin)
                    .bouncingClickable { offlineCatalogExpanded = !offlineCatalogExpanded }
                    .testTag("open_native_catalog_btn"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Modelos offline",
                        fontFamily = LexiFonts.Ui,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = if (activeNativeId != null && installedCount > 0) {
                            "Ativo: $activeNativeId ($installedCount instalado(s))"
                        } else {
                            "Gemma / Qwen no aparelho sem internet"
                        },
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.chipLabel,
                        maxLines = 2,
                        color = mutedColor
                    )
                }
                Icon(
                    imageVector = if (offlineCatalogExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = mutedColor
                )
            }
            if (offlineCatalogExpanded) {
                NativeLlmCatalogCard(
                    colors = colors,
                    theme = currentTheme
                )
            }
            HorizontalDivider(color = colors.border.copy(alpha = 0.45f), thickness = 0.5.dp)
        }

        // 6. Mais opções recolhido (fallback em nuvem; "2 fases" foi para Dados > Diagnóstico)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = tokens.touchTargetMin)
                    .bouncingClickable { moreOptionsExpanded = !moreOptionsExpanded }
                    .testTag("ai_more_options_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mais opções",
                        fontFamily = LexiFonts.Ui,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = I18n.tOr("ai_more_options_summary", "Fallback em nuvem no modo offline"),
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.chipLabel,
                        maxLines = 2,
                        color = mutedColor
                    )
                }
                Icon(
                    imageVector = if (moreOptionsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = mutedColor
                )
            }
            if (moreOptionsExpanded) {
                SettingsSwitchRow(
                    title = "Fallback na nuvem no modo offline",
                    subtitle = "Usa nuvem caso o modelo local falhe",
                    checked = llmConfig.allowCloudFallbackInNative,
                    onCheckedChange = onToggleAllowCloudFallbackInNative,
                    theme = currentTheme,
                    testTag = "switch_allow_cloud_fallback_native"
                )
            }
        }
    }
}
