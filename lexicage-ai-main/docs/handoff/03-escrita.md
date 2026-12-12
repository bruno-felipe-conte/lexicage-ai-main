# LexiCage AI — Área 03: Laboratório de Escrita, Canvas Stylus, OCR e Voz (Handoff 03)

> **Pré-requisito:** Leia junto com [`./00-arquitetura-global-e-navegacao.md`](./00-arquitetura-global-e-navegacao.md).  
> **Escopo:** Aba **Escrita** (`activeTab == 2`), canvas manuscrito com palm rejection, OCR multimodal Gemini com fallback de até 8 modelos, ditado por voz multilíngue e análise gramatical.

---

## 1. Estado Atual (Única Fonte da Verdade)

### 1.1 Modos de Foco, Canvas e Ações (`WritingLabScreen` + `DrawingCanvas`)

```mermaid
flowchart TD
    Screen["WritingLabScreen (activeTab == 2)"] --> Seg["LexiSegmentedControl: focus_button_canvas / _text / _both"]
    Screen --> Notice["NoticeBanner (erros OCR ou avisos)"]
    Screen --> CardCanvas["card_canvas_section (Acordeão Canvas)"]
    Screen --> CardText["card_text_section (Acordeão Teclado/Redação)"]
    Screen --> Progress["VocabularyProgressDashboard (3+2 / Pareto)"]
    Screen --> ResultCard["card_analysis_result (quando analysisResult != null)"]

    CardCanvas --> CanvasCtrl["Controles DrawingCanvas"]
    CanvasCtrl --> Tools["button_pen_mode / button_eraser_mode / button_toggle_stylus_only / button_toggle_ruled_lines"]
    CanvasCtrl --> History["button_undo / button_redo / button_clear / button_reset_pan"]
    CanvasCtrl --> DrawView["drawing_canvas_view (traços Stylus/Touch)"]
    CanvasCtrl --> OcrBtn["button_convert_ocr -> runHandwritingOcr"]
    OcrBtn --> OcrOk["card_ocr_success_feedback + button_view_in_draft"]
    OcrBtn --> OcrErr["card_ocr_error_feedback"]

    CardText --> Draft["input_draft_text"]
    CardText --> SampleChip["chip_load_sample_writing -> targetPreset.sampleWritingText"]
    CardText --> VoiceBar["voice_cage_bar + button_voice_input (bcp47Locale da sessão)"]
    CardText --> AnalyzeBtn["button_analyze_writing -> analyzeConsolidatedText"]

    ResultCard --> ApplyBtn["button_apply_correction -> onUpdateDraftText"]
    ResultCard --> ClearBtn["button_clear_analysis -> onClearAnalysis"]
```

### 1.2 Fluxo Manuscrito → OCR Gemini Resiliente → Rascunho → Análise

```mermaid
sequenceDiagram
    actor User as Usuário
    participant Canvas as DrawingCanvas
    participant WVM as WritingLabViewModel
    participant LLM as LLMManager
    participant Gemini as API Gemini Vision
    participant Room as LexiCageDatabase

    User->>Canvas: Escreve em drawing_canvas_view e toca button_convert_ocr
    Canvas->>Canvas: Exporta bitmap PNG em Base64
    Canvas->>WVM: runHandwritingOcr(base64, llmConfig)
    WVM->>LLM: performHandwritingOcr(base64, config)
    alt Modo Nativo sem fallback nuvem
        LLM-->>WVM: Fail (exige nuvem ou allowCloudFallbackInNative)
    else Chave Gemini e rede OK
        LLM->>LLM: buildOcrModelCandidates(config) (até 8 modelos)
        loop Candidatos (com refresh GET /models no 1º HTTP 404)
            LLM->>Gemini: POST :generateContent (text + inline_data image/png)
            Gemini-->>LLM: Texto fiel preservando erros autênticos
        end
        LLM-->>WVM: Result.success(transcricao)
        WVM-->>Canvas: Atualiza draftText + card_ocr_success_feedback
    end
    User->>WVM: Toca button_analyze_writing
    WVM->>LLM: analyzeWriting(text, config)
    WVM->>Room: Atualiza progresso lexical 3+2 (ParetoCalculator)
```

### 1.3 Comportamento Vigente
- **Ditado e exemplo localizados:** `MainActivity` passa `LanguagePresetRegistry.forCode(activeSessionTargetLanguage).bcp47Locale` para `WritingLabViewModel › toggleVoiceCapture`, e `WritingLabScreen` recebe `targetLanguageCode` para preencher `chip_load_sample_writing` (`targetPreset.sampleWritingText`) e o hint da `VoiceCageBar`.
- **OCR fiel:** `LLMManager › performHandwritingOcr` usa `buildOcrModelCandidates(config)` (até 8 modelos ranqueados) e executa 1 auto-discovery (`fetchAvailableGeminiModels`) em caso de `HTTP 404`.
- **Palm Rejection:** `trackDrawingActivity` desabilita scroll vertical enquanto há traço ativo no canvas.

---

## 2. Backlog da Área Escrita

| ID | Pri | Item | Critério de Pronto |
| :--- | :---: | :--- | :--- |
| `ESC-01` | P1 | Repassar `activeSessionTargetLanguage` em `WritingLabViewModel › analyzeConsolidatedText` → `LLMManager › analyzeWriting`; quando offline em idioma sem heurística própria, desabilitar heurística italiana e exibir aviso claro | Análise usa o idioma da sessão; idiomas sem heurística offline exibem aviso em vez de falsos erros italianos |
| `ESC-02` | P2 | Avaliar ML Kit Digital Ink Recognition sobre os `CanvasStroke` vetoriais como OCR offline opcional (mantendo Gemini como modo "fiel", com aviso de autocorreção do ML Kit) | Escrita funciona sem rede com aviso explícito de fidelidade |

---

## 3. Arquivos, Símbolos e `testTag` Canônicas

| Símbolo | `testTag` | Papel |
| :--- | :--- | :--- |
| `WritingLabScreen` (Foco e Seções) | `focus_button_canvas`, `focus_button_text`, `focus_button_both`, `card_canvas_section`, `card_text_section`, `card_analysis_result` | Controle de layout e acordeões (`minHeight >= 48.dp`) |
| `DrawingCanvas` | `drawing_canvas_view`, `button_pen_mode`, `button_eraser_mode`, `button_toggle_stylus_only`, `button_toggle_ruled_lines`, `button_undo`, `button_redo`, `button_clear`, `button_reset_pan`, `button_convert_ocr`, `card_ocr_success_feedback`, `button_view_in_draft`, `card_ocr_error_feedback` | Canvas vetorial stylus, histórico de traços e disparo OCR |
| `WritingLabScreen` (Texto e Voz) | `input_draft_text`, `chip_load_sample_writing`, `voice_cage_bar`, `button_voice_input`, `button_analyze_writing`, `button_apply_correction`, `button_clear_analysis` | Edição, ditado multilíngue e análise gramatical |
