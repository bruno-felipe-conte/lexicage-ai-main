# Plano de Engenharia — Etapa 8 (E8): Hardening, Streaming, Parser & Arquitetura do Chat

**Ciclo:** PDCA — Modo Autônomo (`/auto-process`)  
**Etapa:** E8 (aberta após fechamento da E7.1 com tag `e7.1-fechada`)  
**Data:** 21/11/2026  
**Status:** Auto-aprovado em `/auto-process` (todos os critérios objetivos verificados)

---

## 1. Referências Técnicas Oficiais (Stack Confirmada no Projeto)

Verificado em `gradle/libs.versions.toml`, `app/build.gradle.kts` e `app/src/main/AndroidManifest.xml`:
- `compileSdk = 36`, `targetSdk = 36`, `minSdk = 24`, Java 17, Kotlin `2.2.10`.
- `composeBom = "2024.09.00"` (Compose UI `1.7.0`, suporta `DisableSelection`, `SelectionContainer`, `LiveRegionMode.Polite`, `consumeWindowInsets`, `imePadding`).
- `AndroidManifest.xml`: `android:windowSoftInputMode="adjustResize"` na `MainActivity`.
- `MotionUtils.bouncingClickable`: utiliza `Modifier.clickable` nativo (não `pointerInput`), portanto já expõe ação semântica de clique ao TalkBack; adicionaremos `role: Role? = Role.Button`.
- **Testes**: JUnit 4 + Robolectric `4.16.1` (fornece implementação real de `org.json` do Android SDK em testes unitários, sem stub JVM).

---

## 2. Arquitetura e Fluxo de Dados

```mermaid
flowchart TD
    UI["ConversaScreen"]
    AI["AiMessageBubble / StreamingTutorBubble"]
    USER["UserMessageBubble"]
    SRS["SrsInlineCard / SuggestedVocabRow"]
    VM["BaseViewModel"]
    REPO["ChatRepository"]
    PARSER["TutorTurnParser"]
    LLM["LLMManager / NativeLlmManager"]

    UI --> AI
    UI --> USER
    UI --> SRS
    VM -->|messages, isGenerating, streamingReply, postTurnSrsCard, srsFeedback, turnError| UI
    UI -->|sendMessage, reviewPostTurnSrsCard, dismissPostTurnSrsCard, retryLastTurn| VM
    VM --> REPO
    REPO --> LLM
    LLM -->|rawOutput / chunks| PARSER
    PARSER -->|TutorTurnResult| REPO
```

---

## 3. Requisitos Cobertos (`RF-37` a `RF-46`, `RNF-16` a `RNF-18`)

| ID | Categoria | Descrição | Critério de Aceite Verificável |
| :--- | :---: | :--- | :--- |
| **RF-37** | 🔴 Bug | Renderização de `streamingReply` respeitando Foco Auditivo | Quando `isGenerating == true`: se `auditoryFocusEnabled == true` **ou** `streamingReply.isNullOrBlank()`, exibe apenas `ConversaShimmerResultCard` (nunca vaza texto em claro durante streaming); caso contrário exibe `StreamingTutorBubble(text = streamingReply)`. |
| **RF-38** | 🔴 Bug | Foco Auditivo compatível API 24–36 + TalkBack + `DisableSelection` | Quando `shouldBlur == true`: envolve o conteúdo em `DisableSelection` + `clearAndSetSemantics { contentDescription = "Texto oculto. Toque para revelar" }`; usa `Modifier.blur(7.dp)` apenas em `Build.VERSION_CODES.S+` (API 31+) e máscara textual (`••••••• toque para revelar`) abaixo da API 31. `clickable` do balão só é aplicado quando `shouldBlur == true`. |
| **RF-39** | 🔴 Bug | Dica gramatical por mensagem + migração retrocompatível `"" -> null` | `ChatMessage.mainTip` e `replyTranslation` passam a `String?`. Em `MensagemEntity.toChatMessage()`, strings legadas vazias (`""`) são mapeadas para `null`. UI remove `lastGrammarAdvice` global e nunca exibe `"( )"`. |
| **RF-40** | 🔴 Bug | Trava atômica de envio + Auto-scroll condicional | `BaseViewModel.sendMessage` usa guarda atômica `_isGenerating.compareAndSet(false, true)`. UI usa `canSend = textInput.isNotBlank() && !isGenerating` (`alpha = 0.4f`). Auto-scroll inclui o item de geração (`totalItems = messages.size + if (isGenerating) 1 else 0`) e **só rola** se o usuário já estiver próximo do fim (`isNearBottom`), sem puxar quem lê mensagens antigas. |
| **RF-41** | 🔴 Bug | Alvos de toque $\ge 48\,\text{dp}$ reais + `Role.Button` | `bouncingClickable` movido para o `Row` de `48.dp` nos chips (não no `Text` interno); `MotionUtils.bouncingClickable` recebe `role: Role? = Role.Button`; chips da barra superior (em `horizontalScroll`) e `BonusWordFlowRow` garantem área de toque $\ge 48\,\text{dp}$ via `minimumInteractiveComponentSize()`/`heightIn(min = 48.dp)` mantendo 0 violações em `check_design.sh`. |
| **RF-42** | 🔴 Bug | Streaming com suporte a `\uXXXX` | `TutorTurnParser.extractStreamingReply` decodifica `\uXXXX` com loop `while` e retorna de forma segura se o escape estiver incompleto no fim do chunk. |
| **RF-43** | 🔴 Bug | SRS no ViewModel + `enum SrsRating` (`AGAIN=0`, `HARD=1`, `GOOD=2`, `EASY=3`) + intervalo real + acessibilidade do selo | `SrsRating.AGAIN` (0) agenda revisão em 12h (`intervalDays = 0`, `retentionState = 0`); `HARD` (1) → 1d (`retention = 1`); `GOOD` (2) → 3d (`+1`); `EASY` (3) → 7d (`+2`). `ChatRepository` retorna o intervalo real formatado; `BaseViewModel` expõe `srsReviewFeedback` (auto-dismiss em `4500ms` com `LiveRegionMode.Polite` para TalkBack) e `dismissPostTurnSrsCard()`. Exclusão mútua SRS × sugestões preservada e testada. |
| **RF-44** | 🟠 Parser | Hardening do `TutorTurnParser` + estado de erro recuperável | `sanitizeFallback` reutiliza `extractStreamingReply`; falha de parse/reply vazio retorna `ChatTurnError` (mensagem do usuário fica no histórico, nenhuma fala genérica fake entra no histórico da IA, cartão SRS não dispara sem veredito, botão "Tentar novamente" reenvia a última mensagem do usuário); veredito só é emitido se `has("correct") || has("isCorrect")`; descarta glosas sem tradução (`"novo termo"`); regex compiladas como constantes com `[\p{P}\p{S}]`; captura `JSONException` com log sanitizado em `BuildConfig.DEBUG`. |
| **RF-45** | 🟠 UI/Arch | Extração de componentes + IME nativo + estado preservado | Extrai `AiMessageBubble`, `UserMessageBubble`, `StreamingTutorBubble` e `enum TutorTab`; substitui cálculo manual de IME por `padding + consumeWindowInsets + imePadding()`; remove `bringIntoView` redundante; `rememberSaveable` para `textInput`; `contentPadding` e `contentType` na `LazyColumn`; unificação de strings em `I18n.kt`. |
| **RF-46** | 🟡 Limpeza | Remoção de código morto e fonte de leitura fixa | Remove `computeAutoScaleMetrics`, `paginateMessageText`, `ScaledLayoutMetrics`, `BoxWithConstraints` ocioso, `RenderMessageWithBonusWords`, parâmetros sem uso de `ConversaScreen` e imports duplicados/mortos. Mantém fonte fixa legível (`15.sp`) + `SelectionContainer` no texto revelado da IA. |
| **RNF-16** | A11y | Zero vazamento de texto oculto no Foco Auditivo | Garantido em streaming (`RF-37`), em `Modifier.blur`/máscara (`RF-38`) e com `DisableSelection`. |
| **RNF-17** | Performance | Eliminação de recomposição por frame do IME | Sem leitura de `rootView.height` em composição; `Brush` memorizado com `remember(colors)`. Verificável via contador de recomposições/Layout Inspector. |
| **RNF-18** | Qualidade | Preservação de `testTag`s e 0 violações de Design System | `scripts/check_design.sh` = 0 violações; suíte `testDebugUnitTest` 100% verde. |

*Nota de Escopo:* Features de produto ("Salvar no SRS" a partir de `BonusWord` e destaque clicável inline via `LinkAnnotation`) ficam planejadas para a **Etapa 9 (E9)**, mantendo a E8 focada em hardening, correção de bugs e limpeza arquitetural.

---

## 4. Tabela das 5 Fronteiras (E8)

| Fronteira | Risco / Comportamento | Garantia Arquitetural |
| :--- | :--- | :--- |
| **1. Leitura** | `\uXXXX` cru no streaming, Foco Auditivo quebrado em API < 31 ou vazando texto no streaming/TalkBack/seleção | Decodificador `\uXXXX`, shimmer no foco auditivo durante streaming, máscara API < 31, `clearAndSetSemantics` e `DisableSelection`. |
| **2. Tempo** | Duplo toque lançando duas coroutines de geração; selo SRS preso ou rápido demais para TalkBack; puxão no scroll ao ler histórico | `compareAndSet(false, true)` no ViewModel; selo `4500ms` com `LiveRegionMode.Polite`; auto-scroll só quando `isNearBottom`. |
| **3. Estado** | `""` legado em Room; fallback fake poluindo histórico do LLM; `lastReviewedSrsCardId` local impedindo revisões futuras | `toChatMessage()` converte `""` para `null`; `ChatTurnError` com retry fora do histórico da IA; estado SRS centralizado no `ChatRepository`/`BaseViewModel`. |
| **4. Módulo** | `ConversaScreen.kt` monolítico (~1.535 linhas) com lógica de SRS local e parâmetros mortos | Extração prévia de `AiMessageBubble`, `UserMessageBubble`, `StreamingTutorBubble` e `enum TutorTab` antes de editar comportamento (reduz conflitos e retrabalho). |
| **5. Ciclo** | Regressão em testes ou quebra de `testTag`s | Fechamento de `e7.1-fechada` antes de iniciar E8; `check_design.sh` e `testDebugUnitTest` verdes a cada etapa. |

---

## 5. Riscos e Mitigações (Checklist Técnico & Segurança)

| Risco | Impacto | Mitigação |
| :--- | :--- | :--- |
| **Poluição de contexto do LLM** | Resposta sintética de fallback salva no histórico degrada turnos seguintes | Em falha de parse/rede, emitir `ChatTurnError` recuperável com ação "Tentar novamente" sem inserir fala sintética da IA no banco. |
| **Penalização indevida no SRS** | Omissão da chave `correct` no JSON assumindo `false` rebaixa estabilidade do lema | Só emitir avaliação de uso quando `has("correct") || has("isCorrect")`. |
| **Vazamento de conteúdo no Foco Auditivo** | Streaming, `SelectionContainer`, TalkBack ou API < 31 revelando texto oculto | Shimmer durante streaming quando foco ativo; `DisableSelection` + `clearAndSetSemantics` + máscara textual API < 31. |
| **Concorrência de envio** | Duplo toque rápido dispara chamadas paralelas ao LLM e respostas fora de ordem | Guarda atômica `_isGenerating.compareAndSet(false, true)` no `BaseViewModel` + `canSend` na UI. |
| **Exposição de dados em logs** | Exceção imprimindo resposta bruta completa em produção | Capturar `JSONException` e logar apenas trecho truncado (120 chars) condicionado a `BuildConfig.DEBUG`. |

---

## 6. Decomposição em Tarefas Atômicas (Sequenciamento Otimizado)

| Ordem | Tarefa | Arquivos Principais | Critério de Aceite / Teste |
| :---: | :--- | :--- | :--- |
| **T0** | **Fechar E7.1 (`e7.1-fechada`)** | `ProgressiveChatAndPalaceE2ETest.kt`, `docs/04-registro-pdca.md` | `check_design.sh` = 0, `testDebugUnitTest` 100% verde, commit + tag `e7.1-fechada`. |
| **T1** | **Hardening do `TutorTurnParser` + `\uXXXX` no streaming (`RF-42`, `RF-44`)** | `TutorTurnParser.kt`, `TutorTurnParserTest.kt` (Robolectric) | Testes unitários cobrindo `\u00e8`, escape incompleto, JSON truncado com aspas escapadas, cercas ```, apóstrofo curvo `’`, omissão de `correct`, descarte de `"novo termo"`, `needsCorrection` simplificado. |
| **T2** | **`ChatMessage` (`String?`) + migração `"" -> null` + remoção de `lastGrammarAdvice` + `ChatTurnError` (`RF-39`, `RF-44`)** | `ChatMessage.kt`, `ChatRepository.kt`, `BaseViewModel.kt`, `MainActivity.kt` | Dica gravada em `msg.mainTip`; `""` legado vira `null`; falha de parse/rede gera `ChatTurnError` com retry sem poluir histórico; guarda atômica `_isGenerating.compareAndSet(false, true)` no `BaseViewModel`. |
| **T3** | **Refatoração estrutural pura de `ConversaScreen` + limpeza de código morto (`RF-45`, `RF-46`)** | `ConversaScreen.kt`, `MainActivity.kt`, `I18n.kt` | Remoção de `computeAutoScaleMetrics`, `BoxWithConstraints` ocioso e parâmetros mortos; extração de `AiMessageBubble`, `UserMessageBubble`, `enum TutorTab`; `imePadding()` + `consumeWindowInsets`; `rememberSaveable` no `textInput`; `contentPadding`/`contentType`; unificação i18n; fonte fixa `15.sp`. |
| **T4** | **SRS no ViewModel + `enum SrsRating` (`AGAIN=0`..`EASY=3`) + intervalo real + selo acessível (`RF-43`)** | `ChatRepository.kt`, `BaseViewModel.kt`, `ConversaScreen.kt`, testes unitários/E2E | Botão "Errei" (0) agenda 12h (`retention=0`); intervalo exibido vem do cálculo real; selo `4500ms` com `LiveRegionMode.Polite`; `dismissPostTurnSrsCard()` no ViewModel; exclusão mútua SRS × sugestões verificada em teste. |
| **T5** | **Streaming respeitando Foco Auditivo + `canSend` + Auto-scroll `isNearBottom` + Foco Auditivo API 24–36 + `DisableSelection` + Alvos 48dp (`RF-37`, `RF-38`, `RF-40`, `RF-41`)** | `MotionUtils.kt`, `ConversaScreen.kt`, `ProgressiveChatAndPalaceE2ETest.kt` | `StreamingTutorBubble` oculto sob Foco Auditivo; fallback API < 31 + `clearAndSetSemantics` + `DisableSelection`; `SelectionContainer` no texto revelado; `bouncingClickable` com `Role.Button` no `Row` de 48dp; barra superior rolável $\ge 48\,\text{dp}$; testes E2E cobrindo todos os fluxos. |

---

## 7. Checklist de Verificação Manual em Emulador (Pós-`/check`)
Itens que Robolectric/JUnit não validam fisicamente:
- [ ] **IME (`adjustResize` + `consumeWindowInsets` + `imePadding`)**: abrir teclado na `ConversaScreen` em emulador API 36 e verificar ausência de vão duplicado entre a barra de input e o teclado.
- [ ] **Foco Auditivo em API 24–30**: confirmar renderização da máscara `••••••• toque para revelar` e leitura correta pelo TalkBack.
- [ ] **Foco Auditivo em API 31–36**: confirmar `Modifier.blur(7.dp)`, ausência de seleção de texto enquanto borrado e anúncio TalkBack `"Texto oculto. Toque para revelar"`.
- [ ] **Layout Inspector**: confirmar ausência de recomposições em cascata durante abertura/fechamento do teclado.
