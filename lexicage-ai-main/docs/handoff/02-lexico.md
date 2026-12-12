# LexiCage AI — Área 02: Léxico, Pareto 80/20, Palácio e FSRS (Handoff 02)

> **Pré-requisito:** Leia junto com [`./00-arquitetura-global-e-navegacao.md`](./00-arquitetura-global-e-navegacao.md).  
> **Escopo:** Aba **Léxico** (`activeTab == 0`), onboarding vazio, ingestão de textos/PDFs com FTS4, cobertura Pareto 2 camadas, Palácio de Memória e revisão espaçada FSRS.

---

## 1. Estado Atual (Única Fonte da Verdade)

### 1.1 Modos de Visão, Onboarding e Revisão (`LexicoScreen`)

```mermaid
flowchart TD
    Lexico["LexicoScreen (activeTab == 0)"] --> CheckEmpty{"lemmas.isEmpty()?"}

    CheckEmpty -->|Sim| Onboarding["quick_start_onboarding_card"]
    Onboarding --> Goals["onboarding_goal_chip_3 / _5 / _10 -> updateDailyWordGoal"]
    Onboarding --> CtaPick["Enviar Documento (lexico_empty_add_content_btn) -> SAF Picker"]
    Onboarding --> CtaPaste["Colar Texto (lexico_empty_paste_text_btn) -> ImportTextDialog"]
    Onboarding --> CtaSample["Texto de exemplo (lexico_empty_sample_doc_btn) -> loadSampleDocument"]

    CheckEmpty -->|Não| Hero["daily_journey_hero_card + weekly_rhythm_strip"]
    Hero --> PrimaryCta["daily_journey_primary_cta"]
    Hero --> ChartBtn["toggle_evolution_chart_btn"]
    Lexico --> QuickRev["QuickReviewBanner (quick_review_banner)"]

    QuickRev --> BtnForgot["review_forgot_button -> confirmReviewForgot"]
    QuickRev --> BtnRem["review_remembered_button -> confirmReviewSuccess"]
    QuickRev --> BtnEasy["review_easy_button -> confirmReviewEasy"]

    Lexico --> SegMode["lexico_view_mode_selector (Lista Pareto / Palácio)"]
    SegMode -->|Lista Pareto| Search["lemma_search_field + Filtros (Todos/Hoje/Nicho/Dominado)"]
    Search --> Cards["lemma_card_id (speak / mark_mastered / shadowing)"]
    SegMode -->|Palácio| Palace["PalaceContent (palace_rooms_row -> palace_word_modal)"]
    Palace --> ChatCta["palace_practice_in_chat_button -> practiceWordInChat"]
```

### 1.2 Pipeline de Ingestão, FTS4 e Enriquecimento (`VocabularyRepository`)

```mermaid
flowchart LR
    Src["PDF / TXT / MD / Texto Colado"] --> Extract["PdfTextExtractor (pdfbox-android) / UTF-8"]
    Extract --> Lang["Detecção de Idioma (LanguagePresetRegistry)"]
    Lang --> Chunks["Chunking -> DocumentoChunk + DocumentoChunkFts (FTS4)"]
    Lang --> Lemmas["TextAnalyzer O(V) + ParetoCalculator"]
    Lemmas --> Room["Lema + LemaOcorrencia + Flashcard (FSRS-4.5)"]
    Room --> Cov["Cobertura 2 Camadas (LexiTopBar): Sólida + Hoje"]
    Room --> Enrich["LemmaTranslationEnricher (Nuvem ou NativeLlmManager)"]
```

### 1.3 Regras Vigentes da Área
- **Onboarding vazio (`LexicoScreen`):** passo 1 escolhe meta (`Leve 3/dia`, `Média 5/dia`, `Intensa 10/dia`); passo 2 oferece 2 ações diretas (`Enviar Documento` com `lexico_empty_add_content_btn`, `Colar Texto` com `lexico_empty_paste_text_btn`) mais `Texto de exemplo` (`lexico_empty_sample_doc_btn`).
- **Enriquecimento em lote (`LemmaTranslationEnricher › enrichMissingTranslations`):** aceita `GEMINI`, `CUSTOM_API`, `OLLAMA` e `NATIVE` (quando `LLMManager.hasNativeModelInstalled()` ou fallback nuvem autorizado); envia no máximo 20 lemas sanitizados por chamada com parse JSON estrito.

---

## 2. Backlog da Área Léxico

| ID | Pri | Item | Critério de Pronto |
| :--- | :---: | :--- | :--- |
| `LEX-01` | P1 | Agrupar lemas pendentes em `LemmaTranslationEnricher` por `entity.language` (`groupBy { it.language }`) antes de montar cada lote de até 20 palavras | Lotes mistos (ex.: `it` + `en`) geram prompts separados no idioma correto |
| `LEX-02` | P1 | Validar enriquecimento em lote via `LLMProvider.NATIVE` (GGUF/LiteRT) em aparelho ARM64 real, medindo latência de um lote de 20 lemas | Latência e taxa de parse JSON registradas |

---

## 3. Arquivos, Símbolos e `testTag` Canônicas

| Símbolo | `testTag` | Papel |
| :--- | :--- | :--- |
| `LexicoScreen` (Onboarding) | `quick_start_onboarding_card`, `onboarding_goal_chip_${goal}`, `lexico_empty_add_content_btn`, `lexico_empty_paste_text_btn`, `lexico_empty_sample_doc_btn` | Fluxo inicial sem documentos importados |
| `LexicoScreen` (Jornada e Busca) | `daily_journey_hero_card`, `weekly_rhythm_strip`, `daily_journey_primary_cta`, `lexico_view_mode_selector`, `toggle_evolution_chart_btn`, `lemma_search_field` | Percurso diário, ritmo semanal e modo Lista/Palácio |
| `QuickReviewBanner` | `quick_review_banner`, `review_forgot_button`, `review_remembered_button`, `review_easy_button` | Fila reativa FSRS sem salto de índice |
| `LexicoScreen` (Cards) | `lemma_card_${id}`, `speak_lemma_${id}`, `mark_mastered_${id}`, `shadowing_play_${id}` | Ações por lema e projeção leve de variações |
| `PalaceContent` | `palace_rooms_row`, `palace_room_tab_${code}`, `palace_word_card_${id}`, `palace_word_modal`, `palace_modal_tts`, `palace_practice_in_chat_button` | Cômodos espaciais e ponte para Conversa |
