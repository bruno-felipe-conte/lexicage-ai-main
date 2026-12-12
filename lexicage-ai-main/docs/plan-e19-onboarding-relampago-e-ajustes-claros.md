# Plano de Engenharia — Etapa 19 (E19 / Onda UX-4): Onboarding Relâmpago (60s) & Hierarquia Clara em Ajustes

> **Etapa:** E19 · **Fase:** P (`/plan`) · **Data:** 23/11/2026  
> **Pré-requisito:** Etapa 18 fechada (`e18-fechada`)  
> **ADR Vinculado:** [ADR 0018](adr/0018-onboarding-relampago-60s-e-hierarquia-ajustes.md)  
> **Status:** ⏳ Aguardando aprovação explícita (`"aprovado"`) antes de qualquer código (`/build`).

---

## 1. Problema & Objetivo (Onda UX-4 — Última Onda da Consultoria)

1. **Primeira abertura vazia (`lemmas.isEmpty()`):** o `LexiEmptyState` atual lista 3 botões genéricos sem guiar o novo aluno na jornada de 60 segundos (*escolher ritmo → escolher texto curto pronto ou colar texto → ir direto ao primeiro turno no Tutor IA*).
2. **Hierarquia plana em `AjustesScreen`:** as 5 sub-abas (`Idiomas Globais`, `IA & Modelos`, `Aparência`, `Conexões`, `Dados & Retenção`) misturam preferências cotidianas do aluno com configurações técnicas avançadas (chaves BYOK, Ollama, LiteRT-LM, servidor local) no mesmo peso visual.

**Meta da E19:**
- Aprimorar o estado inicial vazio (`lemmas.isEmpty()`) com o **Onboarding Relâmpago Inline** (`QuickStartOnboardingCard` em `LexicoScreen.kt`, **sem modal bloqueante** que quebre testes E2E existentes!):
  - Passo visual claro em 1 tela: escolha rápida de meta diária (`3 / 5 / 10`), botão primário `"Começar com texto curto (30s)"` (`onLoadSampleDocument`) + `"Colar Texto para Aprender"` (preservando o texto exato usado pelos testes E2E!) + `"Importar Documento"`.
  - Totalmente não-bloqueante: o aluno pode tocar em qualquer aba do `BottomDock` a qualquer momento.
- Adicionar em `AjustesScreen.kt` uma **separação visual clara entre Preferências do Aluno e Avançado** (via badges/descrições de nível e agrupamento limpo no cabeçalho da sub-aba ativa, preservando **100% dos `testTag`s e rótulos das 5 sub-abas**).

---

## 2. Arquitetura & Fluxo

```mermaid
flowchart LR
    EMPTY["LexicoScreen (lemmas.isEmpty())"]
    ONB["QuickStartOnboardingCard\n(Inline · Não-bloqueante · 60s)"]
    GOAL["Escolha rápida de Meta\n(Leve 3 · Equilibrada 5 · Imersiva 10)"]
    ACT1["1 toque: Texto curto pronto\n(onLoadSampleDocument)"]
    ACT2["Colar Texto para Aprender\n(ImportTextDialog preservado)"]
    HERO["DailyJourneyHeroCard\n-> 1º Turno no Tutor IA"]

    EMPTY --> ONB --> GOAL --> ACT1 & ACT2 --> HERO
```

### Contratos & Regras de Design (`AGENTS.md`)
- **Zero quebra de testes E2E:** mantém os textos exatos `"Colar Texto para Aprender"` e `I18n.t("load_sample_doc")` / `I18n.t("import_doc")`, sem modal fullscreen bloqueando `tab_button_*`.
- **Tokens & Acessibilidade:** `LexiSurfaceCard`, `LexiActionButton`, `LexiPillBadge`, `theme.colors.*`, `LocalLexiTokens.current`, `heightIn(min = 48.dp)`, 6 temas, `PT`/`IT`.
- **Novos `testTag`s aditivos:** `quick_start_onboarding_card`, `onboarding_goal_chip_*`, `ajustes_section_tier_badge`.
- **Migrations de banco Room:** 0 migrations.

---

## 3. Requisitos & Matriz de Rastreabilidade

| ID | Requisito | Critério de Aceite Verificável | Teste Alvo |
| :--- | :--- | :--- | :--- |
| **RF-32** | Onboarding Relâmpago Inline (60s) no estado vazio do `LexicoScreen` | Exibe `quick_start_onboarding_card` com escolha de meta (`3/5/10`) + ações de 1 toque preservando `"Colar Texto para Aprender"` e navegação livre nas 5 abas. | `OnboardingAndSettingsTierE19Test` + `MainActivityRealWorldJourneyE2ETest` |
| **RF-33** | Classificação clara **Preferências** vs. **Avançado (IA & Rede)** em `AjustesScreen` | Função pura `AjustesTabTier.tierFor(tabIndex)` classifica abas `0, 2, 4` como *Preferências do Aluno* e `1, 3` como *Avançado (IA & Conexões)* exibindo badge `ajustes_section_tier_badge` sem alterar `testTag`s existentes. | `OnboardingAndSettingsTierE19Test` |
| **RNF-14** | Conformidade Liquid Glass + Regressão E16–E18 | `scripts/check_design.sh` = 0 violações; suítes E16–E19 + `MainActivityRealWorldJourneyE2ETest` = **BUILD SUCCESSFUL**. | Regressão completa |

---

## 4. Decomposição em Tarefas (≤ 1 commit cada)

1. **T1 — `QuickStartOnboardingCard` inline em `LexicoScreen.kt` + wiring de `onUpdateDailyWordGoal` em `MainActivity.kt`:** substitui o empty state genérico por uma jornada guiada de 60s com escolha de meta + 1 toque para texto exemplo / colar texto.
2. **T2 — Classificador `AjustesTabTier` + badge de camada em `AjustesScreen.kt`:** distingue visualmente *Preferências do Aluno* de *Configurações Avançadas (IA & Rede)* sem mover nem quebrar nenhum controle/tag existente.
3. **T3 — Testes `OnboardingAndSettingsTierE19Test.kt` + `/check`:** testa `AjustesTabTier`, renderização do `QuickStartOnboardingCard` (estado vazio) + `scripts/check_design.sh` + regressão E16–E18 (sem compilar APK).
