# Plano de Engenharia — Etapa 18 (E18): WritingLab Hardening — Rejeição de Palma Estrita, Ciclo de OCR & Design System Liquid Glass

> **Etapa:** E18 · **Fase:** P (`/plan`) · **Data:** 23/11/2026  
> **Modo:** `/auto-process`  
> **Pré-requisito:** `docs/01-requisitos.md` e `docs/goal.md` aprovados  
> **ADR Vinculado:** [ADR 0017](adr/0017-writing-lab-rejeicao-de-palma-e-ux.md)  

---

## 1. Problema & Diagnóstico

1. **Conflito de Scroll × Escrita com Caneta:** No modo "Apenas Caneta", embora o desenho em si ignorasse dedos, o container pai rolável (`verticalScroll`) recebia eventos do repouso da palma na tela, causando deslizamento indesejado no meio do traçado.
2. **Recomposição Excessiva & Perda de Estado:** O cálculo de Pareto e contagem de palavras eram executados a cada recomposição com regex; a alternância de foco usava booleanos soltos que permitiam estado inválido ("ambos fechados") e zeravam a escolha ao rotacionar a tela.
3. **Falta de Rejeição de Palma no Nível Compose:** Em `DrawingCanvas.kt`, enquanto o filtro `pointerInteropFilter` tratava eventos de `MotionEvent` nativo, o bloco subsequente de `pointerInput` do Compose não filtrava `PointerType.Stylus` quando `activeChanges.size == 1`, permitindo que toques residuais de dedo pudessem gerar pontos espúrios.
4. **Ciclo de Vida do OCR & Análise:** O aviso de OCR (`ocrNotice`) ficava preso na tela porque o botão de fechar só limpava uma variável local; e o callback `onClearAnalysis` não estava exposto na interface do card de resultado.

---

## 2. Arquitetura da Solução & Contratos

```mermaid
flowchart TD
    subgraph UI ["Camada UI (WritingLabScreen)"]
        FOC["WritingFocus (rememberSaveable)\nCanvas | Text | Both"]
        TRK["trackDrawingActivity(stylusOnly)\nPointerEventPass.Initial"]
        VSC["Column.verticalScroll(enabled = !isDrawingActive)"]
        SEC["CollapsibleSectionCard\nRole.Button + min 48dp"]
        BAN["NoticeBanner (LiveRegionMode.Polite)"]
        HLG["highlightSnippets\n(SpanStyle para Erros e Trocas)"]
    end

    subgraph Canvas ["Camada Canvas (DrawingCanvas)"]
        NAT["pointerInteropFilter\nTOOL_TYPE_STYLUS / size > 0.35f"]
        CMP["pointerInput Compose\nPointerType.Stylus estrito em StylusOnly"]
    end

    subgraph VM ["Camada ViewModel (WritingLabViewModel)"]
        DEB["updateDraftText\nPareto Assíncrono com Debounce"]
        OCR["dismissOcrNotice() & clearAnalysis()"]
    end

    TRK --> VSC
    FOC --> SEC
    CMP --> NAT
    BAN --> OCR
```

### Contratos & Garantias
- **Zero quebra de `testTag`:** `card_canvas_section`, `button_pen_mode`, `button_eraser_mode`, `button_undo`, `button_redo`, `button_clear`, `button_toggle_stylus_only`, `button_toggle_ruled_lines`, `card_text_section`, `input_draft_text`, `chip_load_sample_writing`, `button_analyze_writing`, `voice_cage_bar`, `button_voice_input`, `card_analysis_result`, `button_apply_correction`, `button_clear_analysis`.
- **Compatibilidade de Assinatura:** Mantém a assinatura pública completa de `WritingLabScreen` e `DrawingCanvas`, garantindo que `MainActivity.kt` e a navegação existente continuem operando sem nenhuma quebra de contrato.
- **Conformidade Liquid Glass:** Cores via `theme.colors.*`, tipografia mapeada para `LexiFonts`, dimensões mínimas de toque $\ge 48\,\text{dp}$.

---

## 3. Threat Model (STRIDE)

| Ameaça | Classificação | Mitigação Aplicada |
| :--- | :--- | :--- |
| **Spoofing / Injection via OCR** | Tampering | O texto obtido do OCR é tratado estritamente como string de rascunho de usuário (`draftText`), sem avaliação como comando ou script. |
| **Denial of Service (Jank/Travamento por Recomposição)** | Denial of Service | `countWords` iterativo sem regex O(n); `highlightSnippets` memorizado com `remember(result, theme)`; Pareto calculado sob demanda/debounce. |
| **Inconsistência de Estado do Canvas** | Tampering | A rejeição de palma estrita em `PointerType.Stylus` evita a inserção de traços corrompidos no histórico de desfazer/refazer. |

---

## 4. Plano de Tarefas (Fatias de 1 Commit)

- [ ] **T1:** Ajustes no `WritingLabViewModel.kt`: suporte a `dismissOcrNotice()` e refinamento da sincronização de rascunho/análise.
- [ ] **T2:** Hardening de Rejeição de Palma no `DrawingCanvas.kt`: checagem estrita de `change.type == PointerType.Stylus || change.type == PointerType.Eraser` quando `isStylusOnlyMode = true`.
- [ ] **T3:** Integração da refatoração de `WritingLabScreen.kt`: `WritingFocus`, `trackDrawingActivity`, `CollapsibleSectionCard`, `NoticeBanner`, `highlightSnippets` e conformidade com tokens Liquid Glass.
- [ ] **T4:** Testes unitários atualizados (`DrawingCanvasEraserAndTouchTest`) cobrindo `dismissOcrNotice`, `clearAnalysis` e rejeição estrita de toque.
- [ ] **T5:** Verificação com `bash scripts/check_design.sh` e fechamento com tag `e18-fechada`.
