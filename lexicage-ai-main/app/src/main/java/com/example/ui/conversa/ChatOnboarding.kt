package com.example.ui.conversa

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.example.core.language.LanguageCatalog
import com.example.data.I18n
import com.example.data.llm.LLMProvider
import com.example.data.llm.NativeLlmManager
import com.example.data.llm.NativeLlmModelSpec
import com.example.data.llm.NativeModelInstallState
import com.example.data.tasks.BackgroundTaskCenter
import com.example.model.ThemeConfig
import com.example.ui.BaseViewModel
import com.example.ui.ajustes.SettingsSelectableOptionPill
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiPillBadge
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.components.NativeDownloadTaskReporter
import com.example.ui.components.TopLanguagesSelectorCard
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.math.roundToInt

/** Motor escolhido no passo 3 do onboarding no chat. */
enum class ChatOnboardingEngine { CLOUD, OFFLINE }

/**
 * Resultado do onboarding no chat (P14). Nada é gravado durante os passos: definir o idioma
 * desmonta o onboarding (o estado vazio do chat troca de modo), por isso tudo é aplicado de uma
 * vez no fim via [applyChatOnboardingResult].
 *
 * @param cefrLevel "AUTO", "A1", "A2", "B1", "B2" ou "C1" (mesmos valores de setManualCefrLevel).
 * @param firstMessage mensagem sugerida a enviar; `null` = o aluno prefere escrever.
 */
@Immutable
data class ChatOnboardingResult(
    val languageCode: String,
    val cefrLevel: String,
    val engine: ChatOnboardingEngine,
    val offlineModelId: String? = null,
    val firstMessage: String? = null
)

/** Conteúdo e regras puras do onboarding (testáveis sem Compose). */
object ChatOnboardingContent {

    const val STEP_LANGUAGE = 0
    const val STEP_LEVEL = 1
    const val STEP_ENGINE = 2
    const val STEP_FIRST_MESSAGE = 3

    /** Opções de nível (valor persistido → rótulo pt-BR). */
    val CEFR_OPTIONS: List<Pair<String, String>>
        get() = listOf(
            "A1" to I18n.tOr("onboarding_level_a1", "A1 · Iniciante"),
            "A2" to I18n.tOr("onboarding_level_a2", "A2 · Básico"),
            "B1" to I18n.tOr("onboarding_level_b1", "B1 · Intermediário"),
            "B2" to I18n.tOr("onboarding_level_b2", "B2 · Intermediário+"),
            "C1" to I18n.tOr("onboarding_level_c1", "C1 · Avançado"),
            "AUTO" to I18n.tOr("onboarding_level_auto", "Não sei (detectar)")
        )

    /**
     * Modelo offline sugerido: o primeiro do catálogo que não exige token Hugging Face,
     * para o download funcionar sem configuração extra.
     */
    fun defaultOfflineSpec(): NativeLlmModelSpec? =
        NativeLlmModelSpec.CATALOG.firstOrNull { !it.isGated } ?: NativeLlmModelSpec.CATALOG.firstOrNull()

    /**
     * Tamanho de download legível em pt-BR, a partir do tamanho real do catálogo
     * (ex.: 1_150_000_000 → "~1,1 GB"; 555_000_000 → "~530 MB").
     */
    fun formatDownloadSize(bytes: Long): String {
        if (bytes <= 0L) return "~? MB"
        val gib = bytes / (1024.0 * 1024.0 * 1024.0)
        if (gib >= 1.0) {
            val oneDecimal = (gib * 10.0).roundToInt() / 10.0
            return "~" + String.format(Locale.ROOT, "%.1f", oneDecimal).replace('.', ',') + " GB"
        }
        val mib = bytes / (1024.0 * 1024.0)
        val roundedTo10 = ((mib / 10.0).roundToInt() * 10).coerceAtLeast(10)
        return "~$roundedTo10 MB"
    }

    /** Rótulo do cartão offline: "Offline (baixar ~1,1 GB)". */
    fun offlineOptionTitle(spec: NativeLlmModelSpec?): String =
        if (spec == null) {
            I18n.tOr("onboarding_engine_offline_title", "Offline")
        } else {
            val size = formatDownloadSize(spec.estimatedBytes)
            I18n.formatOr("onboarding_engine_offline_title_with_size", "Offline (baixar $size)", size)
        }

    /** Nome do idioma em pt-BR para exibição. */
    fun languageDisplayName(languageCode: String): String =
        LanguageCatalog.entryOrNull(languageCode)?.displayNamePt ?: languageCode

    /**
     * Primeira mensagem sugerida no idioma estudado, adequada ao nível.
     * Iniciante/AUTO: frase curta e previsível; B1+: frase mais aberta.
     * Idiomas sem frase pronta caem num pedido em pt-BR para o tutor começar.
     */
    fun suggestedFirstMessage(languageCode: String, cefrLevel: String): String {
        val base = languageCode.trim().replace('_', '-').substringBefore('-').lowercase(Locale.ROOT)
        val advanced = cefrLevel.uppercase(Locale.ROOT) in setOf("B1", "B2", "C1", "C2")
        val pair: Pair<String, String>? = when (base) {
            "en" -> "Hi! My name is … I want to practice English. Can you help me?" to
                "Hi! I'd like to practice English by talking about my daily routine. Could you ask me a few questions?"
            "es" -> "¡Hola! Me llamo … Quiero practicar español. ¿Me ayudas?" to
                "¡Hola! Me gustaría practicar español hablando de mi rutina. ¿Me haces algunas preguntas?"
            "fr" -> "Bonjour ! Je m'appelle … Je veux pratiquer le français. Tu peux m'aider ?" to
                "Bonjour ! J'aimerais pratiquer le français en parlant de ma journée. Tu peux me poser quelques questions ?"
            "de" -> "Hallo! Ich heiße … Ich möchte Deutsch üben. Kannst du mir helfen?" to
                "Hallo! Ich möchte Deutsch üben und über meinen Alltag sprechen. Kannst du mir ein paar Fragen stellen?"
            "it" -> "Ciao! Mi chiamo … Voglio praticare l'italiano. Mi aiuti?" to
                "Ciao! Vorrei praticare l'italiano parlando della mia giornata. Mi fai qualche domanda?"
            "pt" -> "Olá! Chamo-me … Quero praticar português europeu. Podes ajudar-me?" to
                "Olá! Gostava de praticar português europeu a falar do meu dia a dia. Podes fazer-me algumas perguntas?"
            "zh" -> "你好！我叫…… 我想练习中文。你能帮我吗？" to
                "你好！我想通过聊聊我的日常生活来练习中文。你可以问我几个问题吗？"
            "ja" -> "こんにちは！…です。日本語を練習したいです。手伝ってくれますか？" to
                "こんにちは！毎日の生活について話しながら日本語を練習したいです。いくつか質問してくれますか？"
            "ko" -> "안녕하세요! 저는 …입니다. 한국어를 연습하고 싶어요. 도와주실래요?" to
                "안녕하세요! 제 일상에 대해 이야기하면서 한국어를 연습하고 싶어요. 몇 가지 질문해 주실래요?"
            "ru" -> "Привет! Меня зовут … Я хочу практиковать русский. Поможешь?" to
                "Привет! Я хочу практиковать русский, рассказывая о своём дне. Задашь мне несколько вопросов?"
            "ar" -> "مرحبًا! اسمي … أريد أن أتدرّب على العربية. هل تساعدني؟" to
                "مرحبًا! أريد أن أتدرّب على العربية بالحديث عن يومي. هل يمكنك أن تسألني بعض الأسئلة؟"
            "hi" -> "नमस्ते! मेरा नाम … है। मैं हिंदी का अभ्यास करना चाहता हूँ। क्या आप मदद करेंगे?" to
                "नमस्ते! मैं अपनी दिनचर्या के बारे में बात करके हिंदी का अभ्यास करना चाहता हूँ। क्या आप मुझसे कुछ सवाल पूछेंगे?"
            "bn" -> "নমস্কার! আমার নাম … আমি বাংলা অনুশীলন করতে চাই। আপনি কি সাহায্য করবেন?" to
                "নমস্কার! আমি আমার দৈনন্দিন জীবন নিয়ে কথা বলে বাংলা অনুশীলন করতে চাই। আমাকে কয়েকটি প্রশ্ন করবেন?"
            "ur" -> "السلام علیکم! میرا نام … ہے۔ میں اردو کی مشق کرنا چاہتا ہوں۔ کیا آپ مدد کریں گے؟" to
                "السلام علیکم! میں اپنے روزمرہ کے بارے میں بات کر کے اردو کی مشق کرنا چاہتا ہوں۔ کیا آپ مجھ سے کچھ سوال پوچھیں گے؟"
            else -> null
        }
        if (pair != null) return if (advanced) pair.second else pair.first
        val name = languageDisplayName(languageCode)
        return I18n.formatOr(
            "onboarding_first_message_generic",
            "Oi! Quero começar a praticar $name. Pode me cumprimentar e fazer uma pergunta simples?",
            name
        )
    }
}

/**
 * Onboarding dentro do chat quando nenhum idioma está ativo (P14) — substitui o redirecionamento
 * para Ajustes. Três passos (idioma → nível → motor nuvem/offline) e, no fim, a primeira
 * mensagem sugerida. Nenhuma escolha é gravada até [onComplete].
 *
 * Gancho (ConversaScreen/ChatEmptyState, fora deste arquivo):
 * `ChatOnboarding(theme, onComplete = onCompleteOnboarding)` no lugar de `TargetLanguageEmptyState`
 * e, na MainActivity, `viewModel.applyChatOnboardingResult(r) { text -> viewModel.sendMessage(text) { … } }`.
 *
 * @param initialLanguageCode idioma pré-selecionado (ex.: o último usado), opcional.
 * @param isCloudConfigured se já existe chave/provedor de nuvem; só muda o texto de apoio.
 * @param scrollable `false` quando o host já rola (evita rolagem aninhada).
 */
@Composable
fun ChatOnboarding(
    theme: ThemeConfig,
    onComplete: (ChatOnboardingResult) -> Unit,
    modifier: Modifier = Modifier,
    initialLanguageCode: String? = null,
    isCloudConfigured: Boolean = true,
    scrollable: Boolean = true,
    taskCenter: BackgroundTaskCenter = BackgroundTaskCenter.global,
    /** N1: abre Ajustes › IA e Modelos para colar a chave quando a nuvem ainda não está configurada. */
    onOpenAiSettings: (() -> Unit)? = null
) {
    val tokens = LocalLexiTokens.current
    val colors = theme.colors
    val context = LocalContext.current
    val nativeManager = remember(context) { NativeLlmManager.getInstance(context) }
    val installStates by nativeManager.installStates.collectAsState()
    val offlineSpec = remember { ChatOnboardingContent.defaultOfflineSpec() }
    val offlineState = offlineSpec?.let { installStates[it.id] } ?: NativeModelInstallState.NotInstalled

    var step by rememberSaveable { mutableIntStateOf(ChatOnboardingContent.STEP_LANGUAGE) }
    var languageCode by rememberSaveable { mutableStateOf(initialLanguageCode) }
    var cefrLevel by rememberSaveable { mutableStateOf<String?>(null) }
    var engineName by rememberSaveable { mutableStateOf<String?>(null) }
    val engine = engineName?.let { name -> ChatOnboardingEngine.entries.firstOrNull { it.name == name } }

    // Mantém o sheet "Tarefas" em dia com o download iniciado aqui (idempotente).
    LaunchedEffect(offlineState, offlineSpec?.id) {
        if (offlineSpec != null) {
            NativeDownloadTaskReporter.sync(taskCenter, nativeManager, offlineSpec.id, offlineState)
        }
    }

    val scrollModifier = if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(scrollModifier)
            .padding(horizontal = tokens.spacingMd, vertical = tokens.spacingSm)
            .testTag("chat_onboarding"),
        verticalArrangement = Arrangement.spacedBy(tokens.spacingMd)
    ) {
        OnboardingHeader(theme = theme, step = step)

        when (step) {
            ChatOnboardingContent.STEP_LANGUAGE -> {
                TopLanguagesSelectorCard(
                    colors = colors,
                    selectedLanguageCode = languageCode.orEmpty(),
                    onSelectLanguage = { lang ->
                        languageCode = lang.code
                        step = ChatOnboardingContent.STEP_LEVEL
                    },
                    apiKey = "",
                    onSaveApiKey = {},
                    onTestApiKey = {},
                    theme = theme,
                    showStatusAndApiKey = false,
                    showCustomLanguage = false,
                    showSelectionToast = false,
                    modifier = Modifier.testTag("chat_onboarding_step_language")
                )
            }

            ChatOnboardingContent.STEP_LEVEL -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_onboarding_step_level"),
                    verticalArrangement = Arrangement.spacedBy(tokens.spacingSm)
                ) {
                    ChatOnboardingContent.CEFR_OPTIONS.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm)
                        ) {
                            rowItems.forEach { (value, label) ->
                                SettingsSelectableOptionPill(
                                    label = label,
                                    selected = cefrLevel == value,
                                    theme = theme,
                                    testTag = "chat_onboarding_level_${value.lowercase(Locale.ROOT)}",
                                    onClick = {
                                        cefrLevel = value
                                        step = ChatOnboardingContent.STEP_ENGINE
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            ChatOnboardingContent.STEP_ENGINE -> {
                EngineStep(
                    theme = theme,
                    selected = engine,
                    isCloudConfigured = isCloudConfigured,
                    offlineSpec = offlineSpec,
                    offlineState = offlineState,
                    onSelectCloud = {
                        engineName = ChatOnboardingEngine.CLOUD.name
                        // N1: nuvem já configurada não precisa de "Continuar" — avança direto.
                        if (isCloudConfigured) step = ChatOnboardingContent.STEP_FIRST_MESSAGE
                    },
                    onConfigureCloudKey = onOpenAiSettings,
                    onSelectOffline = {
                        engineName = ChatOnboardingEngine.OFFLINE.name
                        if (offlineSpec != null &&
                            (offlineState is NativeModelInstallState.NotInstalled ||
                                offlineState is NativeModelInstallState.Error)
                        ) {
                            NativeDownloadTaskReporter.startDownload(taskCenter, nativeManager, offlineSpec)
                        }
                    },
                    onCancelDownload = { offlineSpec?.let { nativeManager.cancelDownload(it.id) } },
                    onRetryDownload = {
                        offlineSpec?.let { NativeDownloadTaskReporter.startDownload(taskCenter, nativeManager, it) }
                    },
                    onContinue = { step = ChatOnboardingContent.STEP_FIRST_MESSAGE },
                    onUseCloudWhileDownloading = {
                        engineName = ChatOnboardingEngine.CLOUD.name
                        step = ChatOnboardingContent.STEP_FIRST_MESSAGE
                    }
                )
            }

            else -> {
                val code = languageCode
                val level = cefrLevel ?: "AUTO"
                if (code == null) {
                    // Estado inconsistente (ex.: restauração parcial): volta ao passo do idioma.
                    LaunchedEffect(Unit) { step = ChatOnboardingContent.STEP_LANGUAGE }
                } else {
                    val chosenEngine = engine ?: ChatOnboardingEngine.CLOUD
                    val message = remember(code, level) {
                        ChatOnboardingContent.suggestedFirstMessage(code, level)
                    }
                    fun buildResult(first: String?) = ChatOnboardingResult(
                        languageCode = code,
                        cefrLevel = level,
                        engine = chosenEngine,
                        offlineModelId = if (chosenEngine == ChatOnboardingEngine.OFFLINE) offlineSpec?.id else null,
                        firstMessage = first
                    )
                    FirstMessageStep(
                        theme = theme,
                        languageName = ChatOnboardingContent.languageDisplayName(code),
                        message = message,
                        onSend = { onComplete(buildResult(message)) },
                        onSkip = { onComplete(buildResult(null)) }
                    )
                }
            }
        }

        if (step > ChatOnboardingContent.STEP_LANGUAGE) {
            LexiActionButton(
                text = I18n.tOr("onboarding_back", "Voltar"),
                onClick = { step = (step - 1).coerceAtLeast(ChatOnboardingContent.STEP_LANGUAGE) },
                theme = theme,
                outlined = true,
                compact = true,
                modifier = Modifier
                    .heightIn(min = tokens.touchTargetMin)
                    .testTag("chat_onboarding_back_btn")
            )
        }
    }
}

@Composable
private fun OnboardingHeader(theme: ThemeConfig, step: Int) {
    val colors = theme.colors
    val (title, subtitle) = when (step) {
        ChatOnboardingContent.STEP_LANGUAGE ->
            I18n.tOr("onboarding_step_language_title", "Qual idioma você quer praticar?") to
                I18n.tOr("onboarding_step_language_subtitle", "Escolha um idioma para começar a conversar agora.")
        ChatOnboardingContent.STEP_LEVEL ->
            I18n.tOr("onboarding_step_level_title", "Qual é o seu nível?") to
                I18n.tOr(
                    "onboarding_step_level_subtitle",
                    "O tutor ajusta vocabulário e correções. Na dúvida, deixe que ele detecte."
                )
        ChatOnboardingContent.STEP_ENGINE ->
            I18n.tOr("onboarding_step_engine_title", "Como o tutor deve responder?") to
                I18n.tOr(
                    "onboarding_step_engine_subtitle",
                    "Nuvem responde na hora. Offline funciona sem internet depois do download."
                )
        else ->
            I18n.tOr("onboarding_step_done_title", "Tudo pronto!") to
                I18n.tOr("onboarding_step_done_subtitle", "Que tal começar com esta mensagem?")
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (step <= ChatOnboardingContent.STEP_ENGINE) {
            LexiPillBadge(
                text = I18n.formatOr("onboarding_step_indicator", "Passo ${step + 1} de 3", step + 1, 3),
                containerColor = colors.accentSoft,
                contentColor = colors.accent,
                modifier = Modifier.testTag("chat_onboarding_step_indicator")
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
    }
}

@Composable
private fun EngineStep(
    theme: ThemeConfig,
    selected: ChatOnboardingEngine?,
    isCloudConfigured: Boolean,
    offlineSpec: NativeLlmModelSpec?,
    offlineState: NativeModelInstallState,
    onSelectCloud: () -> Unit,
    onSelectOffline: () -> Unit,
    onCancelDownload: () -> Unit,
    onRetryDownload: () -> Unit,
    onContinue: () -> Unit,
    onUseCloudWhileDownloading: () -> Unit,
    onConfigureCloudKey: (() -> Unit)? = null
) {
    val tokens = LocalLexiTokens.current
    val colors = theme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_onboarding_step_engine"),
        verticalArrangement = Arrangement.spacedBy(tokens.spacingSm)
    ) {
        EngineOptionCard(
            theme = theme,
            icon = Icons.Filled.Cloud,
            title = I18n.tOr("onboarding_engine_cloud_title", "Nuvem (instantâneo)"),
            subtitle = if (isCloudConfigured) {
                I18n.tOr(
                    "onboarding_engine_cloud_subtitle_configured",
                    "Respostas imediatas usando o provedor em nuvem configurado."
                )
            } else {
                I18n.tOr(
                    "onboarding_engine_cloud_subtitle_unconfigured",
                    "Respostas imediatas. Precisa de uma chave de API gratuita (Gemini, Groq ou OpenRouter)."
                )
            },
            selected = selected == ChatOnboardingEngine.CLOUD,
            testTag = "chat_onboarding_engine_cloud",
            onClick = onSelectCloud
        ) {
            // N1: sem chave, o CTA para configurá-la aparece aqui, antes do erro pós-envio.
            if (selected == ChatOnboardingEngine.CLOUD && !isCloudConfigured && onConfigureCloudKey != null) {
                LexiActionButton(
                    text = I18n.tOr("onboarding_configure_cloud_key", "Configurar chave de API"),
                    onClick = onConfigureCloudKey,
                    theme = theme,
                    outlined = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_onboarding_configure_cloud_key")
                )
            }
        }

        EngineOptionCard(
            theme = theme,
            icon = Icons.Filled.Download,
            title = ChatOnboardingContent.offlineOptionTitle(offlineSpec),
            subtitle = offlineSpec?.let {
                I18n.formatOr(
                    "onboarding_engine_offline_subtitle",
                    "${it.displayName} roda no aparelho, sem internet e sem custo.",
                    it.displayName
                )
            } ?: I18n.tOr("onboarding_engine_offline_unavailable", "Nenhum modelo offline disponível neste aparelho."),
            selected = selected == ChatOnboardingEngine.OFFLINE,
            enabled = offlineSpec != null,
            testTag = "chat_onboarding_engine_offline",
            onClick = onSelectOffline
        ) {
            if (selected == ChatOnboardingEngine.OFFLINE) {
                OfflineDownloadStatus(
                    theme = theme,
                    state = offlineState,
                    onCancel = onCancelDownload,
                    onRetry = onRetryDownload
                )
            }
        }

        val offlineReady = offlineState is NativeModelInstallState.Installed
        // N1: a nuvem sem chave não deixa continuar (o erro apareceria só depois do envio).
        val canContinue = (selected == ChatOnboardingEngine.CLOUD && (isCloudConfigured || onConfigureCloudKey == null)) ||
            (selected == ChatOnboardingEngine.OFFLINE && offlineReady)
        LexiActionButton(
            text = I18n.tOr("onboarding_continue", "Continuar"),
            onClick = onContinue,
            theme = theme,
            enabled = canContinue,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chat_onboarding_engine_continue")
        )
        if (selected == ChatOnboardingEngine.OFFLINE && !offlineReady) {
            Text(
                text = I18n.tOr("onboarding_download_background_hint", "O download continua em segundo plano (veja em Tarefas)."),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            LexiActionButton(
                text = I18n.tOr("onboarding_use_cloud_while_downloading", "Usar nuvem enquanto baixa"),
                onClick = onUseCloudWhileDownloading,
                theme = theme,
                outlined = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chat_onboarding_cloud_while_downloading")
            )
        }
    }
}

@Composable
private fun EngineOptionCard(
    theme: ThemeConfig,
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    extraContent: @Composable () -> Unit = {}
) {
    val tokens = LocalLexiTokens.current
    val colors = theme.colors
    LexiSurfaceCard(
        theme = theme,
        highlighted = selected,
        translucent = true,
        cornerRadius = tokens.radiusMedium,
        contentPadding = 14.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = tokens.touchTargetMin)
                .bouncingClickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
                .testTag(testTag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = if (selected) colors.accent else colors.accentSoft,
                shape = RoundedCornerShape(tokens.radiusSmall)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) colors.background else colors.accent,
                    modifier = Modifier.padding(8.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) colors.textPrimary else colors.textSecondary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
        extraContent()
    }
}

@Composable
private fun OfflineDownloadStatus(
    theme: ThemeConfig,
    state: NativeModelInstallState,
    onCancel: () -> Unit,
    onRetry: () -> Unit
) {
    val tokens = LocalLexiTokens.current
    val colors = theme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = tokens.spacingSm)
            .testTag("chat_onboarding_offline_status"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        when (state) {
            is NativeModelInstallState.Downloading -> {
                if (state.progress > 0f) {
                    LinearProgressIndicator(
                        progress = { state.progress.coerceIn(0f, 1f) },
                        color = colors.accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_onboarding_offline_progress")
                    )
                } else {
                    LinearProgressIndicator(
                        color = colors.accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_onboarding_offline_progress")
                    )
                }
                val sizes = if (state.totalBytes > 0L) {
                    val downloaded = NativeLlmManager.formatBytes(state.downloadedBytes)
                    val total = NativeLlmManager.formatBytes(state.totalBytes)
                    I18n.formatOr("onboarding_download_progress", "$downloaded de $total", downloaded, total)
                } else {
                    state.statusLabel
                }
                Text(
                    text = sizes,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                LexiActionButton(
                    text = I18n.tOr("onboarding_cancel_download", "Cancelar download"),
                    onClick = onCancel,
                    theme = theme,
                    outlined = true,
                    compact = true,
                    modifier = Modifier.testTag("chat_onboarding_offline_cancel")
                )
            }
            is NativeModelInstallState.Installed -> {
                Text(
                    text = I18n.tOr("onboarding_model_ready", "Modelo pronto para usar offline."),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.success
                )
            }
            is NativeModelInstallState.Error -> {
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                LexiActionButton(
                    text = I18n.tOr("onboarding_retry_download", "Tentar de novo"),
                    onClick = onRetry,
                    theme = theme,
                    outlined = true,
                    compact = true,
                    modifier = Modifier.testTag("chat_onboarding_offline_retry")
                )
            }
            NativeModelInstallState.NotInstalled -> {
                Text(
                    text = I18n.tOr("onboarding_download_not_started", "Download não iniciado."),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                LexiActionButton(
                    text = I18n.tOr("onboarding_download_now", "Baixar agora"),
                    onClick = onRetry,
                    theme = theme,
                    outlined = true,
                    compact = true,
                    modifier = Modifier.testTag("chat_onboarding_offline_start")
                )
            }
        }
    }
}

@Composable
private fun FirstMessageStep(
    theme: ThemeConfig,
    languageName: String,
    message: String,
    onSend: () -> Unit,
    onSkip: () -> Unit
) {
    val tokens = LocalLexiTokens.current
    val colors = theme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_onboarding_step_first_message"),
        verticalArrangement = Arrangement.spacedBy(tokens.spacingSm)
    ) {
        Text(
            text = I18n.formatOr("onboarding_first_message_label", "Sua primeira mensagem em $languageName", languageName),
            style = MaterialTheme.typography.labelLarge,
            color = colors.textSecondary
        )
        LexiSurfaceCard(
            theme = theme,
            highlighted = true,
            translucent = true,
            cornerRadius = tokens.radiusMedium,
            contentPadding = 14.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
                modifier = Modifier.testTag("chat_onboarding_first_message_text")
            )
        }
        LexiActionButton(
            text = I18n.tOr("onboarding_send_first_message", "Enviar esta mensagem"),
            onClick = onSend,
            theme = theme,
            icon = Icons.AutoMirrored.Filled.Send,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chat_onboarding_send_first_message")
        )
        LexiActionButton(
            text = I18n.tOr("onboarding_skip_first_message", "Prefiro escrever"),
            onClick = onSkip,
            theme = theme,
            outlined = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chat_onboarding_skip_first_message")
        )
    }
}

/**
 * Aplica o resultado do onboarding no chat: idioma ativo, nível, motor e (opcional) primeira
 * mensagem. Invariantes de LLM preservados: só troca de provedor (nuvem = GEMINI apenas se o atual
 * for NATIVE; offline = NATIVE apenas com o modelo já instalado), sem mexer em fallbacks/tokens.
 *
 * @param sendFirstMessage envio real (ex.: `{ text -> sendMessage(text) { reply -> speak(reply) } }`),
 * chamado depois que o idioma ativo foi gravado (ou após 5s).
 */
fun BaseViewModel.applyChatOnboardingResult(
    result: ChatOnboardingResult,
    sendFirstMessage: (String) -> Unit
) {
    selectActiveStudyLanguage(result.languageCode)
    setManualCefrLevel(result.cefrLevel)
    when (result.engine) {
        ChatOnboardingEngine.CLOUD -> {
            if (llmConfig.value.provider == LLMProvider.NATIVE) {
                updateLlmProvider(LLMProvider.GEMINI)
            }
        }
        ChatOnboardingEngine.OFFLINE -> {
            val modelId = result.offlineModelId
            if (modelId != null) {
                val native = NativeLlmManager.getInstance(getApplication<Application>())
                if (native.installStates.value[modelId] is NativeModelInstallState.Installed) {
                    native.setActiveModelId(modelId)
                    updateLlmProvider(LLMProvider.NATIVE)
                }
            }
        }
    }
    val first = result.firstMessage?.takeIf { it.isNotBlank() } ?: return
    viewModelScope.launch {
        val langReady = withTimeoutOrNull(5_000L) { targetLanguage.first { it != null } } != null
        // N1: sem idioma gravado ou sem provedor configurado, não dispara um envio fadado ao erro.
        if (!langReady) return@launch
        if (!com.example.ui.components.isAiProviderConfigured(llmConfig.value)) return@launch
        sendFirstMessage(first)
    }
}
