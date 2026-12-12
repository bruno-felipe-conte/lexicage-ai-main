package com.example.ui

/**
 * Etapa atual do envio de um turno do chat, exposta por [BaseViewModel.generationPhase]
 * para o indicador de geração da Conversa (análise UX/LLM, P# "GenerationPhase + botão Parar").
 *
 * - [IDLE]: nenhuma geração em andamento.
 * - [LOADING_MODEL]: o modelo on-device está sendo carregado na memória (warmup ou 1º uso).
 * - [BUILDING_CONTEXT]: montando o ContextPack (histórico, documentos, vocabulário).
 * - [PREFILL]: o modelo on-device está processando o prompt, antes do 1º token.
 * - [STREAMING]: tokens da resposta chegando.
 * - [FALLBACK_CLOUD]: o modelo local falhou e o turno está sendo atendido pela nuvem
 *   (permanece até o fim do turno, inclusive durante o streaming da nuvem).
 */
enum class GenerationPhase {
    IDLE,
    LOADING_MODEL,
    BUILDING_CONTEXT,
    PREFILL,
    STREAMING,
    FALLBACK_CLOUD;

    val isActive: Boolean get() = this != IDLE

    /**
     * Chave I18n sugerida para o rótulo da etapa (ex.: "Preparando modelo..." para
     * [LOADING_MODEL]). `null` em [IDLE].
     */
    val i18nKey: String?
        get() = when (this) {
            IDLE -> null
            LOADING_MODEL -> "generation_phase_loading_model"
            BUILDING_CONTEXT -> "generation_phase_building_context"
            PREFILL -> "generation_phase_prefill"
            STREAMING -> "generation_phase_streaming"
            FALLBACK_CLOUD -> "generation_phase_fallback_cloud"
        }

    companion object {
        /** Aproximação usada para estimar tokens a partir de caracteres (≈ 4 chars/token). */
        const val CHARS_PER_TOKEN_ESTIMATE = 4f

        /** Janela mínima de medição antes de reportar tok/s (evita picos no 1º chunk). */
        const val MIN_TPS_WINDOW_MS = 300L

        /**
         * Estima tokens/segundo a partir dos caracteres gerados desde o 1º token e do tempo
         * decorrido. Retorna `null` se a janela for curta demais ou não houver texto novo.
         */
        fun estimateTokensPerSecond(generatedChars: Int, elapsedMs: Long): Float? {
            if (elapsedMs < MIN_TPS_WINDOW_MS || generatedChars <= 0) return null
            val tokens = generatedChars / CHARS_PER_TOKEN_ESTIMATE
            val tps = tokens * 1000f / elapsedMs.toFloat()
            return if (tps.isFinite() && tps > 0f) tps else null
        }

        /**
         * Próxima etapa a partir dos sinais do motor on-device ([com.example.data.llm.NativeLlmManager]
         * `isPreparingModel` / `isRunningInference`). Etapas posteriores ao 1º token
         * ([STREAMING], [FALLBACK_CLOUD]) e [IDLE] nunca regridem por esses sinais.
         *
         * @param sawNativeInference se a inferência local já esteve ativa neste turno.
         * @param fallbackPossible se há fallback para nuvem com streaming neste turno.
         */
        fun resolveNativePhase(
            current: GenerationPhase,
            isPreparingModel: Boolean,
            isRunningInference: Boolean,
            sawNativeInference: Boolean,
            fallbackPossible: Boolean
        ): GenerationPhase {
            if (current == IDLE || current == STREAMING || current == FALLBACK_CLOUD) return current
            return when {
                isPreparingModel -> LOADING_MODEL
                isRunningInference -> PREFILL
                // A inferência local terminou sem nenhum token: o FallbackChain segue para a nuvem.
                sawNativeInference && fallbackPossible -> FALLBACK_CLOUD
                // Warmup terminou antes de a inferência começar: o contexto ainda está sendo montado.
                current == LOADING_MODEL && !sawNativeInference -> BUILDING_CONTEXT
                else -> current
            }
        }
    }
}
