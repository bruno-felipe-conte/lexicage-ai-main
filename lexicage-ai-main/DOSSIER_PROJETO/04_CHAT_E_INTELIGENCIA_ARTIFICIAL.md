# 04 — Sistema de Chat e Inteligência Artificial

> **Referências cruzadas:** [05_PLUGINS_E_INTEGRACOES.md](05_PLUGINS_E_INTEGRACOES.md) · [07_BANCO_DE_DADOS_E_MODELOS.md](07_BANCO_DE_DADOS_E_MODELOS.md) · [09_DIAGRAMAS_E_FLUXOS.md](09_DIAGRAMAS_E_FLUXOS.md)

Este documento mapeia integralmente o funcionamento conversacional e os pipelines de Inteligência Artificial do **LexiCage AI**.

---

## 1. Ciclo de Vida Completo do Chat (Passo a Passo)

1. **Inicialização (`ChatRepository.init` / `ensureDefaultConversaExists`):**
   - Ao instanciar `BaseViewModel`, `ChatRepository` observa `conversaDao.getAllConversasFlow()` e lê `active_conversa_id` de `SharedPreferences` (`lexicage_chats_storage`).
   - Se não houver nenhuma conversa salva no Room, cria automaticamente `"Conversazione Generale"` (`ChatRepository.kt:107-124`). Se houver mensagens vazias, `BaseViewModel` exibe uma mensagem de boas-vindas padrão (`"Buon giorno! Sono il tuo tutor LexiCage..."`, `BaseViewModel.kt:192-206`).
2. **Recebimento da Mensagem do Usuário (`ConversaScreen` $\rightarrow$ `BaseViewModel` $\rightarrow$ `ChatRepository.enviarMensagemEstudante`):**
   - Entrada via digitação na `LexiGlassInputBar` ou via ditado contínuo por voz (`SpeechManager.onSpeechResultListener`).
   - A mensagem é persistida imediatamente na tabela `mensagens` (`autor = "USER"`) e a conversa tem `atualizadaEm` atualizado (`touchConversa`).
3. **Detecção Local de Candidatos e Anti-Eco (`UsageEvaluator`):**
   - **Custo zero em tokens:** `UsageEvaluator.detectLemmaCandidates` (`UsageEvaluator.kt:29-57`) normaliza o texto e faz casamento por fronteira de palavra contra o lema canônico e todas as suas variações morfológicas no Room (`lemmasState`).
   - **Prevenção de trapaça/eco (`isEchoOrParrot`):** Se a frase do usuário tiver $\ge 3$ tokens e sobreposição $\ge 80\%$ com a última resposta da IA, a detecção é zerada (`emptyList()`) para impedir contagem artificial (`ChatRepository.kt:222-231`, `UsageEvaluator.kt:63-76`).
4. **Construção Enxuta do Contexto (`ContextPackBuilder`):**
   - Orçamento estrito de **~700 tokens** (`ContextPackBuilder.kt:16`). Nunca envia o banco inteiro.
   - Inclui:
     - Amostra priorizada de até **35 palavras já aprendidas globalmente** (`MAX_GLOBAL_LEARNED_SAMPLES = 35`), dando prioridade às que apareceram na mensagem atual.
     - Até **20 lemas contextuais** dos documentos ainda não dominados (`MAX_CHAT_DOC_LEMMAS = 20`), ordenados por `priorityScore`.
     - Até **3 regras gramaticais** com erros recentes mais frequentes (`erroGramaticaDao.getUltimosErrosFlow(10)`).
     - Resumo rolante da conversa (`rollingSummary`) e as **últimas 4 mensagens** do histórico (`recentHistory.takeLast(4)`).
5. **Instrução de Sistema (Prompt Canônico):**
   - Definida em `ContextPackBuilder.buildSystemPrompt` (`ContextPackBuilder.kt:93-126`):
     - Persona: *"Tu sei LexiCage AI, un tutor e compagno di conversazione in lingua italiana, caloroso, naturale e pedagogico."*
     - Regra 1: Privilegiar palavras aprendidas e termos do documento do chat.
     - Regra 2: Introduzir ocasionalmente termos novos em `newWords` com `translationPt`.
     - Regra 3: Julgar **exclusivamente** os lemas em `candidatesToJudge` (`correct: true/false`).
     - Regra 4: Gerar **no máximo 1** conselho cordial em português em `grammarTip` se houver erro relevante.
     - Regra 5: Responder **estritamente em JSON válido** (`reply`, `newWords`, `verdicts`, `grammarTip`, `summary`) sem markdown.

---

## 2. Provedores de IA, Cascata de Fallback e Comunicação

A orquestração fica em [`LLMManager.kt`](file:///mnt/c/Users/bruno/Downloads/lexicage-ai%20%281%29/app/src/main/java/com/example/data/llm/LLMManager.kt) (usando `OkHttpClient` com timeout de conexão `15s` e leitura `25s`):

| Provedor (`LLMProvider`) | Endpoint / Motor | Modelos / Detalhes | Ordem de Fallback (`generateTutorTurn`) |
| :--- | :--- | :--- | :--- |
| **`GEMINI`** | `https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent?key=...` | `gemini-2.0-flash` (padrão; migra `gemini-2.5-flash` legado), `gemini-1.5-flash`, `gemini-1.5-pro`; `responseMimeType = "application/json"`, `temperature = 0.6`, `maxOutputTokens = 500`. Alternância de roles normalizada em `buildGeminiContents` (`user`/`model`). | Gemini $\rightarrow$ Custom API (se chave preenchida) $\rightarrow$ Ollama $\rightarrow$ Motor Nativo Determinístico (`fallbackTutorNative`) |
| **`CUSTOM_API`** | `{customBaseUrl}/chat/completions` (compatível OpenAI; padrão Groq `https://api.groq.com/openai/v1`) | `llama-3.3-70b-versatile` + fallbacks (`llama-3.1-8b-instant`, `mixtral-8x7b-32768`, `gemma2-9b-it`). | Custom API $\rightarrow$ Gemini $\rightarrow$ Motor Nativo |
| **`OLLAMA`** | `{ollamaBaseUrl}/api/chat` (padrão emulador `http://10.0.2.2:11434`) | `llama3:latest` (ou `qwen2.5:7b`, `mistral:latest`). | Ollama $\rightarrow$ Gemini $\rightarrow$ Motor Nativo |
| **`NATIVE`** | `NativeLlmManager` (**MediaPipe `LlmInference`** GPU com fallback CPU) | `gemma-3-1b-it` (~530 MB) ou `qwen3-1.7b` (~1,1 GB) em formato `.litertlm`. | `tryNativeTutorTurn` $\rightarrow$ `fallbackTutorNative` (resposta determinística offline) |

> **Observação sobre Chaves de API:** `LLMManager.resolveGeminiKey` (`LLMManager.kt:1665+`) busca a chave na `LLMConfig`, depois em cache em memória/SharedPreferences e por fim em `BuildConfig.GEMINI_API_KEY` (injetada do `.env` pelo `secrets-gradle-plugin`).

---

## 3. Streaming, Respostas Incompletas e Tratamento de Erros

- **Streaming (`onStreamingChunk`):** O parâmetro existe na assinatura de `ChatRepository.enviarMensagemEstudante`, `LLMManager.generateTutorTurn` e no `TutorTurnParser.extractStreamingReply(rawText)` (`TutorTurnParser.kt:34-84`), que já implementa uma máquina de estados para extrair apenas o conteúdo da string `"reply": "..."` em tempo real sem vazar chaves JSON na UI. **Porém**, na implementação atual de `tryGeminiTutorTurn`, `tryCustomApiTutorTurn` e `tryOllamaTutorTurn`, as requisições HTTP são **síncronas (`generateContent` / `stream: false`)** — portanto o streaming incremental real pela rede é **PARCIALMENTE IMPLEMENTADO** (parser pronto; transporte HTTP em lote único).
- **Respostas Incompletas ou JSON Malformado:** `TutorTurnParser.parse` (`TutorTurnParser.kt:86+`) aceita múltiplos sinônimos de chaves (`reply`, `italianResponse`, `risposta`, `bonusWords`, `wordUseCheck`, `consiglioGrammaticale`), limpa blocos ` ```json ` e, em caso de exceção de JSON, cai em `sanitizeFallback(cleaned)` retornando o texto limpo sem expor JSON bruto.
- **Segurança contra Alucinação de Vereditos:** `TutorTurnParser` **descarta** qualquer veredito cujo lema não pertença a `candidateLemmasSent` (`TutorTurnParser.kt:132`).
- **Interrupções e Offline:** Qualquer erro HTTP ou falha de rede cai silenciosamente na cascata de fallback até `fallbackTutorNative`, garantindo que o chat nunca trave em tela branca.

---

## 4. Persistência do Histórico e Regra 3+2

Após receber `TutorTurnResult`:
1. A resposta da IA é salva em `mensagens` (`autor = "AI"`, `bonusWordsJson`).
2. Se `!isEcho`, cada veredito válido é gravado em `usos_palavra` (`lemma`, `mensagemId`, `diaEpoch`, `veredito = CORRETO|INCORRETO`).
3. Uma palavra passa a constar em `palavrasAprendidasFlow` quando `COUNT(*) >= 3` e `COUNT(DISTINCT diaEpoch) >= 2` com `veredito = 'CORRETO'` (`ChatDao.kt` / `ChatRepository.kt:84`).
4. Se `grammarTip != null`, grava em `erros_gramatica` e atualiza `_lastGrammarAdvice`.
5. Se `rollingSummary` vier preenchido, atualiza `conversas.resumo`.

---

## 5. Outros Fluxos de IA no Aplicativo (Fora do Chat Principal)

- **OCR Manuscrito (`performHandwritingOcr`):** Envia PNG Base64 do `DrawingCanvas` para Gemini Vision com instrução de **não corrigir erros do aluno**. Sem chave, retorna frase simulada padrão (`LLMManager.kt:211-213`). Em caso de falha com chave configurada, propaga `Result.failure` para exibir `ocrErrorNotice` mantendo os traços intactos.
- **Análise de Escrita (`analyzeWriting`):** Chama `generateFreeformPrompt` retornando `WritingAnalysisResult` (correções, nota e estilo) com fallback local `generateNativeWritingAnalysis`.
- **Workspaces de Plugins:**
  - `SocraticCageRoleplayWorkspace` e `GradedStorytellerWorkspace` usam `llmManager.generateFreeformPrompt(...)`.
  - `StorieFilosofiaWorkspace` usa `llmManager.enrichBilingualStoryWithOutcome(...)`.
- **Ferramentas Externas / Function Calling no Chat:** **NÃO IMPLEMENTADO** — o chat principal não possui *tool calling* autônomo para acionar plugins; os plugins são abertos manualmente pelo usuário na UI e comunicam-se com o núcleo via `LexiCoreBridge` / `LexiPluginEventBus`.

---

## 6. Exemplo Real de Turno (Baseado nos Prompts e Parser do Código)

**Entrada do aluno:** `"Oggi vado a scuola con un libro."`  
**Saída esperada da LLM (contrato JSON de `ContextPackBuilder.kt:115-125`):**
```json
{
  "reply": "Bravo! Studiare a scuola con un buon libro è sempre un'ottima abitudine.",
  "newWords": [
    {"word": "abitudine", "translationPt": "hábito / costume"}
  ],
  "verdicts": [
    {"lemma": "andare", "correct": true},
    {"lemma": "libro", "correct": true}
  ],
  "grammarTip": null,
  "summary": "Rotina di studio e lettura a scuola"
}
```
Na UI (`ConversaScreen`), o usuário vê apenas o texto italiano da chave `reply` em `LiquidAdaptiveBubble` com a palavra `abitudine` destacada e clicável para tradução.
