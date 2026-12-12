# ADR 0051 — Balão-Gota Ancorado, Guia de Pronúncia PT-BR, Áudio Isolado por Taxa e Room `v17` (`E60`)

- **Data:** 2026-12-05
- **Status:** Aceita (`/auto-process` pós-`e59-fechada`)
- **Evolui:** `ADR 0040` (`word_card_cache` `v11`), `ADR 0048` (`Room v16`), [ADR 0049](0049-conversa-desempilhada-tetris-mini-sheet-e-higiene-ui-e59.md) (`ChatActiveOverlay`)
- **Contrato Associado:** [`docs/contratos/word-card-ptbr-v2.md`](../contratos/word-card-ptbr-v2.md)

---

## Contexto
Ao clicar em uma palavra no **Chat** (`ConversaScreen`), o app exibia um `AlertDialog` genérico (`bonus_word_dialog`) apenas com tradução curta e som na taxa global — sem o conceito explicado para o estudante brasileiro, sem guia de leitura fonética adaptado ao português do Brasil e sem opção rápida de ouvir a palavra devagar isoladamente. Já no **Léxico** e no **Tetris**, o `EnrichedWordCardModal` mostrava conceito e conjugação, porém exibia apenas transcrição IPA/genérica.

---

## Decisões
1. **Balão em Formato de Gota Ancorado (`WordDropPopover`) no `ChatActiveOverlay` (`RF-205`, `RNF-65`):**
   - Substitui o antigo `AlertDialog` de `selectedBonusWord` por um popover translúcido *Liquid Glass* (`DropBubbleShape` com bico orgânico apontando para a palavra tocada).
   - Calcula o posicionamento via função pura `computeWordDropPlacement(...)` (acima da palavra por padrão, invertendo para baixo perto da barra superior e clampeado dentro das margens horizontais).
   - Integra-se ao enum `ChatActiveOverlay.WORD_DROP` (1 overlay por vez na Conversa), fechando ao tocar fora, rolar a lista de mensagens ou abrir o teclado (`WindowInsets.ime`).
   - Preserva os `testTag`s já cobertos por testes existentes (`bonus_word_dialog`, `bonus_word_listen_button`, `bonus_word_save_srs_button`, `bonus_word_close_button`), adicionando tags específicas para os novos elementos (`word_drop_pronunciation_ptbr`, `word_drop_articulation_tip`, `word_drop_listen_slow_btn`, `word_drop_open_full_btn`, `word_drop_enrich_ai_btn`).
2. **Palavras Clicáveis na IA e na Correção da IA (`RF-205`):**
   - Mantém clique com cálculo de âncora (`onTextLayout` + `localToRoot`) nas bolhas da IA e estende o mesmo comportamento às palavras do trecho `correctedText` em `user_correction_diff_<id>`.
3. **Guia Fonético PT-BR + Fallback Determinístico Offline (`RF-206`, `RF-209`):**
   - `LLMManager.enrichWordCardJson` passa a aceitar `sentenceContext` sanitizado (até 240 chars) para priorizar o sentido contextual na 1ª consulta e solicita `pronunciationPtBr` (sílabas aportuguesadas com tônica em MAIÚSCULAS) + `articulationTipPtBr` (1 dica curta articulatória).
   - Cria-se `PtBrPhoneticFallback` (`core/language`, usando somente códigos ISO-639-1 em conformidade com `NoHardcodedLanguageLiteralTest`) para gerar leitura aproximada offline/local sem acionar o LLM nativo `1B–1.7B`.
4. **Áudio Isolado Automático + Taxa Transitória `1.0x` / `0.65x` (`RF-207`):**
   - O toque na palavra dispara `SpeechManager.speakIsolatedWord(word, 1.0f)` automaticamente e o balão-gota + `EnrichedWordCardModal` oferecem **🔊 Normal (`1.0f`)** e **🐢 Devagar (`0.65f`)**.
   - `HybridTtsRouter.speak(..., speedOverride)` e `SpeechManager.speakIsolatedWord(...)` propagam taxa isolada apenas para aquela síntese/cache sem modificar a velocidade global das falas do chat.
5. **Migration Aditiva `v16 → v17` & Re-enriquecimento Silencioso (`RF-208`):**
   - `MIGRATION_16_17` adiciona `pronunciationPtBr` e `articulationTipPtBr` (`TEXT NOT NULL DEFAULT ''`) em `word_card_cache`, com checagem prévia via `PRAGMA table_info` para idempotência e schema `17.json` exportado.
   - Cards antigos sem `pronunciationPtBr` abrem em `0ms` com aproximação local e atualizam silenciosamente via nuvem em segundo plano quando disponível.
   - **Plano de reversão:** colunas com `DEFAULT ''` permitem rollback seguro da UI/serviço para `e59-fechada` mantendo o arquivo SQLite legível por código que ignore colunas extras em leitura Room não destrutiva, ou restauração pelo snapshot pré-migração/backup SAF.

---

## Consequências
- Melhora imediata de compreensão conceitual, pronúncia prática e acuidade auditiva para aprendizes brasileiros sem quebrar o ritmo do diálogo.
- `WordCardCacheEntity v17` fica pronto no slot consumido pelo backup completo planejado para a **`E62`** (`RF-203`).
- Testes de E39/E50/E51/E59 permanecem 100% compatíveis pela preservação de `testTag`s e defaults opcionais nas assinaturas públicas.
