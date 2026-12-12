package com.example.ui.ajustes

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.saveable.Saver
import com.example.ui.AdvancedSettingsSection

/**
 * Rota de navegação interna de Ajustes (P14 / análise UX §4.1).
 *
 * Substitui o par "booleano de tela cheia + nome da seção" por uma rota explícita com pilha
 * implícita ([parent]): `Advanced -> Category de origem -> Home -> (sai de Ajustes)`.
 * Serializável em [StateSaver] (String) para `rememberSaveable(stateSaver = SettingsRoute.StateSaver)`.
 */
@Immutable
sealed interface SettingsRoute {

    /** Raiz de Ajustes (lista de categorias). */
    data object Home : SettingsRoute

    /** Sub-tela de uma categoria. */
    data class Category(val category: SettingsCategory) : SettingsRoute

    /**
     * Tela cheia "Avançado" aberta numa [section]. [returnTo] é a categoria de origem para onde
     * o Voltar retorna (ex.: Voz -> "voz avançada" -> Voltar volta para Voz).
     */
    data class Advanced(
        val section: AdvancedSettingsSection,
        val returnTo: SettingsCategory? = null
    ) : SettingsRoute

    companion object {
        private const val HOME = "home"
        private const val CATEGORY_PREFIX = "category:"
        private const val ADVANCED_PREFIX = "advanced:"

        /** Codifica a rota num texto estável (persistível em Bundle). */
        fun encode(route: SettingsRoute): String = when (route) {
            Home -> HOME
            is Category -> CATEGORY_PREFIX + route.category.name
            is Advanced -> ADVANCED_PREFIX + route.section.name + (route.returnTo?.let { "|" + it.name } ?: "")
        }

        /** Decodifica [encode]; valores desconhecidos/corrompidos caem em [Home]. */
        fun decode(raw: String?): SettingsRoute {
            if (raw.isNullOrBlank()) return Home
            return when {
                raw.startsWith(CATEGORY_PREFIX) -> {
                    val name = raw.removePrefix(CATEGORY_PREFIX)
                    runCatching { Category(SettingsCategory.valueOf(name)) }.getOrDefault(Home)
                }
                raw.startsWith(ADVANCED_PREFIX) -> {
                    val body = raw.removePrefix(ADVANCED_PREFIX)
                    val sectionName = body.substringBefore('|')
                    val returnName = body.substringAfter('|', missingDelimiterValue = "")
                    val section = runCatching { AdvancedSettingsSection.valueOf(sectionName) }.getOrNull()
                        ?: return Home
                    val returnTo = returnName.takeIf { it.isNotBlank() }?.let { name ->
                        runCatching { SettingsCategory.valueOf(name) }.getOrNull()
                    }
                    Advanced(section = section, returnTo = returnTo)
                }
                else -> Home
            }
        }

        /** Saver para `rememberSaveable(stateSaver = SettingsRoute.StateSaver) { mutableStateOf(...) }`. */
        val StateSaver: Saver<SettingsRoute, String> = Saver(
            save = { route -> encode(route) },
            restore = { raw -> decode(raw) }
        )
    }
}

/** Rota anterior na pilha implícita de Ajustes; `null` = sair de Ajustes. */
fun SettingsRoute.parent(): SettingsRoute? = when (this) {
    SettingsRoute.Home -> null
    is SettingsRoute.Category -> SettingsRoute.Home
    is SettingsRoute.Advanced -> returnTo?.let { SettingsRoute.Category(it) } ?: SettingsRoute.Home
}

/** `true` quando a rota exibe a tela cheia "Avançado" (sem top bar/dock do app). */
val SettingsRoute.isAdvancedFullscreen: Boolean
    get() = this is SettingsRoute.Advanced

/**
 * Categoria de Ajustes à qual cada seção avançada pertence (destino do Voltar quando a tela
 * avançada foi aberta sem origem explícita).
 */
fun AdvancedSettingsSection.originCategory(): SettingsCategory = when (this) {
    AdvancedSettingsSection.AI_PROVIDERS -> SettingsCategory.AI_TUTOR
    AdvancedSettingsSection.OFFLINE_MODELS -> SettingsCategory.AI_TUTOR
    AdvancedSettingsSection.DATA_DIAGNOSTICS -> SettingsCategory.DATA
    AdvancedSettingsSection.VOICE -> SettingsCategory.VOICE_AUDIO
}
