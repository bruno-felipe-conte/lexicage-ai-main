package com.example.speech

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.example.data.cache.CachedLemmaItem
import com.example.data.cache.LemmaCacheManager
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.util.Locale

class VoiceToTextLemmaService(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val cacheManager = LemmaCacheManager.getInstance(context)
    private val llmManager by lazy { LLMManager(context) }

    private var speechRecognizer: SpeechRecognizer? = null
    private var extractionJob: Job? = null

    init {
        LLMManager.bindContext(context)
    }

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _transcript = MutableStateFlow("")
    val transcript: StateFlow<String> = _transcript.asStateFlow()

    private val _isProcessingLemmas = MutableStateFlow(false)
    val isProcessingLemmas: StateFlow<Boolean> = _isProcessingLemmas.asStateFlow()

    private val _extractedLemmas = MutableStateFlow<List<CachedLemmaItem>>(emptyList())
    val extractedLemmas: StateFlow<List<CachedLemmaItem>> = _extractedLemmas.asStateFlow()

    private val _statusMessage = MutableStateFlow("Pronto para gravação de voz")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _soundLevel = MutableStateFlow(0f)
    val soundLevel: StateFlow<Float> = _soundLevel.asStateFlow()

    private fun initSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _statusMessage.value = "Reconhecimento de voz não suportado neste dispositivo"
            return
        }
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _statusMessage.value = "Ouvindo... Fale com clareza"
            }

            override fun onBeginningOfSpeech() {
                _statusMessage.value = "Gravando fala..."
            }

            override fun onRmsChanged(rmsdB: Float) {
                _soundLevel.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                _statusMessage.value = "Processando áudio gravado..."
                _isRecording.value = false
            }

            override fun onError(error: Int) {
                _isRecording.value = false
                _statusMessage.value = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Erro de gravação de áudio"
                    SpeechRecognizer.ERROR_CLIENT -> "Erro no cliente de fala"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permissão de microfone negada"
                    SpeechRecognizer.ERROR_NETWORK -> "Erro de conexão de rede"
                    SpeechRecognizer.ERROR_NO_MATCH -> "Nenhuma fala reconhecida"
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Tempo esgotado sem fala"
                    else -> "Erro no reconhecimento de voz ($error)"
                }
            }

            override fun onResults(results: Bundle?) {
                _isRecording.value = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull().orEmpty()
                if (text.isNotBlank()) {
                    _transcript.value = text
                    _statusMessage.value = "Texto reconhecido: \"${text.take(40)}...\""
                } else {
                    _statusMessage.value = "Nenhuma palavra identificada."
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val partial = matches?.firstOrNull().orEmpty()
                if (partial.isNotBlank()) {
                    _transcript.value = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        speechRecognizer = recognizer
    }

    fun startRecording(languageCode: String = "") {
        if (_isRecording.value) return
        val resolvedLang = com.example.core.language.LanguageCatalog.normalizeToBcp47(languageCode)
            ?: com.example.core.language.StudyLanguageSettings.getInstance(context).getTargetLanguageSync()
        if (resolvedLang == null) {
            _isRecording.value = false
            _statusMessage.value = "Escolha o idioma de estudo nos Ajustes antes de iniciar o ditado."
            return
        }
        val hasMicPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMicPermission) {
            _isRecording.value = false
            _statusMessage.value = "Permissão de microfone necessária para gravação de voz."
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _isRecording.value = false
            _statusMessage.value = "Reconhecimento de voz não suportado neste dispositivo."
            return
        }

        if (speechRecognizer == null) {
            initSpeechRecognizer()
        }
        val recognizer = speechRecognizer
        if (recognizer == null) {
            _isRecording.value = false
            _statusMessage.value = "Serviço de reconhecimento de voz indisponível."
            return
        }

        _transcript.value = ""
        _isRecording.value = true
        _statusMessage.value = "Iniciando captura de voz..."

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, resolvedLang)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }

        try {
            recognizer.startListening(intent)
        } catch (e: Exception) {
            _isRecording.value = false
            _statusMessage.value = "Falha ao iniciar gravador: ${e.localizedMessage ?: "erro desconhecido"}"
            try {
                recognizer.destroy()
            } catch (_: Exception) {
            }
            speechRecognizer = null
        }
    }

    fun stopRecording() {
        if (!_isRecording.value) return
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
        _isRecording.value = false
    }

    fun extractLemmas(
        text: String,
        languageCode: String,
        llmConfig: LLMConfig,
        onComplete: (List<CachedLemmaItem>) -> Unit = {}
    ) {
        if (text.isBlank()) {
            _statusMessage.value = "Texto vazio para extração."
            return
        }
        if (extractionJob?.isActive == true || _isProcessingLemmas.value) {
            return
        }

        extractionJob = scope.launch {
            _isProcessingLemmas.value = true
            try {
                _statusMessage.value = "Verificando cache Room..."

                val cached = cacheManager.getCachedLemmas(text, languageCode)
                if (!cached.isNullOrEmpty()) {
                    _extractedLemmas.value = cached
                    _statusMessage.value = "Lemas recuperados do cache Room (${cached.size} lemas, latência ~0ms)"
                    _isProcessingLemmas.value = false
                    onComplete(cached)
                    return@launch
                }

                val extractionPrompt = """
                    Você é um motor NLP morfológico rigoroso para o idioma '$languageCode'.
                    Analise o seguinte texto ditado por voz e extraia os lemas canônicos de todas as palavras com significado léxico (substantivos, verbos no infinitivo, adjetivos, advérbios).
                    Ignore pontuações soltas e números.

                    Retorne EXCLUSIVAMENTE um array JSON com o seguinte formato, sem formatação markdown:
                    [
                      {"lemma": "lema_no_infinitivo_ou_singular", "pos": "VERB|NOUN|ADJ|ADV", "translation": "tradução em português", "count": 1}
                    ]

                    Texto:
                    "$text"
                """.trimIndent()

                _statusMessage.value = "Analisando morfologia com ${llmConfig.provider.name}..."
                val llmRes = llmManager.generateFreeformPrompt(
                    systemInstruction = "Você é um extrator morfológico JSON rigoroso.",
                    userPrompt = extractionPrompt,
                    config = llmConfig,
                    temperature = 0.1,
                    maxTokens = 900
                )

                val parsedFromLlm = llmRes.getOrNull()?.let { (rawText, _) ->
                    parseLemmasJson(rawText)
                }.orEmpty()

                if (parsedFromLlm.isNotEmpty()) {
                    val label = llmRes.getOrNull()?.second ?: llmConfig.provider.name
                    cacheManager.putCachedLemmas(text, languageCode, parsedFromLlm)
                    _extractedLemmas.value = parsedFromLlm
                    _statusMessage.value = "Extração $label concluída (${parsedFromLlm.size} lemas salvos no Room)"
                    _isProcessingLemmas.value = false
                    onComplete(parsedFromLlm)
                } else {
                    val fallbackList = extractLocalFallback(text)
                    cacheManager.putCachedLemmas(text, languageCode, fallbackList)
                    _extractedLemmas.value = fallbackList
                    _statusMessage.value = "Lematização heurística local concluída (${fallbackList.size} lemas)"
                    _isProcessingLemmas.value = false
                    onComplete(fallbackList)
                }
            } catch (t: Throwable) {
                android.util.Log.e("VoiceToTextLemmaService", "Erro na extração de lemas: ${t.message}", t)
                val fallbackList = extractLocalFallback(text)
                _extractedLemmas.value = fallbackList
                _isProcessingLemmas.value = false
                onComplete(fallbackList)
            } finally {
                _isProcessingLemmas.value = false
            }
        }
    }

    private fun parseLemmasJson(json: String): List<CachedLemmaItem> {
        val list = mutableListOf<CachedLemmaItem>()
        try {
            val cleanJson = json.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val array = JSONArray(cleanJson)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val lemma = obj.optString("lemma").trim().lowercase(Locale.ROOT)
                if (lemma.isNotEmpty()) {
                    val pos = obj.optString("pos", "NOUN")
                    val translation = obj.optString("translation", "")
                    val count = obj.optInt("count", 1)
                    list.add(CachedLemmaItem(lemma = lemma, pos = pos, translation = translation, count = count))
                }
            }
        } catch (_: Exception) {
        }
        return list
    }

    private fun extractLocalFallback(text: String): List<CachedLemmaItem> {
        val words = text.lowercase(Locale.ROOT)
            .split(Regex("[^\\p{L}]+"))
            .filter { it.length > 2 }
        val frequencyMap = words.groupingBy { it }.eachCount()
        return frequencyMap.map { (word, count) ->
            val pos = if (
                word.endsWith("are") || word.endsWith("ere") || word.endsWith("ire") ||
                word.endsWith("ar") || word.endsWith("er") || word.endsWith("ir")
            ) {
                "VERB"
            } else {
                "NOUN"
            }
            CachedLemmaItem(lemma = word, pos = pos, translation = "", count = count)
        }
    }

    fun destroy() {
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }
}
