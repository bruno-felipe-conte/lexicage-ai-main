# LexiCage AI — Arquitetura Global, Navegação e Contratos Compartilhados (Handoff 00)

> **Como usar este pacote:** Este arquivo (`00`) descreve a espinha dorsal compartilhada do aplicativo (shell de navegação, persistência Room, segurança de segredos, design system e backlog consolidado). Ao delegar uma tarefa focada para outra LLM, anexe **`./00-arquitetura-global-e-navegacao.md` + o arquivo da área alvo (`./01`..`./05`)**.  
> O histórico de alterações concluídas vive em [`../../CHANGELOG.md`](../../CHANGELOG.md); os handoffs descrevem exclusivamente o **estado atual** e o **backlog aberto**.

---

## 1. Índice dos Arquivos por Área

| Arquivo | Escopo Principal | Principais Símbolos |
| :--- | :--- | :--- |
| [`./00-arquitetura-global-e-navegacao.md`](./00-arquitetura-global-e-navegacao.md) | Shell, TopBar, BottomDock, modais globais, Room v9 + LemmaCache v2, Design System, Segurança | `MainActivity`, `BaseViewModel`, `LexiTopBar`, `LexiDesignComponents`, `AddContentSheetDialog`, `LexiCageDatabase`, `SecretCipher` |
| [`./01-conversa.md`](./01-conversa.md) | Chat com Tutor IA, streaming em 2 fases, áudio/TTS, `WordCounter`, SRS pós-turno, sessões | `ConversaScreen`, `BaseViewModel`, `WordCounter`, `VoiceConversationManager`, `LanguagePreset` |
| [`./02-lexico.md`](./02-lexico.md) | Léxico Pareto 80/20, Palácio de Memória, revisão FSRS, ingestão PDF/FTS4, enriquecimento | `LexicoScreen`, `QuickReviewBanner`, `PalaceContent`, `VocabularyRepository`, `LemmaTranslationEnricher` |
| [`./03-escrita.md`](./03-escrita.md) | Laboratório de Escrita, canvas stylus, OCR multimodal Gemini, ditado, análise gramatical | `WritingLabScreen`, `DrawingCanvas`, `WritingLabViewModel`, `LLMManager › performHandwritingOcr` |
| [`./04-ajustes-e-llms.md`](./04-ajustes-e-llms.md) | Roteamento IA nuvem/offline, Gemini fallback, GGUF `llama.cpp` JNI, LiteRT-LM, 6 temas | `AjustesScreen`, `NativeLlmCatalogCard`, `LlmBackendArchitecture`, `LLMManager`, `NativeLlmManager`, `llama_android_jni.cpp` |
| [`./05-plugins.md`](./05-plugins.md) | Loja de Plugins, `PluginRegistry`, `LexiCoreBridge`, `ActivePluginWorkspaceModal`, 12+1 workspaces | `PluginStoreScreen`, `PluginRegistry`, `LexiCoreBridge`, `PluginContracts`, `ui/screens/plugins/*` |

---

## 2. Glossário de Design System (ADR-0007)

> **Regra de ouro:** O visual vigente do app é **Atelier Editorial Ancorado** (ADR-0007) — superfícies **100% sólidas**, barras ancoradas em `Column` (`LexiTopBar` → conteúdo `weight(1f)` → `LexiGlassBottomDock`) e bordas hairline `1.dp`. **Não reintroduza transparência flutuante nem menisco de água.**

| Nome Legado no Código | Comportamento Real Atual (ADR-0007) |
| :--- | :--- |
| `LexiGlassBottomDock` | Dock inferior **sólido** (`colors.surface`) ancorado com `navigationBarsPadding()`. |
| `LexiGlassInputBar` | Barra de entrada do chat **sólida** com borda hairline `1.dp` e alvos `>= 48.dp`. |
| `LexiGlassModalContainer` | Contêiner modal **sólido** (`colors.card`), raio `20.dp` e sombra `elevationFloating`. |
| `Modifier.lexiWaterMeniscus` / `showMeniscus` | **No-op** mantido apenas por compatibilidade de assinatura com workspaces. |
| `LexiSurfaceCard(translucent = ...)` | Renderiza superfície **sólida** (`containerColor`, default `colors.card`) com borda hairline. |

- **6 Temas Dinâmicos:** 3 Claros (`Cupertino Pure`, `Pergaminho`, `Sálvia`) e 3 Escuros (`Espresso`, `Midnight`, `Floresta`).
- **Restrições Obrigatórias:** alvos táteis `>= 48.dp` (WCAG 2.2 AA), modelos de lista anotados com `@Immutable`, validação via `./scripts/check_design.sh` (0 violações).

---

## 3. Estado Atual — Navegação, Persistência e Segurança

### 3.1 Shell de Navegação (`MainActivity › LexiCageAppRoot`)

```mermaid
flowchart TD
    Main["MainActivity › LexiCageAppRoot"] --> TopBar["LexiTopBar (global_top_bar)"]
    Main --> Banner["Banner ImportUiState (import_ui_state_banner)"]
    Main --> Content{"activePluginWorkspaceId != null?"}
    Main --> Dock["LexiGlassBottomDock (5 abas)"]

    TopBar --> ImportBtn["+ Conteúdo (import_doc_button)"]
    TopBar --> CovBar["Barra Pareto 2 Camadas (Sólida + Hoje)"]
    TopBar --> PinnedRow["Chips de Plugins Fixados (top_bar_plugin_chips_row)"]

    ImportBtn --> AddSheet["AddContentSheetDialog (add_content_sheet)"]
    AddSheet --> PickFile["add_content_upload_file_btn -> SAF Picker (PDF/TXT/MD)"]
    AddSheet --> PasteModal["add_content_paste_text_btn -> ImportTextDialog"]

    Content -->|Sim| PluginModal["ActivePluginWorkspaceModal (active_plugin_workspace_id)"]
    Content -->|Não| Tabs["AnimatedContent (when activeTab)"]

    Tabs --> T0["0: LexicoScreen"]
    Tabs --> T1["1: ConversaScreen"]
    Tabs --> T2["2: WritingLabScreen"]
    Tabs --> T3["3: AjustesScreen"]
    Tabs --> T4["4: PluginStoreScreen"]
```

### 3.2 Persistência Room (`LexiCageDatabase` v9 & `LemmaCacheDatabase` v2)

```mermaid
erDiagram
    DOCUMENTO ||--o{ DOCUMENTO_CHUNK : contem
    DOCUMENTO_CHUNK ||--|| DOCUMENTO_CHUNK_FTS : indexa_fts4
    DOCUMENTO ||--o{ LEMA_OCORRENCIA : referencia
    LEMA ||--o{ LEMA_OCORRENCIA : ocorre_em
    LEMA ||--o{ VARIACAO : flexoes
    LEMA ||--o{ FLASHCARD : revisao_fsrs
    LEMA ||--o{ LEMMA_TAG_CROSS_REF : possui
    TAG ||--o{ LEMMA_TAG_CROSS_REF : agrupa

    CONVERSA ||--o{ CONVERSA_DOCUMENTO : vincula
    DOCUMENTO ||--o{ CONVERSA_DOCUMENTO : ancora
    CONVERSA ||--o{ MENSAGEM_ENTITY : contem
    CONVERSA ||--o{ USO_PALAVRA : registra_uso
    CONVERSA ||--o{ ERRO_GRAMATICA : registra_erro

    VOCABOLARIO_ITEM ||--|| VOCABOLARIO_FTS : indexa_fts4
```

- `LexiCageDatabase` (`version = 9`, `exportSchema = true`, `room.schemaLocation = $projectDir/schemas`) mantém migrações explícitas `5→6`, `6→7`, `7→8`, `8→9` (com teste automatizado `8→9` preservando progresso SRS) e `.fallbackToDestructiveMigrationFrom(1, 2, 3, 4)` (versões `>= 5` nunca são destruídas).
- `LemmaCacheDatabase` (`version = 2`) isola histórias interativas (`storie`) e cache morfológico.

### 3.3 Segurança de Segredos e Rede
- `AndroidManifest.xml`: `android:usesCleartextTraffic="false"`.
- **Android Keystore (`SecretCipher`):** `geminiApiKey` e `customApiKey` (`LlmSettingsRepository`), `hf_token` (`NativeLlmManager`) e `notion_webhook_url` (`PluginRegistry`, com migração transparente de texto plano e validação `https://` na borda).

---

## 4. Backlog Consolidado da Camada Global

| ID | Pri | Item | Critério de Pronto |
| :--- | :---: | :--- | :--- |
| `GLB-01` | P2 | Remover `app/src/main/cpp/llama.cpp/spm-headers/` (symlinks exclusivos de Swift Package Manager que geram pseudo-diff no Git Windows) | `git status` limpo tanto no WSL2 quanto no Windows |
| `GLB-02` | P2 | Arquivar ou remover `server.py` (resíduo FastAPI legado, mantido intocado pela decisão D3) | Decisão final de arquivamento documentada |
| `GLB-03` | P2 | Adicionar passo de CI validando que toda `testTag` citada em `docs/handoff/` existe em `app/src/main` | Script de checagem passando com exit 0 |

---

## 5. Arquivos, Símbolos e `testTag` Globais

| Símbolo | `testTag` | Ação / Efeito |
| :--- | :--- | :--- |
| `LexiTopBar` | `global_top_bar`, `import_doc_button`, `top_bar_plugin_chips_row`, `top_bar_plugin_chip_${id}`, `top_bar_plugin_overflow_chip` | Barra superior, entrada de conteúdo e atalhos de plugins |
| `MainActivity › LexiCageAppRoot` | `import_ui_state_banner` | Banner de progresso/sucesso/erro de importação |
| `AddContentSheetDialog` | `add_content_sheet`, `add_content_close_btn`, `add_content_upload_file_btn`, `add_content_paste_text_btn` | Entrada dual SAF (PDF/TXT/MD) ou texto colado |
| `LexiDesignComponents › LexiGlassBottomDock` | `tab_button_lexico`, `tab_button_conversa`, `tab_button_escrita`, `tab_button_ajustes`, `tab_button_plugins` | Navegação entre as 5 abas principais |

> **Regenerar tabela de tags:** `grep -rn 'testTag("' app/src/main/java/com/example/`
