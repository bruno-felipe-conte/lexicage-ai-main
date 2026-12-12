# 02 — Inventário Completo de Funcionalidades

> **Referências cruzadas:** [03_INTERFACE_E_EXPERIENCIA.md](03_INTERFACE_E_EXPERIENCIA.md) · [04_CHAT_E_INTELIGENCIA_ARTIFICIAL.md](04_CHAT_E_INTELIGENCIA_ARTIFICIAL.md) · [05_PLUGINS_E_INTEGRACOES.md](05_PLUGINS_E_INTEGRACOES.md)

Todas as funcionalidades identificadas estão organizadas por módulo e classificadas conforme evidências reais.

---

## Módulo 1 — Gestão de Léxico, Ingestão e Pareto (`LexicoScreen` / `VocabularyRepository`)

### F1.1 — Ingestão de Texto e Documentos (`.txt`, `.md`, Texto Colado e Amostra)
- **Descrição:** Processa textos fornecidos via seletor SAF (`OpenDocument`) ou modal `ImportTextDialog`, remove hifenização de quebra de linha, limpa pontuação/números e extrai lemas com frequência, `textShare`, `globalUtility` (tabela Zipf interna) e `priorityScore`.
- **Localização e Acesso:** Aba **Léxico** $\rightarrow$ botões de upload/colar texto ou "Carregar Il Gattopardo".
- **Entradas:** `InputStream` (`MainActivity.kt:128-138`) ou texto colado (`ImportTextDialog.kt`).
- **Processamento e Saídas:** `VocabularyRepository.processAndSaveText` (`VocabularyRepository.kt:296+`) grava entidades `Documento`, `Lema` e `Variacao` no Room (`LexiCageDatabase`).
- **Tratamento de Erros:** `try/catch` em `MainActivity.kt:136` com `Toast`; texto vazio é ignorado (`if (words.isEmpty()) return`).
- **Limitação / Regra:** O filtro `OpenDocument` aceita `application/pdf`, mas `ingestDocument` lê `inputStream.bufferedReader().readText()` como texto puro — **não há parser binário de PDF no cliente Android** (apenas em `server.py` via PyMuPDF).
- **Situação:** **IMPLEMENTADO E VALIDADO** (para texto/amostra; **PARCIALMENTE IMPLEMENTADO** para PDF binário no Android).

### F1.2 — Ciclo de Retenção 3+2 e Metas Diárias (5 Slots)
- **Descrição:** Seleciona diariamente até 2 palavras em revisão (estágios `1..3`) e até 3 palavras novas (estágio `0`) ordenadas por `priorityScore`, calculando *Cobertura Sólida* (estágio $\ge 2$) e *Cobertura Hoje* (estágio `1`).
- **Componentes/Serviços:** `VocabularyRepository.getDailyTargetSlots`, `SpacedRepetitionEngine` (`SpacedRepetitionEngine.kt:44-103`), `LemaDao`.
- **Situação:** **IMPLEMENTADO E VALIDADO** (testado em `ExampleUnitTest`, `ExampleRobolectricTest`).

### F1.3 — Filtros, Busca com Debounce, Favoritos e Dificuldades
- **Descrição:** Busca com debounce de `300ms` (`LexicoScreen.kt:121-128`), 5 filtros (`DAILY_5`, `ESSENTIALS`, `NICHE`, `ALL`, `MASTERED`) e marcação persistente de favoritos/dificuldades em `SharedPreferences` emitindo eventos no `LexiPluginEventBus`.
- **Situação:** **IMPLEMENTADO E VALIDADO**.

---

## Módulo 2 — Tutor Conversacional e Voz (`ConversaScreen` / `ChatRepository` / `SpeechManager`)

### F2.1 — Chat Multi-Conversas com Contexto Documental Isolado
- **Descrição:** Permite criar, alternar e excluir sessões de chat (`Conversa`), associar documentos específicos (`ConversaDocumento` N:N) e manter histórico persistente em Room (`MensagemEntity`).
- **Serviços:** `ChatRepository` (`ChatRepository.kt`), `ConversaDao`, `MensagemDao`.
- **Situação:** **IMPLEMENTADO E VALIDADO**.

### F2.2 — Avaliação de Uso Real (Regra 3+2) e Prevenção de Eco
- **Descrição:** `UsageEvaluator.detectLemmaCandidates` identifica lemas usados na mensagem do aluno; `UsageEvaluator.isEchoOrParrot` bloqueia contagem se houver $\ge 80\%$ de sobreposição com a última fala da IA. Vereditos positivos do tutor são gravados em `usos_palavra` e contabilizam palavra aprendida após $\ge 3$ usos em $\ge 2$ dias civis distintos.
- **Situação:** **IMPLEMENTADO E VALIDADO** (`LearnedWordsRuleTest.kt`, `UsageEvaluatorTest.kt`).

### F2.3 — Painel de Erros Gramaticais Recorrentes e Palavras Bônus *i+1*
- **Descrição:** Extrai até 1 conselho de gramática por turno (`grammarTip`) salvo em `erros_gramatica`, além de destacar palavras novas (`bonusWords`) com tradução inline.
- **Situação:** **IMPLEMENTADO E VALIDADO** (`TutorTurnParserTest.kt`).

### F2.4 — Modo Voz, Hands-Free e Cache LRU de Áudio TTS
- **Descrição:** Reconhecimento de fala contínuo (`SpeechRecognizer`) em italiano com retomada automática pós-TTS (`isHandsFreeMode`) e síntese `TextToSpeech` com controle de velocidade (`0.5x..2.0x`) e cache LRU em disco de `20 MB` (`TtsAudioCache`).
- **Situação:** **IMPLEMENTADO E VALIDADO** (cache e controle testados em `TtsAudioCacheTest.kt` e `SpeechManagerAudioCacheIntegrationTest.kt`; microfone em device depende de permissão `RECORD_AUDIO` e Google Speech Services).

---

## Módulo 3 — Laboratório de Escrita Multimodal (`WritingLabScreen` / `DrawingCanvas`)

### F3.1 — Canvas Manuscrito com Modo Caneta Exclusiva (Palm Rejection) e Stroke Eraser
- **Descrição:** Área de desenho com suporte a pautas, desfazer/refazer, **Modo Caneta Exclusiva** (`isStylusOnlyMode`: rejeita 1 dedo/palma dentro do retângulo do canvas mantendo botões e gestos de 2 dedos ativos) e **Borracha por Traço** (`isPointNearStroke` apaga apenas o traço tocado).
- **Evidências:** `DrawingCanvas.kt:88-140`, validado em `DrawingCanvasEraserAndTouchTest.kt`.
- **Situação:** **IMPLEMENTADO E VALIDADO**.

### F3.2 — Transcrição OCR Manuscrita via Gemini Vision
- **Descrição:** Exporta os traços do canvas em PNG Base64 e envia ao Gemini (`performHandwritingOcr`) com instrução estrita de **preservar erros ortográficos/acentos sem autocorreção**. Em caso de erro, exibe `ocrErrorNotice` preservando os traços na tela; se não houver chave configurada, retorna texto de exemplo fallback (`LLMManager.kt:211-213`).
- **Situação:** **IMPLEMENTADO E VALIDADO** (fluxo e estados testados em `LlmAndSpeechPipelineTest.kt`; chamada real à API requer chave Gemini válida).

### F3.3 — Análise Gramatical/Estilística e Pareto ao Vivo + Ditado por Voz
- **Descrição:** Avalia o rascunho (`analyzeWriting`), calcula cobertura Pareto em tempo real (`ParetoCalculator`) e permite ditado por voz (`VoiceConversationManager`) sincronizado com a Gaiola Léxica.
- **Situação:** **IMPLEMENTADO E VALIDADO**.

---

## Módulo 4 — Configurações, Temas e Catálogo Offline (`AjustesScreen`)

### F4.1 — Seletor de Provedores e Modelos de IA (Cloud, Local e Offline)
- **Descrição:** Configura Gemini (com busca dinâmica de modelos via `/v1beta/models`), Custom API compatível com OpenAI (presets Groq, OpenAI, OpenRouter), Ollama (URL + modelo), e **Catálogo de Modelos Offline MediaPipe** (`Gemma 3 1B-IT` e `Qwen3-1.7B` via Hugging Face + importação local).
- **Situação:** **IMPLEMENTADO E VALIDADO** (`NativeLlmIntegrationTest.kt`, `LiquidGlassHarmonizationE2ETest.kt`; download/execução real de `.litertlm` depende de dispositivo Android ARM64 com RAM suficiente e token HF para modelo gated).

### F4.2 — Seletor de 6 Temas Dinâmicos, Idioma da UI e Idioma de Estudo
- **Descrição:** Alterna em tempo real entre 3 temas claros (*Cupertino Pure*, *Pergaminho & Âmbar*, *Sálvia Nórdico*) e 3 escuros (*Espresso Dark*, *Midnight Obsidian*, *Floresta Nórdica*), idioma da interface (`PT`/`IT`) e painel de idiomas globais (`TopLanguagesSelectorCard`).
- **Situação:** **IMPLEMENTADO E VALIDADO** (`ThemeContrastAccessibilityTest.kt`, `AccessibilityAndThemesE2ETest.kt`).

### F4.3 — Dashboard Pareto, Retenção de Dados, Cache e Healthcheck de Servidor Local
- **Descrição:** Exibe `LexicalParetoRechartsDashboard`, estatísticas do cache Room de lemas (`LemmaCacheManager`), botão de reset de banco (`Dialog` 24dp) e teste de conexão HTTP `/api/health` para o servidor `server.py`.
- **Situação:** **IMPLEMENTADO E VALIDADO** (UI/reset; integração de ingestão ativa com `server.py` é **NÃO IMPLEMENTADO**).

---

## Módulo 5 — Loja e Ecossistema de 12 Plugins (`PluginStoreScreen` & `plugins/*`)

Todas as 12 extensões compartilham `PluginRegistry` + `LexiCoreBridge` e foram exercitadas em `AllTwelvePluginsEndToEndTest.kt`:

1. **Histórias & Filosofia Bilíngue (`storie`):** Leitura clássica/importada em espelho IT/PT, glossário inline IPA e enriquecimento por IA (`enrichBilingualStoryWithOutcome`). — **IMPLEMENTADO E VALIDADO**.
2. **Flashcards FSRS-4.5 (`flashcards_3plus2`):** 6 modos de estudo + algoritmo FSRS-4.5 + flip 3D + atualização 3+2. — **IMPLEMENTADO E VALIDADO**.
3. **Dicionário & Explorador Lexical (`vocabolario`):** Busca bidirecional, filtros por Tier/Gramática e auto-teste. — **IMPLEMENTADO E VALIDADO**.
4. **Sombra & Imitação (`imitazione`):** Gravação de pronúncia, comparação fonética `PhoneticComparisonEngine` (0–100%), onda Bézier 60fps e XP. — **IMPLEMENTADO E VALIDADO** (UI/engine; reconhecimento real depende de mic no device).
5. **Diálogos Contextuais (`dialoghi`):** Cenários (café, viagem, mercado), revelação turno a turno, TTS e quiz. — **IMPLEMENTADO E VALIDADO**.
6. **Conector Anki & Notion (`connector_anki_notion`):** Exporta CSV para Anki e envia JSON via Webhook **HTTPS obrigatório** para Notion (`AnkiNotionConnectorWorkspace.kt`). — **IMPLEMENTADO E VALIDADO** (CSV/validação HTTPS; envio real depende de URL webhook válida).
7. **Leitor de Artigos Italianos (`reader_italian_news`):** Curadoria de 3 artigos nativos com destaque da Gaiola Léxica e extração Pareto 1-clique. — **IMPLEMENTADO E VALIDADO** (baseado em `CURATED_ITALIAN_ARTICLES`, sem scraper web).
8. **Sincronizador Obsidian Vault (`connector_obsidian_vault`):** Gera notas `.md` com YAML frontmatter e backlinks `[[Lema]]` via SAF (`ACTION_OPEN_DOCUMENT_TREE`). — **IMPLEMENTADO, NÃO VALIDADO** (fluxo SAF completo requer device/emulador; lógica de payload validada).
9. **Karaokê & Sincronizador Lírico (`study_lyric_sync`):** Letras temporizadas (`LyricTimedToken`) com modo Cloze Auditivo. — **IMPLEMENTADO E VALIDADO**.
10. **Roleplay Socrático (`study_socratic_cage`):** Diálogo com IA restrita aos lemas 0..4 e avanço 3+2 ao aplicar 5 palavras-alvo. — **IMPLEMENTADO E VALIDADO**.
11. **Contos Graduados (`study_graded_story_gen`):** Gera microcontos costurando lemas difíceis via `generateFreeformPrompt`. — **IMPLEMENTADO E VALIDADO**.
12. **Laboratório de Prosódia & Shadowing (`study_shadowing_lab`):** Treino de geminação consonantal (ex.: *casa* vs. *cassa*) com contorno de onda comparativo. — **IMPLEMENTADO E VALIDADO**.

---

## Módulo 6 — Backend Auxiliar Python (`server.py`)

### F6.1 — API FastAPI de Ingestão NLP (`POST /api/ingest`) e Chat (`POST /api/chat`)
- **Descrição:** Processa uploads `.pdf` (PyMuPDF), `.docx` (`python-docx`) e `.txt`, lematiza com SpaCy (`it_core_news_lg`/`sm`), calcula Zipf via `wordfreq` e persiste em SQLite (`lexicage.db`).
- **Situação:** **IMPLEMENTADO, NÃO VALIDADO** (existe em `server.py`, porém `POST /api/ingest` nunca é chamado pelo app Android atual e `POST /api/chat` retorna resposta estática em `server.py:293-296`).
