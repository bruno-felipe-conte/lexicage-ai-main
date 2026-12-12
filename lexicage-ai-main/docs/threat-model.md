# Threat Model - STRIDE: Transformação Visual e Design System (LexiCage AI)

## 1. Fronteiras de Confiança (Trust Boundaries)
1. **TB1: Entrada do Usuário (Toque / Gestos / Stylus / Importação de Tema JSON):**
   - Interações táteis e multi-touch no canvas Compose (`DrawingCanvas.kt`).
   - Strings JSON de temas customizados interpretadas por `ThemeConfig.fromJson()`.
2. **TB2: Armazenamento Local (Room SQLite & SharedPreferences):**
   - Persistência de documentos, lemas, rascunhos, preferências de tema e chaves de API (Gemini, Groq, HuggingFace).
3. **TB3: Comunicação de Rede (Gemini API, Groq, Ollama, `server.py`, Webhooks Notion):**
   - Envio de imagens Base64 para OCR, prompts para análise gramatical e payloads JSON para conectores.

## 2. Análise STRIDE

| Categoria | Ameaça Identificada | Mitigação Aplicada |
|---|---|---|
| **Spoofing (Identidade)** | Manipulação de eventos de toque ou bypass de permissões de plugins. | Uso nativo de `PointerInputScope` validando `PointerType.Stylus`/`Touch` e checagem estrita de `PluginPermission` no `LexiCoreBridge`. |
| **Tampering (Integridade)** | JSON de tema malformado causando crash ou cores ilegíveis; coordenadas anômalas no Canvas Bitmap. | `ThemeConfig.fromJson()` com fallback seguro por campo (`parseHex` + `optString`) e limitação estrita de Bitmap (160px–2048px) no OCR. |
| **Repudiation (Repúdio)** | Exclusão acidental de base de dados ou desinstalação involuntária de plugin. | Diálogo modal de confirmação explícita para "Resetar Base de Dados" e fechamento seguro de workspace ao desinstalar. |
| **Information Disclosure (Vazamento)** | Exposição de chaves de API (Gemini, Custom/Groq, HF Token) na UI ou logs. | Chaves mascaradas com `PasswordVisualTransformation` na aba Ajustes; `.env` fora do controle de versão; sem segredos em logs. |
| **Denial of Service (DoS)** | Queda de FPS / travamento de UI por excesso de sombras, blur ou recomposições em cascata nas novas animações. | Animações restritas a `graphicsLayer` (GPU), `FontFamily` pré-alocado estaticamente em `LexiFonts` e OCR/LLM executados em `Dispatchers.IO`. |
| **Elevation of Privilege** | Execução indevida de ações por plugins da Store. | Isolamento via `LexiPluginContract` e `LexiCoreBridge` com permissões declarativas. |

## 3. Checklist MASVS Aplicável
- [x] **MASVS-STORAGE-1:** Chaves de API e tokens mantidos localmente sem exposição em logs ou código-fonte.
- [x] **MASVS-NETWORK-1:** Chamadas externas (Gemini, Groq, HuggingFace, Webhooks) via HTTPS/TLS.
- [x] **MASVS-PLATFORM-2:** Sanitização de inputs de texto, JSON de tema e gestos táteis antes da renderização/persistência.
- [x] **Acessibilidade & Legibilidade (WCAG 2.2 AA):** Contraste mínimo ≥ 4.5:1 entre texto primário/secundário e superfícies claras/escuras em todos os novos tokens de cor.

---

## 4. Delta STRIDE — Etapa 10 (PDF On-Device & Enriquecimento em Lote via LLM)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (E10) |
| :--- | :--- | :--- |
| **TB1 / DoS (OOM)** | PDF malformado, zip-bomb ou livro de 1.000+ páginas enviado via `+ Importar Doc` (`PdfTextExtractor`). | Leitura limitada a **10 MB** (`BoundedInputStream`), `PDFTextStripper.endPage = 100`, execução em `Dispatchers.IO` e `try/finally { doc.close() }` dentro de `runCatching`. |
| **TB3 / Tampering (Prompt Injection)** | Texto arbitrário de um PDF injetando comandos maliciosos no `LemmaTranslationEnricher`. | Enviar ao LLM **somente a lista sanitizada de lemas isolados** (máx. 20 palavras alfabéticas de até 32 chars, sem frases do PDF); validar o JSON de retorno descartando chaves desconhecidas e valores $> 80$ chars. |
| **TB3 / Information Disclosure** | Envio de vocabulário sem provedor LLM configurado ou vazamento de chave em logs. | Acionar `LemmaTranslationEnricher` apenas quando houver provedor LLM ativo configurado; falha silenciosa offline; zero segredos ou texto bruto em logs. |

---

## 5. Delta STRIDE — Etapa 37 (Ajustes Básicos Limpos & Modo Avançado em Foco Total)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (E37) |
| :--- | :--- | :--- |
| **TB1 / Information Disclosure (`MASVS-STORAGE-1`)** | Exposição acidental de chaves API (`gemini_api_key_field`, `custom_api_key_input`) ou `hf_token_quick_input` ao mover controles entre Básico e Avançado. | Preservar `PasswordVisualTransformation()` e `Modifier.lexiClarityMask()` em 100% dos campos de credenciais em ambas as telas (`BasicSettingsContent` e `AdvancedSettingsScreen`). |
| **TB1 / Repudiation (Ação Destrutiva Acidental)** | Acionamento inadvertido de limpeza de dados locais durante uso cotidiano de Ajustes. | Manter `"Resetar Banco de Dados"` isolado em `Avançado > Dados & Diagnóstico`, protegido pelo diálogo modal de dupla confirmação (`confirm_reset_srs_btn` / `confirm_wipe_all_data_btn` / `cancel_reset_dialog_btn`). |
| **TB1 / DoS (Armadilha de Navegação em Foco Total)** | Usuário ficar preso na tela cheia "Avançado" com o dock de abas oculto após rotação, abertura de teclado ou interação com plugin. | Barra superior fixa (`advanced_settings_top_bar`) fora do scroll com botão `←` ($\ge 48\times 48\,\text{dp}$), `BackHandler` dedicado em `MainActivity.kt` e `rememberSaveable` com exclusão mútua frente a `ActivePluginWorkspaceModal`. |
| **TB3 / Network Security (`MASVS-NETWORK-1`)** | Regressão nas validações de endpoints customizados/webhooks ao reorganizar cards de provedores. | Nenhuma alteração na camada de rede/LLM; preservação estrita de `https://`, `usesCleartextTraffic="false"` e invariantes de `AGENTS.md`. |

---

## 6. Delta STRIDE — Etapa 38 (Hierarquia por Foco Único & Escala Calma)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (E38) |
| :--- | :--- | :--- |
| **TB1 / Accessibility & Misclick (Sub-48dp)** | Redução visual de chips, segmentos e botões comprometer a área de toque mínima (WCAG 2.2 AA). | Desacoplar cápsula visual (`32/36/42dp`) do container externo clicável (`.heightIn(min = 48.dp)` + `.testTag(...)`), validado por testes automatizados em `412dp` e `360dp`. |
| **TB1 / Information Disclosure (`MASVS-STORAGE-1`)** | Perda acidental de `Modifier.lexiClarityMask()` ao refatorar layouts em Escrita, Conversa e Ajustes. | Manter `lexiClarityMask()` intocado em `WritingLabScreen`, `ConversaScreen` e campos de API key em `AjustesScreen` / `AdvancedSettingsScreen`. |
| **TB1 / UI Redress / Action Confusion** | Ação secundária/destrutiva ganhar destaque visual igual ou maior que a ação principal da aba. | Regra 1-Protagonista via `ActionEmphasis` (`PRIMARY`, `SECONDARY`, `GHOST`) mantendo botões de erro/reset isolados em `Avançado > Dados & Diagnóstico`. |

---

## 7. Delta STRIDE — Etapa 39 (Redesign da Conversa & Espelho Bilíngue)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (E39) |
| :--- | :--- | :--- |
| **TB1/TB2 / Prompt Injection (`LLM-01`)** | Documento ativo citado no 1º turno conter texto malicioso tentando alterar instruções de persona ou esquema JSON. | Manter `<documento_contexto>` estritamente delimitado como bloco de DADOS no `ContextPackBuilder.buildDocumentSection`, sanitizando tags antes de injetar. |
| **TB1 / Privacy Leakage sob Foco Auditivo** | Vazamento da tradução em português quando `auditoryFocusEnabled && !isRevealed` (`shouldBlur == true`). | Ocultar completamente o espelho bilíngue e todos os blocos `ai_translation_*` enquanto `shouldBlur == true`. |
| **TB1 / Information Disclosure (`MASVS-STORAGE-1`)** | Captura de analytics/Clarity expor texto de diálogo ou palavras clicadas ao reformular o balão. | Preservar `Modifier.lexiClarityMask()` na `LazyColumn` da Conversa e em `conversa_text_input`. |

---

## 8. Delta STRIDE — Etapa 40 (Micro-Interações Táteis & Fluidez Percebida)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (E40) |
| :--- | :--- | :--- |
| **TB1 / Repudiation & Accidental Deletion** | Exclusão acidental por toque único em lista de sessões ou botão crítico sem confirmação prévia. | Substituir exclusão imediata por `LexiInlineConfirmButton` (3s auto-reset) e disponibilizar `LexiHoldToConfirmButton` (1,2s) para ações irreversíveis. |
| **TB1 / Clipboard Exposure** | Escrita silenciosa no `ClipboardManager` sem intenção explícita do usuário. | Acionar `ClipboardManager.setText` exclusivamente no clique direto de `LexiCopyMorphButton` com feedback visual imediato (`✓`). |
| **TB1 / Information Disclosure (`MASVS-STORAGE-1`)** | Exposição de dados em analytics durante estados animados (waveform, placeholder vivo, focus dimming). | Manter `Modifier.lexiClarityMask()` preservado na `LazyColumn`, `conversa_text_input` e editor de `WritingLabScreen`. |

---

## 9. Delta STRIDE — Etapa 43 (Controle Nativo de IA, Rascunho Local, Circuit Breaker & Quiet Hours)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (`E43`) |
| :--- | :--- | :--- |
| **TB1 / Information Disclosure (`MASVS-STORAGE-1`)** | Rascunho de conversa salvo no `ChatDraftStore` vazar após limpeza de dados ou em analytics/Clarity; `correlationId` expor dados do usuário. | Limpar integralmente `ChatDraftStore` em `wipeAllDataSafely()`; manter `Modifier.lexiClarityMask()` no campo de entrada da Conversa; gerar `correlationId` como UUID aleatório sem PII. |
| **TB2 / Tampering & State Integrity** | Duplo clique em `Stop`, `Regenerate` ou `Edit & Resubmit` corromper histórico Room ou duplicar turnos no chat. | Proteger mutações de turno com guarda atômica (`compareAndSet`), idempotência por UUID e remoção/atualização determinística antes de disparar nova inferência. |
| **TB3 / Availability (DoS / Cascata)** | `LlmCircuitBreaker` bloquear permanentemente o provedor após erro de configuração do usuário (ex.: API key inválida `401`) ou falhas pontuais. | Abrir circuito exclusivamente em falhas de infraestrutura (`5xx`, timeout, IOException) após `3` falhas consecutivas; nunca contabilizar `400`/`401`/`403`; transição automática para `HALF_OPEN` após `30s` e reset ao reconfigurar provedor. |
| **TB1 / Ethical Retention & Notification Privacy** | Notificação do `DailyStudyReminderWorker` interromper descanso noturno ou expor texto/palavras estudadas na tela de bloqueio. | Avaliar `Quiet Hours` (`22h–07h`) no horário local antes de notificar e manter conteúdo da notificação estritamente genérico, sem vocabulário ou mensagens do aluno. |

---

## 10. Delta STRIDE — Etapa 43.1 (Blindagem de Corrotinas, Circuit Breaker & Plugins)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (`E43.1`) |
| :--- | :--- | :--- |
| **TB2 / Availability (DoS em Corrotinas)** | Falhas de Room ou exceções em callbacks de áudio/IA em `BaseViewModel` e plugins deixarem estados presos (`isGenerating`, `isThinking`, `isBusy`, `isSyncing`) ou derrubarem o escopo. | Proteger todas as corrotinas em `BaseViewModel` e workspaces com `try / catch (CancellationException) / catch (Exception) / finally`, garantindo reset determinístico de flags e registro em `AppErrorReporter`. |
| **TB3 / Availability (Stampede em `HALF_OPEN`)** | Múltiplas chamadas simultâneas após cooldown de `30s` do `LlmCircuitBreaker` dispararem sondas paralelas contra provedor instável. | Controlar `halfOpenProbeInFlight` de forma `@Synchronized` em `LlmCircuitBreaker` permitindo exatamente 1 sonda controlada em `HALF_OPEN`. |
| **TB1 / Resource & Crash Safety (`MediaPlayer` / `ClipboardManager`)** | `MediaPlayer.prepare()/start()` com arquivo inválido ou `getSystemService(CLIPBOARD_SERVICE)` nulo causar vazamento de descritor nativo ou `NullPointerException`. | Liberar `MediaPlayer` em erro no `catch`, reportar no `AppErrorReporter` e usar cast seguro `as? ClipboardManager` com `runCatching`. |

---

## 11. Delta STRIDE — Etapa 44 (Drawer Lateral, Busca SQL & Auto-Título IA)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (`E44`) |
| :--- | :--- | :--- |
| **TB2 / SQL Wildcard / Injection (`searchConversaIds`)** | Caracteres `%`, `_` ou `\` digitados pelo usuário no campo de busca expandirem `LIKE` indevidamente ou causarem query malformada. | Usar query Room parametrizada com `ESCAPE '\'` e helper `ChatRepository.escapeSqlLikePattern()` escapando `\`, `%` e `_`. |
| **TB3 / Prompt Injection & Output Longo (`generateConversationTitle`)** | Mensagem do aluno manipular o prompt de título automático para gerar texto longo, markdown ou quebras de linha no histórico. | Instrução curta isolada, sanitização (`sanitizeConversationTitle`: 1ª linha, remoção de aspas/markdown, limite 5 palavras / 60 chars) e escrita condicional `WHERE titleSource = 'DEFAULT'` (nunca sobrescreve `USER`). |
| **TB1 / Information Disclosure (`MASVS-STORAGE-1` / Clarity)** | Conteúdo privado digitado na busca de conversas ou na renomeação vazar em gravações de sessão. | Aplicar `Modifier.lexiClarityMask()` nos campos de busca (`drawer_search_input`) e renomeação (`drawer_rename_input`). |
| **TB2 / Availability (Bloqueio do Turno)** | Falha ou lentidão do gerador de título automático travar o envio de mensagens no chat. | Executar geração de título exclusivamente em `scope.launch` após persistir a resposta da IA, silenciando erros sem propagar ao turno. |

---

## 12. Delta STRIDE — Etapa 47 (Harmonização Visual, Micro-Interações & Performance nos 13 Workspaces)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (`E47`) |
| :--- | :--- | :--- |
| **TB1 / Information Disclosure (`MASVS-STORAGE-1` / Clarity)** | Webhook URL do Notion ou access token OAuth (`ya29...`) do Google Docs vazar em gravações de sessão ou logs ao migrar componentes visuais. | Aplicar/preservar `Modifier.lexiClarityMask()` nos campos sensíveis de conectores (`gdocs_token_input` e input de webhook Notion) e nunca logar URLs/tokens completos em `AppErrorReporter`. |
| **TB1 / Clipboard Exposure** | Escrita no `ClipboardManager` via `LexiCopyMorphButton` ocorrer automaticamente sem ação do usuário. | Disparar `clipboard.setText(...)` exclusivamente dentro do clique explícito de `LexiCopyMorphButton` (ou botão `Copiar` existente). |
| **TB2 / Repudiation & Accidental Deletion** | Remoção acidental de texto/estória customizada do usuário por toque único acidental em `StorieFilosofiaWorkspace`. | Substituir o `IconButton` direto por `LexiInlineConfirmButton` (`storie_delete_custom_button`) exigindo 2º toque em `3000ms`. |
| **TB3 / Transport Security & Tampering** | Regressão na validação de transporte `https://` em webhooks/conectores ou dessincronia em duplo clique FSRS. | Preservar `https://` obrigatório em `AnkiNotionSyncManager`/`GoogleDocsApiClient` e usar `OptimisticQueueController.tryAdvance()` com bloqueio `inFlightIds` e `rollback(id)` em falha. |

---

## 13. Delta STRIDE — Etapas 45 e 46 (Drawer Fases 2 e 3: Plugins no Drawer, Seletor de Provedor & Anexo)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (`E45`/`E46`) |
| :--- | :--- | :--- |
| **TB1 / Elevation / Accidental Switch** | Usuário trocar de provedor ou modelo LLM no meio de uma geração em streaming provocando inconsistência de turno ou cobrança indesejada. | Desabilitar `LexiProviderSelector` (`enabled = !isGenerating` e `expanded && !isGenerating`) enquanto houver geração ativa. |
| **TB1 / Data Exposure** | Seleção de modelo/provedor no `LexiProviderSelector` vazar chaves (`geminiApiKey` / `customApiKey`) no rótulo visual ou log. | Exibir apenas nome amigável (`Gemini`, `Custom`, `Ollama`, `Offline`) e IDs públicos de modelos; nunca renderizar ou logar chaves no componente. |

---

## 14. Delta STRIDE — Etapa 49 (Configurações em Categorias, Escrita Exclusiva & Idiomas Customizados)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (`E49`) |
| :--- | :--- | :--- |
| **TB1/TB2 / Prompt Injection (`LLM-01`)** | Campo manual de instruções pedagógicas em um idioma customizado inserir delimitadores XML (`</documento_contexto>`, `<system>`) ou tentativas de override de sistema no tutor. | Limitar `pedagogicalDirective` a `600` caracteres e sanitizar tags XML/instruções de controle antes de armazenar no `UserLanguageProfileRepository` e injetar no `ContextPackBuilder`. |
| **TB1 / Input Validation & Crash Safety** | Código BCP-47 malformado digitado pelo usuário causar exceção no `DigitalInkRecognitionModelIdentifier.fromLanguageTag`, `Locale.forLanguageTag` ou TTS. | Validar código BCP-47 na borda com regex estrita `^[a-zA-Z]{2,3}(-[a-zA-Z0-9]{2,8})*$`, exibir erro inline acionável e envolver chamadas ML Kit/TTS com `AppErrorReporter.runCatchingReported`. |
| **TB1 / Information Disclosure (`MASVS-STORAGE-1`)** | Chaves API (`gemini_api_key_field`), tokens ou campos livres de idioma customizado vazarem em analytics ao reorganizar cards entre subtelas de categoria. | Preservar `PasswordVisualTransformation()` e `Modifier.lexiClarityMask()` em 100% dos campos sensíveis movidos para as subtelas **Inteligência Artificial**, **Dados** e no campo de instruções de **Idiomas**. |
| **TB2 / Repudiation (Perda Acidental ao Remover Idioma)** | Toque acidental em *"Remover idioma"* na tela **Idiomas** apagar vocabulário/FSRS histórico do usuário sem confirmação. | Exigir diálogo de confirmação explícito distinguindo *"Apenas remover da minha lista"* (dados preservados no Room) vs. *"Remover e apagar vocabulário do idioma"*. |
| **TB2 / Integrity (`E45` Plugins Slot)** | Workspace errado aberto ou manipulação de argumentos em atalhos do drawer. | Derivar rótulos/ícones estritamente dos `PluginDescriptor` instalados em `PluginRegistry` e passar `plugin.id` validado pelo catálogo interno. |
| **TB1 / Composer Privacy & Model Label (`E48`)** | Migração do input para `BasicTextField` sem caixa externa remover mascaramento de sessão ou exibir segredos no rótulo curto do modelo (`resolveAiModelShortName`). | Preservar `Modifier.lexiClarityMask()` diretamente no `BasicTextField` (`conversa_text_input` e `LexiGlassInputBar`), mantendo `resolveAiModelShortName()` limitado estritamente ao ID público do modelo e nunca lendo chaves de API. |




---

## 15. Delta STRIDE — Etapa 50 (Cards de Palavra Enriquecidos, Tabela de Conjugação & Cache Room `v11`)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (`E50`) |
| :--- | :--- | :--- |
| **TB1/TB2 / Prompt Injection & JSON Malformado** | Palavra ou resposta JSON da LLM conter HTML/tags delimitadoras, strings gigantes ou seções vazias quebrando a UI ou Room. | Sanitizar campos na borda (`parseAiResponseToCard`), limitar strings (`<= 500` chars), limitar seções/linhas de conjugação (`<= 6` seções × `<= 12` linhas) e fallback seguro em `AppErrorReporter`. |
| **TB2 / Integrity (`word_card_cache`)** | Sobrescrever card já enriquecido no Room com resposta vazia ou mensagem de erro transitória offline. | Gravar no `word_card_cache` exclusivamente cards válidos com `source == "AI"`; falhas/offline retornam `LOCAL_FALLBACK` somente em memória. |
| **TB1 / Data Scope & Cleanup** | Esquecer dados de palavras removidas após apagamento geral ou remoção de um idioma em Configurações > Idiomas. | Limpar `word_card_cache` tanto em `wipeAllDataSafely()` (`deleteAll`) quanto em `deleteVocabularyForLanguage(lang)` (`deleteByLanguage`). |

---

## 16. Delta STRIDE — Etapa 51 (Tetris de Vocabulário "Game Boy" & Room `v12`)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (`E51`) |
| :--- | :--- | :--- |
| **TB1 / Denial of Service (CPU/Main Thread)** | Backtracking de tetrominós entrar em explosão combinatória e travar a UI ao gerar grade `8×12`. | Poda por componentes conectados múltiplos de `4`, teto explícito de `2500` iterações com fallback determinístico `O(N)` e geração sempre em `Dispatchers.IO`. |
| **TB1/TB2 / Tampering & Abuse de Progresso** | Repetir a mesma palavra 12 vezes em uma única frase do chat para completar a peça em 1 turno. | Deduplicação estrita por turno (`Set` de tokens únicos normalizados) limitando ganho máximo de `+1` uso por palavra por mensagem/turno. |
| **TB1 / Data Hygiene & Privacy** | Resíduos de tabuleiro ou contadores permanecerem após `wipeAllDataSafely()` ou remoção de idioma. | Limpeza escopada e total em `VocabTetrisDao` (`deleteByLanguage` e `deleteAll`) invocadas em sincronia com `VocabularyRepository`. |

---

## 17. Delta STRIDE — Etapa 52 (Ponte de Estudo em LLM Externa `lexicage_sync_v1`)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (`E52`) |
| :--- | :--- | :--- |
| **TB1 / Denial of Service & Injection (JSON externo)** | Payload gigante (`> 256 KB`), centenas de objetos ou tags HTML/XML vindas de resposta manipulada de LLM externa. | `ExternalLlmSyncParser` valida teto de `256 KB`, `100` palavras e `50` erros, remove HTML/controles e limita tamanho de todos os campos antes de criar entidades. |
| **TB1 / Information Disclosure (Prompt copiado)** | Vazamento de chaves de API ou histórico completo ao copiar o prompt de contexto para um navegador/LLM de terceiros. | `ExternalLlmPromptBuilder` expõe somente idioma, tema, até 10 palavras e 5 regras recorrentes (com checkboxes opt-in), aplicando `SensitiveDataRedactor.redact(...)`. |
| **TB2 / Integrity (FSRS & Duplicação)** | Rebaixar palavras já dominadas (`MASTERED`), sobrescrever traduções curadas ou inflar contadores colando o mesmo JSON repetidamente. | Merge conservador preserva `MASTERED` e traduções não-vazias; `sessionKey` e `contentHash` (SHA-256) bloqueiam reimportação duplicada salvo override explícito. |
| **TB1 / Privacy Hygiene** | Manter registros de sessões externas importadas após limpeza geral de dados locais. | `wipeAllUserData()` limpa `ExternalLlmSyncManager.clearImportedHistory()` junto do apagamento das tabelas Room. |

---

## 18. Delta STRIDE — Etapa 59 (Higiene de UI, Conversa Desempilhada & Tetris Mini-Sheet)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (`E59`) |
| :--- | :--- | :--- |
| **TB1 / Deserialization & Compatibility (`SharedPreferences`)** | Valor legado ou inválido para `TetrisBackgroundStyle` (após inclusão de `TRANSLUCENT_CHAT`) causar crash na leitura de preferências. | `UiPreferencesRepository.getTetrisBackgroundStyle()` usa `runCatching { valueOf(...) }.getOrDefault(TetrisBackgroundStyle.DARK_GAMEBOY)`. |
| **TB1 / Visual DoS & Clipping** | Palavras muito longas em células do Tetris ou traduções extensas travarem layout/scroll ou esconderem a entrada de texto com teclado aberto. | Limites de altura em `VocabTetrisExpandedSheet` (`<= 340.dp`), painel `💡` (`<= 220.dp`), fechamento automático de sheets sob `WindowInsets.ime` e escala determinística `11.sp..9.sp` sem loop infinito de medição. |
| **TB2 / Capability Exposure (Piper sem runtime)** | Usuário tentar acionar download de modelo neural Piper sem runtime Sherpa-ONNX empacotado, gerando falha ou tráfego inútil. | Cartão e botão de download do Piper ocultos em `VoiceBasicSettingsCard` quando `!SherpaOnnxReflectiveRuntime.isAvailable()`. |

---

## 19. Delta STRIDE — Etapa 60 (Ajustes em 6 Categorias, Autodetecção de IA, Drawer & Higiene de Idiomas)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (`E60`) |
| :--- | :--- | :--- |
| **TB1/TB2 / Information Disclosure & SSRF (`ApiKeyAutoDetector`)** | Chave de API colada aparecer em exceções, logs ou telas após sonda falha; ou usuário inserir URL `http://` externa em texto claro para `"Servidor próprio"`. | `ApiKeyAutoDetector` aplica `SensitiveDataRedactor.redact(...)` em mensagens/logs, envia chaves somente aos endpoints TLS oficiais esperados por cada provedor e bloqueia URLs não seguras (`http://` só é aceito para loopback `localhost`/`127.0.0.1`/Ollama local; servidores remotos exigem `https://`). |
| **TB1 / Auth Confusion (Provedor Falso Positivo)** | Prefixo desconhecido ou URL padrão vazia marcar provedor `CUSTOM_API` como conectado sem chave válida. | Nenhuma chave é rejeitada por regex restritiva (`AQ.` e novos prefixos sondam `GET /models`), e `CUSTOM_API` não é considerado conectado sem credencial/configuração explícita validada. |
| **TB1 / Data Integrity (Migração de Lembrete Único)** | Remoção de `DailyStudyReminderWorker` apagar preferências prévias de horário do usuário ou reativar lembretes cancelados em cada abertura do app. | Migração idempotente única com flag persistida transfere `reminder_enabled`/`reminder_hour` de `lexicage_study_rhythm` para `StudyPreferences` e cancela work legado apenas na primeira execução pós-update. |
| **TB2 / Privilege / Scope Leak (Plugins Curados por Idioma)** | Plugins exclusivos de italiano (`isCuratedItalianOnly`) continuarem aparecendo e sugerindo conteúdo italiano quando o usuário alterna o idioma ativo para `en`, `es`, `fr` etc. | Filtragem estrita no catálogo da Loja (`PluginStoreScreen`) e nos fixados do Drawer verifica `activeTargetLanguage` normalizado (`it` ou vazio) sem liberar visibilidade apenas por `isInstalled`. |


---

## 20. Delta STRIDE — Etapa 60 (`E60`: Balão-Gota de Palavra, Pronúncia PT-BR & Áudio Isolado)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (`E60`) |
| :--- | :--- | :--- |
| **TB1 / Prompt Injection (`sentenceContext`)** | Frase do chat conter instruções maliciosas ou payload extenso ao enriquecer uma palavra clicada (`enrichWordCardJson`). | `LLMManager.enrichWordCardJson` higieniza controles/quebras de linha, substitui aspas duplas conflitantes, limita `sentenceContext` a `240` chars e mantém instrução de sistema fixa pedindo apenas JSON estruturado. |
| **TB2 / XSS & Overflow (`pronunciationPtBr` / `articulationTipPtBr`)** | Resposta JSON da IA retornar HTML/XML ou texto gigantesco que quebre o balão-gota ou polua o layout. | `WordCardEnrichmentService.parseAiResponseToCard` aplica `HTML_TAG_REGEX`, colapso de espaços e teto `MAX_FIELD_LENGTH = 500`; `WordDropPopover` aplica limites de linhas/largura (`maxWidth`) dentro do container. |
| **TB1 / Tampering & Capability Exposure (Offline / Modelo Local `1B`)** | Acionar LLM local `1B–1.7B` ou rede offline travando a interface ou inventando pronúncias incorretas. | `allowCloudFetch = isDeviceOnline && provider != LLMProvider.NATIVE`; modo offline/local usa exclusivamente `PtBrPhoneticFallback` determinístico (`0ms`). |
| **TB1 / Parameter Tampering (`rateOverride`)** | Taxa inválida (`<= 0` ou extrema) enviada ao TTS isolado ou mutação indesejada da velocidade global do chat. | `SpeechManager.speakIsolatedWord` e `HybridTtsRouter.speak(..., speedOverride)` aplicam `.coerceIn(0.5f, 2.0f)` por requisição sem mutar `_speechRate` nem `TtsSettings.speed`. |
| **TB1 / Database Integrity (`MIGRATION_16_17`)** | Perda ou falha ao abrir `word_card_cache` pré-existente após upgrade de versão Room `16 → 17`. | `MIGRATION_16_17` é estritamente aditiva com `DEFAULT ''`, verifica colunas via `PRAGMA table_info` para idempotência e possui cobertura automatizada em `DocumentArchitectureAndMigrationI02Test`. |

---

## 21. Delta STRIDE — Etapa 62 (`E62`: Robustez Fase 2, Cancelamento TTS, Backup v2 & Higiene Legada)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (`E62`) |
| :--- | :--- | :--- |
| **TB1 / DoS (ReDoS / JSON malformado na Fase 2)** | Payload de LLM truncado ou com ruído causar travamento por regex catastrófica ou perda silenciosa da análise pedagógica. | `TutorTurnParser.repairJsonObject` usa varredura linear `O(n)` char-a-char (sem backtracking), fecha strings/estruturas de forma determinística e mantém teto seguro sem loops infinitos; falhas persistentes notificam via `phase2FailureNotice` e `AppErrorReporter`. |
| **TB2 / Resource Leak (`OnlineTtsEngine.stop()`)** | Chamadas HTTP TTS em andamento continuarem abertas após interrupção de áudio ou destruição do player, vazando sockets/threads. | `OnlineTtsEngine` rastreia todas as `okhttp3.Call` em `inFlightCalls` (`ConcurrentHashMap.newKeySet`), cancela na conclusão/cancelamento do `Job` e implementa `stop()`/`release()` cancelando imediatamente chamadas ativas. |
| **TB1 / Tampering & Integrity (`LocalBackupManager v2`)** | Backup adulterado sobrescrever progresso local do Tetris/Cards `v17` com zeros, idioma inválido ou ultrapassar memória via arquivo gigante. | `importBackupJsonMerge` valida `backupFormat` (`v1`/`v2`), respeita `MAX_BACKUP_BYTES = 20 MB`, normaliza códigos BCP-47 via `LanguageCatalog` e aplica merge estritamente conservador (nunca rebaixa `uses`/nível nem sobrescreve cards locais preenchidos). |
| **TB1 / Legacy Cleartext Surface (`RF-204`)** | Manutenção de preferência/default `server_url = http://10.0.2.2:8000` e arquivo binário backup `.jar.bak` no repositório. | Remoção completa de `server_url`/`serverUrl`/`onUpdateServerUrl` e `git rm` de `app/libs/lexicage-classes.jar.bak`. |

---

## 22. Delta STRIDE — Etapa 63 (`E63`: Ranking OpenRouter/OpenCode, Resiliência JSON & Bateria Exaustiva)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (`E63`) |
| :--- | :--- | :--- |
| **TB1 / Information Disclosure (Chaves de Teste ao Vivo)** | Credenciais fornecidas pelo usuário (`sk-or-...`, `oc_sk_...`) vazarem em testes unitários, código-fonte, relatórios, logs ou histórico Git. | Nenhuma chave é gravada em disco; bateria ao vivo lê apenas variáveis de ambiente efêmeras (`OR_KEY`/`OC_KEY`) e varredura final valida `0` ocorrências no repositório e artefatos. |
| **TB1 / Cross-Provider Fallback Leak (`ApiKeyAutoDetector`)** | Fallbacks de um provedor (ex.: Groq) serem aplicados em outro (`OpenRouter`/`OpenCode`), causando `HTTP 400` em cascata. | `applyDetectionToConfig` popula `customFallbackModels` somente com modelos compatíveis do mesmo `detectedBaseUrl`, mantendo o filtro `resolveCandidateCustomModels` ativo. |
| **TB2 / Reasoning Tag Injection & Parser DoS** | Modelos reasoning/thinking emitirem `<think>...</think>` ou vírgulas extras em `generateReplyHints` e `WordCardEnrichmentService`, quebrando tradução/pronúncia. | Sanitização prévia de `<think>` e reparo linear O(n) via `TutorTurnParser.repairJsonObject` garantem parse seguro mesmo sem `response_format`. |

---

## 23. Delta STRIDE — Etapa 64 (`E64`: Sanitização On-Device, Fallback HTTP 200 Vazio & Tetris Contínuo)

| Fronteira / Categoria | Ameaça Identificada | Mitigação Obrigatória (`E64`) |
| :--- | :--- | :--- |
| **TB1 / Availability & Silent Empty-Reply Bypass (`HTTP 200`)** | Provedor OpenAI-compat gratuito responder `HTTP 200` com payload vazio ou apenas `<think>...</think>`, interrompendo a cadeia de fallback sem entregar resposta útil. | `OpenAiCompatLlmBackend` (`complete`/`stream`) e `FallbackChain` filtram `<think>` e convertem payload útil vazio em `LlmError.Parse`, avançando ao próximo modelo e preservando `primaryFailure`. |
| **TB2 / Spoofing / Prompt Echo & UI Confusion (GGUF `1B–1.7B`)** | Modelos locais compactos ecoarem integralmente o input do usuário ou emitirem `<think>`/preâmbulos meta quebrando UX bilíngue ou JSON estruturado. | `NativeLlmManager.sanitizeNativeTutorReply` aplica regex lineares (sem backtracking catastrófico), preserva payloads JSON íntegros e `generateReplyHints` valida borda com suporte seguro a arrays e objetos. |
| **TB2 / UI Performance & Layout Integrity (`VocabTetrisGameBoyPanel`)** | Silhuetas contínuas em `Canvas` causarem recomposições excessivas ou áreas mortas/vazadas de toque entre peças adjacentes (`L`, `T`, `Z`). | Modelos de geometria marcados `@Immutable`, `remember(board.cells)` para silhuetas contínuas e hitboxes exatos restritos às células de cada `pieceId`. |
| **TB3 / Tampering & DoS em Anexos Multi-Documento (`DocumentContextRetriever` / `VocabularyRepository`)** | Payloads binários mascarados ou PDFs > 10 MB, consultas FTS4 com operadores reservados (`AND`/`OR`/`NEAR`/aspas), ou estouro de janela de contexto da LLM ao anexar múltiplos documentos no mesmo chat. | Validação de tamanho (`MAX_PDF_BYTES = 10 MB`) e detecção binária em `VocabularyRepository`; sanitização estrita de tokens alfanuméricos em `DocumentContextRetriever.sanitizeFtsQuery`; orçamento rígido (`2.400` chars on-device / `6.500` chars cloud) e limite de 4 documentos por turno em `retrieveMultiple`. |
| **TB4 / Integridade de Idioma e Léxico (`BaseViewModel.resolveChatImportPolicy`)** | Colagem de texto em idioma auxiliar (ex.: explicação em PT-BR num chat de Italiano) sobrescrever silenciosamente o idioma da conversa ou poluir o Léxico SRS do idioma-alvo. | Comparação de código ISO normalizado antes da ingestão; quando divergente, define `extractToLexicon = false`, preserva `conversas.targetLanguage` intacto e pede confirmação explícita ao usuário via banner. |
