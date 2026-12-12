# Plano Fase 6 — Itens de escopo grande do relatório de 12/12/2026

> **Para quem vai executar (humano ou LLM):** este documento é autossuficiente. Siga as seções na ordem,
> execute cada passo literalmente, rode a verificação indicada ao fim de cada item e faça **um commit por item**.
> Não misture itens no mesmo commit. Não altere nada fora dos arquivos listados sem registrar o motivo no commit.
> Origem: `docs/RELATORIO_ANALISE_COMPLETA_2026-12-12.md` (§12.6 "não feito" e §10) — itens A8, PL4b, C9-parte 2, D4,
> botão "Reportar resposta" e especificações dos 7 plugins sem ADR/RF.

---

## 0. Regras que valem para todos os itens

### 0.1 Ambiente e comandos (Windows, PowerShell)

```powershell
. D:\android-toolchain\env.ps1
Set-Location "C:\Users\vini1\Downloads\lexicage-ai-main-master\lexicage-ai-main-master\lexicage-ai-main"
```

| Verificação | Comando | Resultado esperado |
|---|---|---|
| Compilar | `.\gradlew.bat :app:compileDebugKotlin --console=plain -q` | `$LASTEXITCODE -eq 0`, nenhuma linha `e:` |
| Design lint | `powershell -File D:\android-toolchain\check_design.ps1` | `Violacoes atuais: 0 (baseline: 0)` |
| Testes de um item | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.Fase6*Test" --console=plain -q` | `EXIT=0` |
| Suíte completa | `.\gradlew.bat :app:testDebugUnitTest --console=plain -q` | ler XML em `app\build\test-results\testDebugUnitTest` e somar `failures=0 errors=0` (hoje **619** testes) |
| APK | `.\gradlew.bat :app:assembleDebug --console=plain -q` | `app\build\outputs\apk\debug\app-debug.apk` |

Somar os XML:

```powershell
$t=0;$f=0;$e=0; Get-ChildItem "app\build\test-results\testDebugUnitTest" -Filter "*.xml" | ForEach-Object { $x=[xml](Get-Content $_.FullName); $t+=[int]$x.testsuite.tests; $f+=[int]$x.testsuite.failures; $e+=[int]$x.testsuite.errors }; "TOTAL tests=$t failures=$f errors=$e"
```

- **Nunca** rode duas tarefas `testDebugUnitTest` ao mesmo tempo (compartilham `binary/`).
- Se `bundleDebugClassesToRuntimeJar` falhar com "arquivo já está sendo usado", rode `.\gradlew.bat --stop`, espere o `java.exe` órfão sair e repita.
- Em PowerShell 5.1 não existem `&&`, `??`, `?.`. Mensagens de commit multi-linha: escreva num arquivo e use `git commit -F arquivo`.
- Git: `& "C:\Program Files\Git\cmd\git.exe"` (não está no PATH). Remoto: `origin` = `https://github.com/bruno-felipe-conte/lexicage-ai.git`, branch `main`.

### 0.2 Invariantes do projeto (AGENTS.md — leia o arquivo inteiro antes de começar)

1. Cores só via `theme.colors.*`; raios/espaços/alvos via `LocalLexiTokens.current`; tipografia via `MaterialTheme.typography.*` (estilos extras `chipLabel`, `chatBody` em `ui/theme`).
2. Reutilize `LexiSurfaceCard`, `LexiActionButton`, `LexiPillBadge`, `LexiSectionHeader`, `LexiSegmentedControl`, `LexiEmptyState`, `LexiGlassModalContainer` antes de criar componente.
3. Clicáveis customizados usam `bouncingClickable`; alvo mínimo 48 dp (`heightIn(min = tokens.touchTargetMin)`).
4. **Nunca remova nem renomeie um `testTag` existente.** Pode adicionar.
5. Modelos passados a `LazyColumn`/telas: `@androidx.compose.runtime.Immutable`.
6. LLM: `maxTokens >= 2048` em nuvem; `thinkingConfig` só via allowlist; fallbacks isolados por provedor; preservar `primaryFailure`; `LlmError` como `data object`; on-device compacto (`compactOnDevice`, `buildCompactNativeUserPrompt`).
7. Webhooks/APIs externas exigem `https://` (http só para `localhost`, `127.0.0.1`, `10.0.2.2`).
8. Room está na **versão 17**. Qualquer coluna nova = `version = 18` + `MIGRATION_17_18` aditiva (padrão: checar `PRAGMA table_info` antes de `ALTER TABLE`, como `MIGRATION_16_17` em `LexiCageDatabase.kt:621`) + exportar `app/schemas/.../18.json` + registrar em `addMigrations(...)`.
9. Testes Robolectric: `SharedPreferences` e `PluginRegistry` persistem entre classes no mesmo fork. Todo teste que grava prefs/instala plugin **limpa no `finally`** (ver `Fase4SegurancaLgpdTest.s7_*` e `Fase3PluginsIntegradosTest.pl4a_*` como modelo).

### 0.3 Formato de commit

```
<tipo>(<escopo>): <resumo em pt-BR sem acento obrigatório>

- bullet por mudança relevante
- Testes: <classe(s)>
Refs: docs/plan-fase6-escopo-grande-a8-pl4b-c9b-d4-reportar-specs.md §<n>
```

Tipos: `feat`, `fix`, `refactor`, `docs`, `perf`, `test`.

### 0.4 Ordem recomendada e dependências

| Ordem | Item | Esforço | Depende de |
|---|---|---|---|
| 1 | §6 Especificações dos 7 plugins (docs) | P | nada — escreva antes de mexer nos plugins |
| 2 | §5 Botão "Reportar resposta" | P/M | Room v18 (define a migration que §2 pode reaproveitar) |
| 3 | §3 C9 parte 2 — regeneração on-device | M | nada |
| 4 | §2 PL4b — intenção no chat → plugin | M/G | §6 (specs dizem o payload de cada plugin) |
| 5 | §4 D4 — App Startup + baseline profile | M | nada (último porque mexe no Gradle) |
| 6 | §1 A8 — design system em Escrita/Dashboard/Canvas | G | nada; pode ser dividido em 3 commits |

---

## 1. A8 — Migrar Laboratório de Escrita, Dashboard e Canvas para o design system

### 1.1 Objetivo
Zerar literais visuais fora do design system nas três telas que ficaram de fora do "Liquid Glass", sem mudar comportamento, e estender o lint para pegar regressões.

### 1.2 Estado atual (medido em 12/12/2026)

| Arquivo | Linhas | Literais `N.dp` | Chamadas `Lexi*` | `Color.White/Black` | `RoundedCornerShape(N)` |
|---|---|---|---|---|---|
| `app/src/main/java/com/example/ui/screens/WritingLabScreen.kt` | 1476 | 112 | 4 | 4 | 3 |
| `app/src/main/java/com/example/ui/screens/VocabularyProgressDashboard.kt` | 940 | 67 | 0 | 0 | 2 |
| `app/src/main/java/com/example/ui/screens/DrawingCanvas.kt` | 946 | 86 | 15 | 15 | 5 |

Composables principais: `WritingLabScreen` (:221), `AnalyzeWritingActionButton` (:764), `CollapsibleSectionCard` (:823), `NoticeBanner` (:915), `VoiceCageBar` (:965), `AnalysisResultCard` (:1086), `CorrectionItem` (:1375), `StyleAdviceItem` (:1428); `LexicalCageEvolutionChart` (:74), `VocabularyProgressDashboard` (:427), `LegendDot` (:920); `DrawingCanvas` (:137), `exportStrokesHighResolutionBase64` (:867).

### 1.3 Regras de substituição (aplicar mecanicamente)

| Encontrou | Troque por |
|---|---|
| `RoundedCornerShape(4.dp)`/`(6.dp)`/`(8.dp)` | `RoundedCornerShape(tokens.radiusSmall)` |
| `RoundedCornerShape(12.dp)`/`(14.dp)`/`(16.dp)` | `RoundedCornerShape(tokens.radiusMedium)` |
| `RoundedCornerShape(20.dp)`..`(28.dp)` | `RoundedCornerShape(tokens.radiusLarge)` (ou `radiusModal` em modais) |
| `padding(4.dp)` / `spacedBy(4.dp)` | `tokens.spacingXs` |
| `padding(8.dp)` / `spacedBy(8.dp)` | `tokens.spacingSm` |
| `padding(16.dp)` / `spacedBy(16.dp)` | `tokens.spacingMd` |
| `padding(24.dp)` | `tokens.spacingLg` |
| `height(44.dp)`/`(48.dp)` em clicável | `heightIn(min = tokens.touchTargetMin)` |
| `Color.White` como **fundo do papel do canvas** | `theme.colors.card` (claro) — ver exceção abaixo |
| `Color.White`/`Color.Black` como **tinta do traço** | `theme.colors.textPrimary` |
| `Color(0x...)` qualquer | `theme.colors.<semântico>` (`accent`, `accentSoft`, `success`, `warning`, `border`, `textSecondary`) |
| `fontSize = N.sp` | um estilo de `MaterialTheme.typography` (`labelSmall` 11, `chipLabel` 12, `bodyMedium` 14, `chatBody` 15, `titleMedium` 16, `titleLarge` 22) |
| `Card(...)` / `Surface(...)` com borda+cor | `LexiSurfaceCard(theme, cornerRadius = tokens.radiusMedium, contentPadding = ...)` |
| `Button`/`OutlinedButton` | `LexiActionButton(text, onClick, theme, outlined = ...)` |
| cabeçalho de seção manual (Text bold + divider) | `LexiSectionHeader` |

**Exceção obrigatória — `DrawingCanvas`:** o bitmap exportado para OCR (`exportStrokesHighResolutionBase64`, :867) **continua** sendo traço preto sobre fundo branco puro (`android.graphics.Color.BLACK/WHITE`) — o reconhecedor ML Kit Digital Ink e o OCR Gemini esperam isso. Só a **renderização na tela** usa cores do tema. Não troque nada dentro de `exportStrokesHighResolutionBase64`. Dimensões geométricas do canvas (`strokeWidth`, `threshold` de `isPointNearStroke`, raio de borracha) **não são tokens de layout** — mantenha em px/dp literais e marque com `// geometria do traço, não layout`.

Literais que podem ficar (documente com comentário `// A8: literal intencional`): tamanhos de ícone (`size(16.dp)`, `size(20.dp)`), espessuras de divisor (`0.5.dp`, `1.dp`), offsets de animação, dimensões de gráfico em `LexicalCageEvolutionChart` (alturas de barra, eixos).

### 1.4 Passos

1. **Commit A8-a (WritingLabScreen):**
   1. No topo de cada composable que vai usar tokens, garanta `val tokens = LocalLexiTokens.current` e `val colors = theme.colors` (o parâmetro `theme: ThemeConfig` já existe nessas funções; se não existir, adicione com o mesmo nome usado nas chamadas vizinhas).
   2. Aplique a tabela §1.3 de cima para baixo no arquivo. Substitua `CollapsibleSectionCard` e `AnalysisResultCard` internos por `LexiSurfaceCard` mantendo os mesmos `testTag`s (grep `testTag(` antes e depois: a lista tem de ser idêntica).
   3. `NoticeBanner` → `LexiPillBadge` quando for uma linha; mantenha o componente se for multi-linha, mas com tokens.
   4. Compile, check_design, rode `--tests "*Writing*" --tests "*E18*"`.
2. **Commit A8-b (VocabularyProgressDashboard):** mesma mecânica; cores das séries do gráfico vêm de `listOf(colors.accent, colors.success, colors.warning, colors.textSecondary)` — nunca literais. `LegendDot` recebe `Color` já resolvida pelo chamador.
3. **Commit A8-c (DrawingCanvas):** aplicar §1.3 respeitando a exceção. Substitua `Color.White` do papel por `colors.card` e a grade/pauta por `colors.border.copy(alpha = 0.35f)`. Teste manual: desenhar em tema escuro (Midnight) — o traço precisa ser visível (`textPrimary` sobre `card`).
4. **Commit A8-d (lint):** em `scripts/check_design.sh` (e no espelho `D:\android-toolchain\check_design.ps1`, que está fora do repo — atualize o `.sh` e descreva no commit que o `.ps1` local precisa receber o mesmo regex), estenda `PATTERN` para:
   ```
   Color\(0x[0-9A-Fa-f]+\)|FontFamily\(|RoundedCornerShape\(\s*[0-9]+(\.[0-9]+)?\.dp\s*\)|Color\.(White|Black)\b
   ```
   Rode `scripts/check_design.sh --list` para ver o que o novo padrão pega; corrija ou adicione exceção por caminho em `ALLOWED` **somente** para `ui/theme/`, `model/ThemeConfig.kt`, `ui/components/LexiDesignComponents.kt` e `ui/screens/DrawingCanvas.kt` apenas nas linhas de exportação (prefira mover o export para um `object InkExport` em `core/ocr/` e colocar esse arquivo em `ALLOWED`). Atualize o baseline com `--update` **só quando o total for 0**.

### 1.5 Testes
- Novo `app/src/test/java/com/example/Fase6A8DesignSystemTest.kt` (Robolectric, `@Config(sdk = [34])`): renderiza `WritingLabScreen`, `VocabularyProgressDashboard` e `DrawingCanvas` em `ThemeConfig` claro e escuro dentro de `LexiCageTheme` e verifica, via `onNodeWithTag`, que todos os `testTag`s listados antes da migração continuam existindo (copie a lista para o teste como `val REQUIRED_TAGS = listOf(...)`).
- Suíte completa verde; check_design 0.

### 1.6 Aceite
- `grep -cE "RoundedCornerShape\([0-9]" <3 arquivos>` = 0; `grep -cE "Color\.(White|Black)"` = 0 fora de `InkExport`.
- Nenhum `testTag` removido (diff de `grep -o 'testTag("[^"]*")' | sort -u` igual).
- Lint estendido com baseline 0.

---

## 2. PL4b — Intenção no chat → abrir plugin com payload

### 2.1 Objetivo
Quando o aluno escreve no chat algo como "me faz flashcards disso", "quero um roleplay no restaurante", "cria uma história com essas palavras", o app reconhece a intenção **antes** de mandar ao LLM, pergunta/confirma em uma linha e abre o plugin certo já com contexto (conversa, documentos, palavras recentes, tema). Sem tool-calling de LLM nesta etapa: classificador por regras + lista de verbos, barato e offline.

### 2.2 Onde está o código hoje
- Envio: `BaseViewModel.sendMessage(text, ...)` (`ui/BaseViewModel.kt:2467`) → `sendMessageInternal` (:2483) → `ChatRepository.enviarMensagemEstudante` (`data/ChatRepository.kt:600`).
- `@nome` já abre plugin sem payload: `ui/ConversaComposer.kt:129-130` (regex), `:184-211` (sugestões), `:648-665` (lista) e `MainActivity.kt` (`onOpenPlugin` → `pluginManager.openPluginWorkspace(id, PluginLaunchContext(...))`, adicionado na Fase 3).
- Contexto de lançamento: `com.example.model.PluginLaunchContext(conversaId, documentIds, documentTitle)` em `model/PluginModels.kt`; `PluginRegistry.openPluginWorkspace(pluginId, launchContext)` e `PluginRegistry.launchContext: StateFlow<PluginLaunchContext?>`; `PluginStoreScreen.ActivePluginWorkspaceModal` lê `pluginRegistry.launchContext` e já passa para `FSRSFlashcardsWorkspace(launchContext = ...)`.
- IDs dos plugins: `PluginRegistry.PLUGIN_FLASHCARDS = "flashcards_3plus2"`, `PLUGIN_SOCRATIC_CAGE = "study_socratic_cage"`, `PLUGIN_GRADED_STORY = "study_graded_story_gen"`, `PLUGIN_DIALOGHI = "dialoghi"`, `PLUGIN_VOCABOLARIO = "vocabolario"`, `PLUGIN_IMITAZIONE = "imitazione"`, `PLUGIN_SHADOWING_LAB = "study_shadowing_lab"`, `PLUGIN_ITALIAN_READER = "reader_italian_news"`, `PLUGIN_LYRIC_SYNC = "study_lyric_sync"`, `PLUGIN_STORIE_STUDIO = "storie"`.
- Já existe um agrupador de intenções de estudo em `ui/screens/StudyIntentGrouping.kt` (`object StudyIntentGrouping`) — leia antes; se tiver enumeração de intenções reutilizável, estenda em vez de duplicar.

### 2.3 Modelo de dados (novo arquivo `app/src/main/java/com/example/data/intent/ChatIntentDetector.kt`)

```kotlin
package com.example.data.intent

@androidx.compose.runtime.Immutable
data class ChatPluginIntent(
    val pluginId: String,            // PluginRegistry.PLUGIN_*
    val labelPt: String,             // "Abrir Flashcards com as palavras desta conversa"
    val confidence: Float,           // 0..1
    val topic: String? = null,       // "restaurante" em "roleplay no restaurante"
    val words: List<String> = emptyList() // palavras citadas entre aspas ou após "com as palavras"
)

object ChatIntentDetector {
    const val MIN_CONFIDENCE = 0.6f
    /** Retorna null quando a frase é conversa normal. Puro, offline, < 1 ms. */
    fun detect(text: String, uiLanguage: String = "pt"): ChatPluginIntent?
}
```

Regras (pt-BR; adicione variantes em en/es/it/fr apenas para os verbos, pois a UI é pt-BR):
- Gatilho = (verbo de pedido) + (objeto). Verbos: `faz|faça|fazer|cria|crie|criar|gera|gere|gerar|monta|monte|quero|queria|pode|poderia|me dá|me mostra|abre|abra|vamos`. Objeto → plugin:
  - `flashcard|flash card|cartõe|cartoe|revis(ão|ao) espaçada|srs|anki` → `PLUGIN_FLASHCARDS`
  - `roleplay|role play|simula(ção|r)|conversa (no|na|em)|cenário` → `PLUGIN_SOCRATIC_CAGE`; `topic` = substantivo após `no|na|em|sobre`
  - `hist[óo]ria|conto|narrativa|storytelling` → `PLUGIN_GRADED_STORY`
  - `di[áa]logo` → `PLUGIN_DIALOGHI`
  - `vocabul[áa]rio|lista de palavras|explorar palavras` → `PLUGIN_VOCABOLARIO`
  - `shadowing|repetir (em voz|falando)|pron[úu]ncia` → `PLUGIN_SHADOWING_LAB`
  - `imita(r|ção)|copiar o estilo` → `PLUGIN_IMITAZIONE`
  - `artigo|not[íi]cia|ler (um|algum) texto` → `PLUGIN_ITALIAN_READER`
  - `m[úu]sica|letra|karaok[eê]` → `PLUGIN_LYRIC_SYNC`
- `confidence`: 0.9 se verbo+objeto na mesma frase (≤ 12 palavras entre eles); 0.7 se só o objeto em frase imperativa curta (≤ 6 palavras, ex.: "flashcards disso"); senão `null`.
- **Negativos obrigatórios** (retornar `null`): frase termina com `?` e contém `o que é|como se diz|significa` (pergunta ao tutor, não pedido de ferramenta); texto no idioma-alvo com > 15 palavras (é prática, não comando) — use `LanguageDetector.detect(text)` e compare com `pt`.
- `words`: tudo entre aspas simples/duplas ou após `com as palavras|usando` separado por vírgula/`e`.

### 2.4 Estender o payload (`model/PluginModels.kt`)

```kotlin
data class PluginLaunchContext(
    val conversaId: String? = null,
    val documentIds: Set<String> = emptySet(),
    val documentTitle: String? = null,
    val recentWords: List<String> = emptyList(),   // NOVO: lemas usados nos últimos 10 turnos + words da intenção
    val topicHint: String? = null,                  // NOVO: "restaurante"
    val sourceIntentText: String? = null            // NOVO: frase original do aluno (para o plugin exibir "a partir de: ...")
)
```
Campos novos têm default → nenhuma chamada existente quebra. **Não** renomeie os três campos atuais.

### 2.5 Fluxo na UI

1. `BaseViewModel`:
   - novo `private val _pendingPluginIntent = MutableStateFlow<ChatPluginIntent?>(null)` + `val pendingPluginIntent: StateFlow<ChatPluginIntent?>`.
   - em `sendMessage(text, ...)`, **antes** do CAS de geração: `ChatIntentDetector.detect(text)?.takeIf { it.confidence >= MIN_CONFIDENCE && pluginRegistry.plugins.value.any { p -> p.id == it.pluginId && p.isInstalled } }?.let { _pendingPluginIntent.value = it; return false }`. Se o plugin existe mas **não está instalado**, não intercepte (mande ao LLM normalmente) — evita frustrar.
   - `fun confirmPluginIntent()`: monta `PluginLaunchContext(conversaId = activeConversaId.value, documentIds = activeConversaDocumentos.map{it.id}.toSet(), documentTitle = ..., recentWords = (chatRepository.usedTargetLemmas.value.take(12) + intent.words).distinct(), topicHint = intent.topic, sourceIntentText = textoOriginal)` e chama `pluginRegistry.openPluginWorkspace(intent.pluginId, ctx)`; limpa `_pendingPluginIntent`; **não** envia a mensagem ao LLM.
   - `fun dismissPluginIntent(sendAnyway: Boolean)`: limpa; se `sendAnyway`, chama `sendMessageInternal(textoOriginal, ...)` (guarde o texto em `_pendingPluginIntent` ou campo ao lado).
   - Métrica: `AppMetricsTracker` evento `chat_intent_detected` com `pluginId` e `confirmed=true/false` (sem o texto do aluno).
2. `ConversaScreen`/`ConversaMessageList`: acima do composer, quando `pendingPluginIntent != null`, mostrar uma faixa `LexiSurfaceCard(translucent = true)` com: texto `intent.labelPt`, botão primário `LexiActionButton("Abrir ${plugin.namePt}")` (`testTag("chat_intent_open_plugin")`), botão secundário `"Perguntar ao tutor mesmo assim"` (`testTag("chat_intent_send_anyway")`), e `X` (`testTag("chat_intent_dismiss")`). Altura mínima 48 dp em cada ação. Animação `AnimatedVisibility` respeitando `LocalReducedMotion`.
3. Plugins consumidores (mínimo nesta etapa):
   - `FSRSFlashcardsWorkspace`: se `launchContext.recentWords` não vazio, novo deck `"✨ Pedidas no chat (N)"` filtrando `card.lemma in recentWords` (case-insensitive); selecionado por padrão quando `sourceIntentText != null`.
   - `SocraticCageRoleplayWorkspace`: se `topicHint != null`, pré-selecionar/criar cenário com título `topicHint.replaceFirstChar{uppercase}` e usar `recentWords` como palavras-alvo.
   - `GradedStorytellerWorkspace`: usar `recentWords` (até 5) como lemas obrigatórios no lugar do "5 de menor retenção".
   - Para isso, `ActivePluginWorkspaceModal` (`ui/screens/PluginStoreScreen.kt`, ~:800-830) precisa passar `launchContext` aos três workspaces; adicione parâmetro `launchContext: PluginLaunchContext? = null` em cada um (default null → comportamento atual).

### 2.6 Testes (`app/src/test/java/com/example/Fase6PL4bChatIntentTest.kt`)
- 12 frases positivas (uma por plugin + variações) → `pluginId` certo e `confidence >= 0.6`.
- 8 negativas: "o que significa 'cartello'?", frase longa em italiano, "ontem fiz flashcards e gostei" (passado narrativo → null ou < 0.6), "quero aprender mais" (sem objeto).
- `topic` extraído: "quero um roleplay no restaurante" → `"restaurante"`; `words`: `"faz flashcards com as palavras 'casa', 'pane' e 'vino'"` → `[casa, pane, vino]`.
- Robolectric: `BaseViewModel(app)` com flashcards instalado: `sendMessage("me faz flashcards disso")` retorna `false`, `pendingPluginIntent != null`, nenhuma mensagem no Room; `confirmPluginIntent()` → `pluginRegistry.activePluginWorkspaceId == PLUGIN_FLASHCARDS` e `launchContext.sourceIntentText == texto`. Limpar prefs/plugin no `finally`.

### 2.7 Aceite
- Frase de intenção não gera turno de LLM nem mensagem no Room até o aluno escolher "Perguntar ao tutor".
- Plugins abrem já filtrados/pré-configurados; fechar o workspace limpa `launchContext` (já implementado em `closePluginWorkspace`).
- Suíte verde; check_design 0.

---

## 3. C9 parte 2 — Regeneração automática on-device quando a resposta sai no idioma errado

### 3.1 Objetivo
Hoje `ChatRepository.detectReplyLanguageMismatch(replyText, expectedBcp47)` (companion de `data/ChatRepository.kt`) só emite um aviso ("O tutor respondeu em X em vez de Y…"). Para o provedor **NATIVE** (GGUF 0.5B–1.7B, onde o problema é frequente) o app deve tentar **uma** regeneração silenciosa com instrução de idioma reforçada antes de mostrar a resposta errada.

### 3.2 Onde mexer
- `ChatRepository.enviarMensagemEstudante` (`:600`), ramo streaming: a Fase 1 é `llmManager.generateConversationReplyPhase1(userMessage, contextPack, config, onStreamingChunk)` (`:797`), retorna `Pair<replyText, modelUsed>`; a mensagem é persistida logo depois (`:804-812`) e a verificação C9 roda após `onAiReplyReady` (adicionada na Fase 5).
- `LLMManager.generateConversationReplyPhase1` (`data/llm/LLMManager.kt:1076`).
- Prompt compacto on-device: `OllamaLlmBackend`/nativo usam `buildCompactNativeUserPrompt(turns)` (`LlmBackendArchitecture.kt:1688`); system prompt em `ContextPackBuilder.buildSystemPrompt` (`:619`).

### 3.3 Passos
1. `ContextPack` (em `ContextPackBuilder.kt`) ganha `val languageReinforcement: Boolean = false`. Em `buildSystemPrompt`, quando `true`, **prefixe** (primeira linha) uma diretiva curta no idioma da UI e no alvo, ex.: `"RESPONDA EXCLUSIVAMENTE EM ${nomeDoIdiomaAlvo}. Rispondi solo in italiano."` (use `LanguageCatalog.entryOrNull(iso)?.displayNamePt` e um mapa `iso -> frase nativa` para it/en/es/fr/de/ja/pt). Em `buildCompactNativeUserPrompt`, quando `languageReinforcement`, acrescente ao fim do bloco `user`: `"(${nativeOnlyPhrase})"` — máximo 8 palavras para não quebrar o invariante de prompt compacto.
2. `ChatRepository`: extraia a chamada da Fase 1 para `private suspend fun runPhase1(contextPack, texto, config, onStreamingChunk): Pair<String,String>`. Fluxo novo:
   ```
   var (reply, model) = runPhase1(pack, ...)
   val mismatch = if (!isEcho) detectReplyLanguageMismatch(reply, sessionTargetLanguage) else null
   if (mismatch != null && config.provider == LLMProvider.NATIVE && !regenerated) {
       onStreamingChunk?.let { _streamingResetSignal.tryEmit(Unit) }   // ver passo 3
       val (reply2, model2) = runPhase1(pack.copy(languageReinforcement = true), ..., onStreamingChunk)
       if (detectReplyLanguageMismatch(reply2, sessionTargetLanguage) == null) { reply = reply2; model = model2; regenerated = true }
       else { /* mantém reply original e emite o aviso atual */ }
   }
   ```
   Só **uma** tentativa extra (`regenerated` local). Para nuvem (GEMINI/CUSTOM_API) **não** regenere automaticamente (custo/latência) — mantenha o aviso.
3. Streaming: a UI já recebeu os chunks da tentativa errada. Adicione em `ChatRepository` um `val streamingResetSignal: SharedFlow<Unit>` (`MutableSharedFlow(extraBufferCapacity = 1)`); `BaseViewModel` coleta e faz `_streamingReplyText.value = ""` + `_lastFallbackNotice.value = "Ajustando o idioma da resposta…"`. `FirstChunkWatchdog`/inatividade continuam valendo na 2ª tentativa (nada a mudar em `FallbackChain`).
4. Métrica/diagnóstico: `AppErrorReporter.report(code = "INFO-REPLY-LANGUAGE-REGEN", severity = INFO, metadata = mapOf("success" to ..., "model" to model))`. Se o código `ErrorSeverity.INFO` não existir, use `WARN`.
5. Ajustes › IA › Nativo Offline: `Switch` "Corrigir idioma automaticamente (1 tentativa)" (`testTag("switch_native_language_regen")`), persistido em `LLMConfig.nativeLanguageRegenEnabled: Boolean = true` (+ chave em `LlmSettingsRepository.save/load`). Respeite o valor no passo 2.

### 3.4 Testes (`Fase6C9RegenIdiomaTest.kt`)
- Unitário puro: `ContextPackBuilder.build(..., languageReinforcement = true)` → system prompt começa com a diretiva; `buildCompactNativeUserPrompt` com reforço tem ≤ 8 palavras extras.
- Robolectric com backend fake (modelo: `Fase1ChatConfiavelTest` e `E63ChatExhaustiveCoverageTest`, que sobem `HttpServer` local em `127.0.0.1`): configure `LLMConfig(provider = OLLAMA, ollamaBaseUrl = "http://127.0.0.1:porta")` **se** o detector de regeneração for aplicado também a OLLAMA local (decida e documente; recomendado: aplicar a `NATIVE` e a `OLLAMA` quando a URL for loopback, pois ambos são "on-device"). 1ª resposta em pt-BR, 2ª em italiano → mensagem persistida é a italiana, `languageMismatchNotice == null`, 2 requisições recebidas. Caso 2: ambas em pt-BR → persiste a 1ª e `languageMismatchNotice != null`. Caso 3: provedor `CUSTOM_API` → 1 requisição apenas.
- Limpar prefs no `finally`.

### 3.5 Aceite
- Em NATIVE, resposta em idioma errado dispara exatamente uma regeneração; a UI zera o streaming e mostra "Ajustando o idioma…".
- Invariantes LLM preservados (`maxTokens`, `compactOnDevice`, isolamento de fallback, `primaryFailure`).

---

## 4. D4 — App Startup e Baseline Profile

### 4.1 Objetivo
Inicialização mensurável e mais rápida: inits em `LexiCageApplication.onCreate` migram para `androidx.startup` (ordem explícita, lazies), e um baseline profile gerado por Macrobenchmark acompanha o APK/AAB.

### 4.2 Estado atual
- `app/src/main/java/com/example/LexiCageApplication.kt` chama `I18n.init`, `AppErrorReporter.init(installUncaughtHandler = true)`, `AppMetricsTracker.init`, `ClarityAnalyticsManager.init` (Fase 2). `MainActivity.onCreate` faz `installSplashScreen(); applyPersistedThemePolarity(); super.onCreate(); enableEdgeToEdge()`.
- `BaseViewModel` constrói `LLMManager(application)` (:112) e `PluginRegistry.getInstance` (:119) no init; `NativeLlmManager.getInstance` é lazy (:1366).
- `gradle/libs.versions.toml` não tem `startup-runtime`, `profileinstaller` nem `macrobenchmark`. AGP 9.1.1, compileSdk 36, Kotlin 2.2.10.

### 4.3 Passos
1. **Dependências** (`gradle/libs.versions.toml`):
   ```toml
   [versions]
   androidx-startup = "1.2.0"
   androidx-profileinstaller = "1.4.1"
   androidx-benchmark = "1.3.4"
   [libraries]
   androidx-startup-runtime = { group = "androidx.startup", name = "startup-runtime", version.ref = "androidx-startup" }
   androidx-profileinstaller = { group = "androidx.profileinstaller", name = "profileinstaller", version.ref = "androidx-profileinstaller" }
   androidx-benchmark-macro-junit4 = { group = "androidx.benchmark", name = "benchmark-macro-junit4", version.ref = "androidx-benchmark" }
   [plugins]
   android-test = { id = "com.android.test", version.ref = "agp" }
   androidx-baselineprofile = { id = "androidx.baselineprofile", version.ref = "androidx-benchmark" }
   ```
   Verifique as versões mais recentes estáveis compatíveis com AGP 9.1.1 na documentação oficial antes de fixar; se uma não resolver no Gradle, use a última listada em `https://developer.android.com/jetpack/androidx/releases/<lib>`.
2. **App Startup** — crie `app/src/main/java/com/example/startup/`:
   - `DiagnosticsInitializer : Initializer<Unit>` → `AppErrorReporter.init(context, installUncaughtHandler = true)`; `AppMetricsTracker.init(context)`; `dependencies() = emptyList()`.
   - `I18nInitializer : Initializer<Unit>` → `I18n.init(context)`; depende de nada.
   - `ClarityInitializer : Initializer<Unit>` → `ClarityAnalyticsManager.init(context)`; `dependencies() = listOf(DiagnosticsInitializer::class.java)`.
   - Em `AndroidManifest.xml`, dentro de `<application>`:
     ```xml
     <provider android:name="androidx.startup.InitializationProvider"
         android:authorities="${applicationId}.androidx-startup" android:exported="false"
         tools:node="merge">
         <meta-data android:name="com.example.startup.DiagnosticsInitializer" android:value="androidx.startup" />
         <meta-data android:name="com.example.startup.I18nInitializer" android:value="androidx.startup" />
         <meta-data android:name="com.example.startup.ClarityInitializer" android:value="androidx.startup" />
     </provider>
     ```
   - `LexiCageApplication.onCreate` fica só com `super.onCreate()` e um comentário apontando para os initializers. **Robolectric:** `I18n.init` tem detecção de Robolectric (`I18n.kt:31-35`); os initializers rodam via `InitializationProvider` também em Robolectric — se algum teste falhar por init duplicado, torne os `init(...)` idempotentes (flag `@Volatile private var initialized`).
3. **Lazies no `BaseViewModel`:** `val llmManager by lazy { LLMManager(application) }` quebra quem acessa cedo? Verifique com grep `llmManager` no init/`combine`s. Se for usado em `init`, mantenha eager e torne lazy apenas `pluginRegistry` (`PluginRegistry.getInstance` lê prefs e decifra webhook/token — mover para `Dispatchers.IO` com `stateIn` é aceitável). Meça antes/depois com `adb shell am start -W -n com.aistudio.lexicage.cxhwfm/com.example.MainActivity` (campo `TotalTime`), 5 execuções frias cada, e registre no commit.
4. **Baseline profile** — módulo novo `baselineprofile/` (template oficial "Baseline Profile Generator" do Android Studio; `com.android.test` + `androidx.baselineprofile`, `targetProjectPath = ":app"`), classe `BaselineProfileGenerator` com `collect(packageName = "com.aistudio.lexicage.cxhwfm") { pressHome(); startActivityAndWait(); device.wait(Until.hasObject(By.res("chat_composer_input")), 10_000) ; /* rolar a lista de conversa e abrir Ajustes */ }`. Use os `testTag`s existentes convertidos em resource-id via `Modifier.semantics { testTagsAsResourceId = true }` na raiz (`MainActivity`, já existe? grep `testTagsAsResourceId`; se não, adicione no `Box` raiz de `LexiCageApp`).
   - No `app/build.gradle.kts`: `plugins { alias(libs.plugins.androidx.baselineprofile) }`, `dependencies { implementation(libs.androidx.profileinstaller); baselineProfile(project(":baselineprofile")) }`, e `baselineProfile { automaticGenerationDuringBuild = false; saveInSrc = true }`.
   - Gere com `.\gradlew.bat :app:generateBaselineProfile` (precisa de **emulador ou aparelho** — se não houver, commite a infraestrutura e registre no commit que o perfil `app/src/main/baseline-prof.txt` ainda não foi gerado).
5. **StrictMode em debug:** em `LexiCageApplication.onCreate`, `if (BuildConfig.DEBUG) StrictMode.setThreadPolicy(ThreadPolicy.Builder().detectDiskReads().detectDiskWrites().detectNetwork().penaltyLog().build())`. Rode o app e corrija violações **da main thread no startup** que apareçam no logcat (prefs lidas em `applyPersistedThemePolarity` são aceitáveis: são 2 leituras pequenas antes do primeiro frame; documente).

### 4.4 Testes
- `Fase6D4StartupTest.kt` (Robolectric): `AppInitializer.getInstance(context).isEagerlyInitialized(DiagnosticsInitializer::class.java)` é `true`; `AppErrorReporter` aceita `report(...)` sem NPE; `I18n.tOr("plugin_workspace_back", "x")` devolve string não vazia.
- Suíte completa verde (atenção especial a `LexiCageApplication`-dependentes: `Fase2*`, `ExampleRobolectricTest`).

### 4.5 Aceite
- `TotalTime` médio de start frio registrado antes/depois no commit (ou "não medido: sem aparelho").
- Build release com `profileinstaller` incluído; `baselineprofile/` compila (`.\gradlew.bat :baselineprofile:assembleBenchmark` ou equivalente).

---

## 5. Botão "Reportar resposta" na bolha do tutor (exigência Play Store para IA generativa)

### 5.1 Objetivo
Em cada resposta do tutor, uma ação "Reportar" que registra localmente (motivo + texto da resposta + id) e, opcionalmente, copia um relatório para a área de transferência. Sem backend próprio. Isso permite marcar "o app oferece mecanismo de denúncia de conteúdo gerado" na Play Console.

### 5.2 Onde mexer
- Ações da bolha AI: `ui/ConversaMessageList.kt` — botão Copiar em `TextButton` (`:1169-1191`, usa `Icons.Filled.ContentCopy`, `chatText("ai_copy_action", "Copiar")`), ações de regenerar/análise perto de `:892` e `:1084`.
- Entidade: `data/local/ChatEntities.kt:77-91` (`@Entity(tableName = "mensagens") data class MensagemEntity`), DAO `data/local/ChatDao.kt` (`MensagemDao`).
- Room v17 → **v18** (ver §0.2 item 8).
- Strings: `res/values/strings.xml` + fallback `I18n.tOr`.

### 5.3 Passos
1. **Room v18:** em `MensagemEntity` adicionar `val reportReason: String = ""` e `val reportedAt: Long = 0L` (ambos `NOT NULL DEFAULT`). `LexiCageDatabase`: `version = 18`, `MIGRATION_17_18` aditiva com checagem `PRAGMA table_info(mensagens)`; registrar em `addMigrations`. Exportar schema (`ksp { arg("room.schemaLocation", ...) }` já configurado — rodar build gera `app/schemas/com.example.data.local.LexiCageDatabase/18.json`; **commite o JSON**). Backup: incluir os dois campos em `LocalBackupManager.exportBackupJson` (bloco `mensagens`, `:231-249`) e no import (`optString("reportReason","")`, `optLong("reportedAt",0L)`) — merge-only como o resto.
2. **DAO:** `@Query("UPDATE mensagens SET reportReason = :reason, reportedAt = :at WHERE id = :id") suspend fun setReport(id: String, reason: String, at: Long)`; `@Query("SELECT * FROM mensagens WHERE reportedAt > 0 ORDER BY reportedAt DESC LIMIT 50") suspend fun getReported(): List<MensagemEntity>`.
3. **Repositório/VM:** `ChatRepository.reportAiMessage(aiMsgId, reason)` → `setReport` + `AppErrorReporter.report(domain = LLM_CLOUD, code = "USER-REPORTED-REPLY", severity = WARN, userMessage = reason, metadata = mapOf("messageId" to aiMsgId, "model" to <modelUsed se disponível>))` (o `SensitiveDataRedactor` já redige). `BaseViewModel.reportAiMessage(id, reason)` + `_lastFallbackNotice.value = "Obrigado. A resposta foi marcada para revisão."`.
4. **UI:** ao lado de "Copiar", `TextButton` com `Icons.Outlined.Flag` e texto `chatText("ai_report_action", "Reportar")`, `testTag("ai_report_button_<msgId>")`. Toque abre `LexiGlassModalContainer` em `Dialog(usePlatformDefaultWidth=false)` (modelo: `ui/components/BackupPasswordDialog.kt`) com motivos em `LexiSegmentedControl`/lista: "Idioma errado", "Informação incorreta", "Conteúdo inadequado", "Fora do assunto", "Outro" (+ campo livre ≤ 200 chars quando "Outro"), checkbox "Copiar relatório para a área de transferência" (texto = `AppErrorReporter.buildDiagnosticReport(mapOf("reportedMessage" to texto, "reason" to motivo))`), botões Cancelar/Enviar (`testTag("ai_report_confirm")`). Mensagem já reportada mostra o ícone preenchido e `contentDescription = "Resposta reportada"`.
5. **Ajustes › Dados › Registro de problemas:** linha "Respostas reportadas (N)" expandindo a lista `getReported()` (data, motivo, 80 chars da resposta) e botão "Copiar tudo".
6. **Play Console / docs:** em `docs/release-checklist.md` §2b marque o item "Declaração de IA generativa + mecanismo reportar" como coberto e descreva onde está o botão; em `docs/privacy-policy.md` acrescente um parágrafo "Reportar respostas: o motivo e o texto da resposta ficam apenas no aparelho".

### 5.4 Testes (`Fase6ReportarRespostaTest.kt`)
- `MigrationTestHelper` 17→18 (há `app/schemas/.../17.json`): após migrar, `PRAGMA table_info(mensagens)` contém `reportReason` e `reportedAt`; dados pré-existentes preservados.
- Repositório: `reportAiMessage` grava e `getReported()` devolve; evento `USER-REPORTED-REPLY` em `AppErrorReporter.events`.
- Backup: export → import em DB limpo preserva `reportReason`.
- Compose: `onNodeWithTag("ai_report_button_<id>")` existe para mensagem AI e não para USER; clicar → diálogo → confirmar → `reportedAt > 0`.

### 5.5 Aceite
- Room v18 com schema exportado e migration testada; suíte verde; `testTag`s antigos intactos.

---

## 6. Especificações (ADR + RF) para os 7 plugins sem documentação

### 6.1 Objetivo
Cada plugin passa a ter um contrato escrito antes de evoluir: o que faz **hoje** (CONFIRMADO no código), o que o catálogo promete, o que falta, critérios de aceite e payload de `PluginLaunchContext` que aceita (insumo direto para §2).

### 6.2 Formato (um arquivo por plugin em `docs/adr/`, numeração a partir de **0059** — a última é `0058-latencia-llm-...`)

```
# ADR-00NN: <Nome do plugin> — contrato funcional e integração com o chat

## Contexto
- id: `PluginRegistry.PLUGIN_X` ("<string>"), workspace: `ui/screens/plugins/<Arquivo>.kt`, permissões declaradas: ...
- O que o catálogo (`PluginRegistry.kt` descriptionPt) promete hoje.
- O que o código faz hoje (CONFIRMADO, com arquivo:linha), incluindo o que é template local vs LLM.
## Decisão
- Objetivo pedagógico em 1 frase (ligar ao ciclo ler → conversar → revisar).
- Entradas: lemas (filtro), documento, `PluginLaunchContext` (campos usados), LLM (sim/não; Fase 1/2; on-device ok?).
- Saídas: eventos `LexiCoreBridge` (quais), gravações no Room (quais tabelas), SRS (sempre via FSRS GOOD/AGAIN — PL1).
- Estados: vazio (sem idioma / sem lemas), carregando, erro (offline, LLM falhou), sucesso.
- Acessibilidade: contentDescription de todos os ícones clicáveis; live region para resultado.
- Fora de escopo (explícito).
## Requisitos (RF-231..)
| RF | Descrição | Teste de aceite (testTag / asserção) |
## Consequências
- Riscos, custo LLM, o que muda em `descriptionPt` (texto final a usar no catálogo).
```

### 6.3 Lista e pontos obrigatórios a cobrir

| ADR | Plugin (id) | Workspace | Deve registrar |
|---|---|---|---|
| 0059 | Vocabolario (`vocabolario`) | `VocabolarioExplorerWorkspace.kt` | filtros/ordenação reais; integração com `WordCardCache`; o que "explorar" significa; `recentWords` do contexto |
| 0060 | Imitazione (`imitazione`) | `ImitazioneShadowingWorkspace.kt` | XP hoje só em `remember` (não persiste) → decidir persistir em `DailyProgress` ou declarar efêmero; critério de "imitação correta" |
| 0061 | Dialoghi (`dialoghi`) | `DialoghiContextualWorkspace.kt` | 100% template (`buildScenariosFromLemmas`, `LanguageCatalog.dialogueLinesFor`); opções embaralhadas (PL6); roadmap para gerar diálogos via LLM com cache |
| 0062 | Leitor de Artigos (`reader_italian_news`) | `ItalianArticleReaderWorkspace.kt` | fonte dos artigos (curado/local), extração = N palavras mais frequentes > 3 letras (não é Pareto real), `onExtractLemmas` + enriquecimento PL2; multi-idioma? |
| 0063 | Roleplay Socrático (`study_socratic_cage`) | `SocraticCageRoleplayWorkspace.kt` | cobertura "85%+" **não medida** → definir métrica (`usedTargetLemmas ∩ alvo / alvo`) e exibir; SRS via FSRS no uso real da palavra; remover `AUDIO_MIC` se não usa microfone; `topicHint` |
| 0064 | Contos Graduados (`study_graded_story_gen`) | `GradedStorytellerWorkspace.kt` | seleção = 5 de menor `retentionState` (não "mais difíceis da semana") → ordenar por `lapses` desc + `dueAt`; `recentWords` do contexto; leitura bilíngue; custo LLM e fallback offline |
| 0065 | Shadowing Lab (`study_shadowing_lab`) | `ShadowingLabWorkspace.kt` (confirmar nome via `Glob ui/screens/plugins/*Shadow*`) | dependência de TTS (online/Piper/sistema) e do `SpeechRecognizer`; critério de acerto; XP persistido ou não |

Também: atualizar `docs/handoff/05-plugins.md` (inventário desatualizado: fallback e contagem) para listar os 13 plugins com link para o ADR/RF de cada um; adicionar RF-231.. em `docs/01-requisitos.md` (última RF hoje: **RF-230**) e linhas na matriz de rastreabilidade; `docs/MAPA.md`/`docs/mapa.json` se o script `scripts/verificar-mapa.js` exigir nós novos (rode `node scripts/verificar-mapa.js` se o Node existir; senão registre).

### 6.4 Aceite
- 7 ADRs + RFs commitados; cada ADR cita arquivo:linha do comportamento atual (verificado por quem escreve, não copiado deste plano).
- `descriptionPt` do catálogo igual ao texto "Consequências" de cada ADR (um commit `docs+feat(plugins): alinhar catálogo aos ADRs 0059-0065`).

---

## 7. Encerramento da Fase 6

1. Suíte completa, check_design, `assembleDebug` (e `bundleRelease` se o keystore já existir).
2. Atualizar `docs/RELATORIO_ANALISE_COMPLETA_2026-12-12.md` com uma seção **§13 Fase 6** no mesmo formato de §12 (o que foi feito, o que não foi e por quê, números da verificação).
3. Atualizar `docs/release-checklist.md` (itens "IA generativa/reportar", "baseline profile").
4. Push: `& "C:\Program Files\Git\cmd\git.exe" push origin main`. Conferir a aba Actions (workflow `Android CI`).

### Pendências que continuam sendo do usuário (não entram na Fase 6)
Hospedar a política e trocar `PrivacyNotice.PRIVACY_POLICY_URL`; keystore de upload + `bundleRelease`; Play Console (Data Safety, IARC, assets); logo oficial da splash; decisão `litertlm`/Sherpa-ONNX; teste em 2 aparelhos reais.
