package com.example.ui.ajustes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.language.LanguageCatalog
import com.example.core.language.NativeLanguage
import com.example.data.analytics.lexiClarityMask
import com.example.data.language.CustomLanguageProfile
import com.example.data.language.LanguagePresetRegistry
import com.example.data.language.UserLanguageProfileRepository
import com.example.data.language.UserLanguagesState
import com.example.model.ThemeConfig
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiGlassModalContainer
import com.example.ui.components.LexiLanguageDrawerSelector
import com.example.ui.components.LexiLanguageOption
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import com.example.ui.theme.chipLabel
import com.example.ui.theme.chatBody

@Composable
fun StudyLanguagesManagerCard(
    currentTheme: ThemeConfig,
    userLanguagesState: UserLanguagesState,
    onAddStudyLanguage: (String) -> Unit,
    onSelectActiveStudyLanguage: (String) -> Unit,
    onRemoveStudyLanguage: (String, Boolean) -> Unit,
    onSaveCustomStudyLanguage: (String, String, String, String, String, String) -> Result<CustomLanguageProfile>,
    onGenerateCustomLanguageDirective: (String, String, (Result<String>) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = currentTheme.colors
    val tokens = LocalLexiTokens.current
    val canRemoveAny = userLanguagesState.addedLanguageCodes.size > 1
    var pendingRemovalCode by rememberSaveable { mutableStateOf<String?>(null) }
    var showCustomModal by rememberSaveable { mutableStateOf(false) }
    var activeLanguagesDrawerExpanded by rememberSaveable { mutableStateOf(false) }

    val normalizedAddedBcp47 = remember(userLanguagesState.addedLanguageCodes) {
        userLanguagesState.addedLanguageCodes.map { LanguageCatalog.normalizeToBcp47(it) ?: it }
    }
    val normalizedActiveBcp47 = remember(userLanguagesState.activeLanguageCode) {
        userLanguagesState.activeLanguageCode?.let { LanguageCatalog.normalizeToBcp47(it) ?: it }
    }

    val availablePresetsToAdd = remember(normalizedAddedBcp47) {
        LanguagePresetRegistry.allPresets.filter { it.bcp47Locale !in normalizedAddedBcp47 }
    }

    LexiSurfaceCard(
        theme = currentTheme,
        modifier = modifier
            .fillMaxWidth()
            .testTag("study_languages_manager_card"),
        translucent = true,
        cornerRadius = tokens.radiusMedium,
        contentPadding = 16.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Idioma de estudo",
                fontFamily = LexiFonts.Reading,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.chatBody,
                color = colors.textPrimary
            )
            Surface(
                color = colors.accentSoft,
                shape = RoundedCornerShape(tokens.radiusSmall),
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.28f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("study_native_language_notice")
            ) {
                Text(
                    text = "Idioma nativo do aplicativo: ${NativeLanguage.DISPLAY_NAME_PT} (${NativeLanguage.BCP47_CODE} · fixo)",
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
            Text(
                text = "Escolha o idioma ativo das conversas, flashcards, léxico e escrita, ou adicione novos idiomas (11 predefinidos + qualquer código BCP-47).",
                fontFamily = LexiFonts.Ui,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )

            if (userLanguagesState.addedLanguageCodes.isEmpty()) {
                Surface(
                    color = colors.background,
                    shape = RoundedCornerShape(tokens.radiusSmall),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("study_languages_empty_notice")
                ) {
                    Text(
                        text = "Nenhum idioma-alvo configurado ainda. Toque em um idioma abaixo para começar a estudar.",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            if (userLanguagesState.addedLanguageCodes.isNotEmpty()) {
                val activeDisplayCode = normalizedActiveBcp47
                    ?: (LanguageCatalog.normalizeToBcp47(userLanguagesState.addedLanguageCodes.first())
                        ?: userLanguagesState.addedLanguageCodes.first())
                val activePreset = LanguagePresetRegistry.forCode(activeDisplayCode)
                val hasActiveSelection = normalizedActiveBcp47 != null

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = if (hasActiveSelection) colors.accentSoft else colors.background,
                        shape = RoundedCornerShape(tokens.radiusSmall),
                        border = BorderStroke(
                            1.dp,
                            if (activeLanguagesDrawerExpanded || hasActiveSelection) colors.accent else colors.border
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = tokens.touchTargetMin)
                            .bouncingClickable { activeLanguagesDrawerExpanded = !activeLanguagesDrawerExpanded }
                            .testTag("study_active_language_drawer_toggle")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (hasActiveSelection) {
                                Text(text = activePreset.flagEmoji, style = MaterialTheme.typography.titleLarge)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${activePreset.displayNamePt} (${activePreset.bcp47Locale})",
                                        fontFamily = LexiFonts.Ui,
                                        style = MaterialTheme.typography.chipLabel,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${userLanguagesState.addedLanguageCodes.size} idioma(s) na gaveta",
                                        fontFamily = LexiFonts.Ui,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    color = colors.accent.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(tokens.radiusSmall),
                                    modifier = Modifier.testTag("study_lang_active_badge")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "Ativo",
                                            fontFamily = LexiFonts.Ui,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.accent
                                        )
                                    }
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Language,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Selecionar idioma ativo (${userLanguagesState.addedLanguageCodes.size})",
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.chipLabel,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Icon(
                                imageVector = if (activeLanguagesDrawerExpanded) {
                                    Icons.Filled.ExpandLess
                                } else {
                                    Icons.Filled.ExpandMore
                                },
                                contentDescription = if (activeLanguagesDrawerExpanded) {
                                    "Recolher idiomas ativos"
                                } else {
                                    "Expandir idiomas ativos"
                                },
                                tint = if (activeLanguagesDrawerExpanded || hasActiveSelection) {
                                    colors.accent
                                } else {
                                    colors.textSecondary
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = activeLanguagesDrawerExpanded) {
                        Surface(
                            color = colors.card,
                            shape = RoundedCornerShape(tokens.radiusSmall),
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(6.dp)
                                    .testTag("study_active_language_drawer_list"),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                userLanguagesState.addedLanguageCodes.forEach { rawCode ->
                                    val preset = LanguagePresetRegistry.forCode(rawCode)
                                    val itemBcp47 = LanguageCatalog.normalizeToBcp47(rawCode) ?: rawCode
                                    val tagSuffix = preset.isoCode.takeIf { it != "und" } ?: rawCode
                                    val isActive = normalizedActiveBcp47 != null && normalizedActiveBcp47 == itemBcp47
                                    Surface(
                                        color = if (isActive) colors.accentSoft else colors.background,
                                        shape = RoundedCornerShape(tokens.radiusSmall),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isActive) colors.accent else colors.border
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 52.dp)
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = tokens.touchTargetMin)
                                                    .bouncingClickable {
                                                        onSelectActiveStudyLanguage(itemBcp47)
                                                        activeLanguagesDrawerExpanded = false
                                                    }
                                                    .testTag("study_lang_select_$tagSuffix"),
                                                contentAlignment = Alignment.CenterStart
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = preset.flagEmoji,
                                                        style = MaterialTheme.typography.titleLarge
                                                    )
                                                    Column(modifier = Modifier.weight(1f, fill = false)) {
                                                        Text(
                                                            text = "${preset.displayNamePt} (${preset.bcp47Locale})",
                                                            fontFamily = LexiFonts.Ui,
                                                            style = MaterialTheme.typography.chipLabel,
                                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (isActive) colors.accent else colors.textPrimary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = preset.nativeName,
                                                            fontFamily = LexiFonts.Ui,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = colors.textSecondary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }

                                            IconButton(
                                                onClick = { pendingRemovalCode = itemBcp47 },
                                                enabled = canRemoveAny,
                                                modifier = Modifier
                                                    .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                                                    .testTag("study_lang_remove_$tagSuffix")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.DeleteOutline,
                                                    contentDescription = "Remover ${preset.displayNamePt}",
                                                    tint = if (canRemoveAny) colors.textSecondary else colors.border
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (availablePresetsToAdd.isNotEmpty()) {
                val addOptions = remember(availablePresetsToAdd) {
                    availablePresetsToAdd.map { preset ->
                        LexiLanguageOption(
                            code = preset.bcp47Locale,
                            flagEmoji = preset.flagEmoji,
                            title = "${preset.displayNamePt} (${preset.bcp47Locale})",
                            subtitle = preset.nativeName,
                            testTag = "add_builtin_lang_${preset.isoCode}"
                        )
                    }
                }
                Text(
                    text = if (userLanguagesState.addedLanguageCodes.isEmpty()) {
                        "Escolha o idioma que você quer aprender:"
                    } else {
                        "Adicionar idioma disponível:"
                    },
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary
                )
                LexiLanguageDrawerSelector(
                    theme = currentTheme,
                    options = addOptions,
                    selectedCode = null,
                    onSelect = { opt -> onAddStudyLanguage(opt.code) },
                    placeholderText = if (userLanguagesState.addedLanguageCodes.isEmpty()) {
                        "Selecionar idioma para aprender (${availablePresetsToAdd.size})"
                    } else {
                        "Adicionar idioma (${availablePresetsToAdd.size} disponíveis)"
                    },
                    toggleTestTag = "study_add_language_drawer_toggle",
                    listTestTag = "study_add_language_drawer_list"
                )
            }

            LexiActionButton(
                text = "Outro idioma (BCP-47)",
                icon = Icons.Filled.Add,
                outlined = true,
                contentColor = colors.accent,
                onClick = { showCustomModal = true },
                theme = currentTheme,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = tokens.touchTargetMin)
                    .testTag("add_custom_language_btn")
            )
        }
    }

    val removalCode = pendingRemovalCode
    if (removalCode != null) {
        RemoveLanguageConfirmationDialog(
            theme = currentTheme,
            isoCode = removalCode,
            onHideOnly = {
                onRemoveStudyLanguage(removalCode, false)
                pendingRemovalCode = null
            },
            onRemoveAndWipe = {
                onRemoveStudyLanguage(removalCode, true)
                pendingRemovalCode = null
            },
            onDismiss = { pendingRemovalCode = null }
        )
    }

    if (showCustomModal) {
        CustomLanguageModal(
            theme = currentTheme,
            onDismiss = { showCustomModal = false },
            onSave = { display, native, bcp47, inkTag, directive, flag ->
                val result = onSaveCustomStudyLanguage(display, native, bcp47, inkTag, directive, flag)
                if (result.isSuccess) {
                    showCustomModal = false
                }
                result
            },
            onGenerateDirectiveWithAi = onGenerateCustomLanguageDirective
        )
    }
}

@Composable
private fun RemoveLanguageConfirmationDialog(
    theme: ThemeConfig,
    isoCode: String,
    onHideOnly: () -> Unit,
    onRemoveAndWipe: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val preset = LanguagePresetRegistry.forCode(isoCode)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LexiGlassModalContainer(
            theme = theme,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .widthIn(max = 460.dp)
                .testTag("remove_language_dialog")
        ) {
            Text(
                text = "Remover ${preset.displayNamePt}?",
                fontFamily = LexiFonts.Reading,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Você pode apenas ocultar este idioma da lista (preservando palavras e revisões SRS salvas) ou apagar também todo o vocabulário desse idioma.",
                fontFamily = LexiFonts.Ui,
                style = MaterialTheme.typography.chipLabel,
                lineHeight = 19.sp,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LexiActionButton(
                    text = "Apenas ocultar da lista",
                    onClick = onHideOnly,
                    theme = theme,
                    outlined = true,
                    contentColor = colors.accent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = tokens.touchTargetMin)
                        .testTag("confirm_remove_lang_hide_btn")
                )
                LexiActionButton(
                    text = "Remover e apagar vocabulário",
                    onClick = onRemoveAndWipe,
                    theme = theme,
                    containerColor = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = tokens.touchTargetMin)
                        .testTag("confirm_remove_lang_wipe_btn")
                )
                LexiActionButton(
                    text = "Cancelar",
                    onClick = onDismiss,
                    theme = theme,
                    outlined = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = tokens.touchTargetMin)
                        .testTag("cancel_remove_lang_btn")
                )
            }
        }
    }
}

@Composable
private fun CustomLanguageModal(
    theme: ThemeConfig,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String) -> Result<CustomLanguageProfile>,
    onGenerateDirectiveWithAi: (String, String, (Result<String>) -> Unit) -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    var displayName by rememberSaveable { mutableStateOf("") }
    var nativeName by rememberSaveable { mutableStateOf("") }
    var bcp47 by rememberSaveable { mutableStateOf("") }
    var directive by rememberSaveable { mutableStateOf("") }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var isGeneratingAi by rememberSaveable { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.textSecondary,
        cursorColor = colors.accent
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LexiGlassModalContainer(
            theme = theme,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .widthIn(max = 480.dp)
                .testTag("custom_language_modal")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Adicionar Idioma Customizado",
                    fontFamily = LexiFonts.Reading,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Text(
                    text = "Qualquer idioma com código BCP-47 (ex.: ko-KR, pl-PL, sv-SE, nl-NL) ativa escrita manuscrita, leitura em voz e tutor adaptado.",
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )

                OutlinedTextField(
                    value = displayName,
                    onValueChange = {
                        displayName = it
                        errorMessage = null
                    },
                    label = { Text("Nome em Português (ex.: Coreano)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .lexiClarityMask()
                        .testTag("custom_lang_name_input")
                )

                OutlinedTextField(
                    value = nativeName,
                    onValueChange = { nativeName = it },
                    label = { Text("Nome nativo (opcional, ex.: 한국어)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .lexiClarityMask()
                        .testTag("custom_lang_native_input")
                )

                OutlinedTextField(
                    value = bcp47,
                    onValueChange = {
                        bcp47 = it
                        errorMessage = null
                    },
                    label = { Text("Código BCP-47 (ex.: ko-KR)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .lexiClarityMask()
                        .testTag("custom_lang_bcp47_input")
                )

                LexiActionButton(
                    text = if (isGeneratingAi) "Gerando diretiva..." else "Gerar diretiva com IA",
                    icon = Icons.Filled.AutoAwesome,
                    outlined = true,
                    contentColor = colors.accent,
                    isLoading = isGeneratingAi,
                    enabled = !isGeneratingAi,
                    onClick = {
                        val normalizedTag = UserLanguageProfileRepository.normalizeBcp47Tag(bcp47)
                        if (displayName.isBlank() || !UserLanguageProfileRepository.isValidBcp47(normalizedTag)) {
                            errorMessage = "Informe nome e código BCP-47 válido antes de gerar com IA."
                        } else {
                            errorMessage = null
                            isGeneratingAi = true
                            onGenerateDirectiveWithAi(displayName.trim(), normalizedTag) { res ->
                                isGeneratingAi = false
                                res.onSuccess { generated ->
                                    directive = generated
                                }.onFailure { err ->
                                    errorMessage = err.message
                                        ?: "Sem conexão/provedor de IA. Você pode preencher manualmente ou salvar assim mesmo."
                                }
                            }
                        }
                    },
                    theme = theme,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = tokens.touchTargetMin)
                        .testTag("custom_lang_ai_generate_btn")
                )

                OutlinedTextField(
                    value = directive,
                    onValueChange = {
                        if (it.length <= UserLanguageProfileRepository.MAX_DIRECTIVE_LENGTH) {
                            directive = it
                        }
                    },
                    label = {
                        Text(
                            "Diretiva pedagógica (${directive.length}/${UserLanguageProfileRepository.MAX_DIRECTIVE_LENGTH})"
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .lexiClarityMask()
                        .testTag("custom_lang_directive_input")
                )

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage.orEmpty(),
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("custom_lang_error_text")
                    )
                }

                LexiActionButton(
                    text = "Salvar idioma",
                    onClick = {
                        val res = onSave(
                            displayName,
                            nativeName.ifBlank { displayName },
                            bcp47,
                            bcp47,
                            directive,
                            "🌐"
                        )
                        res.onFailure { err ->
                            errorMessage = err.message ?: "Dados inválidos para o idioma."
                        }
                    },
                    theme = theme,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = tokens.touchTargetMin)
                        .testTag("custom_lang_save_btn")
                )

                LexiActionButton(
                    text = "Cancelar",
                    outlined = true,
                    onClick = onDismiss,
                    theme = theme,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = tokens.touchTargetMin)
                )
            }
        }
    }
}
