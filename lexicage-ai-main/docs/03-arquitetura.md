# Arquitetura do Sistema LexiCage AI (docs/03-arquitetura.md)

Este documento descreve a arquitetura modular, o modelo de isolamento e o design system do LexiCage AI.  
Para o plano técnico detalhado da etapa corrente (E4), consulte [`docs/plan.md`](plan.md).

---

## 1. Topologia de Camadas e Módulos

```mermaid
flowchart TD
    subgraph UI ["Interface do Usuário (Jetpack Compose)"]
        DOCK["LiquidGlassBottomDock (28dp)"]
        INPUT["LiquidGlassInputBar"]
        CARDS["LexiSurfaceCard (18-24dp)"]
        BUBBLE["LiquidAdaptiveBubble (wrapContentHeight)"]
        WAVE["ContinuousAcousticWaveform (Bézier 60fps)"]
    end

    subgraph PluginsOnda1 ["Workspaces Nativos Onda 1 (E2 - Fechada)"]
        P1["Loja & Catálogo (PluginStoreScreen)"]
        P2["Storie & Filosofia (StorieFilosofiaWorkspace)"]
        P3["Flashcards FSRS-4.5 (FSRSFlashcardsWorkspace)"]
        P4["Sombra & Pronúncia (ImitazioneShadowingWorkspace)"]
        P5["Dicionário & Léxico (VocabolarioExplorerWorkspace)"]
        P6["Diálogos Contextuais (DialoghiContextualWorkspace)"]
    end

    subgraph PluginsOnda2 ["Workspaces Nativos Onda 2 (E3 - Fechada)"]
        P7["Conector Anki & Notion (AnkiNotionConnectorWorkspace)"]
        P8["Sincronizador Obsidian Vault (ObsidianVaultSyncWorkspace)"]
        P9["Karaokê & Sincronia Lírica (LyricWordSyncWorkspace)"]
        P10["Laboratório de Prosódia & Geminação (ShadowingProsodyLabWorkspace)"]
        P11["Leitor de Artigos com Áudio (ItalianArticleReaderWorkspace)"]
        P12["Roleplay Socrático (SocraticCageRoleplayWorkspace)"]
        P13["Narrador Gradual (GradedStorytellerWorkspace)"]
    end

    subgraph OptimizationE4 ["Otimização, Offline & Segurança (E4 - Fechada)"]
        STABLE["Modelos @Immutable (60/120fps)"]
        MASVS["Hardening Manifest & MASVS (Cleartext desativado)"]
        PROGUARD["Regras R8/ProGuard (Proteção JNI/Room)"]
    end

    subgraph Core ["Núcleo do Aplicativo (/src/core & /src/data)"]
        REGISTRY["PluginRegistry Central"]
        TTS_CACHE["TtsAudioCache (LRU 20MB)"]
        CACHE["LemmaCache & Room DB"]
        LLM["LLMManager & NativeLlmManager (llama.cpp)"]
        SPEECH["SpeechManager & VoiceConversation"]
    end

    UI --> PluginsOnda1
    UI --> PluginsOnda2
    PluginsOnda1 --> Core
    PluginsOnda2 --> Core
    OptimizationE4 --> UI
    OptimizationE4 --> Core
```

---

## 2. Princípios de Arquitetura Limpa
1. **Módulo $\rightarrow$ Núcleo:** Dependência em sentido único. Os plugins consomem as APIs expostas pelo `PluginRegistry` e `LexiCoreBridge`.
2. **Design System Centralizado:** Nenhum componente define cores ou tipografia soltas; todo o estilo consome `theme.colors.*` e `LocalLexiTokens.current`.
3. **Ausência Total de Bancadas de Teste:** O app em produção não contém nenhum slider ou controle de refração/laboratório.

---

## Fluxo Unificado de Anexos por Chat (E65)

- **Ponto Único de Entrada:** Cada conversa gerencia seus próprios anexos (`conversa_documentos` N:N + `primaryDocumentId` como âncora principal). A aba **Léxico** atua apenas como consulta/revisão, redirecionando o estado vazio para o Chat com vínculo armado para a sessão ativa.
- **Ordem Segura de Callbacks (`AddContentSheetDialog`):** O callback de ação (`onUploadDocumentClick`, `onPasteTextClick`, `onSelectExistingDocument`, `onExternalLlmSyncClick`) sempre executa **antes** de `onDismiss()`, evitando desarmamento prematuro de `attachNextImportToConversaId`.
- **RAG Multi-Documento (`DocumentContextRetriever.retrieveMultiple`):** Recupera contexto de até 4 documentos anexados na mesma conversa respeitando teto de caracteres (`2.400` local / `6.500` nuvem) e sanitização FTS4 (`sanitizeFtsQuery`).
- **Guarda de Idioma & Léxico (`BaseViewModel.resolveChatImportPolicy` + `VocabularyRepository.extractToLexicon`):** Materiais anexados cujo idioma detectado com confiança diverge do idioma do chat são indexados apenas para RAG (`extractToLexicon = false`), preservam o idioma da conversa e exibem notificação para manter ou trocar o idioma da sessão.
