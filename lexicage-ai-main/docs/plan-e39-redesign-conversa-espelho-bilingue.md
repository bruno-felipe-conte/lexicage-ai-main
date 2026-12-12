# Plano de Arquitetura — Etapa 39 (`E39`): Redesign da Conversa — Início Limpo, Conexão com Conteúdo & Espelho Bilíngue Nativo

> **Fase:** `/plan` → `/build` → `/check` → `/act` (Ciclo PDCA E39 — `/auto-process`)  
> **Dependência Anterior:** `e38-fechada` (`e33d3d6`)  
> **Requisitos Cobertos:** `RF-73`, `RF-74`, `RF-75`, `RF-76`, `RNF-31`  
> **ADR:** [0030-conversa-inicio-limpo-e-espelho-bilingue.md](adr/0030-conversa-inicio-limpo-e-espelho-bilingue.md)  
> **Status:** ✅ Concluído (`e39-fechada` · `PENDENTE-01=a`, `PENDENTE-02=a`)

---

## 1. Arquitetura & Decisões de Implementação
- **Fluxo limpo (`BaseViewModel.kt`):** Remover `buildWelcomeMessagesForLanguage` da propriedade `messages` (retornando diretamente `chatRepository.activeMensagensFlow.stateIn(..., emptyList())`) sem alterar `LanguagePresetRegistry.welcomeGreeting`.
- **Prompt & Conexão ao Conteúdo (`ContextPackBuilder.kt`):** Calcular `hasDocument` e `isFirstTurn` em `ContextPackBuilder.build(...)` e adaptar os prompts em nuvem para tom espontâneo ("dois amigos trocando novidades") conectado ao `<documento_contexto>` no 1º turno e calibrado ao CEFR, além de orientar que `reply_translation` preserve quebras `\n\n` idênticas às de `reply`. O caminho `compactOnDevice = true` (`GGUF`) é mantido enxuto (~40 palavras).
- **UI da Conversa (`ConversaScreen.kt`):**
  - Remover `chat_empty_add_content` (`PENDENTE-02=a`) e adicionar `chat_active_document_pill` acima da barra inferior quando `activeDocument != null`.
  - Helper `buildBilingualMirrorBlocks(originalText, translationText)` pareando blocos por parágrafo (`\n\n` ou `\n` alinhado).
  - Novo `AiMessageBubble`: toggle "olho" `ai_toggle_translation_${msg.id}` + `ai_speak_button_${msg.id}` ($\ge 48\,\text{dp}$), `ClickableWordBlockText` tokenizando palavras clicáveis para TTS + `bonus_word_dialog`, divisor sutil `colors.border`, tradução em itálico com `ai_translation_${msg.id}` + `ai_translation_block_${msg.id}_$index`, e remoção de `tutor_tab_translate_*` (`PENDENTE-01=a`).

---

## 2. Tabela das 5 Fronteiras (Pré-`/build`)

| Fronteira | Análise & Garantia na E39 |
| :--- | :--- |
| **1. Leitura** | `BaseViewModel.messages` observa `chatRepository.activeMensagensFlow` (lista real do Room); nenhuma leitura síncrona na main thread. Tokenização e split bilíngue executam em `remember(...)` por mensagem. |
| **2. Tempo** | Streaming Fase 1 e análise Fase 2 (`replyTranslation`) permanecem assíncronos no `ChatRepository`; espelho bilíngue exibe blocos assim que `replyTranslation` chega sem bloquear digitação ou TTS. |
| **3. Estado** | `hiddenTranslationsByMsg` mantém preferência por turno em `ConversaScreen`; `shouldBlur` (Foco Auditivo) suprime tanto texto alvo quanto tradução. Zero alteração de schema Room (0 migrations). |
| **4. Módulo** | Alterações restritas a `BaseViewModel`, `ContextPackBuilder` e `ConversaScreen`; preservados contratos `Documento`, `ChatMessage` e `LanguagePresetRegistry`. |
| **5. Ciclo** | Cobertura em `ConversaCleanStartAndBilingualMirrorE39Test` + `ProgressiveChatAndPalaceE2ETest` atualizado sob ADR 0030; regressão completa + emulador + tag `e39-fechada`. |

---

## 3. Tarefas Atômicas (`T1`–`T5`)
- **T1:** Remover `buildWelcomeMessagesForLanguage` em `BaseViewModel.kt`.
- **T2:** Refinar `ContextPackBuilder.kt` (persona amigável conectada ao documento + parágrafos alinhados, preservando `compactOnDevice`).
- **T3:** Atualizar `ConversaScreen.kt` (pílula `chat_active_document_pill`, `buildBilingualMirrorBlocks`, espelho bilíngue com toggle "olho", toque em qualquer palavra e `bonus_word_dialog`).
- **T4:** Atualizar `ProgressiveChatAndPalaceE2ETest.kt` sob ADR 0030 e criar `ConversaCleanStartAndBilingualMirrorE39Test.kt`.
- **T5 (`/check` & `/act`):** `scripts/check_design.sh`, `:app:testDebugUnitTest :app:assembleDebug`, emulador `Medium_Phone_API_37.0`, auditoria de segredos, docs PDCA e tag **`e39-fechada`**.
