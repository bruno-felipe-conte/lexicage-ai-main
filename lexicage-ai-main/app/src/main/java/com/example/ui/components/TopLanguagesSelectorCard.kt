package com.example.ui.components

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ThemeColors
import com.example.model.ThemeConfig
import com.example.model.WorldLanguage
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiThemeConfig
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import java.util.Locale
import androidx.compose.material3.MaterialTheme
import com.example.ui.theme.chipLabel
import com.example.ui.theme.chatBody

@Composable
fun TopLanguagesSelectorCard(
    colors: ThemeColors,
    selectedLanguageCode: String,
    onSelectLanguage: (WorldLanguage) -> Unit,
    apiKey: String,
    onSaveApiKey: (String) -> Unit,
    onTestApiKey: () -> Unit,
    modifier: Modifier = Modifier,
    theme: ThemeConfig = LocalLexiThemeConfig.current,
    // P14 (onboarding no chat): permite reutilizar só a grade de idiomas.
    showStatusAndApiKey: Boolean = true,
    showCustomLanguage: Boolean = true,
    showSelectionToast: Boolean = true
) {
    val context = LocalContext.current
    val tokens = LocalLexiTokens.current
    val primaryColor = colors.accent
    val mutedColor = colors.textSecondary
    val hasActiveApiKey = apiKey.isNotBlank()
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

    var apiKeyInput by remember(apiKey) { mutableStateOf(apiKey) }
    var isApiKeyVisible by remember { mutableStateOf(false) }
    var showMoreLanguages by remember { mutableStateOf(false) }
    var showCustomInput by remember { mutableStateOf(false) }
    var customLangName by remember { mutableStateOf("") }
    var customLangCode by remember { mutableStateOf("") }
    var customLangEmoji by remember { mutableStateOf("🌐") }

    val selectedLang = remember(selectedLanguageCode) {
        (WorldLanguage.TOP_10_WORLD_LANGUAGES + WorldLanguage.OTHER_FEATURED_LANGUAGES)
            .find { it.code.equals(selectedLanguageCode, ignoreCase = true) }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showStatusAndApiKey) {
        // Header / Status card
        LexiSurfaceCard(
            theme = theme,
            modifier = Modifier.testTag("language_status_card"),
            highlighted = true,
            highlightColor = primaryColor,
            translucent = true,
            cornerRadius = tokens.radiusMedium,
            contentPadding = 14.dp
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isNarrow = maxWidth < 340.dp
                if (isNarrow) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(text = selectedLang?.flagEmoji ?: "🌍", style = MaterialTheme.typography.headlineSmall)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedLang?.let { "Padrão: ${it.namePt}" }
                                        ?: "Idioma Padrão & Motor Adaptativo",
                                    fontFamily = LexiFonts.Reading,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.chatBody,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = if (hasActiveApiKey) {
                                        "IA Conectada: Tradução e lematização ativas"
                                    } else {
                                        "Insira sua Chave de API para destravar novos idiomas"
                                    },
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = mutedColor
                                )
                            }
                        }
                        LexiPillBadge(
                            text = if (hasActiveApiKey) "Ativo (IA)" else "Básico",
                            containerColor = (if (hasActiveApiKey) colors.success else colors.warning).copy(alpha = 0.14f),
                            contentColor = if (hasActiveApiKey) colors.success else colors.warning,
                            borderColor = (if (hasActiveApiKey) colors.success else colors.warning).copy(alpha = 0.35f)
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(text = selectedLang?.flagEmoji ?: "🌍", style = MaterialTheme.typography.headlineSmall)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedLang?.let { "Padrão: ${it.namePt} (${it.nameNative})" }
                                        ?: "Idioma Padrão & Motor Adaptativo",
                                    fontFamily = LexiFonts.Reading,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.chatBody,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = if (hasActiveApiKey) {
                                        "IA Conectada: Tradução e lematização ativas para qualquer idioma"
                                    } else {
                                        "Insira sua Chave de API para destravar qualquer novo idioma"
                                    },
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = mutedColor
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        LexiPillBadge(
                            text = if (hasActiveApiKey) "Ativo (IA)" else "Básico",
                            containerColor = (if (hasActiveApiKey) colors.success else colors.warning).copy(alpha = 0.14f),
                            contentColor = if (hasActiveApiKey) colors.success else colors.warning,
                            borderColor = (if (hasActiveApiKey) colors.success else colors.warning).copy(alpha = 0.35f)
                        )
                    }
                }
            }
        }

        // API Key configuration card
        LexiSurfaceCard(
            theme = theme,
            modifier = Modifier.testTag("api_key_card"),
            translucent = true,
            cornerRadius = tokens.radiusMedium,
            contentPadding = 14.dp
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Key,
                    contentDescription = null,
                    tint = primaryColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Chave de API para Novos Idiomas (Gemini)",
                    fontFamily = LexiFonts.Ui,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textPrimary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = { apiKeyInput = it },
                placeholder = {
                    Text(
                        text = "Insira sua chave de API para novos idiomas...",
                        style = MaterialTheme.typography.chipLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                visualTransformation = if (isApiKeyVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(
                        onClick = { isApiKeyVisible = !isApiKeyVisible },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isApiKeyVisible) {
                                Icons.Filled.VisibilityOff
                            } else {
                                Icons.Filled.Visibility
                            },
                            contentDescription = if (isApiKeyVisible) "Ocultar chave" else "Mostrar chave",
                            tint = mutedColor
                        )
                    }
                },
                colors = textFieldColors,
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("api_key_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isUltraCompact = maxWidth < 320.dp
                if (isUltraCompact) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LexiActionButton(
                            text = "Salvar Chave",
                            icon = Icons.Filled.Save,
                            onClick = {
                                onSaveApiKey(apiKeyInput.trim())
                                Toast.makeText(context, "Chave de API salva!", Toast.LENGTH_SHORT).show()
                            },
                            theme = theme,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_api_key_btn")
                        )
                        LexiActionButton(
                            text = "Testar Conexão",
                            icon = Icons.Filled.Refresh,
                            onClick = onTestApiKey,
                            theme = theme,
                            outlined = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("test_api_key_btn")
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LexiActionButton(
                            text = "Salvar Chave",
                            icon = Icons.Filled.Save,
                            onClick = {
                                onSaveApiKey(apiKeyInput.trim())
                                Toast.makeText(context, "Chave de API salva!", Toast.LENGTH_SHORT).show()
                            },
                            theme = theme,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_api_key_btn")
                        )
                        LexiActionButton(
                            text = "Testar",
                            icon = Icons.Filled.Refresh,
                            onClick = onTestApiKey,
                            theme = theme,
                            outlined = true,
                            modifier = Modifier.testTag("test_api_key_btn")
                        )
                    }
                }
            }
        }

        } // fim showStatusAndApiKey

        // Top 10 World Languages grouped cleanly inside a single self-contained Card (compact 2-col grid)
        LexiSurfaceCard(
            theme = theme,
            modifier = Modifier.testTag("top_10_languages_card"),
            translucent = true,
            cornerRadius = tokens.radiusMedium,
            contentPadding = 14.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Top 10 Idiomas Mais Falados",
                    fontFamily = LexiFonts.Reading,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.chatBody,
                    color = colors.textPrimary
                )
                Text(
                    text = "Toque para definir o idioma padrão de aprendizado:",
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    color = mutedColor
                )

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val useTwoColumns = maxWidth >= 320.dp
                    if (useTwoColumns) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            WorldLanguage.TOP_10_WORLD_LANGUAGES.chunked(2).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowItems.forEach { lang ->
                                        val isSelected = selectedLanguageCode.equals(lang.code, ignoreCase = true)
                                        CompactWorldLanguageTile(
                                            lang = lang,
                                            isSelected = isSelected,
                                            colors = colors,
                                            theme = theme,
                                            primaryColor = primaryColor,
                                            onClick = {
                                                onSelectLanguage(lang)
                                                if (showSelectionToast) Toast.makeText(
                                                    context,
                                                    "${lang.flagEmoji} Idioma padrão alterado para ${lang.namePt}!",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (rowItems.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            WorldLanguage.TOP_10_WORLD_LANGUAGES.forEach { lang ->
                                val isSelected = selectedLanguageCode.equals(lang.code, ignoreCase = true)
                                CompactWorldLanguageTile(
                                    lang = lang,
                                    isSelected = isSelected,
                                    colors = colors,
                                    theme = theme,
                                    primaryColor = primaryColor,
                                    onClick = {
                                        onSelectLanguage(lang)
                                        if (showSelectionToast) Toast.makeText(
                                            context,
                                            "${lang.flagEmoji} Idioma padrão alterado para ${lang.namePt}!",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }

        // Collapsible Other Featured Languages card so nothing is orphaned across the bottom fold
        LexiSurfaceCard(
            theme = theme,
            modifier = Modifier.testTag("featured_languages_card"),
            translucent = true,
            cornerRadius = tokens.radiusMedium,
            contentPadding = 14.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .bouncingClickable { showMoreLanguages = !showMoreLanguages },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(text = "🏛️", style = MaterialTheme.typography.titleLarge)
                    Column {
                        Text(
                            text = "Outros Idiomas de Destaque (${WorldLanguage.OTHER_FEATURED_LANGUAGES.size})",
                            fontFamily = LexiFonts.Ui,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Idiomas adicionais para estudo",
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedColor
                        )
                    }
                }
                Icon(
                    imageVector = if (showMoreLanguages) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = mutedColor
                )
            }

            AnimatedVisibility(visible = showMoreLanguages) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WorldLanguage.OTHER_FEATURED_LANGUAGES.forEach { lang ->
                        val isSelected = selectedLanguageCode.equals(lang.code, ignoreCase = true)
                        WorldLanguageItemCard(
                            lang = lang,
                            isSelected = isSelected,
                            colors = colors,
                            theme = theme,
                            primaryColor = primaryColor,
                            onClick = {
                                onSelectLanguage(lang)
                                if (showSelectionToast) Toast.makeText(
                                    context,
                                    "${lang.flagEmoji} Idioma padrão alterado para ${lang.namePt}!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }
                }
            }
        }

        // Custom Language expandable card
        if (showCustomLanguage) LexiSurfaceCard(
            theme = theme,
            modifier = Modifier.testTag("custom_lang_card"),
            translucent = true,
            cornerRadius = tokens.radiusMedium,
            contentPadding = 14.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .bouncingClickable { showCustomInput = !showCustomInput },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(text = "✨", style = MaterialTheme.typography.titleLarge)
                    Column {
                        Text(
                            text = "Habilitar Novo Idioma Personalizado",
                            fontFamily = LexiFonts.Ui,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Coreano, Grego, Holandês, Turco, Latim, etc.",
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedColor
                        )
                    }
                }
                Icon(
                    imageVector = if (showCustomInput) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = mutedColor
                )
            }

            AnimatedVisibility(visible = showCustomInput) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = customLangName,
                        onValueChange = { customLangName = it },
                        label = { Text("Nome do Novo Idioma (ex: Coreano, Grego)") },
                        colors = textFieldColors,
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    )

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isTiny = maxWidth < 300.dp
                        if (isTiny) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = customLangCode,
                                    onValueChange = {
                                        customLangCode = it.lowercase(Locale.ROOT).take(4)
                                    },
                                    label = { Text("Código ISO (ex: ko, el)") },
                                    colors = textFieldColors,
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = customLangEmoji,
                                    onValueChange = { customLangEmoji = it.take(2) },
                                    label = { Text("Emoji") },
                                    colors = textFieldColors,
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = customLangCode,
                                    onValueChange = {
                                        customLangCode = it.lowercase(Locale.ROOT).take(4)
                                    },
                                    label = { Text("Código ISO (ex: ko, el)") },
                                    colors = textFieldColors,
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = customLangEmoji,
                                    onValueChange = { customLangEmoji = it.take(2) },
                                    label = { Text("Emoji") },
                                    colors = textFieldColors,
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.width(96.dp)
                                )
                            }
                        }
                    }

                    LexiActionButton(
                        text = "Habilitar e Definir como Padrão",
                        icon = Icons.Filled.Add,
                        onClick = {
                            val cleanName = customLangName.trim()
                            val cleanCode = customLangCode.trim().lowercase(Locale.ROOT)
                            val cleanEmoji = customLangEmoji.trim().ifEmpty { "🌐" }
                            if (cleanName.isNotEmpty() && cleanCode.isNotEmpty()) {
                                val newLang = WorldLanguage(
                                    code = cleanCode,
                                    namePt = cleanName,
                                    nameNative = cleanName,
                                    flagEmoji = cleanEmoji,
                                    speakersEstimate = "Personalizado",
                                    sampleLiterature = "Corpus personalizado via IA",
                                    isCustom = true
                                )
                                onSelectLanguage(newLang)
                                showCustomInput = false
                                Toast.makeText(
                                    context,
                                    "${newLang.flagEmoji} Idioma padrão alterado para ${newLang.namePt}!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                Toast.makeText(
                                    context,
                                    "Preencha o nome e o código do idioma.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        theme = theme,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("activate_custom_lang_btn")
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactWorldLanguageTile(
    lang: WorldLanguage,
    isSelected: Boolean,
    colors: ThemeColors,
    theme: ThemeConfig,
    primaryColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mutedColor = colors.textSecondary
    LexiSurfaceCard(
        theme = theme,
        modifier = modifier
            .heightIn(min = 52.dp)
            .bouncingClickable(onClick = onClick)
            .testTag("lang_item_${lang.code}"),
        highlighted = isSelected,
        highlightColor = primaryColor,
        containerColor = if (isSelected) primaryColor.copy(alpha = 0.14f) else colors.background,
        translucent = true,
        showMeniscus = isSelected,
        cornerRadius = 10.dp,
        contentPadding = 10.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = lang.flagEmoji, style = MaterialTheme.typography.titleLarge)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = lang.namePt,
                    fontFamily = LexiFonts.Ui,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.chipLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (isSelected) primaryColor else colors.textPrimary
                )
                Text(
                    text = lang.speakersEstimate,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = mutedColor
                )
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selecionado",
                    tint = primaryColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun WorldLanguageItemCard(
    lang: WorldLanguage,
    isSelected: Boolean,
    colors: ThemeColors,
    theme: ThemeConfig,
    primaryColor: Color,
    onClick: () -> Unit
) {
    val mutedColor = colors.textSecondary
    LexiSurfaceCard(
        theme = theme,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .bouncingClickable(onClick = onClick)
            .testTag("lang_item_${lang.code}"),
        highlighted = isSelected,
        highlightColor = primaryColor,
        containerColor = if (isSelected) primaryColor.copy(alpha = 0.14f) else colors.background,
        translucent = true,
        showMeniscus = isSelected,
        cornerRadius = 12.dp,
        contentPadding = 12.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(text = lang.flagEmoji, style = MaterialTheme.typography.headlineSmall)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${lang.namePt} (${lang.nameNative})",
                        fontFamily = LexiFonts.Ui,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) primaryColor else colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Falantes: ${lang.speakersEstimate} • Exemplo: ${lang.sampleLiterature}",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isSelected) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selecionado",
                    tint = primaryColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
