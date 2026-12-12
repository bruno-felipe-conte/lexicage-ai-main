# Meta da Etapa 60 (E60): Balão-Gota de Palavra, Pronúncia para Brasileiros & Áudio Isolado

> **Etapa:** E60 (Priorizada sobre a onda de Ajustes → `E61` e Fase 2/Backup → `E62`)  
> **Base:** `e59-fechada` (`603f4ba`, Room `v16`)  
> **Requisitos Cobertos:** `RF-205`, `RF-206`, `RF-207`, `RF-208`, `RF-209`, `RF-210`, `RNF-65`, `RNF-66`  
> **Status:** ⏳ Aguardando `"aprovado"` do usuário para liberar `/plan`

---

## 1. Objetivo da Etapa
Substituir o diálogo genérico de palavra no Chat por um **balão em formato de gota (*Liquid Glass*) ancorado na palavra tocada**, exibindo conceito contextualizado, **guia de pronúncia para falantes de PT-BR** (leitura aportuguesada com tônica destacada + dica articulatória curta) e **áudio isolado automático** (`🔊 Normal` e `🐢 Devagar ~0.65x`), integrado ao `EnrichedWordCardModal` e ao cache permanente `Room v17`.

---

## 2. Resultados Mensuráveis

| Métrica | Valor-Alvo | Como Medir |
| :--- | :--- | :--- |
| **Abertura em cache / fallback offline** | `0 ms` de rede (leitura síncrona local/cache sem bloquear UI) | Testes Robolectric/unitários `WordCardEnrichmentService` + `E60WordDropBubbleAndPtBrPronunciationTest` |
| **Fidelidade de áudio isolado** | Disparo automático `1.0x` ao tocar + `🔊 Normal (1.0x)` e `🐢 Devagar (~0.65x)` sem alterar `speechRate` global | Asserções sobre chamadas ao `SpeechManager` / `HybridTtsRouter` com restauração/isolamento da taxa global |
| **Integridade da Migration Room** | `MIGRATION_16_17` aditiva com `0` perda de cards antigos (`17.json` exportado) | Teste de migração Room `16 → 17` em `DocumentArchitectureAndMigrationI02Test` |
| **Conformidade Visual & A11y** | `scripts/check_design.sh = 0` violações; `100%` dos botões do balão-gota e modal `>= 48.dp`; `6` temas válidos | `scripts/check_design.sh` + inspeção semântica Robolectric Compose UI |
| **Regressão & Governança** | `100%` das suítes Android passando (`0` falhas/ignorados), `:app:assembleDebug` verde e `verificar-mapa.js` `EXIT 0` | `./gradlew :app:testDebugUnitTest :app:assembleDebug` + `node scripts/verificar-mapa.js` |

---

## 3. Escopo & Restrições

- **Dentro do escopo:**
  - Balão-gota ancorado no toque (`ChatActiveOverlay`) nas bolhas da IA e no texto de correção sugerido pela IA em `ConversaScreen.kt`, fechando ao tocar fora, rolar ou abrir o teclado;
  - Pronúncia PT-BR (`pronunciationPtBr` + `articulationTipPtBr`) no `LLMManager`, `WordCardEnrichmentService`, fallback determinístico offline/nativo (`1B–1.7B`) e atualização silenciosa de cards legados;
  - Áudio isolado automático + botões `🔊 Normal` e `🐢 Devagar (~0.65x)` no balão-gota e em `EnrichedWordCardModal`;
  - Rodapé `Salvar no SRS` + `Ver completo` no balão-gota, e propagação das melhorias do `EnrichedWordCardModal` para Léxico e Tetris;
  - `MIGRATION_16_17` aditiva (`word_card_cache` + `17.json`).
- **Fora do escopo:**
  - Tornar clicáveis as bolhas livres do usuário (exceto o trecho de correção da IA) ou as telas de leitura (`Storie`/`Palace`);
  - Itens da `E61` (Ajustes em 6 categorias, autodetecção de API key) e `E62` (backup completo, `OnlineTtsEngine.stop()`, `fontScale 200%`);
  - Uso de modelo local `1B–1.7B` para gerar JSON fonético offline (proibido para evitar lentidão/alucinação).
- **Riscos principais:** precisão de ancoragem da gota perto das bordas superior/laterais da `LazyColumn`; regressão da taxa global de TTS após tocar em `🐢 Devagar`; conflito de clique entre parágrafo (toggle de tradução) e palavra clicada.

---

## 4. Portões da Etapa
- **Critério de entrada:** `/goal` aprovado pelo usuário, seguido de `/plan` aprovado (arquitetura, `threat-model.md`, ADR, contratos, tarefas de 1 commit). Nenhum código antes do `/plan` aprovado.
- **Definição de Pronto (DoD):** 100% de `RF-205..RF-210` e `RNF-65..RNF-66` atendidos e testados, zero regressão acumulada (`:app:testDebugUnitTest` e `:app:assembleDebug` verdes), `scripts/check_design.sh = 0`, `verificar-mapa.js` OK, zero buracos sem registro em `docs/05-buracos.md`, evidência visual validada e tag git `e60-fechada`.
