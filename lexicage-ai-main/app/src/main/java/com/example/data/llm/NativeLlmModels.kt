package com.example.data.llm

import androidx.compose.runtime.Immutable

@Immutable
data class NativeLlmModelSpec(
    val id: String,
    val displayName: String,
    val shortBadge: String,
    val categoryTag: String,
    val sizeLabel: String,
    val estimatedBytes: Long,
    val ramRequirementLabel: String,
    val speedLabel: String,
    val multilingualFocus: String,
    val description: String,
    val hfRepoId: String,
    val defaultFileName: String,
    val fallbackDirectUrl: String,
    val isGated: Boolean,
    val licenseUrl: String,
    /** Quantização GGUF sugerida ao importar este modelo (ADR 0058): Q4_0 é a mais rápida em ARM. */
    val recommendedGgufQuantization: String = RECOMMENDED_GGUF_QUANTIZATION
) {
    companion object {
        /** Q4_0 usa kernels ARM otimizados (repack NEON/i8mm) no llama.cpp; Q4_K_M fica como alternativa. */
        const val RECOMMENDED_GGUF_QUANTIZATION = "Q4_0"
        const val ALTERNATIVE_GGUF_QUANTIZATION = "Q4_K_M"

        /** Texto curto (pt-BR) para dicas de importação de `.gguf`. */
        const val GGUF_QUANTIZATION_HINT = "Prefira Q4_0 (mais rápido em ARM) ou Q4_K_M."

        /** `true` se o nome do arquivo indica a quantização recomendada (Q4_0). */
        fun isRecommendedGgufQuantization(fileName: String?): Boolean {
            val normalized = fileName?.uppercase()?.replace('-', '_') ?: return false
            return Regex("""(^|[^A-Z0-9])Q4_0([^A-Z0-9_]|$)""").containsMatchIn(normalized)
        }

        val CATALOG: List<NativeLlmModelSpec> = listOf(
            NativeLlmModelSpec(
                id = "gemma-3-1b-it",
                displayName = "Gemma 3 1B-IT",
                shortBadge = "Google AI Edge • Requer Token HF",
                categoryTag = "Leve (.litertlm)",
                sizeLabel = "~530 MB",
                estimatedBytes = 555_000_000L,
                ramRequirementLabel = "4 GB+ RAM",
                speedLabel = "⚡ 30–52 tok/s (GPU/NPU)",
                multilingualFocus = "Equilibrado para múltiplos idiomas de estudo e português brasileiro",
                description = "Equilíbrio ideal entre leveza e velocidade. Baixo consumo de RAM e ótima fluidez para chat, revisão rápida e extração morfológica local.",
                hfRepoId = "litert-community/Gemma3-1B-IT",
                defaultFileName = "Gemma3-1B-IT_multi-prefill-seq_q4_ekv2048.litertlm",
                fallbackDirectUrl = "https://huggingface.co/litert-community/Gemma3-1B-IT/resolve/main/Gemma3-1B-IT_multi-prefill-seq_q4_ekv2048.litertlm",
                isGated = true,
                licenseUrl = "https://huggingface.co/litert-community/Gemma3-1B-IT"
            ),
            NativeLlmModelSpec(
                id = "qwen3-1.7b",
                displayName = "Qwen3-1.7B",
                shortBadge = "Download Direto • .litertlm / .gguf",
                categoryTag = "Aberto (Sem Token)",
                sizeLabel = "~1,1 GB",
                estimatedBytes = 1_150_000_000L,
                ramRequirementLabel = "6 GB+ RAM",
                speedLabel = "⚡ 18–32 tok/s (GPU/NPU)",
                multilingualFocus = "Excelente nos Top 10 idiomas globais (incl. Mandarim, Árabe, Hindi, Russo)",
                description = "Baixe em .litertlm sem token Hugging Face ou importe qualquer arquivo .gguf via motor nativo llama.cpp " +
                    "(recomendado: Q4_0, mais rápido em ARM; alternativa: Q4_K_M).",
                hfRepoId = "litert-community/Qwen3-1.7B",
                defaultFileName = "Qwen3_1.7B.litertlm",
                fallbackDirectUrl = "https://huggingface.co/litert-community/Qwen3-1.7B/resolve/main/Qwen3_1.7B.litertlm",
                isGated = false,
                licenseUrl = "https://huggingface.co/litert-community/Qwen3-1.7B"
            )
        )

        fun findById(id: String?): NativeLlmModelSpec? {
            if (id == null) return null
            return CATALOG.firstOrNull { it.id == id }
        }
    }
}

/** Estado do pré-aquecimento do motor on-device (P3 / ADR 0058). */
enum class NativeWarmupState {
    /** Nenhum warmup feito para o modelo ativo. */
    IDLE,

    /** Carregando o modelo / processando o prompt fixo: UI mostra "Preparando modelo...". */
    PREPARING,

    /** Modelo carregado e aquecido: o próximo envio não paga a carga. */
    READY,

    /** Warmup falhou; a geração normal tentará carregar de novo. */
    FAILED
}

@Immutable
sealed class NativeModelInstallState {
    data object NotInstalled : NativeModelInstallState()

    @Immutable
    data class Downloading(
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val statusLabel: String
    ) : NativeModelInstallState()

    @Immutable
    data class Installed(
        val filePath: String,
        val fileSizeBytes: Long
    ) : NativeModelInstallState()

    @Immutable
    data class Error(
        val message: String,
        val requiresAuthToken: Boolean = false
    ) : NativeModelInstallState()
}
