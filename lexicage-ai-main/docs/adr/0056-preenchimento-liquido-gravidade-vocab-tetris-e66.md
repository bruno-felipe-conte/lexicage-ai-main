# ADR 0056 — Preenchimento Líquido Sincronizado com a Gravidade no Vocab Tetris (E66)

> **Data:** 07/12/2026  
> **Status:** Aceito (`/auto-process` E66)  
> **Requisitos:** `RF-226..RF-229`, `RNF-71`

## Contexto

Na `E64`, cada peça do Vocab Tetris passou a ser desenhada como uma silhueta contínua única (`clipPath(piecePath)`), usando um retângulo vertical fixo de baixo para cima proporcional à força de uso (`0..12`). O usuário solicitou que cada peça funcione como uma "garrafa de água" cujo preenchimento acompanha em tempo real a inclinação do aparelho no mundo real, aplicável tanto no tabuleiro expandido quanto no mini preview (Opção 2 recomendada).

## Decisões

1. **`Sensor.TYPE_GRAVITY` com fallback para `Sensor.TYPE_ACCELEROMETER`:** Giroscópio puro (`TYPE_GYROSCOPE`) mede velocidade angular e acumula *drift* sem saber onde está a vertical física. O sensor fundido `TYPE_GRAVITY` combina giroscópio + acelerômetro para fornecer o vetor de gravidade real sem exigir permissões adicionais. Quando `TYPE_GRAVITY` não existir no aparelho, usa-se `TYPE_ACCELEROMETER` filtrado; quando a projeção planar no display ficar abaixo de `1,2 m/s²` (aparelho deitado na mesa), mantém-se o último vetor estável para evitar vibração errática.
2. **Conservação real de área por clipping geométrico:** Peças como `L`, `T`, `S` e `Z` são assimétricas; apenas girar um retângulo pelo centro alteraria a porcentagem visual de preenchimento conforme o ângulo. Cada peça é composta por células unitárias alinhadas à grade, portanto calculamos a área submersa exata de um semiplano `x * gx + y * gy >= t` recortando cada célula pelo algoritmo de Sutherland-Hodgman e encontrando `t` em `12` iterações de busca binária para preservar a fração `strength` em qualquer ângulo (`0°..360°`).
3. **Física de *slosh* amortecido sem recomposição por frame:** `TetrisGravitySensor.kt` expõe `State<GravityLiquidState>` lido exclusivamente dentro dos blocos `Canvas { ... }` de `VocabTetrisMiniPreviewGrid` e `VocabTetrisBoardGrid`. Um único `SensorEventListener` é compartilhado na `ConversaScreen` apenas entre `ON_RESUME` e `ON_PAUSE`/`onDispose`, e o loop `withFrameNanos` suspende automaticamente quando `LiquidSloshSimulator.isSettled()` é verdadeiro.
4. **Acessibilidade, controle do usuário e correção de 1º idioma:** `LocalReducedMotion == true` ou o switch `"Líquido com gravidade"` (`UiPreferencesRepository.loadTetrisLiquidGravityEnabled`, padrão `true`) desligado revertem instantaneamente para `GravityLiquidState.STATIC_DOWN`. Além disso, `BaseViewModel.setTargetLanguage` passa a chamar `vocabTetrisRepository.loadOrCreateBoard(...)` para eliminar o atraso de exibição do Mini-Tetris na seleção do primeiro idioma.

## Consequências

- **Positivas:** Metáfora *Liquid Glass* reforçada de forma física em todo o Tetris, zero permissões extras, zero recomposições por frame de sensor e bateria preservada fora de foco ou em repouso.
- **Reversibilidade:** `0` migrations Room (`v17` preservado); toggle de UI instantâneo; rollback atômico via `git checkout e65-fechada`.
