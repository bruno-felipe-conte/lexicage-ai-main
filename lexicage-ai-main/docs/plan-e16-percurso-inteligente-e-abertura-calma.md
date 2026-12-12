# Plano de Engenharia — Etapa 16 (E16 / Onda UX-1): Percurso Inteligente, Abertura Calma & Limpeza da TopBar

> **Etapa:** E16 · **Fase:** P (`/plan`) · **Data:** 23/11/2026  
> **Pré-requisito:** Etapa 15 fechada (`e15-fechada` · `v1.7.0`) + Consultoria UX/Retenção aprovada  
> **ADR Vinculado:** [ADR 0015](adr/0015-percurso-inteligente-e-divulgacao-progressiva-na-abertura.md)  
> **Status:** ⏳ Aguardando aprovação explícita (`"aprovado"`) antes de qualquer código (`/build`).

---

## 1. Problema & Objetivo (Onda UX-1 da Consultoria)

Na abertura atual do LexiCage AI (`LexicoScreen` + `LexiTopBar`):
1. **Sobrecarga na primeira dobra:** o usuário encontra simultaneamente barra de atalhos de plugins na TopBar (duplicando a aba `Plugins` do BottomDock), seletor `Lista & Pareto / Palácio da Memória`, gráfico de evolução, 5 filtros, busca e botões de importação — sem saber qual é a **1 ação certa para hoje**.
2. **TTFA alto (Time to First Action):** falta uma recomendação clara de 1 toque que conecte **Revisão → Conversa IA → Captura de Texto** dentro do loop real de aquisição.

**Meta da E16:**
- Criar o motor puro e testável `DailyJourneyRecommender` (`@Immutable`) que determina **1 único "Próximo Passo"** contextual com tempo estimado (`REVIEW_DUE` → `PRACTICE_IN_CHAT` → `CAPTURE_FIRST_TEXT`), além de uma ação secundária de retomada ("Continuar de onde parou").
- Promover o **Card Hero "Seu Próximo Passo"** (Liquid Glass / Atelier Editorial, `min = 48dp`, 6 temas) no topo da abertura (`LexicoScreen`) com **divulgação progressiva**: o gráfico de evolução fica recolhido por padrão em um controle expandível (`"Ver evolução lexical"`), liberando a primeira dobra.
- Remover a duplicidade visual da faixa de plugins na `LexiTopBar` por padrão (`showPinnedPluginsRow: Boolean = false`), devolvendo ~40dp de área útil de leitura em todas as telas **sem remover nem renomear nenhum `testTag` existente** (`tab_button_lexico`, `tab_button_conversa`, `tab_button_escrita`, `tab_button_ajustes`, `tab_button_plugins`).

---

## 2. Arquitetura & Fluxo do Percurso Inteligente

```mermaid
flowchart TD
    STATE["Estado Real (BaseViewModel)\nlemmas, dailySlots, learnedWordsCount,\nactiveDocumentName, messagesCount"]
    REC["DailyJourneyRecommender.recommend()\n(Motor Puro @Immutable)"]

    STATE --> REC
    REC -->|"1. Sem lemas ativos"| A1["CAPTURE_FIRST_TEXT\n'Capturar 3 palavras (~1 min)'\n-> ImportTextDialog / Exemplo"]
    REC -->|"2. Há dailySlots pendentes"| A2["REVIEW_DUE\n'Consolidar N palavras (~2 min)'\n-> Filtro Daily 5 / Revisão"]
    REC -->|"3. Revisões em dia"| A3["PRACTICE_IN_CHAT\n'Usar <lema> em conversa (~3 min)'\n-> onPracticeWordInChat(lema)"]

    A1 & A2 & A3 --> CARD["DailyJourneyHeroCard\n(Topo do LexicoScreen · 1 toque)"]
    CARD -->|"Botão primário (>=48dp)"| ACTION["Execução Imediata\n(TTFA < 5s)"]
    CARD -.->|"Botão secundário discreto"| RESUME["Continuar de onde parou\n(Documento ativo / Conversa)"]
```

### Contratos & Regras de Design (`AGENTS.md`)
- **Estabilidade Compose:** `DailyJourneyRecommendation` e `JourneyActionType` anotados com `@androidx.compose.runtime.Immutable`.
- **Tokens & Acessibilidade:** cores apenas via `theme.colors.*`; raios e espaços via `LocalLexiTokens.current`; componentes reutilizados (`LexiSurfaceCard`, `LexiActionButton`, `LexiPillBadge`); todo botão/chip com `heightIn(min = 48.dp)`; suporte total aos 6 temas dinâmicos e i18n (`PT` e `IT`).
- **Preservação de `testTag`s:** nenhum `testTag` existente em `LexicoScreen`, `LexiTopBar` ou `BottomDock` será removido ou renomeado. Novos tags aditivos: `daily_journey_hero_card`, `daily_journey_primary_cta`, `toggle_evolution_chart_btn`.
- **Migrations de banco Room:** 0 migrations (100% computado em memória sobre os fluxos existentes).
- **Slot previsto:** o `DailyJourneyHeroCard` declara espaço limpo no cabeçalho para receber o indicador de **Ritmo Semanal (4/7 dias)** na **Onda UX-3 (`E18`)**.

---

## 3. Threat Model (STRIDE) & Mitigações

| Ameaça (STRIDE) | Fronteira | Mitigação |
| :--- | :--- | :--- |
| **Tampering / UI Spoofing** | Nome do documento ativo exibido no card de retomada | Sanitização via `maxLines = 1` + `TextOverflow.Ellipsis` (sem renderização HTML/Markdown). |
| **Denial of Service (Recomposição excessiva)** | Lista grande de `lemmas` recalculando recomendação a cada frame | `DailyJourneyRecommender.recommend(...)` chamado dentro de `remember(lemmas, dailySlots, learnedWordsCount, activeDocumentName)` e modelos `@Immutable`. |

---

## 4. Requisitos & Matriz de Rastreabilidade

| ID | Requisito | Critério de Aceite Verificável | Teste Alvo |
| :--- | :--- | :--- | :--- |
| **RF-25** | Motor `DailyJourneyRecommender` contextual e determinístico | Retorna `CAPTURE_FIRST_TEXT` quando lista vazia; `REVIEW_DUE` quando há pendentes em `dailySlots`; `PRACTICE_IN_CHAT` quando revisões do dia estão concluídas, escolhendo um lema prioritário. | `DailyJourneyRecommenderE16Test` |
| **RF-26** | Card Hero "Seu Próximo Passo" + divulgação progressiva na abertura | `daily_journey_hero_card` e `daily_journey_primary_cta` (altura `≥ 48dp`) renderizados no topo do `LexicoScreen`; gráfico de evolução recolhido por padrão e expansível via `toggle_evolution_chart_btn`. | `DailyJourneyRecommenderE16Test` + `AccessibilityAndThemesE2ETest` |
| **RNF-12** | Limpeza da TopBar sem regressão de `testTag`s nem Design System | `LexiTopBar` oculta faixa duplicada de plugins por padrão (`showPinnedPluginsRow = false`); `scripts/check_design.sh` = 0 violações; `MainActivityAndTabsEndToEndTest` e `MainActivityRealWorldJourneyE2ETest` 100% verdes. | Regressão E2E + `check_design.sh` |

---

## 5. Decomposição em Tarefas (≤ 1 commit cada)

1. **T1 — Motor Puro `DailyJourneyRecommender.kt`:**
   - Criar `JourneyActionType`, `@Immutable data class DailyJourneyRecommendation` e `object DailyJourneyRecommender` com suporte completo a `AppLanguage.PT` e `AppLanguage.IT`.
2. **T2 — Card Hero Liquid Glass + Divulgação Progressiva em `LexicoScreen.kt`:**
   - Renderizar `DailyJourneyHeroCard` no topo do `LexicoScreen` conectado às ações reais (`onPracticeWordInChat`, filtro `DAILY_5`, abertura do `ImportTextDialog`).
   - Recolher `LexicalCageEvolutionChart` atrás de um toggle acessível (`heightIn(min = 48.dp)`, `testTag("toggle_evolution_chart_btn")`).
3. **T3 — Limpeza da `LexiTopBar.kt` + Wiring em `MainActivity.kt`:**
   - Adicionar `showPinnedPluginsRow: Boolean = false` em `LexiTopBar` para remover a duplicidade visual com a aba `Plugins` do BottomDock, mantendo compatibilidade total com chamadas existentes.
   - Passar `activeDocumentName` e `learnedWordsCount` para `LexicoScreen` em `MainActivity.kt` (com defaults seguros na assinatura de `LexicoScreen`).
4. **T4 — Testes `DailyJourneyRecommenderE16Test.kt` + Verificação (`/check`):**
   - Testes unitários do motor `DailyJourneyRecommender` (3 estados + i18n PT/IT) + validação de `scripts/check_design.sh` + testes E2E (`MainActivityAndTabsEndToEndTest`, `MainActivityRealWorldJourneyE2ETest`) e regressão.
