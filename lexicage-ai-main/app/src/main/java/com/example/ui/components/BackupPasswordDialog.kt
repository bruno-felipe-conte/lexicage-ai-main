package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.backup.BackupCrypto
import com.example.model.ThemeConfig
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.chatBody
import com.example.ui.theme.chipLabel

/**
 * S3 (relatório 2026-12-12): opções de privacidade do backup local.
 *
 * - [BackupExportOptionsDialog]: senha opcional (AES-256-GCM) + "incluir conversas".
 * - [BackupPasswordPromptDialog]: pede a senha de um backup cifrado na restauração.
 */
@Composable
fun BackupExportOptionsDialog(
    theme: ThemeConfig,
    onDismiss: () -> Unit,
    onConfirm: (password: CharArray?, includeConversations: Boolean) -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    var password by remember { mutableStateOf("") }
    var includeConversations by remember { mutableStateOf(true) }
    val passwordTooShort = password.isNotEmpty() && password.length < BackupCrypto.MIN_PASSWORD_LENGTH

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LexiGlassModalContainer(
            theme = theme,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 480.dp)
                .testTag("backup_export_options_dialog")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Opções do backup",
                    fontFamily = LexiFonts.Reading,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Text(
                    text = "O arquivo contém seu vocabulário, progresso e, se marcado, todas as conversas com o tutor " +
                        "e as correções do seu texto. Proteja-o com uma senha se for guardá-lo na nuvem.",
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.chipLabel,
                    color = colors.textSecondary
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Senha (opcional, mín. ${BackupCrypto.MIN_PASSWORD_LENGTH})") },
                    singleLine = true,
                    isError = passwordTooShort,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = backupFieldColors(theme),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_export_password_field")
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = tokens.touchTargetMin)
                ) {
                    Checkbox(
                        checked = includeConversations,
                        onCheckedChange = { includeConversations = it },
                        modifier = Modifier.testTag("backup_export_include_conversations")
                    )
                    Text(
                        text = "Incluir conversas e correções",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.chatBody,
                        color = colors.textPrimary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    LexiActionButton(
                        text = "Cancelar",
                        onClick = onDismiss,
                        theme = theme,
                        outlined = true,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("backup_export_cancel")
                    )
                    LexiActionButton(
                        text = if (password.isEmpty()) "Exportar sem senha" else "Exportar cifrado",
                        onClick = {
                            if (!passwordTooShort) {
                                onConfirm(password.takeIf { it.isNotEmpty() }?.toCharArray(), includeConversations)
                            }
                        },
                        theme = theme,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("backup_export_confirm")
                    )
                }
            }
        }
    }
}

@Composable
fun BackupPasswordPromptDialog(
    theme: ThemeConfig,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (password: CharArray) -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    var password by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LexiGlassModalContainer(
            theme = theme,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 480.dp)
                .testTag("backup_password_prompt_dialog")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Backup protegido por senha",
                    fontFamily = LexiFonts.Reading,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Text(
                    text = errorMessage ?: "Digite a senha usada ao exportar este backup.",
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.chipLabel,
                    color = if (errorMessage != null) colors.warning else colors.textSecondary
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Senha") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = backupFieldColors(theme),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_import_password_field")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    LexiActionButton(
                        text = "Cancelar",
                        onClick = onDismiss,
                        theme = theme,
                        outlined = true,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("backup_import_cancel")
                    )
                    LexiActionButton(
                        text = "Restaurar",
                        onClick = { if (password.isNotEmpty()) onConfirm(password.toCharArray()) },
                        theme = theme,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("backup_import_confirm")
                    )
                }
            }
        }
    }
}

@Composable
private fun backupFieldColors(theme: ThemeConfig) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = theme.colors.accent,
    unfocusedBorderColor = theme.colors.border,
    focusedTextColor = theme.colors.textPrimary,
    unfocusedTextColor = theme.colors.textPrimary,
    focusedLabelColor = theme.colors.accent,
    unfocusedLabelColor = theme.colors.textSecondary,
    cursorColor = theme.colors.accent
)
