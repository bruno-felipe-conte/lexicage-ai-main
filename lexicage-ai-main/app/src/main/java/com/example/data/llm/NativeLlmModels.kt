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
    val licenseUrl: String
) {
    companion object {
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
                description = "Baixe em .litertlm sem token Hugging Face ou importe qualquer arquivo .gguf via motor nativo llama.cpp.",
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
