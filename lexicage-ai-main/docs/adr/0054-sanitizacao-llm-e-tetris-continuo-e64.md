# ADR-0054 — Sanitização On-Device, Fallback HTTP 200 Vazio & Tetris Contínuo (`E64`)

- **Data:** 06/12/2026
- **Status:** Aceita
- **Base:** `e63-fechada` (`e87dae4`, `Room v17`)
- **Requisitos:** `RF-216..RF-219`, `RNF-68`

## Contexto e Motivação
1. Na bateria real da `E63` com modelos locais compactos (`gemma-3-1B-it-QAT-Q4_0.gguf` e `Qwen3-1.7B-Q6_K.gguf`), observou-se emissão residual de `<think>\n\n</think>`, preâmbulos meta com aspas/eco literal da frase do aluno, `translation_pt` em inglês no `"Como responder?"` (`generateReplyHints`) e, em provedores OpenRouter gratuitos, retornos `HTTP 200` com conteúdo vazio (`len = 0`).
2. Na UI da Conversa, `VocabTetrisGameBoyPanel.kt` renderizava cada célula do tetrominó como um `Box` separado com espaçamento, borda e barra individual, fazendo cada palavra parecer 4 quadradinhos isolados em vez de uma peça única contínua do Tetris.

## Decisões
1. **`RF-216` (Diálogo Direto & Sanitização Defensiva On-Device):**
   - `ContextPackBuilder.buildConversationSystemPrompt` (`compactOnDevice = true`) instrui diálogo direto sem citações/introduções (evitando exemplos literais negativos que induzem repetição em `1.7B`) mantendo `< 480` caracteres; `NativeOnDeviceLlmBackend.buildCompactNativeUserPrompt` elimina o rótulo `"Messaggio attuale dello studente:"`.
   - `NativeLlmManager.sanitizeNativeTutorReply` remove `<think>...</think>` residuais, preâmbulos meta (`"Certo! Ecco una risposta...:"`, role prefixes), fillers seguidos de eco verbatim da última mensagem multi-palavra do aluno (com capitalização limpa do restante), preservando saudações curtas de 1 palavra e payloads JSON. Aplicado em `NativeLlmManager` (`generateNativeResponse`/`streamNativeResponse`) e `LLMManager`.
2. **`RF-217` (Garantia PT-BR + Array Top-Level no `generateReplyHints`):**
   - `LLMManager.generateReplyHints` passa a instruir explicitamente `translation_pt` em Português do Brasil com exemplo curto em PT-BR (sem literais de idioma-alvo), aceita respostas em cercas Markdown, blocos `<think>` e arrays JSON top-level (`[{"target":...,"translation_pt":...}]`).
3. **`RF-218` (Fallback Automático em `HTTP 200` Vazio):**
   - `OpenAiCompatLlmBackend` (`complete` e `stream`) aplica `ThinkTagStreamFilter` sobre o conteúdo retornado em `HTTP 200` e trata resposta vazia como `LlmError.Parse`, avançando imediatamente para o próximo modelo compatível e preservando `primaryModelError` / `primaryFailure` em `FallbackChain`.
4. **`RF-219` (Silhuetas Contínuas no Vocab Tetris):**
   - `VocabTetrisGameBoyPanel.kt` agrupa células por `pieceId` via `buildContinuousTetrisPieces`, calcula contorno externo sem arestas internas compartilhadas (`traceSimplifiedBoundaryLoops` + `buildContinuousPiecePath`), aplica cantos arredondados apenas nos vértices convexos externos, preenche a força `0..12` de baixo para cima recortada ao `Path` da peça (`clipPath`), centraliza o rótulo no segmento horizontal mais largo (`widestRun`) e mantém hitboxes em todas as células da peça, todos os `testTag`s (`tetris_board_grid`, `tetris_piece_*`), `bouncingClickable`, `gentlePulse` e semântica TalkBack (`"<palavra>, <N> de 12 usos"`).

## Consequências e Reversão
- Zero migrations Room (`v17` preservado).
- Mapa arquitetural atualizado (`VocabTetrisGameBoyPanel` e `VocabTetrisEngine` adicionados em `docs/MAPA.md` e `docs/mapa.json`).
- Rollback atômico via `git checkout e63-fechada`.
