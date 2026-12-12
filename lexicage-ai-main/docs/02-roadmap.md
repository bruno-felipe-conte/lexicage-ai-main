# Roadmap em Ondas do Projeto: LexiCage AI

> **Ciclo:** PDCA Macro  
> **Status:** Ativo  
> **Última Atualização:** 17/11/2026  

---

## 1. Visão Geral das Ondas

```mermaid
flowchart LR
    E0["Etapa 0: Fundação Discovery (Fechada)"] --> E1["Etapa 1: Portabilidade Liquid Glass & Balões (Fechada: e1-fechada)"]
    E1 --> E2["Etapa 2: Redesign Nativo dos Plugins em Compose (Fechada: e2-fechada)"]
    E2 --> E3["Etapa 3: Plugins Onda 2, Conectores & Áudio Avançado (Fechada: e3-fechada)"]
    E3 --> E4["Etapa 4: Otimização Gráfica, Offline & Release Final (Fechada: e4-fechada)"]
    E4 --> E2_5["Etapa 2.5: Caligrafia, Palm Rejection & Stroke Eraser (Fechada: e2.5-fechada)"]
    E2_5 --> E5["Etapa 5: Refração Real do Liquid Glass & Overlay Flutuante (Em Execução: /auto-process)"]
```

---

## 2. Detalhamento da Etapa 1 (Concluída)

### Etapa 1 (E1): Guia Canônico de Portabilidade do Design System, Balões Fluidos & Renders de Plugins
- **Status:** **Fechada (`e1-fechada`)**
- **Objetivo Cumprido:** Documentar os mecanismos de funcionamento do *Liquid Glass* (Cilindro Translúcido com Água Dentro), matriz dos 6 temas claros/escuros, Starter Kit multiplataforma (Jetpack Compose, CSS/Tailwind e SwiftUI), resolução do corte de textos via `LiquidAdaptiveBubble` e redesign das 6 interfaces no Stitch Canvas com 100% de feedback incorporado.
- **Requisitos Cobertos:** `RF-09`, `RF-10`, `RF-11`, `RF-12`, `RNF-01`, `RNF-02`, `RNF-03`, `RNF-04`, `RNF-06`, `RNF-07`.
- **Dependências:** `docs/01-requisitos.md` aprovado.
- **Entregáveis da Etapa:**
  1. Manual técnico mestre em [`docs/guia-liquid-glass-portabilidade.md`](guia-liquid-glass-portabilidade.md).
  2. Anatomia visual e física em 4 camadas ópticas (menisco superior, desfoque perolado, borda volumétrica e física de mola).
  3. Matriz exata de cores dos 6 temas (3 claros e 3 escuros) com contraste WCAG 2.2 AA e lógica de inversão de luz.
  4. Starter Kit multiplataforma com 3 componentes fundamentais (*Floating Liquid Dock*, *Liquid Glass Card* e *Floating Input Bar*) em Jetpack Compose, CSS/Tailwind e SwiftUI.
- **Contrato de Saída de E1 (promessa para E2):**
  - Guia técnico completo e auditado, permitindo que qualquer desenvolvedor ou agente replique a estética do LexiCage AI em novos projetos sem depender do código legado.
  - Zero menção a sliders de calibração ou controles de laboratório óptico.
  - Código dos snippets validado e compilável/executável nas 3 stacks.
- **Slots Abertos para E2:**
  - `SlotDesignPortability`: convenções de tokenização e menisco reutilizáveis nos balões adaptativos e nos workspaces de plugins.

---

## 3. Detalhamento da Etapa 2 (Concluída)

### Etapa 2 (E2): Refatoração Nativa dos Workspaces & Plugins em Jetpack Compose
- **Status:** **Fechada (`e2-fechada`)**
- **Objetivo Cumprido:** Refatoração integral dos componentes e telas dos workspaces nativos no código Kotlin/Compose (`PluginStoreScreen.kt`, `StorieFilosofiaWorkspace.kt`, `FSRSFlashcardsWorkspace.kt`, `ImitazioneShadowingWorkspace.kt`, `VocabolarioExplorerWorkspace.kt`, `DialoghiContextualWorkspace.kt`) atingindo 100% de paridade com o design aprovado nos protótipos Stitch da E1 sob o padrão Liquid Glass, sem redundâncias, com curvas acústicas contínuas Bézier e duplo balão literário simultâneo.
- **Requisitos Cobertos:** `RF-01`, `RF-02`, `RF-03`, `RF-04`, `RF-05`, `RF-06`, `RF-07`, `RF-08`, `RNF-01`, `RNF-02`, `RNF-03`, `RNF-04`, `RNF-05`.
- **Dependências:** `e1-fechada` concluída e aprovada pelo usuário.
- **Entregáveis da Etapa:**
  1. `PluginStoreScreen.kt`: Cápsula única `LexiSegmentedControl` (14.dp, 1dp border, seleção de acento) preservando todos os `testTag`s (`plugin_filter_*`).
  2. `FSRSFlashcardsWorkspace.kt`: Hero Liquid Glass Card (24.dp, specular highlight, lemma 30.sp, chip IPA, pílula discreta de estabilidade/dificuldade, sem cabeçalhos redundantes).
  3. `ImitazioneShadowingWorkspace.kt`: Componente Canvas `ContinuousAcousticWaveform` desenhando curvas cúbicas de Bézier em 60fps reativas ao RMS com badge de concordância (94%).
  4. `StorieFilosofiaWorkspace.kt`: Mecanismo dual-balloon em que o clique na palavra exibe imediatamente o modal com tradução léxica/IPA e expande simultaneamente o espelho em português.
  5. `VocabolarioExplorerWorkspace.kt` e `PluginRegistry.kt`: Remoção da trava de "5.000 palavras" e transição para "Dicionário & Explorador Lexical" expansível.
  6. `DialoghiContextualWorkspace.kt`: Balão de fala do usuário com alto contraste `userTextColor` (`#140F0C` em temas escuros) e tipografia média (> 11:1).
  7. 0 violações no linter de design (`scripts/check_design.sh`).
  8. 53 testes unitários verdes em `testDebugUnitTest`.
- **Contrato de Saída de E2 (promessa para E3):**
  - Telas nativas de workspaces 100% integradas ao Liquid Glass Design System.
  - Tag git `e2-fechada` criada como ponto de restauração imutável.
- **Slots Abertos para E3:**
  - `SlotPluginConnector`: contratos e slots de ciclo de vida para sincronizadores externos (Anki, Notion, Obsidian).
  - `SlotAudioLab`: slots para sincronização lírica (karaokê) e prosódia avançada.

---

## 4. Detalhamento da Etapa 3 (Concluída)

### Etapa 3 (E3): Plugins Onda 2, Conectores Externos & Áudio Avançado
- **Status:** **Fechada (`e3-fechada`)**
- **Objetivo Cumprido:** Desacoplamento dos 5 workspaces da Onda 2 para módulos dedicados sob a estética Liquid Glass, integração de `TtsAudioCache` em `SpeechManager.kt` para resposta imediata de pronúncias, suíte de testes de acessibilidade e contraste WCAG 2.2 AA (`ThemeContrastAccessibilityTest`) e validação estrita de segurança HTTPS em webhooks.
- **Requisitos Cobertos:** `RF-13`, `RF-14`, `RF-15`, `RF-16`, `RNF-01`, `RNF-02`, `RNF-04`, `RNF-05`, `RNF-08`, `BUR-03`, `BUR-04`.
- **Dependências:** `e2-fechada` concluída.
- **Contrato de Saída de E3 (promessa para E4):**
  - Módulos `AnkiNotionConnectorWorkspace`, `ObsidianVaultSyncWorkspace`, `LyricWordSyncWorkspace` e `ShadowingProsodyLabWorkspace` operando perfeitamente.
  - Zero violações em `scripts/check_design.sh`.
  - 59 testes unitários verdes em `testDebugUnitTest`.
  - Tag git `e3-fechada`.
- **Slots Abertos para E4:**
  - `SlotDistribution`: empacotamento offline final, documentação de release e otimizações de runtime.

---

## 5. Detalhamento da Etapa 4 (E4)

### Etapa 4 (E4): Otimização Gráfica, Operação 100% Offline e Release Final
- **Status:** **Fechada (`e4-fechada`)**
- **Objetivo:** Otimização de GPU e estabilidade Compose a 60/120 fps, garantia de operação 100% autônoma on-device sem dependência de rede, auditoria de segurança MASVS/STRIDE (sanitização de componentes, isolamento de IPC e regras ProGuard/R8) e fechamento do ciclo PDCA com tag `e4-fechada` e release final.
- **Requisitos Cobertos:** `RF-17`, `RF-18`, `RF-19`, `RF-20`, `RNF-01`, `RNF-02`, `RNF-04`, `RNF-05`, `RNF-06`, `RNF-09`, `RNF-10`.
- **Dependências:** `e3-fechada` concluída e aprovada.
- **Entregáveis da Etapa:**
  1. Estabilidade de recomposição e performance de rolagem 60/120 fps via `@Immutable`/`@Stable` em modelos e chaves `key` explícitas em listas.
  2. Isolamento offline completo: chat local GGUF (`llama.cpp`), banco SQLite local e cache de áudio TTS persistente.
  3. Auditoria de manifesto Android (componentes com `android:exported="false"`, permissões estritas) e ProGuard/R8 para ofuscação/minimização.
  4. Suíte de regressão verde (60+ testes passando) e 0 violações em `scripts/check_design.sh`.
  5. Tag git `e4-fechada` e geração de APK final otimizado.
- **Contrato de Saída de E4:**
  - Produto estável, performático, 100% offline-ready e em total conformidade com a Constituição de Engenharia.

---

## 6. Detalhamento da Etapa 2.5 (E2.5 - Em Execução)

### Etapa 2.5 (E2.5): Caligrafia, Rejeição de Palma Estrita, Stroke Eraser & OCR Feedback
- **Status:** **Fechada (`e2.5-fechada`)**
- **Objetivo:** Refinar o Laboratório de Caligrafia (`WritingLabScreen` e `DrawingCanvas`):
  1. `RF-21`: Inserção direta do texto reconhecido pelo OCR no box de digitação manual (Text Area), expandindo-o e rolando suavemente até ele com notificação transparente.
  2. `RF-22`: Exibição de mensagem clara de erro caso o OCR falhe (sem conexão, chave inválida ou erro na API), mantendo todos os traços do Canvas preservados.
  3. `RF-23`: Modo Caneta Exclusiva (Palm Rejection) ativável por toggle na toolbar do Canvas. Quando ativo, toques de 1 dedo ou repouso da palma são 100% rejeitados para desenho, permitindo apenas a caneta/stylus desenhar traços.
  4. `RF-24`: Isolamento do filtro de toque estritamente à área retangular do Canvas de desenho. Botões da toolbar e abas continuam acessíveis ao toque por dedo.
  5. `RF-25`: Borracha inteligente de traço individual (`Stroke Eraser`) que apaga somente o traço em que a borracha encostar, com suporte integral a Desfazer (`Undo`) e Refazer (`Redo`).
- **Requisitos Cobertos:** `RF-21`, `RF-22`, `RF-23`, `RF-24`, `RF-25`, `RNF-11`, `RNF-12`, `RNF-13`.
- **Dependências:** `docs/01-requisitos.md` atualizado e aprovado.
- **Entregáveis da Etapa:**
  1. Atualização de `DrawingCanvas.kt` com suporte a `isStylusOnlyMode`, detecção de intersecção/proximidade para `Stroke Eraser` e filtro estrito de dedo.
  2. Atualização de `WritingLabScreen.kt` e `WritingLabViewModel.kt` com feedback imediato de OCR e expansão/foco no box de digitação manual.
  3. Testes unitários cobrindo o filtro de toque de caneta/dedo, a remoção individual de traços na borracha e o fluxo de erro/sucesso do OCR.
  4. 0 violações em `scripts/check_design.sh`.
  5. Tag git `e2.5-fechada` e APK atualizado `v1.4.2`.
- **Contrato de Saída de E2.5:**
  - Área de escrita fluida e livre de toques acidentais da mão em tablets com stylus.
  - Conversão em texto totalmente transparente e com visualização imediata no rascunho digitado.

---

## 7. Detalhamento da Etapa 5 (E5 - Em Execução)

### Etapa 5 (E5): Refração Óptica Real do Liquid Glass, Overlay Flutuante & Menisco Perolado
- **Status:** **Em Execução Autônoma (`/auto-process`)**
- **Objetivo:** Implementar a refração líquida, translucidez perolada e sobreposição flutuante real:
  1. `RF-26`: Flutuação Overlay Total: o conteúdo rola de ponta a ponta na tela inteira passando fisicamente por trás da barra de abas (`LexiGlassBottomDock`) e da barra de topo (`LexiTopBar`), sem corte de innerPadding do Scaffold.
  2. `RF-27`: Refração e translucidez no dock inferior: opacidade vítrea de 70% a 76%, menisco de reflexo d'água perolado superior, borda chanfrada e pílula elástica deslizante translúcida.
  3. `RF-28`: `LexiTopBar` translúcida flutuante com acabamento perolado, menisco luminoso e borda inferior de refração.
  4. `RF-29`: `LiquidGlassInputBar` flutuante na tela de conversa, com cápsula vítrea líquida.
  5. `RF-30`: Toolbar do Canvas de Caligrafia em cápsula vítrea líquida com menisco.
- **Requisitos Cobertos:** `RF-26`, `RF-27`, `RF-28`, `RF-29`, `RF-30`, `RNF-01`, `RNF-03`, `RNF-04`, `RNF-06`, `RNF-14`, `RNF-15`.
- **Dependências:** `e2.5-fechada` concluída e aprovada.
- **Entregáveis da Etapa:**
  1. `MainActivity.kt`: Reorganização do layout do Scaffold para modo Overlay Flutuante (conteúdo em tela cheia com padding inferior de 88dp e superior de 72dp nas listas, permitindo rolagem por trás das barras).
  2. `LexiDesignComponents.kt`: Atualização de `LexiGlassBottomDock` e `LexiGlassInputBar` com translucidez autêntica (`alpha = 0.72f`), reflexo especular de menisco em gradiente horizontal e borda volumétrica bicolor.
  3. `LexiTopBar.kt`: Atualização da barra superior para `tokens.surfaceTranslucent.copy(alpha = 0.74f)` com menisco luminoso.
  4. Suíte de testes atualizada e 0 violações em `scripts/check_design.sh`.
  5. Tag git `e5-fechada` e APK `v1.4.3`.
- **Contrato de Saída de E5:**
  - Percepção imediata e inequívoca da refração e translucidez líquida ao rolar qualquer tela do aplicativo.

---

## 8. Detalhamento da Etapa 7 (E7 — Em Execução Autônoma `/auto-process`)

### Etapa 7 (E7): Revelação Progressiva no Chat, Cadência SRS (`post_turn_hook`) & Palácio da Memória (A1→C1)
- **Status:** **Em Execução Autônoma (`/auto-process`)**
- **Objetivo:** Implementar as 3 fases do plano técnico e de produto no aplicativo Android nativo:
  1. **Fase 1 (Ritmo, Memória & Contrato JSON):**
     - `MIGRATION_6_7` aditiva no `LexiCageDatabase` (v7) adicionando campos de turno progressivo em `mensagens` (`correctedText`, `needsCorrection`, `replyTranslation`, `mainTipJson`, `suggestedVocabJson`) e campos SRS/Palácio em `lemas` (`dueAt`, `intervalDays`, `repetitions`, `clarityTier`, `cefrRoom`).
     - `ContextPackBuilder` + `TutorTurnParser` retrocompatíveis suportando `reply_text`, `reply_translation`, `corrected_text`, `needs_correction` (com fallback seguro `false` / comparação normalizada sem pontuação/maiúsculas), `main_tip`, `word_glosses` (filtrando triviais) e `suggested_vocabulary`.
     - Cadência SRS: novos lemas nascem com `dueAt = now + 12h` (`intervalDays = 1, repetitions = 0`); `post_turn_hook` dispara apenas quando `turnCount > 0 && turnCount % 4 == 0`, com teto de **3 revisões por sessão de 15 minutos**.
  2. **Fase 2 (Limpeza do Chat em `ConversaScreen.kt`):**
     - **Balão do Usuário:** Exibe texto original + indicador discreto de lápis se `needsCorrection == true`; toque expande diff inline / frase corrigida + TTS (`48.dp`).
     - **Balão do Tutor:** Exibe apenas `replyText` + botão TTS (`48.dp`); rodapé com 3 pílulas de `48.dp` (`Traduzir`, `Dica`, `Glossário`) mutuamente exclusivas (apenas 1 painel aberto por vez) com `spring(stiffness = 420f, dampingRatio = 0.72f)`.
     - **Card SRS Inline Não-Bloqueante (`post_turn_hook`):** Renderizado entre o último turno e o input sem travar digitação; botões `Difícil / Lembrei / Fácil` (`>= 48.dp`) colapsam o card para selo `"Revisado: +X dias"`.
     - **Chips de `suggested_vocabulary`:** Até 4 chips (`>= 48.dp`) flutuando `8.dp` acima da `LexiGlassInputBar`; toque insere no texto e recolhe suavemente ao digitar $> 2$ palavras.
  3. **Fase 3 (Palácio da Memória em `LexicoScreen.kt`):**
     - Seletor `LexiSegmentedControl` no topo (`📋 Lista & Pareto` vs. `🏛️ Palácio da Memória`).
     - 5 Cômodos CEFR (`Vestíbulo A1`, `Biblioteca A2`, `Galeria B1`, `Observatório B2`, `Torre C1`) com contadores e visual por `clarityTier` (1: borda tracejada 50% alpha; 2: sólida sutil 75% alpha; 3: definida 100%; 4: borda acento + selo consolidado).
     - Toque em qualquer palavra abre modal `LexiGlassModalContainer` (`24.dp`) com significado, TTS (`48.dp`), frase de contexto e botão **"Praticar no Chat"** (`48.dp`) que navega para a aba **Conversa** pré-carregando a palavra nos chips de sugestão.
- **Requisitos Cobertos:** `RF-34` a `RF-39`, `RNF-18`, `RNF-19`.
- **Contrato de Saída de E7:** `scripts/check_design.sh` com 0 violações, 100% dos testes unitários e E2E verdes, tag `e7-fechada` e APK `lexicage-ai-v1.4.5-debug.apk`.

---

## 9. Detalhamento da Etapa 7.1 (E7.1 — Em Execução)

### Etapa 7.1 (E7.1): Refinamento Ergonômico do Chat, Acessibilidade WCAG no Palácio & Estados Vazios nos Cômodos CEFR
- **Status:** **Planejada / Em Execução (`/discover` concluído)**
- **Objetivo:** Aplicar os 6 refinamentos identificados na auditoria de design, acessibilidade e usabilidade:
  1. `RF-31` (Contraste no `clarityTier` do Palácio): Texto da palavra e tradução sempre em 100% de opacidade (`colors.textPrimary` e `textSecondary`). Efeito de névoa aplicado exclusivamente no background translúcido, borda tracejada e badge de Tier, assegurando WCAG 2.2 AA em todos os 6 temas.
  2. `RF-32` (Exclusão Mútua & Botão Adiar no SRS): Ocultar `suggested_vocabulary_row` quando `post_turn_srs_card` estiver visível; incluir botão de fechar/adiar ("Agora não" / `✕`) com alvo $\ge 48\,\text{dp}$ que oculta o card sem alterar `dueAt` nem disparar selo de revisado.
  3. `RF-33` (Chip Pinned no "Praticar no Chat" com Limpeza ao Enviar): Palavra do Palácio fixada acima do input sem recolher por contagem de palavras; recolhe por `contains()`, descarte manual ou automaticamente após o envio (`onSendMessage`), cobrindo conjugações e verbos irregulares.
  4. `RF-34` (Expansão Textual sem Overshoot): `dampingRatio = Spring.DampingRatioNoBouncy` (1.0f) na animação vertical do container de conteúdo textual das pílulas do tutor, eliminando jitter no scroll.
  5. `RF-35` (Alvo de Toque 48dp no Selo de Correção): `user_correction_badge_*` com dimensão mínima de toque de 48dp (`heightIn(min = 48.dp)`).
  6. `RF-36` (Empty State Convidativo nos Cômodos CEFR): Exibir `LexiSurfaceCard` convidativo e incentivador quando o usuário filtrar diretamente por cômodos vazios; manter cômodos vazios compactos na visão `Todos`.
- **Requisitos Cobertos:** `RF-31`, `RF-32`, `RF-33`, `RF-34`, `RF-35`, `RF-36`, `RNF-01`, `RNF-03`, `RNF-04`, `RNF-05`.
- **Contrato de Saída de E7.1:**
  - 0 violações em `scripts/check_design.sh`.
  - 100% dos testes unitários e de integração verdes.
  - Alvos de toque $\ge 48\,\text{dp}$ estritos.
  - Tag git `e7.1-fechada`.

---

## 10. Detalhamento da Etapa 8 (E8 — Concluída `e8-fechada`)

### Etapa 8 (E8): Redesign "Atelier Editorial Ancorado" (Sólido, Sem Barras Flutuantes, 6 Temas Claros/Escuros)
- **Status:** **Fechada (`e8-fechada`)**
- **Objetivo Cumprido:** Transição das barras flutuantes Liquid Glass em overlay para `Column` estruturada (`LexiTopBar` ancorada $\rightarrow$ `Box(Modifier.weight(1f))` $\rightarrow$ `LexiGlassBottomDock` ancorado), superfícies 100% opacas (`colors.surface` e `colors.card`), bordas hairline `1.dp` (`colors.border`), escala travada de cantos (`20/16/12/8.dp`) e validação ao vivo no emulador Android `Medium_Phone_API_37.0` (`emulator-5554`) nos 3 temas claros e 3 temas escuros.
- **Requisitos Cobertos:** `RF-40`, `RF-41`, `RF-42`, `RF-43`.

---

## 11. Detalhamento da Etapa 9 (E9 — Concluída `e9-fechada`)

### Etapa 9 (E9): Motor FSRS-4.5 Real, Integridade Room v8 (`MIGRATION_7_8`), `TextAnalyzer` $O(V)$ & Modularização de `LexicoScreen`
- **Status:** **Fechada (`e9-fechada`)**
- **Objetivo:** Corrigir integralmente os 7 bugs críticos de comportamento, os problemas de qualidade lexical/dados e a arquitetura de estado da UI:
  1. **Motor FSRS-4.5 Real (`FSRS.kt` + `RetentionState` unificado `0..3`):**
     - `nextRecallStability`: multiplicação correta `safeS * (1.0 + growth)` em vez de soma.
     - `nextForgetStability`: fórmula oficial de lapso `min(w[11] * d^(-w[12]) * ((s + 1)^w[13] - 1) * exp(w[14] * (1 - r)), s)`.
     - `review()`: checar `card.reps == 0` **antes** de `r == 1`; preservar precisão total `Double` sem arredondar ao persistir; agendar `dueAt` para o início do próximo dia local (`04:00` local) quando `intervalDays >= 1`, ou `now + 10 min` quando `r == 1` (`AGAIN`).
     - Escala única `0..3` derivada de `reps` e `stability` (`deriveRetentionState(reps, stability)`: `reps == 0 -> 0 (Nova)`, `S < 3.0 -> 1 (Em Revisão)`, `S < 21.0 -> 2 (Consolidada)`, `S >= 21.0 -> 3 (Dominada)`).
  2. **Room v8 (`MIGRATION_7_8`) & Fim do `CASCADE` Destrutivo:**
     - `DocumentoDao`: substituir `OnConflictStrategy.REPLACE` por `OnConflictStrategy.IGNORE` + `@Update` (`upsertDocumento`), impedindo que recarregar `doc_default` ou salvar palavra em `doc_chat_bonus` dispare `DELETE CASCADE` nos lemas.
     - `Lema`: adicionar `language`, `stability`, `difficulty`, `lastReviewAt`, `lapses`, `isFavorite`, `isDifficult` e índices `Index("dueAt")`, `Index("cefrRoom")`, `Index(value = ["language", "lema"])`.
     - Criar tabela `LemaOcorrencia` (`lema_ocorrencias`) desacoplando o progresso SRS do lema dos documentos onde ele aparece.
  3. **Fila Reativa no Banner de Revisão & Plano Diário Persistido:**
     - Substituir `activeReviewIndex` por fila reativa `lemmas.filter { it.retentionState >= 1 && it.dueAt <= now }.sortedBy { it.dueAt }`, com 3 botões FSRS (`Errei`, `Lembrei`, `Fácil`, todos $\ge 48\,\text{dp}$).
     - Persistir os IDs do Plano Diário 3+2 por data (`epochDay`) para que a meta do dia não deslize indefinidamente.
  4. **`TextAnalyzer` Puro em $O(V)$ & Qualidade Lexical:**
     - Tratar elisões/apóstrofos italianos (`l'`, `dell'`, `nell'`, `all'`, `un'`, `d'`) sem gerar falsos lemas `dell`/`nell` e preservando a frase original com apóstrofos para `fraseExemplo`.
     - Expandir stopwords funcionais, remover `startsWith` falsos-positivos (`faccia/fare`, `vento/venire`, `sapore/sapere`), usar `groupBy` em $O(V)$, pontuar todos os candidatos antes de cortar nos top $N$ e eliminar o placeholder `"termo: $baseLemma"`.
     - Proteger `ingestDocument` contra arquivos binários/PDF brutos/XML (`window_dump.xml`), normalizar slugs com `Normalizer.Form.NFD` + `\p{L}\p{N}`, corrigir `matchSpokenInput` com fronteira de palavra e incluir todos os campos no `exportAsJson` / `exportAsAnkiCsv`.
  5. **Arquitetura Compose (`LexicoScreen.kt` & `VocabularyRepository.kt`):**
     - `SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler` e `context.applicationContext` em `VocabularyRepository`.
     - `rememberSaveable` para estados de filtro/modo/busca, `selectedPalaceLemmaId` vivo, `groupBy { it.cefrRoom }` memoizado e extração de `QuickReviewBanner`, `PalaceContent` e `LemmaListContent`.
- **Requisitos Cobertos:** `RF-44`, `RF-45`, `RF-46`, `RF-47`, `RF-48`, `RNF-20`.
- **Contrato de Saída de E9:** `0` violações em `scripts/check_design.sh`, `FsrsAndTextAnalyzerUnitTest` + `ProgressiveChatAndPalaceE2ETest` 100% verdes, validação no `emulator-5554`, tag `e9-fechada` e APK `lexicage-ai-v1.4.7-debug.apk`.

---

## 12. Detalhamento da Etapa 10 (E10 — Concluída `e10-fechada`)

### Etapa 10 (E10): Enriquecimento em Lote via LLM, Extração Nativa de PDF (`pdfbox-android`), Modularização UI/Room & Pré-Voo `/release`
- **Status:** **Fechada (`e10-fechada`)**
- **Objetivo:**
  1. `RF-49`: `LemmaTranslationEnricher` em lote JSON (máx. 20 lemas) preenchendo traduções pendentes (`traducao == ""`) via `LLMManager` com falha silenciosa offline.
  2. `RF-50`: `PdfTextExtractor` on-device via `com.tom-roush:pdfbox-android:2.0.27.0` (limite 10 MB / 100 págs) integrado ao `+ Importar Doc`.
  3. `RF-51`: Modularização física de `LexicoScreen.kt` em `com.example.ui.lexico` (`QuickReviewBanner.kt`, `PalaceContent.kt`, `LemmaListContent.kt`) e 100% I18n (`PT/IT`).
  4. `RF-52`: Projeção leve em `LemaDao` + carga sob demanda de variações e remoção da classe legada duplicada `Flashcard.kt`.
  5. `RNF-21`: Pré-voo `/release` com plano de reversão da `MIGRATION_7_8`, APK `v1.4.8` validado no emulador e tag `e10-fechada`.
- **Requisitos Cobertos:** `RF-49`, `RF-50`, `RF-51`, `RF-52`, `RNF-21`.

---

## 10. Detalhamento da Etapa 18 (E18 — Concluída)

### Etapa 18 (E18): WritingLab Hardening — Rejeição de Palma Estrita, Ciclo de OCR & Design System Liquid Glass
- **Status:** **Fechada (`e18-fechada`)**
- **Objetivo Cumprido:**
  1. `RF-49`: `WritingLabScreen.kt` robusto com enum `WritingFocus` (`Canvas`, `Text`, `Both`) sob `rememberSaveable`, modificador `trackDrawingActivity` para desacoplar o scroll pai durante a caligrafia, destaque de snippets de erros/trocas com `highlightSnippets`, aviso de análise obsoleta ao digitar e botão acessível "Limpar análise".
  2. `RF-50`: Rejeição de Palma Estrita em `DrawingCanvas.kt` filtrando rigorosamente `PointerType.Stylus` e `PointerType.Eraser` em `isStylusOnlyMode`.
  3. `RF-51`: Ciclo de vida de OCR com `dismissOcrNotice()` e `clearAnalysis()` no `WritingLabViewModel.kt` e contagem eficiente de palavras `countWords` sem regex.
  4. `RNF-13`: Conformidade de alvos $\ge 48\,\text{dp}$ e zero violações em `scripts/check_design.sh`.
- **Contrato de Saída de E18:**
  - Zero quebra de contratos públicos de tela e ViewModel.
  - 0 violações em `bash scripts/check_design.sh`.
  - Tag git `e18-fechada`.

---

## 13. Roadmap do Ciclo `v2.0.0` (Etapas `E24–E27`) — OCR 100% Offline & Graduação dos Módulos `Beta` (`I-08`)

> **Dependência de Entrada:** `e23-fechada` (`v1.9.0`, 49 suítes / 222 testes verdes, Room v9 estável).  
> **Restrição Global (`RNF-22`):** 0 migrations Room — persistência leve via `SharedPreferences` (`SecretCipher` para segredos) e arquivos JSON em `filesDir`.

### Etapa 24 (`E24` — Detalhada): OCR 100% Offline com ML Kit Digital Ink Recognition
- **Objetivo:** Habilitar reconhecimento de escrita manuscrita 100% offline no `DrawingCanvas` nos 7 idiomas de `LanguagePreset`, com captura de timestamps reais por ponto e download sob demanda dos modelos Digital Ink (~20 MB/idioma).
- **Requisitos Cobertos:** `RF-53`, `RF-54`, `RNF-22`, `RNF-24`, `RNF-25`.
- **Dependências:** `e23-fechada` + artefato oficial `com.google.mlkit:digital-ink-recognition` (versão confirmada na documentação oficial no `/plan`).
- **Contrato entre Etapas (`E24 → E25`):**
  - **E24 entrega:** `CanvasStroke` com `timestamps: List<Long>`, serviço `OfflineDigitalInkOcrService` isolado com interface/contrato testável em `com.example.data.ocr`, status de modelo por idioma (não baixado / baixando / pronto / erro), botão `button_convert_ocr` habilitado offline no `DrawingCanvas` e testes `OfflineDigitalInkOcrE24Test` + tag `e24-fechada`.
  - **E25 exige:** `e24-fechada` verde, zero regressão em `WritingLab` e `scripts/check_design.sh` = 0 violações.
- **Slot Aberto Previsto:** Interface `OfflineHandwritingRecognizer` pronta para futuros motores locais sem alterar `DrawingCanvas` ou `WritingLabViewModel`.

### Etapa 25 (`E25` — Detalhada): `ObsidianVaultSync` — SAF `OpenDocumentTree` & Notas Atômicas Incrementais
- **Objetivo:** Graduar o módulo `ObsidianVaultSync` (`isExperimental = false`), substituindo o caminho texto livre por seletor real de pasta SAF (`OpenDocumentTree` + permissão persistível) e gravando 1 arquivo `.md` atômico por lema com atualização incremental segura (`lexicage_managed: true`).
- **Requisitos Cobertos:** `RF-55`, `RF-56`, `RNF-22`, `RNF-23`, `RNF-24`, `RNF-25`.
- **Dependências:** `e24-fechada` + `androidx.documentfile:documentfile` (confirmada na documentação oficial no `/plan`).
- **Contrato entre Etapas (`E25 → E26`):**
  - **E25 entrega:** `ObsidianVaultExporter` puro/testável (frontmatter YAML com `lexicage_managed: true`, wikilinks `[[...]]`, proteção contra sobrescrita de notas manuais), persistência de URI SAF com tratamento de revogação sem crash, `PluginRegistry` graduando `obsidian_vault_sync` (`isExperimental = false`), testes `ObsidianVaultSyncE25Test` + tag `e25-fechada`.
  - **E26 exige:** `e25-fechada` verde e padrão reutilizável de persistência leve de metadados de sync em `PluginRegistry`.
- **Slot Aberto Previsto:** Helpers de exportação/metadados de sync de plugins em `com.example.data.plugins` reutilizáveis por `E26` (`AnkiNotionConnector`).

### Etapa 26 (`E26` — Resumo): `AnkiNotionConnector` — Exportação `.tsv` Real via SAF, Filtros & Webhook Confiável
- **Objetivo:** Graduar `AnkiNotionConnector` (`isExperimental = false`) com exportação `.tsv` via SAF (`#separator:tab`, `#html:false`), filtro por idioma/status SRS, botão "Testar Webhook" (`https://`), retry em erros transitórios e histórico do último sync (`RF-57`, `RF-58`).
- **Dependências:** `e25-fechada`.
- **Slot Ocupado:** Helpers de exportação e histórico leve de sync em `PluginRegistry`.

### Etapa 27 (`E27` — Resumo): `LyricWordSync` — Player Real de Áudio Local, `.lrc`/JSON `word_timestamps` & Captura SRS
- **Objetivo:** Graduar `LyricWordSync` (`isExperimental = false`) com importação SAF de áudio local + `.lrc`/JSON `word_timestamps`, player real (`MediaPlayer` com `DisposableEffect`), sincronia palavra-a-palavra, modo cloze e captura 1-toque para SRS (`RF-59`, `RF-60`), preparando a release **`v2.0.0`**.
- **Dependências:** `e26-fechada`.
- **Slot Ocupado:** Catálogo JSON local em `filesDir` + ponte `LexiCoreBridge` para salvar palavras no SRS no idioma ativo.

---

## 14. Roadmap do Ciclo `v2.1.3` (Etapa `E33`) — Telemetria de Usabilidade e UX com Microsoft Clarity

### Etapa 33 (`E33` — Detalhada): Integração de Telemetria e UX com Microsoft Clarity sob Opt-in Estrito
- **Status:** **Fechada (`e33-fechada`)**
- **Objetivo:** Integrar o SDK Microsoft Clarity (`com.microsoft.clarity:clarity-compose:3.10.0`) para análise anônima de interação, mapas de calor e funis de usabilidade, sob rigoroso consentimento opt-in (`false` por padrão) gerenciável em `AjustesScreen.kt`, com mascaramento integral incondicional (`Modifier.clarityMask()`) em áreas sensíveis (caderno de caligrafia, chat e campos de credenciais).
- **Requisitos Cobertos:** `RF-64`, `RF-65`, `RNF-27`.
- **Dependências:** `v2.1.2` (`e32-fechada`).
- **Contrato de Saída de E33:**
  - `ClarityAnalyticsManager` desacoplado em `com.example.data.analytics`, seguro para testes unitários/Robolectric.
  - Opt-in persistido via `SharedPreferences` com switch acessível ($\ge 48\,\text{dp}$) na aba "Preferências" de `AjustesScreen.kt`.
  - Mascaramento ativo em `WritingLabScreen`, `ConversaScreen` e inputs de chave em `AjustesScreen`.
  - 0 violações em `scripts/check_design.sh`.
  - Regras R8/ProGuard preservadas em `app/proguard-rules.pro`.
  - Tag git `e33-fechada`.

---

## 15. Roadmap do Ciclo `v2.1.6` (Etapas `E37` e `E38`) — Ajustes Básicos Limpos & Modo Avançado em Foco Total

### Etapa 37 (`E37` — Detalhada): Ajustes Básicos Limpos & Modo Avançado em Foco Total
- **Status:** **Fechada (`e37-fechada`)**
- **Objetivo:** Simplificar a aba Ajustes para um fluxo vertical calmo com apenas os 5 blocos essenciais do dia a dia e mover todas as configurações técnicas (provedores customizados, diagnóstico 1-clique, catálogo GGUF/Token HF, exportação/importação, privacidade Clarity e reset) para uma tela cheia **"Avançado"** em foco total que oculta `LexiTopBar`, `import_ui_state_banner` e `LexiGlassBottomDock`, retornando apenas pela seta `←` no canto superior esquerdo ou `BackHandler`.
- **Requisitos Cobertos:** `RF-66`, `RF-67`, `RNF-28`.
- **Dependências:** `e36-fechada` (`83457af` — resiliência LLM e suíte verde `286/286`) + `docs/01-requisitos.md` aprovado.
- **Contrato entre Etapas (`E36 → E37 → E38`):**
  - **E37 promete entregar:**
    1. Estado de navegação `isAdvancedSettingsFullscreen` + `advancedInitialSection` elevado em `MainActivity.kt` com `hideAppChrome = activePluginWorkspaceId != null || isAdvancedSettingsFullscreen` e `BackHandler` dedicado.
    2. `BasicSettingsContent` (sem 3 sub-abas no topo) + `AdvancedSettingsScreen` em foco total (topo fixo `advanced_settings_top_bar` com `advanced_settings_back_btn` `←` $\ge 48\times 48\,\text{dp}$ + título `"Avançado"`, e 3 abas internas compactas `IA & Provedores · Modelos Offline · Dados & Diagnóstico`), preservando 100% dos controles e `testTag`s existentes.
    3. `ADR 0028` (`docs/adr/0028-ajustes-basicos-e-modo-avancado-foco-total.md`) documentando a substituição das 3 sub-abas superiores do ADR 0018 e embasando o ajuste das 8 suítes Compose legadas impactadas.
    4. Nova suíte `AdvancedSettingsFocusModeE37Test.kt`, `scripts/check_design.sh` = `0`, regressão completa verde, atualização de `docs/MAPA.md`/`docs/mapa.json`, validação visual no emulador `Medium_Phone_API_37.0` e tag `e37-fechada`.
  - **E38 exige:** `e37-fechada` verde, zero perda de controle técnico ou `testTag` e contrato estável de abertura direta de seção no Modo Avançado (`openAdvancedSettings(section)`).
- **Slots Abertos Previstos para Etapas Futuras (`E38+`):**
  - `AdvancedSettingsSection` (`AI_PROVIDERS`, `OFFLINE_MODELS`, `DATA_DIAGNOSTICS`): enum extensível de seções internas e callback `onOpenAdvancedSettings(section)` em `MainActivity.kt`, permitindo que qualquer tela (Chat, Palácio, Plugins, Central de Erros) abra diretamente a seção técnica relevante em modo foco total sem acoplar a detalhes de `AjustesScreen.kt`.

### Etapa 38 (`E38` — Detalhada): Hierarquia Visual por Objeto de Foco Único & Escala Calma
- **Status:** **Fechada (`e38-fechada`)**
- **Objetivo:** Introduzir tokens de escala visual calma (`LexiDesignTokens`), refinar componentes compartilhados com desacoplamento visual × hitbox $\ge 48\,\text{dp}$, tornar `LexiTopBar` contextual (`TopBarMode.FULL` apenas no Léxico, `COMPACT` nas demais abas), tornar `LexiGlassBottomDock` silencioso e aplicar a regra 1-Protagonista e condensação de cabeçalhos em todas as 5 abas (`RF-68..RF-72`, `RNF-29..RNF-30`).
- **Requisitos Cobertos:** `RF-68`, `RF-69`, `RF-70`, `RF-71`, `RF-72`, `RNF-29`, `RNF-30`.
- **Dependências:** `e37-fechada` (`1c76676`) + `docs/01-requisitos.md` aprovado.
- **Contrato entre Etapas (`E37 → E38 → E39`):**
  - **E38 entrega:**
    1. Tokens `visualChipHeight`, `visualSecondaryControlHeight`, `visualPrimaryCtaHeight`, `dockVisualHeight` preservando `touchTargetMin = 48.dp` em `LexiDesignTokens.kt`.
    2. `ActionEmphasis` (`PRIMARY`, `SECONDARY`, `GHOST`), `LexiSectionHeader(compact)` e `LexiGlassBottomDock` silencioso em `LexiDesignComponents.kt`.
    3. `TopBarMode` (`FULL`, `COMPACT`, `HIDDEN`) em `LexiTopBar.kt` + `MainActivity.kt` (Pareto e `+ Conteúdo` apenas no Léxico).
    4. Faixa única condensada `chat_compact_header_bar` em `ConversaScreen.kt` e hierarquia 1-Protagonista em `LexicoScreen.kt`, `WritingLabScreen.kt`, `PluginStoreScreen.kt`, `AjustesScreen.kt` e `AdvancedSettingsScreen.kt`.
    5. `ADR 0029`, suíte `FocusHierarchyAndCalmScaleE38Test.kt`, `scripts/check_design.sh` = `0`, `294/294` testes verdes, validação nas 5 abas no emulador e tag `e38-fechada`.
  - **E39 exige:** `e38-fechada` verde, zero quebras nos `testTag`s das 5 abas e conformidade com `ActionEmphasis` e `TopBarMode`.
- **Slots Abertos Previstos para Etapas Futuras (`E39+`):**
  - `BilingualMirrorMode`: preferência persistível de exibição padrão do espelho na Conversa (sempre visível, oculto sob demanda ou blur interativo).

### Etapa 39 (`E39` — Detalhada): Redesign da Conversa — Início Limpo, Conexão com Conteúdo & Espelho Bilíngue Nativo
- **Status:** **Fechada (`e39-fechada`)**
- **Objetivo:** Reformular a experiência da aba Conversa adotando `PENDENTE-01=a` e `PENDENTE-02=a`:
  1. **Início Limpo & Pílula de Documento Ativo (`RF-73`):** Remover `buildWelcomeMessagesForLanguage` em `BaseViewModel.messages` (`emptyList()`) e remover `chat_empty_add_content` quando o chat está vazio; exibir a pílula translúcida `chat_active_document_pill` acima da barra inferior quando `activeDocument != null`.
  2. **Persona de Dois Amigos & Conexão ao Documento (`RF-74`):** Refinar `ContextPackBuilder.kt` (prompts em nuvem) para tom espontâneo e entusiasmado conectado ao documento no 1º turno e calibração ao nível CEFR, preservando `compactOnDevice = true` enxuto para GGUF e instruções de parágrafos alinhados em `reply_translation`.
  3. **Espelho Bilíngue Nativo & Toggle "Olho" (`RF-75`):** Renderizar blocos pareados (`estrangeiro` + divisor `colors.border` + português em itálico `Plus Jakarta Sans`), com toggle `ai_toggle_translation_${msg.id}` ($\ge 48\,\text{dp}$) substituindo a pílula redundante `tutor_tab_translate_*` (`ADR 0030`).
  4. **Pronúncia & Exploração por Toque (`RF-76`):** Tokenizar clicavelmente todas as palavras do balão da IA para acionar `onSpeakText` e abrir `bonus_word_dialog` (salvamento no SRS).
  5. **Design System & WCAG 2.2 AA (`RNF-31`):** `LocalLexiTokens.current`, `theme.colors.*`, 6 temas, `@Immutable`, `Modifier.lexiClarityMask()`, zero regressão sob Foco Auditivo (`shouldBlur`) e `scripts/check_design.sh` = `0`.
- **Requisitos Cobertos:** `RF-73`, `RF-74`, `RF-75`, `RF-76`, `RNF-31`.
- **Dependências:** `e38-fechada` (`e33d3d6`).
- **Contrato entre Etapas (`E38 → E39 → E40`):**
  - **E39 entrega:** `BaseViewModel.messages` limpo, `ContextPackBuilder` com persona conectada ao documento + alinhamento de parágrafos, `AiMessageBubble` bilíngue bloco-a-bloco com `ai_toggle_translation_${msg.id}` e toque em palavras, `ADR 0030`, suíte `ConversaCleanStartAndBilingualMirrorE39Test.kt`, `ProgressiveChatAndPalaceE2ETest.kt` atualizado e tag `e39-fechada`.
  - **E40 exige:** `e39-fechada` verde e `BilingualMirrorMode` estável em `ConversaScreen.kt`.
- **Slot Aberto Previsto (`E40+`):** `BilingualMirrorMode` (preferência persistível do espelho: visível por padrão, oculto sob demanda ou blur interativo).

### Etapa 40 (`E40` — Detalhada): Catálogo de Micro-Interações Táteis & Fluidez Percebida
- **Status:** **Fechada (`e40-fechada`)**
- **Objetivo:** Elevar o refinamento tátil e a fluidez percebida em Compose (`RF-77..RF-80`, `RNF-32`, `ADR 0031`):
  1. **Primitivas Reutilizáveis (`LexiMicroInteractions.kt` & `LexiDesignComponents.kt`):** `LexiInlineConfirmButton` (3s), `LexiCopyMorphButton` (1,5s), `LexiHoldToConfirmButton` (1,2s), `LexiUndoBanner` (5s), `LexiBreathingStatusRow`, `Modifier.horizontalEdgeFade`, In-Place Loading sem variação de largura em `LexiActionButton` e indicadores físicos deslizantes em `LexiGlassBottomDock` e `LexiSegmentedControl`.
  2. **Conversa Fluída (`ConversaScreen.kt`):** Morphing Microfone ↔ Enviar em slot único, barra elástica até 5 linhas, gravador inline Waveform, placeholder vivo (4s), contador tardio em 75%, borda de foco suave, pílula magnética de retorno (`↓`), cópia rápida no balão da IA, pensamento orgânico e confirmação embutida ao excluir sessão.
  3. **Leitura & Foco (`LexicoScreen.kt`, `WritingLabScreen.kt`, `PluginStoreScreen.kt`):** Linha de progresso `2.dp`, botão tardio Voltar ao Topo, focus dimming + contador tardio na Escrita, `horizontalEdgeFade` e `Modifier.animateItem()`.
- **Requisitos Cobertos:** `RF-77`, `RF-78`, `RF-79`, `RF-80`, `RNF-32`.
- **Dependências:** `e39-fechada` (`d40b701`).
- **Contrato entre Etapas (`E39 → E40 → E41`):**
  - **E40 entrega:** `LexiMicroInteractions.kt`, indicadores deslizantes, morphing Microfone ↔ Enviar + Waveform + scroll magnético em Conversa, progresso/voltar ao topo em Léxico, focus dimming em Escrita, `ADR 0031`, suíte `MicroInteractionsE40Test.kt`, `scripts/check_design.sh` = `0` e tag `e40-fechada`.
  - **E41 exige:** `e40-fechada` verde e todos os `testTag`s de acessibilidade $\ge 48\,\text{dp}$ preservados.
- **Slot Aberto Previsto (`E41+`):** Conectores de ações otimistas/desfazer global via `LexiUndoBanner` e `LexiHoldToConfirmButton` em fluxos destrutivos avançados.

### Etapa 41 (`E41` — Fechada `e41-fechada`): Motor de Performance Instantânea, Espelho Bilíngue Nativo & Conexão Afetuosa com Conteúdo
- **Status:** **Fechada (`e41-fechada`)** (executada sobre `e42-fechada` / `5817dd7`, integrando `Modifier.intentPrefetch` com `HybridTtsRouter`)
- **Objetivo:** Aplicar o catálogo de aceleração tátil, cache em camadas, renderização bilíngue nativa com áudio inline e persona de amigo com novidades no LexiCage AI:
  1. **Optimistic UI no FSRS & Chat (`RF-81`):** Avanço no frame 0 em `QuickReviewBanner` via `OptimisticQueueController` (bloqueio de duplo clique e rollback em erro com `reviewLemmaWithFsrsOptimistic`) e bolha otimista imediata no envio de mensagem com reconciliação por UUID (`BaseViewModel.mergeOptimisticMessages`).
  2. **Prefetch Tátil (`PointerEventType.Press`) + Cache L1/L2 (`RF-82`):** `Modifier.intentPrefetch` em `com.example.ui.perf` pré-aquecendo `SpeechManager.prefetchAudio(text)` → `HybridTtsRouter.prefetchSentence()` (`E42`) no toque inicial dos botões 🔊 + L1 RAM LRU puro em Kotlin (`4 MB` em `TtsAudioCache` e `64` entradas em `LemmaCacheManager`), com lookup/preparo de `MediaPlayer` e I/O em `Dispatchers.IO`.
  3. **Estado Granular, Query Leve & Debounce na Escrita (`RF-83`):** `ChatInputBar` isolado em `ConversaScreen`, wrappers `ConversaTabHost` e `WritingLabTabHost` em `MainActivity` (isolando `streamingReply` e os fluxos do WritingLab + memoização de `savedLemmaWords`/`masteredCount`/`consolidatedCount`), memoização `nicheCount`/`masteredCount` em `LexicoScreen`, debounce `200ms` em `Dispatchers.Default` no Pareto de `WritingLabViewModel`, query `LemaDao.getLemaById` sem JOIN em `VocabularyRepository` e `AppMetricsTracker` assíncrono serializado em `Dispatchers.IO`.
  4. **Animações GPU-Only, Scroll Progressivo & SWR (`RF-84`):** Waveform (`scaleY` via `graphicsLayer`), barra de leitura (`scaleX` + `TransformOrigin(0f, 0.5f)`), `lexiShimmer` (`drawWithCache` + `onDrawBehind`) e espelho bilíngue em GPU; `contentType` + janela progressiva (`ProgressiveWindowState` aos 75% do scroll) em `LexicoScreen`; SWR com TTL 6h para modelos Gemini em `BaseViewModel`.
  5. **Espelho Bilíngue Nativo com Áudio Inline por Bloco (`RF-85`):** `AiMessageTextContent` com botão 🔊 inline (`48.dp`, `intentPrefetch`, suprimido sob Foco Auditivo) por bloco em língua alvo, divisória sutil e tradução espelhada em português logo abaixo.
  6. **Início Desimpedido & Persona Amigo com Novidades (`RF-86`):** Conversa vazia limpa sem mensagens robóticas estáticas; no 1º turno com documento importado, prompt conecta-se a `<documento_contexto>` como amigos trocando novidades.
  7. **Garantia de 60/120 FPS, Design System & Zero Regressão (`RNF-33`):** `scripts/check_design.sh` = `0` violações, `68` suítes / `325/325` testes verdes (`InstantPerformanceEngineE41Test` 12/12), build Debug + Release R8 (`86M`) e emulador `Medium_Phone_API_37.0` com `0` crashes.
- **Requisitos Cobertos:** `RF-81`, `RF-82`, `RF-83`, `RF-84`, `RF-85`, `RF-86`, `RNF-33`.
- **Dependências:** `e42-fechada` (`5817dd7`) + `docs/01-requisitos.md` + `docs/plan-e41-instant-performance-engine.md` + `docs/adr/0032-motor-performance-instantanea-e-fidelidade-tatil.md`.
- **Contrato Entregue (`E42 → E41 → Release / E43`):**
  - **E41 entrega:** módulo `com.example.ui.perf` (`IntentPrefetchModifier`, `OptimisticQueueController`, `ProgressiveWindowState`), `TtsAudioCache`/`LemmaCacheManager` L1+L2, `LemaDao.getLemaById` sem JOIN, `ChatInputBar` e `*TabHost`s isolados, debounce Pareto 200ms, GPU-only `graphicsLayer`/`drawWithCache`, SWR Gemini, espelho bilíngue com áudio inline por bloco (`RF-85`), abertura limpa (`RF-86`), `InstantPerformanceEngineE41Test.kt`, `ADR 0032`, `68` suítes (`325/325` verdes), `scripts/check_design.sh` = `0`, R8 Release + Emulador `0` crashes e tag `e41-fechada`.
  - **Próximas etapas (`Release v2.3.0` / `E43+`):** empacotamento SemVer `/release` consolidando `E42 + E41` e eventuais workspaces RAG/plugins conectados ao slot `Modifier.intentPrefetch`.










### Etapa 42 (`E42` — Fechada `e42-fechada`): Motor de Voz Híbrido Multi-Idioma (Online Multi-Provedor + Offline Piper Neural + Fallback Nativo)
- **Status:** **Fechada via `/auto-process` (`e42-fechada`, `ADR 0033`)**
- **Objetivo:** Integrar motor de TTS híbrido de 3 camadas adaptado aos 7 idiomas do LexiCage AI:
  1. **Backend Proxy Unificado (`server.py`):** endpoint `POST /api/tts` centralizando Google Cloud (`Chirp3-HD`/`Neural2`), Azure AI Speech (SSML com escape XML) e Gemini Native TTS (`gemini-2.5-flash-preview-tts`), sem chaves dentro do APK, limite de `1000` chars e rate limit.
  2. **Pipeline Android Isolado (`com.example.core.tts`):** `SpeechFormatter` + `SentenceStreamBuffer` ($\ge 25$ chars), `TtsDiskCache` LRU (`50 MB`, SHA-256), `NetworkValidator` (`0 ms` offline), `OnlineTtsEngine` (timeout `4,5s` + BYOK Gemini opcional), `PiperOfflineEngine` (Sherpa-ONNX `OfflineTts` via reflexão segura, `numThreads = 2`, Lazy Load, TTL `60s`, `onTrimMemory`, `WorkManager` download + SHA-256), `SystemTtsEngine`, `UnifiedAudioPlayer` (`Channel(2)`, `MediaPlayer.PlaybackParams` + `AudioTrack`, `AudioFocus`, `ACTION_AUDIO_BECOMING_NOISY`, barge-in `< 100 ms`) e `HybridTtsRouter`.
  3. **Integração & UX (`SpeechManager` + `AjustesScreen` + `AdvancedSettingsScreen`):** preservação 100% dos fluxos/testes legados e controles limpos no Básico (*Voz & Leitura*) e Avançado (*Voz na Nuvem*).
- **Requisitos Cobertos:** `RF-87`, `RF-88`, `RF-89`, `RF-90`, `RF-91`, `RNF-34`.
- **Dependências:** `e40.1-fechada` / `v2.2.0` + `ADR 0033`.
- **Contrato entre Etapas (`E40.1 → E42 → E41/E43`):**
  - **E42 promete entregar:** módulo `com.example.core.tts` com fachada `HybridTtsRouter`, proxy `/api/tts` em `server.py`, `SpeechManager` + UI Básico/Avançado integrados, `scripts/test_server_tts.py`, `HybridTtsEngineE42Test.kt`, `scripts/check_design.sh = 0`, auditoria R8 zero-chaves + emulador `0` crashes e tag `e42-fechada`.
  - **E41/E43 exige:** `e42-fechada` verde e método `HybridTtsRouter.prefetchSentence()` / `speak()` pronto para prefetch tátil por toque (`Modifier.intentPrefetch`).

### Etapa 43 (`E43` — Fechada): Catálogo Mestre — Controle Nativo de IA, Acessibilidade Sensorial, Resiliência & Retenção Ética
- **Status:** **Fechada via `/auto-process` (`e43-fechada`, `ADR 0034`)** (`PENDENTE-E43-01 = Opção A ⭐`, `PENDENTE-E43-02 = Opção A ⭐`)
- **Objetivo:** Aplicar a curadoria Android-first dos 13 catálogos essenciais (sem migrations Room e sem novas dependências Gradle):
  1. **Controle Nativo de IA (`RF-92`):** `stopGeneration()` cooperativo (Coroutine + GGUF + TTS) com preservação de resposta parcial, `regenerateLastResponse()` e `editAndResubmitLastUserMessage()` idempotentes em `ConversaScreen`.
  2. **Transparência de Contexto & Rascunho (`RF-93`):** exclusão temporária do documento ativo no próximo turno (`excludeDocumentFromNextTurn`) e `ChatDraftStore` persistindo rascunho do chat por `conversaId`.
  3. **Acessibilidade Sensorial (`RF-94`):** módulo `com.example.ui.ux` (`ReducedMotionProvider` respeitando sistema + preferência, `LexiHaptics` configurável) e números tabulares (`tnum`) em métricas.
  4. **Resiliência & Observabilidade (`RF-95`):** `ConnectivityStatusObserver` + `offline_status_pill` discreto, `LlmCircuitBreaker` por `backendId` (`CLOSED`/`OPEN 30s`/`HALF_OPEN`) e `correlationId` fim-a-fim.
  5. **Retenção Ética (`RF-96`):** `Quiet Hours` (`22h–07h`) no `DailyStudyReminderWorker` e retomada gentil (`gentle_reengagement_banner` após $\ge 3$ dias de pausa).
  6. **Qualidade & Regressão Zero (`RNF-35`):** alvos $\ge 48\,\text{dp}$, `Modifier.lexiClarityMask()`, `scripts/check_design.sh = 0`, `MasterPatternsE43Test`, R8 Release + Emulador.
- **Requisitos Cobertos:** `RF-92`, `RF-93`, `RF-94`, `RF-95`, `RF-96`, `RNF-35`.
- **Dependências:** `e41-fechada` (`98903eb`) + `e42-fechada` (`5817dd7`) + [`docs/plan-e43-master-patterns-ai-ux-resilience.md`](plan-e43-master-patterns-ai-ux-resilience.md) + [`docs/adr/0034-padroes-mestres-ai-ux-resiliencia-acessibilidade.md`](adr/0034-padroes-mestres-ai-ux-resiliencia-acessibilidade.md).
- **Contrato entre Etapas (`E41/E42 → E43 → E44`):**
  - **E43 promete entregar:** pacote `com.example.ui.ux` (`ReducedMotionProvider`, `LexiHaptics`, `ConnectivityStatusObserver`, `ChatDraftStore`), controles `Stop`/`Regenerate`/`Edit` + exclusão temporária de contexto na Conversa, `LlmCircuitBreaker` + `correlationId`, `Quiet Hours` + `gentle_reengagement_banner`, `MasterPatternsE43Test`, `ADR 0034`, `scripts/check_design.sh = 0` e tag `e43-fechada`.
  - **E44 exige:** `e43-fechada` verde e slots `LocalReducedMotion` / `LexiHaptics` prontos para adoção nos 13 workspaces de plugins.

### Etapa 43.1 (`E43.1` — Fechada em `e44-fechada`): Blindagem de Erros E43 & Sincronização dos Plugins com `E42`/`E43`
- **Status:** **Fechada em `e44-fechada` (Base: `e43-fechada` `230e0eb`)**
- **Objetivo:** Fechar 5 lacunas de tratamento de erros em `BaseViewModel`/`ui.ux`/`LlmCircuitBreaker` e sincronizar os workspaces e conectores de plugins com os motores `E42` e `E43`:
  1. **Blindagem do Núcleo (`RF-97`):** captura segura de `CancellationException` e erros Room em `BaseViewModel` (`persistPartialInterruptedAiMessage`, `stopGeneration`, `regenerateLastResponse`, `editAndResubmitLastUserMessage`, `analyzeMessageOnDemand`, `wipeAllUserData`), `AppErrorReporter` em `ChatDraftStore`/`UxSensoryPrefsRepository`/`ConnectivityStatusObserver` (cold-start offline real), single-probe em `HALF_OPEN` no `LlmCircuitBreaker` e proteção contra exceções não-tipadas na `FallbackChain`.
  2. **Sincronização de Plugins (`RF-98`):** `isDeviceOnlineState` e `sharedLlmManager` em `LexiCoreBridge`, `plugin_offline_status_pill` global em `ActivePluginWorkspaceModal`, `try/catch/finally` + `AppErrorReporter` + botão `Stop` + `LexiHaptics` + `LocalReducedMotion` nos workspaces de IA, FSRS, LyricSync e Conectores.
  3. **Qualidade (`RNF-36`):** `ErrorHardeningAndPluginsE43_1Test`, `scripts/check_design.sh = 0` e suíte `:app:testDebugUnitTest :app:assembleDebug` verde.
- **Requisitos Cobertos:** `RF-97`, `RF-98`, `RNF-36`.
- **Dependências:** `e43-fechada` (`230e0eb`).
- **Contrato entre Etapas (`E43 → E43.1 → Release`):**
  - **E43.1 promete entregar:** cobertura completa de `AppErrorReporter` + `finally` em operações assíncronas da `E43` e dos plugins, circuito compartilhado com IA nos plugins, estado offline visível em plugins e tag `e43.1-fechada`.

### Etapa 44 (`E44` — Fechada `e44-fechada`, Fase 1): Drawer Lateral Estilo Gemini + Histórico de Conversas
- **Status:** **Fechada via `/auto-process` (`e44-fechada`, Fase 1 de 3; `ADR 0035`, `RF-99..RF-105`, `RNF-37..RNF-38`, `PENDENTE-E44-01..03 = Opção A ⭐`)**
- **Objetivo:** Implementar a Fase 1 do spec [drawer-estilo-gemini.md](specs/drawer-estilo-gemini.md): migration Room `9 → 10` (`isPinned`, `titleSource`), `renameConversa`/`setPinned` sem alterar `atualizadaEm`, busca com debounce `250 ms` e escape SQL, reuso da conversa livre vazia, título automático assíncrono (heurística local `NATIVE` + `generateConversationTitle` em nuvem), `LexiNavigationDrawer` + `LexiDrawerItem` responsivos (`PERMANENT_DRAWER_MIN_WIDTH_DP = 840.dp`), hambúrguer na `LexiTopBar` e remoção de `chat_sessions_modal` de `ConversaScreen`, preservando `LexiGlassBottomDock` nesta fase.
- **Contrato entre Etapas (`E44 → E45 → E46`):**
  - **E44 promete entregar:** `LexiCageDatabase v10`, `LexiNavigationDrawerContent` com slot reservado para Plugins, `LexiTopBar` com `onOpenDrawer`, `DrawerHistoryE44Test` + `DrawerUiE44Test`, `scripts/check_design.sh = 0` e capturas `412dp`/`360dp`/tablet.
  - **E45 (Fase 2) exige:** `E44` verificada no `/check` para plugar a seção `"Plugins"` no drawer (instalados, pin primeiro, máx. 5 + `"Ver todos (N)"` / `"Explorar plugins"`).
  - **E46 (Fase 3) exige:** `E45` fechada para adicionar `LexiProviderSelector` na `LexiTopBar`, `ChatInputBar` com `+`, estado vazio editorial e `NAV_STYLE` (`DOCK` | `DRAWER`).

### Etapa 47 (`E47` — Fechada `e47-fechada`): Harmonização Visual, Micro-Interações & Motor de Performance nos 13 Workspaces de Plugins
- **Status:** **Fechada via `/auto-process` (`e47-fechada`, `ADR 0036`, `RF-106..RF-110`, `RNF-39`, `A1=a, G1=a, G2=a, G3=a, H1=a, H2=a` ⭐; preserva `E45` e `E46` reservadas às Fases 2–3 do Drawer).**
- **Objetivo:** Elevar todos os 13 workspaces de plugins em `app/src/main/java/com/example/ui/screens/plugins/*.kt` (e métricas de `PluginStoreScreen.kt`) à paridade total com o Design System *Atelier Editorial Ancorado* (`ADR 0007`), `ADR 0029`, `ADR 0031`, `ADR 0032` e `ADR 0034`:
  1. **Botões & Escala Calma (`RF-106`):** `0` botões Material 3 crus (`42` → `LexiActionButton` + `ActionEmphasis` com 1 protagonista), `LocalLexiTokens.current` nos 13 workspaces e `visualChipHeight`/`visualSecondaryControlHeight` mantendo hitbox `>= 48.dp`.
  2. **Tipografia Editorial & `tnum` (`RF-107`, `RF-110`):** `MaterialTheme.typography.*` em títulos/rótulos/badges e `fontFeatureSettings = "tnum"` em contadores/XP/timers/scores (inclusive `PluginStoreScreen.kt`).
  3. **Micro-Interações Táteis (`RF-108`):** `horizontalEdgeFade`, `LexiCopyMorphButton` nos 3 conectores, `LexiInlineConfirmButton` na exclusão customizada em `StorieFilosofiaWorkspace`, `LexiBreathingStatusRow` durante geração/sync, respeitando `LocalReducedMotion`.
  4. **Motor de Performance & `@Immutable` (`RF-109`):** `LexiCoreBridge.onPrefetchAudio` + `onReviewLemmaOptimistic` conectados em `MainActivity`, `Modifier.intentPrefetch` nos 9 workspaces com áudio, `OptimisticQueueController` na fila do `FSRSFlashcardsWorkspace` e `@Immutable` nos modelos locais faltantes.
- **Requisitos Cobertos:** `RF-106`, `RF-107`, `RF-108`, `RF-109`, `RF-110`, `RNF-39`.
- **Dependências:** `e44-fechada` (`ad612f4`) + `docs/adr/0036-harmonizacao-visual-ux-performance-workspaces-plugins.md` + `docs/plan-e47-plugins-visual-ux-perf.md`.
- **Contrato entre Etapas (`E44 → E47 → Release / E45–E46`):**
  - **E47 promete entregar:** `0` botões Material 3 crus nos 13 workspaces, `13/13` com `LocalLexiTokens.current`, `intentPrefetch` + `OptimisticQueueController`, `PluginsVisualUxPerfE47Test`, `scripts/check_design.sh = 0`, Release R8 (`APK_SECRET_HITS=0`), emulador `Medium_Phone_API_37.0` validado e tag `e47-fechada`.
  - **E45/E46 preserva:** slots `LexiNavigationDrawerContent` e contratos retrocompatíveis em `LexiCoreBridge` intactos.

### Etapa 45 (`E45` — Fechada `e45-fechada`, Fase 2): Seção `"Plugins"` no Drawer & Isolamento `BUR-13`
- **Status:** **Fechada (`e45-fechada`, Base: `e47-fechada` `634cc05`)**
- **Objetivo:** Plug-in da seção `"Plugins"` no `LexiNavigationDrawerContent` (`isPinnedToTopBar` primeiro, máx. `5` + `"Ver todos (N)"` / `"Explorar plugins"`), saneamento de `BUR-09`/`BUR-10`/`BUR-12` e resolução de `BUR-13` (`forkEvery = 8L`, `maxParallelForks = 1` em `app/build.gradle.kts`).
- **Requisitos Cobertos:** `RF-111`, `RF-112`, `RNF-40`.
- **Contrato (`E47/E44 → E45 → E46`):**
  - **E45 entrega:** `DrawerPluginsE45Test`, `BUR-13` resolvido, `scripts/check_design.sh = 0` e tag `e45-fechada`.
  - **E46 exige:** `e45-fechada` verde para executar o cutover `NAV_STYLE = DRAWER`, `LexiProviderSelector` na TopBar e `ChatInputBar` com `+`.

### Etapa 46 (`E46` — Fechada `e46-fechada`, Fase 3): `LexiProviderSelector`, Entrada com `+`, Vazio Editorial & `NAV_STYLE = DRAWER`
- **Status:** **Fechada (`e46-fechada`, Base: `e45-fechada` `dba490b`)**
- **Objetivo:** Finalizar a Fase 3 de [drawer-estilo-gemini.md](specs/drawer-estilo-gemini.md): `LexiProviderSelector` + `top_bar_new_chat_button` na `LexiTopBar`, botão `+` (`chat_attach_button`) em `ChatInputBar` garantindo campo `>= 140.dp` em `360.dp`, estado vazio editorial em `ConversaScreen` e cutover padrão para `NavStyle.DRAWER` com controle em Ajustes.
- **Requisitos Cobertos:** `RF-113`, `RF-114`, `RF-115`, `RF-116`, `RNF-41`.
- **Contrato Entregue (`E45 → E46 → Release v2.5.0`):**
  - **E46 entrega:** `LexiProviderSelector.kt`, `ChatInputBar` + vazio editorial, toggle `DRAWER/DOCK` em Ajustes, `DrawerPhase3E46Test`, regressão completa `:app:testDebugUnitTest` com `0` falhas e tag `e46-fechada`.

### Etapa 48 (`E48` — Fechada `e48-fechada`): Composer Estilo Antigravity IDE em 2 Andares
- **Status:** **Fechada via `/auto-process` (`e48-fechada`, Base: `7cbc4cf` sobre `v2.5.0`)**
- **Objetivo:** Adaptar a barra de digitação estilo Antigravity IDE para o padrão *Atelier Editorial Ancorado*: cartão arredondado de contorno duplo em 2 andares (`ChatInputBar` + `LexiGlassInputBar`), campo `BasicTextField` com 100% da largura no topo (`>= 260.dp` em `360.dp`), seletor `LexiProviderSelector(composerMode = true)` com modelo curto ao lado do `+` na linha inferior e ações direitas com Microfone + botão circular principal (Hands-Free / Enviar / Parar), deixando `LexiTopBar` da Conversa limpa apenas com hambúrguer, título e Nova Conversa.
- **Requisitos Cobertos:** `RF-117`, `RF-118`, `RF-119`, `RNF-42`.
- **Contrato de Saída (`E48 → E49`):**
  - `resolveAiModelShortName` e `LexiProviderSelector(composerMode = true)`, `ChatInputBar` + `LexiGlassInputBar` em 2 andares, `AntigravityComposerE48Test`, `ADR 0037`, `scripts/check_design.sh = 0`, regressão de `Drawer*`/`Conversa*`/`MainActivity*` verde, 3 capturas visuais (`412dp` claro/escuro e `360dp` escuro) e tag `e48-fechada`.

---

## Ciclo `v2.6.0` (`E49 → E50 → E51`): Configurações em Categorias, Idiomas Customizados, Cards/Verbos & Tetris "Game Boy"

### Etapa 49 (`E49` — Fechada): Configurações em Categorias Estilo Android, Modo Exclusivo de Escrita & Idiomas Expandidos/Customizados
- **Status:** **Fechada (`e49-fechada` · [`ADR 0038`](adr/0038-configuracoes-em-categorias-escrita-exclusiva-e-idiomas-hibridos.md) · [`plan-e49-settings-categories-writing-and-languages.md`](plan-e49-settings-categories-writing-and-languages.md))**
- **Objetivo:**
  1. Reorganizar `AjustesScreen` em **Hub de Categorias clicáveis estilo Android** (`Prática`, `Idiomas`, `Aparência`, `Voz & Áudio`, `Inteligência Artificial`, `Dados`) mantendo **Avançado** separado/recolhido por padrão.
  2. Mover a escolha de **`Modo de Escrita` (`Escrita digitada` padrão inicial / `Escrita à mão`)** para `Configurações > Prática` e tornar `WritingLabScreen` exclusivo ao modo escolhido.
  3. Expandir `LanguagePresetRegistry` + `DigitalInkLanguageMapper` para **11 idiomas prontos de fábrica** (`IT, EN, RU, ZH, NB, DE, TH, ES, FR, JA, PT`, com tags ML Kit `ru`, `zh-Hani-CN`, `no`, `th`) e criar `UserLanguageProfileRepository` para gerenciar lista pessoal (`Meus Idiomas`) e perfis dinâmicos híbridos (BCP-47 + diretiva pedagógica via IA ou manual).
  4. Preparar os parâmetros de aparência (`TetrisBoardSize` e `TetrisBackgroundStyle`) em `Configurações > Aparência`.
- **Requisitos Cobertos:** `RF-120`, `RF-121`, `RF-122`, `RF-123`, `RNF-43`.
- **Dependências:** `e48-fechada` (`0e0eb89`) + `ADR 0038`.
- **Slots Previstos e Declarados:**
  - `SettingsAppearanceTetrisSlot` em `Configurações > Aparência` → consumido na `E51` (tamanho `8×6`/`8×8`/`8×12`, fundo escuro/tema e toggle de esmaecimento opcional).
  - `LanguageProfileContract` (`LanguagePreset` + `CustomLanguageProfile`) → consumido na `E50` (transliteração/IPA e conjugação por idioma) e na `E51` (geração de tabuleiros por idioma ativo).
  - `WritingLabScreen(writingPracticeMode, preloadedPracticeWord)` → slot de palavra pré-carregada consumido na `E51` ao acionar *"Praticar"* a partir do Card da peça.
- **Contrato entre Etapas (`E48 → E49 → E50`):**
  - **E49 promete entregar:** `SettingsCategoryCatalog`, `AjustesScreen` em categorias + 6 subtelas, `WritingPracticeMode` exclusivo em `WritingLabScreen`, 11 presets + `UserLanguageProfileRepository`, `SettingsCategoriesAndLanguagesE49Test`, `scripts/check_design.sh = 0` e tag `e49-fechada` (com `0` migrations Room — `v10` intacto).
  - **E50 exige:** `e49-fechada` verde e `LanguageProfileContract` expondo metadados BCP-47/diretiva para enriquecimento bilíngue e verbal por idioma.

### Etapa 50 (`E50` — Fechada): Cards de Palavra Enriquecidos & Tabela de Conjugação Verbal
- **Status:** **Fechada (`e50-fechada` · [`ADR 0040`](adr/0040-cards-enriquecidos-e-tabela-conjugacao-room-v11.md))**
- **Objetivo:** Enriquecimento sob demanda via IA com cache local permanente em migration aditiva Room (`v10 → v11`): conceito no idioma nativo e estudado, pronúncia (IPA/pinyin/transliteração), significado, exemplo e tabela estruturada de conjugação indicando exatamente a qual conjugação/tempo/aspecto a forma se refere.
- **Requisitos Cobertos:** `RF-124`, `RF-125`, `RF-126`, `RNF-44`.
- **Contrato (`E49 → E50 → E51`):**
  - **E50 promete entregar:** entidade/DAO Room aditivo (`v10 → v11`), UI do Card Enriquecido reutilizável + tabela de conjugação verbal + `WordCardsAndVerbConjugationE50Test` e tag `e50-fechada`.
  - **E51 exige:** Card Enriquecido `E50` acessível com CTA direto para praticar ao tocar em uma peça do Tetris.

### Etapa 51 (`E51` — Fechada `e51-fechada`): Tetris de Vocabulário "Game Boy" na Conversa
- **Status:** **Fechada (`e51-fechada`)** — implementação, suíte unitária/UI (`VocabTetrisEngineE51Test` + `VocabTetrisChatGameBoyUiE51Test`, regressão completa `84` suítes / `391` testes / `0` falhas) e `check_design.sh` (`0` violações) concluídos.
- **Objetivo:** Tabuleiro sem buracos por backtracking (`8×6` / `8×8` padrão / `8×12`), níveis infinitos alimentados por palavras novas importadas do idioma ativo (+ fallback essenciais), progresso `0..12` persistido no `Lema` (`cinza → azul → verde`) via Chat (texto/voz, máx. `+1`/turno/palavra) + Escrita + FSRS, acumulação sem desperdício fora do tabuleiro, eliminação de linha + gravidade por coluna (peça partida mantém palavra), telinha estilo Game Boy ativável no topo da Conversa (desligada por padrão, 3 tamanhos + fundo translúcido com `>= 1` resposta IA + `>= 1` msg usuário nítidas e fade vertical ao subir), sugestão de próxima palavra e esmaecimento visual opcional desligado por padrão.
- **Requisitos Cobertos:** `RF-127`, `RF-128`, `RF-129`, `RF-130`, `RF-131`, `RF-132`, `RNF-45`.
- **Contrato Final (`E50 → E51`):** `VocabTetrisEngineE51Test`, `VocabTetrisChatGameBoyUiE51Test`, `LocalReducedMotion`, `scripts/check_design.sh = 0` e tag `e51-fechada`.

---

## Ciclo `v2.7.0` (`E52`): Ponte de Estudo em LLM Externa

### Etapa 52 (`E52` — Fechada `e52-fechada`): Gerador de Prompt Dinâmico & Importador JSON `lexicage_sync_v1`
- **Status:** **Fechada (`e52-fechada`)** · `ExternalLlmSyncE52Test` (`5/5`), regressão acumulada (`85` suítes / `396` testes: `381` no lote + `34/34` no rerun limpo das 5 suítes de `AppNotIdleException` + `E52`), `:app:assembleDebug` verde e `scripts/check_design.sh` (`0` violações) · [`ADR 0042`](adr/0042-ponte-estudo-llm-externa-prompt-e-json-sync-v1.md) · [`plan-e52-external-llm-sync.md`](plan-e52-external-llm-sync.md)
- **Objetivo:** Permitir estudar com qualquer LLM externa quando fora do app e oficializar todo o avanço no LexiCage AI via JSON `lexicage_sync_v1`:
  1. **Gerador de Prompt (`RF-133`):** idioma ativo + toggles opcionais (meta do dia, difíceis/vencidas, top 5 erros recorrentes, tema) + gatilho `/exportar`, protegido por `SensitiveDataRedactor`.
  2. **Parser Tolerante (`RF-134`):** extração robusta de cercas Markdown, remoção de *trailing commas*, sanitização HTML e limite `<= 256 KB`.
  3. **Dry-Run, Merge Conservador & Idempotência (`RF-135`):** pré-visualização com checkboxes antes de gravar, proteção de `MASTERED`, preservação de traduções existentes, integração `+1` no Tetris (`E51`), `UsoPalavra`, `ErroGramatica`, sessão na `Conversa` e bloqueio de duplicatas por SHA-256.
  4. **UX Liquid Glass Dual (`RF-136`):** modal `ExternalLlmSyncDialog` acessível em `+ Conteúdo` e `Configurações > Dados`, mantendo `0` migrations Room (`v12`).
- **Requisitos Cobertos:** `RF-133`, `RF-134`, `RF-135`, `RF-136`, `RNF-46`.
- **Dependências:** `e51-fechada` (`ad84aa1`).
- **Slot Aberto Previsto (`E53+`):** Importação direta de transcrições/resumos estruturados externos reutilizando `ExternalLlmSyncManager` sem quebra de contrato.
- **Contrato entre Etapas (`E51 → E52 → E53`):**
  - **E52 promete entregar:** módulo `com.example.data.sync`, contrato `lexicage-sync-v1.md`, `ExternalLlmSyncDialog`, integrações em `+ Conteúdo` e `Configurações > Dados`, `ExternalLlmSyncE52Test`, `scripts/check_design.sh = 0` e tag `e52-fechada`.

---

### Etapa 49 (`E49` — Fechada `e49-idioma-p0-fechada`): Idioma Nativo `pt-BR` Fixo, Idioma-Alvo Configurável & Flashcards/Chat P0 (Partes A + B)
- **Status:** **Fechada via `/auto-process` (`e49-idioma-p0-fechada`, Base: `e48-fechada` `0e0eb89`)**
- **Dependências:** `e48-fechada` (`0e0eb89`) + [`ADR 0043`](adr/0043-idioma-nativo-ptbr-alvo-configuravel-e-p0-flashcards-chat.md) + [`plan-e49-idioma-p0.md`](plan-e49-idioma-p0.md).

### Etapa 53 (`E53` — Unificação `e53-unificacao-idioma-p0`): Consolidação `e52.1-estabilizacao-fechada` + `e49.1-idioma-p0-fechada` (Room `v13`)
- **Status:** **Fechada (`e53-unificacao-fechada`)** · [`ADR 0044`](adr/0044-unificacao-main-e52-e-idioma-p0-room-v13.md)
- **Contrato de Saída (`E53 → Parte C`):**
  - **E53 entrega:** Room `v13` (`MIGRATION_12_13`), `LanguageCatalog` unificado (11 built-ins + BCP-47 customizado, sem default italiano, `pt-BR` fixo), hub de 6 categorias `AjustesScreen` sem `AppLanguage.IT`, Cards `E50`, Tetris `E51`, Sync LLM Externa `E52`, P0 Flashcards/Chat, `88` suítes (`405/405` testes), `scripts/check_design.sh = 0` e tag `e53-unificacao-fechada`.
  - **Próxima onda (Parte C — P1, branch `e50-p1`, tag prevista `e50-p1-fechada`) exige:** `e53-unificacao-fechada` verificada, prompts 100% parametrizados e entidades novas filtradas por `language == idiomaAtivo`.

### Etapa 50 (`E50` — Fechada `e50-p1-fechada`): Evolução P1 de Flashcards, Chat Pedagógico & Ponte Sessão do Dia (Room `v14`)
- **Status:** **Fechada (`e50-p1-fechada`)** · `89` suítes (`414/414` testes, `0` falhas/erros/pulados), `scripts/check_design.sh = 0`, `Room v14` (`schemas/.../14.json`) · [`ADR 0045`](adr/0045-parte-c-evolucao-flashcards-chat-e-ponte-room-v14.md)
- **Objetivo:** Implementar `C1`–`C16` sobre a base unificada `e53-unificacao-fechada`, mantendo `pt-BR` nativo fixo, `targetLanguage` configurável em `StudyLanguageSettings`, `strings.xml` em `pt-BR`, `BUR-14` preservado e zero regressão.
- **Requisitos Cobertos:** `RF-138..RF-153`, `RNF-47..RNF-48`.
- **Contrato (`E53 → E50 → E51/P2`):**
  - **E50 promete entregar:** Room `v14` (`MIGRATION_13_14`, tabela `flashcard_review_logs`), `StudyPreferencesRepository`, `DailySessionRepository`, `FlashcardAdaptiveEngine`, evoluções em `FSRS`/`VocabularyRepository`/`DailyStudyReminderWorker`/`FSRSFlashcardsWorkspace`/`ContextPackBuilder`/`ConversaScreen`/`LexicoScreen`/`AjustesScreen`, `E50PartCFeaturesTest`, `NoHardcodedLanguageLiteralTest` + suíte completa verde, `scripts/check_design.sh = 0` e tag `e50-p1-fechada`.

### Etapa 51 (`E51` — Fechada `e51-p2-fechada`): Shadowing Genérico, FTS4/Favoritos, CSV/Backup SAF, Widget & SPIKE FSRS (Room `v15`)
- **Status:** **Fechada (`e51-p2-fechada`)** · `90` suítes (`418/418` testes, `0` falhas/erros/pulados), `scripts/check_design.sh = 0`, `Room v15` (`schemas/.../15.json`) · [`ADR 0046`](adr/0046-parte-d-shadowing-fts-backup-widget-e-spike-fsrs.md)
- **Objetivo:** Implementar `D1`–`D5` sobre `e50-p1-fechada` (`031f216`) sem alterar arquivos `BUR-14`, mantendo `pt-BR` nativo fixo e isolamento por `targetLanguage`.
- **Requisitos Cobertos:** `RF-154..RF-158`, `RNF-49`.
- **Contrato (`E50 → E51`):**
  - **E51 promete entregar:** `ShadowingEvaluator` + `ShadowingPracticeDialog` (`D1`), Room `v15` FTS4 + favoritos no Chat (`D2`), `VocabularyCsvCodec` + `LocalBackupManager` merge-only via SAF + decisão `.apkg` (`D3`), `LexiDueCardsWidgetProvider` com deep-link `DUE_REVIEW` (`D4`), SPIKE ADR 0046 FSRS (`D5`), `E51PartDFeaturesTest`, `NoHardcodedLanguageLiteralTest` + suíte completa verde, `scripts/check_design.sh = 0` e tag `e51-p2-fechada`.

### Etapa 54 (`E54` — Fechada `e54-fechada`): Convergência Final na `main` & Fechamento `BUR-14` / `BUR-15`
- **Status:** **Fechada (`e54-fechada`)** · `90` suítes (`422/422` testes Android, `0` falhas/erros/pulados), `14/14` `scripts/test_server_tts.py`, `scripts/check_design.sh = 0`, `Room v15` (`13.json`/`14.json`/`15.json`).
- **Objetivo:** Consolidar a frente paralela `v2.6.0`/C++/Piper/Oracle (`5ba7c2b`) + `e51-p2` (`ee4d898`) em uma única `main`, fechar `BUR-14` (allowlist zero em `NoHardcodedLanguageLiteralTest` + testes Piper `.tar.bz2`/HTTP 206 restaurados + `PiperModelDownloadWorker.enqueueForTargetLanguage`) e `BUR-15` (`armv8-a` seguro + remoção dos 5 symlinks `spm-headers`).
- **Requisitos Cobertos:** `RF-159`, `RNF-50`.
- **Contrato (`E54 → /release v2.7.0`):** `main` unificada com `422/422` verdes, `14/14` backend TTS, `check_design.sh = 0`, `git status` limpo e tag `e54-fechada` pronta para pré-voo R8.


---

### Etapa 56 (`E56` — Fechada `e56-fechada`): Estabilidade Crítica P0 (`AUD-01..AUD-17`)
- **Status:** **Fechada (`e56-fechada`)** · `93` suítes / `434/434` testes (`0` falhas, `0` erros, `0` pulados), `15/15` `scripts/test_server_tts.py`, `scripts/check_design.sh = 0` e `release/BuildConfig.java` com `GEMINI_API_KEY = ""`.
- **Base:** `e55-fechada` (`29e9d7a`)
- **Objetivo:** Corrigir todos os 17 achados `P0` da Auditoria Completa 360° (troca de idioma sem corromper conversa, importação limpa + diálogo no tema + PDFBox assíncrono, `Theme.kt` Dark Mode, Use-After-Free JNI GGUF, badge `"Quase"` pós-flip, amostra real em 3 plugins, `"Voltar ao card"`, `playRawPcm`/`SystemTtsEngine`/`UnifiedAudioPlayer`, `proxy_tts` threadpool + semáforo, crash `/ by zero` em `Imitazione` + `ImitazioneSpeechService` real, backup SAF merge-only e sync atômico sem `REPLACE` em cascade, exclusão FTS4 segura, Widget `exported="true"`, `allowBackup="false"` e `BuildConfig.GEMINI_API_KEY` debug-only).
- **Requisitos Cobertos:** `RF-166..RF-176`, `RNF-52..RNF-54`.
- **Contrato Entregue (`E56 → E57`):**
  - **E56 entregou:** `E56CriticalP0FixesTest` (`6/6`) + `E56CriticalP0ComposeUiTest` (`3/3`) cobrindo os `P0`s + `scripts/test_server_tts.py` (`15/15`) + `scripts/check_design.sh = 0` + `:app:testDebugUnitTest` (`93` suítes / `434/434`) + `release/BuildConfig.java` validado + tag `e56-fechada`.
  - **E57 (31 `P1`s, `AUD-18..AUD-48`) exige:** `e56-fechada` fechada, dados e FTS4 íntegros, pipeline de voz funcional.

### Etapa 57 (`E57` — Fechada `e57-fechada`): Isolamento Completo de Idiomas, Lembrete Único, IA/Voz/FSRS, WCAG & R8 (`AUD-18..AUD-48`)
- **Status:** **Fechada (`e57-fechada`)** · `97` suítes / `452/452` testes (`0` falhas, `0` erros, `0` pulados), `17/17` `scripts/test_server_tts.py`, `scripts/check_design.sh = 0`, `16.json` exportado e `:app:assembleRelease` R8 (`isShrinkResources = true`) verde.
- **Base:** `e56-fechada` (`d2bd3c7`, Room `v15`) · **ADR:** [`docs/adr/0048-e57-isolamento-idiomas-room-v16-lembrete-unico-e-qualidade-p1.md`](adr/0048-e57-isolamento-idiomas-room-v16-lembrete-unico-e-qualidade-p1.md)
- **Escopo em 3 Fatias Verificáveis:**
  1. **Fatia 1 (`AUD-18..AUD-22`, `AUD-37..AUD-40`):** endurecer `NoHardcodedLanguageLiteralTest`, isolar Escrita/DAOs/Drawer BCP-47, `LanguageDetector` (`zh-CN`/`ja-JP`/`th-TH`), `wipeAllUserData` completo, Ajustes sem card duplicado + lembrete único `DailyReviewReminderWorker` (`Q2:a`), `MIGRATION_15_16` (`16.json`), Backup SAF `"wt"`/`20 MB` e Widget `countDueActiveByLanguage` + `removeExtra`.
  2. **Fatia 2 (`AUD-23..AUD-33`):** JNI `n_ctx`/Qwen3, `FallbackChain` timeout/`primaryFailure`, `maxTokens >= 2048`/OCR idioma/toggle individual/rigor `NONE`, FSRS `epochDay` local/`C1`/Leech/`isDueActive`, `piperModelForLocaleOrNull`/`TtsDiskCache`/perm `RECORD_AUDIO`/CJK CER e `server.py` `isfinite(speed)`/`candidates=[]`.
  3. **Fatia 3 (`AUD-34..AUD-36`, `AUD-41..AUD-48`):** hardening plugins (`Q4:a` / `Dialoghi` / `GradedStoryteller` / `Storie`), WCAG/`48dp`, ciclo de vida `WebView`/`onTrimMemory`, `SecretCipher` fail-closed/HTTPS `HttpUrl`/`SensitiveDataRedactor`, `proguard-rules.pro` + `isShrinkResources = true`, remoção de deps Gradle não usadas (`navigation-compose`, `logging-interceptor`) e correção de flake `TwoPhaseStreamingE14Test`.
- **Requisitos Cobertos:** `RF-177..RF-184`, `RNF-55..RNF-58`.
- **Contrato Entregue (`E57 → E58`):** `scripts/check_design.sh = 0`, `test_server_tts.py` (`17/17`), `:app:testDebugUnitTest --rerun` (`97` suítes / `452/452`), `:app:assembleRelease` R8 verde, `16.json` exportado e tag `e57-fechada`.

### Etapa 58 (`E58` — Fechada `e58-fechada`): Acabamento Editorial, `values-night` Widget & Governança (`AUD-49..AUD-57`)
- **Status:** **Fechada (`e58-fechada`)** · `node scripts/verificar-mapa.js` (`41` nós / `53` conexões OK), `E58GovernanceAndPolishTest` + `NoHardcodedLanguageLiteralTest` verdes, `17/17` `scripts/test_server_tts.py`, `scripts/check_design.sh = 0` e `:app:assembleRelease` R8 (`isShrinkResources = true`) verde.
- **Base:** `e57-fechada` (`a3b62b4`, Room `v16`)
- **Escopo Entregue:** Suporte `values-night` no widget (`values/colors.xml`, `values-night/colors.xml`, `widget_due_cards.xml`), remoção de plugins/aliases Gradle órfãos (`build.gradle.kts`, `gradle/libs.versions.toml`) e criação de `docs/MAPA.md`, `docs/mapa.json`, `scripts/verificar-mapa.js` e `package.json` (`Q5: a`).
- **Requisitos Cobertos:** `RF-185..RF-187`, `RNF-59..RNF-60`.
- **Contrato Entregue (`E58`):** Mapa verificado via `npm run mapa:check`, bateria de governança/widget/release R8 verde e tag `e58-fechada`.

---

### Etapa 59 (`E59` — Fechada `e59-fechada`): Higiene Imediata, Conversa Desempilhada & Tetris Mini/Sheet
- **Status:** **Fechada (`e59-fechada`)** · `99` suítes / `458` testes (`0` falhas, `0` erros, `0` ignorados), `scripts/check_design.sh = 0`, `verificar-mapa.js` OK e `:app:assembleDebug` verde · **Base:** `e58-fechada` (`540346b`, Room `v16`) · **ADR:** [`docs/adr/0049-conversa-desempilhada-tetris-mini-sheet-e-higiene-ui-e59.md`](adr/0049-conversa-desempilhada-tetris-mini-sheet-e-higiene-ui-e59.md)
- **Objetivo:** Entregar os 3 ganhos imediatos (ocultar Piper sem AAR, remover switch/meta redundantes nos Ajustes, zerar reticências em botões/chips críticos), desempilhar a `ConversaScreen` (regra de 1 painel por vez, colapso ao abrir teclado, `Sessão`, popover `⚙` com `🎧`, `Alvos` com `🎯`, `💡` na barra, chip só para provedores conectados, tradução por parágrafo) e remodelar o Tetris (mini fixo `~96dp` + sheet não modal + tokens `LexiDesignTokens` + estágios `0..12` + `semantics`).
- **Requisitos Cobertos:** `RF-188..RF-194`, `RNF-61..RNF-62`.
- **Contrato (`E59 → E60`):**
  - **E59 entrega:** `ConversaScreen` com `ChatActiveOverlay` único, mini-Tetris + sheet não modal acessível, botões sem corte e zero regressões (`e59-fechada`).
  - **E60 exige:** `e59-fechada` verde + `Room v16` (`word_card_cache`) + `SpeechManager` / `HybridTtsRouter` funcionais para ancorar o balão-gota no `ChatActiveOverlay` e evoluir `word_card_cache` para `v17`.

### Etapa 60 (`E60` — Fechada `e60-fechada`): Balão-Gota de Palavra, Pronúncia PT-BR & Áudio Isolado (`Room v17`)
- **Status:** **Fechada (`e60-fechada`)** · `101` suítes / `473` testes (`0` falhas, `0` erros, `0` ignorados), `scripts/check_design.sh = 0`, `node scripts/verificar-mapa.js` (`43` nós / `55` conexões OK), `Room v17` (`schemas/.../17.json`) e `:app:assembleDebug` verde · [`ADR 0051`](adr/0051-balao-gota-palavra-pronuncia-ptbr-audio-isolado-room-v17.md)
- **Dependência:** `e59-fechada` (`603f4ba`, Room `v16`).
- **Requisitos Cobertos:** `RF-205..RF-210`, `RNF-65..RNF-66`.
- **Objetivo & Escopo:** Ao clicar em palavras nas bolhas da IA ou na correção sugerida pela IA no Chat, abrir balão-gota *Liquid Glass* ancorado na palavra (`ChatActiveOverlay`) com conceito contextual, pronúncia aportuguesada silabada (tônica em MAIÚSCULAS) + dica articulatória para falantes de PT-BR, reprodução automática do som isolado + controles `🔊 Normal (1.0x)` / `🐢 Devagar (~0.65x)` sem alterar a velocidade global do chat, fallback offline/nativo determinístico, cache permanente `Room v17` (`MIGRATION_16_17` aditiva com re-enriquecimento silencioso de cards legados) e unificação com `EnrichedWordCardModal` (`Ver completo`, Léxico e Tetris).
- **Slots Abertos & Extensibilidade Prevista:**
  - Schema `word_card_cache` (`v17`) preparado com `pronunciationPtBr` e `articulationTipPtBr` para inclusão integral no backup/restore da **`E62`** (`RF-203`);
  - Contrato isolado de reprodução por taxa (`speakIsolatedWord(..., rate)`) em `SpeechManager` e componente reutilizável de balão-gota ancorável para futuras superfícies de leitura (`Storie` / `Palace`, se priorizadas após `E62`).
- **Contrato Entregue (`E60 → E61`):** `WordDropPopover`, `PtBrPhoneticFallback`, áudio isolado `1.0x`/`0.65x` em `SpeechManager`/`HybridTtsRouter`, `MIGRATION_16_17` (`17.json`), `EnrichedWordCardModal` atualizado, `E60WordDropBubbleAndPtBrPronunciationTest` (`6/6`), `scripts/check_design.sh = 0`, `verificar-mapa.js` OK e tag `e60-fechada`.

### Etapa 61 (`E61` — Fechada `e61-fechada`): Ajustes em 6 Categorias, Drawer Compacto, Autodetecção IA & Unificação de Metas/Idiomas
- **Status:** **Fechada (`e61-fechada`)** · consolidada junto da `E60` (`101` suítes / `473` testes, `0` falhas, `0` erros, `0` ignorados), `scripts/check_design.sh = 0`, `node scripts/verificar-mapa.js` (`43` nós / `55` conexões OK) e `:app:assembleDebug` verde · [`ADR 0050`](adr/0050-ajustes-6-categorias-drawer-autodetecao-ia-e-higiene-idiomas-e60.md)
- **Dependência:** `e60-fechada` (`ChatActiveOverlay` e fluxo de Chat preservados).
- **Requisitos Cobertos:** `RF-195..RF-200`, `RNF-63`.
- **Contrato Entregue (`E61 → E62`):** Ajustes consolidados em 6 categorias (sem `"Avançado"`), tela única de `IA` com `ApiKeyAutoDetector` + `"Testar conexão"` + `"Sincronizar LLM"`, tela única de `Voz & Áudio` com `"Nuvem e proxy"` inline + seletor de vozes, `Dados` consolidado (`JSON | Anki TSV | CSV`, Backup/Restaurar, Privacidade com Clarity, Apagar dados), `Aparência` em seções leves (`3×2`), `Prática` com lista CEFR vertical, `LexiNavigationDrawer` compacto (`>= 48dp`), remoção de `dailyGoalTarget` e `DailyStudyReminderWorker` com migração idempotente única, limpeza de italiano fixo/plugins `isCuratedItalianOnly`, `E60SettingsDrawerAndAutoDetectTest` verde e tag `e61-fechada`.

### Etapa 62 (`E62` — Fechada `e62-fechada`): Robustez Fase 2, `OnlineTtsEngine.stop()`, Backup Completo & Validação `fontScale 200%`
- **Status:** **Fechada (`e62-fechada`)** · `102` suítes / `478` testes (`0` falhas, `0` erros, `0` ignorados), `scripts/check_design.sh = 0`, `node scripts/verificar-mapa.js` (`43` nós / `55` conexões OK), `Room v17` preservado, `:app:assembleDebug` e `:app:assembleRelease` (R8) verdes · [`ADR 0052`](adr/0052-robustez-fase2-tts-stop-backup-v2-e-fontscale-e62.md)
- **Dependência:** `e61-fechada` (e consome o slot `word_card_cache` `v17` criado na `E60`).
- **Requisitos Cobertos:** `RF-201..RF-204`, `RNF-64`.
- **Contrato Entregue (`E62`):** Reparo linear de JSON + `phase2FailureNotice` + aviso inline e retry em `ConversaScreen` (`RF-201`), cancelamento real de chamadas HTTP em `OnlineTtsEngine.stop()` (`RF-202`), backup local `lexicage_local_backup_v2` com `vocab_tetris_*` e `word_card_cache` `v17` + merge conservador + compatibilidade `v1` (`RF-203`), remoção definitiva de `server_url` legado e `lexicage-classes.jar.bak` (`RF-204`), `E62RobustnessBackupAndFontScaleTest` (`5/5` incl. `fontScale = 2.0f`) e tag `e62-fechada` (`RNF-64`).

### Etapa 63 (`E63` — Fechada `e63-fechada`): Ranking OpenRouter/OpenCode, Resiliência JSON no Chat & Bateria Exaustiva
- **Status:** **Fechada (`e63-fechada`)** · `103` suítes / `483` testes (`0` falhas, `0` erros, `0` ignorados), `scripts/check_design.sh = 0`, `node scripts/verificar-mapa.js` (`43` nós / `55` conexões OK), `:app:assembleDebug` (`app-debug.apk` `112M`) e validação ao vivo OpenRouter/OpenCode + GGUFs locais (`gemma-3-1B-it-QAT-Q4_0.gguf`, `Qwen3-1.7B-Q6_K.gguf`) · [`ADR 0053`](adr/0053-ranking-openrouter-opencode-resiliencia-json-chat-e-bateria-exaustiva-e63.md)
- **Dependência:** `e62-fechada` (`ef57ec1`, `Room v17`).
- **Requisitos Cobertos:** `RF-211..RF-215`, `RNF-67`.
- **Contrato Entregue (`E63`):** Ranking automático de modelos OpenRouter/OpenCode sem fallback Groq (`ApiKeyAutoDetector`), retry sem `response_format` em `HTTP 400` (`OpenAiCompatLlmBackend`), reparo `<think>`/`JSON` e idioma estudado em conjugações (`LLMManager`, `WordCardEnrichmentService` incl. sinônimos `tense`/`conjugations`), suíte permanente `E63ChatExhaustiveCoverageTest` (`5/5`), validação ao vivo OpenRouter/OpenCode, inferência real via `llama.cpp` nos GGUFs locais e tag `e63-fechada`.

### Etapa 64 (`E64` — Fechada `e64-fechada`): Sanitização GGUF, Fallback HTTP 200 Vazio & Tetris Contínuo
- **Status:** **Fechada (`e64-fechada`)** · `scripts/check_design.sh = 0`, `node scripts/verificar-mapa.js` (`45` nós / `58` conexões OK), `Room v17`, renders comparativos validados e tag `e64-fechada` · [`ADR 0054`](adr/0054-sanitizacao-llm-e-tetris-continuo-e64.md)
- **Dependência:** `e63-fechada` (`e87dae4`, `Room v17`).
- **Requisitos Cobertos:** `RF-216..RF-219`, `RNF-68`.
- **Contrato Entregue (`E64`):** Prompt compacto direto + `NativeLlmManager.sanitizeNativeTutorReply` eliminando `<think>`, preâmbulos meta e eco verbatim em `1B–1.7B`; `generateReplyHints` PT-BR resiliente (incl. array top-level); fallback automático em `HTTP 200` vazio preservando `primaryFailure`; peças do Vocab Tetris redesenhadas como formas únicas contínuas sem divisões internas (`VocabTetrisGameBoyPanel.kt`); `E64LlmAndContinuousTetrisTest` (`5/5`) + bateria real GGUF (`gemma-3-1B-it-QAT-Q4_0`, `Qwen3-1.7B-Q6_K`) + PNGs comparativos e tag `e64-fechada`.

### Etapa 65 (`E65` — Fechada `e65-fechada`): Conteúdo Exclusivo por Chat, Anexos Múltiplos N:N & Guarda de Idioma
- **Status:** **Fechada (`e65-fechada`)** · `105` suítes / `494` testes (`0` falhas, `0` erros, `0` ignorados), `scripts/check_design.sh = 0`, `node scripts/verificar-mapa.js` (`46` nós / `59` conexões OK) · [`ADR 0055`](adr/0055-conteudo-exclusivo-por-chat-anexos-multiplos-e-guarda-idioma-e65.md)
- **Dependência:** `e64-fechada` (`Room v17`, `conversa_documentos` N:N existente).
- **Requisitos Cobertos:** `RF-220..RF-225`, `RNF-69..RNF-70`.
- **Metas Mensuráveis & Contrato (`E64 → E65`):**
  - Corrigir `AddContentSheetDialog` para nunca desarmar o vínculo ao chat ativo antes do callback da ação;
  - Centralizar entrada de documentos/textos exclusivamente por chat (redirecionando o estado vazio do Léxico para o Chat e removendo o atalho inline de colar do Léxico);
  - Suporte completo a múltiplos anexos N:N por chat (`DocumentContextRetriever.retrieveMultiple`, promoção/limpeza de `primaryDocumentId` ao desvincular, listagem/remoção no modal do chat e faixa de anexos);
  - Reaproveitamento de documentos já importados no modal do chat (sem *LLM Externa* ali);
  - Descoberta óbvia em chat novo (`chat_empty_attach_material_btn`, badge em `chat_attach_button`) e guarda de idioma (`extractToLexicon = false` + preservação do idioma do chat + banner `chat_doc_lang_mismatch_banner`);
  - `E65ChatContentAttachmentsTest` (com verificação geométrica `360dp`), `:app:testDebugUnitTest` 100% verde, `scripts/check_design.sh`, `node scripts/verificar-mapa.js = EXIT 0` e tag `e65-fechada`.
- **Slots Abertos:** `SlotChatAttachmentSource` em `AddContentSheetDialog` (`reusableDocuments` / `onSelectExistingDocument`) e `extractToLexicon` em `VocabularyRepository` para futuras fontes por chat (ex.: captura de áudio/URL transcrita).

### Etapa 66 (`E66` — Verificada / Aguardando consolidação git para `e66-fechada`): Preenchimento Líquido com Gravidade Real no Vocab Tetris
- **Status:** **Verificada na working tree (`E66TetrisLiquidGravityTest` `7/7` verde, `E60SettingsDrawerAndAutoDetectTest` `8/8` verde, `:app:assembleDebug` `app-debug.apk` `117.504.206` B, `scripts/check_design.sh = 0`, `node scripts/verificar-mapa.js` `49` nós / `65` conexões OK; commit/tag pendentes por coexistência de alterações `ADR 0057` / `Phase2` não commitadas em arquivos compartilhados)** · [`ADR 0056`](adr/0056-preenchimento-liquido-gravidade-vocab-tetris-e66.md)
- **Dependência:** `e65-fechada` (`f517268`, `VocabTetrisGameBoyPanel` com silhuetas contínuas `E64`).
- **Requisitos Cobertos:** `RF-226..RF-230`, `RNF-71`.
- **Metas Mensuráveis & Contrato (`E65 → E66`):**
  - Motor puro `VocabTetrisLiquidPhysics.kt` (`Sensor.TYPE_GRAVITY` / `TYPE_ACCELEROMETER`, rotação de display, deadzone plano-na-mesa, oscilador *slosh* amortecido e solver exato de área via clipping Sutherland-Hodgman + busca binária);
  - Hook Compose `TetrisGravitySensor.kt` com `LifecycleEventObserver` (`ON_RESUME`/`ON_PAUSE`/`onDispose`) e leitura restrita à fase de desenho do `Canvas` (zero recomposição por frame);
  - Renderização líquida + menisco no **tabuleiro expandido**, **mini preview** e **fundo translúcido**, respeitando `LocalReducedMotion`;
  - Toggle `"Líquido com gravidade"` (`switch_tetris_liquid_gravity_enabled`, padrão `true`) em `Ajustes > Aparência`, carga imediata do tabuleiro em `BaseViewModel.setTargetLanguage` e seção recolhível inline `"Registro de problemas"` (`DiagnosticsCenterSection`) em `Ajustes > Dados` (`RF-230`);
  - Suíte `E66TetrisLiquidGravityTest`, `scripts/check_design.sh = 0`, `node scripts/verificar-mapa.js = 0`, PNG comparativo multi-ângulo e novo `:app:assembleDebug`.
