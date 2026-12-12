# ADR 0029 — Hierarquia Visual por Objeto de Foco Único & Escala Calma

- **Status:** Aceito e Implementado (Etapa 38 `E38` — `e38-fechada`)
- **Data:** 27/11/2026
- **Decisores:** Equipe LexiCage AI
- **Complementa:** [ADR 0007](0007-atelier-editorial-ancorado.md) e [ADR 0028](0028-ajustes-basicos-e-modo-avancado-foco-total.md)

## Contexto

Com a simplificação dos Ajustes concluída na `e37-fechada`, o restante do aplicativo ainda apresentava excesso de peso cromático e vertical no cromo ao redor do conteúdo:
1. A barra global (`LexiTopBar`) exibia documento, botão `+ Conteúdo` e barra de cobertura Pareto em **todas** as 5 abas, mesmo onde a métrica de cobertura textual não é o foco (Conversa, Escrita, Ajustes, Plugins).
2. O `LexiGlassBottomDock` usava uma pílula `accentSoft` preenchida e altura extra, competindo com o conteúdo da tela.
3. Os controles secundários (chips, segmentos e cabeçalho de 2 linhas com 5 caixas de `48dp` na `ConversaScreen`) adotavam a mesma altura visual (`>= 48dp`) e bordas fortes dos botões primários, achatando a hierarquia e roubando espaço da viewport.

## Decisão

1. **Tokens de Escala Visual Calma × Hitbox Invisível (`RF-70`):** adicionar em `LexiDesignTokens.kt` os tokens `visualChipHeight = 32.dp`, `visualSecondaryControlHeight = 36.dp`, `visualPrimaryCtaHeight = 42.dp` e `dockVisualHeight = 48.dp`, mantendo `touchTargetMin = 48.dp`. Todo controle visualmente compactado é envolvido em um container clicável externo (portador do `.testTag` e `.bouncingClickable`) com `heightIn(min = tokens.touchTargetMin)` ($\ge 48\,\text{dp}$), preservando WCAG 2.2 AA e os testes de toque.
2. **Hierarquia 1-Protagonista (`RF-68`):** introduzir `ActionEmphasis` (`PRIMARY`, `SECONDARY`, `GHOST`) em `LexiActionButton`, limitando cada dobra a no máximo 1 CTA preenchido com `accent` e rebaixando ações de apoio a `SECONDARY`/`GHOST`.
3. **`LexiTopBar` Contextual (`RF-69`):** introduzir `TopBarMode` (`FULL` apenas na aba **Léxico**; `COMPACT` silenciosa nas abas **Conversa, Escrita, Ajustes, Plugins**; `HIDDEN` no Modo Avançado em Foco Total).
4. **`LexiGlassBottomDock` Silencioso (`RF-71`):** remover a pílula de fundo `accentSoft` e substituir por indicador hairline editorial de `2dp` no topo da aba ativa + ícone/rótulo nítidos, preservando `tab_button_*` com hitbox $\ge 48\,\text{dp}$.
5. **Cabeçalhos Secundários Compactos (`RF-72`):** condensar as 2 linhas de 5 caixas da `ConversaScreen` em 1 faixa fina silenciosa (`chat_compact_header_bar`), tornar o cabeçalho de `WritingLabScreen` e `PluginStoreScreen` mais enxuto e aplicar os tokens de escala calma também aos chips de `AjustesScreen`.

## Consequências

- **Positivas:** mais espaço útil para diálogo, vocabulário, caligrafia e catálogo; cromo silencioso e hierarquia clara; 100% dos `testTag`s e alvos WCAG 2.2 AA preservados.
- **Trade-offs:** na aba `Conversa` em modo compacto, o botão de sessões e o toggle de áudio assumem formato de ícone compacto (`48dp` hitbox × `32dp` cápsula visual) para caber confortavelmente em `360dp` sem quebrar em 2 linhas.
