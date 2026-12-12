# ADR 0015 — Percurso Inteligente na Abertura, Divulgação Progressiva e Limpeza da `LexiTopBar` (Onda UX-1)

- **Status:** Aceito e Implementado (Etapa 16 — `e16-fechada`)
- **Data:** 23/11/2026
- **Decisores:** Equipe LexiCage AI

## Contexto

A consultoria de UX/UI e Retenção (Etapa 1 aprovada) identificou sobrecarga cognitiva na abertura do aplicativo: a `LexiTopBar` duplica atalhos dos plugins já presentes no `BottomDock` (consumindo ~40dp verticais) e o `LexicoScreen` exibe gráficos, filtros e controles sem indicar qual é a **1 ação mais valiosa para o aluno agora**. Ao mesmo tempo, os testes E2E e a Regra 9 de `AGENTS.md` exigem a preservação integral dos 5 `testTag`s do `BottomDock`.

## Opções Consideradas

1. **Criar uma nova 6ª aba ou substituir as abas do `BottomDock` imediatamente:** quebraria contratos de `testTag`s existentes (`tab_button_lexico`, `tab_button_escrita`, `tab_button_plugins`) e aumentaria o risco de regressão antes de validar o ganho de engajamento.
2. **⭐ Promover o `DailyJourneyHeroCard` (Percurso Inteligente) no topo da abertura + divulgação progressiva do gráfico + ocultar faixa redundante de plugins na `LexiTopBar` por padrão:**
   - Reduz o *Time to First Action* (`TTFA`) para 1 toque (< 5s).
   - Preserva 100% das funcionalidades, dos 12 plugins e de todos os `testTag`s existentes.
   - Prepara o slot de cabeçalho para o Ritmo Semanal (Onda UX-3 / E18).

## Decisão

Adotar a **Opção 2**.

## Consequências

- **Positivas:** abertura visivelmente mais calma e guiada (estilo Apple/Linear/Atelier); ~40dp extras de área útil em todas as telas; 0 quebra de testes ou perda de recursos.
- **Trade-offs:** o gráfico `LexicalCageEvolutionChart` passa a exigir 1 toque para expandir (divulgação progressiva intencional para reduzir ruído na primeira dobra).
