package com.example.data.privacy

import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider

/**
 * S2 (relatório 2026-12-12 / LGPD art. 6, 9 e 18 / MASVS-PRIVACY-1,3): fonte única dos textos de
 * privacidade exibidos no app e da URL pública da política.
 *
 * A URL abaixo é um PLACEHOLDER: o usuário precisa hospedar `docs/privacy-policy.md` (GitHub Pages,
 * site próprio…) e trocar [PRIVACY_POLICY_URL] antes de enviar para a Play Store.
 */
object PrivacyNotice {
    const val PRIVACY_POLICY_URL = "https://example.com/lexicage/privacidade" // TODO(usuário): URL real

    /** Resumo exibido em Ajustes › Dados › Privacidade. */
    const val SUMMARY_PT =
        "O LexiCage AI guarda seus textos, vocabulário e conversas apenas neste aparelho. " +
            "Quando você usa um tutor em nuvem (Gemini, OpenRouter, Groq ou outra API compatível), " +
            "o texto da conversa, trechos do documento ativo, a lista de palavras em estudo e, no OCR de " +
            "caligrafia, a imagem do traçado são enviados ao provedor que você configurou com a sua própria chave. " +
            "Downloads de modelos usam Hugging Face/GitHub; voz online usa o serviço de TTS configurado; " +
            "conectores (Notion, Google Docs, Obsidian, Anki) só enviam dados quando você aciona a sincronização. " +
            "O diagnóstico Clarity (Microsoft) fica desligado por padrão. " +
            "Você pode exportar ou apagar tudo em Ajustes › Dados."

    /** Aviso curto mostrado ao lado do seletor de provedor quando um provedor em nuvem está ativo. */
    const val CLOUD_INLINE_PT =
        "Com este provedor, suas mensagens, trechos do documento ativo e palavras em estudo são enviados " +
            "para os servidores do provedor usando a sua chave. Para 100% offline, escolha “Nativo Offline”."

    fun isCloudProvider(config: LLMConfig?): Boolean {
        val provider = config?.provider ?: return false
        return when (provider) {
            LLMProvider.GEMINI, LLMProvider.CUSTOM_API -> true
            LLMProvider.OLLAMA -> !isLoopbackUrl(config.ollamaBaseUrl)
            else -> false
        }
    }

    private fun isLoopbackUrl(url: String): Boolean {
        val host = url.removePrefix("http://").removePrefix("https://").substringBefore('/').substringBefore(':')
        return host.isBlank() || host == "localhost" || host == "127.0.0.1" || host == "10.0.2.2"
    }
}
