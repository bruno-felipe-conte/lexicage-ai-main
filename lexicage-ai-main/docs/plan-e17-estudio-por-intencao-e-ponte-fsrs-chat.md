# Plano de Engenharia — Etapa 17 (E17 / Onda UX-2): Hub `Estúdio` por Intenção + Ponte Revisão FSRS → Conversa

> **Etapa:** E17 · **Fase:** P (`/plan`) · **Data:** 23/11/2026  
> **Pré-requisito:** Etapa 16 fechada (`e16-fechada`)  
> **ADR Vinculado:** [ADR 0016](adr/0016-estudio-por-intencao-e-ponte-fsrs-para-conversa.md)  
> **Status:** ⏳ Aguardando aprovação explícita (`"aprovado"`) antes de qualquer código (`/build`).

---

## 1. Problema & Objetivo (Onda UX-2 da Consultoria)

1. **Catálogo plano de 12 plugins (`PluginStoreScreen`):** mesmo com os filtros existentes (`ALL`, `STUDY`, `CONNECTOR`, `AVAILABLE`, `INSTALLED`), os 12 plugins aparecem como uma lista única sem agrupar por **intenção de estudo**, fazendo `Storie`, `Graded Story Gen` e `Italian News Reader` competirem visualmente entre si no mesmo nível.
2. **Ilha de revisão (`FSRSFlashcardsWorkspace`):** ao revisar um flashcard ou concluir a sessão FSRS, não existe uma ponte de 1 toque para levar a palavra recém-revisada diretamente para a produção ativa no **Tutor IA (`Conversa`)**.

**Meta da E17:**
- Criar o classificador puro `@Immutable` `StudyIntentGrouping` que agrupa os 12 plugins em **5 trilhas de intenção** (*Ler & Capturar*, *Memorizar*, *Falar & Ouvir*, *Dialogar & Vocabulário*, *Conectores Externos*) com rótulos `PT`/`IT` e exibição via `LexiSectionHeader` na `PluginStoreScreen` — **preservando 100% dos 12 plugins e todos os `testTag`s existentes** (`plugin_filter_*`, `plugin_tab_*`, `button_open_plugin_*`, `button_install_plugin_*`).
- Criar a ponte **Revisão FSRS → Conversa IA** via `LexiCoreBridge.onPracticeWordInChat: (String) -> Unit = {}` (retrocompatível) ligada em `MainActivity.kt` (fecha o modal do plugin e abre `Conversa` com a palavra pré-carregada) e exposta no `FSRSFlashcardsWorkspace` via botão acessível `fsrs_practice_in_chat_btn` (`heightIn(min = 48.dp)`).

---

## 2. Arquitetura & Fluxo

```mermaid
flowchart LR
    STORE["PluginStoreScreen\n(Filtros preservados + Seções por Intenção)"]
    GROUP["StudyIntentGrouping (@Immutable)\nLer · Memorizar · Falar · Dialogar · Conectores"]
    FSRS["FSRSFlashcardsWorkspace\nBotão 'Praticar no Chat' (>=48dp)"]
    BRIDGE["LexiCoreBridge.onPracticeWordInChat(word)"]
    MAIN["MainActivity\nclosePluginWorkspace() + practiceWordInChat(word)"]
    CHAT["ConversaScreen\n(Palavra pré-carregada no Tutor IA)"]

    GROUP --> STORE
    STORE -->|"abrir Flashcards"| FSRS
    FSRS -->|"1 toque"| BRIDGE --> MAIN --> CHAT
```

### Contratos & Regras de Design (`AGENTS.md`)
- **Zero quebra de `testTag`s:** `plugin_filter_ALL`, `plugin_filter_STUDY`, `plugin_filter_CONNECTOR`, `plugin_filter_AVAILABLE`, `plugin_filter_INSTALLED`, `plugin_tab_catalog`, `plugin_tab_installed`, `button_open_plugin_*`, `button_install_plugin_*` permanecem 100% inalterados.
- **Novos `testTag`s aditivos:** `study_intent_header_<INTENT>`, `fsrs_practice_in_chat_btn`.
- **Acessibilidade & Design System:** apenas `theme.colors.*`, `LocalLexiTokens.current`, `LexiSectionHeader`, `LexiActionButton`, `heightIn(min = 48.dp)`, 6 temas e `@Immutable`.
- **Migrations de banco Room:** 0 migrations.

---

## 3. Requisitos & Matriz de Rastreabilidade

| ID | Requisito | Critério de Aceite Verificável | Teste Alvo |
| :--- | :--- | :--- | :--- |
| **RF-27** | Agrupamento determinístico dos 12 plugins por intenção de estudo (`PT`/`IT`) | Todos os 12 plugins de `PluginRegistry` são mapeados sem omissão nem duplicação nas 5 intenções; `PluginStoreScreen` renderiza cabeçalhos `study_intent_header_*` preservando busca e filtros. | `StudyIntentAndFsrsBridgeE17Test` + `AllTwelvePluginsEndToEndTest` |
| **RF-28** | Ponte 1 toque `FSRSFlashcardsWorkspace` → `Conversa` | `LexiCoreBridge.onPracticeWordInChat` dispara fechamento do modal e pré-carregamento no Chat; `fsrs_practice_in_chat_btn` (`≥ 48dp`) acessível no FSRS. | `StudyIntentAndFsrsBridgeE17Test` |
| **RNF-13** | Conformidade Liquid Glass + Regressão E2E | `scripts/check_design.sh` = 0 violações; `AllTwelvePluginsEndToEndTest`, `AccessibilityAndThemesE2ETest` e `LiquidGlassHarmonizationE2ETest` verdes. | Regressão E2E + `check_design.sh` |

---

## 4. Decomposição em Tarefas (≤ 1 commit cada)

1. **T1 — Classificador `StudyIntentGrouping.kt`:** enum `@Immutable StudyIntent` + `StudyIntentSection` + `groupByIntent(plugins, language)` cobrindo 100% dos 12 plugins em `PT`/`IT`.
2. **T2 — Seções por Intenção em `PluginStoreScreen.kt`:** agrupar os plugins filtrados por `StudyIntent` usando `LexiSectionHeader` com `testTag("study_intent_header_${section.intent.name}")`, preservando todos os filtros/busca/tags.
3. **T3 — Ponte FSRS → Chat (`LexiCoreBridge.kt`, `MainActivity.kt`, `FSRSFlashcardsWorkspace.kt`):** adicionar `onPracticeWordInChat` ao `LexiCoreBridge`, ligar em `MainActivity.kt` e adicionar botão acessível `fsrs_practice_in_chat_btn` no `FSRSFlashcardsWorkspace`.
4. **T4 — Testes `StudyIntentAndFsrsBridgeE17Test.kt` + `/check`:** validar cobertura 12/12 plugins, ponte FSRS → Chat, `scripts/check_design.sh` e regressão E2E (sem compilar APK).
