package com.example.data.llm

/**
 * Limpeza leve de Markdown para as bolhas do tutor (C2 / relatório 2026-12-12).
 *
 * As bolhas renderizam texto puro em `AnnotatedString`; modelos pequenos emitem `**negrito**`,
 * cercas de código, títulos `#` e marcadores de lista. Esta função remove apenas a sintaxe que
 * não tem representação visual na bolha, preservando o conteúdo e a pontuação do idioma-alvo.
 *
 * Regras (determinísticas, O(n), seguras para snapshots parciais de streaming):
 * - `**x**` / `__x__` → `x` (marcadores removidos, inclusive um `**` sem par no fim do snapshot);
 * - linhas que são só cerca de código (```lang / ~~~) são removidas;
 * - `#{1,6} ` no início da linha é removido;
 * - `* ` / `- ` / `+ ` no início da linha vira `• `;
 * - crases simples são mantidas (podem marcar palavra em destaque).
 */
object MarkdownLite {
    private val fenceLine = Regex("^\\s*(```|~~~)[^\\n]*$", RegexOption.MULTILINE)
    private val heading = Regex("^\\s{0,3}#{1,6}\\s+", RegexOption.MULTILINE)
    // Só `* ` vira marcador: `- ` é travessão de diálogo comum em italiano/espanhol e fica intacto.
    private val bullet = Regex("^(\\s*)\\*\\s+", RegexOption.MULTILINE)
    private val boldMarkers = Regex("\\*\\*|__")

    fun strip(text: String): String {
        if (text.isEmpty()) return text
        if (text.indexOf('*') < 0 && text.indexOf('_') < 0 && text.indexOf('#') < 0 &&
            text.indexOf('`') < 0 && text.indexOf('~') < 0
        ) {
            return text
        }
        var out = text
        if (out.contains("```") || out.contains("~~~")) out = fenceLine.replace(out, "")
        if (out.contains('#')) out = heading.replace(out, "")
        out = bullet.replace(out) { m -> m.groupValues[1] + "• " }
        if (out.contains("**") || out.contains("__")) out = boldMarkers.replace(out, "")
        return out
    }
}
