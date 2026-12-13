package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.lifecycleScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.ui.zIndex
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppLanguage
import com.example.data.I18n
import com.example.data.LexiCoreBridge
import com.example.model.ImportUiState
import com.example.speech.SpeechManager
import com.example.data.tasks.TaskState
import com.example.ui.AjustesScreen
import com.example.ui.AppDestination
import com.example.ui.BaseViewModel
import com.example.ui.ConversaScreen
import com.example.ui.LexiModelChip
import com.example.ui.LexiTopBar
import com.example.ui.LexicoScreen
import com.example.ui.ajustes.SettingsRoute
import com.example.ui.ajustes.isAdvancedFullscreen
import com.example.ui.ajustes.originCategory
import com.example.ui.ajustes.parent
import com.example.ui.conversa.applyChatOnboardingResult
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import com.example.ui.components.AddContentSheetDialog
import com.example.ui.components.DRAWER_PANEL_WIDTH_DP
import com.example.ui.components.ExternalLlmSyncDialog
import com.example.ui.components.ImportTextDialog
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiGlassBottomDock
import com.example.ui.components.LexiGlassModalContainer
import com.example.ui.components.LexiModelPresetSheet
import com.example.ui.components.LexiNavigationDrawerContent
import com.example.ui.components.LexiSegmentedControl
import com.example.ui.components.LexiTasksButton
import com.example.ui.components.LexiTasksSheet
import com.example.ui.components.PERMANENT_DRAWER_MIN_WIDTH_DP
import com.example.ui.components.lexiString
import com.example.ui.components.resolveModelChipLabel
import com.example.ui.screens.ActivePluginWorkspaceModal
import com.example.ui.screens.PluginStoreScreen
import com.example.ui.screens.WritingLabScreen
import com.example.ui.screens.WritingLabViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.MaterialTheme
import com.example.ui.theme.chipLabel

data class PendingFileImport(
    val fileName: String,
    val bytes: ByteArray,
    val detectedBcp47: String?
)

class MainActivity : ComponentActivity() {

    private val viewModel: BaseViewModel by viewModels()
    private val writingLabViewModel: WritingLabViewModel by viewModels()
    private lateinit var speechManager: SpeechManager
    private var hasAudioPermission by mutableStateOf(false)
    private var pendingFileImport by mutableStateOf<PendingFileImport?>(null)
    private var fsrsInitialFilterOverride by mutableStateOf<String?>(null)

    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasAudioPermission = isGranted
        if (!isGranted) {
            Toast.makeText(this, "Permissão de microfone necessária para o modo voz.", Toast.LENGTH_SHORT).show()
        }
    }

    private var onFilePicked: ((Uri) -> Unit)? = null
    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onFilePicked?.invoke(uri)
        } else {
            viewModel.disarmAttachNextImport()
        }
    }

    private var onJsonFilePicked: ((Uri) -> Unit)? = null
    private val jsonFilePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onJsonFilePicked?.invoke(uri)
        }
    }

    private var pickedExternalSyncJson by mutableStateOf<String?>(null)

    /**
     * A3: com "Seguir sistema" desligado, o `windowBackground` da janela passa a ter a polaridade do
     * tema persistido (`UiPreferencesRepository.loadTheme` é síncrono e barato), para que o fundo
     * entre a splash e o 1º frame do Compose já seja o correto.
     */
    private fun applyPersistedThemePolarity() {
        runCatching {
            if (com.example.ui.theme.ThemeModePreferences.observe(this).value.followSystem) return
            val persisted = com.example.data.UiPreferencesRepository.loadTheme(this)
            val systemDark = (resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
            if (persisted.isDark != systemDark) {
                setTheme(if (persisted.isDark) R.style.Theme_MyApplication_ForceDark else R.style.Theme_MyApplication_ForceLight)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // A2: splash do sistema com a marca animada; sai no 1º frame da Activity (sem atraso).
        installSplashScreen()
        // A3: polaridade do tema salvo aplicada antes do 1º frame (evita flash claro↔escuro
        // quando o tema fixo tem polaridade oposta ao sistema). Inits de processo: LexiCageApplication.
        applyPersistedThemePolarity()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        speechManager = SpeechManager(this)
        handleLaunchIntent(intent)

        hasAudioPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        onFilePicked = { uri ->
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val fileName = resolveDisplayName(uri)
                    val inputStream = contentResolver.openInputStream(uri)
                    if (inputStream != null) {
                        if (viewModel.targetLanguage.value == null) {
                            val bytes = inputStream.use { com.example.data.PdfTextExtractor.readBoundedBytes(it) }
                            if (bytes == null) {
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(this@MainActivity, "Arquivo excede o limite de 10 MB.", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                val isPdf = fileName.endsWith(".pdf", ignoreCase = true) ||
                                    com.example.data.PdfTextExtractor.isPdfHeader(bytes)
                                val sampleText = if (isPdf) {
                                    (com.example.data.PdfTextExtractor.extractTextFromBytes(bytes, this@MainActivity)
                                        as? com.example.data.PdfExtractionResult.Success)?.text.orEmpty()
                                } else {
                                    bytes.toString(Charsets.UTF_8)
                                }
                                val detected = if (sampleText.isNotBlank()) {
                                    val res = com.example.data.language.LanguageDetector.detect(sampleText.take(2500))
                                    if (!res.isLowConfidence) {
                                        com.example.core.language.LanguageCatalog.normalizeToBcp47(res.isoCode)
                                    } else null
                                } else null
                                withContext(Dispatchers.Main) {
                                    pendingFileImport = PendingFileImport(fileName, bytes, detected)
                                }
                            }
                        } else {
                            withContext(Dispatchers.Main) {
                                viewModel.ingestDocument(fileName, inputStream)
                            }
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    com.example.data.diagnostics.AppErrorReporter.report(
                        domain = com.example.data.diagnostics.ErrorDomain.STORAGE_SECURITY,
                        code = "ERR-FILE-OPEN",
                        operation = "MainActivity.onFilePicked",
                        throwable = e,
                        userMessage = "Erro ao abrir arquivo selecionado: ${e.message}"
                    )
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@MainActivity, "Erro ao abrir arquivo: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        onJsonFilePicked = { uri ->
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val maxBytes = com.example.data.sync.ExternalLlmSyncParser.MAX_PAYLOAD_BYTES
                    val rawBytes = contentResolver.openInputStream(uri)?.use { stream ->
                        val buffer = ByteArray(4096)
                        val out = java.io.ByteArrayOutputStream()
                        var total = 0
                        while (true) {
                            val read = stream.read(buffer)
                            if (read <= 0) break
                            total += read
                            if (total > maxBytes) {
                                throw IllegalArgumentException("Arquivo JSON excede 256 KB.")
                            }
                            out.write(buffer, 0, read)
                        }
                        out.toByteArray()
                    }
                    if (rawBytes != null) {
                        val decoded = rawBytes.toString(Charsets.UTF_8)
                        withContext(Dispatchers.Main) {
                            pickedExternalSyncJson = decoded
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    com.example.data.diagnostics.AppErrorReporter.report(
                        domain = com.example.data.diagnostics.ErrorDomain.STORAGE_SECURITY,
                        code = "ERR-JSON-FILE-OPEN",
                        operation = "MainActivity.onJsonFilePicked",
                        throwable = e,
                        userMessage = "Erro ao abrir arquivo JSON: ${e.message}"
                    )
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@MainActivity, "Erro ao abrir JSON: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        setContent {
            LexiCageApp(
                viewModel = viewModel,
                writingLabViewModel = writingLabViewModel,
                speechManager = speechManager,
                hasAudioPermission = hasAudioPermission,
                onRequestAudioPermission = {
                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                onPickFile = {
                    filePickerLauncher.launch(arrayOf("text/plain", "text/markdown", "application/pdf", "*/*"))
                },
                externalJsonFromPicker = pickedExternalSyncJson,
                onConsumeExternalJsonFromPicker = { pickedExternalSyncJson = null },
                onPickJsonFile = {
                    jsonFilePickerLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                fsrsInitialFilterOverride = fsrsInitialFilterOverride,
                onConsumeFsrsInitialFilter = { fsrsInitialFilterOverride = null },
                pendingFileImport = pendingFileImport,
                onDismissPendingFileImport = { pendingFileImport = null }
            )
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "documento.txt"
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(launchIntent: Intent?) {
        val pluginId = launchIntent?.getStringExtra(com.example.widget.LexiDueCardsWidgetProvider.EXTRA_OPEN_PLUGIN_ID)
            ?: return
        val filterExtra = launchIntent.getStringExtra(com.example.widget.LexiDueCardsWidgetProvider.EXTRA_FSRS_INITIAL_FILTER)
        if (filterExtra == com.example.widget.LexiDueCardsWidgetProvider.FILTER_DUE_REVIEW) {
            fsrsInitialFilterOverride = "Revisão Devida"
        }
        launchIntent.removeExtra(com.example.widget.LexiDueCardsWidgetProvider.EXTRA_OPEN_PLUGIN_ID)
        launchIntent.removeExtra(com.example.widget.LexiDueCardsWidgetProvider.EXTRA_FSRS_INITIAL_FILTER)
        viewModel.pluginManager.openPluginWorkspace(pluginId)
    }

    override fun onResume() {
        super.onResume()
        hasAudioPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun onDestroy() {
        super.onDestroy()
        speechManager.destroy()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::speechManager.isInitialized) {
            speechManager.onTrimMemory(level)
        }
        runCatching {
            com.example.data.llm.NativeLlmManager.getInstance(applicationContext).onTrimMemory(level)
        }
    }
}

@Composable
private fun AnimatedNavIcon(
    selectedVector: ImageVector,
    unselectedVector: ImageVector,
    isSelected: Boolean,
    contentDescription: String?
) {
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.15f else 1.0f,
        animationSpec = com.example.ui.theme.LexiMotion.springDefault(),
        label = "navIconScale"
    )
    Icon(
        imageVector = if (isSelected) selectedVector else unselectedVector,
        contentDescription = contentDescription,
        modifier = Modifier
            .size(20.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    )
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun LexiCageApp(
    viewModel: BaseViewModel,
    writingLabViewModel: WritingLabViewModel,
    speechManager: SpeechManager,
    hasAudioPermission: Boolean,
    onRequestAudioPermission: () -> Unit,
    onPickFile: () -> Unit,
    externalJsonFromPicker: String? = null,
    onConsumeExternalJsonFromPicker: () -> Unit = {},
    onPickJsonFile: (() -> Unit)? = null,
    fsrsInitialFilterOverride: String? = null,
    onConsumeFsrsInitialFilter: () -> Unit = {},
    pendingFileImport: PendingFileImport? = null,
    onDismissPendingFileImport: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lemmas by viewModel.lemmas.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val conversas by viewModel.conversas.collectAsStateWithLifecycle()
    val activeConversaId by viewModel.activeConversaId.collectAsStateWithLifecycle()
    val activeConversaDocumentos by viewModel.activeConversaDocumentos.collectAsStateWithLifecycle()
    val targetLanguage by viewModel.targetLanguage.collectAsStateWithLifecycle()
    val activeSessionTargetLanguage by viewModel.activeSessionTargetLanguage.collectAsStateWithLifecycle()
    val allDocuments by viewModel.allDocuments.collectAsStateWithLifecycle()
    val allReusableDocuments by viewModel.allReusableDocuments.collectAsStateWithLifecycle()
    val chatLanguageMismatchNotice by viewModel.chatLanguageMismatchNotice.collectAsStateWithLifecycle()
    val learnedWordsCount by viewModel.learnedWordsCount.collectAsStateWithLifecycle()
    val errosRecorrentes by viewModel.errosRecorrentes.collectAsStateWithLifecycle()
    val postTurnSrsCard by viewModel.postTurnSrsCard.collectAsStateWithLifecycle()
    val preloadedSuggestedWord by viewModel.preloadedSuggestedWord.collectAsStateWithLifecycle()
    val srsReviewFeedback by viewModel.srsReviewFeedback.collectAsStateWithLifecycle()
    // C6: a tela de conversa só mostra erro/"digitando" do turno da conversa ativa.
    val chatTurnError by viewModel.chatTurnErrorForActiveConversa.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val isGeneratingInActiveConversa by viewModel.isGeneratingInActiveConversa.collectAsStateWithLifecycle()
    val studyRhythm by viewModel.studyRhythm.collectAsStateWithLifecycle()
    val uxSensoryPrefs by viewModel.uxSensoryPrefs.collectAsStateWithLifecycle()
    val isDeviceOnline by viewModel.isDeviceOnline.collectAsStateWithLifecycle()
    val excludeDocumentFromNextTurn by viewModel.excludeDocumentFromNextTurn.collectAsStateWithLifecycle()
    val isDrawerCollapsed by viewModel.isDrawerCollapsed.collectAsStateWithLifecycle()
    val navStyle by viewModel.navStyle.collectAsStateWithLifecycle()
    val drawerPluginsLayout by viewModel.drawerPluginsLayout.collectAsStateWithLifecycle()
    val writingPracticeMode by viewModel.writingPracticeMode.collectAsStateWithLifecycle()
    val userLanguagesState by viewModel.userLanguagesState.collectAsStateWithLifecycle()
    val tetrisBoardSize by viewModel.tetrisBoardSize.collectAsStateWithLifecycle()
    val tetrisBackgroundStyle by viewModel.tetrisBackgroundStyle.collectAsStateWithLifecycle()
    val tetrisFadeEnabled by viewModel.tetrisFadeEnabled.collectAsStateWithLifecycle()
    val tetrisLiquidGravityEnabled by viewModel.tetrisLiquidGravityEnabled.collectAsStateWithLifecycle()
    val activeWordCardRequest by viewModel.activeWordCardRequest.collectAsStateWithLifecycle()
    val activeWordCardState by viewModel.activeWordCardState.collectAsStateWithLifecycle()
    val preloadedWritingWord by viewModel.preloadedWritingWord.collectAsStateWithLifecycle()
    val tetrisBoardState by viewModel.tetrisBoardState.collectAsStateWithLifecycle()
    val isTetrisEnabled by viewModel.isTetrisEnabled.collectAsStateWithLifecycle()
    val drawerSearchQuery by viewModel.drawerSearchQuery.collectAsStateWithLifecycle()
    val drawerSearchResultIds by viewModel.drawerSearchResultIds.collectAsStateWithLifecycle()
    val favoriteConversationIds by viewModel.favoriteConversationIdsFlow.collectAsStateWithLifecycle()
    val llmConfig by viewModel.llmConfig.collectAsStateWithLifecycle()
    val availableGeminiModels by viewModel.availableGeminiModels.collectAsStateWithLifecycle()
    val isFetchingModels by viewModel.isFetchingModels.collectAsStateWithLifecycle()
    val geminiConnectionState by viewModel.geminiConnectionState.collectAsStateWithLifecycle()
    val autoDetectState by viewModel.autoDetectState.collectAsStateWithLifecycle()
    val customAvailableModels by viewModel.customAvailableModels.collectAsStateWithLifecycle()
    val importUiState by viewModel.importUiState.collectAsStateWithLifecycle()
    val useLocalServer by viewModel.repository.useLocalServer.collectAsState()
    val savedLemmaWords = remember(lemmas) { lemmas.map { it.lemma.lowercase() }.toSet() }
    val consolidatedLemmasCount = remember(lemmas) { lemmas.count { it.retentionState == 2 } }
    val masteredLemmasCount = remember(lemmas) { lemmas.count { it.retentionState >= 3 } }

    val plugins by viewModel.pluginManager.plugins.collectAsStateWithLifecycle()
    val activePluginWorkspaceId by viewModel.pluginManager.activePluginWorkspaceId.collectAsStateWithLifecycle()
    val notionWebhookUrl by viewModel.pluginManager.notionWebhookUrl.collectAsStateWithLifecycle()
    val googleDocsAccessToken by viewModel.pluginRegistry.googleDocsAccessToken.collectAsStateWithLifecycle()
    val obsidianVaultPath by viewModel.pluginManager.obsidianVaultPath.collectAsStateWithLifecycle()
    val installedPlugins = remember(plugins) { plugins.filter { it.isInstalled } }

    val context = LocalContext.current
    val density = LocalDensity.current
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    val pluginStoreTopPadding = remember(topBarHeightPx, installedPlugins.isNotEmpty(), density) {
        if (topBarHeightPx > 0) {
            with(density) { topBarHeightPx.toDp() }
        } else {
            if (installedPlugins.isNotEmpty()) 120.dp else 88.dp
        }
    }

    val isListening by speechManager.isListening.collectAsState()
    val speechRate by speechManager.speechRate.collectAsState()
    val activeWordHighlight by speechManager.activeWordHighlight.collectAsStateWithLifecycle()
    val audioWordHighlightEnabled by viewModel.audioWordHighlightEnabled.collectAsStateWithLifecycle()
    val studyPreferences by viewModel.studyPreferencesState.collectAsStateWithLifecycle()
    val vmFsrsInitialFilterOverride by viewModel.fsrsInitialFilterOverride.collectAsStateWithLifecycle()
    val vmFsrsInitialCardIdOverride by viewModel.fsrsInitialCardIdOverride.collectAsStateWithLifecycle()
    val dailySessionState by viewModel.dailySessionState.collectAsStateWithLifecycle()
    val usedTargetLemmas by viewModel.usedTargetLemmas.collectAsStateWithLifecycle()
    val dailyTargetLemmas = remember(lemmas) {
        val now = System.currentTimeMillis()
        lemmas.filter { !it.isSuspended && !it.isIgnored && it.retentionState >= 1 && it.dueAt <= now }
            .sortedBy { it.dueAt }
            .take(3)
    }
    val effectiveCefrLevel = remember(lemmas) {
        com.example.data.llm.ContextPackBuilder.estimateCefrLevel(
            lemmas.count { it.retentionState >= 2 }
        )
    }
    var isHandsFree by remember { mutableStateOf(false) }
    var showAddContentModal by rememberSaveable { mutableStateOf(false) }
    // N6: quando o sheet "Adicionar conteúdo" vem do Léxico, só navega ao chat após uma ação escolhida.
    var navigateToConversaOnAddContentAction by rememberSaveable { mutableStateOf(false) }
    var showPasteTextDialog by rememberSaveable { mutableStateOf(false) }
    var showExternalLlmSyncDialog by rememberSaveable { mutableStateOf(false) }
    val pendingSettingsCategory by viewModel.pendingSettingsCategory.collectAsStateWithLifecycle()
    // P14: rota explícita de Ajustes (Home / Category / Advanced) com pilha implícita (parent()).
    var settingsRoute by rememberSaveable(stateSaver = SettingsRoute.StateSaver) {
        mutableStateOf<SettingsRoute>(SettingsRoute.Home)
    }
    val isAdvancedSettingsFullscreen = settingsRoute.isAdvancedFullscreen
    // A categoria pendente fica ativa enquanto Ajustes está aberto (AjustesScreen usa
    // rememberSaveable(initialCategory)); é consumida ao sair da aba de Ajustes.
    // N2: a categoria pendente (atalhos "abrir Ajustes › X") vira rota real e é consumida na hora;
    // a rota é a única fonte de verdade (AjustesScreen recebe onCategoryChange).
    LaunchedEffect(pendingSettingsCategory) {
        val pending = pendingSettingsCategory ?: return@LaunchedEffect
        settingsRoute = SettingsRoute.Category(pending)
        viewModel.consumePendingSettingsCategory()
    }
    LaunchedEffect(uiState.activeTab) {
        if (uiState.activeTab != AppDestination.TAB_AJUSTES && pendingSettingsCategory != null) {
            viewModel.consumePendingSettingsCategory()
        }
        // A categoria de retorno (Voltar do Avançado) só vale enquanto Ajustes está aberto.
        if (uiState.activeTab != AppDestination.TAB_AJUSTES && settingsRoute is SettingsRoute.Category) {
            settingsRoute = SettingsRoute.Home
        }
    }
    // P13: destino de primeiro nível (Conversa / Biblioteca / Você) derivado da aba legada, e a
    // última sub-aba visitada de cada destino (evita trocar o conteúdo durante a transição).
    val activeDestination = AppDestination.fromTabIndex(uiState.activeTab)
    var lastBibliotecaTab by rememberSaveable { mutableIntStateOf(AppDestination.TAB_LEXICO) }
    var lastVoceTab by rememberSaveable { mutableIntStateOf(AppDestination.TAB_AJUSTES) }
    LaunchedEffect(uiState.activeTab) {
        when (AppDestination.fromTabIndex(uiState.activeTab)) {
            AppDestination.BIBLIOTECA -> lastBibliotecaTab = uiState.activeTab
            AppDestination.VOCE -> lastVoceTab = uiState.activeTab
            AppDestination.CONVERSA -> Unit
        }
    }
    val bibliotecaTab = if (activeDestination == AppDestination.BIBLIOTECA) uiState.activeTab else lastBibliotecaTab
    val voceTab = if (activeDestination == AppDestination.VOCE) uiState.activeTab else lastVoceTab
    // `tab_button_plugins` é canônico: no modo DRAWER ele fica no "Todos" da faixa de plugins do
    // drawer; no modo DOCK passa para a sub-aba Ferramentas de Você (evita tag duplicada).
    val voceToolsSubTabTag = if (navStyle == com.example.data.NavStyle.DRAWER) {
        "voce_subtab_plugins"
    } else {
        "tab_button_plugins"
    }
    // P15: central de tarefas (badge + sheet "Tarefas") e P13: sheet de presets do chip "Modelo ▾".
    val backgroundTasks by viewModel.backgroundTasks.collectAsStateWithLifecycle()
    val runningTaskCount = remember(backgroundTasks) {
        backgroundTasks.count { it.state == TaskState.RUNNING }
    }
    var showTasksSheet by rememberSaveable { mutableStateOf(false) }
    var showModelSheet by rememberSaveable { mutableStateOf(false) }
    val advancedSettingsSection = (settingsRoute as? SettingsRoute.Advanced)?.section
        ?: com.example.ui.AdvancedSettingsSection.AI_PROVIDERS
    val openAdvancedSettings: (com.example.ui.AdvancedSettingsSection) -> Unit = { section ->
        viewModel.pluginManager.closePluginWorkspace()
        viewModel.setActiveTab(AppDestination.TAB_AJUSTES)
        // N2: o Voltar do Avançado retorna à categoria REAL de origem (se Ajustes já estava numa).
        val origin = (settingsRoute as? SettingsRoute.Category)?.category ?: section.originCategory()
        settingsRoute = SettingsRoute.Advanced(section, origin)
    }
    val closeAdvancedSettings: () -> Unit = {
        settingsRoute = settingsRoute.parent() ?: SettingsRoute.Home
    }
    val selectAdvancedSection: (com.example.ui.AdvancedSettingsSection) -> Unit = { section ->
        settingsRoute = SettingsRoute.Advanced(section, (settingsRoute as? SettingsRoute.Advanced)?.returnTo)
    }

    val dailySlots = remember(lemmas, studyRhythm.dailyWordGoal) { viewModel.getDailyTargetSlots(lemmas) }
    val activeConversa = remember(conversas, activeConversaId) {
        conversas.firstOrNull { it.id == activeConversaId }
    }
    val activeDocument = remember(activeConversa, activeConversaDocumentos, allDocuments) {
        val primaryId = activeConversa?.primaryDocumentId
        activeConversaDocumentos.firstOrNull { it.id == primaryId }
            ?: activeConversaDocumentos.firstOrNull()
            ?: primaryId?.let { id -> allDocuments.firstOrNull { it.id == id } }
    }
    val isAiConfigured = remember(llmConfig) {
        com.example.ui.components.isAiProviderConfigured(llmConfig)
    }
    val aiProviderLabel = remember(llmConfig) {
        com.example.ui.components.resolveAiProviderLabel(llmConfig)
    }
    val modelChipLabel = remember(llmConfig) { resolveModelChipLabel(llmConfig) }
    val colors = uiState.theme.colors
    val uiFont = com.example.ui.theme.LexiFonts.Ui

    LaunchedEffect(importUiState) {
        if (importUiState is ImportUiState.Success) {
            delay(4000)
            viewModel.clearImportUiState()
        }
    }

    if (showAddContentModal) {
        var addContentActionChosen by remember(showAddContentModal) { mutableStateOf(false) }
        val onAddContentActionChosen: () -> Unit = {
            addContentActionChosen = true
            if (navigateToConversaOnAddContentAction) {
                navigateToConversaOnAddContentAction = false
                viewModel.navigateTo(AppDestination.CONVERSA)
            }
        }
        val attachedDocIds = remember(activeConversaDocumentos) {
            activeConversaDocumentos.map { it.id }.toSet()
        }
        val reusableDocuments = remember(allReusableDocuments, attachedDocIds) {
            allReusableDocuments
                .filter { doc ->
                    doc.id !in attachedDocIds &&
                        doc.tipoOrigem != "CHAT_CORRECTION" &&
                        (doc.totalPalavras > 0 || doc.totalChunks > 0 || !doc.textoOriginal.isNullOrBlank())
                }
                .sortedByDescending { it.criadoEm }
        }
        AddContentSheetDialog(
            theme = uiState.theme,
            currentLanguage = uiState.language,
            onDismiss = {
                showAddContentModal = false
                if (!addContentActionChosen) {
                    viewModel.disarmAttachNextImport()
                    navigateToConversaOnAddContentAction = false
                }
            },
            onUploadDocumentClick = {
                onAddContentActionChosen()
                onPickFile()
            },
            onPasteTextClick = {
                onAddContentActionChosen()
                showPasteTextDialog = true
            },
            onExternalLlmSyncClick = null,
            reusableDocuments = reusableDocuments,
            onSelectExistingDocument = { doc ->
                onAddContentActionChosen()
                viewModel.attachExistingDocumentToActiveConversa(doc.id)
            }
        )
    }

    if (showExternalLlmSyncDialog) {
        val activeLangLabel = remember(activeSessionTargetLanguage, userLanguagesState) {
            val code = activeSessionTargetLanguage
            if (code.isNullOrBlank()) {
                "Idioma de estudo não definido"
            } else {
                val custom = userLanguagesState.customProfiles
                    .firstOrNull { it.isoCode.equals(code, ignoreCase = true) }
                val preset = com.example.data.language.LanguagePresetRegistry.forCode(code)
                val name = custom?.displayName ?: preset.displayNamePt
                "$name (${code.uppercase()})"
            }
        }
        ExternalLlmSyncDialog(
            theme = uiState.theme,
            activeLanguageLabel = activeLangLabel,
            onBuildPrompt = { options -> viewModel.buildExternalLlmPrompt(options) },
            onAnalyzeJson = { rawJson, cb -> viewModel.previewExternalLlmJson(rawJson, cb) },
            onCommitSync = { preview, words, errors, saveConv, allowDup, cb ->
                viewModel.commitExternalLlmSync(preview, words, errors, saveConv, allowDup, cb)
            },
            onDismiss = {
                showExternalLlmSyncDialog = false
                viewModel.disarmAttachNextImport()
            },
            externalJsonFromPicker = externalJsonFromPicker,
            onConsumeExternalJsonFromPicker = onConsumeExternalJsonFromPicker,
            onPickJsonFile = onPickJsonFile
        )
    }

    if (showPasteTextDialog) {
        var pasteImportSubmitted by remember(showPasteTextDialog) { mutableStateOf(false) }
        ImportTextDialog(
            theme = uiState.theme,
            onDismiss = {
                showPasteTextDialog = false
                if (!pasteImportSubmitted) {
                    viewModel.disarmAttachNextImport()
                }
            },
            onExtractText = { title, text ->
                pasteImportSubmitted = true
                viewModel.ingestRawText(text, title)
            },
            targetLanguage = targetLanguage,
            onExtractTextWithLanguage = { title, text, lang ->
                pasteImportSubmitted = true
                if (targetLanguage == null) {
                    viewModel.setTargetLanguage(lang)
                }
                val effectiveLang = if (targetLanguage != null && viewModel.isAttachNextImportArmed()) {
                    null
                } else {
                    lang
                }
                viewModel.ingestRawText(text, title, language = effectiveLang)
            }
        )
    }

    val studyPrefs = studyPreferences
    val imitazioneService = remember(context) {
        runCatching { com.example.speech.ImitazioneSpeechService(context.applicationContext) }.getOrNull()
    }
    DisposableEffect(Unit) {
        onDispose {
            speechManager.stopSpeaking()
            imitazioneService?.destroy()
        }
    }

    val coreBridge = remember(
        lemmas,
        dailySlots,
        uiState.language,
        notionWebhookUrl,
        obsidianVaultPath,
        activeSessionTargetLanguage,
        googleDocsAccessToken
    ) {
        LexiCoreBridge(
            lemmas = lemmas,
            dailySlots = dailySlots,
            currentLanguage = uiState.language,
            notionWebhookUrl = notionWebhookUrl,
            obsidianVaultUri = obsidianVaultPath,
            spacedRepetitionEngine = viewModel.spacedRepetitionEngine,
            imitazioneService = imitazioneService,
            onSpeakText = { speechManager.speak(it) },
            onAdvanceRetention = { lemmaId -> viewModel.advanceRetention3Plus2(lemmaId) },
            onFailRetention = { lemmaId -> viewModel.failRetention3Plus2(lemmaId) },
            onExtractLemmas = { title, words -> viewModel.extractArticleLemmas(title, words) },
            onUpdateNotionWebhook = { url -> viewModel.pluginRegistry.updateNotionWebhookUrl(url) },
            onUpdateObsidianVaultUri = { uri -> viewModel.pluginRegistry.updateObsidianVaultPath(uri) },
            onToggleFavorite = { lemmaId -> viewModel.toggleFavorite(lemmaId) },
            onSetDifficult = { lemmaId, isDiff -> viewModel.setDifficult(lemmaId, isDiff, "flashcards") },
            isPluginInstalled = { pluginId -> viewModel.pluginRegistry.isPluginInstalled(pluginId) },
            favoritesSetState = viewModel.favoritesSet,
            difficultSetState = viewModel.difficultSet,
            onPracticeWordInChat = { word ->
                viewModel.pluginManager.closePluginWorkspace()
                viewModel.practiceWordInChat(word)
            },
            onReviewLemmaWithFsrs = { lemmaId, rating ->
                viewModel.reviewLemmaWithFsrs(lemmaId, rating)
            },
            onIngestRawText = { title, rawText ->
                viewModel.ingestRawText(rawText, title)
            },
            activeTargetLanguage = activeSessionTargetLanguage,
            onGoToSettings = {
                viewModel.pluginManager.closePluginWorkspace()
                settingsRoute = SettingsRoute.Home
                viewModel.setActiveTab(AppDestination.TAB_AJUSTES)
            },
            googleDocsAccessToken = googleDocsAccessToken,
            onUpdateGoogleDocsToken = { token -> viewModel.pluginRegistry.updateGoogleDocsAccessToken(token) },
            isDeviceOnlineState = viewModel.isDeviceOnline,
            sharedLlmManager = viewModel.llmManager,
            onPrefetchAudio = { speechManager.prefetchAudio(it) },
            onReviewLemmaOptimistic = { lemmaId, rating, onSettled, onError ->
                viewModel.reviewLemmaWithFsrsOptimistic(
                    lemmaId = lemmaId,
                    rating = rating,
                    onSettled = onSettled,
                    onError = onError
                )
            },
            onReviewLemmaOptimisticInMode = { lemmaId, rating, studyMode, onSettled, onError ->
                viewModel.reviewLemmaWithFsrsOptimistic(
                    lemmaId = lemmaId,
                    rating = rating,
                    onSettled = onSettled,
                    onError = onError,
                    studyMode = studyMode
                )
            },
            reviewLogsState = viewModel.reviewLogsState,
            studyPreferencesState = viewModel.studyPreferencesState,
            lastReviewReceiptState = viewModel.lastReviewReceipt,
            onUndoFsrsReview = { receipt -> viewModel.undoLastFsrsReview(receipt) },
            onSuspendCard = { id, suspended -> viewModel.suspendCard(id, suspended) },
            onBuryCardToday = { id -> viewModel.buryCardToday(id) },
            onIgnoreCard = { id, ignored -> viewModel.ignoreCard(id, ignored) },
            onEditCardContent = { id, trans, ex -> viewModel.editCardContent(id, trans, ex) },
            onSaveMnemonic = { id, mnem -> viewModel.saveCardMnemonic(id, mnem) },
            onGenerateLeechMnemonic = { lemma, trans, lang -> viewModel.generateLeechMnemonic(lemma, trans, lang) },
            onGenerateLeechExample = { lemma, trans, lang -> viewModel.generateNewExampleForCard(lemma, trans, lang) },
            onPracticeCardInChatWithReturn = { cardId, word ->
                viewModel.pluginManager.closePluginWorkspace()
                viewModel.practiceCardInChatWithReturn(cardId, word)
            }
        )
    }

    LaunchedEffect(coreBridge, installedPlugins.size) {
        viewModel.pluginRegistry.initializeInstalledPlugins(coreBridge)
    }

    LaunchedEffect(activeSessionTargetLanguage) {
        val bcp47 = com.example.core.language.LanguageCatalog
            .normalizeToBcp47(activeSessionTargetLanguage)
            .orEmpty()
        speechManager.setActiveLocale(bcp47)
    }

    // A10: observa ANIMATOR_DURATION_SCALE em vez de ler uma única vez.
    val systemReducedMotion by com.example.ui.ux.rememberSystemReducedMotion(context)
    val effectiveReducedMotion = com.example.ui.ux.resolveReducedMotion(
        systemReduced = systemReducedMotion,
        userOverride = uxSensoryPrefs.reducedMotionOverride
    )

    // P14: densidade da UI (Ajustes > Aparência > Densidade) aplicada na raiz do tema.
    val uiDensity by remember(context) {
        com.example.ui.ajustes.UiDensityPreferences.observe(context)
    }.collectAsState()

    com.example.ui.theme.MyApplicationTheme(
        themeConfig = uiState.theme,
        reducedMotion = effectiveReducedMotion,
        hapticsEnabled = uxSensoryPrefs.hapticsEnabled,
        density = uiDensity
    ) {
        val hideAppChrome = activePluginWorkspaceId != null || isAdvancedSettingsFullscreen
        val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
        val drawerScope = rememberCoroutineScope()

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .semantics { testTagsAsResourceId = true }
        ) {
            val isPermanentDrawerMode = maxWidth >= PERMANENT_DRAWER_MIN_WIDTH_DP
            val showPermanentDrawer = isPermanentDrawerMode && !hideAppChrome && !isDrawerCollapsed
            val topBarOpenDrawer: (() -> Unit)? = when {
                hideAppChrome -> null
                isPermanentDrawerMode && !isDrawerCollapsed -> null
                isPermanentDrawerMode && isDrawerCollapsed -> {
                    { viewModel.setDrawerCollapsed(false) }
                }
                else -> {
                    { drawerScope.launch { drawerState.open() } }
                }
            }

            // Back (P13): fecha drawer → workspace de plugin → Avançado em tela cheia; em qualquer
            // destino que não seja a Conversa (inclusive sub-abas Escrita/Ferramentas) volta à
            // Conversa (home). Na Conversa o sistema trata o Back (sai do app). Sub-telas com
            // BackHandler próprio (categorias de Ajustes, workspace) têm precedência.
            BackHandler(
                enabled = (!isPermanentDrawerMode && drawerState.isOpen) ||
                    activePluginWorkspaceId != null ||
                    isAdvancedSettingsFullscreen ||
                    activeDestination != AppDestination.CONVERSA
            ) {
                when {
                    !isPermanentDrawerMode && drawerState.isOpen -> drawerScope.launch { drawerState.close() }
                    activePluginWorkspaceId != null -> viewModel.pluginManager.closePluginWorkspace()
                    isAdvancedSettingsFullscreen -> closeAdvancedSettings()
                    else -> viewModel.navigateTo(AppDestination.CONVERSA)
                }
            }

            val drawerBody: @Composable () -> Unit = {
                LexiNavigationDrawerContent(
                    theme = uiState.theme,
                    currentLanguage = uiState.language,
                    activeTab = uiState.activeTab,
                    conversas = conversas,
                    activeConversaId = activeConversaId,
                    searchQuery = drawerSearchQuery,
                    searchResultIds = drawerSearchResultIds,
                    isPermanentMode = isPermanentDrawerMode,
                    useCanonicalTabTags = (navStyle == com.example.data.NavStyle.DRAWER),
                    showDestinationShortcuts = (navStyle == com.example.data.NavStyle.DRAWER),
                    onSelectDestination = { destination ->
                        settingsRoute = SettingsRoute.Home
                        viewModel.pluginManager.closePluginWorkspace()
                        viewModel.navigateTo(destination)
                        if (!isPermanentDrawerMode) {
                            drawerScope.launch { drawerState.close() }
                        }
                    },
                    onSearchQueryChange = { viewModel.updateDrawerSearchQuery(it) },
                    onClearSearch = { viewModel.clearDrawerSearch() },
                    onCollapseDrawer = { viewModel.setDrawerCollapsed(true) },
                    onNewFreeConversa = {
                        settingsRoute = SettingsRoute.Home
                        viewModel.pluginManager.closePluginWorkspace()
                        viewModel.startNewFreeConversa()
                        if (!isPermanentDrawerMode) {
                            drawerScope.launch { drawerState.close() }
                        }
                    },
                    onSelectTab = { tabIndex ->
                        settingsRoute = SettingsRoute.Home
                        viewModel.pluginManager.closePluginWorkspace()
                        viewModel.setActiveTab(tabIndex)
                        if (!isPermanentDrawerMode) {
                            drawerScope.launch { drawerState.close() }
                        }
                    },
                    onSelectConversa = { convId ->
                        settingsRoute = SettingsRoute.Home
                        viewModel.pluginManager.closePluginWorkspace()
                        viewModel.selectConversa(convId)
                        viewModel.navigateTo(AppDestination.CONVERSA)
                        if (!isPermanentDrawerMode) {
                            drawerScope.launch { drawerState.close() }
                        }
                    },
                    onRenameConversa = { id, newTitle ->
                        viewModel.renameConversa(id, newTitle)
                    },
                    onTogglePinConversa = { id, pinned ->
                        viewModel.setConversaPinned(id, pinned)
                    },
                    onDeleteConversa = { id ->
                        viewModel.excluirConversa(id)
                    },
                    installedPlugins = installedPlugins,
                    activePluginId = activePluginWorkspaceId,
                    pluginsLayout = drawerPluginsLayout,
                    activeTargetLanguage = activeSessionTargetLanguage ?: targetLanguage,
                    favoriteConversationIds = favoriteConversationIds,
                    onOpenPlugin = { pluginId ->
                        settingsRoute = SettingsRoute.Home
                        viewModel.pluginManager.openPluginWorkspace(pluginId)
                        if (!isPermanentDrawerMode) {
                            drawerScope.launch { drawerState.close() }
                        }
                    },
                    onOpenPluginStore = {
                        settingsRoute = SettingsRoute.Home
                        viewModel.pluginManager.closePluginWorkspace()
                        viewModel.setActiveTab(AppDestination.TAB_PLUGINS)
                        if (!isPermanentDrawerMode) {
                            drawerScope.launch { drawerState.close() }
                        }
                    }
                )
            }

            val mainShellContent: @Composable () -> Unit = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.background),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) {
                    if (!hideAppChrome) {
                        val topBarMode = if (uiState.activeTab == AppDestination.TAB_LEXICO) {
                            com.example.ui.TopBarMode.FULL
                        } else {
                            com.example.ui.TopBarMode.COMPACT
                        }
                        val topBarContextTitle = when (uiState.activeTab) {
                            AppDestination.TAB_CONVERSA -> I18n.t("tab_conversa", uiState.language)
                            AppDestination.TAB_ESCRITA -> lexiString("tab_biblioteca", "Biblioteca", uiState.language)
                            AppDestination.TAB_AJUSTES, AppDestination.TAB_PLUGINS ->
                                lexiString("tab_voce", "Você", uiState.language)
                            else -> null
                        }
                        val isConversaTab = uiState.activeTab == AppDestination.TAB_CONVERSA
                        val tasksButton: @Composable () -> Unit = {
                            LexiTasksButton(
                                runningCount = runningTaskCount,
                                theme = uiState.theme,
                                currentLanguage = uiState.language,
                                onClick = { showTasksSheet = true }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.surface)
                                .statusBarsPadding()
                                .testTag("lexi_top_bar_container")
                        ) {
                            LexiTopBar(
                                activeDocName = uiState.activeDocumentName,
                                solidCoverage = uiState.solidCoverage,
                                todayCoverage = uiState.todayCoverage,
                                theme = uiState.theme,
                                currentLanguage = uiState.language,
                                installedPlugins = installedPlugins,
                                activePluginId = activePluginWorkspaceId,
                                onOpenPlugin = { pluginId ->
                                    settingsRoute = SettingsRoute.Home
                                    viewModel.pluginManager.openPluginWorkspace(pluginId)
                                },
                                mode = topBarMode,
                                contextTitle = topBarContextTitle,
                                onOpenDrawer = topBarOpenDrawer,
                                onNavigateBack = if (activeDestination == AppDestination.VOCE) {
                                    {
                                        settingsRoute = SettingsRoute.Home
                                        viewModel.pluginManager.closePluginWorkspace()
                                        viewModel.navigateTo(AppDestination.CONVERSA)
                                    }
                                } else {
                                    null
                                },
                                compactTitleContent = if (isConversaTab) {
                                    {
                                        LexiModelChip(
                                            label = modelChipLabel,
                                            theme = uiState.theme,
                                            currentLanguage = uiState.language,
                                            onClick = { showModelSheet = true },
                                            configured = isAiConfigured,
                                            // tok/s apenas com diagnóstico de debug ligado.
                                            tokensPerSecondFlow = if (BuildConfig.DEBUG) viewModel.tokensPerSecond else null
                                        )
                                    }
                                } else {
                                    null
                                },
                                fullTrailingContent = { tasksButton() },
                                compactTrailingContent = if (!isConversaTab) {
                                    { tasksButton() }
                                } else {
                                    {
                                        tasksButton()
                                        Box(
                                            modifier = Modifier
                                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                                .clip(MaterialTheme.shapes.small)
                                                .bouncingClickable {
                                                    settingsRoute = SettingsRoute.Home
                                                    viewModel.pluginManager.closePluginWorkspace()
                                                    viewModel.startNewFreeConversa()
                                                }
                                                .testTag("top_bar_new_chat_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.AddComment,
                                                contentDescription = I18n.t("drawer_new_chat", uiState.language),
                                                tint = colors.textSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }

                AnimatedVisibility(
                    visible = !hideAppChrome && importUiState !is ImportUiState.Idle,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    val state = importUiState
                    val isError = state is ImportUiState.Error
                    val isSuccess = state is ImportUiState.Success
                    Surface(
                        color = when {
                            isError -> colors.warningSoft
                            isSuccess -> colors.successSoft
                            else -> colors.accentSoft
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                isError -> colors.warning
                                isSuccess -> colors.success
                                else -> colors.accent
                            }
                        ),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("import_ui_state_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when (state) {
                                is ImportUiState.Processing -> {
                                    CircularProgressIndicator(
                                        color = colors.accent,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Processando \"${state.fileName}\"...",
                                        fontFamily = uiFont,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                is ImportUiState.Success -> {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = colors.success,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "\"${state.fileName}\" pronto (${state.detectedLanguage.uppercase()}).",
                                        fontFamily = uiFont,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                is ImportUiState.Error -> {
                                    Icon(
                                        imageVector = Icons.Filled.ErrorOutline,
                                        contentDescription = null,
                                        tint = colors.warning,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = state.message,
                                        fontFamily = uiFont,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                ImportUiState.Idle -> {}
                            }
                            if (state !is ImportUiState.Processing) {
                                IconButton(
                                    onClick = { viewModel.clearImportUiState() },
                                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = I18n.t("close", uiState.language),
                                        tint = colors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (activePluginWorkspaceId != null) {
                        val closePluginWorkspace: () -> Unit = {
                            onConsumeFsrsInitialFilter()
                            viewModel.consumeFsrsOverrides()
                            viewModel.pluginManager.closePluginWorkspace()
                        }
                        // P15: o workspace esconde o chrome do app; a barra "← Voltar ao chat"
                        // garante uma saída explícita para a Conversa. statusBarsPadding no Column
                        // consome o inset para o modal (que usa safeDrawingPadding) não duplicá-lo.
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                        ) {
                            // N3: o workspace é um overlay; fechar devolve à aba de origem (que ficou em
                            // activeTab). Só força a Conversa quando a origem já era a Conversa.
                            val backToChatOrigin = activeDestination == AppDestination.CONVERSA
                            PluginWorkspaceBackToChatBar(
                                theme = uiState.theme,
                                currentLanguage = uiState.language,
                                backToChat = backToChatOrigin,
                                onBackToChat = {
                                    closePluginWorkspace()
                                    if (backToChatOrigin) viewModel.navigateTo(AppDestination.CONVERSA)
                                }
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                ActivePluginWorkspaceModal(
                                    pluginId = activePluginWorkspaceId!!,
                                    bridge = coreBridge,
                                    currentTheme = uiState.theme,
                                    pluginRegistry = viewModel.pluginRegistry,
                                    fsrsInitialFilter = fsrsInitialFilterOverride ?: vmFsrsInitialFilterOverride,
                                    fsrsInitialCardId = vmFsrsInitialCardIdOverride,
                                    onClose = closePluginWorkspace
                                )
                            }
                        }
                    } else if (isAdvancedSettingsFullscreen) {
                        AjustesScreen(
                            currentTheme = uiState.theme,
                            useLocalServer = useLocalServer,
                            llmConfig = llmConfig,
                            availableGeminiModels = availableGeminiModels,
                            isFetchingModels = isFetchingModels,
                            consolidatedCount = consolidatedLemmasCount,
                            masteredCount = masteredLemmasCount,
                            currentLanguage = uiState.language,
                            onApplyTheme = { viewModel.applyTheme(it) },
                            onToggleUseLocalServer = { viewModel.repository.setUseLocalServer(it) },
                            onUpdateLlmProvider = { viewModel.updateLlmProvider(it) },
                            onUpdateGeminiKey = { viewModel.updateGeminiApiKey(it) },
                            onSelectGeminiModel = { viewModel.selectGeminiModel(it) },
                            onRefreshGeminiModels = { viewModel.refreshGeminiModels() },
                            onUpdateCustomLlm = { baseUrl, apiKey, primaryModel, fallbacks ->
                                viewModel.updateCustomLlmSettings(baseUrl, apiKey, primaryModel, fallbacks)
                            },
                            onUpdateOllama = { url, model ->
                                viewModel.updateOllamaSettings(url, model)
                            },
                            onToggleOllamaEnabled = { enabled ->
                                viewModel.updateOllamaEnabled(enabled)
                            },
                            onToggleAllowCloudFallbackInNative = { allow ->
                                viewModel.updateAllowCloudFallbackInNative(allow)
                            },
                            onToggleNativeLanguageRegen = { enabled ->
                                viewModel.setNativeLanguageRegenEnabled(enabled)
                            },
                            studyRhythm = studyRhythm,
                            onUpdateDailyWordGoal = { goal -> viewModel.updateDailyWordGoal(goal) },
                            onToggleDailyReminder = { enabled -> viewModel.updateDailyReminderEnabled(enabled) },
                            geminiConnectionState = geminiConnectionState,
                            onConnectAndTestGeminiKey = { key -> viewModel.connectAndTestGeminiKey(key) },
                            onToggleTwoPhaseStreaming = { enabled -> viewModel.updateTwoPhaseStreamingEnabled(enabled) },
                            onSelectAppLanguage = { lang -> viewModel.setLanguage(lang) },
                            onExportJson = { viewModel.exportAsJson() },
                            onExportAnki = { viewModel.exportAsAnki() },
                            onResetDatabase = { viewModel.resetDatabase() },
                            onWipeAllData = { viewModel.wipeAllUserData() },
                            isAdvancedFullscreen = true,
                            advancedSection = advancedSettingsSection,
                            onOpenAdvancedSettings = openAdvancedSettings,
                            onCloseAdvancedSettings = closeAdvancedSettings,
                            onSelectAdvancedSection = selectAdvancedSection,
                            hybridTtsRouter = speechManager.hybridTtsRouter,
                            activeStudyLocale = com.example.core.language.LanguageCatalog
                                .normalizeToBcp47(activeSessionTargetLanguage)
                                ?: com.example.core.language.NativeLanguage.BCP47_CODE,
                            selectedTargetLanguage = targetLanguage,
                            onSelectTargetLanguage = { code -> viewModel.setTargetLanguage(code) },
                            writingPracticeMode = writingPracticeMode,
                            onSetWritingPracticeMode = { viewModel.setWritingPracticeMode(it) },
                            userLanguagesState = userLanguagesState,
                            onAddStudyLanguage = { viewModel.addStudyLanguage(it) },
                            onSelectActiveStudyLanguage = { viewModel.selectActiveStudyLanguage(it) },
                            onRemoveStudyLanguage = { code, wipe -> viewModel.removeStudyLanguage(code, wipe) },
                            onSaveCustomStudyLanguage = { display, native, bcp47, inkTag, directive, flag ->
                                viewModel.saveCustomStudyLanguage(display, native, bcp47, inkTag, directive, flag)
                            },
                            onGenerateCustomLanguageDirective = { name, bcp47, cb ->
                                viewModel.generateCustomLanguageDirectiveWithAi(name, bcp47, cb)
                            },
                            tetrisBoardSize = tetrisBoardSize,
                            onSetTetrisBoardSize = { viewModel.setTetrisBoardSize(it) },
                            tetrisBackgroundStyle = tetrisBackgroundStyle,
                            onSetTetrisBackgroundStyle = { viewModel.setTetrisBackgroundStyle(it) },
                            tetrisFadeEnabled = tetrisFadeEnabled,
                            onSetTetrisFadeEnabled = { viewModel.setTetrisFadeEnabled(it) },
                            tetrisLiquidGravityEnabled = tetrisLiquidGravityEnabled,
                            onSetTetrisLiquidGravityEnabled = { viewModel.setTetrisLiquidGravityEnabled(it) },
                            audioWordHighlightEnabled = audioWordHighlightEnabled,
                            onSetAudioWordHighlightEnabled = { viewModel.setAudioWordHighlightEnabled(it) },
                            drawerPluginsLayout = drawerPluginsLayout,
                            onSetDrawerPluginsLayout = { viewModel.setDrawerPluginsLayout(it) },
                            onOpenExternalLlmSync = { showExternalLlmSyncDialog = true }
                        )
                    } else {
                        AnimatedContent(
                            targetState = activeDestination,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(120)) togetherWith fadeOut(animationSpec = tween(100))
                            },
                            label = "MainTabsAnimatedContent"
                        ) { destination ->
                            when (destination) {
                                // P13: Biblioteca = Léxico | Escrita (sub-abas).
                                AppDestination.BIBLIOTECA -> Column(modifier = Modifier.fillMaxSize()) {
                                    DestinationSubTabs(
                                        items = listOf(
                                            I18n.t("tab_lexico", uiState.language) to "biblioteca_subtab_lexico",
                                            I18n.t("tab_escrita", uiState.language) to "tab_button_escrita"
                                        ),
                                        selectedIndex = if (bibliotecaTab == AppDestination.TAB_ESCRITA) 1 else 0,
                                        onSelect = { index ->
                                            viewModel.setActiveTab(
                                                if (index == 1) AppDestination.TAB_ESCRITA else AppDestination.TAB_LEXICO
                                            )
                                        },
                                        theme = uiState.theme,
                                        containerTestTag = "biblioteca_subtab_control"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                    ) {
                                        if (bibliotecaTab == AppDestination.TAB_ESCRITA) {
                                            WritingLabTabHost(
                                                writingLabViewModel = writingLabViewModel,
                                                theme = uiState.theme,
                                                currentLanguage = uiState.language,
                                                llmConfig = llmConfig,
                                                activeSessionTargetLanguage = activeSessionTargetLanguage,
                                                writingPracticeMode = writingPracticeMode,
                                                preloadedPracticeWord = preloadedWritingWord,
                                                onOpenWritingSettings = {
                                                    settingsRoute = SettingsRoute.Home
                                                    viewModel.navigateTo(
                                                        com.example.ui.AppDestination.VOCE,
                                                        com.example.ui.ajustes.SettingsCategory.PRACTICE
                                                    )
                                                },
                                                onGoToLanguageSettings = {
                                                    settingsRoute = SettingsRoute.Home
                                                    viewModel.navigateTo(
                                                        com.example.ui.AppDestination.VOCE,
                                                        com.example.ui.ajustes.SettingsCategory.LANGUAGES
                                                    )
                                                },
                                                onPracticeTextRecorded = { practicedText ->
                                                    viewModel.recordTetrisPracticeFromText(
                                                        text = practicedText,
                                                        languageCode = activeSessionTargetLanguage
                                                    )
                                                },
                                                hasAudioPermission = hasAudioPermission,
                                                onRequestAudioPermission = onRequestAudioPermission,
                                                context = context
                                            )
                                        } else {
                                            LexicoScreen(
                                                lemmas = lemmas,
                                                dailySlots = dailySlots,
                                                theme = uiState.theme,
                                                currentLanguage = uiState.language,
                                                targetLanguageCode = targetLanguage,
                                                onGoToSettings = {
                                                    settingsRoute = SettingsRoute.Home
                                                    viewModel.navigateTo(
                                                        com.example.ui.AppDestination.VOCE,
                                                        com.example.ui.ajustes.SettingsCategory.LANGUAGES
                                                    )
                                                },
                                                onSpeakText = { speechManager.speak(it) },
                                                onConfirmReviewSuccess = { viewModel.confirmReviewSuccess(it) },
                                                onConfirmReviewEasy = { viewModel.confirmReviewEasy(it) },
                                                onConfirmReviewForgot = { viewModel.confirmReviewForgot(it) },
                                                onMarkMastered = { viewModel.markMastered(it) },
                                                onRestoreLemma = { viewModel.restoreLemma(it) },
                                                onPickFile = onPickFile,
                                                onOpenAddContent = {
                                                    // N6: abre o sheet sem sair do Léxico; a ida ao chat
                                                    // acontece só quando o usuário escolhe uma ação.
                                                    viewModel.armAttachNextImportToActiveConversa()
                                                    navigateToConversaOnAddContentAction = true
                                                    showAddContentModal = true
                                                },
                                                onLoadSampleDocument = { viewModel.loadSampleDocument() },
                                                onPasteText = { title, text -> viewModel.ingestRawText(text, title) },
                                                onPracticeWordInChat = { word -> viewModel.practiceWordInChat(word) },
                                                activeDocumentName = uiState.activeDocumentName,
                                                learnedWordsCount = masteredLemmasCount,
                                                studyRhythm = studyRhythm,
                                                onUpdateDailyWordGoal = { goal -> viewModel.updateDailyWordGoal(goal) },
                                                onPrefetchAudio = { speechManager.prefetchAudio(it) },
                                                onReviewLemmaOptimistic = { lemmaId, rating, onSettled, onError ->
                                                    viewModel.reviewLemmaWithFsrsOptimistic(
                                                        lemmaId = lemmaId,
                                                        rating = rating,
                                                        onSettled = onSettled,
                                                        onError = onError
                                                    )
                                                },
                                                onOpenEnrichedWordCard = { item ->
                                                    viewModel.openEnrichedWordCard(
                                                        word = item.lemma,
                                                        languageCode = item.language,
                                                        lemmaItem = item
                                                    )
                                                },
                                                dailySessionState = dailySessionState,
                                                onStartOrResumeDailySession = { viewModel.startOrResumeDailySession() },
                                                onSkipDailySessionStep = { viewModel.skipDailySessionStep() }
                                            )
                                        }
                                    }
                                }
                                AppDestination.CONVERSA -> ConversaTabHost(
                                    viewModel = viewModel,
                                    dailySlots = dailySlots,
                                    messages = messages,
                                    isListening = isListening,
                                    isHandsFree = isHandsFree,
                                    isGenerating = isGeneratingInActiveConversa,
                                    speechRate = speechRate,
                                    theme = uiState.theme,
                                    currentLanguage = uiState.language,
                                    postTurnSrsCard = postTurnSrsCard,
                                    preloadedSuggestedWord = preloadedSuggestedWord,
                                    srsReviewFeedback = srsReviewFeedback,
                                    chatTurnError = chatTurnError,
                                    savedLemmaWords = savedLemmaWords,
                                    conversas = conversas,
                                    activeConversaId = activeConversaId,
                                    activeDocument = activeDocument,
                                    attachedDocuments = activeConversaDocumentos,
                                    onDetachDocument = { docId -> viewModel.detachDocumentFromActiveConversa(docId) },
                                    languageMismatchNotice = chatLanguageMismatchNotice,
                                    onDismissLanguageMismatchNotice = { viewModel.dismissChatLanguageMismatchNotice() },
                                    activeSessionTargetLanguage = activeSessionTargetLanguage,
                                    targetLanguage = targetLanguage,
                                    onGoToSettings = {
                                        settingsRoute = SettingsRoute.Home
                                        viewModel.navigateTo(
                                            com.example.ui.AppDestination.VOCE,
                                            com.example.ui.ajustes.SettingsCategory.LANGUAGES
                                        )
                                    },
                                    aiProviderLabel = aiProviderLabel,
                                    isAiConfigured = isAiConfigured,
                                    llmConfig = llmConfig,
                                    availableGeminiModels = availableGeminiModels,
                                    onSelectProvider = { viewModel.updateLlmProvider(it) },
                                    onSelectGeminiModel = { viewModel.selectGeminiModel(it) },
                                    isDeviceOnline = isDeviceOnline,
                                    excludeDocumentFromNextTurn = excludeDocumentFromNextTurn,
                                    speechManager = speechManager,
                                    hasAudioPermission = hasAudioPermission,
                                    onRequestAudioPermission = onRequestAudioPermission,
                                    onSetHandsFree = { isHandsFree = it },
                                    onOpenAiSettings = {
                                        settingsRoute = SettingsRoute.Home
                                        viewModel.navigateTo(
                                            com.example.ui.AppDestination.VOCE,
                                            com.example.ui.ajustes.SettingsCategory.AI_TUTOR
                                        )
                                    },
                                    onOpenAddContent = {
                                        viewModel.armAttachNextImportToActiveConversa()
                                        showAddContentModal = true
                                    },
                                    tetrisBoardState = tetrisBoardState,
                                    tetrisBoardSize = tetrisBoardSize,
                                    tetrisBackgroundStyle = tetrisBackgroundStyle,
                                    tetrisFadeEnabled = tetrisFadeEnabled,
                                    tetrisLiquidGravityEnabled = tetrisLiquidGravityEnabled,
                                    isTetrisEnabled = isTetrisEnabled,
                                    onToggleTetris = { viewModel.toggleTetrisEnabled() },
                                    onTapTetrisWord = { word ->
                                        viewModel.openEnrichedWordCard(
                                            word = word,
                                            languageCode = activeSessionTargetLanguage
                                        )
                                    },
                                    studyPrefs = studyPrefs,
                                    dailyTargetLemmas = dailyTargetLemmas,
                                    usedTargetLemmas = usedTargetLemmas,
                                    effectiveCefrLevel = effectiveCefrLevel,
                                    returnToCardId = dailySessionState.returnToCardId,
                                    installedPlugins = installedPlugins,
                                    onOpenPlugin = { id ->
                                        settingsRoute = SettingsRoute.Home
                                        // PL4a: plugin aberto do chat leva a conversa e seus documentos.
                                        viewModel.pluginManager.openPluginWorkspace(
                                            id,
                                            com.example.model.PluginLaunchContext(
                                                conversaId = activeConversaId.takeIf { it.isNotBlank() },
                                                documentIds = activeConversaDocumentos.map { it.id }.toSet(),
                                                documentTitle = activeConversaDocumentos.firstOrNull()?.nome
                                            )
                                        )
                                    },
                                    onOpenPluginStore = {
                                        viewModel.pluginManager.closePluginWorkspace()
                                        viewModel.setActiveTab(AppDestination.TAB_PLUGINS)
                                    },
                                    journeyRecommendation = remember(
                                        lemmas,
                                        dailySlots,
                                        masteredLemmasCount,
                                        uiState.activeDocumentName,
                                        uiState.language
                                    ) {
                                        com.example.ui.DailyJourneyRecommender.recommend(
                                            lemmas,
                                            dailySlots,
                                            masteredLemmasCount,
                                            uiState.activeDocumentName,
                                            uiState.language
                                        )
                                    }
                                )
                                // P13: Você = Ajustes | Ferramentas (loja de plugins).
                                AppDestination.VOCE -> Column(modifier = Modifier.fillMaxSize()) {
                                    DestinationSubTabs(
                                        items = listOf(
                                            I18n.t("tab_ajustes", uiState.language) to "voce_subtab_ajustes",
                                            lexiString("voce_tools", "Ferramentas", uiState.language) to voceToolsSubTabTag
                                        ),
                                        selectedIndex = if (voceTab == AppDestination.TAB_PLUGINS) 1 else 0,
                                        onSelect = { index ->
                                            viewModel.setActiveTab(
                                                if (index == 1) AppDestination.TAB_PLUGINS else AppDestination.TAB_AJUSTES
                                            )
                                        },
                                        theme = uiState.theme,
                                        containerTestTag = "voce_subtab_control"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                    ) {
                                        if (voceTab == AppDestination.TAB_PLUGINS) {
                                            PluginStoreScreen(
                                                plugins = plugins,
                                                currentTheme = uiState.theme,
                                                currentLanguage = uiState.language,
                                                onDownloadPlugin = { pluginId ->
                                                    viewModel.pluginManager.downloadAndInstallPlugin(pluginId) { installed ->
                                                        Toast.makeText(
                                                            context,
                                                            "${installed.title(uiState.language)} instalado com sucesso!",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                },
                                                onUninstallPlugin = { pluginId ->
                                                    viewModel.pluginManager.uninstallPlugin(pluginId)
                                                },
                                                onOpenPlugin = { pluginId ->
                                                    viewModel.pluginManager.openPluginWorkspace(pluginId)
                                                },
                                                onTogglePinPlugin = { pluginId ->
                                                    viewModel.pluginManager.togglePinToTopBar(pluginId)
                                                },
                                                activeTargetLanguage = activeSessionTargetLanguage
                                            )
                                        } else {
                                            AjustesScreen(
                                                currentTheme = uiState.theme,
                                                useLocalServer = useLocalServer,
                                                llmConfig = llmConfig,
                                                availableGeminiModels = availableGeminiModels,
                                                isFetchingModels = isFetchingModels,
                                                consolidatedCount = consolidatedLemmasCount,
                                                masteredCount = masteredLemmasCount,
                                                currentLanguage = uiState.language,
                                                onApplyTheme = { viewModel.applyTheme(it) },
                                                onToggleUseLocalServer = { viewModel.repository.setUseLocalServer(it) },
                                                onUpdateLlmProvider = { viewModel.updateLlmProvider(it) },
                                                onUpdateGeminiKey = { viewModel.updateGeminiApiKey(it) },
                                                onSelectGeminiModel = { viewModel.selectGeminiModel(it) },
                                                onRefreshGeminiModels = { viewModel.refreshGeminiModels() },
                                                onUpdateCustomLlm = { baseUrl, apiKey, primaryModel, fallbacks ->
                                                    viewModel.updateCustomLlmSettings(baseUrl, apiKey, primaryModel, fallbacks)
                                                },
                                                onUpdateOllama = { url, model ->
                                                    viewModel.updateOllamaSettings(url, model)
                                                },
                                                onToggleOllamaEnabled = { enabled ->
                                                    viewModel.updateOllamaEnabled(enabled)
                                                },
                                                onToggleAllowCloudFallbackInNative = { allow ->
                                                    viewModel.updateAllowCloudFallbackInNative(allow)
                                                },
                                                onToggleNativeLanguageRegen = { enabled ->
                                                    viewModel.setNativeLanguageRegenEnabled(enabled)
                                                },
                                                studyRhythm = studyRhythm,
                                                uxSensoryPrefs = uxSensoryPrefs,
                                                onUpdateDailyWordGoal = { goal -> viewModel.updateDailyWordGoal(goal) },
                                                onToggleDailyReminder = { enabled -> viewModel.updateDailyReminderEnabled(enabled) },
                                                onSetReducedMotionOverride = { viewModel.setReducedMotionOverride(it) },
                                                onSetHapticsEnabled = { viewModel.setHapticsEnabled(it) },
                                                onSetQuietHoursEnabled = { viewModel.setQuietHoursEnabled(it) },
                                                navStyle = navStyle,
                                                onSetNavStyle = { viewModel.setNavStyle(it) },
                                                drawerPluginsLayout = drawerPluginsLayout,
                                                onSetDrawerPluginsLayout = { viewModel.setDrawerPluginsLayout(it) },
                                                geminiConnectionState = geminiConnectionState,
                                                onConnectAndTestGeminiKey = { key -> viewModel.connectAndTestGeminiKey(key) },
                                                onToggleTwoPhaseStreaming = { enabled -> viewModel.updateTwoPhaseStreamingEnabled(enabled) },
                                                onSelectAppLanguage = { lang -> viewModel.setLanguage(lang) },
                                                onExportJson = { viewModel.exportAsJson() },
                                                onExportAnki = { viewModel.exportAsAnki() },
                                                onResetDatabase = { viewModel.resetDatabase() },
                                                onWipeAllData = { viewModel.wipeAllUserData() },
                                                isAdvancedFullscreen = false,
                                                advancedSection = advancedSettingsSection,
                                                onOpenAdvancedSettings = openAdvancedSettings,
                                                onCloseAdvancedSettings = closeAdvancedSettings,
                                                onSelectAdvancedSection = selectAdvancedSection,
                                                hybridTtsRouter = speechManager.hybridTtsRouter,
                                                activeStudyLocale = com.example.core.language.LanguageCatalog
                                                    .normalizeToBcp47(activeSessionTargetLanguage)
                                                    ?: com.example.core.language.NativeLanguage.BCP47_CODE,
                                                selectedTargetLanguage = targetLanguage,
                                                onSelectTargetLanguage = { code -> viewModel.setTargetLanguage(code) },
                                                initialCategory = (settingsRoute as? SettingsRoute.Category)?.category,
                                                onCategoryChange = { category ->
                                                    settingsRoute = if (category != null) {
                                                        SettingsRoute.Category(category)
                                                    } else {
                                                        SettingsRoute.Home
                                                    }
                                                },
                                                onOpenPluginStore = { viewModel.setActiveTab(AppDestination.TAB_PLUGINS) },
                                                uiDensity = uiDensity,
                                                writingPracticeMode = writingPracticeMode,
                                                onSetWritingPracticeMode = { viewModel.setWritingPracticeMode(it) },
                                                userLanguagesState = userLanguagesState,
                                                onAddStudyLanguage = { viewModel.addStudyLanguage(it) },
                                                onSelectActiveStudyLanguage = { viewModel.selectActiveStudyLanguage(it) },
                                                onRemoveStudyLanguage = { code, wipe -> viewModel.removeStudyLanguage(code, wipe) },
                                                onSaveCustomStudyLanguage = { display, native, bcp47, inkTag, directive, flag ->
                                                    viewModel.saveCustomStudyLanguage(display, native, bcp47, inkTag, directive, flag)
                                                },
                                                onGenerateCustomLanguageDirective = { name, bcp47, cb ->
                                                    viewModel.generateCustomLanguageDirectiveWithAi(name, bcp47, cb)
                                                },
                                                tetrisBoardSize = tetrisBoardSize,
                                                onSetTetrisBoardSize = { viewModel.setTetrisBoardSize(it) },
                                                tetrisBackgroundStyle = tetrisBackgroundStyle,
                                                onSetTetrisBackgroundStyle = { viewModel.setTetrisBackgroundStyle(it) },
                                                tetrisFadeEnabled = tetrisFadeEnabled,
                                                onSetTetrisFadeEnabled = { viewModel.setTetrisFadeEnabled(it) },
                                                tetrisLiquidGravityEnabled = tetrisLiquidGravityEnabled,
                                                onSetTetrisLiquidGravityEnabled = { viewModel.setTetrisLiquidGravityEnabled(it) },
                                                audioWordHighlightEnabled = audioWordHighlightEnabled,
                                                onSetAudioWordHighlightEnabled = { viewModel.setAudioWordHighlightEnabled(it) },
                                                onOpenExternalLlmSync = { showExternalLlmSyncDialog = true },
                                                studyPrefs = studyPrefs,
                                                onSetNewCardsPerDay = { viewModel.setNewCardsPerDay(it) },
                                                onSetReviewsPerDay = { viewModel.setReviewsPerDay(it) },
                                                onSetDesiredRetention = { viewModel.setDesiredRetention(it) },
                                                onSetDailyReminder = { en, h, m -> viewModel.setDailyReminder(en, h, m) },
                                                onSetCorrectionRigor = { viewModel.setCorrectionRigor(it) },
                                                onSetResponseLength = { viewModel.setResponseLength(it) },
                                                onSetManualCefrLevel = { viewModel.setManualCefrLevel(it) },
                                                autoDetectState = autoDetectState,
                                                customAvailableModels = customAvailableModels,
                                                onAutoDetectAndSaveApiKey = { viewModel.autoDetectAndSaveApiKey(it) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                val isImeVisible = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
                if (!hideAppChrome && !isImeVisible && navStyle == com.example.data.NavStyle.DOCK) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .navigationBarsPadding()
                            .testTag("lexi_bottom_dock_container")
                    ) {
                        LexiGlassBottomDock(
                            selectedTab = uiState.activeTab,
                            activePluginWorkspaceId = activePluginWorkspaceId,
                            onSelectTab = { tabIndex ->
                                settingsRoute = SettingsRoute.Home
                                viewModel.pluginManager.closePluginWorkspace()
                                viewModel.setActiveTab(tabIndex)
                            },
                            theme = uiState.theme,
                            currentLanguage = uiState.language,
                            onSelectDestination = { destination ->
                                settingsRoute = SettingsRoute.Home
                                viewModel.pluginManager.closePluginWorkspace()
                                viewModel.navigateTo(destination)
                            }
                        )
                    }
                } else if (!isImeVisible) {
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .testTag("lexi_bottom_nav_inset_spacer")
                    )
                }
            }
        }
            }

            LaunchedEffect(hideAppChrome) {
                if (hideAppChrome && drawerState.isOpen) {
                    drawerState.snapTo(DrawerValue.Closed)
                }
            }

            if (isPermanentDrawerMode) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (showPermanentDrawer) {
                        Surface(
                            color = colors.surface,
                            modifier = Modifier
                                .width(DRAWER_PANEL_WIDTH_DP)
                                .fillMaxHeight()
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .testTag("lexi_navigation_drawer")
                        ) {
                            drawerBody()
                        }
                        VerticalDivider(thickness = 1.dp, color = colors.border)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        mainShellContent()
                    }
                }
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    // Na Escrita (canvas de escrita à mão) o gesto de arrastar não abre o drawer.
                    gesturesEnabled = drawerState.isOpen ||
                        (uiState.activeTab != AppDestination.TAB_ESCRITA && !hideAppChrome),
                    drawerContent = {
                        ModalDrawerSheet(
                            drawerContainerColor = colors.surface,
                            drawerContentColor = colors.textPrimary,
                            modifier = Modifier
                                .width(DRAWER_PANEL_WIDTH_DP)
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .testTag("lexi_navigation_drawer")
                        ) {
                            if (!hideAppChrome) {
                                drawerBody()
                            }
                        }
                    }
                ) {
                    mainShellContent()
                }
            }

            val wordCardRequest = activeWordCardRequest
            val wordCardState = activeWordCardState
            if (wordCardRequest != null && wordCardState != null) {
                com.example.ui.lexico.EnrichedWordCardModal(
                    word = wordCardRequest.word,
                    state = wordCardState,
                    theme = uiState.theme,
                    currentLanguage = uiState.language,
                    onDismiss = { viewModel.dismissEnrichedWordCard() },
                    onSpeak = { textToSpeak ->
                        speechManager.speakIsolatedWord(textToSpeak, SpeechManager.ISOLATED_NORMAL_RATE)
                    },
                    onSpeakSlow = { textToSpeak ->
                        speechManager.speakIsolatedWord(textToSpeak, SpeechManager.ISOLATED_SLOW_RATE)
                    },
                    isSavedInSrs = savedLemmaWords.any { it.equals(wordCardRequest.word, ignoreCase = true) },
                    onSaveToSrs = { card ->
                        viewModel.saveBonusWordToSrs(
                            word = card.word,
                            translation = card.translation,
                            contextSentence = card.exampleSentence
                        )
                    },
                    onRefreshWithAi = {
                        viewModel.openEnrichedWordCard(
                            word = wordCardRequest.word,
                            languageCode = wordCardRequest.languageCode,
                            lemmaItem = wordCardRequest.lemmaItem,
                            forceRefresh = true
                        )
                    },
                    onPracticeInChat = { practiceWord ->
                        viewModel.dismissEnrichedWordCard()
                        viewModel.practiceWordInChat(practiceWord)
                    },
                    onPracticeInWriting = { practiceWord ->
                        viewModel.dismissEnrichedWordCard()
                        viewModel.practiceWordInWriting(practiceWord)
                    }
                )
            }
            // P13: sheet do chip "Modelo ▾" (presets Rápido / Equilibrado / Qualidade).
            if (showModelSheet && !hideAppChrome) {
                LexiModelPresetSheet(
                    llmConfig = llmConfig,
                    availableGeminiModels = availableGeminiModels,
                    isGenerating = isGenerating,
                    theme = uiState.theme,
                    currentLanguage = uiState.language,
                    onDismiss = { showModelSheet = false },
                    onSelectProvider = { viewModel.updateLlmProvider(it) },
                    onSelectGeminiModel = { viewModel.selectGeminiModel(it) },
                    onUpdateCustomModels = { primaryModel, fallbackModels ->
                        viewModel.updateCustomLlmSettings(
                            llmConfig.customBaseUrl,
                            llmConfig.customApiKey,
                            primaryModel,
                            fallbackModels
                        )
                    },
                    onOpenAiSettings = {
                        showModelSheet = false
                        settingsRoute = SettingsRoute.Home
                        viewModel.pluginManager.closePluginWorkspace()
                        viewModel.navigateTo(
                            AppDestination.VOCE,
                            com.example.ui.ajustes.SettingsCategory.AI_TUTOR
                        )
                    },
                    onApplyNativePreset = { modelId, phase2 ->
                        viewModel.applyNativeModelPreset(modelId, phase2)
                    },
                    onSetAnalysisModel = { viewModel.setAnalysisModel(it) }
                )
            }

            // P15: sheet "Tarefas" (BackgroundTaskCenter) aberto pelo ícone com badge da top bar.
            if (showTasksSheet && !hideAppChrome) {
                LexiTasksSheet(
                    tasks = backgroundTasks,
                    theme = uiState.theme,
                    currentLanguage = uiState.language,
                    onDismiss = { showTasksSheet = false },
                    onCancelTask = { id -> viewModel.cancelBackgroundTask(id) },
                    onRetryTask = { id -> viewModel.retryBackgroundTask(id) },
                    onDismissTask = { id -> viewModel.dismissBackgroundTask(id) },
                    onClearFinished = { viewModel.clearFinishedBackgroundTasks() }
                )
            }

            pendingFileImport?.let { pending ->
                var selectedCode by remember(pending) { mutableStateOf(pending.detectedBcp47) }
                Dialog(
                    onDismissRequest = {
                        onDismissPendingFileImport()
                        viewModel.disarmAttachNextImport()
                    },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    LexiGlassModalContainer(
                        theme = uiState.theme,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .testTag("pending_file_import_dialog")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 520.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.example.R.string.import_choose_language_title),
                                fontFamily = com.example.ui.theme.LexiFonts.Reading,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "${pending.fileName}\n${androidx.compose.ui.res.stringResource(com.example.R.string.import_choose_language_desc)}",
                                fontFamily = com.example.ui.theme.LexiFonts.Ui,
                                style = MaterialTheme.typography.chipLabel,
                                color = colors.textSecondary
                            )
                            pending.detectedBcp47?.let { code ->
                                val name = com.example.core.language.LanguageCatalog.nameOf(code)
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.example.R.string.import_confirm_detected_lang, name),
                                    fontFamily = com.example.ui.theme.LexiFonts.Mono,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accent
                                )
                            }
                            val fileImportLanguageOptions = remember {
                                com.example.core.language.LanguageCatalog.allStudyLanguages.map { entry ->
                                    com.example.ui.components.LexiLanguageOption(
                                        code = entry.bcp47Code,
                                        flagEmoji = entry.flagEmoji,
                                        title = entry.namePtBr,
                                        subtitle = entry.bcp47Code,
                                        testTag = "file_import_lang_${entry.isoCode}"
                                    )
                                }
                            }
                            com.example.ui.components.LexiLanguageDrawerSelector(
                                theme = uiState.theme,
                                options = fileImportLanguageOptions,
                                selectedCode = selectedCode,
                                onSelect = { opt -> selectedCode = opt.code },
                                placeholderText = androidx.compose.ui.res.stringResource(com.example.R.string.import_choose_language_title),
                                toggleTestTag = "file_import_lang_drawer_toggle",
                                listTestTag = "file_import_lang_drawer_list"
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LexiActionButton(
                                text = I18n.t("tasks_cancel", uiState.language),
                                onClick = {
                                    onDismissPendingFileImport()
                                    viewModel.disarmAttachNextImport()
                                },
                                theme = uiState.theme,
                                emphasis = com.example.ui.components.ActionEmphasis.SECONDARY,
                                modifier = Modifier.weight(1f)
                            )
                            LexiActionButton(
                                text = "Importar",
                                onClick = {
                                    val lang = selectedCode ?: return@LexiActionButton
                                    val current = pending
                                    onDismissPendingFileImport()
                                    if (targetLanguage == null) {
                                        viewModel.setTargetLanguage(lang)
                                    }
                                    viewModel.ingestDocument(
                                        name = current.fileName,
                                        inputStream = current.bytes.inputStream(),
                                        language = lang
                                    )
                                },
                                theme = uiState.theme,
                                enabled = selectedCode != null,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversaTabHost(
    viewModel: BaseViewModel,
    dailySlots: List<com.example.model.LemmaItem>,
    messages: List<com.example.model.ChatMessage>,
    isListening: Boolean,
    isHandsFree: Boolean,
    isGenerating: Boolean,
    speechRate: Float,
    theme: com.example.model.ThemeConfig,
    currentLanguage: AppLanguage,
    postTurnSrsCard: com.example.model.LemmaItem?,
    preloadedSuggestedWord: String?,
    srsReviewFeedback: String?,
    chatTurnError: com.example.model.ChatTurnError?,
    savedLemmaWords: Set<String>,
    conversas: List<com.example.data.local.Conversa>,
    activeConversaId: String,
    activeDocument: com.example.data.local.Documento?,
    attachedDocuments: List<com.example.data.local.Documento> = emptyList(),
    onDetachDocument: (String) -> Unit = {},
    languageMismatchNotice: com.example.ui.ChatLanguageMismatchNotice? = null,
    onDismissLanguageMismatchNotice: () -> Unit = {},
    activeSessionTargetLanguage: String?,
    targetLanguage: String?,
    onGoToSettings: () -> Unit,
    aiProviderLabel: String,
    isAiConfigured: Boolean,
    llmConfig: com.example.data.llm.LLMConfig,
    availableGeminiModels: List<String>,
    onSelectProvider: (com.example.data.llm.LLMProvider) -> Unit,
    onSelectGeminiModel: (String) -> Unit,
    isDeviceOnline: Boolean,
    excludeDocumentFromNextTurn: Boolean,
    speechManager: SpeechManager,
    hasAudioPermission: Boolean,
    onRequestAudioPermission: () -> Unit,
    onSetHandsFree: (Boolean) -> Unit,
    onOpenAiSettings: () -> Unit,
    onOpenAddContent: () -> Unit,
    tetrisBoardState: com.example.data.tetris.TetrisBoardState? = null,
    tetrisBoardSize: com.example.data.TetrisBoardSize = com.example.data.TetrisBoardSize.STANDARD_8X8,
    tetrisBackgroundStyle: com.example.data.TetrisBackgroundStyle = com.example.data.TetrisBackgroundStyle.DARK_GAMEBOY,
    tetrisFadeEnabled: Boolean = false,
    tetrisLiquidGravityEnabled: Boolean = true,
    // P15: Tetris desligado por padrão.
    isTetrisEnabled: Boolean = false,
    onToggleTetris: () -> Unit = {},
    onTapTetrisWord: (String) -> Unit = {},
    studyPrefs: com.example.core.study.StudyPreferences = com.example.core.study.StudyPreferences(),
    dailyTargetLemmas: List<com.example.model.LemmaItem> = emptyList(),
    usedTargetLemmas: Set<String> = emptySet(),
    effectiveCefrLevel: String = "A1",
    returnToCardId: String? = null,
    // P15: plugins instalados ("Ferramentas da sessão" e "@nome") e abertura do workspace.
    installedPlugins: List<com.example.data.PluginDescriptor> = emptyList(),
    onOpenPlugin: (String) -> Unit = {},
    // P15: atalho para a loja de Ferramentas/Plugins (null = oculto).
    onOpenPluginStore: (() -> Unit)? = null,
    // P10: chip do Percurso Diário no estado vazio.
    journeyRecommendation: com.example.ui.DailyJourneyRecommendation? = null
) {
    val context = LocalContext.current
    val conversationWordStats by viewModel.conversationWordStats.collectAsStateWithLifecycle()
    val wordDropState by viewModel.activeWordDropState.collectAsStateWithLifecycle()
    val activeWordHighlight by speechManager.activeWordHighlight.collectAsStateWithLifecycle()
    val audioWordHighlightEnabled by viewModel.audioWordHighlightEnabled.collectAsStateWithLifecycle()
    val initialDraftText = remember(activeConversaId) { viewModel.getChatDraft(activeConversaId) }
    // P3 / ADR 0058: pré-aquece o modelo on-device ao abrir a Conversa (idempotente).
    LaunchedEffect(llmConfig.provider) {
        viewModel.onConversationVisible()
    }
    ConversaScreen(
        dailySlots = dailySlots,
        messages = messages,
        isListening = isListening,
        isHandsFree = isHandsFree,
        isGenerating = isGenerating,
        streamingReplyFlow = viewModel.streamingReplyTextForActiveConversa,
        generationPhaseFlow = viewModel.generationPhase,
        // tok/s é telemetria de debug e vive em um único lugar: o chip do modelo na top bar
        // (LexiModelChip, só com BuildConfig.DEBUG). O composer não exibe a velocidade.
        tokensPerSecondFlow = null,
        isPreparingNativeModelFlow = viewModel.isPreparingNativeModel,
        speechRate = speechRate,
        theme = theme,
        currentLanguage = currentLanguage,
        postTurnSrsCard = postTurnSrsCard,
        preloadedSuggestedWord = preloadedSuggestedWord,
        srsReviewFeedback = srsReviewFeedback,
        chatTurnError = chatTurnError,
        onReviewPostTurnSrsCard = { id, rating -> viewModel.reviewPostTurnSrsCard(id, rating) },
        onDismissPostTurnSrsCard = { viewModel.dismissPostTurnSrsCard() },
        onClearSrsReviewFeedback = { viewModel.clearSrsReviewFeedback() },
        onRetryLastTurn = {
            viewModel.retryLastTurn { reply ->
                speechManager.speak(reply)
            }
        },
        onOpenAiSettings = onOpenAiSettings,
        onConsumePreloadedWord = { viewModel.consumePreloadedWord() },
        savedLemmaWords = savedLemmaWords,
        conversationWordStats = conversationWordStats,
        conversas = conversas,
        activeConversaId = activeConversaId,
        activeDocument = activeDocument,
        attachedDocuments = attachedDocuments,
        onDetachDocument = onDetachDocument,
        languageMismatchNotice = languageMismatchNotice,
        onDismissLanguageMismatchNotice = onDismissLanguageMismatchNotice,
        activeSessionTargetLanguage = activeSessionTargetLanguage,
        targetLanguage = targetLanguage,
        onGoToSettings = onGoToSettings,
        aiProviderLabel = aiProviderLabel,
        isAiConfigured = isAiConfigured,
        llmConfig = llmConfig,
        availableGeminiModels = availableGeminiModels,
        onSelectProvider = onSelectProvider,
        onSelectGeminiModel = onSelectGeminiModel,
        onOverrideSessionLanguage = { viewModel.overrideActiveSessionLanguage(it) },
        onOpenAddContent = onOpenAddContent,
        onAnalyzeMessageOnDemand = { msgId -> viewModel.analyzeMessageOnDemand(msgId) },
        onSaveBonusWordToSrs = { bonus, contextSentence ->
            viewModel.saveBonusWordToSrs(
                word = bonus.word,
                translation = bonus.translation,
                contextSentence = contextSentence
            )
        },
        onSpeechRateChange = { speechManager.setSpeechRate(it) },
        onToggleHandsFree = {
            if (!hasAudioPermission) {
                onRequestAudioPermission()
                return@ConversaScreen
            }
            val nextHandsFree = !isHandsFree
            val started = speechManager.setHandsFree(nextHandsFree) { spokenText ->
                speechManager.notifyAiProcessing(true)
                viewModel.sendMessage(spokenText) { reply ->
                    speechManager.notifyAiProcessing(false)
                    speechManager.speak(reply)
                }
            }
            if (nextHandsFree && !started) {
                onSetHandsFree(false)
                Toast.makeText(
                    context,
                    "Reconhecimento de voz indisponível neste dispositivo.",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                onSetHandsFree(nextHandsFree)
            }
        },
        onToggleListening = {
            if (!hasAudioPermission) {
                onRequestAudioPermission()
                return@ConversaScreen
            }
            if (isListening) {
                speechManager.stopListening()
            } else {
                val started = speechManager.startListening { spokenText ->
                    viewModel.sendMessage(spokenText) { reply ->
                        speechManager.speak(reply)
                    }
                }
                if (!started) {
                    Toast.makeText(
                        context,
                        "Reconhecimento de voz indisponível neste dispositivo.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        },
        onSendMessage = {
            viewModel.sendMessage(it) { reply ->
                speechManager.speak(reply)
            }
        },
        onSpeakText = { speechManager.speak(it) },
        onPrefetchAudio = { speechManager.prefetchAudio(it) },
        isDeviceOnline = isDeviceOnline,
        excludeDocumentFromNextTurn = excludeDocumentFromNextTurn,
        initialDraftText = initialDraftText,
        onDraftChanged = { draft -> viewModel.saveChatDraft(activeConversaId, draft) },
        onStopGeneration = {
            viewModel.cancelGeneration(onStopAudio = { speechManager.stopSpeaking() })
        },
        onRegenerateLastResponse = {
            viewModel.regenerateLastResponse { reply ->
                speechManager.speak(reply)
            }
        },
        onEditAndResubmitMessage = { msgId, newText ->
            viewModel.editAndResubmitLastUserMessage(msgId, newText) { reply ->
                speechManager.speak(reply)
            }
        },
        onToggleExcludeDocumentFromNextTurn = { viewModel.toggleExcludeDocumentFromNextTurn() },
        onAskHint = {
            val unused = dailySlots.filter { it.retentionState < 2 }.take(2)
            val entry = com.example.core.language.LanguageCatalog.entryOrNull(activeSessionTargetLanguage)
            val hintText = entry?.buildAudioHint(unused.map { it.lemma })
                ?: "Escolha o idioma de estudo nos Ajustes para receber dicas no idioma-alvo."
            speechManager.speak(hintText)
        },
        tetrisBoardState = tetrisBoardState,
        tetrisBoardSize = tetrisBoardSize,
        tetrisBackgroundStyle = tetrisBackgroundStyle,
        tetrisFadeEnabled = tetrisFadeEnabled,
        tetrisLiquidGravityEnabled = tetrisLiquidGravityEnabled,
        isTetrisEnabled = isTetrisEnabled,
        onToggleTetris = onToggleTetris,
        onTapTetrisWord = onTapTetrisWord,
        studyPrefs = studyPrefs,
        dailyTargetLemmas = dailyTargetLemmas,
        usedTargetLemmas = usedTargetLemmas,
        effectiveCefrLevel = effectiveCefrLevel,
        returnToCardId = returnToCardId,
        onCreateCorrectionCard = { wrong, fixed -> viewModel.createCorrectionCard(wrong, fixed) },
        onSaveSummaryWords = { words -> viewModel.saveSummaryWordsBatch(words) },
        onSelectConversationMode = { mode, scId -> viewModel.setConversationMode(mode, scId) },
        onToggleGlobalTranslations = { show -> viewModel.setGlobalShowTranslations(show) },
        onRequestReplyHints = { msg, cefr -> viewModel.generateReplyHints(msg, cefr) },
        onReturnToCard = { cardId -> viewModel.returnToFlashcard(cardId) },
        onToggleMessageFavorite = { msgId -> viewModel.toggleMessageFavorite(msgId) },
        onReportAiMessage = { msgId, reason -> viewModel.reportAiMessage(msgId, reason) },
        wordDropState = wordDropState,
        audioWordHighlightEnabled = audioWordHighlightEnabled,
        activeWordHighlight = activeWordHighlight,
        onOpenWordDrop = { word, sentenceCtx, bonusHint ->
            viewModel.openWordDrop(
                word = word,
                languageCode = activeSessionTargetLanguage,
                sentenceContext = sentenceCtx,
                bonusTranslationHint = bonusHint,
                isDeviceOnline = isDeviceOnline
            )
        },
        onDismissWordDrop = { viewModel.dismissWordDrop() },
        onRefreshWordDropWithAi = {
            viewModel.refreshWordDropWithAi(isDeviceOnline = isDeviceOnline)
        },
        onPromoteWordDropToFullCard = { viewModel.promoteWordDropToFullCard() },
        onSpeakIsolatedWord = { word, rate ->
            speechManager.speakIsolatedWord(word, rate)
        },
        installedPlugins = installedPlugins,
        onOpenPlugin = onOpenPlugin,
        pendingPluginIntent = viewModel.pendingPluginIntent.collectAsStateWithLifecycle().value,
        onConfirmPluginIntent = { viewModel.confirmPluginIntent() },
        onDismissPluginIntent = { sendAnyway -> viewModel.dismissPluginIntent(sendAnyway) },
        journeyRecommendation = journeyRecommendation,
        onStartOrResumeDailySession = { viewModel.startOrResumeDailySession() },
        onCompleteOnboarding = { result ->
            viewModel.applyChatOnboardingResult(result) { text ->
                viewModel.sendMessage(text) { reply -> speechManager.speak(reply) }
            }
        },
        onOpenPluginStore = onOpenPluginStore
    )
}

@Composable
private fun WritingLabTabHost(
    writingLabViewModel: WritingLabViewModel,
    theme: com.example.model.ThemeConfig,
    currentLanguage: AppLanguage,
    llmConfig: com.example.data.llm.LLMConfig,
    activeSessionTargetLanguage: String?,
    writingPracticeMode: com.example.data.WritingPracticeMode,
    preloadedPracticeWord: String? = null,
    onOpenWritingSettings: () -> Unit,
    onGoToLanguageSettings: () -> Unit = {},
    onPracticeTextRecorded: (String) -> Unit = {},
    hasAudioPermission: Boolean,
    onRequestAudioPermission: () -> Unit,
    context: android.content.Context
) {
    val writingDraftText by writingLabViewModel.draftText.collectAsStateWithLifecycle()
    val writingParetoResult by writingLabViewModel.paretoResult.collectAsStateWithLifecycle()
    val writingRetentionStats by writingLabViewModel.retentionStats.collectAsStateWithLifecycle()
    val canvasStrokes by writingLabViewModel.canvasStrokes.collectAsStateWithLifecycle()
    val redoStrokes by writingLabViewModel.redoStrokes.collectAsStateWithLifecycle()
    val showRuledLines by writingLabViewModel.showRuledLines.collectAsStateWithLifecycle()
    val writingAnalysisResult by writingLabViewModel.analysisResult.collectAsStateWithLifecycle()
    val isPerformingOcr by writingLabViewModel.isPerformingOcr.collectAsStateWithLifecycle()
    val isAnalyzingWriting by writingLabViewModel.isAnalyzing.collectAsStateWithLifecycle()
    val writingOcrNotice by writingLabViewModel.ocrNotice.collectAsStateWithLifecycle()
    val isLabVoiceListening by writingLabViewModel.isVoiceListening.collectAsStateWithLifecycle()
    val voiceCageFeedback by writingLabViewModel.voiceCageFeedback.collectAsStateWithLifecycle()
    val matchedCageLemmas by writingLabViewModel.matchedCageLemmas.collectAsStateWithLifecycle()
    val isStylusOnlyMode by writingLabViewModel.isStylusOnlyMode.collectAsStateWithLifecycle()
    val lastTranscribedText by writingLabViewModel.lastTranscribedText.collectAsStateWithLifecycle()
    val ocrErrorNotice by writingLabViewModel.ocrErrorNotice.collectAsStateWithLifecycle()
    val offlineOcrModelState by writingLabViewModel.offlineOcrModelState.collectAsStateWithLifecycle()
    LaunchedEffect(activeSessionTargetLanguage) {
        val resolvedLang = com.example.core.language.LanguageCatalog
            .normalizeToBcp47(activeSessionTargetLanguage)
        if (resolvedLang != null) {
            writingLabViewModel.refreshOfflineOcrModelState(resolvedLang)
        }
    }

    WritingLabScreen(
        theme = theme,
        currentLanguage = currentLanguage,
        draftText = writingDraftText,
        strokes = canvasStrokes,
        canUndo = canvasStrokes.isNotEmpty(),
        canRedo = redoStrokes.isNotEmpty(),
        showRuledLines = showRuledLines,
        onToggleRuledLines = { writingLabViewModel.toggleRuledLines() },
        paretoResult = writingParetoResult,
        retentionStats = writingRetentionStats,
        isVoiceListening = isLabVoiceListening,
        voiceFeedbackMessage = voiceCageFeedback,
        matchedCageLemmas = matchedCageLemmas,
        onToggleVoiceInput = {
            if (!hasAudioPermission) {
                onRequestAudioPermission()
            } else {
                val localeTag = com.example.core.language.LanguageCatalog
                    .normalizeToBcp47(activeSessionTargetLanguage)
                    .orEmpty()
                writingLabViewModel.toggleVoiceCapture(localeTag)
            }
        },
        onSyncOfflineToRoom = {
            writingLabViewModel.persistDraftLemmasToRoom(writingDraftText)
            onPracticeTextRecorded(writingDraftText)
        },
        analysisResult = writingAnalysisResult,
        isPerformingOcr = isPerformingOcr,
        isAnalyzingWriting = isAnalyzingWriting,
        ocrNotice = writingOcrNotice,
        onUpdateDraftText = { writingLabViewModel.updateDraftText(it) },
        onAddStroke = { writingLabViewModel.addStroke(it) },
        onUndoStroke = { writingLabViewModel.undoStroke() },
        onRedoStroke = { writingLabViewModel.redoStroke() },
        onClearStrokes = { writingLabViewModel.clearCanvas() },
        onConvertOcr = { base64 ->
            writingLabViewModel.runHandwritingOcr(
                base64Image = base64,
                config = llmConfig,
                targetLanguageCode = activeSessionTargetLanguage.orEmpty()
            ) {
                Toast.makeText(context, I18n.t("sync_success", currentLanguage), Toast.LENGTH_SHORT).show()
            }
        },
        onAnalyzeWriting = { text ->
            writingLabViewModel.analyzeConsolidatedText(
                text = text,
                config = llmConfig,
                targetLanguageCode = activeSessionTargetLanguage.orEmpty()
            )
            onPracticeTextRecorded(text)
        },
        onClearAnalysis = { writingLabViewModel.clearAnalysis() },
        isStylusOnlyMode = isStylusOnlyMode,
        onToggleStylusOnlyMode = { writingLabViewModel.toggleStylusOnlyMode() },
        onRemoveStroke = { writingLabViewModel.removeStroke(it) },
        onRemoveStrokes = { writingLabViewModel.removeStrokes(it) },
        lastTranscribedText = lastTranscribedText,
        ocrErrorNotice = ocrErrorNotice,
        onDismissOcrNotice = { writingLabViewModel.dismissOcrNotice() },
        targetLanguageCode = activeSessionTargetLanguage,
        isOcrOfflineBlocked = llmConfig.provider == com.example.data.llm.LLMProvider.NATIVE &&
            !llmConfig.allowCloudFallbackInNative,
        offlineOcrModelState = offlineOcrModelState,
        onDownloadOfflineOcrModel = {
            com.example.core.language.LanguageCatalog
                .normalizeToBcp47(activeSessionTargetLanguage)
                ?.let { writingLabViewModel.downloadOfflineOcrModel(it) }
        },
        writingPracticeMode = writingPracticeMode,
        preloadedPracticeWord = preloadedPracticeWord,
        onOpenWritingSettings = onOpenWritingSettings,
        onGoToLanguageSettings = onGoToLanguageSettings
    )
}

/**
 * Seletor de sub-abas de um destino (P13): Biblioteca = Léxico | Escrita; Você = Ajustes |
 * Ferramentas. Reusa [LexiSegmentedControl] (alvos >= 48dp) e mantém as tags de cada item.
 */
@Composable
private fun DestinationSubTabs(
    items: List<Pair<String, String?>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    theme: com.example.model.ThemeConfig,
    containerTestTag: String
) {
    val tokens = LocalLexiTokens.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.colors.background)
            .padding(horizontal = tokens.spacingMd, vertical = tokens.spacingSm)
            .testTag(containerTestTag)
    ) {
        LexiSegmentedControl(
            items = items,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            theme = theme
        )
    }
}

/**
 * Barra "← Voltar ao chat" do workspace de plugin (P15): o workspace esconde a top bar e o dock,
 * então esta barra dá uma saída explícita de volta à Conversa. Alvo de toque >= 48dp.
 */
@Composable
private fun PluginWorkspaceBackToChatBar(
    theme: com.example.model.ThemeConfig,
    currentLanguage: AppLanguage,
    backToChat: Boolean = true,
    onBackToChat: () -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val label = if (backToChat) {
        lexiString("plugin_workspace_back_to_chat", "Voltar ao chat", currentLanguage)
    } else {
        lexiString("plugin_workspace_back", "Voltar", currentLanguage)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(horizontal = tokens.spacingXs)
            .testTag("plugin_workspace_top_bar"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = tokens.touchTargetMin)
                .clip(RoundedCornerShape(tokens.radiusPill))
                .bouncingClickable(onClick = onBackToChat)
                .padding(horizontal = tokens.spacingSm)
                .testTag("plugin_workspace_back_to_chat"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                tint = colors.textPrimary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
                maxLines = 1
            )
        }
    }
}