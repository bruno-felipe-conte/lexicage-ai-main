# 07 — Banco de Dados e Modelos

> **Referências cruzadas:** [04_CHAT_E_INTELIGENCIA_ARTIFICIAL.md](04_CHAT_E_INTELIGENCIA_ARTIFICIAL.md) · [06_ARQUITETURA_TECNICA.md](06_ARQUITETURA_TECNICA.md) · [11_MAPA_DE_DEPENDENCIAS_E_IMPACTOS.md](11_MAPA_DE_DEPENDENCIAS_E_IMPACTOS.md)

O aplicativo Android utiliza **dois bancos Room SQLite locais** distintos, além de **SharedPreferences** e um banco **SQLite** separado no servidor Python opcional.

---

## 1. Banco Principal Android: `LexiCageDatabase` (`lexicage_room.db`, Versão 6)

Definido em [`LexiCageDatabase.kt`](file:///mnt/c/Users/bruno/Downloads/lexicage-ai%20%281%29/app/src/main/java/com/example/data/local/LexiCageDatabase.kt) (`exportSchema = false`).

### Entidades e Tabelas (14 Entidades)

| Entidade / Tabela | Papel no Sistema | Relacionamentos / Chaves |
| :--- | :--- | :--- |
| `Documento` (`documentos`) | Textos/documentos importados pelo aluno | `PK: id` |
| `Lema` (`lemas`) | Palavras canônicas extraídas, POS, tradução, `textShare`, `globalUtility`, `priorityScore`, `tier`, `retentionState` (`0..5`) | `PK: id`; FK lógica para `documentoId` |
| `Variacao` (`variacoes`) | Formas flexionadas encontradas para cada lema + contagem | `PK: id`; relacionada a `Lema` via `LemaComVariacoes` (`@Relation`) |
| `Flashcard` (`flashcards`) | Estado FSRS-4.5 persistido no Room (`SpacedRepetitionEntities.kt`) | `PK: id` |
| `Tag` (`tags`) & `LemmaTagCrossRef` | Etiquetagem N:N de lemas | Chave composta (`lemmaId`, `tagId`) |
| `DailyRetentionSnapshot` | Histórico diário de evolução da cobertura Pareto para gráficos | `PK: dateEpoch` / timestamp |
| `VocabolarioItemEntity` & `VocabolarioFtsEntity` | Catálogo lexical de alta densidade com índice Full-Text Search (FTS) | `VocabolarioFtsEntity` indexa busca rápida |
| `Conversa` (`conversas`) | Sessões de chat com título, resumo rolante e timestamps | `PK: id` |
| `ConversaDocumento` (`conversa_documentos`) | Associação N:N entre conversas e documentos | `PK: (conversaId, documentoId)`, FKs com `ON DELETE CASCADE` + índices |
| `MensagemEntity` (`mensagens`) | Histórico de mensagens (`autor`: `USER`/`AI`, `texto`, `bonusWordsJson`) | `PK: id`, FK `conversaId` (`ON DELETE CASCADE`), índices em `conversaId` e `criadaEm` |
| `UsoPalavra` (`usos_palavra`) | Registro de vereditos da IA por lema/mensagem/dia (`diaEpoch`, `veredito`) | `PK: id` autogenerado, índice único `(lemma, mensagemId)`, FK `conversaId` (`SET NULL`) |
| `ErroGramatica` (`erros_gramatica`) | Conselhos gramaticais e regras recorrentes | `PK: id` autogenerado, FK `conversaId` (`ON DELETE CASCADE`), índices em `conversaId` e `regra` |

### Estratégia de Migração e Integridade
- Possui `MIGRATION_5_6` aditiva e explícita criando `conversas`, `conversa_documentos`, `mensagens`, `usos_palavra` e `erros_gramatica` com FKs e índices (`LexiCageDatabase.kt:47-120`).
- Versões `1..4` possuem `fallbackToDestructiveMigrationFrom(1, 2, 3, 4)` (`LexiCageDatabase.kt:130`).

---

## 2. Banco Secundário de Cache: `LemmaCacheDatabase` (`lexicage_lemma_cache.db`, Versão 2)

Definido em [`LemmaCacheDatabase.kt`](file:///mnt/c/Users/bruno/Downloads/lexicage-ai%20%281%29/app/src/main/java/com/example/data/cache/LemmaCacheDatabase.kt) (`exportSchema = false`).

- **`CachedLemmaExtraction`:** Armazena extrações cacheadas por texto/ditado (`CachedLemmaDao`) para evitar chamadas repetidas de LLM (`LemmaCacheManager`).
- **`StoriaEntity`:** Armazena textos enriquecidos do módulo *Storie & Filosofia* (`StoriaDao` / `StoriaRepository`).
- **Migração:** Usa `.fallbackToDestructiveMigration(dropAllTables = true)` (`LemmaCacheDatabase.kt:28`), aceitável por se tratar de banco de cache/conteúdo derivável, mas exige atenção caso armazene histórias autorais do usuário.

---

## 3. Persistência em `SharedPreferences` e Arquivos Locais

| Arquivo / Storage | Uso Principal |
| :--- | :--- |
| `lexicage_storage` | `active_doc_name`, `server_url`, `use_local_server`, sets de `lexicage_favorites` e `lexicage_difficults` (`VocabularyRepository.kt`) |
| `lexicage_llm_prefs` | Provedor ativo, chaves (`gemini_api_key`, `custom_api_key`), URLs e modelos (`BaseViewModel.kt:75-127`, `LLMManager.kt`) |
| `lexicage_chats_storage` | `active_conversa_id` (`ChatRepository.kt:52`) |
| `lexicage_plugins_prefs` | Conjuntos de plugins instalados/desafixados, `notion_webhook_url`, `obsidian_vault_path` (`PluginRegistry.kt`) |
| `lexicage_writing_lab_prefs` | `saved_draft_text`, `show_ruled_lines`, `stylus_only_mode` (`WritingLabViewModel.kt`) |
| `native_llms/` + `tts_cache/` | Modelos `.litertlm` baixados e cache LRU de áudios TTS (20 MB) em `appContext.filesDir`/`cacheDir` |

---

## 4. Banco SQLite do Backend Python (`lexicage.db`)
- Criado por `server.py:38-60` com tabela única `lemmas` (`id`, `doc_name`, `lemma`, `pos`, `translation`, `text_share`, `global_utility`, `priority_score`, `tier`, `retention_state`, `variations_json`, `example_sentence`). Sem isolamento multi-usuário ou migrações.

---

## 5. Modelos de Domínio e Estabilidade Compose
- Modelos-chave anotados com `@Immutable` para evitar recomposições desnecessárias: `ThemeConfig`, `GlobalUiState`, `LLMConfig`, `NativeLlmModelSpec`, `NativeModelInstallState`, `PluginDescriptor`, `LemmaItem`, `ChatMessage`, `WritingAnalysisResult`, `CachedLemmaItem`, `WorldLanguage`, `ProviderOption`, `ParetoChartPoint`, `LexicalParetoData`.
