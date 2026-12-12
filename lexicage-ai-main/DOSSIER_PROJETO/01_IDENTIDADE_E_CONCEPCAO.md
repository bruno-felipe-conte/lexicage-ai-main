# 01 — Identidade e Concepção do Produto

> **Referências cruzadas:** [02_INVENTARIO_DE_FUNCIONALIDADES.md](02_INVENTARIO_DE_FUNCIONALIDADES.md) · [10_DIAGNOSTICO_ATUAL.md](10_DIAGNOSTICO_ATUAL.md) · [12_APRESENTACAO_DO_PRODUTO.md](12_APRESENTACAO_DO_PRODUTO.md)

---

## 1. Nome e Identidade do Produto
- **Nome:** **LexiCage AI** (`app/src/main/res/values/strings.xml`, `settings.gradle.kts`, `metadata.json`).
- **Identificador Android (`applicationId`):** `com.aistudio.lexicage.cxhwfm` (`app/build.gradle.kts:13`).
- **Versão declarada no build:** `versionName = "1.0"`, `versionCode = 1` (`app/build.gradle.kts:16-17`), embora o ciclo evolutivo de entregas em `CHANGELOG.md` e artefatos APK utilize versionamento interno até `v1.4.4` (Tag `e6-fechada`).

## 2. Objetivo Principal
Capacitar estudantes de idiomas — com foco primário e curadoria em **italiano** (e suporte configurável para outros idiomas globais) — a adquirir vocabulário funcional de textos autênticos por meio de **extração morfológica de Pareto (80/20)**, **retenção espaçada 3+2 / FSRS-4.5**, **prática conversacional restrita ao vocabulário do aluno ("Gaiola Léxica")** e **laboratório multimodal de escrita e pronúncia**. (`metadata.json`, `VocabularyRepository.kt`, `ContextPackBuilder.kt`, `SpacedRepetitionEngine.kt`).

## 3. Problema que Pretende Resolver
1. **Sobrecarga de vocabulário em textos reais:** Estudantes que tentam ler livros/artigos em língua estrangeira desistem diante de milhares de palavras raras. O app prioriza lemas pelo peso de cobertura no texto (`textShare`) e utilidade global (`globalUtility` / Zipf) (`VocabularyRepository.kt:160-170, 313-321`).
2. **Ilusão de aprendizagem ("decodificação passiva"):** Ler ou reconhecer uma palavra não significa saber usá-la ativamente. O app exige uso coerente em contexto real pelo aluno antes de contabilizar o aprendizado (`ChatRepository.kt:84`, `UsageEvaluator.kt`).
3. **Tutores de IA genéricos demais:** LLMs comuns respondem com vocabulário avançado fora do alcance do estudante. A "Gaiola Léxica" restringe o prompt do tutor aos lemas aprendidos + lemas do documento ativo + poucas palavras *i+1* (`ContextPackBuilder.kt:93-126`).

## 4. Público-Alvo e Personas Identificáveis
Com base nos textos, fluxos e controles encontrados no código:
- **Persona 1 — Estudante Autodidata de Italiano (Nível A1 a C1):** Lê literatura/artigos (*Il Gattopardo*, artigos culturais em `PluginRegistry.kt:601-623`), pratica diálogos e revisa flashcards FSRS.
- **Persona 2 — Usuário de Tablet com Caneta Stylus:** Utiliza o `WritingLabScreen` + `DrawingCanvas` com **Modo Caneta Exclusiva (Palm Rejection)**, pautas e borracha de traço para praticar escrita cursiva em italiano (`WritingLabScreen.kt`, `DrawingCanvas.kt:137-140`).
- **Persona 3 — Usuário Avançado / Entusiasta de PKM & Privacidade (Local-First):** Sincroniza notas com **Obsidian Vault** ou **Anki/Notion** (`ObsidianVaultSyncWorkspace.kt`, `AnkiNotionConnectorWorkspace.kt`) e configura modelos **Ollama** ou **LLM Offline (MediaPipe `.litertlm`)** em `AjustesScreen.kt`.

## 5. Proposta de Valor e Diferenciais
- **Gaiola Léxica Ativa:** A IA adapta suas respostas ao vocabulário conhecido e julga se o aluno aplicou os lemas-alvo de forma coerente (`ContextPackBuilder.kt`, `TutorTurnParser.kt`).
- **Regra 3+2 de Aprendizagem:** Uma palavra só conta como efetivamente aprendida após **3 usos coerentes em pelo menos 2 dias civis distintos** (`ChatRepository.kt:84`, `UsageEvaluator.kt:16-19`).
- **Cobertura Pareto em 2 Camadas:** Separação entre *Cobertura Sólida* (estágios $\ge 2$) e *Cobertura Hoje* (estágio $1$) (`VocabularyRepository.kt:160-170`).
- **Arquitetura Offline-First com Cascata de Provedores IA:** Gemini $\rightarrow$ Custom API (Groq/OpenAI/OpenRouter) $\rightarrow$ Ollama $\rightarrow$ MediaPipe Local / Fallback Determinístico (`LLMManager.kt:103-197`).
- **Design System Liquid Glass (6 Temas Dinâmicos) + Acessibilidade WCAG 2.2 AA:** 3 temas claros + 3 escuros, alvos táteis $\ge 48\,\text{dp}$ (`ThemeConfig.kt`, `LexiDesignTokens.kt`).

## 6. Principais Casos de Uso
1. **Ingestão de Texto/Documento:** Importar `.txt`/`.md` ou colar texto para extrair lemas ordenados por prioridade e criar metas diárias de 5 slots (`3` novas + `2` revisões) (`VocabularyRepository.kt:173-182, 279-305`).
2. **Conversação com o Tutor IA (Texto e Voz):** Conversar por texto ou microfone (inclusive modo *Hands-Free*), recebendo dicas gramaticais pontuais (`grammarTip`) e palavras bônus *i+1* (`ConversaScreen.kt`, `ChatRepository.kt`).
3. **Prática Manuscrita & OCR:** Escrever à mão livre ou com Stylus no `DrawingCanvas`, transcrever via Gemini Vision preservando erros ortográficos para diagnóstico pedagógico (`LLMManager.kt:200-237`), e receber análise gramatical/estilística.
4. **Estudo Modular via 12 Plugins Nativos:** Flashcards FSRS-4.5, Histórias & Filosofia Bilíngue, Dicionário, Shadowing/Prosódia, Roleplay Socrático, Karaokê Lírico e conectores Anki/Notion/Obsidian (`PluginRegistry.kt:379-599`).

## 7. Jornada Ideal do Usuário
1. Escolhe idioma e provedor de IA (ou opera offline) em **Ajustes**.
2. Carrega documento de exemplo (*Il Gattopardo*) ou importa texto próprio no **Léxico**.
3. Revisa os **5 slots diários (3+2)** e marca dificuldades/favoritos.
4. Pratica os lemas em **Conversa** (voz/texto) ou **Escrita** (manuscrito/digitação) até atingir 3 usos em $\ge 2$ dias.
5. Aprofunda retenção e leitura usando os **Plugins** fixados na barra superior.

## 8. Princípios e Conceitos que Orientam o Projeto
- **Módulo $\rightarrow$ Núcleo:** Plugins consomem `LexiCoreBridge` e publicam eventos no `LexiPluginEventBus` sem acoplamento cruzado (`docs/03-arquitetura.md`, `LexiCoreBridge.kt`).
- **Orçamento enxuto de tokens (`~700 tokens`):** Nunca enviar todo o banco Room para a API externa; resumir via `ContextPackBuilder` (`ContextPackBuilder.kt:15-18`).
- **Integridade Pedagógica no OCR:** Transcrever exatamente o que o aluno escreveu à mão, sem autocorreção (`LLMManager.kt:230-232`).
- **Visual Unificado Liquid Glass:** Sem valores mágicos de cor/fonte fora do tema (`scripts/check_design.sh`).

## 9. Idealização Original vs. Implementação Atual (Evidências Reais)

| Aspecto | Idealização / Documentação Original | Implementação Atual Encontrada no Código | Classificação |
| :--- | :--- | :--- | :--- |
| **Origem AI Studio + Servidor Python** | `README.md` / `metadata.json` / `server.py` descrevem app com backend FastAPI + SpaCy + `wordfreq` + SQLite (`/api/ingest`, `/api/chat`). | O app Android realiza tokenização/Zipf/tradução **localmente no `VocabularyRepository`** e conversa direto com LLMs via OkHttp. O botão em `AjustesScreen` só testa `/api/health`; `/api/ingest` não é chamado pelo app Android. | **PARCIALMENTE IMPLEMENTADO** (backend Python existe isolado, desconectado da ingestão Android) |
| **Motor LLM Offline (`llama.cpp` GGUF vs. MediaPipe)** | `CHANGELOG.md` (v1.4.0) e `app/src/main/cpp/CMakeLists.txt` citam compilação de `libllama_android.so` via JNI em `NativeLlmManager`. | `app/build.gradle.kts` não declara `externalNativeBuild`; não existem `.so` em `jniLibs`; `GgufInferenceEngine` não possui nenhum chamador. A inferência offline real em `NativeLlmManager` usa **MediaPipe `LlmInference`** (`.litertlm`). | **PARCIALMENTE IMPLEMENTADO** (MediaPipe ativo; JNI `llama.cpp` desacoplado do build) |
| **Firebase AI / AppCheck** | Declarados no catálogo `gradle/libs.versions.toml` e comentados em `app/build.gradle.kts:105-109`. | Explicitamente comentados; o app usa chamadas REST diretas com OkHttp + Room + DataStore. | **DESCONTINUADO** |
| **Multilinguismo (Top 10 Idiomas)** | `TopLanguagesSelectorCard` e `StudyLanguage` oferecem seleção de idiomas globais. | Catálogo, exemplos curados, prompts do `ContextPackBuilder` e tabela Zipf em `VocabularyRepository` são fortemente centrados em **Italiano $\leftrightarrow$ Português**. | **PARCIALMENTE IMPLEMENTADO** |
