package com.example.ui

/**
 * Destinos de primeiro nível da navegação (análise UX §4.2): Conversa (home), Biblioteca
 * (Léxico | Escrita | Revisão diária) e Você (progresso, idiomas, IA, voz, aparência, ferramentas).
 *
 * Ponte com a API legada de abas por índice ([BaseViewModel.setActiveTab]) enquanto a
 * MainActivity/dock ainda usam índices:
 * - 0 Léxico, 2 Escrita            -> [BIBLIOTECA]
 * - 1 Conversa                    -> [CONVERSA]
 * - 3 Ajustes, 4 Loja de plugins  -> [VOCE]
 *
 * @property tabIndex aba legada "principal" do destino.
 */
enum class AppDestination(val tabIndex: Int) {
    CONVERSA(1),
    BIBLIOTECA(0),
    VOCE(3);

    companion object {
        const val TAB_LEXICO = 0
        const val TAB_CONVERSA = 1
        const val TAB_ESCRITA = 2
        const val TAB_AJUSTES = 3
        const val TAB_PLUGINS = 4

        /** Destino ao qual uma aba legada pertence; índices desconhecidos caem em [CONVERSA]. */
        fun fromTabIndex(tabIndex: Int): AppDestination = when (tabIndex) {
            TAB_LEXICO, TAB_ESCRITA -> BIBLIOTECA
            TAB_CONVERSA -> CONVERSA
            TAB_AJUSTES, TAB_PLUGINS -> VOCE
            else -> CONVERSA
        }

        /** Todas as abas legadas pertencentes a [destination]. */
        fun tabIndicesOf(destination: AppDestination): Set<Int> = when (destination) {
            CONVERSA -> setOf(TAB_CONVERSA)
            BIBLIOTECA -> setOf(TAB_LEXICO, TAB_ESCRITA)
            VOCE -> setOf(TAB_AJUSTES, TAB_PLUGINS)
        }

        /**
         * Aba legada a ativar ao navegar para [destination]:
         * - se a aba atual já pertence ao destino, preserva a sub-aba (ex.: Escrita dentro da Biblioteca);
         * - se há uma categoria de Ajustes a abrir, força a aba de Ajustes;
         * - caso contrário, usa a aba principal do destino.
         */
        fun resolveTabIndex(
            currentTabIndex: Int,
            destination: AppDestination,
            hasSettingsCategory: Boolean = false
        ): Int {
            if (destination == VOCE && hasSettingsCategory) return TAB_AJUSTES
            if (currentTabIndex in tabIndicesOf(destination)) return currentTabIndex
            return destination.tabIndex
        }
    }
}
