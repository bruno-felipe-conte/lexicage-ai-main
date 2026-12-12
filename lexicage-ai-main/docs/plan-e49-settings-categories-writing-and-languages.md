# Plano Arquitetural — Etapa 49 (`E49`): Configurações em Categorias, Escrita Exclusiva & Idiomas Híbridos

> **Fase:** `/plan` (Aguardando `"aprovado"` para iniciar `/build`)  
> **Base:** `0e0eb89` (`tag: e48-fechada`, Room `v10`, `0` violações em `scripts/check_design.sh`)  
> **ADR de Referência:** [`docs/adr/0038-configuracoes-em-categorias-escrita-exclusiva-e-idiomas-hibridos.md`](adr/0038-configuracoes-em-categorias-escrita-exclusiva-e-idiomas-hibridos.md)  
> **Requisitos Cobertos:** `RF-120`, `RF-121`, `RF-122`, `RF-123`, `RNF-43`

---

## 1. Referências Oficiais Verificadas
- **Google ML Kit Digital Ink Recognition (`digital-ink-recognition:19.0.0`, já presente no projeto):** tags BCP-47 oficiais confirmadas em `developers.google.com/ml-kit/vision/digital-ink-recognition/base-models`: `ru` (Russo / Cirílico), `zh-Hani-CN` (Chinês / Han), `no` (Norueguês / Latino) e `th` (Tailandês / Thai).
- **Android Jetpack Compose & Material 3:** navegação hierárquica in-screen via `BackHandler`, alvos `>= 48.dp` (`LocalLexiTokens.current.touchTargetMin`), `@Immutable` em modelos de catálogo e `LocalReducedMotion` / `LexiHaptics`.

---

## 2. Arquitetura, Fronteiras de Confiança e Fluxo de Dados

```mermaid
flowchart TD
    subgraph TB1["TB1 — UI Compose (Atelier Editorial / Liquid Glass)"]
        AJ["AjustesScreen<br/>(Hub de Categorias + 6 Subtelas)"]
        ADV["AdvancedSettingsScreen<br/>(Recolhido por padrão)"]
        WLAB["WritingLabScreen<br/>(Modo Exclusivo TYPED | HANDWRITING)"]
        AJ -->|Abre categoria| AJ
        AJ -->|Botão Avançado| ADV
    end

    subgraph TB2["TB2 — Domínio & Persistência Local (Room v10 + SharedPreferences)"]
        VM["BaseViewModel"]
        UIPREF["UiPreferencesRepository<br/>WritingPracticeMode + Slot Tetris Aparência"]
        LANGREG["LanguagePresetRegistry<br/>(11 Idiomas Nativos)"]
        LANGPROF["UserLanguageProfileRepository<br/>(Meus Idiomas + Perfis Customizados)"]
        OCRMAP["DigitalInkLanguageMapper<br/>(Tags + Resolução Dinâmica BCP-47)"]
        VM --> UIPREF
        VM --> LANGPROF
        AJ <-->|StateFlow + Callbacks| VM
        WLAB <-->|writingPracticeMode| VM
        LANGPROF -->|Fallback / Merge| LANGREG
        OCRMAP -->|Consulta perfil| LANGPROF
        OCRMAP -->|Fallback preset| LANGREG
    end

    subgraph TB3["TB3 — Rede & Modelos Externos"]
        LLM["LLMManager.generateLanguageProfileWithAi"]
        MLKIT["ML Kit Digital Ink Model Manager"]
        LANGPROF -->|Geração assistida opcional| LLM
        OCRMAP -->|Download por tag BCP-47| MLKIT
    end
```

---

## 3. Contratos, Módulos e Slots Previstos

1. **Catálogo de Categorias (`app/src/main/java/com/example/ui/ajustes/SettingsCategoryCatalog.kt`)**
   - `@Immutable enum class SettingsCategory(val routeId: String)` com 6 categorias: `PRACTICE`, `LANGUAGES`, `APPEARANCE`, `VOICE_AUDIO`, `AI_TUTOR`, `DATA`.
   - Helper de títulos/descrições PT-BR / IT respeitando `AppLanguage`.
2. **Preferências de Prática e Slot Aparência Tetris (`app/src/main/java/com/example/data/UiPreferencesRepository.kt`)**
   - `enum class WritingPracticeMode { TYPED, HANDWRITING }` (`TYPED` padrão na 1ª instalação).
   - Slots declarados em `Configurações > Aparência` (consumidos integralmente pela **`E51`** sem lógica do tabuleiro na `E49`):
     - `enum class TetrisBoardSize(val cols: Int, val rows: Int) { COMPACT_8X6(8, 6), STANDARD_8X8(8, 8), WIDE_8X12(8, 12) }` (`STANDARD_8X8` padrão).
     - `enum class TetrisBackgroundStyle { DARK_GAMEBOY, FOLLOW_THEME }` (`DARK_GAMEBOY` padrão).
     - `tetrisFadeEnabled: Boolean = false` (desligado por padrão).
3. **Idiomas Expandidos + Perfil Híbrido (`LanguagePreset.kt` + `UserLanguageProfileRepository.kt` + `OfflineDigitalInkOcrService.kt`)**
   - `LanguagePresetRegistry` ampliado de `7` para **`11`** presets built-in: `it`, `en`, `ru`, `zh`, `nb` (normalizando `"no" -> "nb"`), `de`, `th`, `es`, `fr`, `ja`, `pt`.
   - `DigitalInkLanguageMapper`: adiciona `"ru" to "ru"`, `"zh" to "zh-Hani-CN"`, `"nb" to "no"`, `"no" to "no"`, `"th" to "th"` + resolução dinâmica em cascata (`customDigitalInkTag -> bcp47Locale -> isoCode`) para idiomas customizados (`RF-123`).
   - `UserLanguageProfileRepository` (`SharedPreferences` `"lexicage_language_profiles"`, protegido por `AppErrorReporter.runCatchingReported`):
     - `@Immutable data class CustomLanguageProfile(val isoCode: String, val displayName: String, val nativeName: String, val bcp47Locale: String, val digitalInkTag: String, val pedagogicalDirective: String)`.
     - Lista pessoal `userLanguageCodes` (adicionar, ativar como idioma padrão das novas sessões/estudo, remover com diálogo diferenciando *"Ocultar da lista"* vs. *"Remover e apagar vocabulário"*).
     - `LLMManager.generateLanguageProfileWithAi(...)` gera rascunho de `pedagogicalDirective` em JSON validado (nunca trava se offline; usuário edita manualmente quando quiser).
4. **Modo Exclusivo de Escrita (`app/src/main/java/com/example/ui/screens/WritingLabScreen.kt`)**
   - Novo parâmetro retrocompatível `writingPracticeMode: WritingPracticeMode = WritingPracticeMode.TYPED`.
   - Remove `LexiSegmentedControl` (`focus_button_canvas` / `focus_button_text` / `focus_button_both`).
   - Quando `TYPED`: exibe apenas `card_text_section` + botão Analisar + resultados.
   - Quando `HANDWRITING`: exibe `card_canvas_section` + prévia editável/leitura do texto transcrito pelo OCR + botão Analisar + resultados (slot pronto para receber `preloadedPracticeWord` na `E51`).

---

## 4. Todos os Estados da Interface (E49)
- **Carregando:** geração assistida de instruções pedagógicas via IA mostra spinner e desabilita reenvio concorrente.
- **Vazio:** estado claro quando não há idiomas customizados adicionados além da lista pessoal padrão.
- **Erro:** validação inline de BCP-47 inválido, e falha de rede/IA ao gerar perfil registra em `AppErrorReporter` (`ErrorDomain.LLM_CLOUD`) oferecendo edição manual imediata.
- **Sucesso:** feedback visual + `LexiHaptics.perform(..., HapticStyle.SUCCESS, ...)` ao ativar modo de escrita ou salvar perfil de idioma.
- **Offline:** adição/edição manual de idioma customizado, escolha de modo de escrita e aparência funcionam 100% offline; botão de assistente IA indica quando sem rede.

---

## 5. Decomposição em Tarefas de 1 Commit (`T49.1` a `T49.6`)

| Tarefa | Escopo (1 Commit) | Critério de Aceite Verificável |
| :--- | :--- | :--- |
| **T49.1** | Expandir `LanguagePreset.kt` (`11` idiomas) e `DigitalInkLanguageMapper` (`ru`, `zh-Hani-CN`, `no`, `th` + fallback dinâmico BCP-47); atualizar `OfflineDigitalInkOcrE24Test`. | Todos os 11 presets e um idioma customizado (ex.: `ko-KR`) resolvem tags BCP-47/OCR válidas; `OfflineDigitalInkOcrE24Test` verde. |
| **T49.2** | Criar `UserLanguageProfileRepository.kt` (validação BCP-47 + sanitização + lista pessoal) + `LLMManager.generateLanguageProfileWithAi` + exposição em `BaseViewModel` e `ContextPackBuilder`. | Testes unitários validam CRUD de idiomas, remoção segura, rejeição de BCP-47 inválido e sanitização de diretiva contra prompt injection. |
| **T49.3** | Persistir `WritingPracticeMode` (`TYPED` padrão / `HANDWRITING`) + slots Tetris (`TetrisBoardSize`, `TetrisBackgroundStyle`, `tetrisFadeEnabled`) em `UiPreferencesRepository` + `BaseViewModel`; atualizar `WritingLabScreen.kt` para modo exclusivo. | Com `TYPED`, apenas teclado aparece; com `HANDWRITING`, apenas canvas + OCR/Analisar aparecem; sem seletor de modo na tela de Escrita. |
| **T49.4** | Criar `SettingsCategoryCatalog.kt` e refatorar `AjustesScreen.kt` em Hub de Categorias estilo Android + 6 subtelas dedicadas (incluindo `Prática`, `Idiomas` com diálogo customizado e `Aparência` com slots Tetris), mantendo `AdvancedSettingsScreen` separado e ajustando testes legados conforme `ADR 0038`. | Cada categoria abre subtela com `BackHandler` e alvos `>= 48.dp`; todos os cards internos preservam seus `testTag`s. |
| **T49.5** | Criar `SettingsCategoriesAndLanguagesE49Test.kt` (`RF-120..RF-123` + `RNF-43`), rodar `bash scripts/check_design.sh`, suíte completa `:app:testDebugUnitTest :app:assembleDebug` e inspeção visual (`412dp`/`360dp` claro/escuro). | `0` violações em `check_design.sh`; 100% dos testes passando; `app-debug.apk` gerado. |
| **T49.6** | Fase `/act`: 5 Porquês, atualizar Matriz (`RF-120..RF-123`, `RNF-43`) em `docs/01-requisitos.md`, `docs/02-roadmap.md`, `docs/04-registro-pdca.md` e criar tag `e49-fechada`. | Documentação 100% sincronizada e tag `e49-fechada` criada em `main`. |
