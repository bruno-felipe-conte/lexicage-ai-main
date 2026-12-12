package com.example.data.diagnostics

import androidx.compose.runtime.Immutable

enum class ErrorSeverity(val labelPt: String) {
    WARN("Aviso"),
    ERROR("Erro"),
    FATAL("Crash Fatal")
}

enum class ErrorDomain(val labelPt: String, val shortCode: String) {
    LLM_CLOUD("IA em Nuvem / API", "LLM"),
    LLM_ON_DEVICE("IA Local / GGUF / LiteRT", "NATIVE"),
    SPEECH_AUDIO("Voz / Microfone / TTS", "SPEECH"),
    OCR_WRITING("Caligrafia / OCR / Escrita", "OCR"),
    STORAGE_SECURITY("Banco / PDF / Criptografia", "STORAGE"),
    PLUGIN_WORKSPACE("Plugins / Conectores", "PLUGIN"),
    CRASH_UNCAUGHT("Crash Não Tratado", "CRASH")
}

@Immutable
data class DiagnosticEvent(
    val id: String,
    val timestampMs: Long,
    val timestampIso: String,
    val severity: ErrorSeverity,
    val domain: ErrorDomain,
    val code: String,
    val operation: String,
    val userMessage: String,
    val technicalMessage: String,
    val exceptionClass: String,
    val rootCauseMessage: String,
    val stackTraceSnippet: String,
    val metadata: Map<String, String> = emptyMap()
) {
    fun formatSummaryLine(): String = "[$code] $operation — ${userMessage.ifBlank { technicalMessage }}"

    fun formatDetailedBlock(): String = buildString {
        appendLine("Código: $code (${severity.labelPt} • ${domain.labelPt})")
        appendLine("Horário: $timestampIso")
        appendLine("Operação: $operation")
        if (userMessage.isNotBlank()) {
            appendLine("Mensagem: $userMessage")
        }
        appendLine("Exceção: $exceptionClass: $technicalMessage")
        if (rootCauseMessage.isNotBlank() && rootCauseMessage != technicalMessage) {
            appendLine("Causa-Raiz: $rootCauseMessage")
        }
        if (metadata.isNotEmpty()) {
            appendLine("Contexto: ${metadata.entries.joinToString(", ") { "${it.key}=${it.value}" }}")
        }
        if (stackTraceSnippet.isNotBlank()) {
            appendLine("Stacktrace:")
            appendLine(stackTraceSnippet)
        }
    }
}
