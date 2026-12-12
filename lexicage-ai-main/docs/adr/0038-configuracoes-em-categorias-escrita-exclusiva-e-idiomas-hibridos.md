# ADR 0038 — Configurações em Categorias, Escrita Exclusiva por Preferência e Idiomas Híbridos (`E49`)

- **Status:** Em `/plan` (Aguardando `"aprovado"` para `/build` na Etapa `E49`)
- **Data:** 01/12/2026
- **Etapa / Requisitos:** `E49` (`RF-120`, `RF-121`, `RF-122`, `RF-123`, `RNF-43`)

---

## 1. Contexto
Durante o `/discover` + `/grill-me`, o usuário pediu três evoluções estruturais antes do Tetris de Vocabulário (`E51`):
1. Reduzir a sobrecarga visual da aba **Ajustes**, organizando a tela raiz como uma lista de categorias estilo Android (cada bloco abre uma subtela focada, mantendo opções técnicas em *Avançado* recolhido por padrão).
2. Mover a escolha entre **Escrita à mão** e **Escrita digitada** da aba **Escrita** para **Configurações > Prática**, exibindo na aba Escrita exclusivamente o modo selecionado (`Escrita digitada` como padrão inicial).
3. Expandir os idiomas prontos de fábrica de `7` (`IT, EN, ES, FR, DE, JA, PT`) para **`11`** (incluindo explicitamente **Russo, Chinês, Norueguês e Tailandês**) e permitir cadastrar **qualquer idioma customizado** por BCP-47 com instruções pedagógicas geradas via IA ou editadas manualmente.

## 2. Decisões Tomadas

### Decisão 1 — Hub de Categorias estilo Android em `AjustesScreen`
- **Opções consideradas:**
  - *A:* Manter todos os cards empilhados em um único scroll vertical com seções expansíveis.
  - *B (Escolhida):* Substituir a tela raiz de `BasicSettingsContent` por um Hub de Categorias clicáveis (`Prática`, `Idiomas`, `Aparência`, `Voz & Áudio`, `Inteligência Artificial`, `Dados` + entrada recolhida para `Avançado`), abrindo uma subtela dedicada por categoria com `BackHandler` e barra de retorno `>= 48.dp`.
- **Consequências e impacto em testes legados:**
  - `AdvancedSettingsScreen` e todos os `testTag`s internos dos cards permanecem preservados nas respectivas subtelas.
  - Alguns testes legados (`AdvancedSettingsFocusModeE37Test`, `UxReorganizationI06Test`, `HybridTtsEngineE42Test`, `AccessibilityAndThemesE2ETest`, `LiquidGlassHarmonizationE2ETest`, `LlmAndUiPolishTest`, `StabilizationI07Test`) que assumiam todos os cards montados simultaneamente no scroll raiz de `AjustesScreen` precisarão navegar 1 toque na categoria correspondente (autorizado por este ADR mantendo 100% das asserções originais intactas).

### Decisão 2 — Modo Exclusivo de Escrita em `WritingLabScreen`
- **Opções consideradas:**
  - *A:* Manter seletor `Canvas / Teclado / Ambos` em `WritingLabScreen` usando `Configurações > Prática` apenas como padrão inicial.
  - *B (Escolhida):* Remover o seletor de modo (`LexiSegmentedControl` / `focus_button_*`) de `WritingLabScreen` e renderizar exclusivamente `TYPED` (padrão inicial) ou `HANDWRITING`, expondo no modo `HANDWRITING` a prévia do texto reconhecido por OCR + botão `Analisar` para o fluxo permanecer 100% funcional sem troca de tela.
- **Consequências:**
  - Qualquer teste legado que clicava nos antigos botões `focus_button_canvas` / `focus_button_text` dentro da tela passa a selecionar `WritingPracticeMode` via parâmetro ou via `Configurações > Prática`.

### Decisão 3 — Catálogo de 11 Idiomas + Perfil Dinâmico Híbrido (`BCP-47` + IA/Manual)
- **Fontes verificadas (Google ML Kit Digital Ink Recognition):**
  - Versão em uso no projeto: `com.google.mlkit:digital-ink-recognition:19.0.0`.
  - Tags oficiais confirmadas na documentação do Google ML Kit Digital Ink: `"ru"` (Russo / Cirílico), `"zh-Hani-CN"` (Chinês Simplificado / Han), `"no"` (Norueguês / Latino) e `"th"` (Tailandês / Thai).
- **Decisão:**
  - Expandir `LanguagePresetRegistry` de `7` para **`11`** presets built-in (`it`, `en`, `ru`, `zh`, `nb` [normalizando `"no" -> "nb"`], `de`, `th`, `es`, `fr`, `ja`, `pt`).
  - Autorizar atualização de `OfflineDigitalInkOcrE24Test` (`assertEquals(7, allPresets.size)` → `11`).
  - Criar `UserLanguageProfileRepository` para gerenciar lista pessoal (`Meus Idiomas`) + perfis customizados por código BCP-47 validado por regex e diretiva pedagógica sanitizada (`<= 600` chars).

## 3. Plano de Reversão
- Zero migrations Room (`v10` intacto) e zero novas dependências Gradle na `E49`.
- Tudo é reversível via `git revert` sobre os commits da `E49` restaurando integralmente `e48-fechada`.
