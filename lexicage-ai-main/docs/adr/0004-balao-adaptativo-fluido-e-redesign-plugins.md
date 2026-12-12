# ADR 0004: Balão Adaptativo Fluido e Redesign dos Workspaces de Plugins

## Status
Aprovado

## Contexto
Durante o uso do LexiCage AI na tela de Conversa e nos workspaces de plugins (em especial Diálogos Contextuais e Storie & Filosofia), textos com parágrafos densos, sentenças longas ou termos com fonética IPA apresentavam problemas de corte e overflow visual. Além disso, os plugins necessitavam de uma padronização completa sob a metáfora do **Cilindro Translúcido com Água Dentro (Liquid Glass)** e as diretrizes estabelecidas na [ADR 0003](0003-liquid-glass-dock-e-reformulacao-visual.md).

## Decisão
1. **Componente de Balão Adaptativo Fluido (`LiquidAdaptiveBubble`):**
   - Eliminação de qualquer altura fixa ou paginação artificial que interrompa a leitura contínua de parágrafos.
   - Adoção de `wrapContentHeight()` com rolagem vertical da página.
   - Implementação de auto-scaling progressivo: se o texto ultrapassar 250 caracteres, a tipografia ajusta suavemente de `14.sp` até `12.5.sp` (com `lineHeight` proporcional entre `20.sp` e `17.5.sp`).
   - Aplicação de `overflow-wrap: anywhere` e quebra de palavras para strings IPA e vocabulário composto.
2. **Padrão Cápsula Líquida Unificada nos Plugins:**
   - Todos os workspaces adotam containers com raio `18.dp`, realce luminoso de menisco d'água (`inset 0 1px 1px rgba(255,255,255,...)`), sombras volumétricas suaves e microinterações com `bouncingClickable`.
   - Proibição absoluta de controles de calibração ou bancadas de testes em telas de produção.
3. **Suporte Estrito aos 6 Temas Dinâmicos:**
   - Todos os componentes devem consumir exclusivamente `theme.colors.*` e `LocalLexiTokens.current`.

## Consequências
- **Positivas:** Leitura 100% confortável sem cortes de texto; consistência visual absoluta entre a aba de Conversa e todos os workspaces de plugins; conformidade contínua com `scripts/check_design.sh`.
- **Mitigações:** Controle rigoroso de recomposição Compose via `remember` nas funções de cálculo métrico.
