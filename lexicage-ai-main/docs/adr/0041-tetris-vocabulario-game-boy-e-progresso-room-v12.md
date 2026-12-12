# ADR 0041 — Tetris de Vocabulário "Game Boy" na Conversa & Progresso Room `v12`

- **Data:** 01/12/2026
- **Status:** Aceito (Etapa `E51` via `/auto-process`)
- **Contexto:** `RF-127`, `RF-128`, `RF-129`, `RF-130`, `RF-131`, `RF-132`, `RNF-45` e contrato `E50 → E51`.

## Decisão
1. **Gerador por Backtracking sem Buracos + Fallback Determinístico:**
   - Preenche grades `8×6`, `8×8` (padrão) e `8×12` usando os 7 tetrominós (`I, O, T, S, Z, J, L`) e rotações com poda por componentes conectados múltiplos de `4`. Se atingir o teto de `2500` iterações, cai em bloco determinístico `2×2`/`1×4`, garantindo **0 buracos** e exatamente `(cols × rows) / 4` peças.
2. **Progresso `0..12` no `Lema` + Tabela Anti-Desperdício (`v11 → v12`):**
   - `MIGRATION_11_12` adiciona `practiceUses` e `lastPracticedAt` em `lemas` (com default `0`) e cria as tabelas aditivas `vocab_tetris_word_progress` e `vocab_tetris_boards`.
   - Palavras praticadas no Chat (texto/voz, máx. `+1` por turno por palavra), Escrita e FSRS somam `+1` direto no `Lema` e também em `vocab_tetris_word_progress`, preservando avanços para níveis infinitos futuros mesmo quando a palavra não está no tabuleiro atual.
   - A cor da peça nunca é salva; é derivada em tempo real do nível `0..12` (`cinza → azul → verde cheio`), podendo aplicar esmaecimento visual opcional (desligado por padrão) sem desfazer linhas eliminadas.
3. **Eliminação de Linha, Gravidade por Coluna & Telinha "Game Boy":**
   - Linha completa (`cols` células em `12/12`) é removida e blocos acima descem por coluna mantendo `pieceId` e `word` mesmo em peças partidas.
   - No topo da `ConversaScreen`, botão dedicado (desligado por padrão) exibe a telinha Game Boy em 3 tamanhos (`SMALL`/`MEDIUM`/`LARGE`) + modo `Fundo Translúcido` opcional com fade vertical que preserva nitidez na parte inferior do chat. Tocar qualquer peça abre o `EnrichedWordCardModal` da `E50`.

## Plano de Reversão (`v12 → v11`)
- Rollback imutável para `e50-fechada` ou exclusão aditiva de `vocab_tetris_word_progress` e `vocab_tetris_boards` (`lemas.practiceUses` tem `DEFAULT 0` retrocompatível).
