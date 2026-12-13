package com.example.ui.screens.plugins

import com.example.ui.theme.onColorFor
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LexiCoreBridge
import com.example.data.LexiPluginEvent
import com.example.data.connectors.GoogleDocsApiClient
import com.example.data.connectors.GoogleDocsOAuthOutcome
import com.example.data.connectors.PlayServicesGoogleDocsAuthProvider
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.model.ThemeConfig
import com.example.ui.components.ActionEmphasis
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiBreathingStatusRow
import com.example.ui.components.LexiCopyMorphButton
import com.example.ui.components.LexiPillBadge
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import com.example.ui.ux.HapticStyle
import com.example.ui.ux.LexiHaptics
import com.example.ui.ux.LocalLexiHapticsEnabled
import com.example.data.analytics.lexiClarityMask
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.example.ui.theme.chipLabel

/**
 * Conector Google Docs API v1 (ADR-0021):
 * - Importa textos (incluindo múltiplas abas via `includeTabsContent=true`) direto para o Léxico/FTS4.
 * - Exporta o vocabulário do usuário via `documents.create` + `documents.batchUpdate` (`writeControl`).
 * - Usa escopo mínimo `https://www.googleapis.com/auth/drive.file` e armazena o token via `SecretCipher`.
 */
@Composable
fun GoogleDocsConnectorWorkspace(
    bridge: LexiCoreBridge,
    currentTheme: ThemeConfig
) {
    val context = LocalContext.current
    val view = LocalView.current
    val hapticsEnabled = LocalLexiHapticsEnabled.current
    val isDeviceOnline by bridge.isDeviceOnlineState.collectAsState()
    val scope = rememberCoroutineScope()
    val colors = currentTheme.colors
    val tokens = LocalLexiTokens.current
    val apiClient = remember { GoogleDocsApiClient() }
    val authProvider = remember(context) {
        PlayServicesGoogleDocsAuthProvider(context) { bridge.googleDocsAccessToken }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var tokenInput by remember(bridge.googleDocsAccessToken) { mutableStateOf(bridge.googleDocsAccessToken) }
    var showToken by remember { mutableStateOf(false) }
    var showManualToken by remember { mutableStateOf(false) }
    var isAuthorizing by remember { mutableStateOf(false) }
    var docUrlOrIdInput by remember { mutableStateOf("") }
    var exportTitleInput by remember { mutableStateOf("LexiCage AI — Vocabulário") }
    var isBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isErrorStatus by remember { mutableStateOf(false) }
    var lastExportUrl by remember { mutableStateOf<String?>(null) }

    val authLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        isAuthorizing = false
        if (activityResult.resultCode == Activity.RESULT_OK) {
            when (val parsed = authProvider.parseActivityResult(activityResult.data)) {
                is GoogleDocsOAuthOutcome.Authorized -> {
                    tokenInput = parsed.accessToken
                    bridge.onUpdateGoogleDocsToken(parsed.accessToken)
                    isErrorStatus = false
                    statusMessage = "Conta Google conectada com sucesso (escopo drive.file)."
                }
                is GoogleDocsOAuthOutcome.Failed -> {
                    isErrorStatus = true
                    statusMessage = parsed.message
                }
                is GoogleDocsOAuthOutcome.NeedsResolution -> {
                    isErrorStatus = true
                    statusMessage = "Consentimento adicional necessário."
                }
            }
        } else {
            isErrorStatus = true
            statusMessage = "Login com Google cancelado."
        }
    }

    val isConnected = tokenInput.isNotBlank()
    // PL7: o token digitado manualmente é cifrado/persistido 600 ms após a última tecla.
    androidx.compose.runtime.LaunchedEffect(tokenInput) {
        if (tokenInput != bridge.googleDocsAccessToken) {
            kotlinx.coroutines.delay(600L)
            bridge.onUpdateGoogleDocsToken(tokenInput)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("google_docs_connector_workspace")
    ) {
        // Card de autenticação OAuth 2.0 (AuthorizationClient 1-clique + fallback manual)
        LexiSurfaceCard(
            theme = currentTheme,
            cornerRadius = tokens.radiusMedium,
            contentPadding = 14.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Google Docs API v1",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = LexiFonts.Reading),
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    LexiPillBadge(
                        text = if (isConnected) "Conectado" else "Desconectado",
                        containerColor = if (isConnected) colors.successSoft else colors.surface,
                        contentColor = if (isConnected) colors.success else colors.textSecondary,
                        borderColor = if (isConnected) colors.success.copy(alpha = 0.35f) else colors.border,
                        mono = true
                    )
                }
                Text(
                    text = "Escopo mínimo: ${GoogleDocsApiClient.GOOGLE_DOCS_SCOPE_DRIVE_FILE}. Token cifrado no Android Keystore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LexiActionButton(
                        text = if (isAuthorizing) "Conectando..." else if (isConnected) "Reconectar Google" else "Conectar com Google",
                        icon = Icons.Default.AccountCircle,
                        isLoading = isAuthorizing,
                        enabled = !isAuthorizing && !isBusy,
                        emphasis = if (isConnected) ActionEmphasis.SECONDARY else ActionEmphasis.PRIMARY,
                        onClick = {
                            isAuthorizing = true
                            statusMessage = null
                            isErrorStatus = false
                            authProvider.requestAuthorization { outcome ->
                                when (outcome) {
                                    is GoogleDocsOAuthOutcome.Authorized -> {
                                        isAuthorizing = false
                                        tokenInput = outcome.accessToken
                                        bridge.onUpdateGoogleDocsToken(outcome.accessToken)
                                        isErrorStatus = false
                                        statusMessage = "Conta Google conectada com sucesso (escopo drive.file)."
                                    }
                                    is GoogleDocsOAuthOutcome.NeedsResolution -> {
                                        runCatching {
                                            val req = IntentSenderRequest.Builder(
                                                outcome.pendingIntent.intentSender
                                            ).build()
                                            authLauncher.launch(req)
                                        }.onFailure { err ->
                                            isAuthorizing = false
                                            isErrorStatus = true
                                            statusMessage = "Não foi possível abrir o consentimento Google: ${err.localizedMessage}"
                                        }
                                    }
                                    is GoogleDocsOAuthOutcome.Failed -> {
                                        isAuthorizing = false
                                        isErrorStatus = true
                                        statusMessage = outcome.message
                                    }
                                }
                            }
                        },
                        theme = currentTheme,
                        compact = isConnected,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("gdocs_oauth_connect_button")
                    )
                    if (isConnected) {
                        LexiActionButton(
                            text = "Sair",
                            icon = Icons.AutoMirrored.Filled.Logout,
                            emphasis = ActionEmphasis.GHOST,
                            compact = true,
                            onClick = {
                                tokenInput = ""
                                bridge.onUpdateGoogleDocsToken("")
                                isErrorStatus = false
                                statusMessage = "Conta Google desconectada."
                            },
                            theme = currentTheme,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("gdocs_oauth_disconnect_button")
                        )
                    }
                }
                LexiActionButton(
                    text = if (showManualToken) "Ocultar token manual" else "Inserir token OAuth manualmente (Avançado)",
                    emphasis = ActionEmphasis.GHOST,
                    compact = true,
                    contentColor = colors.textSecondary,
                    onClick = { showManualToken = !showManualToken },
                    theme = currentTheme,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("gdocs_manual_token_toggle")
                )
                AnimatedVisibility(visible = showManualToken) {
                    OutlinedTextField(
                        value = tokenInput,
                        // PL7: persistir (cifrar no Keystore) só depois de 600 ms sem digitação,
                        // não a cada tecla.
                        onValueChange = { tokenInput = it },
                        label = { Text("Access Token OAuth 2.0 (ya29...)", style = MaterialTheme.typography.bodySmall) },
                        singleLine = true,
                        visualTransformation = if (showToken) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { showToken = !showToken },
                                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Mostrar token",
                                    tint = colors.textSecondary
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .lexiClarityMask()
                            .testTag("gdocs_token_input")
                    )
                }
            }
        }

        // Abas Importar / Exportar (>= 48dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Triple(0, "Importar Doc", "gdocs_tab_import"),
                Triple(1, "Exportar Léxico", "gdocs_tab_export")
            ).forEach { (idx, label, tag) ->
                val selected = selectedTab == idx
                Surface(
                    shape = RoundedCornerShape(tokens.radiusSmall),
                    color = if (selected) colors.accent else colors.surface,
                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .bouncingClickable { selectedTab = idx }
                        .testTag(tag)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.chipLabel,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) onColorFor(colors.accent) else colors.textPrimary,
                            softWrap = false
                        )
                    }
                }
            }
        }

        if (selectedTab == 0) {
            LexiSurfaceCard(
                theme = currentTheme,
                cornerRadius = tokens.radiusMedium,
                contentPadding = 14.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = docUrlOrIdInput,
                        onValueChange = { docUrlOrIdInput = it },
                        label = { Text("URL ou documentId do Google Doc", fontFamily = LexiFonts.Ui) },
                        placeholder = { Text("https://docs.google.com/document/d/...", fontFamily = LexiFonts.Mono) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gdocs_doc_id_input")
                    )
                    LexiActionButton(
                        text = if (isBusy) "Importando..." else "Importar para o Léxico",
                        icon = Icons.Default.CloudDownload,
                        isLoading = isBusy,
                        enabled = !isBusy,
                        onClick = {
                            if (!isDeviceOnline) {
                                isErrorStatus = true
                                statusMessage = "Sem conexão com a internet para acessar o Google Docs."
                                LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                                return@LexiActionButton
                            }
                            isBusy = true
                            statusMessage = null
                            isErrorStatus = false
                            scope.launch {
                                try {
                                    val res = apiClient.fetchDocument(docUrlOrIdInput, tokenInput)
                                    res.onSuccess { doc ->
                                        if (doc.plainText.isBlank()) {
                                            isErrorStatus = true
                                            statusMessage = "O documento '${doc.title}' está vazio."
                                            LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                                        } else {
                                            bridge.onIngestRawText(doc.title, doc.plainText)
                                            statusMessage = "Importado '${doc.title}' (${doc.tabCount} aba(s), ${doc.plainText.length} caracteres) para o Léxico/FTS4."
                                            bridge.publishEvent(
                                                LexiPluginEvent.OnLemmaExtracted(
                                                    doc.title,
                                                    doc.plainText.split(Regex("\\s+")).size,
                                                    emptyList()
                                                )
                                            )
                                            LexiHaptics.perform(view, HapticStyle.SUCCESS, hapticsEnabled)
                                        }
                                    }.onFailure { err ->
                                        AppErrorReporter.report(
                                            domain = ErrorDomain.PLUGIN_WORKSPACE,
                                            code = "ERR-PLUGIN-GDOCS-IMPORT",
                                            operation = "GoogleDocsConnectorWorkspace.fetchDocument",
                                            throwable = err,
                                            userMessage = err.message ?: "Falha ao ler Google Doc."
                                        )
                                        isErrorStatus = true
                                        statusMessage = err.message ?: "Falha ao ler Google Doc."
                                        LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                                    }
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (e: Exception) {
                                    AppErrorReporter.report(
                                        domain = ErrorDomain.PLUGIN_WORKSPACE,
                                        code = "ERR-PLUGIN-GDOCS-IMPORT",
                                        operation = "GoogleDocsConnectorWorkspace.fetchDocument",
                                        throwable = e,
                                        userMessage = "Falha inesperada ao importar Google Doc."
                                    )
                                    isErrorStatus = true
                                    statusMessage = e.message ?: "Falha inesperada ao importar Google Doc."
                                    LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                                } finally {
                                    isBusy = false
                                }
                            }
                        },
                        theme = currentTheme,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("gdocs_import_button")
                    )
                }
            }
        } else {
            LexiSurfaceCard(
                theme = currentTheme,
                cornerRadius = tokens.radiusMedium,
                contentPadding = 14.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = exportTitleInput,
                        onValueChange = { exportTitleInput = it },
                        label = { Text("Título do novo Google Doc", fontFamily = LexiFonts.Ui) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gdocs_export_title_input")
                    )
                    Text(
                        text = "Serão exportados até ${bridge.lemmas.size.coerceAtMost(150)} lemas com tradução, estágio SRS e frases de exemplo.",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.textSecondary
                    )
                    LexiActionButton(
                        text = if (isBusy) "Criando Google Doc..." else "Criar Google Doc com Léxico",
                        icon = Icons.Default.CloudUpload,
                        isLoading = isBusy,
                        enabled = !isBusy && bridge.lemmas.isNotEmpty(),
                        emphasis = ActionEmphasis.PRIMARY,
                        onClick = {
                            if (!isDeviceOnline) {
                                isErrorStatus = true
                                statusMessage = "Sem conexão com a internet para exportar ao Google Docs."
                                LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                                return@LexiActionButton
                            }
                            isBusy = true
                            statusMessage = null
                            isErrorStatus = false
                            lastExportUrl = null
                            scope.launch {
                                try {
                                    val res = apiClient.createAndPopulateVocabularyDoc(
                                        title = exportTitleInput,
                                        lemmas = bridge.lemmas,
                                        accessToken = tokenInput
                                    )
                                    res.onSuccess { exported ->
                                        lastExportUrl = exported.webUrl
                                        statusMessage = "Google Doc '${exported.title}' criado com ${exported.lemmasExported} lemas!"
                                        bridge.publishEvent(
                                            LexiPluginEvent.OnVaultSyncRequested("GOOGLE_DOCS", exported.lemmasExported)
                                        )
                                        LexiHaptics.perform(view, HapticStyle.SUCCESS, hapticsEnabled)
                                    }.onFailure { err ->
                                        AppErrorReporter.report(
                                            domain = ErrorDomain.PLUGIN_WORKSPACE,
                                            code = "ERR-PLUGIN-GDOCS-EXPORT",
                                            operation = "GoogleDocsConnectorWorkspace.createDoc",
                                            throwable = err,
                                            userMessage = err.message ?: "Falha ao exportar para Google Docs."
                                        )
                                        isErrorStatus = true
                                        statusMessage = err.message ?: "Falha ao exportar para Google Docs."
                                        LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                                    }
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (e: Exception) {
                                    AppErrorReporter.report(
                                        domain = ErrorDomain.PLUGIN_WORKSPACE,
                                        code = "ERR-PLUGIN-GDOCS-EXPORT",
                                        operation = "GoogleDocsConnectorWorkspace.createDoc",
                                        throwable = e,
                                        userMessage = "Falha inesperada ao exportar para Google Docs."
                                    )
                                    isErrorStatus = true
                                    statusMessage = e.message ?: "Falha inesperada ao exportar para Google Docs."
                                    LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                                } finally {
                                    isBusy = false
                                }
                            }
                        },
                        theme = currentTheme,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("gdocs_export_button")
                    )
                }
            }
        }

        if (isBusy || isAuthorizing) {
            LexiBreathingStatusRow(
                label = if (isAuthorizing) "Autorizando conta Google..." else "Comunicando com Google Docs API v1...",
                theme = currentTheme
            )
        }

        statusMessage?.let { msg ->
            Surface(
                shape = RoundedCornerShape(tokens.radiusSmall),
                color = if (isErrorStatus) colors.warningSoft else colors.successSoft,
                border = BorderStroke(1.dp, if (isErrorStatus) colors.warning else colors.success),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gdocs_status_banner")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary
                    )
                    lastExportUrl?.let { url ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LexiActionButton(
                                text = "Copiar link do Google Doc",
                                icon = Icons.Default.ContentCopy,
                                emphasis = ActionEmphasis.SECONDARY,
                                compact = true,
                                onClick = {
                                    AppErrorReporter.runCatchingReported(
                                        domain = ErrorDomain.PLUGIN_WORKSPACE,
                                        code = "ERR-PLUGIN-CLIPBOARD",
                                        operation = "GoogleDocsConnectorWorkspace.copyLink"
                                    ) {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("Google Doc URL", url))
                                        LexiHaptics.perform(view, HapticStyle.LIGHT, hapticsEnabled)
                                    }
                                },
                                theme = currentTheme,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("gdocs_copy_link_button")
                            )
                            LexiCopyMorphButton(
                                textToCopy = url,
                                theme = currentTheme,
                                contentDescription = "Copiar URL rapidamente",
                                onCopied = { LexiHaptics.perform(view, HapticStyle.LIGHT, hapticsEnabled) },
                                modifier = Modifier.testTag("gdocs_copy_morph_btn")
                            )
                        }
                    }
                }
            }
        }
    }
}
