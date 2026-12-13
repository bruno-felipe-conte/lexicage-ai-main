# LexiCage AI — Análise completa e plano de melhorias (2026-12-12)

## Context
O usuário pediu uma análise completa do app (navegação, chat, plugins, aparência, splash, segurança/LGPD/MASVS, desempenho, publicação) com um relatório em ordem de prioridade e aprovação antes de qualquer mudança de código. Este arquivo É o relatório. Nenhum arquivo do app foi alterado. Após aprovação, o relatório será gravado também em `RELATORIO_ANALISE_COMPLETA_2026-12-12.md` na pasta de trabalho, e a implementação seguirá a ordem aprovada.

Raiz do projeto: `lexicage-ai-main-master/lexicage-ai-main/`. Caminhos abaixo são relativos a `app/src/main/java/com/example/` salvo indicação. Método: leitura do código e dos documentos (`AGENTS.md`, `docs/`, ADRs, `IMPLEMENTACAO_RESUMO.md`), inspeção do APK debug já compilado e dos resultados de teste em `app/build`. **Nada foi executado em aparelho ou emulador**; onde o efeito em tempo de execução é inferido, está marcado SUPOSIÇÃO.

Legenda: **CONFIRMADO** = visto no código, binário ou relatório de teste; **SUPOSIÇÃO** = inferência lógica não executada. Esforço: P (horas), M (1–3 dias), G (semana+).

---

## 1. Qual é o intuito do app e para quem ele serve

Pelo código, o LexiCage AI é um **tutor pessoal de idiomas, local-first, baseado em leitura**: o aluno importa textos que quer ler (PDF, colagem, artigos), o app extrai os lemas mais frequentes (Pareto 80/20), agenda revisões com FSRS-4.5 e, sobretudo, oferece um **chat com tutor de IA que conhece o texto e o vocabulário do aluno**, responde no idioma-alvo com espelho bilíngue em pt-BR, corrige a escrita do aluno e alimenta o SRS com o uso real das palavras ("regra 3+2"). Complementam o núcleo a escrita à mão com OCR offline, voz (TTS híbrido, ditado) e 13 plugins (flashcards, histórias, karaokê, conectores Anki/Notion/Obsidian/Google Docs).

Público: **adulto brasileiro autodidata** (interface fixa em pt-BR), com interesse em ler conteúdo real em italiano (acervo curado), inglês, espanhol, francês, alemão, japonês etc., que quer controle sobre privacidade e custo (BYOK: traz sua própria chave de Gemini/OpenRouter/Groq, ou roda um modelo GGUF no celular, 100% offline).

**Critério de avaliação usado**: tudo abaixo foi priorizado por quanto aproxima ou afasta o aluno de "ler o que quer, conversar sobre isso sem travar e reter o vocabulário", com segurança e sem fricção no primeiro minuto.

Estado geral: arquitetura madura, 589 testes unitários verdes, invariantes de LLM documentadas e respeitadas, segurança acima da média para um app BYOK. Os maiores problemas são de **integração entre as partes** (chat ↔ plugins ↔ SRS), **confiabilidade do turno de chat em casos de borda**, **primeira impressão** (splash, fontes, onboarding) e **pendências de publicação** (keystore, AAB, política de privacidade).

---

## 2. Top 20 — ordem de prioridade recomendada

| # | Item | Área | Impacto | Esforço | Status |
|---|---|---|---|---|---|
| 1 | Timeout global de 45 s corta streaming em andamento e descarta o texto já recebido (C1) | Chat | Alto | M | CONFIRMADO |
| 2 | Duas máquinas de SRS ("3+2" legada e FSRS) se sobrescrevem (PL1) | Plugins/SRS | Alto | M | CONFIRMADO |
| 3 | Cards extraídos nascem com tradução = a própria palavra; 3 dos 6 modos de flashcard ficam inúteis (PL2) | Plugins | Alto | M | CONFIRMADO |
| 4 | Chat não passa contexto para plugins; `@plugin` e "+" são só atalhos de navegação (PL4) | Chat↔Plugins | Alto | P→G | CONFIRMADO |
| 5 | Primeiro uso: "Continuar" redundante e falta de chave só aparece após o erro (N1) | Navegação | Alto | P/M | CONFIRMADO |
| 6 | Publicação: sem keystore de upload, sem AAB, sem política de privacidade, sem Data Safety, sem assets de loja (PUB1–5) | Publicação | Bloqueante | P/M | CONFIRMADO |
| 7 | Fontes variáveis estão no APK mas não são usadas; todo negrito é sintético (A1) | Aparência | Alto | M | CONFIRMADO |
| 8 | Splash: sem `core-splashscreen`, sem logo animada, trabalho pesado antes do 1º frame; flash de polaridade quando tema fixo ≠ sistema (A2, A3) | Abertura | Alto | M | CONFIRMADO |
| 9 | `-keep class com.example.** { *; }` anula o R8; logs não removidos em release (S1) | Segurança/Tamanho | Alto | M | CONFIRMADO |
| 10 | Markdown nunca é renderizado nem removido nas bolhas (C2) | Chat | Médio | P/M | CONFIRMADO |
| 11 | Regenerar/editar apagam a resposta antes de garantir o novo turno; Fase 2 em voo grava efeitos de turno apagado (C3, C4) | Chat | Médio | P | CONFIRMADO |
| 12 | Lyrics: "salvar palavra no SRS" não grava nada (PL3) | Plugins | Alto | P | CONFIRMADO |
| 13 | Nenhuma política de privacidade/aviso de envio a terceiros; backup exportado em claro com conversas (S2, S3) | LGPD | Alto | M | CONFIRMADO |
| 14 | Ollama: default `http://10.0.2.2` e sem validação de host (S4) | Segurança | Médio | P | CONFIRMADO |
| 15 | `analysisStatus = PENDING` órfão após morte do processo; sem "tentar análise" (C5) | Chat | Médio | P | CONFIRMADO |
| 16 | Trocar de conversa durante geração mostra streaming no chat errado (C6) | Chat | Médio | M | CONFIRMADO (lógica) |
| 17 | Streaming sem live region; 45% dos ícones sem descrição (A4, A5) | Acessibilidade | Alto p/ TalkBack | P/M | CONFIRMADO |
| 18 | Duas fontes de verdade para a rota de Ajustes; Back inconsistente em workspace de plugin e com drawer aberto (N2–N4) | Navegação | Médio | M | CONFIRMADO |
| 19 | Downloads de 1,5 GB em dados móveis sem aviso; sem backoff explícito (D3) | Desempenho | Médio | P | CONFIRMADO |
| 20 | Nunca testado em aparelho real; 1 teste instrumentado; sem CI (D6, PUB15) | Qualidade | Alto | M | CONFIRMADO |

Itens 1, 3, 10, 11, 15 e 16 são o bloco "chat confiável"; 2, 3, 4 e 12 o bloco "plugins realmente integrados"; 5, 7, 8 e 17 a "primeira impressão"; 6, 9, 13, 14, 19 e 20 "publicar com segurança".

---

## 3. Navegação (N)

Como está hoje (CONFIRMADO): shell único em `MainActivity.LexiCageApp` sem Navigation Compose; estado é um `Int` legado `activeTab` (0..4) em `BaseViewModel.kt:227` traduzido para `AppDestination {CONVERSA, BIBLIOTECA, VOCE}`; dock de 3 itens ou drawer como navegação principal (`NavStyle`); overlays em tela cheia por flag (`activePluginWorkspaceId`, `SettingsRoute.Advanced`); `BackHandler` raiz + handlers locais; única entrada externa é o widget.

**N1. Primeiro uso: toques demais e chave de API tratada tarde**
- Problema: ~5 toques até a 1ª mensagem (idioma → nível → motor → "Continuar" → "Enviar"). Com Nuvem sem chave, o passo só avisa em texto e deixa enviar; o erro aparece depois da falha. `isCloudConfigured` considera configurado qualquer provedor ≠ GEMINI mesmo sem chave (`ui/ConversaScreen.kt:778-780`). `applyChatOnboardingResult` envia mesmo após timeout de 5 s sem idioma gravado (`ui/conversa/ChatOnboarding.kt:759-762`).
- Onde: `ChatOnboarding.kt:203-366, 448`; `BaseViewModel.kt:2569-2587`.
- Melhoria: auto-avançar ao escolher Nuvem; se sem chave, oferecer ali o campo de chave com `ApiKeyAutoDetector` ou CTA direto para `SettingsCategory.AI_TUTOR`; usar `isAiProviderConfigured(llmConfig)` (já existe em `MainActivity.kt:604`).
- Verificar: instalação limpa → idioma, nível, Nuvem → 1ª mensagem enviada em < 60 s sem erro pós-envio.

**N2. Duas fontes de verdade para a categoria de Ajustes** — `SettingsRoute` (MainActivity) vs `activeCategoryName` local (`ui/AjustesScreen.kt:281, 383`); ao fechar categoria com Back, `settingsRoute` fica preso em `Category(...)` até trocar de aba (`MainActivity.kt:548-550`); `returnTo` de Avançado é inferido, não real (`:585`). Impacto médio, esforço M. Melhoria: `AjustesScreen` recebe `route`/`onRouteChange`; remover estado local. Verificar: Ajustes → Voz → Voz avançada → Back → Back → trocar sub-aba e voltar: a categoria Voz reabre sozinha.

**N3. Saídas do workspace de plugin levam a lugares diferentes** — Back/X voltam à aba anterior (`ui/screens/PluginStoreScreen.kt:636, 722`), barra "← Voltar ao chat" força CONVERSA mesmo se aberto de Você › Ferramentas (`MainActivity.kt:1180-1183`); três controles de saída empilhados. Esforço P. Melhoria: um "Voltar" que retorna à origem (guardar `returnTab`).

**N4. Back com drawer aberto dentro de categoria fecha a categoria, não o drawer** — handlers filhos têm prioridade sobre o raiz (`AjustesScreen.kt:316-324` admite). Esforço P: `enabled = … && !drawerOpen`. Status: lógica CONFIRMADA, efeito SUPOSIÇÃO.

**N5. Entradas duplicadas** — no modo DOCK o drawer repete Biblioteca/Escrita/Você; Loja alcançável por 4 caminhos. Nomenclatura "Plugins/Ferramentas/Loja/Módulo/IA e Modelos" inconsistente (`ChatOnboarding.kt:448` cita categoria que se chama `AI_TUTOR`). Top bar mostra "Biblioteca" na aba Escrita (`MainActivity.kt:978`). Esforço P.

**N6. "Adicionar conteúdo" do Léxico teletransporta para o chat** antes de abrir o sheet (`MainActivity.kt:1359-1363`); cancelar deixa o usuário na Conversa. Esforço P.

**N7. Estados vazios de Léxico e Escrita mandam para Ajustes sem retorno** (`ui/LexicoScreen.kt:332-339`, `ui/screens/WritingLabScreen.kt:279-282`), enquanto o chat tem onboarding inline. Melhoria: reutilizar o passo de idioma do `ChatOnboarding` ou `returnTo`. Esforço M.

**N8. Estado perdido em rotação/morte de processo** — `selectedFilter`/`searchQuery` da loja em `remember` (`PluginStoreScreen.kt:199-200`); `activeTab` sem `SavedStateHandle`; `settingsRoute` (saveable) pode restaurar `Advanced` sobre a Conversa (`MainActivity.kt:537-551`). Esforço P. Status: SUPOSIÇÃO (cenário não executado).

**N9. Sem deep links/shortcuts; widget falha em silêncio** se o plugin flashcards estiver desinstalado (`data/PluginRegistry.kt:348-362`). Esforço P.

**N10. Documentação de navegação desatualizada** — `docs/handoff/00-…md` descreve 5 abas e `import_doc_button` que não existe. Esforço P.

---

## 4. Chat (C)

Como funciona hoje (CONFIRMADO): `BaseViewModel.sendMessage` (:2403) com CAS anti-duplo-envio → `ChatRepository.enviarMensagemEstudante` (:583) monta `ContextPack` (10 msgs nuvem / 4 on-device + resumo rolante 600/200 chars + documento 5.500/1.100 chars + até 35/18 palavras) → Fase 1 texto streaming via `FallbackChain.runStream` com circuit breaker → persistida com `analysisStatus=PENDING` → Fase 2 JSON pedagógico em escopo próprio, parser tolerante (`TutorTurnParser.repairJsonObject` O(n)). Parar: flag JNI atômica + cancel do Job + reset da UI em 300 ms, parcial salvo como `PARTIAL_INTERRUPTED`. Renderização: texto puro em `AnnotatedString` com links por palavra; **sem Markdown**.

**C1. Timeout global de 45 s mata streaming saudável e perde o texto** — `withTimeoutOrNull(45_000)` envolve toda a leitura SSE (`data/llm/LlmBackendArchitecture.kt:1892-2039`; `LLMManager.kt:1113-1130, 2050`). Resposta longa em modelo lento vira `Fail(Timeout)`, `_streamingReplyText = null` (`BaseViewModel.kt:2597`); o parcial só é salvo no ramo de cancelamento. Melhoria: timeout até 1º chunk (já existe `FirstChunkWatchdog`) + timeout de inatividade (~20 s sem delta); ao estourar com texto, devolver `Ok(accumulated)` ou salvar parcial. Verificar: teste em `FallbackChainTest` com backend fake emitindo deltas a cada 500 ms por 60 s.

**C2. Markdown cru nas bolhas** — modelos pequenos emitem `**`, listas, cercas; `AiMessageTextContent` só faz `append` (`ui/ConversaMessageList.kt:1746`); contador de palavras conta `**`. Melhoria mínima: strip de `**`, `__`, cercas e `#` no `ThinkTagStreamFilter`; ideal: parser leve Markdown→`AnnotatedString` compartilhado com `LexiStreamingText`. Esforço P/M.

**C3. Regenerar/editar-e-reenviar com race** — deletam a última AI no Room (`ChatRepository.kt:324-325, 347-348`) antes do CAS de `sendMessage`, que pode falhar em silêncio (`BaseViewModel.kt:2409`): resposta apagada, nenhum turno novo, sem erro. Melhoria: reservar `_isGenerating` antes de tocar o Room; `sendMessage` retorna `Boolean`. Esforço P.

**C4. Fase 2 em voo grava efeitos de turno apagado** — não é cancelada por Parar/Regenerar; `persistSideEffects` insere `usos_palavra`/`erros_gramatica` e sobrescreve `conversas.resumo` do turno descartado (`ChatRepository.kt:1106, 1129-1178`). Melhoria: `Job` por `aiMsgId` cancelado em `prepareRegenerate*`/`deleteMensagem`, ou checar existência da mensagem antes. Esforço P.

**C5. `PENDING` órfão para sempre** — sem reconciliação no boot; botão "Tentar análise" só para `SKIPPED/FAILED` (`ConversaMessageList.kt:858`). Melhoria: no `init` do repositório, `UPDATE mensagens SET analysisStatus='FAILED' WHERE analysisStatus='PENDING'`. Esforço P.

**C6. Streaming aparece na conversa errada** — `isGenerating/streamingReplyText/generationPhase/chatTurnError` são globais sem `conversaId`; `selectConversa` não para a geração (`BaseViewModel.kt:1269-1277, 2237`). Melhoria: `GenerationUiState(conversaId)` filtrado na tela. Esforço M. Efeito visual: SUPOSIÇÃO.

**C7. Cancelamento em nuvem depende de leitura bloqueante** — `readUtf8Line()` com `ensureActive()` só entre linhas (`LlmBackendArchitecture.kt:744-746, 1203`); `Job.cancel()` não fecha a `Call` nesta fase; UI reseta em 300 ms mas o thread IO pode viver até o `readTimeout` (25 s) e gravar `PARTIAL_INTERRUPTED` depois da próxima mensagem. Melhoria: `call.cancel()` via `invokeOnCancellation` do stream; fixar `criadaEm` do parcial no Parar. Esforço M. Ordenação invertida: SUPOSIÇÃO.

**C8. Delimitadores de prompt sem escape** — `</messaggio_allievo>` na mensagem do aluno ou variantes de `<documento_contexto>` no PDF passam (`data/llm/ContextPackBuilder.kt:238-266, 600-608`; `stripDocTags` só remove 8 tags literais, case-sensitive). Risco limitado (saída do LLM não dispara ações, ver S-OK), mas um PDF malicioso pode orientar o tutor. Melhoria: regex case-insensitive para todas as tags + frase anti-injeção no system prompt. Esforço P.

**C9. Idioma da resposta não é verificado** — `LanguageDetector` existe mas não é usado na Fase 1 (grep 0); GGUF 1B responde em pt/en e o SRS conta palavras do idioma errado. Melhoria: detectar após Fase 1; se ≠ alvo, badge "fora do idioma" + 1 regeneração reforçada on-device. Esforço M.

**C10. Mensagens de erro hardcoded em pt-BR fora do I18n** (`LLMManager.kt:1509-1540`, `ConversaMessageList.kt:873`); `I18n.t` descarta `lang` (`data/I18n.kt:42`) e só existe `values/strings.xml`. Esforço P/M.

**C11. `ApiHealthDiagnostic` rotula todo 429 como "SEM CRÉDITO"** (`data/diagnostics/ApiHealthDiagnostic.kt:93-101`) — no free tier é limite de RPM transitório. Melhoria: quota só se corpo contiver `quota|billing`; senão `API_RATE_LIMITED`. Esforço P.

**C12. Caminho morto `runTwoPhaseTutorTurn`** (`LLMManager.kt:1376-1464`) com timeouts divergentes do caminho real. Remover. Esforço P.

**C13. Sem reenvio automático ao voltar online** — `retryLastTurn` exige toque; `ConnectivityStatusObserver` só alimenta banner. Melhoria barata: auto-retry único quando `llmError is Offline` e a rede volta. Esforço P.

Correto hoje (não refazer): CAS anti-duplo-envio; cancelamento on-device real e thread-safe (`std::atomic cancel_requested`); `TutorTurnParser` nunca expõe JSON cru; invariantes do AGENTS.md respeitadas (`maxTokens ≥ 2048`, `thinkingBudget` só na allowlist, `primaryFailure` preservado, `LlmError` como `data object`, `compactOnDevice`); histórico com FTS sanitizado, pin/rename/delete com confirmação, rascunho por conversa.

---

## 5. Plugins (PL)

Specs: **existem** para Flashcards (ADRs 0008/0043/0045/0046/0047, RFs 128–182), Anki/Notion (ADR 0025), Obsidian (0024), Lyrics (0026), Google Docs (0021), Tetris (0041/0054/0056), Ponte LLM externa (0042 + contrato). **SEM ESPECIFICAÇÃO** (aviso pedido pelo usuário): Vocabolario, Imitazione, Dialoghi, Leitor de Artigos, Roleplay Socrático, Contos Graduados, Shadowing Lab; Storie tem só spec visual (RF-04). `docs/handoff/05-plugins.md` é inventário desatualizado (fallback e contagem errados). Recomendo escrever ADR/RF curto para cada um antes de evoluí-los.

**PL1. Duas máquinas de SRS se sobrescrevem** — `SpacedRepetitionEngine` legado ("3+2": `advanceRetention` só incrementa `retentionState`, `failRetention` zera `dueAt` sem tocar `stability/difficulty`, `data/SpacedRepetitionEngine.kt:54-71`) coexiste com FSRS, que deriva `retentionState` de `reps/stability` (`data/VocabularyRepository.kt:385-390`). Socratic, Storie e Reader usam o legado via `LexiCoreBridge.onAdvanceRetention`; Flashcards usa FSRS. A próxima revisão FSRS descarta o avanço; o inverso corrompe `dueAt`. Melhoria: `onAdvanceRetention/onFailRetention` delegam a `reviewLemmaWithFsrsReceipt(GOOD/AGAIN)`; "3+2" vira só seletor de slots diários. Esforço M. Verificar: usar um lema no Socratic → `stability/dueAt` não mudam; avaliar o card no Flashcards → estado volta.

**PL2. Cards extraídos com tradução = palavra e frase placeholder** — `registerExtractedLemmas` grava `traducao = word`, `fraseExemplo = "Praticar o termo '$word'."` (`SpacedRepetitionEngine.kt:236, 242`); nos modos Reverso/Contexto/Escrita a resposta está na pergunta (`FSRSFlashcardsWorkspace.kt:1049-1088, 1145-1154`). Melhoria: enfileirar enriquecimento LLM (já existe `LemmaTranslationEnricher`) e ocultar cards "incompletos" desses modos. Esforço M.

**PL3. Lyrics: "salvar no SRS" não persiste** — só emite evento (`LyricWordSyncWorkspace.kt:326`); nenhum `onExtractLemmas`. Melhoria: `bridge.onExtractLemmas(track.title, listOf(word))`. Esforço P. Também: `.lrc` sem tempos por palavra usa passos inventados de 0,45 s (`LyricSyncManager.kt:58-61`).

**PL4. Chat ↔ plugin: só navegação manual, payload vazio** — não há tool-calling nem detecção de intenção (grep 0); `@nome` (`ui/ConversaComposer.kt:129-130, 648-665`) e sheet "+" chamam `openPluginWorkspace(id)` sem argumentos (`PluginRegistry.kt:348-362`); só Flashcards recebe filtro, e só vindo do widget/"Sessão do dia". Flashcards opera no léxico global, sem deck "desta conversa/documento" (os lemas já têm `documentoId`). Plugin→chat só manda a palavra fixada, sem tradução/frase/lapses. Melhoria em etapas: (a) `PluginLaunchContext(conversaId, documentoId, palavras recentes)` genérico no registry e deck "Desta conversa" (P/M); (b) classificador de intenção ("me faz flashcards disso") com LLM/regra (G). Sem testes do caminho `@mention` (grep 0).

**PL5. Flashcards — defeitos menores**: `studyMode` nunca persistido no log (sempre "NORMAL", `BaseViewModel.kt:2907-2919`, `VocabularyRepository.kt:355`) — inviabiliza estatística por modo; "Bom" desmarca `isDifficult` automaticamente (`FSRSFlashcardsWorkspace.kt:1347-1352`); limite diário conta novas como revisões (`:252-253`); preview otimista arredonda `stability` (`:1900-1948`) contra o ADR 0008; bury siblings só em Misto; falha de mnemônico IA sem causa (`.getOrNull()`); streak de Sobrevivência não exibido (SUPOSIÇÃO); strings hardcoded. Sem testes de timer Sobrevivência, modo Escuta, PL1, studyMode. Motor FSRS-4.5 em si: **correto** (pesos oficiais, `nextForgetStability`, `dueAt` 04:00 local, testes verdes).

**PL6. Catálogo promete o que o código não faz** — Dialoghi: 100% template local, resposta correta sempre opção 0 (`DialoghiContextualWorkspace.kt:578`); Socratic: "85%+ das frases com as 5 palavras-alvo" não é medido, avança SRS no primeiro lema de qualquer mensagem (`:305-306`), declara `AUDIO_MIC` sem microfone; Contos: "mais difíceis da semana" = 5 de menor `retentionState` (`GradedStorytellerWorkspace.kt:70-72`); Leitor: "Pareto 80/20" = 10 primeiras palavras > 3 letras (`ItalianArticleReaderWorkspace.kt:192-199`); Imitazione/Shadowing: XP só em `remember`. Melhoria: alinhar descrições ou implementar (embaralhar opções, medir cobertura, ordenar por `lapses`). Esforço P/M cada.

**PL7. Conectores**: Google Docs sem refresh de token e persistindo cifrado a cada tecla (`GoogleDocsConnectorWorkspace.kt:262-267`), 401 vira "gere novo token" em vez de `requestAuthorization()`; Notion retry engole `CancellationException` (`AnkiNotionSyncManager.kt:152`); Obsidian "incremental" reescreve todas as notas gerenciadas sem comparar conteúdo, "Conexões" = 3 primeiros lemas (`ObsidianVaultExporter.kt:31-33, 110-114`); Anki filtro `DUE_REVIEW` ignora `dueAt`. Positivos: https forçado em 2 pontos, segredos via `SecretCipher`, anti-SSRF no `documentId`, backoff 429. Esforço P cada.

**PL8. Registry**: "download" de plugin é teatro com 3 `delay()` (`PluginRegistry.kt:263-302`); permissões declaradas não são aplicadas (`:215-223`); `Flashcards3Plus2Workspace` morto; `scope = CoroutineScope(Dispatchers.Main)` sem SupervisorJob (`:25`); PLG-03 (ocultar experimentais) não feito. Esforço P.

---

## 6. Aparência, splash e acessibilidade (A)

Estado (CONFIRMADO): `ColorScheme` M3 completo derivado de 7 `ThemeConfig`; `LexiShapes` 8/12/16/24/28; DayNight com `app_bg` por `values`/`values-night`; "Seguir sistema" **desligado por padrão**; `LocalReducedMotion` lido uma vez de `ANIMATOR_DURATION_SCALE`. Contagens em `ui/`: `Color(0x` = 23 (todas em `ui/theme`, ótimo); `RoundedCornerShape(N.dp)` = 44 em 12 arquivos; `fontSize = N.sp` = 32 fora de `Type.kt`; `fontFamily =` direto = 693; `fontWeight` explícito = 434; `contentDescription = null` = 128 de 282 (45%); componentes `Lexi*` = 311 chamadas vs 86 `Card/Surface` ad-hoc. Contraste texto/fundo ≥ 4,5:1 nos 7 temas (calculado).

**A1. Fontes variáveis empacotadas e não usadas; negrito sintético em tudo** — `LexiFonts` declara só peso 400 com os `.ttf` estáticos (`ui/theme/Type.kt:26-34`); `lora_vf.ttf`, `plus_jakarta_sans_vf.ttf`, `jetbrains_mono_vf.ttf` (≈560 KB, com tabela `fvar`) não são referenciados. Peso 500 renderiza como 400; 600/700 engordados. Melhoria: `FontVariation.Settings(weight(…))` nas `_vf` (API 26+) ou instâncias estáticas; remover arquivos sem uso. Impacto alto na identidade "editorial". Esforço M.

**A2. Splash inexistente/estática e init pesado no 1º frame** — só `windowSplashScreenBackground` (`res/values-v31/themes.xml:6`); sem `core-splashscreen`, `installSplashScreen`, AVD/Lottie; API 26–30 vê só a cor. Antes do primeiro frame, na main thread: `I18n.init`, `AppErrorReporter.init`, `AppMetricsTracker.init`, `ClarityAnalyticsManager.init`, `SpeechManager` (`MainActivity.kt:207-218`), depois construção do `BaseViewModel` (repositórios, `LLMManager`, Room builder, `PluginRegistry`, 5 `load*` síncronos) e coleta de ~60 StateFlows. **Sem delay artificial** (único `delay(4000)` é o banner de importação). Melhoria: `core-splashscreen` + ícone vetorial em `windowSplashScreenAnimatedIcon` (≤ 1 s) + `setKeepOnScreenCondition { !themeLoaded }`; mover inits para `Application`/App Startup; `PluginRegistry`/`LLMManager` lazy. Esforço M. Verificar: `adb shell am start -W` TotalTime antes/depois.

**A3. Flash de cor na abertura quando o tema fixo tem polaridade oposta ao sistema** — `app_bg` segue o sistema (#FFFFFF/#0B0C0F) mas `followSystem=false` por padrão: Midnight fixo + sistema claro → splash branca → Compose pinta escuro. Melhoria: `setTheme()` antes de `super.onCreate` conforme polaridade do tema persistido (`loadTheme` é síncrono), ou "Seguir sistema" como padrão. Esforço P.

**A4. Streaming do tutor sem live region** — `LexiStreamingText.kt` não anuncia nem conclui; só 4 `liveRegion` no app. Melhoria: nó "Resposta concluída" com `liveRegion = Polite` ou `AccessibilityManager`. Esforço P. Impacto alto para TalkBack.

**A5. 45% dos ícones sem descrição**, incluindo 12 em clicáveis nos workspaces de plugins. Melhoria: Accessibility Scanner + `mergeDescendants`. Esforço M.

**A6. Ícone adaptativo: camada `monochrome` é o PNG colorido** (`mipmap-anydpi-v26/ic_launcher.xml:5` → `ic_launcher_fg.png` 1024², 877 KB); ícone temático no Android 13+ vira silhueta borrada; `lexicage_icon_….jpg` (452 KB) aparentemente morto (SUPOSIÇÃO); `ic_launcher_background` com cor do tema antigo. Melhoria: vetor monocromático + foreground vetor/WebP ≤ 432 px. Esforço P, -1,3 MB.

**A7. Cores semânticas colidem em 3 temas** — Midnight `success == accent`, Espresso e Pergaminho `warning == accent` (`model/ThemeConfig.kt:132-203`); bordas 1,26:1 abaixo de 3:1 para limites não-texto. Esforço P.

**A8. Escrita e Dashboard fora do design system** — zero componentes `Lexi*` em `WritingLabScreen` (96 literais dp), `VocabularyProgressDashboard`, `DrawingCanvas` (7 `Color.White`); raios 4/6 dp fora do Shape Lock em `DrawingCanvas.kt:204-330`, `LexiTopBar.kt:143`; `10.sp` abaixo da escala em `FSRSFlashcardsWorkspace.kt:605`. `check_design.sh` não cobre `fontFamily =`/`fontWeight =`/`fontSize =`/raios. Melhoria: migrar essas telas e estender o script. Esforço G.

**A9. Sem tratamento de `fontScale`** — tokens `visualChipHeight 32/36/42.dp` + `LexiPillBadge` 11 sp `maxLines=1` truncam em fontScale 1,3–2,0 (SUPOSIÇÃO). Melhoria: `heightIn(min)` e teste com fonte grande. Esforço M.

**A10. Reduced motion lido uma só vez** (`MainActivity.kt:819`) — não reage a mudança com o app aberto. Esforço P. `isDark` por nome de tema (`ThemeConfig.kt:48-51`) — usar luminância. `dynamicColor` é código morto.

OK: 7 `rememberInfiniteTransition` condicionadas a estado ativo e a `reducedMotion`; sem `MediumBouncy`; alvos de 48 dp garantidos nos `Lexi*`; `enableEdgeToEdge` + barras de sistema corretas; RTL ok.

---

## 7. Segurança e privacidade (S) — MASVS / LGPD

Postura geral **boa**: cleartext bloqueado com exceção só de loopback/`10.0.2.2`; chaves BYOK, token HF, webhook Notion e token Google cifrados com AES-256-GCM no AndroidKeyStore, fail-closed; `allowBackup=false` + regras de exclusão; chave Gemini em header (não em query); `ApiKeyAutoDetector` **não lê clipboard**; FTS sanitizado; zip-slip tratado no Piper; saída do LLM não aciona plugins/conectores nem renderiza links/imagens; WebView do Pareto local e sem `JavascriptInterface`; `SensitiveDataRedactor` nos diagnósticos; `server.py` com `compare_digest`, rate limit e deploy Oracle com hardening systemd/Caddy. Nenhuma chave real no repositório; `.env`, `debug.keystore` ignorados. Nenhum achado Crítico. (Nota: a auditoria delegada afirmou que `docs/threat-model.md` e o ADR 0054 não existem; **eu os li** — existem em `docs/`. O que está desatualizado é `DOSSIER_PROJETO/08_SEGURANCA_E_INFRAESTRUTURA.md`, que ainda descreve chaves em claro e `allowBackup=true`.)

**S1. `-keep class com.example.** { *; }` anula o R8; logs não removidos em release** (`app/proguard-rules.pro:4`; `Log.w` com corpo HTTP em `LlmBackendArchitecture.kt:555, 624, 1058, 1112`). MASVS-RESILIENCE-3. Melhoria: manter só keeps específicos (JNI, Room, Workers, Widget); `-assumenosideeffects` para `Log.d/v/i/w`; redigir `detail` antes de logar. Esforço M (rodar suíte + `assembleRelease`). Verificar: `apkanalyzer dex packages` ofuscado; logcat em release sem `HTTP`.

**S2. Sem política de privacidade nem aviso de transferência a terceiros** — textos, PDFs, imagem de caligrafia (OCR Gemini, `LLMManager.kt:470-506`), vocabulário vão a Gemini/OpenRouter/Groq/HF/Notion/Google/Clarity/servidor próprio; único texto é o toggle Clarity (`AdvancedSettingsScreen.kt:1435`). LGPD art. 6, 9, 18; MASVS-PRIVACY-1/3. Melhoria: tela "Privacidade" + URL pública + aviso inline ao ativar provedor em nuvem. Esforço M. **Bloqueante para a Play Store.**

**S3. Backup exportado em claro com todas as conversas e correções** (`data/backup/LocalBackupManager.kt:142-332`); não inclui chaves (bom). Melhoria: opção "proteger com senha" (AES-GCM + PBKDF2) e checkbox para excluir conversas. Esforço M.

**S4. Ollama: default `http://10.0.2.2:11434` e sem validação** (`data/llm/LLMModels.kt:35`; `LlmBackendArchitecture.kt:1411, 1477` não chama `isAllowedCustomEndpointUrl`). Em LAN `10.0.2.0/24` prompts iriam em claro. Melhoria: validar com a mesma função; default vazio; `10.0.2.2` só em `src/debug/res/xml`. Esforço P. Exploração real: SUPOSIÇÃO.

**S5. Clarity**: `DEFAULT_PROJECT_ID = "lexicage_prod"` é placeholder editável em runtime; mascaramento depende de cobertura manual de `lexiClarityMask()` (~26 pontos; `EnrichedWordCardModal`, `LexicoScreen` não aparecem). Melhoria: `maskingMode = Strict`, remover `setProjectId`, consentimento citando Microsoft. Esforço P.

**S6. Dados em repouso sem cifra e `device-transfer` não exclui o DB** (`res/xml/data_extraction_rules.xml:10-15`). Melhoria: decidir e documentar; avaliar SQLCipher ou cifrar `textoOriginal`. Esforço M/G.

**S7. "Apagar todos os dados" não apaga credenciais, token Google/Notion, prefs TTS, `error_log.jsonl`, cache TTS** (`VocabularyRepository.kt:711-742`). LGPD art. 18 VI. Melhoria: botão também limpar isso (ou "Esquecer credenciais" separado). Esforço P/M.

**S8. `server.py`**: `/api/tts` anônimo se `LEXICAGE_TTS_API_TOKEN` vazio (`:493-500`, diferente de `_verify_api_auth`); `/api/health` expõe config; CORS `allow_headers=["*"]` + `reload=True`. Esforço P.

**S9. Menores**: token OAuth Google persistido sem `expiresAt` (`PluginRegistry.kt:63-79`); APK debug leva `GEMINI_API_KEY` do `.env` (`build.gradle.kts:106`) — nunca distribuir debug; `SpeechRecognizer` sem `EXTRA_PREFER_OFFLINE`; sem pinning (aceitável para BYOK); prompt injection via documento (ver C8).

---

## 8. Desempenho e qualidade (D)

Medido (CONFIRMADO): APK debug 77,4 MB; `lib/` 26 `.so` = 79,2 MB (arm64 39,1 MB: `liblitertlm_jni.so` 20,5 MB, `libdigitalink.so` 6,6, `libllama.so` 3,8, 7 variantes `ggml-cpu` ≈ 6,0); DEX 87 MB sem R8; `assets` 4,9 MB + `org/` 8,1 MB (PDFBox). Release só arm64 (`build.gradle.kts:98`); checklist reporta release 89,7 MB. Nenhum GGUF/ONNX embarcado. **16 KB page size OK**: NDK r28.2, todos os 16 `.so` arm64 com `p_align=16384` (ELF lido). 589/589 testes unitários verdes; **1** teste instrumentado; sem CI; crash reporting só local.

**D1. `liblitertlm_jni.so` (20,5 MB, 52% do nativo) se a inferência padrão é llama.cpp** — avaliar remover `litertlm-android`. `useLegacyPackaging = true` (`:132`) dobra o uso de disco no aparelho (necessário hoje para `dlopen` das variantes ggml; alternativa: carregar por nome). Excluir fontes PDFBox não usadas. Esforço M.

**D2. `ndkVersion` não fixado** — outra máquina com NDK < r28 quebraria o alinhamento 16 KB. Melhoria: `ndkVersion = "28.2.13676358"` + `-Wl,-z,max-page-size=16384`. Esforço P.

**D3. Downloads de até 1,5 GB em `NetworkType.CONNECTED`** (`NativeModelDownloadWorker.kt:152`, `PiperModelDownloadWorker.kt:594`), sem `RequiresBatteryNotLow/StorageNotLow`, sem backoff explícito. Positivo: foreground `dataSync`, `Range` resume, SHA-256. Melhoria: `UNMETERED` por padrão + toggle "dados móveis". Esforço P.

**D4. Startup**: sem classe `Application`; inits síncronos em `onCreate` (ver A2); Compose BOM 2024.09.00 com Kotlin 2.2/AGP 9.1; sem baseline profile; sem `StrictMode` em debug. Melhoria: `Application` + App Startup, BOM ≥ 2025, `profileinstaller` + Macrobenchmark. Esforço M. Impacto real não medido (SUPOSIÇÃO).

**D5. Memória**: guard de RAM do GGUF existe (`NativeLlmManager.kt:137-149, 1562-1589`) mas estima KV a 128 KB/token sem ler `n_layer` do GGUF; `Bitmap ARGB_8888` do canvas sem `recycle()` (`DrawingCanvas.kt:901`, grep 0); sem `onTrimMemory` para descarregar o modelo. `Flashcard` (`@Entity`) sem `@Immutable` alimenta `FSRSFlashcardsWorkspace` (regra 7 do AGENTS.md). 7 `OkHttpClient` separados, um criado dentro de UI (`AnkiNotionConnectorWorkspace.kt:120`). Esforço M.

**D6. Testes e monitoramento**: 1 instrumentado, 0 CI, schemas Room 5–8 ausentes (`app/schemas`), `LemmaCacheDatabase` com `exportSchema=false`. Melhoria: GitHub Actions (`testDebugUnitTest` + `lintVitalRelease`), 3–5 smoke instrumentados, `MigrationTestHelper` 9→17, Play Vitals após internal testing. Esforço M.

Rede ruim: boa cobertura já (watchdog de 1º chunk, fallback de 3 modelos, circuit breaker, `NetworkCallback`, TTS online→Piper→sistema), exceto C1 e C13.

---

## 9. Publicação na Play Store (PUB)

| Item | Status |
|---|---|
| `applicationId` `com.aistudio.lexicage.cxhwfm`, targetSdk 36, minSdk 24 | OK — CONFIRMADO |
| 16 KB page size | OK — CONFIRMADO (fixar `ndkVersion`) |
| Permissões mínimas, sem storage legado, FGS `dataSync` tipado, `POST_NOTIFICATIONS` checado | OK — CONFIRMADO |
| `allowBackup=false`, NSC, cleartext off | OK |
| `GEMINI_API_KEY=""` em release; 0 segredos no APK | OK |
| **Keystore de upload** | FALTA — `signingConfigs` só cria `releaseConfig` se `RELEASE_STORE_FILE` existir (`build.gradle.kts:73-81`); nenhum `.jks` além do debug |
| **AAB (`bundleRelease`)** | FALTA — checklist só gera `assembleRelease` (`docs/release-checklist.md:20`) |
| **Política de privacidade (URL + link no app)** | FALTA — obrigatória (RECORD_AUDIO + envio de texto a terceiros) |
| **Data Safety** | FALTA — declarar: mensagens/conteúdo do usuário/áudio/dados de uso, coleta opcional, sem anúncios; destinatários = provedores LLM BYOK, `SpeechRecognizer`, TTS online, conectores, Clarity (opt-in), downloads HF/GitHub |
| **Declaração de IA generativa + mecanismo "reportar resposta"** | FALTA — SUPOSIÇÃO (exigência da Console 2024+) |
| **Assets de loja** (ícone 512, feature graphic 1024×500, ≥ 2 screenshots por formato) | FALTA — nenhuma pasta `store/`, `fastlane/` |
| `localeConfig` / idiomas | FALTA — só `values/`; app pt-BR only: declarar só Brasil ou adicionar `locales_config.xml` |
| Classificação IARC, público-alvo | FALTA — 13+ ou 18+ por IA generativa (SUPOSIÇÃO) |
| **Teste em aparelho real** | FALTA — `IMPLEMENTACAO_RESUMO.md:13`; BUR-11; mínimo 1 ARMv8.0 4 GB + 1 ARMv9 8 GB (SIGILL/OOM GGUF só se validam em hardware) |
| Crash/ANR | PARCIAL — só `AppErrorReporter` local; Firebase comentado; Play Vitals supre o mínimo |
| **Sherpa-ONNX ausente do build** | ATENÇÃO — `fileTree(libs, "sherpa-onnx*.aar")` (`:197`) mas `app/libs/` só tem `lexicage-classes.jar`; voz neural offline anunciada não funciona no APK atual (`PiperOfflineEngine.kt:192` degrada). Decidir: incluir AAR (+15–30 MB) ou ocultar a opção |

Ordem para publicar: keystore + AAB → política + Data Safety → assets → 2 aparelhos reais → S1 (keep global) + D2 → Sherpa/D3 → CI/baseline profile.

---

## 10. Funcionalidades que aproximam o app do objetivo (propostas)

1. **Deck "Desta conversa / Deste documento"** nos Flashcards e no Léxico (PL4a) — fecha o ciclo ler → conversar → revisar.
2. **Intenção no chat** ("faz flashcards disso", "me explica essa palavra", "roleplay no restaurante") abrindo o plugin certo com payload (PL4b).
3. **Verificação de idioma da resposta** com regeneração automática on-device (C9).
4. **Auto-retry ao voltar online** (C13) e **timeout de inatividade** em vez de global (C1): o chat deixa de "morrer" em rede ruim.
5. **Enriquecimento automático de cards extraídos** (PL2) e **unificação SRS** (PL1): o "3+2" passa a ser verdade.
6. **Onboarding em 3 toques com chave inline** (N1).
7. **Splash com logo vetorial animada ≤ 1 s** e tema carregado antes do 1º frame (A2, A3).
8. **Pesos reais de fonte** (A1): identidade editorial prometida no README.
9. **Privacidade como feature**: tela própria, backup com senha, "esquecer credenciais", `EXTRA_PREFER_OFFLINE` (S2, S3, S7, S9).
10. **Botão "reportar resposta"** na bolha do tutor (exigência Play + qualidade pedagógica).

---

## 11. Plano de execução proposto (após aprovação)

Fase 0 (P, 1 dia): gravar este relatório em `RELATORIO_ANALISE_COMPLETA_2026-12-12.md`; S4, D2, C5, C11, C12, PL3, PL5 (studyMode, isDifficult, dupla contagem), N3, N6, A10.
Fase 1 "chat confiável" (M): C1, C3, C4, C6, C7, C2 (strip), C8, C13.
Fase 2 "primeira impressão" (M): A2, A3, A1, N1, A4, A6.
Fase 3 "plugins integrados" (M/G): PL1, PL2, PL4a, PL6 (alinhar descrições), PL7.
Fase 4 "publicar" (P/M, depende do usuário: keystore, URL da política, aparelhos): S1, S2, S3, S7, PUB.
Fase 5 (G): N2, A8, A9, D1, D4, D6, PL4b, C9.

Verificação em cada fase: `:app:compileDebugKotlin`, `check_design.ps1`, `:app:testDebugUnitTest` serial (589 verdes), `assembleDebug`; novos testes unitários para C1/C3/C4/PL1/PL3; conferência manual em aparelho para A2/A3/N1 (o usuário precisa fornecer o aparelho).

Decisões que preciso do usuário antes de implementar: (a) ordem/escopo das fases; (b) manter ou remover `litertlm` e Sherpa-ONNX; (c) "Seguir sistema" como padrão de tema; (d) URL onde ficará a política de privacidade; (e) aparelhos disponíveis para teste.

---

## 12. Execução — Fases 0 a 5 implementadas (12/12/2026, aprovação "Aprovar fases")

Como as decisões (b)–(e) ficaram em aberto, adotei os padrões abaixo (todos reversíveis):
- **(b)** `litertlm` e Sherpa-ONNX **mantidos** como estão (nada removido do build). Ver §12.7.
- **(c)** "Seguir sistema" **continua desligado** por padrão; o flash de polaridade (A3) foi resolvido por outro caminho: tema de janela Force Light/Dark escolhido antes do `super.onCreate()`.
- **(d)** Política de privacidade como **tela interna** (Ajustes › Dados › Privacidade) + rascunho `docs/privacy-policy.md`; a URL pública é um placeholder em `PrivacyNotice.PRIVACY_POLICY_URL`.
- **(e)** Keystore, AAB final, assets de loja e teste em aparelho ficam como checklist (`docs/release-checklist.md` §2b).

### 12.1 Fase 0 — correções rápidas (CONCLUÍDA)
S4 Ollama sem default e com validação de URL; D2 `ndkVersion` + `max-page-size=16384`; C5 reconciliação de `PENDING` órfão no boot; C11 `API_RATE_LIMITED` para 429 sem quota; C12 remoção do caminho morto; PL3 Lyrics salva no SRS; PL5 `studyMode` persistido, "Bom" não desmarca Difícil, novas ≠ revisões; N3 "Voltar" do plugin retorna à origem; N6 "Adicionar conteúdo" sem teletransporte; A10 reduced motion reativo. Teste: `Fase0AnaliseCompletaTest`.

### 12.2 Fase 1 — chat confiável (CONCLUÍDA)
- **C1** `FallbackChain.runStream` sem timeout global: watchdog de inatividade (20 s nuvem / 45 s on-device) devolve o parcial como `Ok`; sem nenhum texto no prazo → `Fail(Timeout)`.
- **C7** `Call.cancelOnCoroutineCancellation` fecha a `Call` OkHttp no cancelamento (Gemini, OpenAI-compat, Ollama); `criadaEm` do parcial fixado no instante do Parar.
- **C2** `MarkdownLite.strip` aplicado ao streaming e ao texto final (remove `**`, `#`, cercas; preserva travessões de diálogo).
- **C3** `sendMessage` reserva `_isGenerating` antes de tocar o Room; Regenerar/Editar não apagam mais sem garantia de novo turno.
- **C4** Fase 2 rastreada por `aiMsgId` e cancelada em Regenerar/Editar/Excluir; `persistPhase2Outcome` ignora mensagem já apagada.
- **C6** estado de geração carrega `conversaId`; a tela só mostra streaming/erro da conversa ativa.
- **C8** `stripPromptDelimiters` case-insensitive para todas as tags de prompt (documento e mensagem).
- **C13** reenvio automático único ao voltar online após `ERR-LLM-OFFLINE`.
Teste: `Fase1ChatConfiavelTest` (5) + suítes LLM existentes.

### 12.3 Fase 2 — primeira impressão (CONCLUÍDA)
- **A2** `core-splashscreen` + `Theme.MyApplication.Starting` com ícone vetorial animado (700 ms) → `Theme.MyApplication`; inits (`I18n`, `AppErrorReporter`, métricas, Clarity) movidos para `LexiCageApplication`.
- **A3** `applyPersistedThemePolarity()` aplica `ForceLight/ForceDark` conforme o tema persistido antes do primeiro frame.
- **A1** já estava implementado em `Type.kt` (fontes variáveis com `FontVariation`); item do relatório estava **desatualizado** — nada a fazer.
- **N1** onboarding: escolher Nuvem avança sozinho quando há chave; sem chave, botão "Configurar chave de API" (abre Ajustes › IA) e envio bloqueado até configurar.
- **A4** `LexiStreamingText` anuncia "Resposta do tutor concluída" via `liveRegion = Polite`.
- **A6** camada `monochrome` do ícone adaptativo agora é vetor (`ic_launcher_monochrome`).
> O vetor da splash (`ic_splash_logo.xml`) é um placeholder — substituir pelo logotipo oficial.

### 12.4 Fase 3 — plugins integrados (CONCLUÍDA)
- **PL1** `advanceRetention3Plus2`/`failRetention3Plus2` → `reviewLemmaWithFsrsReceipt(GOOD/AGAIN, studyMode="PLUGIN")`: uma única máquina de SRS.
- **PL2** após extração, `triggerBatchTranslationEnrichment` é enfileirado; `FSRSCard.isPlaceholderTranslation` oculta cards não enriquecidos dos modos Reverso/Contexto/Escrita.
- **PL4a** `PluginLaunchContext(conversaId, documentIds, documentTitle)` no `PluginRegistry.openPluginWorkspace`; `LemmaItem/FSRSCard.documentoId`; deck "📎 Desta conversa" nos Flashcards quando aberto do chat.
- **PL6** Dialoghi embaralha as opções (resposta certa não é mais sempre a 0); descrições do catálogo (Leitor, Socrático, Contos) alinhadas ao que o código faz.
- **PL7** Notion rethrow `CancellationException`; Google Docs persiste o token com debounce de 600 ms.
Teste: `Fase3PluginsIntegradosTest` (3).

### 12.5 Fase 4 — segurança, LGPD e publicação (CONCLUÍDA)
- **S1** `proguard-rules.pro` sem `-keep class com.example.** { *; }`: keeps específicos (JNI, Room, `model/**`, Workers, Widget, @Immutable/@Stable, Clarity, Sherpa); `Log.v/d/i/w` removidos em release; `mapping.txt` com `LineNumberTable`; corpos HTTP em `Log.w` passam por `redactedHttpDetail` (redação + 240 chars).
- **S2** `PrivacyNotice` (resumo + aviso inline no seletor de provedor quando em nuvem) + botão "Ler a política de privacidade completa"; `docs/privacy-policy.md` pronto para hospedar.
- **S3** `BackupCrypto` (AES-256-GCM, PBKDF2 150k) + diálogo de exportação (senha opcional, "incluir conversas") + diálogo de senha na restauração; importação detecta o envelope.
- **S7** "Apagar todos os dados" também limpa chaves Gemini/OpenAI-compat, token HF, webhook Notion, token Google, `error_log.jsonl`, métricas e cache TTS (`forgetCredentialsAndDiagnostics`).
- **S8** `server.py`: `/api/tts` exige token (ou `LEXICAGE_DEV_MODE=1`), `/api/health` anônimo só devolve `status`, CORS `allow_headers` explícito, `reload` só em dev. (Sintaxe conferida por leitura; Python não está no PATH deste Windows.)
- **PUB** `docs/release-checklist.md` §2b: keystore, `bundleRelease`, Data Safety, IA generativa, assets, IARC, aparelhos, decisão Sherpa.
Teste: `Fase4SegurancaLgpdTest` (5).

### 12.6 Fase 5 — qualidade (CONCLUÍDA, com recortes)
- **N2** `AjustesScreen.onCategoryChange`: `SettingsRoute` da MainActivity é a única fonte de verdade; categoria pendente vira rota e é consumida; `returnTo` do Avançado é a categoria real.
- **C9** `ChatRepository.detectReplyLanguageMismatch` (≥ 60 chars / 12 palavras, confiança alta) → aviso "O tutor respondeu em X em vez de Y. Toque em Regenerar" + evento `WARN-REPLY-LANGUAGE-MISMATCH`. **Não feito:** regeneração automática reforçada on-device (fica como próximo passo).
- **D3** `DownloadNetworkPolicy`: GGUF e vozes Piper só em `UNMETERED` + `StorageNotLow` + backoff exponencial 30 s; toggle "Baixar modelos em dados móveis" em Ajustes › IA › Nativo.
- **A9** pílula deslizante do `LexiSegmentedControl` acompanha a altura real dos itens (fontScale); demais chips já usavam `heightIn(min)`.
- **D6** `.github/workflows/android-ci.yml` (check_design + testes serial + lintVitalRelease + assembleDebug).
- **D4** Application criada na Fase 2; App Startup/baseline profile **não feitos**. **D1** `litertlm` mantido (decisão do usuário pendente). **A8** (migrar Escrita/Dashboard ao design system) e **PL4b** (intenção no chat) **não feitos** — esforço G, fora desta rodada.
Teste: `Fase5QualidadeTest` (2).

### 12.7 Verificação final (12/12/2026)
- `:app:compileDebugKotlin` OK após cada fase; `check_design.ps1`: 0 violações (baseline 0).
- Suíte completa serial `:app:testDebugUnitTest`: **619/619 verdes** na rodada final (duas rodadas anteriores tiveram 1 falha cada, dependente de ordem entre classes — `E56CriticalP0FixesTest.aud01` e `E63ChatExhaustiveCoverageTest.chat01` —, ambas verdes isoladas; os testes novos passaram a limpar `SharedPreferences`/estado do `PluginRegistry` que criam).
- `:app:assembleDebug` OK → `app-debug.apk` 76.598.474 bytes (07:23).
- Fases 0–2 no commit `0c08b14`, Fases 3–5 no commit `b868900`, ambos em `origin/main` (bruno-felipe-conte/lexicage-ai).

### 12.8 Pendências que dependem do usuário
1. Hospedar `docs/privacy-policy.md` e trocar `PrivacyNotice.PRIVACY_POLICY_URL`.
2. Gerar keystore de upload e rodar `:app:bundleRelease` (passos no checklist).
3. Substituir o vetor placeholder da splash pelo logotipo oficial.
4. Decidir Sherpa-ONNX (incluir AAR ou ocultar voz neural offline) e `litertlm` (−20 MB se removido).
5. Testar em 2 aparelhos reais (splash/tema, onboarding, GGUF).
6. `E56CriticalP0FixesTest.aud01` falhou uma vez na suíte completa (timing de 250 ms) e passou isolada — teste sensível a ordem; endurecer o `delay` se voltar a falhar.

---

## 13. Execução — Fase 6 implementada (escopo grande, 12/12/2026)

Execução integral do plano [`docs/plan-fase6-escopo-grande-a8-pl4b-c9b-d4-reportar-specs.md`](plan-fase6-escopo-grande-a8-pl4b-c9b-d4-reportar-specs.md) em commits atômicos por item (sem `git push` para o repositório público `origin` até confirmação explícita).

### 13.1 Itens entregues (CONCLUÍDOS)
- **§6 Especificações dos 7 plugins (CONCLUÍDA — `d1231da`):** ADRs `0059` a `0065` (`Vocabolario`, `Imitazione`, `Dialoghi`, `Leitor de Artigos`, `Roleplay Socrático`, `Contos Graduados`, `Shadowing Lab`), `RF-231..RF-237` em [`docs/01-requisitos.md`](01-requisitos.md), alinhamento das descrições no `PluginRegistry.kt` (incluindo remoção de `AUDIO_MIC` em `PLUGIN_SOCRATIC_CAGE`) e atualização do inventário em [`docs/handoff/05-plugins.md`](handoff/05-plugins.md). Testes: `AllTwelvePluginsEndToEndTest` (`3/3`), `PluginsMultiLanguageE21Test` (`2/2`).
- **§5 Botão "Reportar resposta" + Room v18 (CONCLUÍDA — `c9cb1c1`):** colunas `reportReason` e `reportedAt` em `Mensagens`, `LexiCageDatabase` v18 com `MIGRATION_17_18` aditiva e schema `18.json` exportado, `LocalBackupManager` v2, evento `USER-REPORTED-REPLY`, ação na bolha AI + modal `LexiGlassModalContainer`, seção recolhível em Ajustes › Dados › Registro de problemas, `RF-238` e atualização de [`docs/release-checklist.md`](release-checklist.md) / [`docs/privacy-policy.md`](privacy-policy.md). Testes: `Fase6ReportarRespostaTest` (`4/4`) + migrations (`16/16`).
- **§3 C9 parte 2 — Regeneração automática on-device (CONCLUÍDA — `f9e62a6`, `137c98e`):** em `NATIVE` ou `OLLAMA` loopback, resposta fora do idioma-alvo dispara 1 regeneração silenciosa reforçada (`languageReinforcement`), zera o streaming via `streamingResetSignal`, registra `INFO-REPLY-LANGUAGE-REGEN` e respeita o toggle `switch_native_language_regen` (`RF-239`). Correção adicional (`137c98e`) moveu a coleta de `streamingResetSignal` em `BaseViewModel` para após a inicialização de `chatRepository`, evitando `NullPointerException` no init sob `Dispatchers.Main.immediate`. Testes: `Fase6C9RegenIdiomaTest` (`4/4`), `Fase5QualidadeTest` (`2/2`), `Fase1ChatConfiavelTest` (`5/5`), `LlmLatencyAdr0058Test` (`10/10`).
- **§2 PL4b — Intenção no chat abrindo plugin com payload (CONCLUÍDA — `3517702`):** classificador offline `ChatIntentDetector`, extensão de `PluginLaunchContext` (`recentWords`, `topicHint`, `sourceIntentText`), interceptação antes do turno LLM com faixa `chat_intent_banner`, consumo em `FSRSFlashcardsWorkspace`, `SocraticCageRoleplayWorkspace` e `GradedStorytellerWorkspace`, `RF-240`. Testes: `Fase6PL4bChatIntentTest` (`4/4`), `Fase3PluginsIntegradosTest` (`3/3`).
- **§4 D4 — App Startup, StrictMode e Baseline Profile (CONCLUÍDA — `511fcf2` + perfil gerado):** `DiagnosticsInitializer`, `I18nInitializer` e `ClarityInitializer` via `androidx.startup:startup-runtime:1.2.0`, `StrictMode.ThreadPolicy` com `penaltyLog()` apenas em `BuildConfig.DEBUG`, `pluginRegistry` lazy em `BaseViewModel`, `testTagsAsResourceId = true` na raiz em `MainActivity`, módulo `:baselineprofile` com `androidx.profileinstaller:1.4.1` e `androidx.baselineprofile:1.5.0` (compatível com AGP `9.1.1`), `RF-241`. Perfis gerados no emulador `Medium_Phone_API_37.0` (`:app:generateBaselineProfile`): `app/src/release/generated/baselineProfiles/baseline-prof.txt` e `startup-prof.txt` (`21.886` regras cada). Medição fria em 5 execuções (`app-debug.apk`): `8251, 4460, 3972, 3844, 3893` ms (`TotalTime` médio **`4884 ms`**; `StrictMode` registrou `DiskReadViolation` esperadas em debug apenas no logcat via `penaltyLog()`). Testes: `Fase6D4StartupTest` (`3/3`), `ExampleRobolectricTest` (`14/14`), `AppErrorReporterTest` (`6/6`), `:baselineprofile:compileBenchmarkKotlin`.
- **§1 A8 — Design System em Escrita, Dashboard e Canvas + Lint estendido (CONCLUÍDA — `b20caf2`, `dd15c99`, `fe44ad3`, `25fd2d8`, `633eadb`):** migração completa de `WritingLabScreen.kt` (`17` `testTag`s preservados), `VocabularyProgressDashboard.kt` (`9` `testTag`s preservados) e `DrawingCanvas.kt` (`14` `testTag`s preservados) para tokens `LocalLexiTokens.current`, `theme.colors.*`, `onColorFor`, `MaterialTheme.shapes/typography`, `LexiSurfaceCard`, `LexiActionButton` e `bouncingClickable`; extração da renderização OCR preto-no-branco para [`app/src/main/java/com/example/core/ocr/InkExport.kt`](../app/src/main/java/com/example/core/ocr/InkExport.kt); extensão de [`scripts/check_design.sh`](../scripts/check_design.sh) para `RoundedCornerShape(N.dp)` e `Color.White/Black` e eliminação posterior das `56` ocorrências pré-existentes nos 23 arquivos restantes de `ui/` (`633eadb`), zerando `scripts/design_baseline.txt` (`0/0`); `RF-242`. Testes: `Fase6A8DesignSystemTest` (`4/4`), `AccessibilityAndThemesE2ETest` (`6/6`), `AllTwelvePluginsEndToEndTest` (`3/3`), `DrawerPhase3E46Test` (`2/2`), `ThemeContrastAccessibilityTest` (`4/4`) e suítes de Escrita/OCR (`13/13`).

### 13.2 Verificação final da Fase 6 (12–13/12/2026)
- Suíte completa serial `:app:testDebugUnitTest`: **`127` suítes, `638/638` testes aprovados (`0` falhas, `0` erros, `0` pulados)**.
- Compilação do módulo macrobenchmark: `:baselineprofile:compileBenchmarkKotlin` `BUILD SUCCESSFUL`.
- APK Debug: `:app:assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk` (**`76.668.378` bytes**, com validação automática das implementações Room no DEX).
- Mapa de conexões (`node scripts/verificar-mapa.js`): **`OK: 58 nós e 72 conexões verificadas em docs/MAPA.md e docs/mapa.json`**.
- Design lint estendido (`bash scripts/check_design.sh`): **`Violações atuais: 0 (baseline: 0)`** em toda a árvore `ui/` + `MainActivity.kt`.
- Baseline Profile (`:app:generateBaselineProfile` no emulador `Medium_Phone_API_37.0`): `app/src/release/generated/baselineProfiles/baseline-prof.txt` e `startup-prof.txt` (`21.886` regras cada) + 5 execuções frias em `app-debug.apk` com `TotalTime` médio de `4884 ms`.

### 13.3 Pendências que continuam dependendo do usuário
1. Hospedar `docs/privacy-policy.md` e trocar `PrivacyNotice.PRIVACY_POLICY_URL`.
2. Keystore de upload + `:app:bundleRelease`, preenchimento do formulário Data Safety/IARC e assets da Play Console.
3. Substituir o vetor placeholder da splash pelo logotipo oficial.
4. Decidir manutenção/remoção de `litertlm` e inclusão de `sherpa-onnx*.aar`.
5. Validar build release em ≥ 2 aparelhos físicos reais (splash/tema, onboarding, GGUF, alinhamento 16 KB).