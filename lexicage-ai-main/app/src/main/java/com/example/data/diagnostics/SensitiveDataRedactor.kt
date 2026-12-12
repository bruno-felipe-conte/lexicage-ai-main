package com.example.data.diagnostics

/**
 * Sanitizador central de logs e diagnósticos para garantir que nenhuma chave de API,
 * token Bearer ou credencial vaze na memória do AppErrorReporter, em disco ou
 * ao copiar relatórios para a área de transferência (Constituição Seção 1.6 e 5).
 */
object SensitiveDataRedactor {

    private val GEMINI_KEY_REGEX = Regex("""AIza[0-9A-Za-z\-_]{12,}""")
    private val GEMINI_OAUTH_TOKEN_REGEX = Regex("""AQ\.[0-9A-Za-z\-_]{16,}""")
    private val OPENAI_KEY_REGEX = Regex("""sk-[A-Za-z0-9\-_]{12,}""")
    private val OPENCODE_KEY_REGEX = Regex("""oc_sk_[A-Za-z0-9\-_]{12,}""")
    private val GROQ_KEY_REGEX = Regex("""gsk_[A-Za-z0-9\-_]{12,}""")
    private val HF_TOKEN_REGEX = Regex("""hf_[A-Za-z0-9]{12,}""")
    private val XAI_KEY_REGEX = Regex("""xai-[A-Za-z0-9\-_]{12,}""")
    private val PPLX_KEY_REGEX = Regex("""pplx-[A-Za-z0-9\-_]{12,}""")
    private val GOOGLE_OAUTH_REGEX = Regex("""ya29\.[0-9A-Za-z\-_.]{16,}""")
    private val BEARER_TOKEN_REGEX = Regex("""(?i)(Bearer\s+)[A-Za-z0-9\-._~+/]+=*""")
    private val HEADER_OR_QUERY_KEY_REGEX = Regex(
        """(?i)((?:x-goog-api-key|authorization|api[_-]?key|secret|token|key)\s*[:=]\s*["']?)[^"'\s&,;}\]]+"""
    )

    fun redact(input: String?): String {
        if (input.isNullOrEmpty()) return ""
        return input
            .replace(GEMINI_KEY_REGEX, "AIza[REDACTED]")
            .replace(GEMINI_OAUTH_TOKEN_REGEX, "AQ.[REDACTED]")
            .replace(OPENCODE_KEY_REGEX, "oc_sk_[REDACTED]")
            .replace(OPENAI_KEY_REGEX, "sk-[REDACTED]")
            .replace(GROQ_KEY_REGEX, "gsk_[REDACTED]")
            .replace(HF_TOKEN_REGEX, "hf_[REDACTED]")
            .replace(XAI_KEY_REGEX, "xai-[REDACTED]")
            .replace(PPLX_KEY_REGEX, "pplx-[REDACTED]")
            .replace(GOOGLE_OAUTH_REGEX, "ya29.[REDACTED]")
            .replace(BEARER_TOKEN_REGEX, "$1[REDACTED]")
            .replace(HEADER_OR_QUERY_KEY_REGEX, "$1[REDACTED]")
    }

    fun redactMap(metadata: Map<String, String>): Map<String, String> {
        if (metadata.isEmpty()) return emptyMap()
        return metadata.mapValues { (key, value) ->
            val lowerKey = key.lowercase()
            if (lowerKey.contains("key") || lowerKey.contains("token") || lowerKey.contains("secret") || lowerKey.contains("auth")) {
                "[REDACTED]"
            } else {
                redact(value)
            }
        }
    }
}
