# Plano de Engenharia — Etapa 14 (E14): Chat em 2 Fases com Streaming Real

> **Etapa:** E14 · **Fase:** P (`/plan`) · **Data:** 22/11/2026  
> **Pré-requisito:** Etapa 13 fechada (`e13-fechada` · `b6e058c`)  
> **ADR Vinculado:** [ADR 0013](adr/0013-chat-em-duas-fases-com-streaming-sse-e-analise-paralela.md)  
> **Status:** ⏳ Aguardando aprovação explícita (`"aprovado"`) antes de qualquer código (`/build`).

---

## 1. Problema & Objetivo (Seção 4 da Auditoria)

Atualmente, `LLMManager.generateTutorTurn` executa uma **única chamada monolítica** pedindo ao LLM um JSON gigante com resposta conversacional, tradução, correção, veredictos SRS, vocabulário novo e resumo contínuo:
1. **Latência percebida (TTFT):** o aluno aguarda a geração completa do JSON (3–12s) antes de ver a primeira palavra no balão de chat, mesmo com `streamingReplyText` já conectado em `BaseViewModel` e `ConversaScreen`.
2. **Fragilidade em modelos menores (ex.: Gemma 3 1B / Qwen3 1.7B on-device):** o JSON grande induz cópia literal do exemplo (`"lemma": "lemma"`) ou truncamento de chaves.

**Meta da E14:**
- **Fase 1 (Conversa Fluida em Streaming):** chamada leve em texto puro (italiano) com streaming real via SSE (`streamGenerateContent?alt=sse` no Gemini, `stream: true` SSE em OpenAI-compat/Groq, NDJSON streaming no Ollama, e emissão progressiva / fallback transparente no motor nativo), alimentando `onStreamingChunk` para exibir a resposta **imediatamente** na bolha do chat.
- **Fase 2 (Análise Pedagógica Estruturada em Paralelo/Pós-Fase 1):** chamada JSON estrita (usando `buildTutorAnalysisJsonSchema()` em `snake_case`) que recebe a mensagem do aluno + a resposta do tutor (ou roda em paralelo para veredictos/correção do aluno) e devolve `reply_translation`, `needs_correction`, `corrected_text`, `verdicts`, `new_words`, `grammar_tip` e `rolling_summary`.
- **Degradação graciosa:** se a Fase 2 falhar (timeout/parse), **a resposta conversacional da Fase 1 é 100% preservada** no chat (com `verdicts = emptyList()`, sem inflar SRS) — o aluno nunca perde a resposta já lida.

---

## 2. Referências Oficiais Confirmadas (Regra 5)

| Provedor | Endpoint / Protocolo Oficial | Autenticação / Formato | Fonte |
| :--- | :--- | :--- | :--- |
| **Google Gemini REST API** | `POST /v1beta/models/{model}:streamGenerateContent?alt=sse` | Header `x-goog-api-key`; linhas `data: { ...GenerateContentResponse }` | [Gemini API Reference — `models.streamGenerateContent`](https://ai.google.dev/api/generate-content#method:-models.streamgeneratecontent) (verificado via MCP `gemini-api-docs`) |
| **OpenAI-Compat / Groq** | `POST {baseUrl}/chat/completions` com `"stream": true` | Header `Authorization: Bearer ...`; SSE `data: {"choices":[{"delta":{"content":"..."}}]}` até `data: [DONE]` | OpenAI Chat Completions Streaming Spec |
| **Ollama Local** | `POST {baseUrl}/api/chat` com `"stream": true` | NDJSON linha-a-linha `{"message":{"content":"..."},"done":false}` | Ollama REST API `/api/chat` |

---

## 3. Arquitetura & Fronteiras de Confiança

```mermaid
flowchart LR
    UI["ConversaScreen / BaseViewModel\n(streamingReplyText StateFlow)"]
    REPO["ChatRepository\n(enviarMensagemEstudante)"]
    MGR["LLMManager.generateTutorTurn\n(Feature Flag: twoPhaseStreamingEnabled)"]

    subgraph FASE1["Fase 1: Resposta Conversacional (Texto Puro)"]
        S_CHAIN["FallbackChain.runStream()"]
        S_GEM["GeminiLlmBackend.stream()\n:streamGenerateContent?alt=sse"]
        S_OAI["OpenAiCompatLlmBackend.stream()\nstream=true SSE"]
        S_OLL["OllamaLlmBackend.stream()\nstream=true NDJSON"]
        S_NAT["NativeOnDeviceLlmBackend.stream()"]
    end

    subgraph FASE2["Fase 2: Análise Pedagógica (JSON Schema Estreito)"]
        A_CHAIN["FallbackChain.run()\nbuildTutorAnalysisJsonSchema()"]
        PARSER["TutorTurnParser.parseAnalysis()"]
    end

    MERGE["TutorTurnResult Final\n(replyText da Fase 1 + metadados da Fase 2)"]

    UI -->|"mensagem do aluno"| REPO
    REPO --> MGR
    MGR -->|"1. prompt enxuto texto puro"| S_CHAIN
    S_CHAIN --> S_GEM & S_OAI & S_OLL & S_NAT
    S_CHAIN -.->|"onStreamingChunk (acumulado)"| UI
    MGR -->|"2. análise em paralelo (aluno) ou pós-reply"| A_CHAIN
    A_CHAIN --> PARSER
    S_CHAIN --> MERGE
    PARSER --> MERGE
    MERGE --> REPO --> UI
```

### Contratos & Extensibilidade
- **Extensão retrocompatível de `LlmBackend` (`LlmBackendArchitecture.kt`):**
  ```kotlin
  suspend fun stream(
      req: LlmRequest,
      cfg: LLMConfig,
      onDelta: (String) -> Unit
  ): LlmResult = complete(req, cfg).also { res ->
      if (res is LlmResult.Ok && res.text.isNotBlank()) onDelta(res.text)
  }
  ```
  Qualquer backend que não sobrescrever `stream(...)` degrada automaticamente para `complete(...)` sem quebrar contratos existentes.
- **Extensão de `FallbackChain`:** novo método `runStream(req, cfg, order, timeoutMs, onAccumulatedText)` com cancelamento cooperativo via `Call.await()` e fechamento seguro do `ResponseBody` em `use {}`.
- **Feature Flag (segurança de rollout):** `LLMConfig.twoPhaseStreamingEnabled: Boolean = true` (persistida em `LlmSettingsRepository`, default `true`, podendo ser desligada instantaneamente em caso de regressão para voltar ao fluxo single-call E10).
- **Migrations de banco Room:** nenhuma alteração de schema necessária (0 migrations; 100% retrocompatível).
- **Slot previsto:** o mesmo contrato `LlmBackend.stream(...)` será reutilizado na Etapa 15 (`BUR-08`: migração para `litertlm-android` `Conversation.sendMessageAsync` com streaming real on-device).

---

## 4. Threat Model (STRIDE) & Mitigações

| Ameaça (STRIDE) | Fronteira | Mitigação Obrigatória |
| :--- | :--- | :--- |
| **Tampering / Prompt Injection** | Entrada do aluno → Fase 1 e Fase 2 | Delimitadores `<texto>...</texto>` na Fase 2; `sanitizeSummary` (≤ 200 chars) no `rollingSummary`; filtro `<think>...</think>` aplicado em streaming antes de emitir para a UI. |
| **Information Disclosure** | Chave Gemini em SSE URL | **Nunca** usar `?key=` na URL `:streamGenerateContent?alt=sse`; enviar exclusivamente via header `x-goog-api-key`. Logs de chunks restritos a `BuildConfig.DEBUG`. |
| **Denial of Service (DoS / Vazamento de Conexão)** | Leitura contínua de stream SSE/NDJSON | Cancelamento cooperativo (`Call.await()` + verificação de `coroutineContext.isActive` no loop de leitura `BufferedSource`) + `withTimeoutOrNull(timeoutMs)` + `response.use {}` garantindo fechamento do socket ao sair da tela. |
| **Elevation / Corrupção de Progresso SRS** | Falha parcial na Fase 2 | Se a Fase 2 falhar ou der timeout, `verdicts = emptyList()` e `needsCorrection = false` (nunca aprova lemas falsamente). |

---

## 5. Requisitos & Matriz de Rastreabilidade

| ID | Requisito | Critério de Aceite Verificável | Teste Alvo |
| :--- | :--- | :--- | :--- |
| **RF-21** | Streaming real na Fase 1 do Chat | `onStreamingChunk` recebe múltiplos fragmentos progressivos (não apenas o texto final) via Gemini SSE, OpenAI SSE e Ollama NDJSON, filtrando `<think>...</think>`. | `TwoPhaseStreamingE14Test` (MockWebServer SSE/NDJSON) |
| **RF-22** | Análise pedagógica em Fase 2 com degradação graciosa | Fase 2 retorna `verdicts`, `needs_correction`, `grammar_tip`, `reply_translation` e `rolling_summary`; em falha da Fase 2, `replyText` da Fase 1 é preservado com `verdicts = emptyList()`. | `TwoPhaseStreamingE14Test` |
| **RNF-10** | Cancelamento real de stream + TTFT reduzido | Cancelar a coroutine durante leitura SSE fecha a chamada OkHttp imediatamente; `check_design.sh` permanece em 0 violações; regressão E8–E13 100% verde. | `TwoPhaseStreamingE14Test` + regressão completa |

---

## 6. Decomposição em Tarefas (≤ 1 commit cada)

1. **T1 — Contrato `LlmBackend.stream()` & `FallbackChain.runStream()` (`LlmBackendArchitecture.kt`):**
   - Adicionar `stream(...)` com implementação default em `LlmBackend`.
   - Implementar streaming SSE em `GeminiLlmBackend` (`:streamGenerateContent?alt=sse`, header `x-goog-api-key`, ignorando `thought=true`), SSE em `OpenAiCompatLlmBackend` (`stream: true`, `choices[0].delta.content`) e NDJSON em `OllamaLlmBackend` (`stream: true`).
   - Adicionar `ThinkTagStreamFilter` utilitário puro para não vazar `<think>...</think>` para a UI durante streaming.
   - Adicionar `FallbackChain.runStream(...)` com timeout global e cancelamento cooperativo.
2. **T2 — Prompts Enxutos de Fase 1 e Fase 2 (`ContextPackBuilder.kt` + `TutorTurnParser.kt`):**
   - Adicionar `ContextPackBuilder.buildConversationSystemPrompt(...)` (texto puro em italiano, sem boilerplate JSON) e `ContextPackBuilder.buildAnalysisRequest(...)` + `buildTutorAnalysisJsonSchema()` (JSON `snake_case` focado apenas em tradução, correção, veredictos, `new_words`, `grammar_tip`, `rolling_summary`).
3. **T3 — Orquestração 2 Fases em `LLMManager.generateTutorTurn` + Feature Flag (`LLMModels.kt`, `LlmSettingsRepository.kt`, `LLMManager.kt`):**
   - Adicionar `twoPhaseStreamingEnabled: Boolean = true` em `LLMConfig` e persistir em `LlmSettingsRepository`.
   - Quando `twoPhaseStreamingEnabled && onStreamingChunk != null`, executar Fase 1 (`runStream` alimentando `onStreamingChunk` com texto acumulado) e Fase 2 (`run` com JSON schema), mesclando em `TutorTurnResult` com degradação graciosa em caso de falha da Fase 2.
4. **T4 — Suíte de Testes `TwoPhaseStreamingE14Test.kt` + Verificação (`/check`):**
   - Testes com `MockWebServer` cobrindo Gemini SSE, OpenAI SSE, Ollama NDJSON, filtragem de `<think>...</think>` em tempo real, degradação graciosa na falha da Fase 2, cancelamento cooperativo do stream e regressão E8–E13 (sem compilar APK).
