# 09 — Mapas de Funcionamento e Diagramas

> **Referências cruzadas:** [03_INTERFACE_E_EXPERIENCIA.md](03_INTERFACE_E_EXPERIENCIA.md) · [04_CHAT_E_INTELIGENCIA_ARTIFICIAL.md](04_CHAT_E_INTELIGENCIA_ARTIFICIAL.md) · [06_ARQUITETURA_TECNICA.md](06_ARQUITETURA_TECNICA.md)

Todos os diagramas abaixo representam a **implementação real encontrada no código-fonte**.

---

## 1. Arquitetura Geral do Projeto

```mermaid
flowchart TD
    subgraph UI["Frontend Android (Jetpack Compose)"]
        MA["MainActivity (Shell + AnimatedContent)"]
        TABS["5 Telas: Lexico | Conversa | Escrita | Ajustes | Plugins"]
        DS["Design System Liquid Glass (LexiDesignComponents + 6 Temas)"]
        PLG_UI["12 Workspaces em ui/screens/plugins/"]
    end

    subgraph VM["Estado & Orquestração"]
        BVM["BaseViewModel"]
        WLVM["WritingLabViewModel"]
    end

    subgraph CORE["Núcleo & Motores Locais"]
        VREP["VocabularyRepository"]
        CREP["ChatRepository"]
        PREG["PluginRegistry + LexiCoreBridge + EventBus"]
        SRE["SpacedRepetitionEngine + FSRS-4.5 + ParetoCalculator"]
        SPEECH["SpeechManager + TtsAudioCache (LRU 20MB)"]
    end

    subgraph AI["Camada de IA"]
        LLMM["LLMManager (Cascata + OkHttp)"]
        NLLM["NativeLlmManager (MediaPipe .litertlm)"]
        GGUF["GgufInferenceEngine + C++ llama.cpp (Desconectado do Build)"]
    end

    subgraph DATA["Persistência Local"]
        RDB["LexiCageDatabase (Room v6 - 14 tabelas)"]
        CDB["LemmaCacheDatabase (Room v2 - 2 tabelas)"]
        PREFS["SharedPreferences (5 arquivos)"]
    end

    subgraph EXT["Serviços Externos & Opcionais"]
        CLOUD["Gemini REST / OpenAI-Groq / Ollama / HuggingFace / Notion HTTPS"]
        PY["server.py (FastAPI + SpaCy + SQLite - Só /api/health chamado)"]
    end

    MA --> TABS --> DS
    MA --> PLG_UI
    TABS --> BVM
    TABS --> WLVM
    BVM --> VREP & CREP & PREG & SRE & LLMM & SPEECH
    WLVM --> SRE & LLMM & SPEECH
    PLG_UI --> PREG
    VREP & CREP & SRE --> RDB
    VREP & CREP & PREG & BVM --> PREFS
    LLMM --> NLLM
    LLMM --> CLOUD
    NLLM --> CLOUD
    TABS -.->|"Apenas GET /api/health"| PY
    GGUF -.->|"Sem .so / sem chamadores"| NLLM
```

---

## 2. Comunicação Frontend / Backend (Local + Python Opcional)

```mermaid
sequenceDiagram
    participant U as Usuário
    participant UI as LexicoScreen / AjustesScreen
    participant VM as BaseViewModel
    participant VR as VocabularyRepository
    participant Room as LexiCageDatabase (Room)
    participant Py as server.py (FastAPI Opcional)

    Note over U,Room: Fluxo Real de Ingestão no App Android
    U->>UI: Seleciona arquivo ou cola texto
    UI->>VM: ingestDocument() / ingestRawText()
    VM->>VR: processAndSaveText(name, rawText)
    VR->>VR: Limpeza Regex + Tabela Zipf interna + Traduções
    VR->>Room: Grava Documento, Lema, Variacao
    Room-->>UI: Flow<List<LemmaItem>> reativo

    Note over U,Py: Fluxo Atual com server.py (Apenas Healthcheck)
    U->>UI: Clica "Testar Conexão" em Ajustes
    UI->>Py: HttpURLConnection GET /api/health
    Py-->>UI: {"status":"connected", "spacy_ready": ...}
```

---

## 3. Comunicação com Inteligência Artificial (Cascata de Provedores)

```mermaid
flowchart TD
    REQ["ChatRepository / WritingLab / Plugin"] --> CFG{"LLMConfig.provider"}
    CFG -->|GEMINI| G["tryGemini (REST generateContent)"]
    G -->|Sucesso| PARSE["TutorTurnParser / JSON"]
    G -->|Falha| C1{"customApiKey preenchida?"}
    C1 -->|Sim| CUST["tryCustomApi (/chat/completions)"]
    C1 -->|Não| OLL
    CUST -->|Falha| OLL["tryOllama (/api/chat)"]
    OLL -->|Falha| NAT["NativeLlmManager (MediaPipe LlmInference)"]
    NAT -->|Sem modelo .litertlm| DET["fallbackTutorNative (Determinístico)"]

    CFG -->|CUSTOM_API| CUST2["tryCustomApi"] -->|Falha| G2["tryGemini"] -->|Falha| NAT
    CFG -->|OLLAMA| OLL2["tryOllama"] -->|Falha| G3["tryGemini"] -->|Falha| NAT
    CFG -->|NATIVE| NAT
```

---

## 4. Arquitetura e Utilização de Plugins

```mermaid
flowchart LR
    PS["PluginStoreScreen"] -->|"Instala / Fixa / Abre"| PR["PluginRegistry (DEFAULT_CATALOG: 12 plugins)"]
    PR -->|"Cria & Atualiza Snapshot"| LCB["LexiCoreBridge (StateFlow + Callbacks)"]
    LCB -->|"Expõe lemas, slots, TTS, 3+2"| W["ActivePluginWorkspaceModal (12 Workspaces)"]
    W -->|"Dispara Ações (Avançar 3+2, Favorito, Sync)"| LCB
    LCB -->|"Publica Evento"| BUS["LexiPluginEventBus (SharedFlow)"]
    BUS -->|"Banner ao Vivo"| W
    LCB -->|"Persiste"| SRE["SpacedRepetitionEngine / Room"]
```

---

## 5. Persistência de Dados

```mermaid
erDiagram
    CONVERSAS ||--o{ MENSAGENS : "contem"
    CONVERSAS ||--o{ CONVERSA_DOCUMENTOS : "associa"
    DOCUMENTOS ||--o{ CONVERSA_DOCUMENTOS : "associado_a"
    CONVERSAS ||--o{ ERROS_GRAMATICA : "registra"
    CONVERSAS ||--o{ USOS_PALAVRA : "referencia"
    LEMAS ||--o{ VARIACOES : "possui"
    LEMAS ||--o{ LEMMA_TAG_CROSS_REF : "etiquetado"
    TAGS ||--o{ LEMMA_TAG_CROSS_REF : "agrupa"
```

---

## 6. Autenticação, Credenciais e Segurança de Rede

```mermaid
flowchart TD
    ENV[".env (Secrets Plugin)"] -->|"BuildConfig.GEMINI_API_KEY"| RES["LLMManager.resolveGeminiKey()"]
    UI_KEY["Chaves digitadas em Ajustes"] -->|"SharedPreferences (Texto Claro)"| RES
    HF_KEY["Token HF (Gemma 3 Gated)"] -->|"SharedPreferences"| NLLM["NativeLlmManager (Bearer Token HTTPS)"]
    MANIFEST["AndroidManifest (usesCleartextTraffic=false)"] -->|"Bloqueia HTTP"| NET["OkHttpClient / HttpURLConnection"]
    ANKI["AnkiNotionConnectorWorkspace"] -->|"Exige prefixo https://"| NET
```

---

## 7. Navegação do Aplicativo

```mermaid
stateDiagram-v2
    [*] --> Lexico: activeTab = 0
    Lexico --> Conversa: BottomDock Tab 1
    Conversa --> Escrita: BottomDock Tab 2
    Escrita --> Ajustes: BottomDock Tab 3
    Ajustes --> Plugins: BottomDock Tab 4
    Plugins --> Lexico: BottomDock Tab 0

    Lexico --> ImportTextDialog: "Colar Texto"
    Plugins --> ActivePluginWorkspaceModal: "Abrir Workspace"
    Ajustes --> ResetDbDialog: "Resetar Banco"
    Lexico --> ActivePluginWorkspaceModal: "Chip Fixado na LexiTopBar"
```

---

## 8. Principais Fluxos de Utilização (Chat 3+2 & Escrita OCR)

```mermaid
sequenceDiagram
    participant U as Estudante
    participant C as ChatRepository
    participant UE as UsageEvaluator
    participant CP as ContextPackBuilder
    participant AI as LLMManager
    participant DB as Room (LexiCageDatabase)

    U->>C: Envia mensagem (Texto ou Voz)
    C->>DB: Salva MensagemEntity (USER)
    C->>UE: detectLemmaCandidates + isEchoOrParrot
    C->>CP: build(~700 tokens: 35 aprendidas, 20 doc, 3 erros, 4 msgs)
    C->>AI: generateTutorTurn(contextPack)
    AI-->>C: TutorTurnResult (reply, newWords, verdicts, grammarTip, summary)
    C->>DB: Salva AI reply, vereditos (usos_palavra), erros e resumo
    DB-->>U: Atualiza UI + contador Palavras Aprendidas (3 usos em >=2 dias)
```
