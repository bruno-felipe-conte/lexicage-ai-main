# ADR 0046 — Parte D (E51 / `e51-p2`): Shadowing, FTS4/Favoritos no Chat, Export/Backup SAF, Widget Vencidos e SPIKE Otimizador FSRS

- **Status:** Aceito
- **Data:** 2026-12-03
- **Etapa / Branch:** `E51` (`e51-p2`, derivada de `e50-p1-fechada` / `031f216`)
- **Requisitos:** `RF-154`..`RF-158`, `RNF-49`

## 1. Contexto
Com a base unificada em `pt-BR` nativo fixo, idioma-alvo configurável sem default (`e53-unificacao-fechada`) e a evolução P1 de Flashcards, Chat Pedagógico e Ponte `"Sessão do dia"` fechada em `e50-p1-fechada` (Room `v14`), resta entregar a **Parte D (`D1`–`D5`)** preservando integralmente:
- zero literais implícitos de idioma-alvo (`NoHardcodedLanguageLiteralTest`);
- zero alterações nos 12 arquivos bloqueados pela frente paralela v2.6.0/C++/Piper (`BUR-14`, incluindo `app/build.gradle.kts` e `gradle/libs.versions.toml`);
- garantia absoluta contra perda de dados do usuário em migrations e restaurações (`RNF-49`).

## 2. Decisões Arquiteturais

### D1 — Shadowing Genérico no Locale Ativo (`ShadowingEvaluator` + `ShadowingPracticeDialog`)
- **Decisão:** Implementar `ShadowingEvaluator` (alinhamento DP palavra-a-palavra sobre normalização Unicode NFD sem acentos e sem pontuação) calculando WER `(substituições + deleções + inserções) / max(1, N)`, nota `0..100` e tokens `ShadowingWordToken` (`MATCH`, `SUBSTITUTION`, `MISSING`).
- **Integração:** `ShadowingPracticeDialog` reutilizável em `ConversaScreen` (ação `"Repetir esta frase"` nos balões IA) e `FSRSFlashcardsWorkspace` (frente/verso sobre frase de exemplo ou palavra), usando `VoiceConversationManager` e `TtsPlayButton` no `Locale` resolvido por `LanguageCatalog` / `StudyLanguageSettings`.

### D2 — Busca Full-Text (`@Fts4`) no Histórico do Chat & Favoritos por Idioma (Room `v15`)
- **Decisão:** Adotar `@Fts4(contentEntity = MensagemEntity::class)` na entidade virtual `MensagemFts` (`mensagens_fts`) sobre SQLite FTS4 nativo do Android (compatível com `minSdk = 24` e com o Room atual, sem nova dependência Gradle) e coluna aditiva `isFavorite INTEGER NOT NULL DEFAULT 0` em `mensagens` via **`MIGRATION_14_15`**.
- **Segurança FTS & Isolamento por Idioma:** `FtsQuerySanitizer.sanitize(raw)` remove metacaracteres SQL/FTS (aspas, operadores, pontuação) antes do `MATCH`, prevenindo exceções de sintaxe FTS4; todas as buscas e fluxos de favoritos filtram estritamente por `c.targetLanguage = :language` para o idioma ativo no `LexiNavigationDrawer` (incluindo chip `"Favoritos"`).

### D3 — Export/Import CSV RFC-4180 & Backup Local SAF + Decisão sobre `.apkg`
- **Decisão Implementada:** Criar `VocabularyCsvCodec` (cabeçalho canônico `palavra,traducao,frase,tags,idioma` com escape RFC-4180) e `LocalBackupManager` (exportação/importação CSV e snapshot JSON local lossless de `documentos`, `lemas`, `variacoes`, `conversas`, `mensagens`, `flashcard_review_logs` e preferências essenciais de estudo via Android SAF `CreateDocument` / `OpenDocument`).
- **Invariante de Merge:** A importação/restauração executa exclusivamente **merge conservador** (match por `(LOWER(TRIM(lema)), language)`), nunca executa `DELETE`/`clearAllTables` e preserva histórico/progresso FSRS existente. Linhas CSV sem `idioma` quando `targetLanguage == null` são ignoradas (nunca assumem `"it"`).
- **Avaliação Formal de `.apkg`:** **Adiado nesta etapa (`D3`)**. O pacote `.apkg` nativo do Anki exige empacotamento ZIP contendo banco SQLite binário `collection.anki2` com esquema legado proprietário de `notes`/`cards`/`col`/`revlog` e mídia numerada; como `AnkiNotionSyncManager.buildAnkiTsv` e `VocabularyCsvCodec` já atendem importação direta no Anki Desktop/AnkiDroid com 100% de confiabilidade e zero risco de corrupção de esquema, mantém-se CSV + TSV + JSON SAF como formatos oficiais.

### D4 — Widget `"N cards vencidos"` sem Violação do Bloqueio `BUR-14`
- **Restrição verificada:** O catálogo `gradle/libs.versions.toml` e `app/build.gradle.kts` (ambos bloqueados sob `BUR-14`) não incluem `androidx.glance:glance-appwidget`.
- **Decisão:** Implementar `LexiDueCardsWidgetProvider` sobre **`AppWidgetProvider` + `RemoteViews` nativos do Android** (`app/src/main/res/layout/widget_due_cards.xml`, `app/src/main/res/xml/lexi_due_cards_widget_info.xml`, registrado no `AndroidManifest.xml`), exibindo `"N cards vencidos"` (ou mensagem amigável quando sem idioma selecionado) para o `targetLanguage` ativo e disparando `PendingIntent` com `EXTRA_OPEN_PLUGIN_ID = "fsrs_flashcards"` + `EXTRA_FSRS_INITIAL_FILTER = "DUE_REVIEW"` tratado em `MainActivity`. Registra-se `BUR-16` para eventual troca opcional da camada visual para Compose Glance quando `BUR-14` for liberado pós-merge v2.6.0.

### D5 — SPIKE: Otimizador On-Device de Parâmetros FSRS (Sem Implementação nesta Etapa)
- **Objetivo do Spike:** Avaliar viabilidade matemática, custo computacional e risco estatístico de personalizar on-device os 17 pesos (`w[0..16]`) do FSRS-4.5 a partir da tabela `flashcard_review_logs` (criada na E50).
- **Análise Técnica:**
  1. **Mínimo de dados:** Regressão empírica sobre curvas exponenciais de memória FSRS-4.5 com 17 parâmetros exige **pelo menos `1.000` logs de revisão válidos distribuídos em `>= 100` cards distintos** do mesmo idioma (com mistura real de `AGAIN/HARD/GOOD/EASY` e intervalos `>= 1 dia`), sob risco severo de *overfitting* e degradação de intervalos em histórico curto.
  2. **Algoritmo & Custo:** Descida por coordenadas (*coordinate descent*) ou L-BFGS com restrições de caixa minimizando *binary cross-entropy (log-loss)* + RMSE ponderado em Kotlin puro (`Dispatchers.Default`, sem dependências nativas), levando ~150–400 ms para 5.000 logs; é computacionalmente viável no Android.
  3. **Critério de segurança:** Novos pesos só podem substituir os padrões se reduzirem o *log-loss* em validação cruzada (*time-split* 80/20) em pelo menos `2%` sobre os pesos padrão FSRS-4.5.
- **Veredito do ADR (`D5`):** **NÃO implementar o otimizador em produção agora.** Manter os **parâmetros padrão FSRS-4.5** até que o acúmulo de `flashcard_review_logs` reais justifique habilitar um otimizador validado por split temporal e *feature flag* em etapa futura (`E54+`).

## 3. Consequências
- Room sobe de `v14` para `v15` com migration aditiva `MIGRATION_14_15` e schema `15.json`.
- Zero alteração em arquivos bloqueados por `BUR-14` e conformidade integral com Design System e `NoHardcodedLanguageLiteralTest`.
