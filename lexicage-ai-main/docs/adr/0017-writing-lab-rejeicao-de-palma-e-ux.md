# ADR 0017: Rejeição de Palma Estrita, Controle de Foco por Enum e Desacoplamento de Scroll no WritingLab

> **Status:** Aprovado (`/auto-process`)  
> **Data:** 23/11/2026  
> **Decisores:** Consultoria de Engenharia & Equipe LexiCage AI  
> **Contexto:** Etapa 18 (E18)  

---

## 1. Contexto & Problema

Durante a utilização do Laboratório de Escrita com caneta stylus em telas de tablets ou dispositivos com suporte a toque híbrido, foram identificadas fragilidades de UX:
1. Ao apoiar a palma da mão para desenhar sobre o `DrawingCanvas`, o container pai `verticalScroll` recebia eventos de movimento antes do canvas ou consumia o deslocamento, rolando a página no meio da caligrafia.
2. O controle de expansão do Canvas e do Teclado utilizava duas variáveis booleanas independentes (`isCanvasExpanded`, `isTextExpanded`), permitindo um estado inconsistente onde ambas as seções ficavam recolhidas e o controle segmentado indicava "Ambos" sem nada visível.
3. A rotação de tela zerava a escolha do usuário devido ao uso de `remember` com chave na largura.
4. Avisos de OCR ficavam persistidos na UI por falta de ação de descarte no ViewModel.

---

## 2. Decisão

1. **Enum `WritingFocus` + `rememberSaveable`:**
   Adotado o enum `WritingFocus { Canvas, Text, Both }` com propriedades derivadas `showsCanvas` e `showsText`. O estado é preservado via `rememberSaveable`, garantindo sobrevivência a rotações e recomposições sem estados vazios.

2. **Modificador `trackDrawingActivity`:**
   Criado um modificador customizado que escuta o ciclo de ponteiros em `PointerEventPass.Initial` (sem consumir os eventos) para sinalizar se há interação ativa de caneta/escrita no Canvas. O `verticalScroll(scrollState, enabled = !isDrawingActive)` é temporariamente desabilitado enquanto a caneta está em contato com a superfície.

3. **Dupla Rejeição de Palma em `DrawingCanvas`:**
   Manter o `pointerInteropFilter` para captura do tipo de hardware de `MotionEvent` e reforçar o loop Compose `awaitPointerEventScope`: quando `isStylusOnlyMode = true`, qualquer evento de toque unitário cujo `PointerType` não seja `Stylus` ou `Eraser` é descartado.

4. **Componentização Acessível:**
   Unificar os cards expansíveis em `CollapsibleSectionCard` com `Role.Button`, `stateDescription` para leitores de tela e alvos de toque mínimos de 48dp (WCAG 2.2 AA).

---

## 3. Consequências

- **Positivas:**
  - Experiência de escrita fluida sem deslizamento involuntário da tela ao descansar a mão.
  - Eliminação de janks e recomposições custosas via contagem de palavras otimizada e memoização de snippets de correção.
  - Conformidade estrita com o Design System Liquid Glass e acessibilidade TalkBack.
- **Negativas/Atenções:**
  - Em versões futuras de Compose UI com `autoCorrectEnabled` suportado nativamente na API do TextField, a propriedade deve ser habilitada para evitar correção ortográfica antecipada do teclado.
