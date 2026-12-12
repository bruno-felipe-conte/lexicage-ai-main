package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.ui.components.emptyPluginRenderer
import com.example.ui.components.storiePluginRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.LinkedHashMap

class PluginRegistry(
    context: Context,
    prefsOverride: SharedPreferences? = null
) {

    private val prefs: SharedPreferences = prefsOverride
        ?: context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val scope = CoroutineScope(Dispatchers.Main)
    private val contracts = LinkedHashMap<String, LexiPluginContract>()

    private val _plugins = MutableStateFlow<List<PluginDescriptor>>(emptyList())
    val plugins: StateFlow<List<PluginDescriptor>> = _plugins.asStateFlow()

    private val _initializedPluginIds = MutableStateFlow<Set<String>>(emptySet())
    val initializedPluginIds: StateFlow<Set<String>> = _initializedPluginIds.asStateFlow()

    private val _validatedContractIds = MutableStateFlow<Set<String>>(emptySet())
    val validatedContractIds: StateFlow<Set<String>> = _validatedContractIds.asStateFlow()

    private val _activePluginWorkspaceId = MutableStateFlow<String?>(null)
    val activePluginWorkspaceId: StateFlow<String?> = _activePluginWorkspaceId.asStateFlow()

    /** PL4a: contexto (conversa/documentos) com que o workspace ativo foi aberto; `null` fora do chat. */
    private val _launchContext = MutableStateFlow<com.example.model.PluginLaunchContext?>(null)
    val launchContext: StateFlow<com.example.model.PluginLaunchContext?> = _launchContext.asStateFlow()

    private val _notionWebhookUrl = MutableStateFlow(loadDecryptedNotionWebhook())
    val notionWebhookUrl: StateFlow<String> = _notionWebhookUrl.asStateFlow()

    private fun loadDecryptedNotionWebhook(): String {
        val raw = prefs.getString(KEY_NOTION_WEBHOOK, "") ?: ""
        if (raw.isBlank()) return ""
        val decrypted = com.example.data.security.SecretCipher.decrypt(raw)
        if (decrypted.isNotBlank() &&
            com.example.data.security.SecretCipher.isKeyStoreAvailable() &&
            !com.example.data.security.SecretCipher.isEncrypted(raw)
        ) {
            prefs.edit()
                .putString(KEY_NOTION_WEBHOOK, com.example.data.security.SecretCipher.encrypt(decrypted))
                .apply()
        }
        return decrypted
    }

    private val _obsidianVaultPath = MutableStateFlow(
        prefs.getString(KEY_OBSIDIAN_PATH, DEFAULT_OBSIDIAN_PATH) ?: DEFAULT_OBSIDIAN_PATH
    )
    val obsidianVaultPath: StateFlow<String> = _obsidianVaultPath.asStateFlow()

    private val _googleDocsAccessToken = MutableStateFlow(loadDecryptedGoogleDocsToken())
    val googleDocsAccessToken: StateFlow<String> = _googleDocsAccessToken.asStateFlow()

    private fun loadDecryptedGoogleDocsToken(): String {
        val raw = prefs.getString(KEY_GOOGLE_DOCS_TOKEN, "") ?: ""
        if (raw.isBlank()) return ""
        val decrypted = com.example.data.security.SecretCipher.decrypt(raw)
        if (decrypted.isNotBlank() &&
            com.example.data.security.SecretCipher.isKeyStoreAvailable() &&
            !com.example.data.security.SecretCipher.isEncrypted(raw)
        ) {
            prefs.edit()
                .putString(KEY_GOOGLE_DOCS_TOKEN, com.example.data.security.SecretCipher.encrypt(decrypted))
                .apply()
        }
        return decrypted
    }

    private var lastCoreBridge: LexiCoreBridge? = null

    init {
        registerDefaultContracts()
        loadCatalogFromPreferences()
    }

    private fun registerDefaultContracts() {
        val validated = LinkedHashSet<String>()
        for (descriptor in DEFAULT_CATALOG) {
            val contract = buildDefaultContract(descriptor)
            if (validateContract(contract)) {
                contracts[descriptor.id] = contract
                validated.add(descriptor.id)
            }
        }
        _validatedContractIds.value = validated
    }

    private fun buildDefaultContract(descriptor: PluginDescriptor): RegisteredLexiPlugin {
        val onInit: (LexiCoreBridge) -> Unit = { bridge ->
            bridge.publishEvent(
                LexiPluginEvent.OnPluginLifecycleChanged(
                    descriptor.id,
                    PluginLifecycleState.INITIALIZED
                )
            )
        }
        val onInstall: (LexiCoreBridge?) -> Unit = { bridge ->
            bridge?.publishEvent(
                LexiPluginEvent.OnPluginLifecycleChanged(
                    descriptor.id,
                    PluginLifecycleState.INSTALLED
                )
            )
        }
        val onUninstall: (LexiCoreBridge?) -> Unit = { bridge ->
            bridge?.publishEvent(
                LexiPluginEvent.OnPluginLifecycleChanged(
                    descriptor.id,
                    PluginLifecycleState.AVAILABLE
                )
            )
        }

        return if (descriptor.id == PLUGIN_STORIE_STUDIO) {
            RegisteredLexiPlugin(
                descriptor = descriptor,
                onInitCallback = onInit,
                onInstallCallback = onInstall,
                onUninstallCallback = onUninstall,
                contentRenderer = storiePluginRenderer()
            )
        } else {
            RegisteredLexiPlugin(
                descriptor = descriptor,
                onInitCallback = onInit,
                onInstallCallback = onInstall,
                onUninstallCallback = onUninstall,
                contentRenderer = emptyPluginRenderer()
            )
        }
    }

    private fun loadCatalogFromPreferences() {
        val installed = (prefs.getStringSet(KEY_INSTALLED_PLUGINS, emptySet()) ?: emptySet())
            .toMutableSet()
        val unpinned = (prefs.getStringSet(KEY_UNPINNED_PLUGINS, emptySet()) ?: emptySet())
            .toMutableSet()

        if (!prefs.getBoolean(KEY_STORIE_DEFAULT_SEEDED_V2, false)) {
            installed.add(PLUGIN_STORIE_STUDIO)
            unpinned.remove(PLUGIN_STORIE_STUDIO)
            prefs.edit()
                .putStringSet(KEY_INSTALLED_PLUGINS, installed)
                .putStringSet(KEY_UNPINNED_PLUGINS, unpinned)
                .putBoolean(KEY_STORIE_DEFAULT_SEEDED_V2, true)
                .apply()
        }

        _plugins.value = DEFAULT_CATALOG.map { descriptor ->
            val isInstalled = installed.contains(descriptor.id)
            val isUnpinned = unpinned.contains(descriptor.id)
            descriptor.copy(
                installState = if (isInstalled) InstallState.INSTALLED else InstallState.NOT_INSTALLED,
                lifecycleState = if (isInstalled) PluginLifecycleState.INSTALLED else PluginLifecycleState.AVAILABLE,
                downloadProgress = if (isInstalled) 1.0f else 0.0f,
                isPinnedToTopBar = !isUnpinned
            )
        }
    }

    private fun savePersistedSets() {
        val current = _plugins.value
        val installedIds = current.filter { it.isInstalled }.map { it.id }.toSet()
        val unpinnedIds = current.filter { !it.isPinnedToTopBar }.map { it.id }.toSet()
        prefs.edit()
            .putStringSet(KEY_INSTALLED_PLUGINS, installedIds)
            .putStringSet(KEY_UNPINNED_PLUGINS, unpinnedIds)
            .apply()
    }

    private fun updatePluginState(
        pluginId: String,
        transform: (PluginDescriptor) -> PluginDescriptor
    ) {
        _plugins.value = _plugins.value.map { descriptor ->
            if (descriptor.id == pluginId) transform(descriptor) else descriptor
        }
    }

    fun registerContract(contract: LexiPluginContract): Boolean {
        val effectiveContract: LexiPluginContract = if (contract.id == PLUGIN_STORIE_STUDIO) {
            RegisteredLexiPlugin(
                descriptor = contract.descriptor,
                onInitCallback = { bridge -> contract.onInitialize(bridge) },
                onInstallCallback = { bridge -> contract.onInstall(bridge) },
                onUninstallCallback = { bridge -> contract.onUninstall(bridge) },
                contentRenderer = storiePluginRenderer()
            )
        } else {
            contract
        }

        if (!validateContract(effectiveContract)) return false
        contracts[effectiveContract.id] = effectiveContract
        _validatedContractIds.value = _validatedContractIds.value + effectiveContract.id

        if (_plugins.value.none { it.id == effectiveContract.id }) {
            _plugins.value = _plugins.value + effectiveContract.descriptor
        }
        return true
    }

    fun validateContract(contract: LexiPluginContract): Boolean {
        val descriptor = contract.descriptor
        return contract.id.isNotBlank() &&
            contract.id == descriptor.id &&
            descriptor.namePt.isNotBlank() &&
            descriptor.version.isNotBlank() &&
            descriptor.sizeKb > 0 &&
            descriptor.permissions.isNotEmpty()
    }

    fun getContract(pluginId: String): LexiPluginContract? = contracts[pluginId]

    fun isContractValid(pluginId: String): Boolean {
        val contract = contracts[pluginId] ?: return false
        return validateContract(contract)
    }

    fun isPluginInitialized(pluginId: String): Boolean =
        _initializedPluginIds.value.contains(pluginId)

    fun isPluginInstalled(pluginId: String): Boolean =
        _plugins.value.find { it.id == pluginId }?.isInstalled == true

    fun initializeInstalledPlugins(bridge: LexiCoreBridge): List<String> {
        lastCoreBridge = bridge
        val newlyInitialized = LinkedHashSet<String>()
        val updatedInitSet = _initializedPluginIds.value.toMutableSet()

        _plugins.value.filter { it.isInstalled }.forEach { descriptor ->
            val contract = getContract(descriptor.id)
            if (contract != null) {
                contract.onInitialize(bridge)
                updatedInitSet.add(descriptor.id)
                newlyInitialized.add(descriptor.id)
            }
        }

        _initializedPluginIds.value = updatedInitSet
        _plugins.value = _plugins.value.map { descriptor ->
            if (descriptor.isInstalled && updatedInitSet.contains(descriptor.id)) {
                descriptor.copy(lifecycleState = PluginLifecycleState.INITIALIZED)
            } else {
                descriptor
            }
        }
        return newlyInitialized.toList()
    }

    fun downloadAndInstallPlugin(
        pluginId: String,
        onFinished: ((PluginDescriptor) -> Unit)? = null
    ) {
        val descriptor = _plugins.value.firstOrNull { it.id == pluginId } ?: return
        if (descriptor.isInstalled || descriptor.isDownloading) return
        if (!isContractValid(pluginId)) return

        scope.launch {
            updatePluginState(pluginId) {
                it.copy(
                    installState = InstallState.DOWNLOADING,
                    lifecycleState = PluginLifecycleState.DOWNLOADING,
                    downloadProgress = 0.2f
                )
            }
            delay(150L)
            updatePluginState(pluginId) {
                it.copy(
                    installState = InstallState.DOWNLOADING,
                    lifecycleState = PluginLifecycleState.DOWNLOADING,
                    downloadProgress = 0.65f
                )
            }
            delay(150L)
            updatePluginState(pluginId) {
                it.copy(
                    installState = InstallState.DOWNLOADING,
                    lifecycleState = PluginLifecycleState.DOWNLOADING,
                    downloadProgress = 0.92f
                )
            }
            delay(120L)
            installPluginImmediate(pluginId, lastCoreBridge)
            val finishedDescriptor = _plugins.value.firstOrNull { it.id == pluginId }
            if (finishedDescriptor != null && onFinished != null) {
                onFinished(finishedDescriptor)
            }
        }
    }

    fun installPluginImmediate(
        pluginId: String,
        bridge: LexiCoreBridge? = lastCoreBridge
    ) {
        val contract = getContract(pluginId) ?: return
        contract.onInstall(bridge)
        if (bridge != null) {
            contract.onInitialize(bridge)
            _initializedPluginIds.value = _initializedPluginIds.value + pluginId
        }
        val nextLifecycle = if (bridge != null) {
            PluginLifecycleState.INITIALIZED
        } else {
            PluginLifecycleState.INSTALLED
        }
        updatePluginState(pluginId) {
            it.copy(
                installState = InstallState.INSTALLED,
                lifecycleState = nextLifecycle,
                downloadProgress = 1.0f
            )
        }
        savePersistedSets()
    }

    fun uninstallPlugin(
        pluginId: String,
        bridge: LexiCoreBridge? = lastCoreBridge
    ) {
        if (_activePluginWorkspaceId.value == pluginId) {
            _activePluginWorkspaceId.value = null
        }
        contracts[pluginId]?.onUninstall(bridge)
        _initializedPluginIds.value = _initializedPluginIds.value - pluginId
        updatePluginState(pluginId) {
            it.copy(
                installState = InstallState.NOT_INSTALLED,
                lifecycleState = PluginLifecycleState.AVAILABLE,
                downloadProgress = 0.0f
            )
        }
        savePersistedSets()
    }

    fun openPluginWorkspace(
        pluginId: String,
        launchContext: com.example.model.PluginLaunchContext? = null
    ) {
        val descriptor = _plugins.value.firstOrNull { it.id == pluginId } ?: return
        val contract = getContract(pluginId) ?: return
        if (descriptor.isInstalled) {
            _launchContext.value = launchContext
            val bridge = lastCoreBridge
            if (bridge != null && !isPluginInitialized(pluginId)) {
                contract.onInitialize(bridge)
                _initializedPluginIds.value = _initializedPluginIds.value + pluginId
                updatePluginState(pluginId) {
                    it.copy(lifecycleState = PluginLifecycleState.INITIALIZED)
                }
            }
            _activePluginWorkspaceId.value = pluginId
        }
    }

    fun closePluginWorkspace() {
        _activePluginWorkspaceId.value = null
        _launchContext.value = null
    }

    fun togglePinToTopBar(pluginId: String) {
        updatePluginState(pluginId) { it.copy(isPinnedToTopBar = !it.isPinnedToTopBar) }
        savePersistedSets()
    }

    fun getInstalledPlugins(): List<PluginDescriptor> =
        _plugins.value.filter { it.isInstalled }

    fun getAvailablePlugins(): List<PluginDescriptor> =
        _plugins.value.filter { it.isAvailable }

    fun getPluginDescriptor(pluginId: String): PluginDescriptor? =
        _plugins.value.firstOrNull { it.id == pluginId } ?: catalogById[pluginId]

    fun updateNotionWebhookUrl(url: String) {
        val trimmed = url.trim()
        if (trimmed.isNotEmpty()) {
            val parsed = trimmed.toHttpUrlOrNull()
            if (parsed == null || parsed.scheme != "https" || parsed.host.isBlank()) {
                return
            }
        }
        _notionWebhookUrl.value = trimmed
        val persisted = if (trimmed.isEmpty()) {
            ""
        } else {
            com.example.data.security.SecretCipher.encrypt(trimmed)
        }
        prefs.edit().putString(KEY_NOTION_WEBHOOK, persisted).apply()
    }

    fun updateObsidianVaultPath(path: String) {
        val trimmed = path.trim().ifEmpty { DEFAULT_OBSIDIAN_PATH }
        _obsidianVaultPath.value = trimmed
        prefs.edit().putString(KEY_OBSIDIAN_PATH, trimmed).apply()
    }

    fun updateGoogleDocsAccessToken(token: String) {
        val trimmed = token.trim()
        _googleDocsAccessToken.value = trimmed
        val persisted = if (trimmed.isEmpty()) {
            ""
        } else {
            com.example.data.security.SecretCipher.encrypt(trimmed)
        }
        prefs.edit().putString(KEY_GOOGLE_DOCS_TOKEN, persisted).apply()
    }

    companion object {
        private const val PREFS_NAME = "lexicage_plugins_store_v2"
        private const val KEY_INSTALLED_PLUGINS = "installed_plugin_ids_v2"
        private const val KEY_UNPINNED_PLUGINS = "unpinned_plugin_ids_v2"
        private const val KEY_STORIE_DEFAULT_SEEDED_V2 = "storie_default_seeded_v2"
        private const val KEY_NOTION_WEBHOOK = "notion_webhook_url"
        private const val KEY_OBSIDIAN_PATH = "obsidian_vault_path"
        private const val KEY_GOOGLE_DOCS_TOKEN = "google_docs_oauth_token"
        private const val DEFAULT_OBSIDIAN_PATH = "/LexiCage_Vault/Lemmas/"

        const val PLUGIN_STORIE_STUDIO = "storie"
        const val PLUGIN_FLASHCARDS = "flashcards_3plus2"
        const val PLUGIN_VOCABOLARIO = "vocabolario"
        const val PLUGIN_IMITAZIONE = "imitazione"
        const val PLUGIN_DIALOGHI = "dialoghi"
        const val PLUGIN_ANKI_NOTION = "connector_anki_notion"
        const val PLUGIN_ITALIAN_READER = "reader_italian_news"
        const val PLUGIN_OBSIDIAN_VAULT = "connector_obsidian_vault"
        const val PLUGIN_LYRIC_SYNC = "study_lyric_sync"
        const val PLUGIN_SOCRATIC_CAGE = "study_socratic_cage"
        const val PLUGIN_GRADED_STORY = "study_graded_story_gen"
        const val PLUGIN_SHADOWING_LAB = "study_shadowing_lab"
        const val PLUGIN_GOOGLE_DOCS = "connector_google_docs"

        val DEFAULT_CATALOG: List<PluginDescriptor> = listOf(
            PluginDescriptor(
                id = PLUGIN_STORIE_STUDIO,
                namePt = "Histórias & Filosofia Bilíngue (Estúdio IA)",
                shortBadgePt = "Leitura & IA",
                descriptionPt = "Leia clássicos da literatura/filosofia ou cole/importe seus próprios textos. A IA analisa o texto, divide em parágrafos, cria tradução em espelho parágrafo por parágrafo e extrai palavras-chave com fonética e áudio.",
                iconGlyph = "🏛️",
                category = PluginCategory.STUDY_TOOL,
                version = "2.0.0",
                sizeKb = 560,
                permissions = setOf(
                    PluginPermission.READ_LEXICON,
                    PluginPermission.MUTATE_3PLUS2_STAGE,
                    PluginPermission.AUDIO_PLAYBACK,
                    PluginPermission.NETWORK_WEBHOOK,
                    PluginPermission.LOCAL_STORAGE_SAF
                ),
                installState = InstallState.INSTALLED,
                lifecycleState = PluginLifecycleState.INSTALLED,
                downloadProgress = 1.0f,
                isPinnedToTopBar = true,
                isCuratedItalianOnly = true
            ),
            PluginDescriptor(
                id = PLUGIN_FLASHCARDS,
                namePt = "Flashcards Inteligentes FSRS",
                shortBadgePt = "FSRS-4.5",
                descriptionPt = "Repetição espaçada com algoritmo FSRS-4.5 (estabilidade, dificuldade, retrievability), 6 modos de estudo (Normal, Reverso, Contexto, Escuta, Escrita e Sobrevivência 5s) e avaliação em 4 graus.",
                iconGlyph = "🗂️",
                category = PluginCategory.STUDY_TOOL,
                version = "4.5.0",
                sizeKb = 460,
                permissions = setOf(
                    PluginPermission.READ_LEXICON,
                    PluginPermission.MUTATE_3PLUS2_STAGE,
                    PluginPermission.AUDIO_PLAYBACK
                )
            ),
            PluginDescriptor(
                id = PLUGIN_VOCABOLARIO,
                namePt = "Dicionário & Explorador Lexical",
                shortBadgePt = "Vocabolario",
                descriptionPt = "Explorador lexical do vocabulário extraído dos seus textos: busca bidirecional, filtros por nível/favoritos/difíceis, distribuição Pareto 80/20 e auto-teste ocultando termo ou tradução.",
                iconGlyph = "📖",
                category = PluginCategory.STUDY_TOOL,
                version = "3.0.0",
                sizeKb = 520,
                permissions = setOf(
                    PluginPermission.READ_LEXICON,
                    PluginPermission.AUDIO_PLAYBACK
                )
            ),
            PluginDescriptor(
                id = PLUGIN_IMITAZIONE,
                namePt = "Sombra & Imitação de Pronúncia",
                shortBadgePt = "Imitazione",
                descriptionPt = "Treino fonético ativo com frases curadas em italiano, áudio de referência, gravação por reconhecimento de voz, pontuação de correspondência (0–100%), IPA e XP por sessão.",
                iconGlyph = "🎙️",
                category = PluginCategory.AUDIO_IMMERSION,
                version = "2.4.0",
                sizeKb = 490,
                permissions = setOf(
                    PluginPermission.READ_LEXICON,
                    PluginPermission.AUDIO_PLAYBACK,
                    PluginPermission.AUDIO_MIC
                ),
                isCuratedItalianOnly = true
            ),
            PluginDescriptor(
                id = PLUGIN_DIALOGHI,
                namePt = "Diálogos Contextuais Interativos",
                shortBadgePt = "Dialoghi",
                descriptionPt = "Diálogos situacionais montados offline a partir dos lemas do seu vocabulário, com revelação turno a turno, áudio por fala, tradução opcional e desafios de múltipla escolha.",
                iconGlyph = "💬",
                category = PluginCategory.STUDY_TOOL,
                version = "2.0.0",
                sizeKb = 440,
                permissions = setOf(
                    PluginPermission.READ_LEXICON,
                    PluginPermission.AUDIO_PLAYBACK
                )
            ),
            PluginDescriptor(
                id = PLUGIN_ANKI_NOTION,
                namePt = "Conector Anki & Notion",
                shortBadgePt = "Anki & Notion",
                descriptionPt = "Exportação de baralhos .tsv para AnkiDroid com filtros SRS e integração resiliente com Webhook Notion com retry automático.",
                iconGlyph = "🔗",
                category = PluginCategory.CONNECTOR,
                version = "3.0.0",
                sizeKb = 310,
                permissions = setOf(
                    PluginPermission.READ_LEXICON,
                    PluginPermission.NETWORK_WEBHOOK,
                    PluginPermission.LOCAL_STORAGE_SAF
                )
            ),
            PluginDescriptor(
                id = PLUGIN_ITALIAN_READER,
                namePt = "Leitor de Artigos Curados",
                shortBadgePt = "Leitor Curado",
                descriptionPt = "Leitura de artigos curados em italiano com áudio integrado e captura em 1 toque de até 10 palavras novas do texto para o seu léxico com enriquecimento automático.",
                iconGlyph = "📰",
                category = PluginCategory.STUDY_TOOL,
                version = "1.4.0",
                sizeKb = 580,
                permissions = setOf(
                    PluginPermission.READ_LEXICON,
                    PluginPermission.MUTATE_3PLUS2_STAGE,
                    PluginPermission.AUDIO_PLAYBACK
                ),
                isCuratedItalianOnly = true
            ),
            PluginDescriptor(
                id = PLUGIN_OBSIDIAN_VAULT,
                namePt = "Sincronizador Obsidian Vault",
                shortBadgePt = "Obsidian Vault",
                descriptionPt = "Sincronização incremental atômica via Storage Access Framework (SAF) com frontmatter YAML, backlinks [[Lema]] e proteção de notas manuais.",
                iconGlyph = "💎",
                category = PluginCategory.CONNECTOR,
                version = "2.0.0",
                sizeKb = 350,
                permissions = setOf(
                    PluginPermission.READ_LEXICON,
                    PluginPermission.LOCAL_STORAGE_SAF
                )
            ),
            PluginDescriptor(
                id = PLUGIN_LYRIC_SYNC,
                namePt = "Karaokê & Sincronizador Lírico",
                shortBadgePt = "Lyrics Sync",
                descriptionPt = "Player real com sincronia palavra a palavra, suporte a .LRC e JSON word_timestamps, modo Cloze e captura 1-toque para SRS.",
                iconGlyph = "🎵",
                category = PluginCategory.AUDIO_IMMERSION,
                version = "2.0.0",
                sizeKb = 640,
                permissions = setOf(
                    PluginPermission.READ_LEXICON,
                    PluginPermission.MUTATE_3PLUS2_STAGE,
                    PluginPermission.AUDIO_PLAYBACK
                )
            ),
            PluginDescriptor(
                id = PLUGIN_SOCRATIC_CAGE,
                namePt = "Roleplay Socrático (Gaiola Estrita)",
                shortBadgePt = "Roleplay Gaiola",
                descriptionPt = "Diálogo situacional guiado por IA (com fallback offline) que prioriza seus lemas em estudo, exibe a cobertura atingida na sessão e registra revisão FSRS quando você usa palavras-alvo.",
                iconGlyph = "🏛️",
                category = PluginCategory.STUDY_TOOL,
                version = "1.8.0",
                sizeKb = 510,
                permissions = setOf(
                    PluginPermission.READ_LEXICON,
                    PluginPermission.MUTATE_3PLUS2_STAGE,
                    PluginPermission.AUDIO_PLAYBACK
                )
            ),
            PluginDescriptor(
                id = PLUGIN_GRADED_STORY,
                namePt = "Contos Graduados (Pareto Storyteller)",
                shortBadgePt = "Contos Pareto",
                descriptionPt = "Gera microcontos bilíngues de 3 frases costurando até 5 palavras pedidas no chat ou de menor retenção/maior dificuldade no seu léxico, com áudio e fallback offline.",
                iconGlyph = "📖",
                category = PluginCategory.STUDY_TOOL,
                version = "1.2.0",
                sizeKb = 470,
                permissions = setOf(
                    PluginPermission.READ_LEXICON,
                    PluginPermission.AUDIO_PLAYBACK
                )
            ),
            PluginDescriptor(
                id = PLUGIN_SHADOWING_LAB,
                namePt = "Laboratório de Prosódia & Shadowing",
                shortBadgePt = "Shadowing Lab",
                descriptionPt = "Laboratório curado de pares mínimos e geminação em italiano com áudio de referência, onda acústica em tempo real (RMS) e avaliação imediata de pronúncia.",
                iconGlyph = "🎙️",
                category = PluginCategory.AUDIO_IMMERSION,
                version = "1.1.0",
                sizeKb = 530,
                permissions = setOf(
                    PluginPermission.READ_LEXICON,
                    PluginPermission.MUTATE_3PLUS2_STAGE,
                    PluginPermission.AUDIO_PLAYBACK,
                    PluginPermission.AUDIO_MIC
                ),
                isCuratedItalianOnly = true
            ),
            PluginDescriptor(
                id = PLUGIN_GOOGLE_DOCS,
                namePt = "Conector Google Docs (API v1)",
                shortBadgePt = "Google Docs",
                descriptionPt = "Importe textos (incluindo múltiplas abas) do Google Docs direto para o Léxico/FTS4 e exporte seu vocabulário formatado via OAuth 2.0 (escopo drive.file).",
                iconGlyph = "📄",
                category = PluginCategory.CONNECTOR,
                version = "1.0.0",
                sizeKb = 240,
                permissions = setOf(
                    PluginPermission.READ_LEXICON,
                    PluginPermission.NETWORK_WEBHOOK
                ),
                status = PluginStatus.EXPERIMENTAL,
                isExperimental = true
            )
        )

        val catalogById: Map<String, PluginDescriptor> = DEFAULT_CATALOG.associateBy { it.id }

        @Volatile
        private var INSTANCE: PluginRegistry? = null

        fun getInstance(context: Context): PluginRegistry {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PluginRegistry(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
