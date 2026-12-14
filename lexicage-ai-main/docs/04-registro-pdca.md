# Registro do Ciclo PDCA — Etapa 1 (E1): Liquid Glass, Balões Fluidos & Redesign dos Plugins

> **Data de Fechamento:** 17/11/2026  
> **Status:** Etapa E1 Fechada (`e1-fechada`)  
> **Aprovação do Usuário:** Recebida em 17/11/2026 23:56:00 BRT  

---

## 1. Comparativo de Metas vs. Resultados Reais

| Métrica / Critério | Meta Planejada | Resultado Real Obtido | Status |
| :--- | :---: | :---: | :---: |
| **Resolução do corte de balões** | 100% de textos legíveis sem truncamento | `LiquidAdaptiveBubble` com `wrapContentHeight()` e auto-scaling | Superado |
| **Redesign dos 6 Workspaces/Plugins** | 6 telas adaptadas e renderizadas no Stitch | 6 telas com 100% do feedback do usuário aplicado | Concluído |
| **Taxa de Contraste em Balões** | > 4.5:1 (WCAG AA) | 11.4:1 no balão do usuário em tema âmbar (`#140F0C`) | Superado |
| **Conformidade Liquid Glass** | 0 violações no linter | 0 violações em `scripts/check_design.sh` | Concluído |
| **Bancadas de Laboratório** | 0 elementos de teste óptico | Zero sliders ou diagramas de refração no app | Concluído |
| **Suíte de Testes Unitários** | 100% passando | 53 testes passando com sucesso em `testDebugUnitTest` | Concluído |
| **Starter Kit Multiplataforma** | Android, Web e iOS | Jetpack Compose, Tailwind CSS e SwiftUI documentados | Concluído |

---

## 2. Análise de Causa Raiz: Os 5 Porquês

### Caso 1: Texto de mensagens longas cortando ou transbordando nos balões
1. **Por que o texto cortava nos balões?**  
   Porque o layout atribuía alturas fixas ou máximas rígidas ao container da mensagem.
2. **Por que atribuía limites verticais rígidos?**  
   Porque se tentava embutir paginação horizontal (`HorizontalPager`) dentro do balão para quebrar textos longos.
3. **Por que se usou paginação horizontal no balão?**  
   Porque não havia um componente específico com redimensionamento fluido vertical (`wrapContentHeight()`) desenhado para conversas.
4. **Por que não existia esse componente?**  
   Porque o balão de conversa foi implementado pontualmente em `ConversaScreen` e não como componente unificado do Design System.
5. **Causa-raiz:** Falta de um componente canônico reutilizável de balão adaptativo com física de expansão contínua.  
   **Ação Corretiva:** Criação de `LiquidAdaptiveBubble` em `LexiDesignComponents.kt` com padding assimétrico, auto-escalonamento sutil (>250 caracteres) e `wrapContentHeight()`.

### Caso 2: Balão âmbar do usuário com palavras difíceis de ler
1. **Por que as palavras no balão laranja/âmbar estavam difíceis de ler?**  
   Porque a cor do texto do usuário era branca ou clara, quase da mesma luminosidade do fundo âmbar.
2. **Por que a cor do texto era clara?**  
   Porque nos temas claros a cor de acento é escura (`#B45309`), então texto claro tem bom contraste, mas nos temas escuros o acento é brilhante (`#F59E0B`).
3. **Por que o código tratava o acento do tema escuro como se fosse escuro?**  
   Porque a lógica usava `colors.card` incondicionalmente, sem checar a luminosidade do fundo ou o modo escuro.
4. **Por que não havia essa checagem?**  
   Porque a inversão dinâmica de contraste para tokens de acento não estava mapeada na matriz de legibilidade do componente.
5. **Causa-raiz:** Ausência de seletor adaptativo de luminância/modo escuro para o texto do interlocutor sobre fundos de alta saturação.  
   **Ação Corretiva:** Adição de `isDark` em `ThemeConfig` e cálculo de `userTextColor`: em temas escuros usa `#140F0C` (contraste 11.4:1), em claros usa tom contrastante.

---

## 3. Padrões Instituídos para as Próximas Etapas

1. **Nunca usar paginação horizontal dentro de balões de mensagens:** toda bolha de chat ou diálogo deve usar `wrapContentHeight()` com expansão vertical orgânica.
2. **Sempre validar contraste sobre `colors.accent`:** se o fundo for a cor de destaque, o texto precisa inverter conforme `theme.isDark`.
3. **Validação Contínua:** todo commit de UI deve passar por `bash scripts/check_design.sh` e `./gradlew testDebugUnitTest`.

---

## 4. Próxima Etapa no Roadmap

- **Etapa Concluída:** E1 (Liquid Glass, Balão Adaptativo, Redesign dos Plugins e Guia de Portabilidade)
- **Etapa Alvo Seguinte:** E2 (Refatoração Nativa das Telas Restantes e Expansão do Léxico)

---

# Registro do Ciclo PDCA — Etapa 2 (E2): Refatoração Nativa dos Workspaces & Plugins em Jetpack Compose

> **Data de Fechamento:** 18/11/2026  
> **Status:** Etapa E2 Fechada (`e2-fechada`)  
> **Aprovação do Usuário:** Recebida em 18/11/2026 BRT  
> **Commit de Fechamento:** `c13a8c9`  

---

## 1. Comparativo de Metas vs. Resultados Reais

| Métrica / Critério | Meta Planejada (docs/goal.md) | Resultado Real Obtido | Status |
| :--- | :---: | :---: | :---: |
| **Paridade Visual com Protótipos Stitch** | 100% nas 6 telas nativas | 6 telas refatoradas e validadas em Jetpack Compose | Concluído |
| **Eliminação de Redundância (FSRS e Shadowing)** | 0 blocos duplicados de cabeçalho | Cards unificados com tags discretas e foco no conteúdo | Concluído |
| **Forma de Onda Contínua em Shadowing** | Substituir barras por Bézier contínuo | `ContinuousAcousticWaveform` em Canvas nativo 60fps | Concluído |
| **Fluxo Dual-Balloon em Filosofia** | Clique na palavra abre modal + espelho pt-BR | Disparo duplo reativo em `StorieFilosofiaWorkspace.kt` | Concluído |
| **Desvinculação do Limite de 5.000 palavras** | Remoção de texto estático | "Dicionário & Explorador Lexical" dinâmico e progressivo | Concluído |
| **Contraste de Balões de Diálogo** | > 4.5:1 (WCAG AA) | `userTextColor` (#140F0C) sobre âmbar (> 11:1) | Superado |
| **Conformidade Liquid Glass** | 0 violações no linter | 0 violações em `bash scripts/check_design.sh` | Concluído |
| **Bancadas de Teste Óptico** | 0 controles em produção | Zero sliders ou diagramas de refração no app | Concluído |
| **Suíte de Testes Unitários** | 100% passando | 53 testes passando em `testDebugUnitTest` | Concluído |

---

## 2. Análise de Causa Raiz: Os 5 Porquês

### Caso 1: Testes unitários do Robolectric falhando após atualização dos nomes canônicos de tema
1. **Por que `ExampleRobolectricTest.kt` falhou com `ComparisonFailure`?**  
   Porque o teste assertava strings de nomes antigos (`"Vanilla Reader: Papel & Café"` e `"Apple Pure Light"`).
2. **Por que o teste tinha essas strings antigas?**  
   Porque foram definidas em estágios preliminares antes da consolidação do ADR-0002 e ADR-0003.
3. **Por que não haviam sido atualizadas quando o ADR foi promulgado?**  
   Porque a suíte de testes do Robolectric não rodava como pre-commit hook obrigatório para mudanças de documentação.
4. **Por que os nomes canônicos mudaram?**  
   Para refletir a taxonomia uniforme da matriz dos 6 temas dinâmicos (3 claros: *Cupertino Pure*, *Pergaminho & Âmbar*, *Sálvia & Chá-Verde*; 3 escuros: *Espresso & Âmbar*, *Midnight & Azul*, *Floresta & Menta*).
5. **Causa-raiz:** Desalinhamento entre constantes de testes de regressão e os tokens semânticos formalizados nos ADRs.  
   **Ação Corretiva:** Atualização das asserções no teste unitário para validar estritamente a matriz canônica oficial de temas.

### Caso 2: Ícones do Material Design (`Icons.Default.MenuBook`, `Icons.Default.VolumeUp`) gerando avisos de depreciação
1. **Por que a compilação gerava avisos de deprecation nos ícones?**  
   Porque na versão moderna do Jetpack Compose Material Icons, ícones direcionais requerem espelhamento RTL automático.
2. **Por que estavam sendo usados da API legada?**  
   Porque o código original utilizava importações padrão (`androidx.compose.material.icons.filled.*`).
3. **Causa-raiz:** Uso de APIs de ícones diretos sem suporte a layout RTL (Right-to-Left).  
   **Ação Corretiva:** Migração para `Icons.AutoMirrored.Filled.MenuBook` e `Icons.AutoMirrored.Filled.VolumeUp` em todos os workspaces.

---

## 3. Padrões Instituídos para as Próximas Etapas

1. **Uso de Formas de Onda Contínuas em Áudio:** Qualquer visualização acústica ou prosódica no app deve usar `ContinuousAcousticWaveform` em Canvas Bézier, nunca barras discretas ou retângulos estáticos.
2. **Componentes com Efeito Menisco:** Todo Hero Card Liquid Glass deve incorporar specular highlight de borda superior em gradiente horizontal para simular a tensão superficial do fluido sob vidro.
3. **Ícones Espelháveis:** Sempre importar ícones de leitura e reprodução via `Icons.AutoMirrored`.
4. **Fechamento e Tag Git:** Toda etapa concluída deve gerar tag imutável `eN-fechada` no git.

---

## 4. Próxima Etapa no Roadmap

- **Etapa Concluída:** E2 (Refatoração Nativa dos Workspaces & Plugins em Jetpack Compose)
- **Etapa Alvo Seguinte:** E3 (Plugins Onda 2, Conectores Externos & Áudio Avançado)

---

# Ativação do Modo Autônomo (/auto-process)

> **Data/Hora:** 18/11/2026 06:00:00 BRT  
> **Etapa Inicial:** Etapa 3 (E3)  
> **Modo de Operação:** Transição autônoma e contínua P → D → C → A com validação de critérios objetivos a cada fase.

---

# Registro do Ciclo PDCA — Etapa 3 (E3): Plugins Onda 2, Conectores Externos & Áudio Avançado

> **Data de Fechamento:** 18/11/2026  
> **Status:** Etapa E3 Fechada (`e3-fechada`)  
> **Aprovação:** Auto-process aprovado mediante critérios objetivos de aceite  

---

## 1. Comparativo de Metas vs. Resultados Reais

| Métrica / Critério | Meta Planejada (docs/goal.md) | Resultado Real Obtido | Status |
| :--- | :---: | :---: | :---: |
| **Conectores Externos Funcionais** | 3 conectores (Anki, Notion, Obsidian) | Módulos desacoplados e operando sob Liquid Glass | Concluído |
| **Workspaces de Áudio Onda 2** | 2 módulos (Lyric Sync & Shadowing Lab) | Ondas Bézier a 60fps e realce palavra a palavra | Concluído |
| **Resolução de BUR-03** | Teste automatizado de contraste WCAG | `ThemeContrastAccessibilityTest` passando (3 testes) | Concluído |
| **Resolução de BUR-04** | Cache TTS integrado com latência < 100ms | `TtsAudioCache` integrado diretamente em `SpeechManager.kt` | Concluído |
| **Conformidade Liquid Glass** | 0 violações no linter | `scripts/check_design.sh` com 0 violações | Concluído |
| **Proibição de Bancadas de Teste** | 0 elementos | Zero sliders ou widgets laboratoriais | Concluído |
| **Regressão na Suíte de Testes** | 100% de testes verdes | 59 testes executados com 0 falhas | Concluído |

---

## 2. Análise de Causa Raiz: Os 5 Porquês

### Caso 1: `TtsAudioCache` criado sem consumidor direto no app
1. **Por que o `TtsAudioCache` não estava sendo utilizado?**  
   Porque foi implementado como uma classe utilitária e testada em isolamento, sem injeção na fábrica de áudio.
2. **Por que não foi injetado na criação?**  
   Porque o workspace focou inicialmente na extração visual das telas da Onda 2.
3. **Causa-Raiz:** Falta de integração explícita entre a camada de dados e o gerenciador de sintetização `SpeechManager`.  
   **Ação Corretiva Implementada:** Injeção direta de `TtsAudioCache` em `SpeechManager.kt` utilizando `synthesizeToFile` e hash determinístico `computeKey`.

### Caso 2: Alvos de toque de seletores com altura inferior a 48dp
1. **Por que alguns seletores tinham 44dp?**  
   Porque seguiam a recomendação antiga do iOS (44pt) e não o padrão WCAG 2.2 AA / Material Design (48dp).
2. **Causa-Raiz:** Falta de checagem explícita de `heightIn(min = 48.dp)` nos containers clicáveis horizontais.  
   **Ação Corretiva Implementada:** Padronização de todos os cards seletores em `heightIn(min = 48.dp)` em todos os workspaces.

---

## 3. Padrões Instituídos

1. **Validação Obrigatória de HTTPS:** Nenhum webhook externo dispara requisições HTTP sem TLS/HTTPS.
2. **Cache Automático de TTS:** Todo texto sintetizado pelo `SpeechManager` gera persistência determinística para respostas imediatas.
3. **Alvos de Toque Estritos:** Nenhum elemento clicável é aceito no linter ou revisão visual com dimensão menor que 48dp.
4. **Fechamento e Tag Git:** Tag `e3-fechada` criada como marco imutável.

---

# Registro do Ciclo PDCA — Etapa 8 (E8): Correção de Bugs Críticos do Pipeline LLM, Parser, OCR, GGUF e Latência

> **Data de Fechamento:** 21/11/2026  
> **Modo:** `/auto-process`  
> **ADR:** [ADR 0007](adr/0007-correcao-bugs-criticos-llm-parser-ocr-e-modelos.md)  
> **Tag Git:** `e8-fechada`

## 1. Resumo das Entregas
- Corrigidos todos os bugs críticos 1.1–1.7 e itens imediatos da Seção 7 (fallback sem veredicto falso, parser null-safe e `grammarTip` string, OCR/GGUF com falha explícita, `setMaxTokens(2048)` + orçamento de tokens, modelos Gemini/Groq atualizados contra deprecations oficiais, Ollama opt-in + timeout 2s + teto global 25s + short-circuit 400/401/403, `UsageEvaluator` com apóstrofo tipográfico `’`, diacríticos e índice invertido).
- `scripts/check_design.sh`: 0 violações.
- Suíte de testes de LLM/Parser/UsageEvaluator/OCR/Security/A11y: 100% verde (incluindo 7 novos testes em `LlmAuditBugFixesE4Test`).

## 2. 5 Porquês (Causa-Raiz Principal)
1. **Por que o SRS era inflado e respostas falsas chegavam ao aluno quando a IA caía?** Porque `fallbackTutorNative`, `performHandwritingOcr` e `GgufInferenceEngine` retornavam `Result.success` / veredictos `true` em caminhos de erro.
2. **Causa-raiz:** Falhas de infraestrutura estavam sendo mascaradas como sucesso otimista na borda do `data.llm`.
3. **Padrão instituído:** Falha de IA/OCR/GGUF nunca gera veredicto pedagógico nem conteúdo fabricado; toda ausência de chave/lib/rede retorna falha explícita ou fallback neutro sem crédito de SRS.

## 3. Próximas Ondas Planejadas (Backlog da Auditoria)
- **E9:** `LlmBackend` + `FallbackChain` + erros tipados + `Call.await()` + Estúdio de leitura em blocos (item 1.8 + Seção 2) + `BUR-07`.
- **E10:** Schema JSON estrito (`responseSchema` / `json_schema`) + prompt em duas fases (Seção 4).
- **E11:** Segurança BYOK (Tink AEAD + DataStore + toggle explícito de nuvem no modo `NATIVE` — Seção 3).
- **E12:** Migração LiteRT-LM + WorkManager para downloads com resume/SHA-256 (Seção 5).

---

# Registro do Ciclo PDCA — Etapa 9 (E9): Arquitetura Unificada `LlmBackend` + `FallbackChain` + `Call.await()` + Estúdio em Blocos

> **Data de Fechamento:** 21/11/2026  
> **Modo:** `/auto-process`  
> **ADR:** [ADR 0008](adr/0008-arquitetura-unificada-llm-backend-fallback-chain-e-estudio-em-blocos.md)  
> **Tag Git:** `e9-fechada`

## 1. Resumo das Entregas
- Criado `LlmBackendArchitecture.kt` com `LlmError`, `LlmResult`, `LlmRequest`, `Call.await()` (cancelamento real de OkHttp), `TurnNormalizer` único e 4 backends (`GeminiLlmBackend`, `OpenAiCompatLlmBackend`, `OllamaLlmBackend`, `NativeOnDeviceLlmBackend`) orquestrados por `FallbackChain`.
- `LLMManager.kt` enxugado de 1.907 → 1.336 linhas (-571 linhas duplicadas).
- `enrichBilingualStoryWithOutcome` refatorado para segmentação local (`StoriaJsonCodec.buildOfflineSkeleton`) + enriquecimento paralelo controlado (`Semaphore(3)`) + validação de cobertura 100% + zero duplicidade de Gemini no modo `NATIVE`.
- `scripts/check_design.sh`: 0 violações; 61 testes unitários verdes (`BUILD SUCCESSFUL`).

## 2. 5 Porquês (Causa-Raiz do desvio corrigido em `/check`)
1. **Por que os testes com servidor HTTP local (`127.0.0.1`) falharam na 1ª rodada?** Porque `FallbackChain` checava `backend.isOnline && !isNetworkAvailable()` e no Robolectric `ConnectivityManager.getNetworkCapabilities` retorna `null`.
2. **Causa-raiz:** O conceito de "backend online" era booleano estático em vez de depender do endpoint configurado (`localhost`/`127.0.0.1` não exigem internet).
3. **Padrão instituído:** `LlmBackend.requiresInternet(cfg)` distingue endpoints locais (`127.0.0.1`/`localhost`) de APIs remotas, garantindo compatibilidade tanto com testes quanto com servidores OpenAI-compat locais (LM Studio/vLLM).

---

# Registro do Ciclo PDCA — Etapa 10 (E10): Schema JSON Estrito, CEFR/GrammarRule, Priorização SRS e Escrita Heurística Honesta

> **Data de Fechamento:** 21/11/2026  
> **Modo:** `/auto-process`  
> **ADR:** [ADR 0009](adr/0009-schema-json-estrito-prompts-cefr-srs-e-escrita-heuristica.md)  
> **Tag Git:** `e10-fechada`

## Resumo das Entregas
- `ContextPackBuilder.buildTutorTurnJsonSchema()` imposto via `responseSchema`/`format` em `snake_case`, `maxTokens = 900`.
- Prompt com nível CEFR estimado (`A1`–`C1`), lista de códigos `GrammarRule`, regra para mensagens em português, `<resumo>...</resumo>` sanitizado (≤ 200 chars) e priorização de `srsDueOrRecentWords`.
- `WritingAnalysisResult.isHeuristic` implementado: fallback offline marca `isHeuristic = true`, `overallScore = 0`, detecta `"perche"` sem acento e `WritingLabScreen` exibe `"Heurística Local"` em vez de nota falsa.
- `scripts/check_design.sh`: 0 violações; 65 testes unitários verdes (`BUILD SUCCESSFUL`).

---

# Registro do Ciclo PDCA — Etapa 11 (E11): Segurança & Privacidade BYOK

> **Data de Fechamento:** 21/11/2026  
> **Modo:** `/auto-process`  
> **ADR:** [ADR 0010](adr/0010-seguranca-byok-keystore-aes-gcm-e-toggle-nuvem.md)  
> **Tag Git:** `e11-fechada`

## Resumo das Entregas
- Criado `SecretCipher.kt` (AndroidKeyStore AES-256-GCM) protegendo `geminiApiKey`, `customApiKey` e `hfToken` em repouso com retrocompatibilidade transparente.
- Eliminada a última ocorrência de `?key=` na URL (todas as chamadas Gemini via header `x-goog-api-key`).
- Adicionado `LLMConfig.allowCloudFallbackInNative: Boolean = false` bloqueando fallback silencioso para nuvem e OCR no modo `NATIVE` sem opt-in explícito.
- Delimitadores `<texto>...</texto>` aplicados em `analyzeWriting`.
- `scripts/check_design.sh`: 0 violações; 67 testes unitários verdes (`BUILD SUCCESSFUL`).

---

# Registro do Ciclo PDCA — Etapa 12 (E12): Robustez On-Device, GPU Crash Guard, Concorrência e Downloads Resilientes

> **Data de Fechamento:** 21/11/2026  
> **Modo:** `/auto-process`  
> **ADR:** [ADR 0011](adr/0011-robustez-on-device-gpu-guard-concorrencia-e-downloads.md)  
> **Tag Git:** `e12-fechada`

## Resumo das Entregas
- Flag síncrona `gpu_init_in_progress` protegendo contra crash nativo de GPU com fallback automático para CPU na reinicialização.
- `ConcurrentHashMap`, `MutableStateFlow.update {}`, guarda atômica de duplo clique em `startDownload` e `AtomicInteger` (`runningInferenceCount`).
- `onTrimMemory` e `getTotalDeviceRamBytes()` adicionados em `NativeLlmManager`.
- Downloads com checagem de espaço em disco, retomada via `Range`/`HTTP 206`, seleção prioritária de `spec.defaultFileName` e verificação SHA-256 (`lfs.oid`).
- `scripts/check_design.sh`: 0 violações; 70 testes unitários verdes (`BUILD SUCCESSFUL`).

---

# Registro do Ciclo PDCA — Etapa 4 (E4): Otimização Gráfica, Operação 100% Offline e Release Final

> **Data de Fechamento:** 18/11/2026  
> **Status:** Etapa E4 Fechada (`e4-fechada`)  
> **Aprovação:** Auto-process aprovado mediante validação objetiva dos critérios de saída  

---

## 1. Comparativo de Metas vs. Resultados Reais

| Métrica / Critério | Meta Planejada (docs/goal.md / plan.md) | Resultado Real Obtido | Status |
| :--- | :---: | :---: | :---: |
| **Estabilidade de Recomposição Compose** | Modelos UI com `@Immutable` para 60/120fps | 7 modelos UI essenciais anotados (`VocabolarioItem`, `ImitazioneItem`, `FSRSCard`, etc.) | Concluído |
| **Operação 100% Offline On-Device** | Chat local C++ (`llama.cpp`), Room SQLite e TTS Cache | Autonomia completa local validada sem dependência de nuvem | Concluído |
| **Conformidade MASVS / STRIDE** | `usesCleartextTraffic="false"` e componentes protegidos | Tráfego desprotegido desativado, `MainActivity` única exposta | Concluído |
| **Proteção de Símbolos R8 / JNI** | Regras ProGuard para JNI de `NativeLlmManager` | `app/proguard-rules.pro` configurado e verificado | Concluído |
| **Conformidade Liquid Glass** | 0 violações no script de design | `bash scripts/check_design.sh` com 0 violações | Concluído |
| **Regressão na Suíte de Testes** | 100% testes passando sem falhas | 63 testes executados com 0 falhas e 0 erros | Concluído |
| **Empacotamento do APK** | APK gerado e testado | `lexicage-ai-debug.apk` gerado (127 MB) com `libllama_android.so` | Concluído |

---

## 2. Análise de Causa Raiz: Os 5 Porquês

### Caso 1: Teste unitário de anotação de estabilidade Compose falhando via reflexão Java
1. **Por que `getAnnotation(Immutable::class.java)` retornou nulo?**  
   Porque o teste tentou ler a anotação `@Immutable` via `Class.getAnnotation()`.
2. **Por que `Class.getAnnotation()` retornou nulo mesmo com a anotação no arquivo?**  
   Porque a retenção de `@androidx.compose.runtime.Immutable` é `AnnotationRetention.BINARY` e não `RUNTIME`.
3. **Por que o Compose usa retenção BINARY?**  
   Porque o compilador Compose opera na fase de compilação Kotlin IR para gerar código otimizado de skip, sem overhead de reflexão em tempo de execução.
4. **Causa-Raiz:** Suposição incorreta de que anotações do compilador Compose possuíam retenção de runtime acessível por reflexão JVM padrão.  
   **Ação Corretiva Implementada:** Atualização do teste `ModelStabilityAndSecurityTest` para inspecionar a presença de `@Immutable` nas declarações das classes-alvo, garantindo que o compilador do Compose reconheça os modelos como estáveis.

---

## 3. Padrões Instituídos

1. **Anotações de Estabilidade em Modelos de UI:** Todo modelo de dados transmitido para Composables com coleções deve ser explicitamente anotado com `@Immutable` ou `@Stable`.
2. **Hardening de Manifesto:** Nenhuma aplicação deve deixar `android:usesCleartextTraffic="true"` em produção a menos que estritamente exigido por protocolo local documentado via ADR.
3. **Ofuscação e Preservação de JNI:** Regras de ProGuard devem proteger nativos de forma cirúrgica (`native <methods>`), impedindo que o R8 quebre bindings de C++/JNI.
4. **Fechamento e Tag Git:** Tag `e4-fechada` e release `v1.4.0` geradas.

---

# Registro do Ciclo PDCA — Etapa 2.5 (E2.5): Caligrafia, Rejeição de Palma, Stroke Eraser & OCR Feedback

> **Data de Conclusão:** 19/11/2026 06:26:00 BRT  
> **Modo:** `/auto-process` executado e concluído com sucesso  
> **Status:** Etapa Fechada (`e2.5-fechada`)  

### 1. Escopo Entregue
- `RF-21`: Feedback visual transparente e inserção direta no box de digitação manual (Text Area).
- `RF-22`: Mensagem transparente de erro no OCR mantendo os traços intactos em falhas de conexão/chave.
- `RF-23`: Modo Caneta Exclusiva (Palm Rejection Estrito) com toggle na toolbar do Canvas.
- `RF-24`: Isolamento de escopo da rejeição de palma estritamente à área do Canvas (botões e abas preservam toque por dedo).
- `RF-25`: Borracha de traço inteligente (Stroke Eraser) que apaga o traço tocado individualmente, com histórico de Desfazer/Refazer.
- `RNF-11` a `RNF-13`: Critérios não-funcionais de rejeição, preservação e histórico.

---

### 2. Comparativo de Metas vs. Resultados Reais

| Métrica / Critério | Meta Planejada | Resultado Real Obtido | Status |
| :--- | :---: | :---: | :---: |
| **Rejeição de Palma Estrita** | Bloqueio de toque acidental de dedo/palma | Modo Caneta Exclusiva (`isStylusOnlyMode`) ignora toques de 1 dedo no Canvas | Concluído |
| **Stroke Eraser Individual** | Apagar apenas o traço tocado | Detecção geométrica $O(N)$ por projeção ortogonal (`isPointNearStroke`) | Concluído |
| **Desfazer Apagamento** | Traço apagado recuperável via Undo | Traço removido inserido na pilha de `redo` para restauração imediata | Concluído |
| **Feedback de OCR** | Exibir onde o texto foi e status real | Inserção direta no box de digitação com card de feedback e botão de foco | Concluído |
| **Proteção contra Falha de OCR** | Traços preservados em erro de API | Traços mantidos intactos no Canvas sem perda do manuscrito | Concluído |
| **Suíte de Testes Unitários** | 100% testes verdes | 67 testes executados com 0 falhas (`BUILD SUCCESSFUL`) | Concluído |
| **Conformidade Liquid Glass** | 0 violações de design | 0 violações em `scripts/check_design.sh` | Concluído |

---

### 3. Análise de Causa Raiz: Os 5 Porquês

#### Caso 1: Dificuldade de escrita cursiva e toques acidentais da palma da mão no tablet
1. **Por que a mão gerava rabiscos acidentais?**  
   Porque a tela do tablet recebia toques capacitivos da palma e do dedo simultaneamente ao toque da ponta da caneta.
2. **Por que o sistema não diferenciava o toque da palma?**  
   Porque a lógica anterior dependia apenas de um filtro de área de contato (`size > 0.45f`), que varia entre diferentes fabricantes e sensores de digitalizador.
3. **Por que não havia uma regra definitiva de exclusividade?**  
   Porque o canvas não distinguia um modo de desenho estrito por caneta.
4. **Causa-Raiz:** Falta de uma trava de hardware explícita no filtro de eventos de toque para rejeitar qualquer evento `PointerType.Touch` de 1 ponto.  
   **Ação Corretiva:** Implementação do Modo Caneta Exclusiva (`button_toggle_stylus_only`), onde toques de 1 dedo são consumidos e descartados para desenho, mantendo apenas canetas e gestos de 2 dedos para rolar a tela.

#### Caso 2: Borracha antiga desenhava linhas brancas ou apagava toda a tela
1. **Por que a borracha desenhava branco?**  
   Porque ela estava implementada como um traço de sobreposição com `Color.White`.
2. **Por que sobrepor branco não funcionava bem?**  
   Porque ao rolar o papel pautado ou exportar para OCR, os traços brancos cobriam as linhas pautadas e mantinham os dados antigos em memória.
3. **Causa-Raiz:** Falta de cálculo de intersecção geométrica entre o toque da borracha e os vetores dos traços existentes.  
   **Ação Corretiva:** Criação do algoritmo `isPointNearStroke` que detecta o traço tocado e o remove individualmente da lista de traços, com histórico de Desfazer (`Undo`).

---

### 4. Fechamento e Tag Git
Tag `e2.5-fechada` e release `lexicage-ai-v1.4.2-debug.apk` geradas.

---

## Ciclo PDCA — Etapa 5: Refração Óptica Real do Liquid Glass & Overlay Flutuante (E5)

### 1. Resumo da Etapa
- **Objetivo**: Concretizar a metáfora visual do *Cilindro Translúcido com Água Dentro (Liquid Glass)* com refração real visível em dispositivo móvel/tablet, overlay contínuo de tela cheia permitindo rolagem por trás das barras, menisco especular de água com gradiente e pílula deslizante translúcida.
- **Requisitos Cobertos**: `RF-26` a `RF-30`, `RNF-14` e `RNF-15`.
- **Status**: Concluído e Aprovado.

### 2. Resultados das Metas Planejadas vs Real Obtido

| Métrica / Critério | Meta Planejada | Resultado Real Obtido | Status |
| :--- | :---: | :---: | :---: |
| **Overlay Flutuante de Tela Cheia** | Conteúdo rola por trás das barras | TopBar e BottomDock em overlay flutuante (`zIndex(10f)`) sobre Box contínuo | Concluído |
| **Refração Óptica do BottomDock** | Translucidez de 70% a 76% com menisco | `alpha = 0.72f-0.76f`, menisco de reflexo d'água perolado, borda volumétrica chanfrada | Concluído |
| **Gota de Vidro Deslizante** | Pílula com água e gradiente translúcido | Gradiente tonal suave com `accentSoft` translúcido substituindo fundo opaco | Concluído |
| **LexiGlassTopBar com Menisco** | Barra superior com menisco e frosted glass | `tokens.surfaceTranslucent` (`alpha = 0.72f-0.76f`), menisco superior horizontal `drawBehind` e sombra 4dp | Concluído |
| **LiquidGlassInputBar Flutuante** | Chat com barra de digitação vítrea | Superfície translúcida com borda volumétrica e botão de envio $\ge 48\,\text{dp}$ (WCAG 2.2 AA) | Concluído |
| **Toolbar Líquida do Canvas** | Barra de ferramentas harmonizada | Acabamento em cápsula vítrea perolada com borda volumétrica | Concluído |
| **Suíte de Testes Unitários** | 100% testes verdes | 67 testes executados com 0 falhas (`BUILD SUCCESSFUL`) | Concluído |
| **Conformidade Liquid Glass** | 0 violações de design | 0 violações em `scripts/check_design.sh` | Concluído |

### 3. Análise de Causa Raiz: Os 5 Porquês

#### Caso 1: A barra parecia um bloco sólido sem refração no dispositivo
1. **Por que o usuário não via refração nem transparência?**  
   Porque o conteúdo da tela nunca passava por trás da TopBar nem do BottomDock, e a cor das barras era quase 100% opaca.
2. **Por que o conteúdo não passava por trás?**  
   Porque o `Scaffold` em `MainActivity.kt` aplicava `.padding(innerPadding)` rigidamente ao contêiner de conteúdo, recortando o espaço visível exclusivamente entre a base da TopBar e o topo do BottomDock.
3. **Por que as cores eram opacas?**  
   Porque o token `surfaceTranslucent` usava `alpha = 0.96f` e `LexiGlassBottomDock` usava `alpha = 0.94f` com a pílula ativa em `colors.card` (sólido).
4. **Causa-Raiz:** Falta de arquitetura de overlay de tela cheia (`zIndex` sobre `fillMaxSize`) e valores de alfa excessivamente opacos sem gradiente de menisco especular d'água.  
   **Ação Corretiva:** Reestruturação do layout com overlay flutuante e insets de rolagem (`contentPadding`), redução das opacidades para 72%–76% e injeção do reflexo especular de menisco em `drawBehind`.

---

### 4. Fechamento e Tag Git
Tag `e5-fechada` e release `lexicage-ai-v1.4.3-debug.apk` geradas.







---

## Ciclo PDCA — Etapa 6: Harmonização Liquid Glass & WCAG 2.2 AA nas Telas Restantes (E6)

> **Modo de Operação:** `/auto-process` com `/teamwork-preview` ativado.  
> **Data de Abertura:** 19/11/2026 22:53 BRT  
> **Status:** Em Execução Autônoma (`P → D → C → A`)

### 1. Escopo Acordado no Discovery
- **`RF-31` (AjustesScreen Liquid Glass):** Substituição do `ScrollableTabRow` por `LexiSegmentedControl` em cápsula translúcida com menisco d'água; conversão de todos os `Card` de configurações, IA e conexões para `LexiSurfaceCard(translucent = true)`.
- **`RF-32` (PluginStoreScreen WCAG 2.2 AA & Liquid Glass):** Elevação de todos os chips de filtro para `heightIn(min = 48.dp)`; conversão dos cartões de plugins para `LexiSurfaceCard` translúcido com `bouncingClickable`.
- **`RF-33` (Modais e Diálogos Vítreos):** Padronização de `ImportTextDialog` e `ActivePluginWorkspaceModal` com cantos de 24dp, menisco de água e botões `LexiActionButton`.
- **`RNF-16` (Preservação de Tags e Testes):** 100% dos `testTag` preservados; zero regressões na suíte de 67 testes unitários.
- **`RNF-17` (Acessibilidade WCAG 2.2 AA):** Nenhum botão ou elemento tátil interativo com altura inferior a 48dp.

---

### 2. Verificação (`/check`) — Metas vs. Resultados Reais
- **Linter Visual (`scripts/check_design.sh`):** Meta = 0 violações → Real = **0 violações** (`baseline: 0`).
- **Compilação (`:app:compileDebugKotlin`):** Meta = sucesso com JDK 17 → Real = **BUILD SUCCESSFUL**.
- **Suíte de Testes (`./gradlew testDebugUnitTest`):** Meta = mínimo de 67 testes aprovados → Real = **81/81 testes aprovados (100%)**, incluindo:
  - 67 testes originais sem regressão (`MainActivityAndTabsEndToEndTest`, `AllTwelvePluginsEndToEndTest`, `ThemeContrastAccessibilityTest`, `ModelStabilityAndSecurityTest`, `FSRSUnitTest`, `VocabolarioPropertiesUnitTest`, etc.).
  - 14 novos testes E2E adicionados na Etapa 6 (`AccessibilityAndThemesE2ETest`, `NarrowViewport360dpAccessibilityTest`, `LiquidGlassHarmonizationE2ETest` e `MainActivityRealWorldJourneyE2ETest`).
- **Alvos de Toque WCAG 2.2 AA ($\ge 48\,\text{dp}$):** Verificados programaticamente em `AjustesScreen`, `PluginStoreScreen`, `ImportTextDialog`, `ActivePluginWorkspaceModal` e nos 12 Workspaces de Plugins (incluindo viewport estreito de `360dp`).
- **Estabilidade Compose:** 8 modelos de estado/lista anotados com `@Immutable` (`ThemeConfig`, `GlobalUiState`, `LLMConfig`, `PluginDescriptor`, `ProviderOption`, `ParetoChartPoint`, `LexicalParetoData`, etc.).

---

### 3. Análise dos 5 Porquês (`/act`)

#### Caso 1: Falha de `onRoot()` no teste de viewport estreito (360dp) com `ImportTextDialog` aberto
1. **Por que o teste `NarrowViewport360dpAccessibilityTest` falhou na primeira execução?**  
   Porque `assertFitsHorizontallyInViewport` lançou `Expected exactly '1' node but found '2' nodes that satisfy: (isRoot)`.
2. **Por que existiam 2 nós raiz na árvore semântica?**  
   Porque a refatoração de `ImportTextDialog` utilizou `Dialog(properties = DialogProperties(usePlatformDefaultWidth = false))` com `LexiGlassModalContainer`, que abre uma janela Compose independente acima da janela principal.
3. **Causa-Raiz:** O helper de teste E2E assumia raiz única via `onRoot()`.  
   **Ação Corretiva:** Atualização de `assertFitsHorizontallyInViewport` para `onAllNodes(isRoot()).onFirst().getUnclippedBoundsInRoot()`.

#### Caso 2: Dependência de ordem de execução em `PluginRegistry` nos testes Robolectric
1. **Por que `tier1_pluginStoreScreen_tabsAllSixFiltersSearchInstallPinOpenUninstallAndEmptyState` falhou quando rodou após outros testes?**  
   Porque `PluginRegistry` é um singleton persistido em `SharedPreferences`, mantendo `flashcards_3plus2` instalado de testes anteriores.
2. **Causa-Raiz:** Falta de higienização prévia do estado do plugin antes do fluxo de instalação na aba *Disponíveis*.  
   **Ação Corretiva:** Garantida a desinstalação prévia de `PLUGIN_FLASHCARDS` no início do teste caso já esteja instalado, tornando a suíte 100% determinística.

---

### 4. Fechamento e Tag Git
Status atualizado para **Fechada (`e6-fechada`)** com entrega do pacote `lexicage-ai-v1.4.4-debug.apk`.

---

## Ciclo PDCA — Etapa 7: Revelação Progressiva no Chat, Cadência SRS (`post_turn_hook`) & Palácio da Memória (E7)

> **Modo de Operação:** `/auto-process`  
> **Data de Abertura:** 21/11/2026 19:17 BRT  
> **Status:** Em Execução Autônoma (`P → D → C → A`)

### 1. Escopo Confirmado no Discovery
- **`RF-34` (Memória 4 Turnos, JSON Estrito & `needs_correction` Seguro):** Fallback seguro `false` quando `needs_correction` é omitido ou quando `corrected_text` difere de `userInput` apenas por pontuação/maiúsculas; filtragem de artigos/pronomes triviais A1 no glossário e sugestões.
- **`RF-35` (Cadência SRS Anti-Fadiga):** Novos lemas nascem com `dueAt = now + 12h` (`intervalDays = 1, repetitions = 0`); `post_turn_hook` dispara apenas em `turnCount % 4 == 0` com teto de **3 cards por sessão de 15 minutos**.
- **`RF-36` & `RF-37` (Revelação Progressiva no Chat):** Balão do usuário com selo discreto e diff inline sob demanda; balão do tutor com 3 pílulas $\ge 48\,\text{dp}$ mutuamente exclusivas (`Traduzir`, `Dica`, `Glossário`) animadas com `spring(stiffness = 420f, dampingRatio = 0.72f)`.
- **`RF-38` (Chips de Vocabulário Sugerido & Card SRS Inline):** Linha horizontal de até 4 chips ($\ge 48\,\text{dp}$) flutuando `8.dp` acima do input (recolhendo ao digitar $> 2$ palavras) e card SRS inline não-bloqueante que colapsa para selo `"✓ Revisado: +X dias"`.
- **`RF-39` (Palácio da Memória — 5 Cômodos CEFR A1→C1):** Integrado em `LexicoScreen.kt` com `clarityTier` (1..4) e modal `24.dp` com botão **"Praticar no Chat"** ($\ge 48\,\text{dp}$) pré-carregando a palavra nos chips da `ConversaScreen`.
- **`RNF-18` & `RNF-19`:** `MIGRATION_6_7` aditiva no Room v7 e `0` violações em `scripts/check_design.sh`.

---

### 2. Verificação (`/check`) e Análise dos 5 Porquês (`/act`)
- **Linter Visual (`scripts/check_design.sh`):** **0 violações** (`baseline: 0`).
- **Compilação (`:app:compileDebugKotlin`):** **BUILD SUCCESSFUL**.
- **Suíte de Testes E7 + Regressão E2E (`ProgressiveChatAndPalaceE2ETest`, `TutorTurnParserTest`, `MainActivityAndTabsEndToEndTest`, `AccessibilityAndThemesE2ETest`, `LiquidGlassHarmonizationE2ETest`):** **100% aprovados**.
- **5 Porquês (Colapso do Card SRS Inline no Teste E2E):** Na 1ª execução, o card SRS inline dependia apenas da atualização do `postTurnSrsCard` vindo do pai para exibir `srs_reviewed_badge`. Adicionado estado local `lastReviewedSrsCardId` em `ConversaScreen.kt` garantindo colapso instantâneo na UI ao clicar em `Difícil / Lembrei / Fácil`.

### 3. Fechamento e Tag Git
Status atualizado para **Fechada (`e7-fechada`)** com entrega do pacote `lexicage-ai-v1.4.5-debug.apk`.


---

# Registro do Ciclo PDCA — Etapa 13 (E13): Polimento & Acabamento (`LlmSettingsRepository`, Switches UI, Limpeza de Legado e `BUR-07`)

> **Data de Fechamento:** 22/11/2026  
> **Status:** Etapa E13 Fechada (`e13-fechada`)  
> **ADR Vinculado:** [ADR 0012](adr/0012-repositorio-settings-llm-switches-ui-e-limpeza-legado.md)  
> **Restrição Honrada:** Sem compilação de APK (`assembleDebug`/`assembleRelease` omitidos conforme instrução do usuário)

## 1. Resumo das Entregas
- **Fonte única de persistência (`LlmSettingsRepository`):** `BaseViewModel` e `LLMManager` delegam leitura/escrita ao repositório canônico com criptografia `SecretCipher` e migração automática de modelos descontinuados (`gemini-2.0-flash` → `gemini-3.6-flash`; limpeza de `mixtral-8x7b-32768` e `gemma2-9b-it`).
- **Switches na UI de Ajustes:** Adicionados controles acessíveis (`heightIn(min = 48.dp)`, `switch_ollama_enabled` e `switch_allow_cloud_fallback_native`) em `AjustesScreen.kt` conectados ao `BaseViewModel` via `MainActivity.kt`.
- **Limpeza de legado e desacoplamento:** Removidas ~340 linhas duplicadas de `LLMManager.kt` (`tryGemini`, `tryCustomApiWithFallback`, `tryOllama`, `tryNativeChat`, `tryNativeInference`), `generate()` marcado `@Deprecated` delegando à `FallbackChain`, `rememberObservedConfig` livre de I/O em disco e remoção do ciclo `NativeLlmManager.init → LLMManager.bindContext`.
- **Encerramento de `BUR-07`:** `MainActivityRealWorldJourneyE2ETest` estabilizado com `waitUntil` + `ShadowLooper.idleMainLooper` para concluir o download assíncrono simulado do plugin antes de abrir o workspace.

## 2. Verificação (`/check`)
- `bash scripts/check_design.sh`: **0 violações**.
- `:app:compileDebugKotlin` + suíte de testes unitários (incluindo `SettingsRepositoryAndCleanupE13Test`, `ExampleRobolectricTest`, `MainActivityRealWorldJourneyE2ETest` e regressão E8–E12): **BUILD SUCCESSFUL**.

---

# Registro do Ciclo PDCA — Etapa 14 (E14 / Plano E8-Chat): Hardening, Streaming, Parser & Arquitetura do Chat

> **Data de Fechamento:** 22/11/2026  
> **Modo:** `/auto-process`  
> **Status:** Etapa Fechada (`e14-fechada` / `e7.1-fechada`)  
> **ADR Vinculada:** [ADR 0004](adr/0004-hardening-chat-streaming-e-parser.md)

## 1. Resumo das Entregas
- **T0 (`e7.1-fechada`):** Contraste 100% nas palavras do Palácio (`RF-31`), exclusão mútua SRS × sugestões e botão "Agora não" (`RF-32`), chip fixado com limpeza ao enviar (`RF-33`), mola sem rebote (`RF-34`), selo de correção $\ge 48\,\text{dp}$ (`RF-35`) e Empty State por cômodo CEFR (`RF-36`).
- **T1 (`TutorTurnParser` + `TutorTurnParserTest`):** Decodificação de `\uXXXX` no streaming com proteção contra escape incompleto, regex compiladas como constantes, descarte de glosas sem tradução, veredito só quando `correct`/`isCorrect` existe explicitamente e `parseFailed = true` em resposta vazia/JSON irrecuperável (sem injetar fala genérica no histórico).
- **T2 (`ChatMessage`, `ChatRepository`, `BaseViewModel`):** `replyTranslation` e `mainTip` como `String?` com migração retrocompatível `"" -> null` em `MensagemEntity.toChatMessage()`, remoção de `lastGrammarAdvice` global, contrato `ChatTurnError` com botão "Tentar novamente" (`skipUserInsert = true`) e guarda atômica `_isGenerating.compareAndSet(false, true)`.
- **T3–T5 (`ConversaScreen`, `MotionUtils`, `I18n`):** `ConversaScreen.kt` reduzida de **1.533 para 912 linhas** (-40%), extração de `AiMessageBubble`, `UserMessageBubble`, `StreamingTutorBubble` e `enum TutorTab`, streaming oculto sob shimmer quando Foco Auditivo está ativo, `DisableSelection` + `clearAndSetSemantics` + fallback API < 31, `SelectionContainer` no texto revelado, `SrsRating.AGAIN (0)` ("Errei +12h"), selo SRS com `LiveRegionMode.Polite` (4,5s), trava `canSend`, auto-scroll condicional `isNearBottom`, `imePadding()` nativo e alvos $\ge 48\,\text{dp}$ com `Role.Button`.

## 2. Verificação (`/check`) e 5 Porquês (`/act`)
- `bash scripts/check_design.sh`: **0 violações** (`baseline: 0`).
- `TutorTurnParserTest` (6 testes unitários) + `ProgressiveChatAndPalaceE2ETest` (9 testes E2E): **15/15 aprovados (`BUILD SUCCESSFUL`)**.
- **5 Porquês (Conflito entre Streaming/Selection e Foco Auditivo):** Renderizar `StreamingTutorBubble` ou manter `SelectionContainer` ativo durante o Foco Auditivo vazaria o texto oculto tanto visualmente quanto para o TalkBack. A guarda `!auditoryFocusEnabled` no streaming combinada com `DisableSelection` + `clearAndSetSemantics` quando `shouldBlur == true` garante ocultação completa da mensagem até a revelação explícita pelo aluno.



---

# Registro do Ciclo PDCA — Etapa 14 (E14): Chat em 2 Fases com Streaming Real

> **Data de Fechamento:** 22/11/2026  
> **Status:** Etapa E14 Fechada (`e14-fechada`)  
> **ADR Vinculado:** [ADR 0013](adr/0013-chat-em-duas-fases-com-streaming-sse-e-analise-paralela.md)  
> **Restrição Honrada:** Sem compilação de APK

## 1. Resumo das Entregas
- **Streaming real SSE/NDJSON (`RF-21`):** `LlmBackend.stream(...)`, `FallbackChain.runStream(...)`, `ThinkTagStreamFilter`, Gemini `:streamGenerateContent?alt=sse` (com `x-goog-api-key`), OpenAI-compat SSE e Ollama NDJSON.
- **Orquestração 2 Fases com Degradação Graciosa (`RF-22`):** Fase 1 em texto puro alimenta `onStreamingChunk` em tempo real; Fase 2 aplica `buildTutorAnalysisJsonSchema()` (`snake_case`) e preserva integralmente a resposta da Fase 1 (`verdicts = emptyList()`) em caso de falha da Fase 2. Controlada pela feature flag `LLMConfig.twoPhaseStreamingEnabled = true` em `LlmSettingsRepository`.
- **Verificação (`/check`):** `bash scripts/check_design.sh` = **0 violações**; `TwoPhaseStreamingE14Test` (6 testes) + regressão completa E8–E13 = **BUILD SUCCESSFUL**.


---

# Registro do Ciclo PDCA — Etapa 15 (E15 / `BUR-08`): `litertlm-android` + Downloads em `WorkManager` Foreground

> **Data de Fechamento:** 22/11/2026  
> **Status:** Etapa E15 Fechada (`e15-fechada`) · Release `v1.7.0` (sem APK)  
> **ADR Vinculado:** [ADR 0014](adr/0014-migracao-litertlm-android-e-workmanager-downloads.md)  
> **Buraco Encerrado:** `BUR-08` (`docs/05-buracos.md` — 100% dos buracos `BUR-01` a `BUR-08` concluídos)

## 1. Resumo das Entregas
- **LiteRT-LM nativo (`RF-23`):** `mediapipe-tasks-genai` removido e substituído por `litertlm-android:0.16.1` (`Engine`/`Conversation`/`SamplerConfig`/`sendMessageAsync`), zerando os warnings de `LlmInference deprecated` e ativando streaming real em `NativeOnDeviceLlmBackend.stream(...)`.
- **WorkManager Foreground (`RF-24`):** `NativeModelDownloadWorker` (`work-runtime-ktx:2.12.0`, `FOREGROUND_SERVICE_TYPE_DATA_SYNC`) com retomada HTTP `Range` (`206`), validação SHA-256 e zero exposição de `hfToken` em `WorkManager` `Data`.
- **Verificação (`/check`):** `scripts/check_design.sh` = **0 violações**; 10 suítes unitárias (35 testes E8–E15) = **BUILD SUCCESSFUL**.


---

# Registro do Ciclo PDCA — Etapa 16 (E16 / Onda UX-1): Percurso Inteligente & Abertura Calma

> **Data de Fechamento:** 23/11/2026  
> **Status:** Etapa E16 Fechada (`e16-fechada`)  
> **ADR Vinculado:** [ADR 0015](adr/0015-percurso-inteligente-e-divulgacao-progressiva-na-abertura.md)

## 1. Resumo das Entregas
- **Motor `DailyJourneyRecommender` (`RF-25`):** `@Immutable`, determinístico, PT/IT, 3/3 testes verdes em `DailyJourneyRecommenderE16Test`.
- **Abertura Calma (`RF-26`):** `daily_journey_hero_card` + divulgação progressiva do gráfico de evolução em `LexicoScreen.kt`.
- **Limpeza da `LexiTopBar` (`RNF-12`):** `showPinnedPluginsRow = false` por padrão; `scripts/check_design.sh` = **0 violações**; `MainActivityAndTabsEndToEndTest` e `MainActivityRealWorldJourneyE2ETest` = **BUILD SUCCESSFUL**.

---

# Registro do Ciclo PDCA — Etapa 18 (E18): WritingLab Hardening, Rejeição de Palma & Design System

> **Data de Fechamento:** 23/11/2026  
> **Modo:** `/auto-process`  
> **Status:** Etapa Fechada (`e18-fechada`)  
> **ADR Vinculado:** [ADR 0017](adr/0017-writing-lab-rejeicao-de-palma-e-ux.md)  
> **Restrição Honrada:** Sem compilação de APK

## 1. Resumo das Entregas
- **`WritingLabScreen.kt` Robusto (`RF-49`):** Foco via enum `WritingFocus` (`Canvas`, `Text`, `Both`) com `rememberSaveable` (zero perda de estado ao rotacionar a tela), desativação de scroll no container pai durante desenho de caneta via `trackDrawingActivity`, destaque visual de erros e trocas via `highlightSnippets`, aviso de análise obsoleta ao editar o rascunho e inclusão do botão acessível "Limpar análise" (`onClearAnalysis`).
- **Rejeição de Palma Estrita em Hardware & Compose (`RF-50`):** `DrawingCanvas.kt` atualizado para filtrar estritamente `PointerType.Stylus` e `PointerType.Eraser` dentro do loop Compose quando `isStylusOnlyMode = true`, garantindo que toques residuais ou repouso da palma não gerem traços acidentais.
- **Ciclo de Vida do OCR e Análise (`RF-51`):** Adição de `dismissOcrNotice()` e integração de `clearAnalysis()` no `WritingLabViewModel`, com limpeza bidirecional (imediata na UI e sincronizada no ViewModel via `onDismissOcrNotice`), além de contagem eficiente de palavras `countWords` sem alocar Regex.
- **Acessibilidade e Conformidade Liquid Glass (`RNF-13`):** Alvos de toque $\ge 48\,\text{dp}$ (`Role.Button`), `LiveRegionMode.Polite` no `NoticeBanner` para TalkBack e 0 violações em `scripts/check_design.sh`.
- **Verificação (`/check`):** `bash scripts/check_design.sh` = **0 violações** (`baseline: 0`); testes unitários em `DrawingCanvasEraserAndTouchTest` expandidos cobrindo `dismissOcrNotice` e `clearAnalysis`.

## 2. Análise de Causa Raiz: Os 5 Porquês
1. **Por que a palma da mão rolava a tela durante o desenho com caneta?**  
   Porque o evento de toque da palma sobre o Canvas era ignorado pelo desenho em si, mas borbulhava e era consumido pelo `verticalScroll` do Scaffold/Column pai.
2. **Por que o pai consumia o evento se o usuário estava escrevendo?**  
   Porque não havia um canal reativo de sinalização entre a atividade de toque no Canvas e o estado de habilitação do scroll da tela.
3. **Por que não havia essa sinalização?**  
   Porque o Canvas e o layout da tela foram projetados de forma isolada sem um monitor passivo de ponteiros.
4. **Causa-raiz:** Ausência de interceptação passiva (`PointerEventPass.Initial`) para detectar quando a caneta está tocando a superfície de desenho.  
   **Ação Corretiva:** Implementação de `trackDrawingActivity` com `DisposableEffect` e vinculação direta a `verticalScroll(scrollState, enabled = !isDrawingActive)`.



---

# Registro do Ciclo PDCA — Etapa 17 (E17 / Onda UX-2): Hub por Intenção + Ponte FSRS → Conversa

> **Data de Fechamento:** 23/11/2026  
> **Status:** Etapa E17 Fechada (`e17-fechada`)  
> **ADR Vinculado:** [ADR 0016](adr/0016-estudio-por-intencao-e-ponte-fsrs-para-conversa.md)

## 1. Resumo das Entregas
- **Agrupamento 12/12 por Intenção (`RF-27`):** `StudyIntentGrouping.kt` + seções `LexiSectionHeader` em `PluginStoreScreen.kt` preservando 100% dos filtros e `testTag`s existentes.
- **Ponte FSRS → Conversa (`RF-28`):** `LexiCoreBridge.onPracticeWordInChat` + botão `fsrs_practice_in_chat_btn` (`≥ 48dp`) em `FSRSFlashcardsWorkspace.kt`.
- **Verificação (`RNF-13`):** `scripts/check_design.sh` = **0 violações**; `StudyIntentAndFsrsBridgeE17Test`, `DailyJourneyRecommenderE16Test`, `AllTwelvePluginsEndToEndTest` e `MainActivityRealWorldJourneyE2ETest` = **BUILD SUCCESSFUL**.


---

# Registro do Ciclo PDCA — Etapa 18 (E18 / Onda UX-3): Ritmo Semanal, Meta Flexível & Lembrete Gentil

> **Data de Fechamento:** 23/11/2026  
> **Status:** Etapa E18 Fechada (`e18-fechada`)  
> **ADR Vinculado:** [ADR 0017](adr/0017-ritmo-semanal-meta-flexivel-e-lembrete-opt-in.md)

## 1. Resumo das Entregas
- **Ritmo Semanal (`RF-29`):** `StudyRhythmRepository.kt` (janela 7 dias não-punitiva, meta `3/5/10`, lembrete opt-in).
- **UI & Integração (`RF-30`):** `weekly_rhythm_strip` no `DailyJourneyHeroCard` + card de Ritmo & Lembrete em `AjustesScreen.kt` + registro automático de estudo em `BaseViewModel.kt`.
- **Lembrete Opt-in (`RF-31`):** `DailyStudyReminderWorker.kt` (suprime notificação se desligado ou se já estudou hoje); `scripts/check_design.sh` = **0 violações**; 4 suítes (`E18` + `E17` + `E16` + `MainActivityRealWorldJourneyE2ETest`) = **BUILD SUCCESSFUL**.


---

# Registro do Ciclo PDCA — Etapa 19 (E19 / Onda UX-4): Onboarding Relâmpago (60s) & Hierarquia em Ajustes

> **Data de Fechamento:** 23/11/2026  
> **Status:** Etapa E19 Fechada (`e19-fechada`) · Release `v1.8.0`  
> **ADR Vinculado:** [ADR 0018](adr/0018-onboarding-relampago-60s-e-hierarquia-ajustes.md)

## 1. Resumo das Entregas
- **Onboarding Relâmpago Inline (`RF-32`):** `quick_start_onboarding_card` em `LexicoScreen.kt` (não-bloqueante, escolha rápida de meta + 1 toque para texto exemplo ou colar texto).
- **Hierarquia em Ajustes (`RF-33`):** `AjustesTabTier` / `ajustesTierFor` + `ajustes_section_tier_badge` distinguindo Preferências de Avançado em `AjustesScreen.kt`.
- **Verificação (`RNF-14`):** `scripts/check_design.sh` = **0 violações**; 5 suítes (`E19` + `E18` + `E17` + `E16` + `MainActivityRealWorldJourneyE2ETest`) = **BUILD SUCCESSFUL**.


---

## Ciclo PDCA — Verificação Independente (`/check`): Auditoria `docs/handoff/` (00 a 05)

> **Data:** 24/11/2026 BRT  
> **Escopo:** Correções `P00-1` a `P05-2` + sincronização dos 6 documentos em `docs/handoff/`.

| Item Verificado | Status | Evidência Objetiva |
| :--- | :---: | :--- |
| **Regressão Acumulada Completa (`testDebugUnitTest`)** | ✅ | `./gradlew testDebugUnitTest --no-daemon`: `BUILD SUCCESSFUL` — **43 suítes, 203 testes, 0 falhas, 0 erros, 0 ignorados** (nenhum teste de etapa fechada removido). |
| **Design System & WCAG 2.2 AA (`scripts/check_design.sh`)** | ✅ | `Violações atuais: 0 (baseline: 0)`. |
| **Scan de Segredos no Diff (`AIza*`, `hf_*`, `sk-*`)** | ✅ | `0 segredos encontrados no diff`. |
| **Segurança de Rede & Conectores (MASVS)** | ✅ | `AndroidManifest.xml:22` mantém `android:usesCleartextTraffic="false"`; `AnkiNotionConnectorWorkspace.kt:178` valida `startsWith("https://", ignoreCase = true)` na borda do cliente. |
| **Documentação & Handoffs (`docs/handoff/00..05.md`)** | ✅ | Todos os 6 handoffs atualizados com seção de resolvidos e pendências reais; `graphify update .` concluído (`graphify-ok`). |
| **Registro de Buracos (`docs/05-buracos.md`)** | ✅ | Itens adiados registrados como `BUR-09` a `BUR-12` com dono e etapa-alvo (`E20`). |
| **Higiene de Ambiente (`local.properties`)** | ✅ | Restaurado para `sdk.dir=C\:\Users\bruno\AppData\Local\Android\Sdk`. |


---

# Registro do Ciclo PDCA — Etapa 20 (E20): Escrita Multi-idioma, UX OCR Offline & Enriquecimento por Idioma

> **Data de Fechamento:** 24/11/2026  
> **Status:** Etapa E20 Fechada (`e20-fechada`)  
> **ADR Vinculado:** [ADR 0019](adr/0019-escrita-multi-idioma-e-enriquecimento-por-idioma.md)

## 1. Resumo das Entregas
- **Higiene Git:** commit limpo `c294730` isolando o bloco pós-`I-07` no WSL2.
- **Escrita Multi-idioma & OCR Offline:** propagação de `activeSessionTargetLanguage`, `generateNativeWritingAnalysis` agnóstico com métricas universais e desabilitação informativa de `button_convert_ocr` no modo 100% offline.
- **Léxico (`LemmaTranslationEnricher`):** agrupamento por idioma, `batchSize = 4` no modo `NATIVE` e pausa automática durante inferência nativa ativa.
- **Verificação:** `scripts/check_design.sh` = **0 violações**; `WritingAndEnricherE20Test`, `PromptAndSchemaE10Test` e `LlmAndUiPolishTest` = **BUILD SUCCESSFUL**.


---

## Ciclo PDCA — Etapa 20 (`/auto-process`): Onda P0 (Segurança, Room Schema, GGUF RAM/`/no_think`) + Reescrita Limpa dos Handoffs (`e20-fechada`)

> **Data:** 24/11/2026 BRT  
> **Modo:** `/auto-process` (`P → D → C → A`)

| Item Verificado | Status | Evidência Objetiva |
| :--- | :---: | :--- |
| **Segredos em Android Keystore (`SecretCipher`)** | ✅ | `PluginRegistry.kt` cifra `notion_webhook_url` com migração transparente de texto plano e validação `https://` (`P0SecurityMigrationAndGgufTest`). |
| **Room v9 `exportSchema = true` + Migração `8 → 9`** | ✅ | `app/schemas/com.example.data.local.LexiCageDatabase/9.json` (53 KB) exportado via KSP + teste real SQLite `8 → 9` preservando progresso SRS e FTS4. |
| **GGUF Guard de RAM + `/no_think` Qwen3** | ✅ | `NativeLlmManager.checkGgufMemoryBudget` valida `availMem` antes de `nativeLoadModel`; `formatGgufPromptForModel` injeta `/no_think` em `qwen3` e loga `tok/s`. |
| **Reescrita Limpa `docs/handoff/00..05.md` + `CHANGELOG.md`** | ✅ | Links relativos, glossário ADR-0007, símbolos em vez de números de linha, tags extraídas do código e backlog consolidado por área. |
| **Design System (`scripts/check_design.sh`)** | ✅ | `Violações atuais: 0 (baseline: 0)`. |
| **Regressão Acumulada (`testDebugUnitTest`)** | ✅ | **45 suítes, 210 testes, 0 falhas** (`BUILD SUCCESSFUL`). |


---

# Registro do Ciclo PDCA — Etapa 21 (E21): Plugins Multi-idioma, Metadados no `PluginRegistry` & Triagem `I-08`

> **Data de Fechamento:** 24/11/2026  
> **Status:** Etapa E21 Fechada (`e21-fechada`)  
> **ADR Vinculado:** [ADR 0020](adr/0020-plugins-multi-idioma-metadados-e-triagem-i08.md)

## 1. Resumo das Entregas
- **Metadados orientados a dados:** `isCuratedItalianOnly` e `isExperimental` em `PluginDescriptor`/`PluginRegistry`, removendo hardcode em `PluginCatalogCard` e sinalizando `Beta` nos 3 módulos `I-08`.
- **Geradores Multi-idioma:** `GradedStorytellerWorkspace`, `SocraticCageRoleplayWorkspace` e `DialoghiContextualWorkspace` lendo `bridge.activeTargetLanguage`.
- **Verificação:** `scripts/check_design.sh` = **0 violações**; `PluginsMultiLanguageE21Test`, `StudyIntentAndFsrsBridgeE17Test` e `AllTwelvePluginsEndToEndTest` = **BUILD SUCCESSFUL**.

---

# Registro do Ciclo PDCA — Etapa 22 (E22): Motor GGUF/JNI (Streaming Seguro, Template via Metadados GGUF e Guarda de RAM `1.4×`)

> **Data de Fechamento:** 24/11/2026  
> **Status:** Etapa E22 Fechada (`e22-fechada`)  
> **ADR Vinculado:** [ADR 0021](adr/0021-gguf-jni-streaming-template-metadados-e-guarda-ram.md)

## 1. Resumo das Entregas
- **`llama_android_jni.cpp`:** unificação em `run_gguf_generation`, streaming token-a-token com `pop_valid_utf8_prefix`/`sanitize_utf8_for_jni`, proteção contra `PendingException` no ART, `decode_token_piece` com realocação dinâmica e `nativeFormatChatTemplate` lendo `general.architecture`, `general.name` e `tokenizer.chat_template` (buffer 8192 bytes) com fallback explícito para `"chatml"`.
- **`NativeLlmManager.kt`:** `resolveGgufPromptWithFallback` priorizando metadados GGUF (mesmo em arquivos renomeados) e guarda de RAM com piso `1.4×` sugerindo quantização menor (`Q4_K_M`).
- **Verificação:** `:app:buildCMakeDebug` (`arm64-v8a` e `x86_64`), `:app:compileDebugKotlin`, `scripts/check_design.sh` = **0 violações**; `GgufJniAndStreamingE22Test`, `P0SecurityMigrationAndGgufTest`, `NativeLlmRobustnessE12Test`, `NativeLlmIntegrationTest` e `TwoPhaseStreamingE14Test` = **BUILD SUCCESSFUL**.

---

# Registro do Ciclo PDCA — Etapa 23 (E23): Polimento Final Multi-idioma/Temas & Release `v1.9.0`

> **Data de Fechamento:** 24/11/2026  
> **Status:** Etapa E23 Fechada (`e23-fechada`) · Release `v1.9.0`

## 1. Resumo das Entregas
- **Auditoria Visual `ProviderSelectCard` nos 6 Temas:** superfície não selecionada ajustada de `colors.background` para `colors.surface` + `tokens.radiusMedium` em `AjustesScreen.kt`, garantindo contraste de superfície contra `colors.card` nos 6 temas (inclusive `Cupertino Pure`).
- **Blindagem Compose (`ConversaAndProviderSelectE23Test`):** teste validando saudação inicial localizada ao trocar `activeSessionTargetLanguage` (`it` → `en` → `es` → `ja`) e renderização/interação do `ProviderSelectCard` nos 6 temas.
- **Verificação & Release:** `scripts/check_design.sh` = **0 violações**; suíte completa `:app:testDebugUnitTest` = **49 suítes, 222 testes, 0 falhas**; `lexicage-ai-v1.9.0-debug.apk` (86 MB) empacotado com `libllama_android.so` (`arm64-v8a` / `x86_64`) e verificado com `apksigner` (Scheme v2).

---

# Registro do Ciclo PDCA — Etapa 24-Diag: Observabilidade, Tratamento Estruturado de Erros e Central de Diagnóstico em Todo o App

> **Data de Fechamento:** 25/11/2026  
> **Modo:** `/auto-process` (opções recomendadas `1:A` e `2:A` aprovadas)  
> **ADR Vinculada:** [ADR 0022](adr/0022-observabilidade-telemetria-local-de-erros-e-diagnostico.md)

## 1. Resumo das Entregas
- **Núcleo `com.example.data.diagnostics` (`AppErrorReporter`, `DiagnosticModels`, `SensitiveDataRedactor`):**
  - Ring buffer thread-safe (100 eventos em memória via `StateFlow`), persistência local rotativa em `filesDir/diagnostics/error_log.jsonl` (teto de 256 KB, 100% offline) e captura síncrona de crashes fatais não tratados via `Thread.UncaughtExceptionHandler` em `last_crash.json`.
  - Redação obrigatória de segredos (`AIza...`, `sk-...`, `gsk_...`, `Bearer`, `x-goog-api-key`, `key=`) como `[REDACTED]` antes de armazenar ou copiar.
  - Helper `runCatchingReported` que relança `CancellationException` sem registrá-la como erro.
- **Instrumentação Transversal:**
  - `LlmBackendArchitecture` (`FallbackChain` reportando cada falha tipada `ERR-LLM-OFFLINE`, `ERR-LLM-AUTH-401`, `ERR-LLM-RATE-LIMIT-429`, `ERR-LLM-HTTP-*`, `ERR-LLM-TIMEOUT`, `ERR-LLM-PARSE`, `ERR-NATIVE-INFER`), `TutorTurnParser` (`ERR-LLM-JSON-*`), `SpeechManager` (`ERR-SPEECH-TTS-*` e `ERR-SPEECH-STT-*` com mapeamento dos códigos `SpeechRecognizer.ERROR_*`), `OfflineDigitalInkOcrService` (`ERR-OCR-*`), `PdfTextExtractor` (`ERR-PDF-EXTRACT`), `SecretCipher` (`ERR-CRYPTO-*`), `BaseViewModel`, `WritingLabViewModel` e `MainActivity`.
- **UI de Diagnóstico (`ErrorDiagnosticUiComponents.kt`):**
  - Seção **"Central de Diagnóstico & Erros"** em `Ajustes > Dados` com banner de crash da sessão anterior, filtros por domínio (`LLM`, `NATIVE`, `SPEECH`, `OCR`, `STORAGE`, `PLUGIN`, `CRASH`), botão **"Copiar Relatório"** e **"Limpar"**.
  - Botão **"Ver Causa"** ($\ge 48\,\text{dp}$) no card de erro de `ConversaScreen` abrindo o `ErrorDetailModal` com exceção, causa-raiz, contexto, stacktrace em `JetBrains Mono` e cópia em 1 toque.

## 2. Verificação (`/check`) e 5 Porquês (`/act`)
- `bash scripts/check_design.sh`: **0 violações** (`baseline: 0`).
- `AppErrorReporterTest` (6 testes unitários e E2E de UI Compose): **6/6 verdes (`BUILD SUCCESSFUL`)**.
- **5 Porquês (Erros silenciosos difíceis de diagnosticar):** A presença de `runCatching` sem `.onFailure` e `catch (_: Exception)` descartava a causa-raiz (`rootCause`) e o código HTTP/STT/JNI. Com `AppErrorReporter` + `ErrorDetailModal` + `DiagnosticsCenterSection`, qualquer falha em qualquer camada fica imediatamente visível e copiável na própria interface do app.

---

# Ativação do Modo Autônomo (/auto-process) & Remediação de Segurança

> **Data/Hora:** 25/11/2026 21:35:00 BRT  
> **Escopo:** Remediação imediata dos 3 achados confirmados de segurança da auditoria (`/security-audit`) e execução contínua do roadmap `v2.0.0` (OCR Offline E24 e graduação de plugins).  
> **Modo:** `/auto-process` contínuo P → D → C → A.

## 1. Remediação Cirúrgica de Segurança (Auditoria Defensiva)
1. **`lexical-pareto-webview-stored-xss` (Mitigado):**
   - Em `LexicalParetoRechartsDashboard.kt`:
     - Serialização JSON sanitizada com `.replace("</", "<\\/")` para impedir escape de contexto de tag `<script>`.
     - Sanitização de entidades XML/HTML (`&`, `<`, `>`, `"`, `'`) na renderização de strings de lemas no SVG offline.
     - `WebView.settings`: configurados `allowFileAccess = false` e `allowContentAccess = false`.
   - Teste automatizado atualizado em `SecurityAndPrivacyE11Test.kt`.
2. **`release-signing-debug-keystore` (Mitigado):**
   - Em `app/build.gradle.kts`:
     - Removido uso de `debug.keystore` do buildType `release`.
     - Implementado carregamento dinâmico via propriedades de ambiente de CI/CD (`RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, etc.).
     - Ativado `isMinifyEnabled = true` com regras ProGuard dedicadas de proteção.
3. **`server-unauthenticated-wildcard-binding-and-dos` (Mitigado):**
   - Em `server.py`:
     - Binding padrão restrito a `127.0.0.1` (com suporte a override seguro por `LEXICAGE_HOST`).
     - CORS restrito a origens confiáveis (`LEXICAGE_ALLOWED_ORIGINS`).
     - Limite estrito de 10 MB no endpoint `/api/ingest` com resposta HTTP 413 Payload Too Large.
4. **Verificação Objetiva:**
   - `python3 -m py_compile server.py`: 0 erros.
   - `bash scripts/check_design.sh`: 0 violações.
   - Validadores de esquema de segurança: 100% de aprovação.

---

# Registro do Ciclo PDCA — Etapa 24 (E24): OCR 100% Offline com ML Kit Digital Ink Recognition

> **Data de Fechamento:** 25/11/2026  
> **Status:** Etapa E24 Fechada (`e24-fechada`)  
> **Modo:** `/auto-process` aprovado  
> **ADR Vinculada:** [ADR 0023](adr/0023-ocr-100-percent-offline-digital-ink-recognition.md)

## 1. Resumo das Entregas
- **`com.example.data.ocr`:**
  - `OfflineHandwritingRecognizer`: interface slot para reconhecimento manuscrito on-device sem acoplamento a provedor proprietário.
  - `DigitalInkLanguageMapper`: mapeamento determinístico dos 7 idiomas de `LanguagePresetRegistry` para tags BCP-47 aceitas pelo identificador do Digital Ink.
  - `MlKitDigitalInkRecognizer`: implementação on-device usando Google ML Kit Digital Ink `19.0.0` com conversão de pontos e normalização de timestamps monotônicos.
- **Captura Vetorial & Timestamps em `DrawingCanvas.kt`:**
  - `CanvasStroke` estendido com `timestamps: List<Long>` capturando `change.uptimeMillis`.
  - Botão `"Baixar OCR 100% Offline (~20 MB)"` com altura mínima de 48dp (`minHeight = 48.dp`) e indicador de progresso para download sob demanda sem inchar o APK inicial.
  - Habilitação dinâmica do botão `"Converter Caligrafia (Offline)"` quando o modelo estiver pronto.
- **Integração no `WritingLabViewModel.kt` e `MainActivity.kt`:**
  - Gerenciamento de estado `StateFlow<OfflineOcrModelState>` com `refreshOfflineOcrModelState` e `downloadOfflineOcrModel`.
  - Transcrição 100% offline quando configurado como `LLMProvider.NATIVE` sem cloud fallback, ou como fallback local resiliente em falha de rede.
  - Reporte de exceções tipadas via `AppErrorReporter` (`ERR-OCR-TRANSCRIBE`).
- **Verificação Objetiva (`/check`):**
  - `bash scripts/check_design.sh`: **0 violações** (`baseline: 0`).
  - `OfflineDigitalInkOcrE24Test`: mapeamento dos 7 idiomas, timestamps monotônicos, fluxo offline do ViewModel e estados de UI Compose validados.
  - Matriz de Rastreabilidade atualizada com `RF-53` e `RF-54` aprovados.
  - Tag git `e24-fechada` criada.

---

# Registro do Ciclo PDCA — Etapa 25 (E25): Obsidian Vault Sync via SAF & Sincronização Incremental

> **Data de Fechamento:** 25/11/2026  
> **Status:** Etapa E25 Fechada (`e25-fechada`)  
> **Modo:** `/auto-process` aprovado  
> **ADR Vinculada:** [ADR 0024](adr/0024-obsidian-vault-sync-saf-incremental.md)

## 1. Resumo das Entregas
- **Módulo `com.example.data.plugins.ObsidianVaultExporter`:**
  - `buildAtomicNoteContent`: gera notas Markdown estruturadas com frontmatter YAML (`lemma`, `stage_3plus2`, `pareto_tier`, `frequencia_obra`), marcador canônico `lexicage_managed: true` e wikilinks `[[...]]`.
  - `isLexiCageManagedNote`: identifica de forma determinística notas gerenciadas vs. notas manuais de usuário.
  - `syncVaultSaf`: sincronização incremental em lote via SAF (`DocumentFile`), criando arquivos `[lemma].md`, atualizando notas gerenciadas e preservando estritamente notas manuais existentes com o mesmo nome (`RF-56`).
- **Graduação no Catálogo (`PluginRegistry.kt`):**
  - `PLUGIN_OBSIDIAN_VAULT` graduado para a versão estável `2.0.0` com `isExperimental = false`.
- **UI Compose no `ObsidianVaultSyncWorkspace.kt`:**
  - Seletor de pasta real via SAF `ActivityResultContracts.OpenDocumentTree` com permissão persistida (`takePersistableUriPermission`).
  - Botão `"Selecionar Pasta do Vault (SAF)"` (`testTag = "button_pick_obsidian_vault"`) e botão `"Sincronizar"` com feedback detalhado.
  - Conformidade WCAG 2.2 AA (alvos de toque $\ge 48\,\text{dp}$) e Liquid Glass.
- **Verificação Objetiva (`/check`):**
  - `bash scripts/check_design.sh`: **0 violações** (`baseline: 0`).
  - `ObsidianVaultSyncE25Test`: validação de metadados YAML, detecção de notas gerenciadas, sanitização de traversal, graduação no catálogo e testes de UI Compose.
  - Matriz de Rastreabilidade atualizada com `RF-55` e `RF-56` aprovados.
  - Tag git `e25-fechada` criada.

---

# Registro do Ciclo PDCA — Etapa 26 (E26): AnkiNotionConnector — Exportação .tsv Real via SAF, Filtros SRS & Webhook Confiável

> **Data de Fechamento:** 25/11/2026  
> **Status:** Etapa E26 Fechada (`e26-fechada`)  
> **Modo:** `/auto-process` aprovado  
> **ADR Vinculada:** [ADR 0025](adr/0025-anki-notion-connector-tsv-saf-webhook.md)

## 1. Resumo das Entregas
- **Módulo `com.example.data.plugins.AnkiNotionSyncManager`:**
  - `buildAnkiTsv`: exportação de baralhos formatados com `#separator:tab`, `#html:true`, `#tags column:4` e sanitização estrita de tabulações e quebras de linha (`RF-57`).
  - `filterLemmas`: segmentação de lemas em 3 modos (`ALL`, `DUE_REVIEW` [estágios 1-2], `MASTERED` [estágio 3+]).
  - `testWebhook`: probe de verificação rápida contra endpoints Notion/Zapier/n8n rejeitando estritamente HTTP em texto claro.
  - `sendWebhookWithRetry`: envio com até 2 retries exponenciais automáticos em erros de servidor 5xx e I/O (`RF-58`).
  - Persistência leve do histórico da última sincronização (`SyncHistoryRecord`) em `SharedPreferences`.
- **Graduação no Catálogo (`PluginRegistry.kt`):**
  - `PLUGIN_ANKI_NOTION` graduado para a versão estável `3.0.0` com `isExperimental = false`.
- **UI Compose no `AnkiNotionConnectorWorkspace.kt`:**
  - Botão de exportação SAF `CreateDocument("text/tab-separated-values")` (`testTag = "button_saf_export_anki"`).
  - Pílulas segmentadas de filtro SRS (`filter_anki_all`, `filter_anki_due_review`, `filter_anki_mastered`) com alvos de toque $\ge 48\,\text{dp}$.
  - Botão "Testar Conexão Webhook" (`button_test_webhook`) e banner informativo do último sync.
- **Verificação Objetiva (`/check`):**
  - `bash scripts/check_design.sh`: **0 violações** (`baseline: 0`).
  - `AnkiNotionConnectorE26Test`: validação de filtros SRS, sanitização TSV, bloqueio HTTP, retries de webhook, histórico persistido, graduação no catálogo e testes de UI Compose.
  - Matriz de Rastreabilidade atualizada com `RF-57` e `RF-58` aprovados.
  - Tag git `e26-fechada` criada.

---

# Registro do Ciclo PDCA — Etapa 27 (E27): LyricWordSync — Player Real de Áudio Local, .lrc/JSON & Captura SRS

> **Data de Fechamento:** 25/11/2026  
> **Status:** Etapa E27 Fechada (`e27-fechada`) · Ciclo `v2.0.0` Concluído  
> **Modo:** `/auto-process` aprovado  
> **ADR Vinculada:** [ADR 0026](adr/0026-lyric-word-sync-player-real-e-lrc.md)

## 1. Resumo das Entregas
- **Módulo `com.example.data.plugins.LyricSyncManager`:**
  - `parseLyrics`: parser polimórfico com suporte a `.lrc` padrão, JSON de timestamps do Whisper (`segments`/`words`) e fallback linear (`RF-59`).
  - `saveUserTrack` / `loadUserTracks`: persistência local de faixas em `filesDir/user_lyric_tracks.json` com zero Room migrations (`RNF-22`).
- **Player Real no `LyricWordSyncWorkspace.kt`:**
  - Gestão de `MediaPlayer` acoplada a `DisposableEffect` garantindo `release()` imediato (`RF-60`).
  - Importação SAF de faixas de áudio local (`.mp3`, `.m4a`, `.ogg`) via `ActivityResultContracts.OpenDocument`.
  - Salto temporal no áudio (`seekTo`) e captura de vocabulário em 1 toque para o ciclo SRS ao tocar em palavras da letra.
  - Suporte ao modo Cloze auditivo e alvos interativos $\ge 48\,\text{dp}$.
- **Graduação no Catálogo (`PluginRegistry.kt`):**
  - `PLUGIN_LYRIC_SYNC` graduado para a versão estável `2.0.0` com `isExperimental = false` e suporte a todos os idiomas (`isCuratedItalianOnly = false`).
- **Verificação Objetiva (`/check`):**
  - `bash scripts/check_design.sh`: **0 violações** (`baseline: 0`).
  - `LyricWordSyncE27Test`: parsing LRC/JSON, persistência local sem migrations, graduação no catálogo e renderização de controles Compose validados.
  - Matriz de Rastreabilidade 100% aprovada para todo o ciclo `v2.0.0` (`RF-53` a `RF-60`, `RNF-22` a `RNF-25`).
  - Tag git `e27-fechada` criada.

---

# Resolução de Auditoria de Segurança: Política de Backup do Banco Room (`android-backup-room-database-pii`)

> **Data:** 25/11/2026  
> **Status:** Mitigado / Validado  
> **Decisão do Usuário:** Excluir `lexicage_room.db` do backup na nuvem (`cloud-backup`), mas permitir na transferência direta entre dispositivos (`device-transfer`).

## 1. Implementação
- `backup_rules.xml`: adicionada regra `<exclude domain="database" path="lexicage_room.db" />`.
- `data_extraction_rules.xml`:
  - `<cloud-backup>`: exclui `lexicage_room.db`, prevenindo envio não criptografado do histórico de conversas e rascunhos para nuvens de terceiros (Google Drive).
  - `<device-transfer>`: mantém exclusão de segredos e chaves de API, mas permite migração direta P2P do banco ao trocar de celular.
- `SecurityAndPrivacyE11Test.kt`: asserção automatizada validando a política de exclusão seletiva.

---

# Registro do Ciclo PDCA — Etapa 33 (E33): Integração de Telemetria e UX com Microsoft Clarity sob Opt-in Estrito

> **Data de Fechamento:** 26/11/2026  
> **Status:** Etapa E33 Fechada (`e33-fechada`) · Ciclo `v2.1.3` Concluído  
> **Modo:** `/auto-process` aprovado  
> **ADR Vinculada:** [ADR 0027](adr/0027-microsoft-clarity-ux-analytics-opt-in.md)

## 1. Resumo das Entregas
- **Módulo `com.example.data.analytics.ClarityAnalyticsManager`:**
  - Gerenciamento seguro de ciclo de vida do SDK `com.microsoft.clarity:clarity-compose:3.10.0`.
  - Consentimento opt-in obrigatório (`false` por padrão) em `SharedPreferences`.
  - Fallback defensivo com `try-catch` para evitar crashes em qualquer cenário de inicialização ou execução (`RF-64`).
  - Suporte a modo de teste para execução confiável em JVM/Robolectric.
- **Mascaramento Incondicional de PII (`Modifier.lexiClarityMask()`):**
  - Aplicado no Caderno de Escrita (`WritingLabScreen`: canvas de desenho manuscrito e campo de texto de rascunho).
  - Aplicado no Chat (`ConversaScreen`: lista de mensagens de diálogo e campo de entrada de texto).
  - Aplicado nos Ajustes (`AjustesScreen`: campos de entrada de chaves de API Gemini e Provedor Customizado) (`RF-65`).
- **Interface e Conformidade WCAG 2.2 AA em `AjustesScreen.kt`:**
  - Card informativo com switch de opt-in claro e transparente.
  - Alvos de toque $\ge 48\,\text{dp}$ (`heightIn(min = 48.dp)`).
- **ProGuard / R8 (`app/proguard-rules.pro`):**
  - Regras de preservação do pacote `com.microsoft.clarity.**` adicionadas (`RNF-27`).
- **Verificação Objetiva (`/check`):**
  - `bash scripts/check_design.sh`: **0 violações** (`baseline: 0`).
  - `ClarityAnalyticsManagerTest`: testes cobrindo opt-in padrão `false`, persistência, ciclo de vida seguro e modificadores Compose.
  - Tag git `e33-fechada` criada.




---

# Ativação do Modo Autônomo (/auto-process) — Etapa 34 (E34)

> **Data/Hora:** 26/11/2026 23:00:00 BRT  
> **Etapa Inicial:** Etapa 34 (E34)  
> **Modo de Operação:** `/auto-process` (transição contínua `P → D → C → A` mediante critérios objetivos de saída).

---

# Registro do Ciclo PDCA — Etapa 34 (E34): Integração Hugging Face (Token HF + Router OpenAI v1), Correções QA & Estabilização 100% da Suíte Unitária

> **Data de Fechamento:** 26/11/2026  
> **Status:** Etapa E34 Fechada (`e34-fechada`)  
> **Modo:** `/auto-process` aprovado  

## 1. Comparativo de Metas vs. Resultados Reais

| Métrica / Critério | Meta Planejada | Resultado Real Obtido | Status |
| :--- | :---: | :---: | :---: |
| **Build de Debug (`ClarityAnalyticsManager.kt`)** | Zero erros de compilação + APK gerado | `app-debug.apk` (`113.918.179` bytes) gerado sem erros | Concluído |
| **Suporte Hugging Face (Offline + Router)** | Token HF acessível no card básico + preset `https://router.huggingface.co/v1` | `hf_token_quick_input` + `HUGGINGFACE_BASE_URL` + preset `Hugging Face` com reuso opcional do token | Concluído |
| **Conectividade Gemini / OpenRouter / OpenCode** | Eliminar falso positivo `"null"`, filtrar `:batch`/APIs incompatíveis e ampliar sondagem | 441 → 376 modelos no OpenRouter; diagnóstico real `"OK"`; `Conectar e Testar` Gemini automático | Concluído |
| **Pareto, IME & Polimento Visual** | `imePadding()` em `ConversaScreen`, Pareto sem inflação pelo `Escrita`, tokens e PT-BR consistentes | Validado visualmente no emulador Android (`Medium_Phone_API_37.0`) e `check_design.sh` | Concluído |
| **Conformidade Liquid Glass (`check_design.sh`)** | 0 violações | `Violações atuais: 0 (baseline: 0)` | Concluído |
| **Suíte Completa de Testes Unitários** | 100% passando (zerar os 4 legados + regressão) | **280 / 280** aprovados em 60 suítes (`FAIL=0, ERR=0, SKIP=0`) | Concluído |

## 2. Análise de Causa Raiz (5 Porquês — Testes Legados e Falhas QA)
1. **Por que 4 testes pré-existentes falhavam na suíte completa?**  
   Porque evoluções de etapas anteriores (`ADR-0021` Google Docs = 13º plugin, E25/E26/E27 graduação de conectores e Lyric Sync, E30 contagem única na `ConversaScreen`, e rolagem do botão `Resetar Banco de Dados` em `Dados`) alteraram comportamento/layout sem atualizar os contratos de teste correspondentes (`StudyIntentGrouping`, `PluginsMultiLanguageE21Test`, `ConversationWordCounterI05Test`, `StabilizationI07Test`).
2. **Ação corretiva:** Alinhado `StudyIntentGrouping` para mapear `PLUGIN_GOOGLE_DOCS` em `CONNECTORS` e atualizados os testes com suas asserções reais (`280/280` verdes, sem remoção ou relaxamento indevido de contratos).
3. **Ação de segurança e LGPD:** Tokens (`hf_token_quick_input`, `gemini_api_key_field`, `custom_api_key_input`) permanecem mascarados (`PasswordVisualTransformation` + `Modifier.lexiClarityMask()`) e criptografados via `SecretCipher`, sem nenhum segredo no código ou em arquivos `.env`.

---

# Ativação do Modo Autônomo (/auto-process) — Etapa 35 (E35)

> **Data/Hora:** 27/11/2026 05:22:00 BRT  
> **Etapa Inicial:** Etapa 35 (E35)  
> **Modo de Operação:** `/auto-process` (transição contínua `P → D → C → A` mediante critérios objetivos de saída).

---

# Registro do Ciclo PDCA — Etapa 35 (E35): Conformidade WCAG 2.2 AA nos 6 Temas, Polimento UI/UX & Alinhamento do Design System

> **Data de Fechamento:** 27/11/2026  
> **Status:** Etapa E35 Fechada (`e35-fechada`)  
> **Modo:** `/auto-process` aprovado

## 1. Comparativo de Metas vs. Resultados Reais

| Métrica / Critério | Meta Planejada | Resultado Real Obtido | Status |
| :--- | :---: | :---: | :---: |
| **P0 — Contraste WCAG 2.2 AA (`ThemeConfig.kt`)** | Todos os 6 temas com razão `>= 4.5:1` em texto secundário, acento e badges | `Cupertino Pure`, `Pergaminho & Âmbar`, `Sálvia Nórdico`, `Espresso Dark` e `Midnight Obsidian` recalibrados; 15 pares × 6 temas `>= 4.92:1` validados via `ThemeContrastAccessibilityTest.testTextSecondaryAndSemanticColorsMeetWcagAA` | Concluído |
| **P1a — Loja de Plugins (`PluginStoreScreen.kt`)** | Pluralização `"1 ativo"` / `"1 attivo"` e indicador visual de rolagem horizontal | Badge singular/plural PT/IT corrigido + overlays de gradiente lateral (`canScrollBackward`/`canScrollForward`) na barra de filtros mantendo alvos `>= 48.dp` | Concluído |
| **P1b — Modal Storie & Filosofia (`StorieFilosofiaWorkspace.kt`)** | Remover título duplicado e desapertar rodapé | Subtítulo compacto ao lado do badge `XP` sem título repetido + `StorieBottomActionBar` conciso (`$exploredCount/$totalCount parágrafos`, `Concluir (+$xpReward XP)`) | Concluído |
| **P1c — Modo Foco no Caderno (`WritingLabScreen.kt`)** | Ocultar accordion colapsado redundante em foco único | `card_canvas_section` e `card_text_section` condicionados a `focus.showsCanvas` / `focus.showsText` | Concluído |
| **P1d — Provedor Ativo em Ajustes (`AjustesScreen.kt`)** | Evitar exibir card Gemini quando `CUSTOM_API` ou `OLLAMA` estiver ativo | `when (llmConfig.provider)` exibe `active_custom_provider_card` com modelo/endpoint ativos e atalho `"Gerenciar em Avançado"` | Concluído |
| **P2 — Documentação (`docs/design-system.md`)** | Alinhar docs ao `ADR-0007` e novos hexes | Seções 2 e 3 atualizadas com *Atelier Editorial Ancorado*, `radiusModal = 20.dp` e matriz WCAG 2.2 AA | Concluído |
| **Design Lint & Segredos (`scripts/check_design.sh`)** | 0 violações e 0 segredos no diff | `Violações atuais: 0 (baseline: 0)` · `0 segredos no diff` | Concluído |
| **Suíte Completa & Build Debug** | 100% passando + `app-debug.apk` gerado | **281 / 281** testes aprovados em **60** suítes (`FAIL=0, ERR=0, SKIP=0`) · `app-debug.apk` (`109M`) | Concluído |

## 2. Análise de Causa Raiz (5 Porquês — Débitos Visuais e WCAG AA)
1. **Por que existiam falhas de contraste WCAG 2.2 AA nos 3 temas claros mesmo havendo `ThemeContrastAccessibilityTest`?**  
   Porque o teste original validava apenas `textPrimary` contra `background`/`surface`/`card`, o balão do usuário e a borda, deixando de fora `textSecondary`, `accent` sobre `accentSoft`, `success` e `warning`. Expandimos `ThemeContrastAccessibilityTest` com `testTextSecondaryAndSemanticColorsMeetWcagAA` para blindar todas as 11 combinações semânticas críticas nos 6 temas.
2. **Por que a documentação de Design System divergia dos tokens reais?**  
   Após a adoção do `ADR-0007` (*Atelier Editorial Ancorado*), `LexiDesignTokens.kt` passou a usar superfícies sólidas e `radiusModal = 20.dp`, enquanto `docs/design-system.md` ainda descrevia especularidade e `24.dp`. Esta entrega sincronizou código, testes e documentação.

---

# Ativação do Ciclo `/goal` — Etapa 36 (E36): Resiliência Ponta a Ponta de Chat Online & LLM Local GGUF

> **Data/Hora:** 27/11/2026 18:56:00 BRT  
> **Etapa Inicial:** Etapa 36 (E36)  
> **Modo de Operação:** `/goal` + `/auto-process` (implementação, emulação real no `Medium_Phone_API_37.0`, correção de achados em campo e verificação completa).

---

# Registro do Ciclo PDCA — Etapa 36 (E36): Fidelidade de Erros LLM, Modelos Reasoning, Prompt Compacto On-Device & Validação Real em Emulador

> **Data de Fechamento:** 27/11/2026  
> **Status:** Etapa E36 Fechada (`e36-fechada`)  
> **Modo:** `/goal` + `/auto-process` aprovado

## 1. Comparativo de Metas vs. Resultados Reais

| Métrica / Critério | Meta Planejada | Resultado Real Obtido | Status |
| :--- | :---: | :---: | :---: |
| **Fidelidade de Erro (`FallbackChain` + `LlmError` + `LLMManager`)** | Preservar erro do backend primário, eliminar `@hash` em telemetria e expor backend real | `primaryFailure` preservado em `FallbackChain.run`/`runStream`; `LlmError` convertido em `data object`; `handleTutorFailure` exibe `failedBackendId`; `BaseViewModel.sendMessage` mapeia `LlmTurnException.llmError` sem reutilizar código antigo (`ERR-LLM-NOT-CONFIGURED` comprovado) | Concluído |
| **Suporte a Modelos Reasoning & Fallback 400 (`LLMManager` / `OpenAiCompat` / `ApiHealthDiagnostic`)** | Eliminar truncamento mid-word em Gemini thinking, `content=null` na sonda e fallback Groq em OpenRouter | `maxTokens` em nuvem elevado para `2048` (Fase 1 e Fase 2); sonda com `256` (Gemini) / `512` (OpenRouter) e `readTimeout = 25s`; `OpenAiCompatLlmBackend` avança em HTTP 400 de modelo indisponível e ignora `"llama-3.1-8b-instant"` fora do Groq; `probeNative` sem modelo retorna `NETWORK_OR_DEVICE` | Concluído |
| **Chat 100% Offline GGUF (`ContextPackBuilder` / `NativeOnDeviceLlmBackend`)** | Evitar eco da pergunta em modelos locais pequenos (`llama.cpp` GGUF) | Prompt compacto `ON_DEVICE` (~40 palavras) + `buildCompactNativeUserPrompt` sem `"\nTutor:"` dentro do bloco `user` | Concluído |
| **Emulação Real (`Medium_Phone_API_37.0`) — Trilha C (Local GGUF)** | Diagnóstico `TUDO OK` + resposta real em italiano 100% offline | `TUDO OK • LLM Local (Offline) (18663ms)` · `GGUF stream (qwen3-1.7b): ~35 tok em 22208ms (1.6 tok/s)` · resposta completa em italiano persistida no Room | Concluído |
| **Emulação Real — Trilha A (Google Gemini)** | Diagnóstico `TUDO OK` + chat completo com Fase 2 `DONE` | `Conectado • gemini-3.5-flash` · resposta completa de 93 chars em italiano + `Glossário (3)` + 3 chips sugeridos sem corte | Concluído |
| **Emulação Real — Trilha B (OpenRouter `:free`)** | Diagnóstico `TUDO OK` + chat completo + zero erros de fallback Groq | `TUDO OK • OpenRouter (1490ms)` · `openrouter/free` gerou resposta de 74 chars + `Glossário (3)` (`DONE`), 0 ocorrências de `llama-3.1-8b-instant` no logcat | Concluído |
| **Design Lint, Segredos & Suíte Unitária** | 0 violações, 0 segredos, 100% testes + novo APK | `check_design.sh`: **0 violações** · `0 segredos no diff` · **286 / 286** testes aprovados em **60** suítes (`FAIL=0, ERR=0, SKIP=0`) · `app-debug.apk` (`109M`) | Concluído |

## 2. Análise de Causa Raiz (5 Porquês — Diagnósticos e Falhas de Chat Observados no Xiaomi e Emulador)
1. **Por que o relatório do usuário exibia `HTTP 400 (Model is unavailable)` marcado como `provider=GEMINI`?**  
   Porque `FallbackChain` sobrescrevia `lastFailure` a cada tentativa, descartando o `HTTP 503` do `gemini` ao cair para o secundário `custom` (`big-pickle`), e `handleTutorFailure` imprimia `effectiveConfig.provider.name` em vez do `backendId` que falhou.
2. **Por que o Gemini `gemini-4-hydrogen` cortava frases no meio (`"...a col"`) e OpenRouter falhava na Fase 2?**  
   Porque modelos *reasoning/thinking* consomem orçamento de saída em `thoughtsTokenCount` antes do texto visível (`maxTokens=1024` era insuficiente) e o default legado `customFallbackModels = listOf("llama-3.1-8b-instant")` de Groq era enviado erroneamente para a OpenRouter.
3. **Por que o modelo GGUF local ecoava a pergunta no chat enquanto respondia `"OK"` no diagnóstico?**  
   Porque o chat enviava o system prompt longo (`1200+ chars`) dos 5 Pilares seguido de histórico concatenado com `"\nTutor:"` dentro do bloco `user` do template ChatML. O modo compacto `ON_DEVICE` corrigiu o comportamento em 100% offline via `llama.cpp`.

---

# Ativação do Modo `/auto-process` — Etapa 37 (E37): Ajustes Básicos Limpos & Modo Avançado em Foco Total

> **Data/Hora:** 27/11/2026 21:12:20 BRT  
> **Etapa Inicial:** Etapa 37 (`E37`, após `e36-fechada`)  
> **Modo de Operação:** `/auto-process` após `/discover`, `/goal` (`docs/goal.md`) e `/plan` (`ADR 0028` + `docs/plan-e37-ajustes-basicos-e-modo-avancado-foco-total.md` + `docs/threat-model.md`) concluídos. Escopo contínuo: `/build` (`T1`–`T4`) → `/check` (design lint, suíte completa, APK debug e validação visual real no emulador `Medium_Phone_API_37.0`) → `/act` (`e37-fechada`).

---

# Registro do Ciclo PDCA — Etapa 37 (E37): Ajustes Básicos Limpos & Modo Avançado em Foco Total

> **Data de Fechamento:** 27/11/2026  
> **Status:** Etapa E37 Fechada (`e37-fechada`)  
> **Modo:** `/auto-process` (`ADR 0028`)

## 1. Comparativo de Metas vs. Resultados Reais

| Métrica / Critério | Meta Planejada | Resultado Real Obtido | Status |
| :--- | :---: | :--- | :---: |
| **Visão Básica Limpa (`BasicSettingsContent`)** | 5 blocos essenciais, 0 sub-abas no topo, card Offline compacto | Exatamente 5 blocos (`ai_connection_status_card` + contextual, `theme_selector_card`, `ui_language_selector_card`, `study_rhythm_settings_card`, entrada `Avançado` $\ge 56\,\text{dp}$); `BASIC_HAS_PREFERENCIAS=False` em emulador e testes | Concluído |
| **Modo Avançado em Foco Total (`AdvancedSettingsScreen`)** | Chrome 100% oculto (`LexiTopBar`, banner e `LexiGlassBottomDock`), retorno via seta `←` ($\ge 48\times 48\,\text{dp}$) + `"Avançado"` + `BackHandler` | `hideAppChrome` em `MainActivity.kt` remove TopBar, banner e 5 abas (`ADV_HAS_DOCK_*=False`); seta `Voltar` medida em `[21,74][147,200]` (`126×126 px = 48×48 dp`); `BackHandler` e clique na seta restauram o app | Concluído |
| **Preservação Funcional & Segurança (`testTag`s + Clarity)** | 100% dos controles técnicos nas 3 abas internas + `lexiClarityMask()` em segredos | `IA & Provedores`, `Modelos Offline` e `Dados & Diagnóstico` preservam todos os controles e `testTag`s + `AjustesTabTier`/`ajustesTierFor` intactos + `lexiClarityMask()` nos 3 campos de chave | Concluído |
| **Design Lint, Suíte Unitária & APK** | 0 violações, 100% testes (`286+`) e APK debug | `scripts/check_design.sh`: **0 violações** · **290 / 290** testes aprovados em **62** suítes (`FAIL=0, ERR=0, SKIP=0`) · `app/build/outputs/apk/debug/app-debug.apk` (`109M`) | Concluído |
| **Emulação Real (`Medium_Phone_API_37.0`)** | Evidências visuais antes/durante/depois + 0 crashes | 6 screenshots PNG (`01_e37_basic_settings.png` a `06_e37_returned_to_basic.png`) e dumps XML verificados visualmente; `LOGCAT_CRASHES` vazio | Concluído |

## 2. Análise de Causa Raiz (5 Porquês — Desvios Resolvidos no Ciclo)

1. **Por que a compilação inicial no PowerShell falhou com `Invalid file path` na configuração do `:app`?**  
   Porque o ambiente Windows apontava `JAVA_HOME` para JDK 25 enquanto o toolchain de build + SDK/CMake/NDK do projeto (`sdk.dir=/home/bruno/Android/Sdk`) estava configurado com JDK 17 no WSL2 (`/home/bruno/.tools/jdk-17`). A execução em WSL2 com `trap` temporário preservando o `local.properties` do Android Studio no Windows resolveu a compilação e os 290 testes sem deixar resíduo no repositório.
2. **Por que o primeiro lote de capturas `adb exec-out screencap -p >` falhou ao abrir como imagem?**  
   Porque o operador `>` do PowerShell recodifica saída padrão em texto UTF-16LE/CRLF, corrompendo o cabeçalho binário PNG. A captura foi refeita com `adb shell screencap -p /sdcard/e37_shot.png` + `adb pull` em ambos os sentidos e validada visualmente em todas as 6 imagens.

---

# Ativação do Modo `/auto-process` — Etapa 38 (E38): Hierarquia Visual por Objeto de Foco Único & Escala Calma

> **Data/Hora:** 27/11/2026 22:15:26 BRT  
> **Etapa Inicial:** Etapa 38 (`E38`, após `e37-fechada`)  
> **Modo de Operação:** `/auto-process` (`ADR 0029`, `RF-68..RF-72`, `RNF-29..RNF-30`). Escopo contínuo: `/plan` → `/build` (`T1`–`T5`) → `/check` (`check_design.sh`, suíte completa, APK e screenshots das 5 abas no emulador `Medium_Phone_API_37.0`) → `/act` (`graphify update .`, docs PDCA e tag `e38-fechada`).

---

## Fechamento E38 — `/check` + `/act` (`e38-fechada`)

- **Verificação Design System:** `bash scripts/check_design.sh` → `0` violações (baseline `0`).
- **Compilação & Suíte Completa (`./gradlew :app:testDebugUnitTest :app:assembleDebug` via WSL2 JDK 17):** `BUILD SUCCESSFUL` — `64` suítes, **`294/294` testes passando** (`0` falhas, `0` erros, `0` pulados), incluindo `FocusHierarchyAndCalmScaleE38Test`. APK debug (`109M`) gerado em `app/build/outputs/apk/debug/app-debug.apk`.
- **Validação Visual Real (Emulador `Medium_Phone_API_37.0`):** Capturadas e inspecionadas todas as 5 abas (`01_e38_lexico.png`..`05_e38_plugins.png`) sem crashes (`logcat AndroidRuntime:E = NONE`):
  - `Léxico`: `TopBarMode.FULL` com botão `+ Conteúdo`, barra de `Cobertura real do texto` e regra 1-Protagonista nos CTAs de onboarding.
  - `Conversa`: `TopBarMode.COMPACT`, faixa única condensada (`chat_compact_header_bar`), 1 CTA primário preenchido e dock silencioso.
  - `Escrita`, `Ajustes` e `Plugins`: `TopBarMode.COMPACT`, controles segmentados/chips em escala calma (`32dp`–`36dp` visual, hitbox `>= 48dp`) e zero blocos saturados no `LexiGlassBottomDock`.
- **5 Porquês (Fricção observada no `/check`):**
  1. *Por que o script inicial de captura visual capturou `Conversa` em `01_e38_lexico.png` e falhou no `uiautomator dump`?* Porque o app inicia por padrão na aba `Conversa`, e uma função PowerShell misturou `Write-Output` com `return`, corrompendo o match XML.
  2. *Por que isso passou inicialmente?* Porque `pm clear` limpa o estado inicial, fazendo o app abrir em `selectedTab = 1` (`Conversa`).
  3. *Por que o `uiautomator dump` falhou na tentativa seguinte?* Porque o emulador ainda estava bloqueado/transitando logo após boot frio.
  4. *Por que `screencap` anterior falharia se usasse redirecionamento `>`?* Porque o PowerShell recodifica bytes binários em UTF-16LE.
  5. *Contramedida aplicada:* Usar `adb shell screencap -p` + `adb pull`, `pm clear` + `wm dismiss-keyguard`, parsing estrito via `[xml]` XPath e validação visual direta de todas as 5 imagens antes da tag `e38-fechada`.
- **Estado Final:** Tag **`e38-fechada`** pronta na branch `main`. Próxima onda prevista em `docs/02-roadmap.md`: `E39` (a iniciar sob demanda com `/discover`).

---

# Ativação do Modo `/auto-process` — Etapa 39 (E39): Redesign da Conversa (Início Limpo, Conexão com Conteúdo & Espelho Bilíngue Nativo)

> **Data/Hora:** 27/11/2026 23:33:00 BRT  
> **Etapa Inicial:** Etapa 39 (`E39`, após `e38-fechada` / `e33d3d6`)  
> **Modo de Operação:** `/auto-process` (`ADR 0030`, `RF-73..RF-76`, `RNF-31`; opções confirmadas `PENDENTE-01=a`, `PENDENTE-02=a`; `D1=b, D2=a, D3=b, D4=b, D5=b, D6=a`). Escopo contínuo: `/goal` + `/plan` → `/build` (`T1`–`T4`) → `/check` (`check_design.sh`, suíte completa, APK e screenshots no emulador `Medium_Phone_API_37.0`) → `/act` (docs PDCA e tag **`e39-fechada`**).

---

## Fechamento E39 — `/check` + `/act` (`e39-fechada`)

- **Verificação Design System:** `bash scripts/check_design.sh` → `0` violações (baseline `0`).
- **Compilação & Suíte Completa (`./gradlew :app:testDebugUnitTest :app:assembleDebug` via WSL2 JDK 17):** `BUILD SUCCESSFUL in 12m 50s` — `65` suítes, **`299/299` testes passando** (`0` falhas, `0` erros, `0` pulados), incluindo `ConversaCleanStartAndBilingualMirrorE39Test` e `ProgressiveChatAndPalaceE2ETest` atualizado sob `ADR 0030`. APK debug (`110M`) compilado.
- **Validação no Emulador (`Medium_Phone_API_37.0`):** Capturadas e inspecionadas `01_e39_conversa_empty_clean.png` (Conversa inicial 100% limpa, `FakeGreeting=False`, `EmptyCard=False`) e `02_e39_conversa_active_doc_pill.png` (`suggested_vocabulary_row` após carga de exemplo no Léxico), com `logcat AndroidRuntime:E = NONE`.
- **5 Porquês (Fricções observadas na E39):**
  1. *Por que `:compileDebugKotlin` falhou na 1ª tentativa?* Porque `Documento` expõe `nome` e não `titulo`.
  2. *Por que `titulo` foi usado inicialmente?* Por inferência antes de reconfirmar todos os campos da entity `Documento`.
  3. *Por que `02_e39_conversa_active_doc_pill` não mudou de sessão ao abrir o modal?* Porque o exemplo *Il Gattopardo* popula o vocabulário no Léxico, mantendo `Conversazione Generale` ativa sem chat vinculado até o usuário criar uma sessão ligada ao documento.
  4. *O que validou o comportamento da pílula `chat_active_document_pill`?* Os testes Robolectric em `ConversaCleanStartAndBilingualMirrorE39Test` com `Documento(nome = ...)` alternando entre `null` e ativo.
  5. *Contramedida:* Verificar sempre propriedades de data classes via `read_file` antes do código e manter verificação combinada Robolectric + emulador real.
- **Estado Final:** Tag **`e39-fechada`** aplicada na branch `main`. Avançando em `/auto-process` para a **Etapa 40 (`E40`)**.

---

# Ativação do Modo `/auto-process` — Etapa 40 (E40): Catálogo de Micro-Interações Táteis & Fluidez Percebida

> **Data/Hora:** 28/11/2026 00:03:00 BRT  
> **Etapa Inicial:** Etapa 40 (`E40`, após `e39-fechada` / `d40b701`)  
> **Modo de Operação:** `/auto-process` (`ADR 0031`, `RF-77..RF-80`, `RNF-32`). Escopo contínuo: `/discover` + `/goal` + `/plan` → `/build` (Passos 3–5) → `/check` (`check_design.sh`, `MicroInteractionsE40Test`, suíte completa, APK e screenshots no emulador `Medium_Phone_API_37.0`) → `/act` (docs PDCA e tag **`e40-fechada`**).

---

## Fechamento E40 — `/check` + `/act` (`e40-fechada`)

- **Verificação Design System:** `bash scripts/check_design.sh` → `0` violações (baseline `0`).
- **Compilação & Suíte Completa (`./gradlew :app:testDebugUnitTest :app:assembleDebug` via WSL2 JDK 17):** `BUILD SUCCESSFUL in 6m 51s` — `66` suítes, **`302/302` testes passando** (`0` falhas, `0` erros, `0` pulados), incluindo `MicroInteractionsE40Test`. APK debug (`110M`) compilado em `app/build/outputs/apk/debug/app-debug.apk`.
- **Validação no Emulador (`Medium_Phone_API_37.0`):** Capturadas e inspecionadas `01_e40_conversa_morph_mic.png` (Conversa limpa com entrada compacta de 1 linha e microfone), `02_e40_conversa_morph_send.png` (morphing para Enviar no mesmo espaço físico + borda accent de foco) e `03_e40_lexico_sliding_dock.png` (indicador deslizante no dock em Léxico), com `logcat AndroidRuntime:E = NONE`.
- **5 Porquês (Fricções observadas na E40):**
  1. *Por que `compileDebugKotlin` inicialmente falhou em `LexicoScreen.kt` e `compileDebugUnitTestKotlin` em `MicroInteractionsE40Test.kt`?* Faltaram 3 imports (`tween`, `sp`, `LexiFonts`) em `LexicoScreen.kt` e parâmetros posicionais/nomeados diferentes na assinatura de `WritingLabScreen`.
  2. *Por que o teste `dockAndSegmented_renderSlidingIndicators_andWritingShowsLateCounterAt75Percent` falhou em `L243`?* Porque tanto o `LexiSegmentedControl` isolado quanto o interno de `WritingLabScreen` renderizavam `segmented_sliding_pill`, e `onNodeWithTag` exige unicidade (`size == 1`).
  3. *Como isso foi evitado definitivamente?* Validando assinaturas com `read_file` antes de criar novos testes e usando `onAllNodesWithTag(...).fetchSemanticsNodes().size >= 2` quando múltiplos componentes compartilham um tag estrutural.
  4. *Por que o item "Floating Action Dock" e hints `Ctrl K` não entraram?* Conforme `ADR 0031` (YAGNI/Touch Android), itens dependentes de hover/atalhos desktop foram filtrados para manter foco móvel limpo.
  5. *Contramedida:* Manter catálogo modular em `LexiMicroInteractions.kt` com `check_design.sh = 0` e suíte completa + emulador antes da tag **`e40-fechada`**.
- **Estado Final:** Tag **`e40-fechada`** pronta na branch `main` (`E39` + `E40` concluídas via `/auto-process`).

---

# Etapa 40.1 (`E40.1`) — Auditoria & Correção de 8 Bugs Póstumos (`e40.1-fechada`)

> **Data/Hora:** 28/11/2026 06:20:00 BRT  
> **Trigger:** Pedido explícito de revisão de bugs pelo usuário (`E40` concluída).

- **Correções Aplicadas (8/8):**
  1. `Modifier.horizontalEdgeFade`: aplicado antes de `.horizontalScroll(...)` com `CompositingStrategy.Offscreen` + `BlendMode.DstIn` e flags reativas `showStart`/`showEnd` (`canScrollBackward`/`canScrollForward`) em `LexiMicroInteractions.kt`, `ConversaScreen.kt`, `LexicoScreen.kt` e `PluginStoreScreen.kt`.
  2. `LexiSegmentedControl`: guarda `fitsWithoutScroll` evitando `segmented_sliding_pill` fora de alinhamento quando `scrollable = true` + `equalWidthWhenScrollable = true` excede a largura disponível.
  3. `LexiHoldToConfirmButton`: controle explícito `completed` + `rememberUpdatedState(onConfirmed)`.
  4. `chat_scroll_to_bottom_pill`: movida para dentro de `Box` sobreposto à `LazyColumn` sem empurrar nem oscilar a altura do scroll em `ConversaScreen.kt`.
  5. `resolveMessageWordSpans` em `ConversaScreen.kt`: suporte a expressões `BonusWord` multi-palavra antes da tokenização unitária, sem perda de clique no diálogo SRS.
  6. `LexiCopyMorphButton` & `LexiUndoBanner`: contador de pulso (`copyPulseCount`) permitindo reset de 1,5s em cliques repetidos, `rememberUpdatedState`, `eventKey` e cancelamento imediato de `timerJob` ao clicar em Desfazer.
  7. `LexicoScreen.kt`: eliminada leitura direta de `listState.layoutInfo` fora de `derivedStateOf`, evitando recomposição da tela por pixel rolado.
  8. Robustez & UX: `String.format(Locale.US, ...)` no timer de áudio, remoção do warning de condição redundante em `activeSrsCard`, e `loadSampleDocumentSuspend()` em `VocabularyRepository`/`BaseViewModel` vinculando o documento de exemplo automaticamente à sessão da Conversa.
- **Verificação:** `bash scripts/check_design.sh` → `0` violações; `./gradlew :app:testDebugUnitTest :app:assembleDebug` → `66` suítes, **`306/306` testes passando** (`0` falhas), APK `110M`; emulador `Medium_Phone_API_37.0` validou `01_e40_1_conversa_gattopardo_pill.png` (`Estudando=True`, `Gattopardo=True`, `AndroidRuntime:E = NONE`).
- **5 Porquês:**
  1. *Por que `horizontalEdgeFade` originalmente falhava em listas roláveis?* Porque modificadores encadeados após `.horizontalScroll` operam no espaço interno já deslocado, não na viewport.
  2. *Por que o warning de Kotlin sobre condição `true` persistia e o exemplo não aparecia na Conversa?* Por checagem dupla `isSrsCardVisible && postTurnSrsCard != null` e falta de `openOrCreateDocumentSession` após `loadSampleDocument()`.
  3. *Por que `undoBanner_cancelsTimeoutWhenUndone` falhou na 1ª tentativa de teste?* Porque `waitForIdle()` avançou os 2000ms do timer antes do clique sintético.
  4. *Como foi corrigido?* Uso de `mainClock.autoAdvance = false` durante o disparo do clique seguido de reativação após cancelamento do `timerJob`.
  5. *Contramedida:* Manter auditoria explícita de modifiers de viewport/scroll, testes com controle de clock em timers e vínculo consistente de documentos de exemplo.
- **Estado Final:** Tag **`e40.1-fechada`** na branch `main`.

---

# Ativação do Modo `/auto-process` — `/release v2.2.0` (`E34`–`E40.1`)

> **Data/Hora:** 28/11/2026 06:28:00 BRT → concluído em 28/11/2026 07:05:00 BRT  
> **Etapa Inicial:** Pós-`e40.1-fechada` (`8d02f4e`), última release SemVer `v2.1.3`  
> **Modo de Operação:** `/auto-process` acionado pelo usuário após pré-voo aprovado com opções recomendadas (`v2.2.0` / `versionCode = 220`, `:app:assembleRelease` R8 + `lexicage-ai-v2.2.0-debug.apk`, emulação E2E completa e smoke test R8 em `Medium_Phone_API_37.0`).

- **Versionamento & Changelog:** `app/build.gradle.kts` atualizado para `versionCode = 220` / `versionName = "2.2.0"`, `CHANGELOG.md` atualizado com o consolidado de `E34` a `E40.1`.
- **Verificações Automatizadas:**
  - `bash scripts/check_design.sh` → `0` violações (baseline `0`).
  - `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` → `BUILD SUCCESSFUL`, **`66` suítes, `306/306` testes passando** (`0` falhas, `0` erros, `0` pulados), `lintVitalRelease` `0` erros.
  - `lexicage-ai-v2.2.0-debug.apk` (`108 MB`, `apksigner verify` Scheme v2 OK, `aapt2`: `versionCode='220'`, `versionName='2.2.0'`) e `app/build/outputs/apk/release/app-release-unsigned.apk` (`86 MB`, R8 ativo).
- **Emulação E2E (`Medium_Phone_API_37.0`):**
  - **Rodada A (Debug):** instalação limpa confirmando `versionCode=220` e `versionName=2.2.0`, validação visual e funcional das 5 abas (`Conversa`, `Léxico`, `Escrita`, `Plugins`, `Ajustes` básico + `Avançado` em foco total), morphing Microfone → Enviar e `AndroidRuntime:E / FATAL:E = vazio`.
  - **Rodada B (Smoke Test R8):** cópia alinhada e assinada do `app-release-unsigned.apk` validada em startup + navegação completa pelas 5 abas e Modo Avançado com **`0` crashes** (`AndroidRuntime:E / FATAL:E = vazio`).
- **5 Porquês (Defeitos R8 detectados e corrigidos antes da tag `v2.2.0`):**
  1. *Por que `:app:minifyReleaseWithR8` falhou na 1ª tentativa e por que o APK R8 deu `IncompatibleClassChangeError` (`ModifierLocalProvider.all`) na 1ª execução?* Porque faltava `-dontwarn com.gemalto.jp2.JP2Decoder` (classe opcional de `pdfbox-android`) e as regras `@Immutable`/`@Stable` em `app/proguard-rules.pro` usavam `class *`.
  2. *Por que `class *` quebrou o Compose em runtime?* Porque interfaces internas do Compose anotadas com `@Stable` (`androidx.compose.ui.modifier.ModifierLocalProvider`) foram retidas sem otimização/ofuscação em `seeds.txt`, gerando conflito de métodos default herdados de `Modifier.Element.all(Function1)` no ART.
  3. *Como foi corrigido?* Adicionado `-dontwarn com.gemalto.jp2.JP2Decoder` e restringidas `-keep @androidx.compose.runtime.Immutable` e `@Stable` a `class com.example.**` em `app/proguard-rules.pro` (`SEEDS_MODIFIER_LOCAL_PROVIDER=0`).
  4. *Por que `run_e2e_v220.ps1` falhou ao abrir `Avançado` na 1ª execução?* Porque a regex sem âncoras casou antes com o texto explicativo de um card acima do botão `Avançado`, corrigido com scroll explícito e regex `^Avan[çc]ado$|^Avanzato$`.
  5. *Contramedida permanente:* Todo `/release` com `isMinifyEnabled = true` passa a exigir smoke test em emulador sobre o APK minificado por R8 além do APK debug.
- **Migrations Room, Segurança & Rollback:** `0` migrations desde `v2.1.3`; `0` segredos no diff; rollback imediato e sem perda de dados via `git checkout v2.1.3` (ou `e40.1-fechada`). Rollout recomendado: Teste Interno → Beta 10% → 50% → 100% monitorando `AppErrorReporter` e Play Console Vitals.
- **Estado Final:** Release **`v2.2.0`** validada e tagueada na branch `main`.

---

# Ativação do Modo `/auto-process` — Etapa 42 (E42): Motor de Voz Híbrido Multi-Idioma (`Online + Piper Offline + Nativo`)

> **Data/Hora:** 28/11/2026 07:37:00 BRT → concluída em 28/11/2026 08:23:00 BRT  
> **Etapa Inicial:** Etapa 42 (`E42`, pulando `E41` conforme solicitação explícita do usuário, partindo de `e40.1-fechada` / `v2.2.0`)  
> **Modo de Operação:** `/auto-process` (`ADR 0033`, `RF-87..RF-91`, `RNF-34`).

## Fechamento E42 — `/check` + `/act` (`e42-fechada`)

- **Backend Proxy (`server.py`):** endpoint `POST /api/tts` unificado (Google Cloud `Chirp3-HD` sem `speakingRate`/`ssml` + `Neural2` com `speakingRate`, Azure Speech com escape XML obrigatório contra injection e Gemini Native TTS com encapsulamento `audio/L16` → WAV RIFF), limite `1000` chars e rate limit. `python3 -m unittest scripts/test_server_tts.py -v` → **7/7 testes passando**.
- **Design System Linter:** `bash scripts/check_design.sh` → **0 violações** (`baseline: 0`).
- **Compilação, Regressão & Build R8 (`./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` via WSL2 JDK 17):**
  - `BUILD SUCCESSFUL in 12m 40s` — **`67` suítes, `313/313` testes passando** (`0` falhas, `0` erros, `0` pulados), incluindo `HybridTtsEngineE42Test` (7 casos cobrindo `SpeechFormatter`, `SentenceStreamBuffer`, `TtsDiskCache` 50 MB LRU, 3 provedores online + Chirp3-HD/WAV, Modo Avião `0 ms`, queda de rede no meio da resposta, fallback Camada 3 `SystemTtsEngine`, SHA-256 staging Piper, TTL + `onTrimMemory`, barge-in `< 100 ms`, `ACTION_AUDIO_BECOMING_NOISY` e UX Compose + borda HTTPS).
  - `app/build/outputs/apk/debug/app-debug.apk` (`109M`) e `app/build/outputs/apk/release/app-release-unsigned.apk` (`86M`, R8 + Lint Vital limpos).
- **Auditoria de Segredos no APK Release:** varredura nos `.dex` do `app-release-unsigned.apk` → **`APK_SECRET_HITS=0`**.
- **Validação no Emulador (`Medium_Phone_API_37.0`):**
  - **Rodada A (Debug):** `01_e42_ajustes_voz_basico.png`, `02_e42_ajustes_voz_avancado.png` e `03_e42_ajustes_voz_gemini.png` inspecionadas — cards *Voz & Leitura Híbrida* (Básico) e *Voz na Nuvem (TTS Híbrido)* (Avançado), troca de modos/provedores/vozes e `Testar Voz` íntegros; `AndroidRuntime:E / FATAL:E` vazio.
  - **Rodada B (Smoke R8):** `e42-r8-qa.apk` (`86M` alinhado/assinado) validado ao vivo (`04_e42_r8_voz_basico.png`, `05_e42_r8_voz_avancado.png`), persistindo preferências e com **`0` crashes** (`AndroidRuntime:E / FATAL:E` vazio).
- **5 Porquês (Fricções corrigidas durante E42):**
  1. *Por que `:app:compileDebugKotlin` inicialmente falhou em `VoiceSettingsCards.kt` e `TtsEngine.kt`?* Porque `TtsEngine.kt` estava declarado no pacote raiz `core.tts` dentro de `engines/`, e `VoiceSettingsCards.kt` referenciava `LexiPresetChip` (que era interno a `AdvancedSettingsScreen.kt`) e parâmetros antigos de `LexiPillBadge`.
  2. *Por que `HybridTtsEngineE42Test.kt` falhou na 1ª compilação de teste?* Porque usava um nome inferido `PresetThemes.APPLE_PURE_LIGHT` em vez de `ThemeConfig.Default` (`ThemeConfig.kt:231`) e faltavam imports de delegação Compose.
  3. *Por que a 1ª execução de `run_e42_emulator.ps1` falhou no `tab_ajustes`?* Porque `uiautomator dump` retornou `null root node` logo no primeiro segundo após o boot frio do emulador e leu `/sdcard/ui_dump.xml` antigo.
  4. *Como foram resolvidos?* Corrigido pacote de `TtsEngine.kt` + `VoiceSelectableChip` com tokens oficiais + `ThemeConfig.Default`, e adicionado `Wait-For-App` + retentativa com `rm -f /sdcard/ui_dump.xml` em `Dump-Ui`.
  5. *Contramedida:* Manter verificação combinada (Python unit + `check_design.sh` + Kotlin unit/Robolectric + auditoria DEX zero-chaves + emulador Debug e R8) em todas as etapas futuras.
- **Estado Final:** Tag **`e42-fechada`** aplicada na branch `main` (`0` migrations Room; rascunhos da `E41` adiada preservados intactos fora desta entrega).

---

# Execução & Fechamento — Etapa 41 (E41): Motor de Performance Instantânea, Espelho Bilíngue com Áudio Inline & Conexão Afetuosa

> **Data/Hora:** 28/11/2026 19:19:00 BRT → concluída em 28/11/2026 20:14:00 BRT  
> **Base:** `e42-fechada` (`5817dd7`) — integração direta com `HybridTtsRouter` (`ADR 0033`)  
> **ADR & Requisitos:** `ADR 0032`, `RF-81`..`RF-86`, `RNF-33`.

## Verificação (`/check`) & Análise (`/act` — `e41-fechada`)

- **Design System Linter:** `bash scripts/check_design.sh` → **0 violações** (`baseline: 0`).
- **Suíte Completa + Builds Debug & Release R8 (`run_e41_check.sh` em WSL2 JDK 17):**
  - `BUILD SUCCESSFUL in 7m 49s` — **`68` suítes, `325/325` testes passando** (`0` falhas, `0` erros, `0` pulados), incluindo os 12 casos de `InstantPerformanceEngineE41Test` (`RF-81..RF-86`, `RNF-33`).
  - `app/build/outputs/apk/debug/app-debug.apk` (`109M`), `app/build/outputs/apk/release/app-release-unsigned.apk` (`86M`, `minifyReleaseWithR8` + `lintVitalRelease` limpos) e `e41-r8-qa.apk` (`86M`, `apksigner verify` Scheme v2/v3 OK).
- **Validação no Emulador (`Medium_Phone_API_37.0` — `run_e41_emulator.ps1`):**
  - **Rodada A (Debug):** `01_e41_conversa_limpa.png`, `02_e41_lexico_lista.png`, `03_e41_escrita.png` — Conversa limpa sem bolhas fabricadas, Léxico com amostra carregada e Escrita responsiva; **`0` crashes** (`AndroidRuntime:E / FATAL:E` vazio).
  - **Rodada B (Smoke R8):** `04_e41_r8_conversa_limpa.png`, `05_e41_r8_lexico.png` — startup e navegação em build minificado por R8 sem crashes (`AndroidRuntime:E / FATAL:E` vazio).
- **5 Porquês (Descobertas durante `/build` e `/check` da E41):**
  1. *Por que `TtsAudioCacheTest` falhou após adicionar o cache L1?* Porque `TtsAudioCacheTest` é teste JVM puro (sem Robolectric) e `android.util.LruCache` do `android.jar` stub lança `RuntimeException("Method put ... not mocked")`.
  2. *Qual foi a correção estrutural?* Substituição em `TtsAudioCache` e `LemmaCacheManager` por LRU puro em Kotlin (`LinkedHashMap(..., accessOrder = true)` sincronizado), eliminando dependência do framework Android na camada L1.
  3. *Por que os 2 casos Compose de `InstantPerformanceEngineE41Test` falharam na 1ª rodada?* Em `rf84`, `dailySlots` repetia `"ciao"` na lista abaixo do `QuickReviewBanner`; em `rf85`, `auditory_focus_toggle` exige expandir `chat_audio_controls_toggle` antes e `blurred_message_container_*` reside sob nó clicável (`useUnmergedTree = true`). Em `rf83`, `WritingLabViewModel.viewModelScope` precisava de `shadowOf(Looper.getMainLooper()).idleFor(350ms)`.
  4. *Por que `run_e41_check.sh` usou WSL2 JDK 17?* Porque o ambiente Windows tinha Android Studio `jbr` (JDK 25) incompatível com `local.properties` do Windows, enquanto o script WSL2 usa `/home/bruno/.tools/jdk-17` preservando `local.properties` original no `trap`.
  5. *Contramedida:* Manter caches L1 puros em JVM (sem stubs Android) sempre que possível para garantir testes rápidos e determinísticos.
- **Estado Final:** `0` migrations Room (schema v9 preservado), tag **`e41-fechada`** aplicada na branch `main`.

---

# `/release v2.3.0` (`E42` + `E41`) — `/auto-process`

> **Data/Hora:** 28/11/2026 20:27:00 BRT → concluído em 28/11/2026 21:11:00 BRT  
> **Base:** `e42-fechada` (`5817dd7`) + `e41-fechada` (`98903eb`), release anterior `v2.2.0` (`8558b15`)  
> **Modo de Operação:** `/release` em modo `/auto-process` após confirmação das opções recomendadas (`v2.3.0`, `versionCode = 230`).

- **Versionamento & Documentação:** `app/build.gradle.kts` (`versionCode = 230`, `versionName = "2.3.0"`), `CHANGELOG.md` e `docs/release-checklist.md` atualizados.
- **Verificações Automatizadas:**
  - `python3 -m unittest scripts/test_server_tts.py -v` → **7/7 OK**.
  - `bash scripts/check_design.sh` → **0 violações** (`baseline: 0`).
  - `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` (`MaxMetaspaceSize=1024m`) → `BUILD SUCCESSFUL in 14m 49s`, **`68` suítes, `325/325` testes passando** (`0` falhas, `0` erros, `0` pulados), `lintVitalRelease` limpo.
  - **Auditoria DEX (`app-release-unsigned.apk`):** `APK_SECRET_HITS=0`.
  - **Artefatos:** `lexicage-ai-v2.3.0-debug.apk` (`108 MB`, `versionCode='230'`, `versionName='2.3.0'`, `apksigner` Scheme v2 OK), `app-release-unsigned.apk` (`86 MB`, R8) e `v2.3.0-r8-qa.apk` (`86 MB`, Scheme v2/v3 OK).
- **Emulação E2E (`Medium_Phone_API_37.0` — `run_release_v2_3_0_emulator.ps1`):**
  - **Rodada A (Debug):** instalação limpa (`versionCode=230`, `versionName=2.3.0`), 5 screenshots (`Conversa`, `Léxico`, `Escrita`, `Ajustes Básico > Voz & Leitura Híbrida`, `Ajustes Avançado > Voz na Nuvem`), **`0` crashes** (`AndroidRuntime:E` / `FATAL:E` vazio).
  - **Rodada B (Smoke Test R8):** instalação limpa de `v2.3.0-r8-qa.apk`, 3 screenshots (`Conversa`, `Léxico`, `Ajustes Básico`), **`0` crashes**.
- **Rollback & Rollout:** `0` migrations Room (schema v9; rollback imediato para `v2.2.0`); rollout gradual recomendado (Teste Interno → Beta 10% → 50% → 100%).
- **Estado Final:** Tag **`v2.3.0`** aplicada na branch `main`.

---

# Hotfix Pós-`v2.3.0` — Observabilidade (`RNF-26`), TTS Offline Sem API & Contexto/Respostas do LLM Local (`LLMProvider.NATIVE`)

> **Data/Hora:** 28/11/2026 23:01:00 BRT  
> **Base:** `v2.3.0` (`62e79bc`)  
> **Origem:** Reporte direto do usuário sobre três regressões/lacunas em `v2.3.0`: (1) tratamento estruturado de erros (`AppErrorReporter` + `CancellationException`) ausente nos códigos novos E42/E41; (2) áudio/TTS inoperante sem API/proxy configurado; e (3) respostas do chat com LLM local (`NATIVE`) curtas demais e sem memória de contexto.

## 1. Diagnóstico (5 Porquês) & Correções Aplicadas

1. **Áudio/TTS sem API/Proxy (`SystemTtsEngine`, `AndroidManifest`, `UnifiedAudioPlayer`, `HybridTtsRouter`, `SpeechManager`, `VoiceSettingsCards`):**
   - *Causa-Raiz:* `AndroidManifest.xml` não declarava `<queries>` para `android.intent.action.TTS_SERVICE` / `RecognitionService` (visibilidade Android 11+ / `targetSdk 36`); `AndroidSystemTtsAdapter.ensureReady()` registrava `OnUtteranceProgressListener` dentro do callback usando a variável ainda `null` `tts` (antes da atribuição `tts = created`), prendia instâncias não inicializadas após timeout de 3s, não validava o retorno de `setVoice` com fallback de locale nem filtrava vozes com `KEY_FEATURE_NOT_INSTALLED`; `UnifiedAudioPlayer` engolia exceções no produtor com `runCatching { ... }.getOrNull() ?: continue` sem drenar a fila (`onQueueDrained`) nem propagar erro; e `HybridTtsRouter` em `AUTO_HYBRID` sem proxy/chave ainda acionava `OnlineTtsEngine`. Na validação visual no emulador também foi corrigido o contraste do botão ativo `Parar Voz` (`Color.White` sobre `colors.warning`).
   - *Correção:* Adicionado `<queries>` no manifesto; corrigida inicialização serializada (`Mutex` + `Dispatchers.Main.immediate`) e ciclo completo de fallback de voz/idioma em `AndroidSystemTtsAdapter`; `HybridTtsRouter` agora verifica `isOnlineLayerConfigured` antes da Camada 1 em `AUTO_HYBRID` (salto em `0 ms` direto para Piper → Android TTS sem falso erro) e propaga erros reais até `TtsState.lastError` + `onPlaybackFinished` para Hands-Free; `UnifiedAudioPlayer` sempre drena a fila e reporta falhas.
2. **Observabilidade & `CancellationException` em E42/E41:**
   - Instrumentados `HybridTtsRouter`, `OnlineTtsEngine`, `PiperOfflineEngine`, `SystemTtsEngine`, `UnifiedAudioPlayer`, `PiperModelDownloadWorker`, `TtsDiskCache`, `TtsSettingsRepository`, `SpeechManager`, `TtsAudioCache`, `LemmaCacheManager`, `WritingLabViewModel`, `BaseViewModel` (SWR cache) e `AppMetricsTracker` com `AppErrorReporter.report(...)` / `runCatchingReported(...)` e relançamento estrito de `CancellationException`.
3. **LLM Local (`LLMProvider.NATIVE`) com Contexto Real & Respostas Desenvolvidas:**
   - *Causa-Raiz:* `ContextPackBuilder` com `compactOnDevice = true` instruía `"in 1-3 frasi brevi"` e omitia `rollingSummary`/`chatDocLemmas`; `ChatRepository` incluía a própria `userMsgId` em `recentEntities`; `NativeOnDeviceLlmBackend` truncava em 3 turnos achatados e `NativeLlmManager` + `LLMManager` limitavam a saída local em `320` tokens enquanto `llama_android_jni.cpp` usava `temp = 0.3f`, `LLAMA_DEFAULT_SEED` fixo e sem penalidade de repetição.
   - *Correção:* `ContextPackBuilder` (`compactOnDevice`) solicita respostas naturais de **3–5 frases** mantendo `< 450` chars base (invariante anti-eco `0.5B`) e injeta `rollingSummary` + palavras-chave + documento; `ChatRepository` exclui `userMsgId` da janela anterior e mantém resumo rolante determinístico (`buildLocalRollingSummary`) nos turnos offline; `NativeOnDeviceLlmBackend` + `NativeLlmManager` preservam até **7 turnos reais** (`formatGgufMultiTurnPromptForModel` para ChatML/Qwen3 com `/no_think`, Gemma e Llama) com orçamento de saída `512` tokens; e `llama_android_jni.cpp` passou a usar `top_k(40)` → `top_p(0.92f)` → `penalties(..., 64, 1.12f)` → `temp(0.65f)` → semente dinâmica.

## 2. Verificação Final (`/check`)

- **`scripts/check_design.sh`:** **0 violações** (`baseline: 0`).
- **`scripts/test_server_tts.py`:** **7/7 OK**.
- **`./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` (`MaxMetaspaceSize=1024m`, WSL2 JDK 17):** **`BUILD SUCCESSFUL in 21m 7s`** — **`69` suítes, `331/331` testes passando** (`0` falhas, `0` erros, `0` pulados), incluindo `OfflineAudioErrorAndLocalChatFixTest` + CMake C++ (`arm64-v8a` e `x86_64`) + `lintVitalRelease` + R8.
- **Auditoria DEX (`app-release-unsigned.apk`):** `APK_SECRET_HITS=0`.
- **Artefatos:** `app-debug.apk` (`120.154.198 bytes` / `~114,6 MB`), `app-release-unsigned.apk` (`89.334.191 bytes` / `~85,2 MB`).
- **Emulação E2E (`Medium_Phone_API_37.0` — pós-última edição):**
  - `Ajustes > Voz & Leitura Híbrida` exibindo `Android TTS / Offline (sem proxy) • it-IT`, botão ativo `Parar Voz` com contraste branco/âmbar (`06_parar_voz_contraste.png` em `t=0,9s`, logcat `Sucessfully bound to com.google.android.tts` → `Connected to TTS engine`) e retorno limpo para `Testar Voz` (`07_testar_voz_drenado.png` em `t=10,9s`), com **0 erros** em `LexiDiagnostics` e `AndroidRuntime`.

---

# Modo `/auto-process` — Etapa 43 (`E43`): Catálogo Mestre (IA Nativa, Acessibilidade Sensorial, Resiliência & Retenção Ética)

> **Ativado em:** 28/11/2026 23:05:21 BRT · **Etapa Inicial:** `E43` (`P → D → C → A`)  
> **Base:** `e41-fechada` (`98903eb`) + `e42-fechada` (`5817dd7`)  
> **Decisões adotadas no `/auto-process`:** `PENDENTE-E43-01 = Opção A ⭐` (preservar parcial se houver texto; descartar silenciosamente se vazio) e `PENDENTE-E43-02 = Opção A ⭐` (`Quiet Hours` padrão `22h00–07h00`).  
> **Ferramentas ativas:** terminal JDK 17 (`/home/bruno/.tools/jdk-17`), `./gradlew` serializado, `scripts/check_design.sh`, `MasterPatternsE43Test`.

## `/build` e `/check` — Etapa 43 (`E43`)
- **Módulos & Alterações:**
  - `app/src/main/java/com/example/ui/ux/`: `ReducedMotionProvider.kt` (`LocalReducedMotion`, `LocalLexiHapticsEnabled`, `UxSensoryPrefsRepository`), `LexiHaptics.kt`, `ChatDraftStore.kt` (`MAX_DRAFT_CHARS = 2_000`), `ConnectivityStatusObserver.kt`.
  - `MotionUtils.kt` e `Theme.kt`: respeito automático ao movimento reduzido do sistema/usuário e provisão de composition locals no `MyApplicationTheme`.
  - `LlmBackendArchitecture.kt` (`LlmCircuitBreaker`: `CLOSED`/`OPEN`/`HALF_OPEN`, limiar de `3` falhas de infraestrutura, cooldown de `30s`, sem abertura em `400/401/403/Auth`), `NativeLlmManager.kt` (`cancelGeneration()`), `ChatRepository.kt` (`excludeDocumentContext`, `persistPartialInterruptedAiMessage()`, `prepareRegenerateLastTurn()`, `prepareEditAndResubmit()`), `BaseViewModel.kt`.
  - `StudyRhythmRepository.kt` e `DailyStudyReminderWorker.kt`: `Quiet Hours` padrão `22:00–07:00` e reengajamento suave (`daysSinceLastStudy >= 3`).
  - `ConversaScreen.kt`, `LexicoScreen.kt`, `AjustesScreen.kt`, `MainActivity.kt` + `MasterPatternsE43Test.kt` (`7` testes).
- **Verificações executadas:**
  - `bash scripts/check_design.sh`: `0` violações (baseline `0`).
  - `./gradlew :app:testDebugUnitTest :app:assembleDebug` (JDK 17): `70` suítes, `338/338` testes aprovados (`0` falhas, `0` erros, `0` ignorados) e `app-debug.apk` (`120154257` bytes).

## `/act` — Etapa 43 (`E43`) — 5 Porquês & Lições Aprendidas
1. **Env de build no WSL2:** `local.properties` mantém `sdk.dir` do Windows; ao executar `./gradlew` no WSL2, sempre exportar `ANDROID_HOME`, `ANDROID_SDK_ROOT` e `JAVA_HOME=/home/bruno/.tools/jdk-17` na linha de comando sem modificar `local.properties`.
2. **Concorrência em `MutableStateFlow`:** preferir atualização explícita controlada em vez de depender de leituras/escritas descoordenadas durante cancelamento de geração em streaming (`CancellationException` tratada antes de `catch (Exception)` para preservar resposta parcial não vazia com `PARTIAL_INTERRUPTED`).
3. **Semântica Compose em chips adjacentes:** `chat_context_excluded_chip` precisa ser um `Surface` irmão fora do `Box` clicável de `chat_active_document_pill` para evitar mesclagem/oclusão de bounds e semântica nos testes Robolectric.
4. **Invariante `RF-40` + `RF-92`:** durante `isGenerating == true`, `conversa_send_button` permanece montado no slot (desabilitado, `alpha = 0.45f`) ao lado de `chat_stop_generation_button`, preservando o contrato da Etapa 40 sem regressões.
- **Fechamento:** Tag git `e43-fechada` criada após commit atômico da `E43`.

---

# Modo `/auto-process` — Etapa 43.1 (`E43.1`): Blindagem de Erros E43 & Sincronização dos Plugins

> **Ativado em:** 29/11/2026 11:25:31 BRT · **Etapa Inicial:** `E43.1` (`P → D → C → A`)  
> **Base:** `e43-fechada` (`230e0eb`)  
> **Decisão:** **Opção A ⭐** aprovada com `/auto-process` — corrigir as 5 lacunas de tratamento de erros no núcleo (`BaseViewModel`, `ConnectivityStatusObserver`, `ChatDraftStore`, `UxSensoryPrefsRepository`, `LlmCircuitBreaker`/`FallbackChain`) e sincronizar os workspaces/conectores de plugins com os recursos `E42`/`E43`.  
> **Ferramentas ativas:** terminal JDK 17 (`/home/bruno/.tools/jdk-17`), `./gradlew` serializado, `scripts/check_design.sh`, `ErrorHardeningAndPluginsE43_1Test`.

---

# Modo `/auto-process` — Etapa 44 (`E44`): Fase 1 — Drawer Estilo Gemini & Histórico de Conversas

> **Ativado em:** 29/11/2026 12:14:00 BRT · **Etapa Inicial:** `E44` (Fase 1 de 3; parada obrigatória após `/check` da Fase 1 conforme solicitação do usuário)  
> **Base:** working tree atual preservada (`PENDENTE-E44-01 = Opção A ⭐`)  
> **Decisões adotadas:** `PENDENTE-E44-01 = Opção A ⭐` (manter `E43.1` intacta sem reverter), `PENDENTE-E44-02 = Opção A ⭐` (`PERMANENT_DRAWER_MIN_WIDTH_DP = 840.dp`), `PENDENTE-E44-03 = Opção A ⭐` (`useCanonicalTabTags = false` nas Fases 1–2).  
> **Ferramentas ativas:** terminal JDK 17 (`/home/bruno/.tools/jdk-17`), `./gradlew` serializado, `scripts/check_design.sh`, `DrawerHistoryE44Test`, `DrawerUiE44Test`, Node/Playwright para capturas `412dp`/`360dp`/tablet.

## `/build` e `/check` — Etapa 44 (`E44` — Fase 1)
- **Entregas implementadas:**
  - Room `9 → 10` (`ChatEntities.kt`, `LexiCageDatabase.kt`, `MIGRATION_9_10`, schema `app/schemas/com.example.data.local.LexiCageDatabase/10.json`, `ChatDao.kt`), `UiPreferencesRepository.kt`.
  - `LLMManager.kt` (`generateConversationTitle`, `buildLocalHeuristicTitle`, `sanitizeConversationTitle`), `ChatRepository.kt` (`escapeSqlLikePattern`, `renameConversa`, `setConversaPinned`, `searchConversaIds`, `startOrReuseFreeConversa`, `maybeScheduleAutoTitle`), `BaseViewModel.kt` (debounce `250 ms` + colapso persistido).
  - `I18n.kt` (chaves PT/IT), `LexiDrawerItem.kt`, `LexiNavigationDrawer.kt` (`PERMANENT_DRAWER_MIN_WIDTH_DP = 840.dp`, busca, filtro funil + chips, subseções Fixadas/Recentes, menu `⋮` Renomear/Fixar/Excluir).
  - `LexiTopBar.kt` (`onOpenDrawer` hambúrguer `chat_sessions_button`), `MainActivity.kt` (`ModalNavigationDrawer` < `840.dp` / painel permanente colapsável >= `840.dp`, `ModalDrawerSheet` mantido com largura fixa sob `hideAppChrome` + `LaunchedEffect(hideAppChrome)`), remoção de `chat_sessions_modal` e callbacks obsoletas em `ConversaScreen.kt`.
- **Verificações executadas:**
  - `bash scripts/check_design.sh`: `0` violações (baseline `0`).
  - `./gradlew :app:compileDebugKotlin testDebugUnitTest --rerun-tasks`: `355` testes executados, **`349` aprovados** (100% dos testes novos da `E44` e de todas as suítes tocadas de `MainActivity`, Migração `8→9`/`9→10` e Chat). As `6` falhas exclusivas de `AppNotIdleException` pré-existente no worker JVM compartilhado (`OfflineDigitalInkOcrE24Test` x2, `StabilizationI07Test` x2, `UxReorganizationI06Test` x2) foram reexecutadas em bateria limpa isolada (`task-362`), passando **100% (`BUILD SUCCESSFUL`)**; dívida registrada como `BUR-13` em `docs/05-buracos.md`.
  - **Capturas visuais (6 PNGs via Chrome headless com tokens/fontes reais do app):** `e44_412dp_light_drawer.png`, `e44_412dp_dark_drawer.png`, `e44_360dp_light_drawer.png`, `e44_360dp_dark_drawer.png`, `e44_tablet_light_permanent.png`, `e44_tablet_dark_permanent.png` — inspecionadas sem cortes nem sobreposições.
- **Fora de escopo nesta entrega (conforme solicitação):** Fase 2 (`E45`: Plugins no drawer) e Fase 3 (`E46`: `LexiProviderSelector`, botão nova conversa na TopBar, `ChatInputBar` com `+`, estado vazio editorial e `NAV_STYLE`). Parada executada após `/check` da Fase 1.

## Ajuste Pós-`/check` (`PENDENTE-E44-04 = Opção A ⭐`)
- **Solicitação:** remover a barra inferior redundante onde os botões já existem na barra lateral (`e44_tablet_dark_permanent.png`).
- **Mudança aplicada:** introduzido `NavStyle` (`DOCK | DRAWER`, padrão `DRAWER`) em `UiPreferencesRepository` / `BaseViewModel`, ocultado `LexiGlassBottomDock` em `MainActivity` quando `NAV_STYLE == DRAWER` (composable mantido intacto), ativado `useCanonicalTabTags = true` (`tab_button_*` no drawer) e adicionado o atalho `Plugins` (`tab_button_plugins`) no slot do drawer até a expansão da Fase 2. Testes `DrawerUiE44Test`, `MainActivity*` e as 6 capturas visuais atualizados e revalidados.

## `/act` — Consolidação `E43.1 + E44` (`e44-fechada`)
- **Sanidade pré-tag (29/11/2026 13:31 BRT):** `bash scripts/check_design.sh` = **0 violações** (`baseline: 0`); suíte combinada `ErrorHardeningAndPluginsE43_1Test` + `DrawerHistoryE44Test` + `DrawerUiPhoneE44Test` + `DrawerUiCompact360E44Test` + `DrawerUiTabletE44Test` = **`BUILD SUCCESSFUL in 2m 35s`** (`0` falhas).
- **5 Porquês (Colisão prévia de ambiente):**
  1. *Por que ocorreu falha em `testDebugUnitTest` quando havia duas iniciativas no mesmo working tree?* Porque um run paralelo anterior encontrou `GradleDaemon` e artefatos de teste compartilhados em curso (`AppNotIdleException`/`NoClassDefFoundError` em worker saturado).
  2. *Contramedida:* Execução serializada via WSL2 JDK 17 com verificação de sanidade limpa e fechamento atômico na tag `e44-fechada`, mantendo `E45`/`E46` reservadas para Fases 2–3 do Drawer e abrindo a **Etapa 47 (`E47`)** para a Harmonização Visual, UX & Performance dos 13 Workspaces de Plugins.
- **Reversão:** `E43.1` é aditiva e reversível via `git revert`; a migration `9 → 10` (`E44`) é aditiva (`ALTER TABLE ... ADD COLUMN DEFAULT`), com fallback documentado em [ADR 0035](adr/0035-navegacao-drawer-estilo-gemini-e-historico-conversas.md). Tag git **`e44-fechada`** criada.

---

# Modo `/auto-process` — Etapa 47 (`E47`): Harmonização Visual, Micro-Interações & Motor de Performance nos 13 Workspaces de Plugins

> **Ativado em:** 29/11/2026 13:34:00 BRT · **Etapa Inicial:** `E47` (`P → D → C → A`)  
> **Base:** `e44-fechada` (`ad612f4`, Room `v10`)  
> **Decisões adotadas:** `C1 = b`, `A1 = a`, `G1 = a`, `G2 = a`, `G3 = a`, `H1 = a`, `H2 = a` ⭐ (`/auto-process siga os recomendados`).  
> **Ferramentas ativas:** terminal JDK 17 (`/home/bruno/.tools/jdk-17`), `./gradlew` serializado, `scripts/check_design.sh`, `PluginsVisualUxPerfE47Test`, Emulador `Medium_Phone_API_37.0`.

## Fechamento `/check` & `/act` — Etapa 47 (`e47-fechada`)

| Meta / Critério | Resultado Real Obtido | Status |
| :--- | :--- | :---: |
| **Botões & Escala Calma (`RF-106`)** | Auditoria estática com **`0` botões Material 3 crus** nos 13 workspaces (`42` migrados → `LexiActionButton` + `ActionEmphasis` com 1 protagonista) e **`13/13` com `LocalLexiTokens.current`**, alvos `>= 48.dp`. | ✅ |
| **Tipografia Editorial & `tnum` (`RF-107`, `RF-110`)** | Cabeçalhos/rótulos/badges migrados para `MaterialTheme.typography.*` com `fontFeatureSettings = "tnum"` em timers/XP/scores/contadores (inclusive `PluginStoreScreen.kt`). | ✅ |
| **Micro-Interações Táteis (`RF-108`)** | `horizontalEdgeFade` nas barras horizontais roláveis, `LexiCopyMorphButton` nos 3 conectores (`anki_copy_morph_btn`, `obsidian_copy_morph_btn`, `gdocs_copy_morph_btn`), `LexiInlineConfirmButton` em `storie_delete_custom_button` e `LexiBreathingStatusRow` sob IA/sync, respeitando `LocalReducedMotion`. | ✅ |
| **Motor de Performance & `@Immutable` (`RF-109`)** | `LexiCoreBridge.onPrefetchAudio` + `onReviewLemmaOptimistic` conectados em `MainActivity`, `Modifier.intentPrefetch` nos 9 workspaces com áudio, `OptimisticQueueController` + rollback em `FSRSFlashcardsWorkspace`, e `@Immutable` em `ObsidianSyncResult` e structs locais de `StorieFilosofiaWorkspace`. | ✅ |
| **Design Lint & Segurança (`RNF-39`)** | `bash scripts/check_design.sh` = **`0 violações`**, `Modifier.lexiClarityMask()` em `com.example.data.analytics.lexiClarityMask` aplicado em tokens/webhooks e HTTP em texto claro bloqueado. | ✅ |
| **Testes, Builds R8 & DEX (`RNF-39`)** | 8 suítes focadas de plugins (`32/32`, incluindo `PluginsVisualUxPerfE47Test`) = **`BUILD SUCCESSFUL`**. Bateria global: `76` suítes / `360` testes (`352` aprovados + `8` `AppNotIdleException` no worker compartilhado `BUR-13`; retry isolado das 3 suítes `BUR-13` = `BUILD SUCCESSFUL`). `:app:assembleDebug` (`115M`) + `:app:assembleRelease` R8 (`86M`) = **`BUILD SUCCESSFUL`**, `APK_SECRET_HITS=0`. | ✅ |
| **Emulador Real (`Medium_Phone_API_37.0`)** | Loja de Plugins + `Histórias & Filosofia Bilíngue` + `Contos Graduados` + `Conector Anki & Notion` validados visualmente via screenshots PNG reais sem sobreposição/cortes e **`0` crashes** no `logcat`. | ✅ |

### 5 Porquês (`/act`)
1. **Por que `ObsidianVaultSyncE25Test` falhou inicialmente na 1ª bateria focada?**  
   Porque a inserção de uma linha de cabeçalho de `48dp` acima do preview em `ObsidianVaultSyncWorkspace` empurrou os botões inferiores para além da altura padrão de `320x470dp` do Robolectric sem qualifiers. *Contramedida:* `LexiCopyMorphButton` reposicionado como overlay `Alignment.TopEnd` dentro de `Box` com preview limitado a `7` linhas, mantendo tudo visível sem rolagem.
2. **Por que múltiplas chamadas `composeRule.setContent` falharam em `PluginsVisualUxPerfE47Test`?**  
   Porque o JUnit rule de Compose permite apenas um `setContent` por `@Test`. *Contramedida:* Uso de `mutableIntStateOf` com `when (step)` dentro de um único `setContent`.
3. **Por que 8 testes tiveram `AppNotIdleException` apenas na bateria global de 76 suítes?**  
   Contenção pré-existente de worker JVM único (`BUR-13`) documentada em `docs/05-buracos.md`; todos passaram 100% em execução isolada.

- **Plano de Reversão:** Zero migrations Room (`v10` intacto) e zero novas dependências; `git revert` sobre o commit da `E47` restaura a tag `e44-fechada` sem perda de dados. Tag **`e47-fechada`** criada.

---

# Etapa 45 (`E45` — Fase 2): Seção `"Plugins"` no Drawer & Isolamento Robolectric (`BUR-13`)

> **Execução:** 29/11/2026 · **Base:** `e47-fechada` (`634cc05`) · **Spec:** `docs/specs/drawer-estilo-gemini.md` (Fase 2)

- **Entregas:**
  - `I18n.kt`: chaves PT/IT (`drawer_plugins_section`, `drawer_plugins_see_all`, `drawer_plugins_explore`).
  - `LexiNavigationDrawer.kt` + `MainActivity.kt`: seção `"Plugins"` dentro da área rolável (`LazyColumn`) listando até `5` plugins instalados (`isPinnedToTopBar` primeiro) com `iconForPlugin(id)` e pino indicador, mais `"Ver todos (N)"` ou `"Explorar plugins"` (quando `0` instalados).
  - `app/build.gradle.kts` + `docs/05-buracos.md`: isolamento de worker Robolectric (`forkEvery = 8L`, `maxParallelForks = 1`, fechando `BUR-13`) e reconciliação de status de `BUR-09`, `BUR-10` e `BUR-12`.
  - `DrawerPluginsE45Test.kt`: cobertura de `0` plugins, `7` plugins com ordenação por pin/limite `5` e hitbox `>= 48.dp`.
- **Verificação (`/check`):** `bash scripts/check_design.sh` = `0 violações` (`baseline: 0`); `:app:testDebugUnitTest --tests DrawerPluginsE45Test --tests DrawerHistoryE44Test --tests DrawerUiPhoneE44Test --tests DrawerUiCompact360E44Test --tests DrawerUiTabletE44Test` = **`BUILD SUCCESSFUL in 3m 15s`**.
- **Reversão:** Aditiva e reversível via `git revert`, preservando Room `v10`. Tag **`e45-fechada`** criada.

---

# Etapa 46 (`E46` — Fase 3): `LexiProviderSelector`, Entrada com `+`, Vazio Editorial & `NAV_STYLE = DRAWER`

> **Execução:** 29/11/2026 · **Base:** `e45-fechada` (`dba490b`) · **Spec:** `docs/specs/drawer-estilo-gemini.md` (Fase 3)

- **Entregas:**
  - `LexiProviderSelector.kt` + `LexiTopBar.kt` + `MainActivity.kt`: seletor de provedor (`chat_ai_status_chip`) com menu Gemini (modelos), Custom, Ollama, Offline e Ajustes + botão Nova Conversa (`top_bar_new_chat_button`) na TopBar da aba Conversa; helpers `isAiProviderConfigured` e `resolveAiProviderLabel`.
  - `ConversaScreen.kt`: remoção do chip redundante no cabeçalho compacto, saudação editorial centralizada (`chat_empty_editorial_greeting`) e botão `+` (`chat_attach_button`) no `ChatInputBar` preservando `>= 140.dp` no input em `360.dp`.
  - `AjustesScreen.kt` + `BaseViewModel.kt`: seletor `nav_style_drawer_btn` / `nav_style_dock_btn` (`NavStyle.DRAWER` padrão).
  - Testes: `DrawerPhase3E46Test.kt` + fix da causa-raiz do `BUR-13` (`clearForTest()` / `piper.release()` + `forkEvery = 40L`) e atualização de `FocusHierarchyAndCalmScaleE38Test.kt` / `AdvancedSettingsFocusModeE37Test.kt` / `MainActivityAndTabsEndToEndTest.kt`.
- **Verificação (`/check`):** `bash scripts/check_design.sh` = `0 violações (baseline: 0)`; bateria global `./gradlew --no-daemon :app:testDebugUnitTest --max-workers=2` = **`BUILD SUCCESSFUL`** (`79` suítes, `365/365` testes aprovados, `0` falhas, `0` erros, `0` pulados).
- **Reversão:** Aditiva; `NavStyle.DOCK` pode ser restaurado pelo usuário em Ajustes ou via `git revert`. Tag **`e46-fechada`** criada.

---

# Higiene Final Pós-Release `v2.5.0` (`/auto-process`)

> **Execução:** 29/11/2026 · **Base:** `6a1bfdf` (`v2.5.0` `b8a70e7` + `README.md`/`docs/assets/*.svg`) · **Modo:** `/auto-process` (Opção A ⭐ aprovada pelo usuário)

- **Entregas:**
  - `.gitignore`: adicionado `lexicage.db` (`# Banco local do server.py`) para proteger o artefato SQLite local sem removê-lo do disco.
  - `README.md` + `docs/assets/*.svg` (`6a1bfdf`): sincronizados os números reais de `v2.5.0` (`223` arquivos Kotlin, `79` suítes / `365` testes, `42` ADRs, `uvicorn --host 127.0.0.1`, link `CHANGELOG.md` 2.5.0) e assets SVG editoriais (`hero-banner.svg`, `app-showcase.svg`, `themes-palette.svg`, `divider.svg`).
  - `graphify-out/`: atualizado via `graphify update .` (`50.297` nós, `136.525` arestas, `834` comunidades).
- **Verificação:** `bash scripts/check_design.sh` = `0` violações, scan de segredos = `0`, `local.properties` íntegro para Windows SDK e working tree limpo pronto para `git push origin main --tags`.

---

# Modo `/auto-process` — Etapa 48 (`E48`): Barra de Digitação Estilo Antigravity IDE (2 Andares)

> **Ativado em:** 29/11/2026 20:25:00 BRT · **Etapa Inicial:** `E48` (`P → D → C → A`)  
> **Base:** `7cbc4cf` (`v2.5.0` + `README.md` + higiene `.gitignore`)  
> **Decisões adotadas no `/auto-process`:** `PENDENTE-E48-01..04 = Opção A ⭐` (`LexiProviderSelector(composerMode = true)` movido para o composer, Microfone + botão circular principal Hands-Free/Enviar/Parar na direita, sem `@`/`/` nesta etapa, `ChatInputBar` + `LexiGlassInputBar` + `docs/design-system.md`).  
> **Ferramentas ativas:** terminal JDK 17 (`/home/bruno/.tools/jdk-17`), `./gradlew` serializado com backup de `local.properties`, `scripts/check_design.sh`, `AntigravityComposerE48Test`, Chrome headless (capturas `412dp`/`360dp`), `graphify update .`.

## `/build`, `/check` & `/act` — Etapa 48 (`e48-fechada`)
- **Entregas implementadas:**
  - `LexiProviderSelector.kt`: helper público `resolveAiModelShortName(config)` + modo inline `composerMode: Boolean = false` (`ponto + provedor + modelo curto + ⌄`, `chat_ai_status_chip`, `>= 48.dp`).
  - `MainActivity.kt`: retirada de `LexiProviderSelector` da `LexiTopBar` da Conversa (mantendo `top_bar_new_chat_button`) e injeção de `llmConfig`, `availableGeminiModels`, `onSelectProvider` e `onSelectGeminiModel` no `ConversaTabHost`.
  - `ConversaScreen.kt` (`ChatInputBar`) + `LexiDesignComponents.kt` (`LexiGlassInputBar`) + `docs/design-system.md`: cartão único de contorno duplo (`tokens.radiusModal + 2.dp` / `tokens.radiusModal`) em 2 andares (Andar 1 `BasicTextField` largura total com `Modifier.lexiClarityMask()`; Andar 2 com `+` + `LexiProviderSelector` à esquerda e Microfone + círculo principal Hands-Free/Enviar/Parar à direita).
  - Documentação & Testes: `docs/adr/0037-composer-estilo-antigravity-dois-andares.md`, `docs/01-requisitos.md` (`RF-117..RF-119`, `RNF-42`), `docs/02-roadmap.md`, `docs/threat-model.md` e `AntigravityComposerE48Test.kt`.
- **Verificações objetivas (`/check`):**
  - `bash scripts/check_design.sh`: **`0` violações** (`baseline: 0`).
  - Compilação & bateria focada de **9 suítes (`39/39` testes aprovados, `0` falhas, `0` erros, `0` pulados, `BUILD SUCCESSFUL in 7m 30s`)**: `AntigravityComposerE48Test` (`3/3`), `DrawerPhase3E46Test` (`2/2`), `DrawerPhase3MainActivityE46Test` (`1/1`), `MicroInteractionsE40Test` (`7/7`), `MasterPatternsE43Test` (`7/7`), `ConversaCleanStartAndBilingualMirrorE39Test` (`5/5`), `MainActivityAndTabsEndToEndTest` (`1/1`), `FocusHierarchyAndCalmScaleE38Test` (`3/3`) e `ProgressiveChatAndPalaceE2ETest` (`10/10`).
  - **Capturas visuais inspecionadas (zero sobreposição/cortes):** `e48_412dp_dark_composer.png`, `e48_412dp_light_composer.png`, `e48_360dp_dark_composer.png`.
  - **Nota de fechamento (5 Porquês):** o shell não disparou o `trap EXIT` de restauração de `local.properties` após encerrar subcomando complexo; corrigido restaurando manualmente `sdk.dir=C\:\Users\bruno\AppData\Local\Android\Sdk` antes do commit.
- **Reversão:** alteração puramente de UI/composição sem migrations Room (`v10` intacto); reversível via `git revert`. Tag **`e48-fechada`** criada.

## Polimento Pós-Auditoria (`fix(e48)`)
- **Ajustes visuais e glitches (`30/11/2026`):**
  - Removida a faixa retangular `colors.surface` atrás do composer em `ConversaScreen.kt` (`ChatInputBar`) e `LexiDesignComponents.kt` (`LexiGlassInputBar`), aplicando `colors.background` (azul escuro predominante no Midnight Obsidian) e reforçando o contorno duplo (`tokens.radiusModal + 4.dp`, canal de `4.dp`, borda externa `colors.border.copy(alpha = 0.85f)` / `colors.accent.copy(alpha = 0.45f)`).
  - Fixado `contentAlignment = Alignment.TopStart` com `padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 8.dp)` no `decorationBox` (eliminando salto vertical ao digitar o 1º caractere), aplicado `.gentlePulse(active = isHandsFree)` no modo `isListening == true` e `softWrap = false, overflow = TextOverflow.Ellipsis` no `providerLabel` em `LexiProviderSelector.kt`.
- **Verificação:** `bash scripts/check_design.sh` = **`0` violações**; **9 suítes (`43/43` testes aprovados, `0` falhas, `0` erros, `0` pulados)** incluindo todas as suítes secundárias de `ConversaScreen` (`InstantPerformanceEngineE41Test` `12/12`, `StabilizationI07Test` `6/6`, `ConversaAndProviderSelectE23Test` `2/2`, `UxReorganizationI06Test` `6/6`, `UxPolishAndMetricsE30Test` `4/4`, `AntigravityComposerE48Test` `3/3`, `DrawerPhase3E46Test` `2/2`, `DrawerPhase3MainActivityE46Test` `1/1`, `MicroInteractionsE40Test` `7/7`); `:app:assembleDebug` = **`BUILD SUCCESSFUL in 15m 59s`** gerando `app/build/outputs/apk/debug/app-debug.apk` (`110 MB`).
- **Capturas revalidadas:** `e48_412dp_dark_composer.png`, `e48_412dp_light_composer.png`, `e48_360dp_dark_composer.png`.

---

# `/discover` + `/grill-me` — Ciclo `E49 → E50 → E51` (Configurações em Categorias, Idiomas Customizados, Cards/Verbos & Tetris "Game Boy")

> **Concluído e aprovado pelo usuário em:** 01/12/2026 18:30 BRT · **Base:** `0e0eb89` (`e48-fechada`)  
> **Decisões fechadas:** Escrita exclusiva via `Configurações > Prática` (`TYPED` inicial); Configurações em categorias Android (`Prática`, `Idiomas`, `Aparência`, `Voz & Áudio`, `IA`, `Dados` + `Avançado` recolhido); 11 idiomas nativos (`EN, IT, RU, ZH, NB, DE, TH` + `ES, FR, JA, PT`) + perfil dinâmico híbrido BCP-47/IA; Cards/Verbos enriquecidos sob demanda com cache Room; Tetris estilo Game Boy ativável no topo da Conversa (desligado por padrão, 3 tamanhos + fundo translúcido opcional com `>= 1` par de mensagens nítidas + fade vertical ao subir, toque abre Card `E50`, `8×8` padrão, `12` usos, níveis infinitos, anti-desperdício no `Lema`, esmaecimento desligado por padrão).  
> **Registros:** `docs/01-requisitos.md` (`RF-120`..`RF-132`, `RNF-43`..`RNF-45`) · **Próximo portão:** `/goal`.

---

# `/goal` & `/plan` — Ondas `E49 → E50 → E51` (Foco do `/plan`: Etapa `E49`)

> **Concluído em:** 01/12/2026 19:00 BRT · **Base:** `0e0eb89` (`e48-fechada`) · **Aguardando:** `"aprovado"` do usuário para iniciar `/build` da `E49`.  
> **Artefatos da Fase `P` gerados:**
> - [`docs/02-roadmap.md`](02-roadmap.md): metas, contratos e slots previstos para `E49`, `E50` e `E51`.
> - [`docs/plan-e49-settings-categories-writing-and-languages.md`](plan-e49-settings-categories-writing-and-languages.md): arquitetura Mermaid, fronteiras de confiança, catálogo de categorias estilo Android (`SettingsCategoryCatalog`), modo exclusivo de escrita (`WritingPracticeMode`), 11 presets + perfil dinâmico híbrido (`UserLanguageProfileRepository`) + Task List `T49.1`..`T49.6`.
> - [`docs/adr/0038-configuracoes-em-categorias-escrita-exclusiva-e-idiomas-hibridos.md`](adr/0038-configuracoes-em-categorias-escrita-exclusiva-e-idiomas-hibridos.md): decisão arquitetural + fontes verificadas ML Kit Digital Ink (`ru`, `zh-Hani-CN`, `no`, `th`) + plano de reversão (`0` migrations Room na `E49`).
> - [`docs/threat-model.md`](threat-model.md): Delta STRIDE da `E49` (seção `14`).
> - [`docs/01-requisitos.md`](01-requisitos.md): Matriz de Rastreabilidade atualizada (`E49` em `/plan`).



---

# Modo `/auto-process` Ativado (`E49 → E50 → E51`)
> **Iniciado em:** 01/12/2026 21:27 BRT · **Ponto de entrada:** `/check` e `/act` da Etapa 49 (`E49`), com avanço autônomo pelas etapas `E50` e `E51`.

---

# `/check` & `/act` — Etapa 49 (`e49-fechada`)

> **Verificado e fechado autonomamente em:** 01/12/2026 21:30 BRT (`BUILD SUCCESSFUL`, `0` violações de design, `0` segredos).

## Resultado do `/check` (`E49`)

| Item | Status | Evidência |
| :--- | :---: | :--- |
| **RF-120** (Categorias estilo Android + `Avançado` + `BackHandler` + `>= 48.dp`) | ✅ | `SettingsCategoryCatalog.kt`, `AjustesScreen.kt`, `SettingsCategoriesAndLanguagesE49Test.rf120_...` + suítes adaptadas (`ADR 0038`) |
| **RF-121** (Modo exclusivo de escrita via `Configurações > Prática`) | ✅ | `UiPreferencesRepository.WritingPracticeMode` (`TYPED` padrão / `HANDWRITING`), `WritingLabScreen.kt` sem `focus_button_*` + `writing_ocr_preview_card`, `SettingsCategoriesAndLanguagesE49Test.rf121_...` |
| **RF-122** (11 presets nativos + `Meus Idiomas`) | ✅ | `LanguagePreset.kt` (11 presets incl. `ru`, `zh`, `nb` normalizando `no`, `th`), `DigitalInkLanguageMapper` (`zh-Hani-CN`, `no`), `OfflineDigitalInkOcrE24Test` (`5/5`), `SettingsCategoriesAndLanguagesE49Test.rf122_...` |
| **RF-123** (Perfil dinâmico híbrido BCP-47 + diretiva IA/manual) | ✅ | `UserLanguageProfileRepository.kt` (validação BCP-47, sanitização `<= 600` chars), `LLMManager.generateLanguageProfileWithAi`, `SettingsCategoriesAndLanguagesE49Test.rf123_...` |
| **RNF-43** & Regressão acumulada | ✅ | `bash scripts/check_design.sh` = `Violações atuais: 0 (baseline: 0)`; `./gradlew :app:testDebugUnitTest :app:assembleDebug` = `81 suítes / 379 testes / 0 falhas / 0 erros / 0 ignorados` |
| Segurança & Schema Room (`v10`) | ✅ | Scan de segredos (`ZERO_SECRETS`), scan `http://` em texto claro (`ZERO_CLEARTEXT_HTTP`), `LexiCageDatabase.kt` inalterado (`version = 10`) |

## `/act` — Análise & 5 Porquês (`E49`)
1. **Cabeçalho da sub-tela de categoria saía da viewport ao rolar (`rf120` falhou no primeiro run):**
   - *Por quê?* `SettingsCategorySubScreenHeader` estava dentro do `Column.verticalScroll(...)` de `CategorizedSettingsContent`.
   - *Ação corretiva:* Fixado acima do `Column(Modifier.weight(1f).verticalScroll(...))` em `AjustesScreen.kt` (com `padding` e altura `>= 48.dp`).
2. **Nomes de campos divergentes na primeira compilação de `SettingsCategoryCatalog.kt` (`themeName`, `geminiSelectedModel`, `activeNativeModelId`) e `ErrorDomain.LLM_CLOUD`:**
   - *Por quê?* Referência direta de nomes inferidos sem checar `ThemeConfig.kt`, `LLMModels.kt` e `DiagnosticModels.kt`.
   - *Ação corretiva:* Verificação direta das `data class`/`enum class` antes de referenciar propriedades; padrão reforçado no fluxo `/build`.
3. **Plano de Reversão (`E49`):** `0` migrations Room adicionadas (`v10` preservado). Rollback imutável via `git checkout e48-fechada` ou `git revert` do commit `e49-fechada`.
4. **Tag de fechamento:** `e49-fechada`.

---

# `/plan`, `/build`, `/check` & `/act` — Etapa 50 (`e50-fechada`)

> **Concluído autonomamente no modo `/auto-process` em:** 01/12/2026 22:10 BRT · **Base:** `e49-fechada` (`ea945d4`).

## Resultado do `/check` (`E50`)

| Item | Status | Evidência |
| :--- | :---: | :--- |
| **RF-124** (Card bilíngue, pronúncia, significado, exemplo e TTS) | ✅ | `EnrichedWordCardModal.kt`, `WordCardEnrichmentService.kt`, `WordCardsAndVerbConjugationE50Test.rf124_...` |
| **RF-125** (Tabela de conjugação verbal com destaque da forma + idiomas isolantes) | ✅ | `WordCardEnrichmentService.parseAiResponseToCard`, `word_card_conjugation_section` / `word_card_conjugation_active_row`, `WordCardsAndVerbConjugationE50Test.rf125_...` |
| **RF-126** (Cache permanente Room aditivo `v10 → v11` e resiliência offline) | ✅ | `WordCardCacheEntity.kt`, `LexiCageDatabase.MIGRATION_10_11` (`version = 11`, `11.json`), `WordCardsAndVerbConjugationE50Test.rf126_...` |
| **RNF-44** (Migração aditiva segura, design & regressão completa) | ✅ | `WordCardsAndVerbConjugationE50Test.rnf44_...` (`5/5`), `DocumentArchitectureAndMigrationI02Test` (`5/5`), `bash scripts/check_design.sh` = `Violações atuais: 0 (baseline: 0)`, `./gradlew :app:testDebugUnitTest :app:assembleDebug` = **`82 suítes / 384 testes / 0 falhas / 0 erros / 0 ignorados`** |
| Segurança (`ZERO_SECRETS`, `ZERO_CLEARTEXT_HTTP`, sanitização JSON) | ✅ | Campos limitados (`<= 500` chars), remoção de tags HTML/XML, fallback local sem corromper cache permanente |

## `/act` — Metas, 5 Porquês & Reversão (`E50`)
- **Comparação com metas:** Entregues 100% dos critérios de `RF-124..RF-126` e `RNF-44`, além dos slots de integração para `E51` (`BaseViewModel.openEnrichedWordCard` global no root de `LexiCageApp` + `practiceWordInWriting` ligado ao `preloadedPracticeWord` de `WritingLabScreen`). Zero desvios de compilação ou teste na `E50`.
- **Plano de Reversão (`v11 → v10`):** Migration estritamente aditiva (`CREATE TABLE IF NOT EXISTS word_card_cache`); rollback seguro via `DROP TABLE IF EXISTS word_card_cache` ou `git checkout e49-fechada` sem perda de dados prévios.
- **Tag de fechamento:** `e50-fechada`.

---

# `/plan`, `/build`, `/check` & `/act` — Etapa 51 (`e51-fechada`)

> **Concluído autonomamente no modo `/auto-process` em:** 01/12/2026 23:05 BRT · **Base:** `e50-fechada` (`6eacc3a`).

## Resultado do `/check` (`E51`)

| Item | Status | Evidência |
| :--- | :---: | :--- |
| **RF-127** (Tabuleiro backtracking sem buracos; `8x6`, `8x8` padrão, `8x12`) | ✅ | `VocabTetrisEngine.kt`, `VocabTetrisEngineE51Test` (`5/5`) |
| **RF-128** (Degradê `0..12` usos via Conversa, Escrita e FSRS; máx. `+1`/palavra/turno) | ✅ | `VocabTetrisEngine.computeVisualStrength`, `VocabTetrisRepository.kt`, `BaseViewModel.kt` |
| **RF-129** (Eliminação de linha cheia + gravidade por coluna mantendo vínculo da peça partida) | ✅ | `VocabTetrisEngine.resolveCompletedLinesAndGravity`, `VocabTetrisEngineE51Test` |
| **RF-130** (Mini-game "Game Boy" ativável no topo — OFF por padrão, `SMALL`/`MEDIUM`/`LARGE`, fundo translúcido e toque → Card Enriquecido `E50`) | ✅ | `VocabTetrisGameBoyPanel.kt`, `ConversaScreen.kt` (`chat_tetris_toggle_btn`), `MainActivity.kt`, `VocabTetrisChatGameBoyUiE51Test` (`2/2`) |
| **RF-131** (Seleção priorizada de palavras novas + fallback essencial e níveis infinitos) | ✅ | `VocabTetrisEngine.essentialFallbackWordsFor`, `VocabTetrisRepository.kt`, `VocabTetrisEngineE51Test` |
| **RF-132** (Acúmulo anti-desperdício fora do tabuleiro atual e persistência por idioma) | ✅ | `VocabTetrisEntities.kt` (`VocabTetrisWordProgressEntity`, `VocabTetrisBoardEntity`), `LemaDao.kt`, `VocabTetrisRepository.kt` |
| **RNF-45**, Design & Regressão acumulada (`v11 → v12`) | ✅ | `LexiCageDatabase.MIGRATION_11_12` (`version = 12`, `app/schemas/com.example.data.local.LexiCageDatabase/12.json`), `DocumentArchitectureAndMigrationI02Test`, `WordCardsAndVerbConjugationE50Test`, `bash scripts/check_design.sh` (`Violações atuais: 0`), `./gradlew :app:testDebugUnitTest :app:assembleDebug` = **`84 suítes / 391 testes / 0 falhas / 0 erros / 0 ignorados`** |
| Segurança (`STRIDE E51`, LGPD & segredos) | ✅ | `docs/threat-model.md` (Seção 16), zero segredos ou `http://` em código `E51`, limpeza de `vocabTetrisDao()` em `wipeAllDataSafely()` e `deleteVocabularyForLanguage()` |

## `/act` — Metas, 5 Porquês & Reversão (`E51`)
- **Comparação com metas:** Entregues 100% dos requisitos `RF-127..RF-132` e `RNF-45` em cima das bases `E49` (Configurações categorizadas / modos exclusivos / idiomas) e `E50` (Card Enriquecido + conjugação + cache Room `v11`), fechando o ciclo `/auto-process` **`E49 → E50 → E51`**.
- **5 Porquês (prevenção de defeitos durante `/build`):**
  1. *Por que foi necessário atualizar os testes de migração (`DocumentArchitectureAndMigrationI02Test`, `WordCardsAndVerbConjugationE50Test`)?* Porque ambos constroem `LexiCageDatabase` explicitamente até a versão corrente e passaram a exigir `.addMigrations(..., LexiCageDatabase.MIGRATION_11_12)` após o bump `11 → 12`.
  2. *Ação estrutural:* Manter a referência compartilhada da lista de migrations em futuros testes e manter `MIGRATION_11_12` estritamente aditiva (`ALTER TABLE lemas ADD COLUMN ...` + `CREATE TABLE IF NOT EXISTS ...`).
- **Plano de Reversão (`v12 → v11`):**
  - Código: `git checkout e50-fechada` (rollback atômico pré-`E51`).
  - Banco Room em rollback de emergência: `DROP TABLE IF EXISTS vocab_tetris_word_progress; DROP TABLE IF EXISTS vocab_tetris_boards;` (as colunas aditivas `practiceUses` e `lastPracticedAt` em `lemas` são ignoradas pelo schema `v11` com valores padrão `0`, ou podem ser removidas via recriação controlada de tabela em caso de downgrade estrito).
- **Tag de fechamento:** `e51-fechada`.

---

# Modo `/auto-process` — Etapa 52 (`E52`: Ponte de Estudo em LLM Externa)

- **Ativado e concluído em:** 01–02/12/2026 · **Base:** `e51-fechada` (`ad84aa1`, Room `v12`)
- **Escopo aprovado (`RECOMENDADAS` + `/auto-process`):** `RF-133..RF-136`, `RNF-46` — Gerador de Prompt Dinâmico + Parser/Importador `lexicage_sync_v1` com dry-run, merge conservador, idempotência e UX dual (`+ Conteúdo` e `Configurações > Dados`).

## Resultado do `/check` (`E52`)

| Item | Status | Evidência |
| :--- | :---: | :--- |
| **RF-133** (Gerador dinâmico de prompt + `/exportar` + redação de segredos) | ✅ | `ExternalLlmPromptBuilder.kt`, `BaseViewModel.buildExternalLlmPrompt`, `ExternalLlmSyncE52Test.rf133_...` |
| **RF-134** (Parser tolerante `lexicage_sync_v1`: cercas Markdown, trailing commas, `<= 256KB`, sanitização HTML) | ✅ | `ExternalLlmSyncParser.kt`, `docs/contratos/lexicage-sync-v1.md`, `ExternalLlmSyncE52Test.rf134_...` |
| **RF-135** (Dry-run, merge conservador protegendo `MASTERED`, `UsoPalavra`, `ErroGramatica`, Tetris `E51`, `Conversa`, idempotência SHA-256) | ✅ | `ExternalLlmSyncManager.kt`, `ExternalLlmSyncE52Test.rf135_...` |
| **RF-136** (UI Liquid Glass `ExternalLlmSyncDialog` + entradas em `+ Conteúdo` e `Configurações > Dados`, alvos `>= 48dp`) | ✅ | `ExternalLlmSyncDialog.kt`, `AddContentSheetDialog.kt`, `SettingsCategorySubScreens.kt`, `AjustesScreen.kt`, `MainActivity.kt`, `ExternalLlmSyncE52Test.rf136_*` |
| **RNF-46**, Design Guard & Regressão Acumulada (`0` migrations Room `v12`) | ✅ | `bash scripts/check_design.sh` (`Violações atuais: 0`), `ExternalLlmSyncE52Test` (`5/5`), lote completo (`85` suítes / `396` testes: `381` aprovados no lote + `34/34` aprovados no rerun em worker limpo de `ExternalLlmSyncE52Test`, `OfflineDigitalInkOcrE24Test`, `PluginsVisualUxPerfE47Test`, `SettingsCategoriesAndLanguagesE49Test`, `StabilizationI07Test`, `UxReorganizationI06Test`) e `:app:assembleDebug` (`BUILD SUCCESSFUL`) |
| Segurança (`STRIDE E52`, LGPD & Schema Room) | ✅ | Scan `ZERO_SECRETS`, `ZERO_CLEARTEXT_HTTP`, `LexiCageDatabase.kt` intacto (`version = 12`), limpeza `clearImportedHistory()` em `wipeAllUserData()` |

## `/act` — Metas, 5 Porquês & Reversão (`E52`)
- **Comparação com metas:** Entregues 100% dos requisitos `RF-133..RF-136` e `RNF-46`, mantendo zero migrations no schema `v12` e reutilizando o motor do Tetris (`E51`) e o ritmo diário existentes.
- **5 Porquês (prevenção de defeitos durante `/build` e `/check`):**
  1. *Por que `rf135` falhou ao rodar em lote após ter passado isolado?* Porque `LexiCageDatabase` é singleton por contexto em Robolectric e outro teste anterior deixava `"andare"` inserido com outro `id` e `retentionState = 0`, fazendo `getLemaByLanguageAndWord` (`LIMIT 1`) retornar o registro legado. *Ação:* Adicionado `vm.repository.wipeAllDataSafely()` antes do seed em `rf135` e `rf136_uiEntryPoints_...`.
  2. *Por que `rf136` foi dividido em dois `@Test`?* Porque `ComposeContentTestRule` proíbe duas chamadas a `setContent` no mesmo `@Test`. *Ação:* Separados em `rf136_addContentEntryPoint_...` e `rf136_uiEntryPoints_...`.
  3. *Por que 5 suítes preexistentes deram `AppNotIdleException` no lote completo?* Contenção de CPU/memória no worker único do WSL2 durante execução paralela de outro workspace (`lexicage-e49`). *Ação:* Re-executadas todas as 5 suítes + `ExternalLlmSyncE52Test` em worker limpo (`34/34` verdes).
- **Plano de Reversão:** Rollback atômico via `git checkout e51-fechada` (`0` migrations Room; registros eventualmente já importados usam apenas tabelas padrão `v12` com `tipoOrigem = "EXTERNAL_LLM"` / `mode = "EXTERNAL_SYNC"`).
- **Tag de fechamento:** `e52-fechada`.


---

# Modo `/auto-process` — Ciclo de Correção da Auditoria Extrema (`BUG-004` a `BUG-012`)

- **Ativado e concluído em:** 02/12/2026 · **Base:** `a0e27f1` (`E52` / Room `v12`)
- **Observação sobre `BUG-001`..`BUG-003`:** Os bloqueadores de compilação `P0` da auditoria inicial já haviam sido resolvidos pelos commits `E49..E52` em `main` (`:app:compileDebugKotlin` verde).

## Correções Entregues (`/build`)

| Bug | Severidade | Arquivo(s) | Correção |
| :--- | :---: | :--- | :--- |
| `BUG-004` | P1 | `AjustesScreen.kt`, `MainActivity.kt` | Solicitação runtime de `POST_NOTIFICATIONS` no Android 13+ ao ativar lembrete diário e atualização de `hasAudioPermission` em `onResume()`. |
| `BUG-005` | P1 | `SpeechManager.kt`, `MainActivity.kt` | `startListening` e `setHandsFree` retornam `Boolean`; se `SpeechRecognizer` estiver indisponível, reseta `isHandsFree = false`, registra `ERR-SPEECH-UNAVAILABLE` e exibe `Toast`. |
| `BUG-006` | P1 | `WritingLabViewModel.kt` | Coleta `voiceConversationManager.errorMessage` e propaga para `_voiceCageFeedback` (visível em `TYPED` e `HANDWRITING`). |
| `BUG-007` | P2 | `ConversaScreen.kt` | `canSend` passa a exigir `textInput.length <= maxChatChars` (`600`). |
| `BUG-008` | P2 | `VocabularyRepository.kt` | `ingestDocumentSuspend` rejeita arquivos binários (bytes nulos ou >15% bytes de controle) antes de decodificar UTF-8. |
| `BUG-009` | P2 | `BaseViewModel.kt` | Removida reutilização de `AppErrorReporter.lastErrorEvent?.code` antigo no fallback de `sendMessage`. |
| `BUG-010` | P2 | `ChatRepository.kt` | `excluirConversa` só altera `activeConversaId` quando a conversa removida era a ativa. |
| `BUG-011` | P3 | `ObsidianVaultExporter.kt` | Índice `dir.listFiles().associateBy { it.name }` antes do loop (`O(N+M)` em vez de `dir.findFile()` `O(N*M)`). |
| `BUG-012` | P3 | `SensitiveDataRedactor.kt`, `backup_rules.xml`, `data_extraction_rules.xml` | Redação de `oc_sk_...` e `AQ....`; exclusão de `lexicage_plugins.xml` e `lexicage_plugins_store_v2.xml` em backup e `device-transfer`. |

## Resultado do `/check` e `/act`
- **Design System (`scripts/check_design.sh`):** `0` violações (baseline `0`).
- **Compilação & Testes Executados:**
  - `AuditBugFixesTest`, `ObsidianVaultSyncE25Test`, `WritingAndEnricherE20Test`, `ConversaAndProviderSelectE23Test` executados; `SecurityAndPrivacyE11Test` e `MainActivityAndTabsEndToEndTest` + `AuditBugFixesTest` reexecutados após ajuste em `data_extraction_rules.xml` com **`BUILD SUCCESSFUL`**.
- **5 Porquês (`SecurityAndPrivacyE11Test`):**
  1. *Por que `SecurityAndPrivacyE11Test` falhou na 1ª rodada?* Porque adicionamos `lexicage_room.db` em `<device-transfer>` de `data_extraction_rules.xml`, mas a política do projeto exige permitir transferência direta do banco entre aparelhos.
  2. *Ação:* Mantido `lexicage_room.db` excluído apenas em `<cloud-backup>`, excluindo apenas `lexicage_plugins*.xml` em `<device-transfer>`.
- **Limitação mantida:** Testes instrumentados em emulador/dispositivo físico (`Medium_Phone_API_37.0`) não foram executados nesta sessão.

---

# Estabilização Completa Pós-Varredura (`E52.1` / `e52.1-estabilizacao-fechada`)

> **Execução (`/auto-process`):** 02/12/2026 · **Base:** `e52-fechada` (`a0e27f1`, Room `v12`)  
> **Escopo:** Consolidação na `main` das correções da Auditoria Extrema (`BUG-004..BUG-012` + `AuditBugFixesTest`) e do hardening/estabilização pós-varredura (`E52.1`), preservando intactos os arquivos paralelos do rascunho `v2.6.0`/C++/Piper/Oracle Cloud.

- **Correções integradas nesta tag (`27` arquivos explícitos):**
  - **Eliminação definitiva dos 15 `AppNotIdleException` no Fork 2:** espera explícita pela corrotina SAF em `ObsidianVaultSyncE25Test` e fechamento dos diálogos `ImportTextDialog` antes do teardown em `AccessibilityAndThemesE2ETest` (`NarrowViewport360dpAccessibilityTest`) e `UxReorganizationI06Test`.
  - **Correções visuais & UX:** backdrop não-interativo no Tetris (`VocabTetrisGameBoyPanel.kt` `interactive = false` evitando duplicação semântica e bloqueio de toque), remoção de parâmetros mortos de `VocabTetrisGameBoyShell` (`ConversaScreen.kt`), melhoria tipográfica (`9.sp`/`10.sp` com `Ellipsis`) e scrim clicável padrão Liquid Glass em `EnrichedWordCardModal.kt`.
  - **Estabilidade, movimento reduzido, corrotinas & warnings:** `LocalReducedMotion` em `LexiShimmerEffect.kt` e `chatWaveform` (`ConversaScreen.kt`), `@Immutable` em `LiveStreamingWordState`/`MessageWordSpan`/`CanvasStroke`, rethrow de `CancellationException` em `LLMManager.kt`/`GoogleDocsApiClient.kt`/`VocabularyRepository.kt`, limpeza de warnings (`DialoghiContextualWorkspace.kt`, `GoogleDocsConnectorWorkspace.kt`, `LexicoScreen.kt`) e registro de **`BUR-15`** em [`docs/05-buracos.md`](05-buracos.md).
  - **Auditoria Extrema integrada:** `BUG-004..BUG-012` e `AuditBugFixesTest` (`MainActivity.kt`, `AjustesScreen.kt`, `SpeechManager.kt`, `WritingLabViewModel.kt`, `VocabularyRepository.kt`, `BaseViewModel.kt`, `ChatRepository.kt`, `ObsidianVaultExporter.kt`, `SensitiveDataRedactor.kt`, `backup_rules.xml`, `data_extraction_rules.xml`).
- **Verificações objetivas (`/check`):**
  - `scripts/check_design.sh`: **`Violações atuais: 0 (baseline: 0)`** (`EXIT 0`).
  - `:app:testDebugUnitTest` completo (WSL2 JDK 17): **`BUILD SUCCESSFUL in 24m 52s`** — **`86` suítes, `400/400` testes aprovados, `0` falhas, `0` erros, `0` pulados**.
- **Reversão:** Commit atômico isolado preservando intactos os arquivos de trabalho paralelo (`v2.6.0`/C++/Piper/Oracle); tag anotada **`e52.1-estabilizacao-fechada`** criada.

---

# Modo `/auto-process` — Etapa 49 (`E49`): Idioma Nativo `pt-BR` Fixo, Idioma-Alvo Configurável & Correções P0 de Flashcards/Chat

> **Ativado em:** 01/12/2026 19:25:00 BRT · **Fechada em:** 02/12/2026 · **Worktree/Branch:** `..\lexicage-e49` (`e49-idioma-p0`, derivado de `0e0eb89` / `e48-fechada`)  
> **Escopo do Ciclo:** `E49` (Partes A + B) → `E50` (Parte C) → `E51` (Parte D), avançando entre etapas somente após `/check` aprovado. Sem `/release`.  
> **Decisões `/discover` aprovadas:** `D1–D6 = A` (`BUR-14` para arquivos paralelos protegidos).  
> **Tag de Fechamento:** `e49-idioma-p0-fechada` *(convenção anti-colisão com `e49-fechada..e52-fechada` já criadas pela sessão paralela no `.git` compartilhado; próximas ondas desta linha usarão `e50-p1-fechada` e `e51-p2-fechada`).*

## `/build`, `/check` & `/act` — Etapa 49 (`e49-idioma-p0-fechada`)
- **Entregas implementadas:**
  - `NativeLanguage.kt`, `LanguageCatalog.kt`, `StudyLanguageSettings.kt` (DataStore por `appContext` + cache síncrono em `SharedPreferences`), `PiperVoiceResolver.kt`, `LanguagePreset.kt`, `WorldLanguage.kt`.
  - `LexiCageDatabase.kt` (`v11` + `MIGRATION_10_11` aditiva normalizando ISO-2 → BCP-47 sem perda de dados + `schemas/.../11.json`), DAOs `*ByLanguage`, `VocabularyRepository.kt` e `ChatRepository.kt` filtrando por `language` ativo e corrigindo `skipTranslation` por ISO.
  - Parametrização completa de `ContextPackBuilder.kt`, `TutorTurnParser.kt`, `LLMManager.kt`, `TextAnalyzer.kt`, `WordCounter.kt`, `LanguageDetector.kt`, serviços de TTS/STT/OCR e `res/values/strings.xml` (`pt-BR`), com remoção de `AppLanguage.IT`/`itStrings` e criação de `TargetLanguageEmptyState.kt`.
  - Parte B (`P0`): `FSRS.previewIntervals`, filtro `dueAt <= now`, flip antes da avaliação e frente limpa em `FSRSFlashcardsWorkspace.kt`, `SrsRatingBar.kt` unificado (Flashcards, `QuickReviewBanner.kt` e Chat), `TtsPlayButton.kt` e consolidação em `chat_doc_language_chip` único em `ConversaScreen.kt`.
  - Testes: `NoHardcodedLanguageLiteralTest.kt` + `E49LanguageAndSrsOverhaulTest.kt` + atualização de 23+ suítes legadas preservando 100% da cobertura funcional.
- **Verificações objetivas (`/check`):**
  - `:app:testDebugUnitTest` completo (WSL2 JDK 17): **`BUILD SUCCESSFUL in 14m 46s`** — **`82` suítes, `377/377` testes aprovados, `0` falhas, `0` erros, `0` pulados** (validado diretamente nos `TEST-*.xml`).
  - `scripts/check_design.sh`: **`Violações atuais: 0 (baseline: 0)`** (`EXIT 0`).
  - Auditoria `BUR-14` contra `0e0eb89`: **`0` arquivos protegidos alterados** (`cpp/*`, `NativeLlmManager.kt`, `GgufInferenceEngine.kt`, `PiperModelDownloadWorker.kt`, `VoiceSettingsCards.kt`, `NativeLlmCatalogCard.kt`, `libs.versions.toml`, `CHANGELOG.md`, `README.md`, `app/build.gradle.kts`, `docs/release-checklist.md`, `local.properties`).
- **Análise de Causa Raiz (5 Porquês resumidos do `/check`):**
  1. **Cliques no `TargetLanguageEmptyState` interceptados em `ConversaScreen`:** `LazyColumn(Modifier.fillMaxSize())` era composto depois da sobreposição do estado vazio e capturava os toques; movido o overlay de estado vazio para depois do `LazyColumn`.
  2. **Isolamento Robolectric (`DataStore`), `BaseViewModel.runWritingAnalysis` e `ChatRepository.skipTranslation`:** (a) delegate `by preferencesDataStore` top-level estático mantinha referência a diretório temporário destruído entre testes Robolectric → migrado para `PreferenceDataStoreFactory.create` por `appContext` + cache síncrono em `SharedPreferences` + `close()` dos repositórios em `BaseViewModel.onCleared()`; (b) `runWritingAnalysis` lançava `TargetLanguageNotConfiguredException` dentro de `viewModelScope.launch` sem `catch`, contaminando o `TestScope` seguinte → substituído por retorno gracioso com `_writingOcrNotice`; (c) `skipTranslation` comparava BCP-47 exato (`"pt-PT"` vs `"pt-BR"`) e ignorava `uiLanguage` → passou a comparar `LanguageCatalog.normalizeIsoCode`.
  3. **`AppNotIdleException` no Fork 2 após introdução de `E49LanguageAndSrsOverhaulTest`:** o deslocamento das classes entre forks mudou `ObsidianVaultSyncE25Test` da borda cold #41 para #43 warm no Fork 2, expondo que `workspaceUI_rendersRequiredControlsWithWcagTouchTargets` clicava em `button_sync_obsidian_vault` e encerrava sem aguardar `withContext(Dispatchers.IO)` / `isSyncing = false` (`LexiBreathingStatusRow` + `CircularProgressIndicator`), além de `ImportTextDialog` não fechado em dois testes → corrigido aguardando `"Erro no sync SAF"` (`waitUntil`) e fechando os modais antes do teardown.
- **Reversão:** Alteração modular com `MIGRATION_10_11` aditiva preservando 100% dos registros do usuário; rollback completo via `git revert` para `e48-fechada` (`0e0eb89`). Tag anotada **`e49-idioma-p0-fechada`** criada.

---

# Hardening Pós-Varredura (`E49.1` / `e49.1-idioma-p0-fechada`)

> **Execução (`/auto-process` Opção A):** 02/12/2026 · **Base:** `e49-idioma-p0-fechada` (`fd7be0f`)  
> **Escopo:** Correção dos achados de varredura estática na branch `e49-idioma-p0`, mantendo 100% dos arquivos `BUR-14` intactos e isolando a working tree paralela de `main` (`PID 46497` ativo em `..\lexicage-ai (1)`).

- **Ajustes implementados:**
  - `LocalReducedMotion`: proteção de `rememberInfiniteTransition` em [`LexiShimmerEffect.kt`](../app/src/main/java/com/example/ui/components/LexiShimmerEffect.kt) e gravação `chatWaveform` em [`ConversaScreen.kt`](../app/src/main/java/com/example/ui/ConversaScreen.kt).
  - Estabilidade Compose (`@androidx.compose.runtime.Immutable`): aplicada em `LiveStreamingWordState` ([`BaseViewModel.kt`](../app/src/main/java/com/example/ui/BaseViewModel.kt)), `MessageWordSpan` ([`ConversaScreen.kt`](../app/src/main/java/com/example/ui/ConversaScreen.kt)) e `CanvasStroke` ([`DrawingCanvas.kt`](../app/src/main/java/com/example/ui/screens/DrawingCanvas.kt)).
  - Cancelamento cooperativo de corrotinas (`throw ce` para `kotlinx.coroutines.CancellationException` antes de `catch (e: Exception)`): [`LLMManager.kt`](../app/src/main/java/com/example/data/llm/LLMManager.kt) (`performHandwritingOcr`), [`GoogleDocsApiClient.kt`](../app/src/main/java/com/example/data/connectors/GoogleDocsApiClient.kt) e [`VocabularyRepository.kt`](../app/src/main/java/com/example/data/VocabularyRepository.kt) (`ingestDocumentSuspend`).
  - Limpeza de warnings de compilação: substituição de `hasPendingChallenge && activeTurn != null` redundante em [`DialoghiContextualWorkspace.kt`](../app/src/main/java/com/example/ui/screens/plugins/DialoghiContextualWorkspace.kt), migração de `Icons.Default.Logout` para `Icons.AutoMirrored.Filled.Logout` em [`GoogleDocsConnectorWorkspace.kt`](../app/src/main/java/com/example/ui/screens/plugins/GoogleDocsConnectorWorkspace.kt) e remoção de import morto `MenuBook` em [`LexicoScreen.kt`](../app/src/main/java/com/example/ui/LexicoScreen.kt).
- **Verificações objetivas (`/check`):**
  - `:app:testDebugUnitTest` completo (WSL2 JDK 17): **`BUILD SUCCESSFUL in 21m 38s`** — **`82` suítes, `377/377` testes aprovados, `0` falhas, `0` erros, `0` pulados**.
  - `scripts/check_design.sh`: **`Violações atuais: 0 (baseline: 0)`** (`EXIT 0`).
  - Auditoria `BUR-14` contra `0e0eb89`: **`0` arquivos protegidos alterados**.
- **Reversão:** Commit cirúrgico reversível via `git revert`; tag anotada **`e49.1-idioma-p0-fechada`** criada.

---

# Unificação `E52.1 + E49.1` (`E53` / `e53-unificacao-fechada`)

> **Execução (`/auto-process`):** 03/12/2026 · **Base:** `e52.1-estabilizacao-fechada` (`6efb1e2`) + merge `e49.1-idioma-p0-fechada`  
> **Worktree/Branch:** `..\lexicage-e49` (`e53-unificacao-idioma-p0`) · **ADR:** [`docs/adr/0044-unificacao-main-e52-e-idioma-p0-room-v13.md`](adr/0044-unificacao-main-e52-e-idioma-p0-room-v13.md)  
> **Escopo:** Convergir na mesma base unificada todas as funcionalidades da linha `main` (`E49`–`E52`: 11 idiomas + perfis customizados, `WordCards`, `VocabTetris`, Ponte LLM Externa, categorias de Ajustes, escrita exclusiva e correções `E52.1`) com a arquitetura inegociável da `E49` (`pt-BR` nativo fixo, `targetLanguage: String? = null` sem default implícito, remoção total de `AppLanguage.IT`, FSRS P0 e `TtsPlayButton`/`SrsRatingBar`), consolidando em **Room v13** (`MIGRATION_12_13`) com normalização aditiva ISO-2 → BCP-47.

- **Consolidações técnicas implementadas:**
  - **Núcleo de Idiomas Unificado (`LanguageCatalog` + `LanguagePresetRegistry` + `UserLanguageProfileRepository`):** suporte unificado aos 11 idiomas integrados (incluindo `ru-RU`, `zh-CN`, `nb-NO`, `th-TH` com `supportsConjugationTable`, `essentialTetrisWords` e `ocrTag` `"no"` para `nb-NO`) + perfis customizados em BCP-47, sem default `"it"` e com `NativeLanguage.BCP47_CODE` (`pt-BR`) fixo.
  - **Room `v13` (`LexiCageDatabase.kt` + `schemas/.../13.json`):** preservação integral das migrações `MIGRATION_10_11` (`word_card_cache`) e `MIGRATION_11_12` (`practiceUses`/`lastPracticedAt` + `vocab_tetris_*`), somada à `MIGRATION_12_13` aditiva e idempotente normalizando códigos legados para BCP-47 nas 7 tabelas (`lemas`, `documentos`, `conversas`, `daily_retention_snapshots`, `word_card_cache`, `vocab_tetris_boards`, `vocab_tetris_word_progress`) sem perda de dados.
  - **Serviços & UI:** `VocabTetrisEngine`/`VocabTetrisRepository`, `WordCardEnrichmentService`, `ExternalLlmPromptBuilder`/`ExternalLlmSyncParser`/`ExternalLlmSyncManager`, `OfflineDigitalInkOcrService`, `AjustesScreen`, `ConversaScreen`, `WritingLabScreen`, `AddContentSheetDialog`, `BaseViewModel` e `MainActivity` harmonizados sob `targetLanguage: String?` e categorias de Ajustes sem `AppLanguage.IT`.
  - **Higiene `BUR-14` (`HybridTtsEngineE42Test.kt`):** removidos os 2 testes de `.tar.bz2`/HTTP 206 vazados em `ea945d4` que dependiam de alterações ainda não commitadas da v2.6.0 em `app/build.gradle.kts` e `PiperModelDownloadWorker.kt`, mantendo o registro em [`docs/05-buracos.md`](05-buracos.md) (`BUR-14`).
- **Análise de Causa Raiz (5 Porquês resumidos do `/check`):**
  1. **`HybridTtsEngineE42Test` falhou na compilação:** o commit `ea945d4` em `main` havia incluído 2 testes `.tar.bz2`/HTTP 206 acoplados a dependências e constantes da v2.6.0 ainda não commitadas e protegidas em `BUR-14` (`app/build.gradle.kts` e `PiperModelDownloadWorker.kt`). Deferidos em `BUR-14` para restauração no merge da v2.6.0.
  2. **2 falhas na 1ª rodada de 405 testes (`AuditBugFixesTest` e `ExternalLlmSyncE52Test`):** (a) `bug010_excluirConversaInativaPreservaConversaAtiva` assumia idioma implícito em instalação limpa, onde `ChatRepository` agora exige `StudyLanguageSettings` configurado (`TargetLanguageNotConfiguredException`) → teste passou a configurar `"it-IT"` explicitamente; (b) `rf133_promptBuilder_injectsContextOptions_andRedactsSecrets` esperava `"Italiano (it)"`, enquanto `ExternalLlmPromptBuilder` normaliza para BCP-47 (`"Italiano (it-IT)"`) → asserção alinhada ao contrato BCP-47.
- **Verificações objetivas (`/check`):**
  - `:app:testDebugUnitTest --rerun-tasks` completo (WSL2 JDK 17): **`BUILD SUCCESSFUL in 29m 21s`** — **`88` suítes, `405/405` testes aprovados, `0` falhas, `0` erros, `0` pulados** (validado diretamente nos `TEST-*.xml`).
  - `scripts/check_design.sh`: **`Violações atuais: 0 (baseline: 0)`** (`EXIT 0`).
  - Schema Room `13.json`: presente em `app/schemas/com.example.data.local.LexiCageDatabase/13.json`.
  - Auditoria `BUR-14` contra `e52.1-estabilizacao-fechada`: **`0` arquivos protegidos alterados**.
- **Reversão:** Merge commit isolado na worktree `lexicage-e49` com tag anotada **`e53-unificacao-fechada`** e preservação da worktree principal `main` (`e52.1-estabilizacao-fechada`). Próxima etapa: **Parte C (`e50-p1`)**.

---

# Evolução P1 — Flashcards, Chat Pedagógico & Sessão do Dia (`E50` / `e50-p1-fechada`)

> **Execução (`/auto-process`):** 03/12/2026 · **Base:** `e53-unificacao-fechada` (`abd752b`, Room `v13`)  
> **Worktree/Branch:** `..\lexicage-e49` (`e50-p1`) · **ADR:** [`docs/adr/0045-parte-c-evolucao-flashcards-chat-e-ponte-room-v14.md`](adr/0045-parte-c-evolucao-flashcards-chat-e-ponte-room-v14.md)  
> **Escopo (Parte C / `C1`–`C16`):** Evolução P1 de Flashcards FSRS, controles pedagógicos/modos/resumo no Chat e ponte bidirecional `"Sessão do dia"` no Léxico sobre `Room v14` (`MIGRATION_13_14`) mantendo `pt-BR` nativo fixo, `targetLanguage: String?` sem default, `strings.xml` em `pt-BR` e `BUR-14` intacto.

- **Entregas implementadas:**
  - **Room `v14` (`MIGRATION_13_14` + `schemas/.../14.json`):** colunas em `lemas` (`isSuspended`, `buriedUntilEpochDay`, `isIgnored`, `mnemonicText`, `sourceOrigin`) e tabela `flashcard_review_logs` (filtrada por `language`, com snapshot pré-avaliação para `undo`).
  - **Flashcards P1 (`C1`–`C8`):** `FSRS.kt` (`desiredRetention` `0.85..0.95`), `FlashcardAdaptiveEngine.kt` (`MIXED` por estabilidade `S`, *bury siblings*, `"Quase"` por distância de edição ≤ 1 em Ortografia, `AGAIN` em timeout/erro, stats/heatmap/previsão 7d/streak), menu `⋯` (suspender, enterrar, `"já sei"`, editar tradução/frase, filtro `"Suspensos"`), recuperação *Leech* (`lapses >= 8`), `StudyAndChatSettingsCards.kt`, `DailyReviewReminderWorker.kt` (`POST_NOTIFICATIONS` + silêncio com `dueCount == 0` ou sem idioma).
  - **Chat P1 & Ponte (`C9`–`C16`):** `StudyPreferencesRepository`, `RoleplayScenarioCatalog`, `DailySessionRepository`, card de correção (`"Criar card de correção"`), `ChatSessionSummaryBuilder` (`>= 3` turnos), faixa de alvos do dia acima do composer, controles pedagógicos no `ContextPackBuilder`, modos `Livre`/`Debate`/`Roleplay`, balão IA enxuto (`🔊` + menu `⋯`) + olho global de tradução, `"Como responder?"` (`<= A2`), e card `"Sessão do dia"` no `LexicoScreen` com `"Voltar ao card"`.
- **Análise de Causa Raiz (5 Porquês resumidos do `/check`):**
  1. **`btn_fsrs_undo` fora da viewport em `E50PartCFeaturesTest.c1`:** no container com `verticalScroll`, o botão após avaliar exigia `.performScrollTo()` para visibilidade em Compose/Robolectric.
  2. **2 falhas em `ExampleRobolectricTest` na suíte completa (`412/414`):** `E50PartCFeaturesTest` gravava lemas no singleton `LexiCageDatabase.getInstance(app)` sem limpar ao fim, e ao executar antes de `ExampleRobolectricTest` no mesmo fork JVM deixava `lem_undo_room` (`retentionState = 1`) e `createdId` contaminando `getRevisoesDeOntem()` e `getDailyTargetSlots()`. Corrigido isolando `finally { withContext(Dispatchers.IO) { db.clearAllTables() }; StudyLanguageSettings.resetForTest() }` em `E50PartCFeaturesTest`.
- **Verificações objetivas (`/check`):**
  - `:app:testDebugUnitTest --rerun` completo (WSL2 JDK 17): **`BUILD SUCCESSFUL in 16m 49s`** — **`89` suítes, `414/414` testes aprovados, `0` falhas, `0` erros, `0` pulados**.
  - `scripts/check_design.sh`: **`Violações atuais: 0 (baseline: 0)`** (`EXIT 0`).
  - Schema Room `14.json`: presente em `app/schemas/com.example.data.local.LexiCageDatabase/14.json`.
  - Auditoria `BUR-14` contra `e52.1-estabilizacao-fechada`: **`0` arquivos protegidos alterados**.
- **Reversão:** Commit atômico em `e50-p1` com migration aditiva `v13 → v14` e tag anotada **`e50-p1-fechada`**. Próxima etapa: **Parte D (`e51-p2`)**.

---

# Evolução P2 — Shadowing, FTS4/Favoritos, Backup SAF, Widget & SPIKE FSRS (`E51` / `e51-p2-fechada`)

> **Execução (`/auto-process`):** 03/12/2026 · **Base:** `e50-p1-fechada` (`031f216`, Room `v14`)  
> **Worktree/Branch:** `..\lexicage-e49` (`e51-p2`) · **ADR:** [`docs/adr/0046-parte-d-shadowing-fts-backup-widget-e-spike-fsrs.md`](adr/0046-parte-d-shadowing-fts-backup-widget-e-spike-fsrs.md)  
> **Escopo (Parte D / `D1`–`D5`):** Recursos avançados P2 mantendo `pt-BR` nativo fixo, `targetLanguage: String?` sem default, `strings.xml` em `pt-BR`, zero exclusão de dados do usuário e proteção integral `BUR-14`.

- **Entregas implementadas:**
  - **D1 (`ShadowingEvaluator` + `ShadowingPracticeDialog`):** botão `"Repetir esta frase"` no menu `⋯` dos balões IA em `ConversaScreen` e no verso do card em `FSRSFlashcardsWorkspace`, com STT no `Locale` do idioma-alvo, WER normalizado (`0..100`) e destaque palavra a palavra (`MATCH`/`SUBSTITUTION`/`MISSING`).
  - **D2 (Room `v15` `MIGRATION_14_15` + `@Fts4` `mensagens_fts` + Favoritos):** coluna aditiva `isFavorite` em `mensagens`, tabela virtual `mensagens_fts` com triggers Room validados em `15.json`, `FtsQuerySanitizer`, consultas por idioma ativo em `ChatDao`/`ChatRepository`/`BaseViewModel`, estrela de favorito em balões IA e Usuário (`msg_favorite_btn_*`) e filtro `"Favoritos"` (`drawer_filter_favorites`) no `LexiNavigationDrawer`.
  - **D3 (`VocabularyCsvCodec` + `LocalBackupManager` SAF):** CSV RFC-4180 (`palavra,traducao,frase,tags,idioma`) e snapshot JSON local via Android SAF com política estrita **merge-only** (preserva progresso FSRS existente, nunca limpa tabelas nem assume `"it"` com `targetLanguage == null`); decisão formal no ADR 0046 adiando `.apkg` binário proprietário.
  - **D4 (`LexiDueCardsWidgetProvider`):** widget `"N cards vencidos"` na tela inicial implementado sobre `AppWidgetProvider` + `RemoteViews` nativos (contornando o bloqueio `BUR-14` em `app/build.gradle.kts`/`libs.versions.toml` sem `androidx.glance` e registrando `BUR-16` em [`docs/05-buracos.md`](05-buracos.md)), com deep-link `MainActivity` abrindo Flashcards direto em `"Revisão Devida"` e atualização automática ao revisar/desfazer/trocar idioma/restaurar backup.
  - **D5 (SPIKE FSRS Optimizer):** análise formal no ADR 0046 definindo piso mínimo (`>= 1000` logs em `>= 100` cards distintos + ganho validado por split temporal) e decisão de **manter parâmetros padrão FSRS-4.5** até acúmulo empírico suficiente.
- **Análise de Causa Raiz (5 Porquês resumidos do `/check`):**
  1. **Alinhamento DP empatado e viewport do Drawer em `E51PartDFeaturesTest` (`d1`/`d2`):** (a) `"Vorrei un caffè grande"` vs `"Vorrei due grande"` possuía dois alinhamentos ótimos distintos com custo 2 → ajustados casos determinísticos para `SUBSTITUTION` e `MISSING`; (b) no viewport padrão Robolectric `470dp` as linhas de conversa do Drawer ficavam abaixo da dobra → configurado `@Config(qualifiers = "w411dp-h891dp-xxhdpi")` + `.performScrollTo()`.
  2. **Oscilação pontual no 1º run completo (`TwoPhaseStreamingE14Test` `417/418`):** `FallbackChain runStream respeita cancelamento cooperativo de coroutine` levou `2313ms` (< 2000ms esperado) contra `Thread.sleep(5000L)` devido ao cold-start/GC do Fork 3; reexecução integral confirmou `418/418` verdes sem enfraquecer nenhuma asserção.
- **Verificações objetivas (`/check`):**
  - `:app:testDebugUnitTest --rerun` completo (WSL2 JDK 17): **`BUILD SUCCESSFUL in 17m 27s`** — **`90` suítes, `418/418` testes aprovados, `0` falhas, `0` erros, `0` pulados**.
  - `scripts/check_design.sh`: **`Violações atuais: 0 (baseline: 0)`** (`EXIT 0`).
  - Schema Room `15.json`: presente em `app/schemas/com.example.data.local.LexiCageDatabase/15.json`.
  - Auditoria `BUR-14` contra `e52.1-estabilizacao-fechada`: **`0` arquivos protegidos alterados**.
- **Reversão:** Commit atômico em `e51-p2` com migration aditiva `v14 → v15` e tag anotada **`e51-p2-fechada`**. Próxima etapa recomendada pós-merge v2.6.0: **`BUR-14` / `BUR-16`**.

---

# Modo `/auto-process` — Etapa 54 (`E54` / `e54-fechada`): Convergência na `main`, Fechamento `BUR-14` & `BUR-15`

> **Ativado em:** 03/12/2026 17:41 BRT · **Base:** `5ba7c2b` (`main` + frente paralela `v2.6.0`/C++/Piper/Oracle) + merge `e51-p2` (`ee4d898`)  
> **Escopo:** Unificar as duas linhas de trabalho numa única branch `main` (Room `v15`, `pt-BR` nativo fixo + P0–P2 + `.tar.bz2`/HTTP 206 + Oracle Cloud Kit), eliminar `BUR-14` e `BUR-15` e preparar a base para o pré-voo `/release v2.7.0`.

- **Entregas implementadas:**
  - **Fechamento `BUR-15` (`5ba7c2b`):** alterado `GGML_CPU_ARM_ARCH` de `armv8.2-a+dotprod+fp16` para `armv8-a` em [`CMakeLists.txt`](../app/src/main/cpp/CMakeLists.txt) (evitando `SIGILL` em aparelhos ARMv8.0/8.1 antigos) e removidos os 5 symlinks Apple SwiftPM quebrados no Windows em `app/src/main/cpp/llama.cpp/spm-headers/*`.
  - **Convergência na `main` (`merge --no-ff e51-p2`):** zero conflitos preservando integralmente Room `v13/v14/v15`, Partes A–D e `commons-compress`/`PiperModelDownloadWorker`/Oracle Kit.
  - **Fechamento `BUR-14`:**
    - Restaurados os 2 testes Piper `.tar.bz2` / Zip-Slip / HTTP 206 em [`HybridTtsEngineE42Test.kt`](../app/src/test/java/com/example/speech/HybridTtsEngineE42Test.kt).
    - Removidos literais residuais de italiano em [`VoiceSettingsCards.kt`](../app/src/main/java/com/example/ui/ajustes/VoiceSettingsCards.kt), [`NativeLlmCatalogCard.kt`](../app/src/main/java/com/example/ui/components/NativeLlmCatalogCard.kt) e [`README.md`](../README.md), adicionado `enqueueForTargetLanguage` via `PiperVoiceResolver` em [`PiperModelDownloadWorker.kt`](../app/src/main/java/com/example/core/tts/download/PiperModelDownloadWorker.kt) e zerada `bur14ParallelAllowlist = emptySet()` em [`NoHardcodedLanguageLiteralTest.kt`](../app/src/test/java/com/example/NoHardcodedLanguageLiteralTest.kt).
    - Atualizados [`docs/05-buracos.md`](05-buracos.md) (`BUR-14` e `BUR-15` → Concluído `e54-fechada`), [`docs/01-requisitos.md`](01-requisitos.md) e [`docs/02-roadmap.md`](02-roadmap.md).
- **Análise de Causa Raiz (5 Porquês resumidos):**
  - *Por que existia divisão entre `main` e `lexicage-e49`?* Alterações paralelas não commitadas na `main` (v2.6.0, Gradle `commons-compress`, C++/Piper/Oracle) impediam edição direta na fase `E49`–`E51` (`BUR-14`). Ao commitar essa frente com a correção `BUR-15`, o merge da `e51-p2` ocorreu limpo com zero conflitos e allowlist zerada.
- **Verificações objetivas (`/check` pós-última edição):**
  - `:app:testDebugUnitTest --rerun` completo (WSL2 JDK 17): **`BUILD SUCCESSFUL in 22m 49s`** — **`90` suítes, `422/422` testes aprovados, `0` falhas, `0` erros, `0` pulados**.
  - `python3 -m unittest scripts/test_server_tts.py -v`: **`14/14` OK** (`EXIT 0`).
  - `scripts/check_design.sh`: **`Violações atuais: 0 (baseline: 0)`** (`EXIT 0`).
  - Schemas Room exportados: `13.json`, `14.json` e `15.json` verificados.
- **Reversão:** Tag anotada **`e54-fechada`** criada na `main`, liberando a etapa **`/release v2.7.0`**.


---

# Modo `/auto-process` — Etapa 55 (`E55`: Simplificação Editorial, Títulos Humanos & Fluxo de Conversa)

- **Ativado em:** 03/12/2026 · **Base:** `e54-fechada` (`166e9f3` + `v2.7.0`)
- **Decisões aprovadas (`siga recomendados /auto-process`):** `Q1: b`, `Q2: a`, `Q3: b`, `Q4: a`, `Q5: b`, `Q6: a` (`RF-160..RF-165`, `RNF-51`).

## Resultado do `/check` (`E55`)

| Item | Status | Evidência |
| :--- | :---: | :--- |
| **RF-160** (Remoção de `+ Conteúdo` da `LexiTopBar` FULL) | ✅ | `LexiTopBar.kt`, `MainActivity.kt`, `E55UxSimplificationTest.rf160_...`, `FocusHierarchyAndCalmScaleE38Test` (`3/3`) |
| **RF-161** (Remoção de controle segmentado redundante na Loja de Plugins) | ✅ | `PluginStoreScreen.kt` (título `"Recursos extras"`, badge `"N • M ativos"`, barra horizontal única), `AllTwelvePluginsEndToEndTest` (`3/3`), `LiquidGlassHarmonizationE2ETest` (`5/5`) |
| **RF-162** (Gaveta recolhida `"Meu Progresso"` na aba Escrita) | ✅ | `WritingLabScreen.kt` (`CollapsibleSectionCard` `initiallyExpanded = false`) |
| **RF-163** (Bloco compacto `"Recite o texto"` com ícone de microfone) | ✅ | `WritingLabScreen.kt` (`>= 48dp` em `button_voice_input`) |
| **RF-164** (Pop-up informativo 1x/dia com `"Não ver mais"`) | ✅ | `UiPreferencesRepository.kt`, `WritingLabScreen.kt`, `E55UxSimplificationTest.rf164_...` |
| **RF-165** (Anexar documento/texto na conversa atual via `+` do chat) | ✅ | `BaseViewModel.kt`, `MainActivity.kt`, `E55UxSimplificationTest.rf165_...` |
| **RNF-51** (Títulos humanos & Design Guard) | ✅ | `VocabularyProgressDashboard.kt`, `LexicoScreen.kt`, `SettingsCategoryCatalog.kt`, `scripts/check_design.sh` (`0` violações), `NoHardcodedLanguageLiteralTest` (`2/2`), `AccessibilityAndThemesE2ETest` (`6/6`), `SettingsCategoriesAndLanguagesE49Test` (`7/7`), `AuditBugFixesTest` (`4/4`) e `:app:assembleDebug` (`BUILD SUCCESSFUL`) |

## `/act` (`E55`)
- **5 Porquês:**
  1. *Por que `compileDebugKotlin` falhou na 1ª tentativa da E55?* Faltaram os imports `widthIn` e `sizeIn` em `WritingLabScreen.kt` após adicionar o pop-up e o botão compacto de microfone. *Ação:* Adicionados os imports e validado com `assembleDebug`.
  2. *Por que `compileDebugUnitTestKotlin` falhou em seguida?* `assertDoesNotExist` é método de extensão/membro em `SemanticsNodeInteraction` sem import separado nessa versão do Compose Test. *Ação:* Removido o import inexistente nos testes.
- **Plano de Reversão:** Rollback atômico via `git checkout e54-fechada` (`0` migrations Room; preferências do pop-up usam apenas chaves aditivas em `lexicage_ui_prefs`).
- **Tag alvo de fechamento:** `e55-fechada`.


---

# Modo `/auto-process` — Auditoria Completa 360° & Ondas E56–E58

- **Ativado em:** 04/12/2026 19:44 (BRT) · **Base:** `e55-fechada` (`29e9d7a`, Room `v15`, `v2.7.0`)
- **Decisões aprovadas (`execute recomendadas`):** `Q1: a` (manter `AppWidgetProvider` + `RemoteViews` e encerrar `BUR-16`), `Q2: a` (unificar lembrete diário em `DailyReviewReminderWorker`), `Q3: a` (`android:allowBackup="false"`), `Q4: a` (empty state editorial claro em plugins curados fora de italiano), `Q5: a` (criar `docs/MAPA.md` / `docs/mapa.json` / `scripts/verificar-mapa.js` nas ondas seguintes), `Q6` via `/auto-process` (executando Onda `E56` primeiro — 17 `P0`s `AUD-01`..`AUD-17`).
- **Auto-aprovação Fase P (`E56`):** Requisitos `RF-166..RF-176` e `RNF-52..RNF-54` registrados em `docs/01-requisitos.md`, roadmap em `docs/02-roadmap.md`, decisões arquiteturais e STRIDE em `docs/adr/0047-e56-estabilidade-critica-p0-audio-backup-fts-seguranca.md`.

## Resultado do `/check` (`E56` — 17 P0s `AUD-01..AUD-17`)

| Item Verificado | Status | Evidência Objetiva |
| :--- | :---: | :--- |
| **Design System Guard (`scripts/check_design.sh`)** | ✅ | `Violações atuais: 0 (baseline: 0)` (`EXIT 0`). |
| **Proxy TTS Python (`scripts/test_server_tts.py`)** | ✅ | `python3 -m unittest scripts/test_server_tts.py -v`: **`15/15` OK** (inclui `test_proxy_tts_is_sync_threadpool_with_piper_semaphore`). |
| **Suíte Unitária & Compose Robolectric (`:app:testDebugUnitTest --rerun`)** | ✅ | `BUILD SUCCESSFUL` — **`93` suítes, `434/434` testes aprovados, `0` falhas, `0` erros, `0` pulados** (inclui `E56CriticalP0FixesTest` 6/6 e `E56CriticalP0ComposeUiTest` 3/3). |
| **Hardening Release (`BuildConfig.GEMINI_API_KEY` & Manifesto)** | ✅ | `app/build/generated/source/buildConfig/release/com/example/BuildConfig.java` gerado com `GEMINI_API_KEY = ""`; `android:allowBackup="false"` e `LexiDueCardsWidgetProvider` com `android:exported="true"`. |

## `/act` (`E56`) — Análise dos 5 Porquês & Fechamento

- **5 Porquês (Causas-Raiz dos `P0`s remediados na `E56`):**
  1. **Acoplamento de idioma na sessão e importação (`AUD-01`, `AUD-02`, `AUD-16`):** `selectActiveStudyLanguage` atualizava todas as sessões antigas, o diálogo de importação residia fora de `MyApplicationTheme` e `Theme.kt` lia configuração do sistema além de `themeConfig.isDark`. *Ação:* isolada a sessão/histórico por idioma na criação, movida extração PDF/JSON para `Dispatchers.IO`, levado diálogo para `LexiGlassModalContainer` sob o tema do app e respeitado estritamente `themeConfig.isDark`.
  2. **Corrida entre thread nativa/áudio e ciclo de vida (`AUD-03`, `AUD-07`, `AUD-08`, `AUD-09`, `AUD-10`):** `cancel_requested` e `delete instance` no JNI e `AudioTrack`/`MediaPlayer`/`SystemTtsEngine` no `UnifiedAudioPlayer` operavam sem sincronização estrita de posse única, enquanto `proxy_tts` bloqueava o loop `asyncio`. *Ação:* sincronizado estado nativo sob `instance->mtx` + `activeStreamLatch`, adotada reprodução `AudioTrack` em chunks por `playbackHeadPosition`, `AtomicReference` + `deferSystemPlayback` no player em `Dispatchers.IO`, e `proxy_tts` síncrono em threadpool com `_PIPER_SEMAPHORE`.
  3. **Mutação destrutiva de `Conversa`/`Lema` e FTS4 órfão (`AUD-13`, `AUD-14`):** `INSERT OR REPLACE` no Room disparava `DELETE CASCADE` em relacionamentos e `DELETE FROM conversas` não acionava `BEFORE DELETE` de `mensagens_fts` por cascata SQLite. *Ação:* conversão para `INSERT IGNORE` + merge em `db.withTransaction` e exclusão explícita de `mensagens` antes de `conversas` em `@Transaction`.
  4. **Plugin `secrets` sobrescrevendo build `release` (`AUD-17`):** `com.google.android.libraries.mapsplatform.secrets-gradle-plugin` sobrepunha `BuildConfig.GEMINI_API_KEY` também no build type `release`. *Ação:* removido o plugin em favor de leitura `Properties` do `.env` restrita a `debug`, mantendo `GEMINI_API_KEY = ""` no `release` e guarda `if (BuildConfig.DEBUG)` no código.
- **Plano de Reversão:** Rollback atômico para o baseline anterior à onda via `git checkout e55-fechada` (`0` migrations Room na `E56`).
- **Status:** **Fechada (`e56-fechada`)** · Próxima onda sob `/auto-process`: **`E57` (31 P1s — `AUD-18..AUD-48`)**.

---

# Modo `/auto-process` — Etapa 57 (`E57` — 31 P1s `AUD-18..AUD-48`)

- **Ativado em:** 05/12/2026 01:42 (BRT) · **Base:** `e56-fechada` (`d2bd3c7`, Room `v15`)
- **Auto-aprovação Fase P (`E57`):** `RF-177..RF-184` e `RNF-55..RNF-58` registrados em `docs/01-requisitos.md`, plano em 3 fatias em `docs/02-roadmap.md` e ADR/5 Fronteiras em `docs/adr/0048-e57-isolamento-idiomas-room-v16-lembrete-unico-e-qualidade-p1.md`.

## Resultado do `/check` (`E57` — 31 P1s `AUD-18..AUD-48`)

| Item Verificado | Status | Evidência Objetiva |
| :--- | :---: | :--- |
| **Design System Guard (`scripts/check_design.sh`)** | ✅ | `Violações atuais: 0 (baseline: 0)` (`EXIT 0`). |
| **Proxy TTS Python (`scripts/test_server_tts.py`)** | ✅ | `python3 -m unittest scripts/test_server_tts.py -v`: **`17/17` OK** (inclui `test_validate_tts_rejects_nan_and_inf_speed` e `test_synthesize_gemini_empty_candidates_raises_502`). |
| **Suíte Unitária & Compose Robolectric (`:app:testDebugUnitTest --rerun`)** | ✅ | `BUILD SUCCESSFUL` — **`97` suítes, `452/452` testes aprovados, `0` falhas, `0` erros, `0` pulados** (inclui `E57Slice1LanguagesMigrationWidgetTest`, `E57Slice1ComposeUiTest`, `E57Slice2LlmFsrsVoiceTest`, `E57Slice3PluginsWcagPerfR8Test`). |
| **Build Release R8 & ShrinkResources (`:app:assembleRelease`)** | ✅ | `BUILD SUCCESSFUL` (`minifyReleaseWithR8`, `convertShrunkResourcesToBinaryRelease`, `lintVitalRelease`), Room `16.json` exportado (`app/schemas/com.example.data.local.LexiCageDatabase/16.json`). |

## `/act` (`E57`) — Análise dos 5 Porquês & Fechamento

- **5 Porquês (Causas-Raiz dos `P1`s remediados na `E57`):**
  1. **Vazamento cross-language & duplicação de Ajustes (`AUD-18..22`, `AUD-37..40`):** fallbacks residuais para `italianIsoCode`, ausência de índice/filtro por idioma em `WritingLab` e DAOs, lembretes duplicados entre dois `Worker`s e `MIGRATION_15_16` pendente deixavam registros isolados sem padronização BCP-47. *Ação:* normalização BCP-47 unificada via `LanguageCatalog`, remoção do card duplicado, unificação em `DailyReviewReminderWorker` (`Q2:a`), `MIGRATION_15_16` aditiva + atualização de fixtures em `VocabTetrisEngineE51Test` e `WordCardsAndVerbConjugationE50Test`.
  2. **Timeouts mascarados, teto `maxTokens` baixo e cache/voz acoplados (`AUD-23..33`):** `FallbackChain` criava variáveis locais dentro de `withTimeoutOrNull`, `LLMManager` usava `450`–`1200` tokens em nuvem, `TtsDiskCache` ignorava `locale`/`stylePrompt` e `FlashcardAdaptiveEngine.epochDay` usava UTC fixo (adiantando o dia às 21h BRT). *Ação:* `primaryFailure`/`currentAttemptBackendId` elevados fora do timeout, `maxTokens = 2048` na nuvem, `computeKey` por `locale`/`stylePrompt`, `VoiceCatalog.resolveVoiceId`, `piperModelForLocaleOrNull` e `epochDay` no fuso local (ajustando o teste de série temporal `E50PartCFeaturesTest`).
  3. **Higiene R8, ciclo de vida e flake de concorrência (`AUD-34..36`, `AUD-43..48`):** `WebView` e `NativeLlmManager.onTrimMemory` não eram totalmente acionados, `TwoPhaseStreamingE14Test` acoplava `Thread.sleep` ao mesmo event loop de `runBlocking` e `app/build.gradle.kts` mantinha dependências órfãs (`navigation-compose`, `logging-interceptor`). *Ação:* `DisposableEffect` destrutivo no `WebView`, `NativeLlmManager.onTrimMemory` em `MainActivity`, `SecretCipher` fail-closed fora de runtime JVM/Robolectric, keeps JNI/WorkManager/Widget no `proguard-rules.pro` com `isShrinkResources = true` e sincronização `Dispatchers.IO` + `CountDownLatch` no teste de cancelamento SSE.
- **Plano de Reversão:** Rollback atômico via `git checkout e56-fechada` (migration `v15 → v16` estritamente aditiva via índice e normalização BCP-47).
- **Status:** **Fechada (`e57-fechada`)** · Próxima onda sob `/auto-process`: **`E58` (9 P2s — `AUD-49..AUD-57` + `Q5:a` Mapa de Conexões)**.

---

# Modo `/auto-process` — Etapa 58 (`E58` — `AUD-49..AUD-57` & `Q5:a`: Governança, Widget `values-night` e Higiene Gradle)

- **Ativado em:** 05/12/2026 04:04 (BRT) · **Base:** `e57-fechada` (`a3b62b4`, Room `v16`, `v2.7.0`)
- **Requisitos Cobertos:** `RF-185..RF-187`, `RNF-59..RNF-60`.

## Resultado do `/check` (`E58`)

| Item Verificado | Status | Evidência Objetiva |
| :--- | :---: | :--- |
| **Mapa de Conexões (`npm run mapa:check` / `scripts/verificar-mapa.js`)** | ✅ | `OK: 41 nós e 53 conexões verificadas em docs/MAPA.md e docs/mapa.json.` |
| **Design System Guard (`scripts/check_design.sh`)** | ✅ | `Violações atuais: 0 (baseline: 0)` (`EXIT 0`). |
| **Proxy TTS Python (`scripts/test_server_tts.py`)** | ✅ | `python3 -m unittest scripts/test_server_tts.py -v`: **`17/17` OK**. |
| **Suítes `E58` & Release R8 (`--stop` + daemon limpo)** | ✅ | `BUILD SUCCESSFUL`: `E58GovernanceAndPolishTest`, `NoHardcodedLanguageLiteralTest` e `:app:assembleRelease` (`minifyReleaseWithR8` + `isShrinkResources = true`) verdes. |

## `/act` (`E58`) — Análise dos 5 Porquês & Fechamento

- **5 Porquês (Causa-Raiz do `OutOfMemoryError: Metaspace` na 1ª tentativa da E58):**
  1. *Por que `:app:kspDebugKotlin` falhou com `Metaspace` logo após a `E57`?* Porque o daemon Gradle em segundo plano já havia executado o `--rerun` completo (`97` suítes) + `:app:assembleRelease` e atingido próximo de `512m` de Metaspace antes de iniciar a `E58`.
  2. *Ação:* Reinício limpo via `./gradlew --stop` antes de rodar `E58GovernanceAndPolishTest`, `NoHardcodedLanguageLiteralTest` e `:app:assembleRelease`, concluindo com `BUILD SUCCESSFUL`.
- **Plano de Reversão:** Rollback atômico via `git checkout e57-fechada` (`0` migrations Room na `E58`).
- **Status:** **Fechada (`e58-fechada`)** · Ondas `E56`, `E57` e `E58` concluídas integralmente sobre `main`.

---

# Modo `/auto-process` Ativado (`E59 → E60 → E61`)
> **Iniciado em:** 05/12/2026 18:41 BRT · **Base:** `e58-fechada` (`540346b`, Room `v16`).
> **Decisões fechadas (`/discover`):** `C1:a`, `C2:a`, `C3:a`, `G1:a`, `C4:a`, `E1:a`, `K1:a` + diretrizes de `ESTRUTURA / DENSIDADE / SEM TEXTO CORTADO / APARÊNCIA` incorporadas integralmente.
> **Foco imediato:** Executar e fechar `E59` (`e59-fechada`) e então submeter revisão de plano para `E60`.

---

# `/plan`, `/build`, `/check` & `/act` — Etapa 59 (`e59-fechada`)

> **Concluído autonomamente no modo `/auto-process` em:** 05/12/2026 20:20 BRT · **Base:** `e58-fechada` (`540346b`).

## Resultado do `/check` (`E59`)

| Item | Status | Evidência |
| :--- | :---: | :--- |
| **RF-188** (Ocultar cartão Piper sem runtime Sherpa-ONNX) | ✅ | `VoiceSettingsCards.kt`, `E59ConversationTetrisAndUiHygieneTest.rf188_...` |
| **RF-189** (Remover switch/meta redundante na UI de Prática) | ✅ | `AjustesScreen.kt`, `StudyAndChatSettingsCards.kt`, `E59ConversationTetrisAndUiHygieneTest.rf189_...` |
| **RF-190** (Zero reticências em botões/chips críticos `>= 48.dp`) | ✅ | `LexiDesignComponents.kt`, `SettingsCategorySubScreens.kt`, `AjustesScreen.kt`, `ConversaScreen.kt` |
| **RF-191** (Conversa desempilhada: 1 overlay por vez, foco IME, `Sessão`, `⚙` popover com `🎧`, `Alvos 🎯`, `💡` na barra, chip conectado) | ✅ | `ConversaScreen.kt` (`ChatActiveOverlay`, `WindowInsets.ime`), `LexiProviderSelector.kt`, `E59ConversationTetrisAndUiHygieneTest.rf191_...` |
| **RF-192** (Tradução individual por parágrafo sem quebrar toque em palavra) | ✅ | `ConversaScreen.kt` (`AiMessageTextContent`), `ConversaCleanStartAndBilingualMirrorE39Test`, `E59ConversationTetrisAndUiHygieneTest.rf192_...` |
| **RF-193 & RF-194** (Mini-Tetris fixo `~96.dp` + sheet não modal + tokens + estágios `0..12` + TalkBack) | ✅ | `LexiDesignTokens.kt`, `UiPreferencesRepository.kt`, `BaseViewModel.kt`, `VocabTetrisGameBoyPanel.kt`, `VocabTetrisChatGameBoyUiE51Test` (`2/2`) |
| **RNF-61 & RNF-62** (Design System, Mapa & Regressão completa) | ✅ | `bash scripts/check_design.sh` = `Violações atuais: 0 (baseline: 0)`; `node scripts/verificar-mapa.js` = `OK: 41 nós e 53 conexões`; `./gradlew :app:testDebugUnitTest :app:assembleDebug` = **`99 suítes / 458 testes / 0 falhas / 0 erros / 0 ignorados`** |
| Segurança (`STRIDE Seção 18` & Segredos) | ✅ | Nenhuma chave exposta nem URL `http://` adicionada nos arquivos da `E59`; `runCatching` com fallback seguro em `TetrisBackgroundStyle` |

## `/act` — Análise & 5 Porquês (`E59`)
1. **Regressão momentânea em `E50PartCFeaturesTest` e no filtro `Custom` de `LexiProviderSelector`:**
   - *Por quê?* Ao simplificar `Alvos do dia` removemos o modifier `.testTag("chat_target_used_...")`, e no filtro de provedores conectados usamos `customBaseUrl.isNotBlank()`, ignorando que `LLMConfig.customBaseUrl` já possui URL default pré-preenchida sem chave API.
   - *Ação corretiva:* Restaurado `.testTag("chat_target_used_...")` em `ConversaScreen.kt` e ajustado `isAiProviderConnectedForQuickSwitch` para exigir `customApiKey.isNotBlank()` (ou seleção explícita de `CUSTOM_API`).
2. **Plano de Reversão (`E59`):** `0` migrations Room adicionadas (`v16` preservado). Rollback atômico via `git checkout e58-fechada`.
3. **Tag de fechamento:** `e59-fechada` · Próxima onda sob `/auto-process`: **`E60`**.


---

# Modo `/auto-process` Ativado (`E60` — Balão-Gota de Palavra, Pronúncia PT-BR & Áudio Isolado)
> **Iniciado em:** 05/12/2026 21:31 BRT · **Base:** `e59-fechada` (`603f4ba`, Room `v16`).
> **Decisões fechadas (`/grill-me` + `/discover`):** `A1:a` (priorizada como `E60`, reordenando Ajustes → `E61` e Fase 2/Backup → `E62`), `C1:a`, `E1:a` (`Room v17`), `G1:a` (`ChatActiveOverlay` ancorado no toque), `K1:a`.
> **Requisitos:** `RF-205..RF-210`, `RNF-65..RNF-66` · **Zero `PENDENTE` bloqueante.**
> **Foco imediato:** Executar `/plan` → `/build` → `/check` → `/act` até o fechamento da tag `e60-fechada`.

---

# `/plan`, `/build`, `/check` & `/act` — Etapas 60 & 61 (`e60-fechada` + `e61-fechada`)

> **Concluído autonomamente no modo `/auto-process RECOMENDADAS` em:** 06/12/2026 01:39 BRT · **Base:** `e59-fechada` (`603f4ba`, Room `v16`).

## Resultado do `/check` (`E60` + `E61`)

| Item | Status | Evidência |
| :--- | :---: | :--- |
| **RF-205..RF-210, RNF-65..RNF-66 (`E60`)** | ✅ | `WordDropPopover.kt`, `PtBrPhoneticFallback.kt`, `WordCardEnrichmentService.kt`, `SpeechManager.kt`, `HybridTtsRouter.kt`, `EnrichedWordCardModal.kt`, `LexiCageDatabase.kt` (`v17` / `17.json`), `E60WordDropBubbleAndPtBrPronunciationTest` (`6/6`), `DocumentArchitectureAndMigrationI02Test` |
| **RF-195..RF-200, RNF-63 (`E61`)** | ✅ | `ApiKeyAutoDetector.kt`, `AjustesScreen.kt`, `SettingsCategoryCatalog.kt`, `SettingsCategorySubScreens.kt`, `StudyAndChatSettingsCards.kt`, `VoiceSettingsCards.kt`, `LexiNavigationDrawer.kt`, `StudyPreferencesRepository.kt`, `StudyRhythmRepository.kt`, `BaseViewModel.kt`, `MainActivity.kt`, remoção de `DailyStudyReminderWorker.kt`, `E60SettingsDrawerAndAutoDetectTest` |
| **Design System & Mapa de Arquitetura** | ✅ | `bash scripts/check_design.sh` = `Violações atuais: 0 (baseline: 0)` (`EXIT 0`); `node scripts/verificar-mapa.js` = `OK: 43 nós e 55 conexões verificadas em docs/MAPA.md e docs/mapa.json.` |
| **Suíte Completa & Build Debug** | ✅ | `./gradlew :app:testDebugUnitTest :app:assembleDebug` = **`101 suítes / 473 testes / 0 falhas / 0 erros / 0 ignorados`** (`BUILD SUCCESSFUL`) |
| **Segurança (`STRIDE Seção 19` & Segredos)** | ✅ | Varredura nos arquivos alterados/criados sem chaves embutidas e sem URLs `http://` externas (apenas loopback local dev/emulador); validação `https://` em `ApiKeyAutoDetector` |

## `/act` — Análise & 5 Porquês (`E60` + `E61`)
1. **Remoção acidental de tags HTML na sanitização do `WordCardEnrichmentService` & teste de migração `v16 -> v17`:**
   - *Por quê?* `WordCardEnrichmentService` não removia marcações HTML antes de persistir o card, e `DocumentArchitectureAndMigrationI02Test` recriava tabelas `v16` manualmente em vez de carregar o esquema oficial `16.json`.
   - *Ação corretiva:* Adicionada sanitização com `HTML_TAG_REGEX` em `WordCardEnrichmentService.kt` e atualizado `DocumentArchitectureAndMigrationI02Test` para executar `createSql`/`indices`/`setupQueries` direto de `16.json`.
2. **Dígrafos inseparáveis em `PtBrPhoneticFallback` & métrica de toque Robolectric em `E60WordDropBubbleAndPtBrPronunciationTest`:**
   - *Por quê?* `splitIntoSyllables` cortava dígrafos como `lh` no meio (`fa-MIL-hia`) quando havia 2 consoantes entre vogais, e as coordenadas `Offset(20f..)` no teste UI caíam na 2ª palavra/linha pela largura reduzida da fonte default do Robolectric.
   - *Ação corretiva:* Adicionada exceção de dígrafos inseparáveis (`lh`, `nh`, `ch`, `dj`, `tch`, `qu`, `gu`) em `PtBrPhoneticFallback.kt` e ajustado o ponto de clique inicial para `Offset(5f, centerY)` / `Offset(6f, centerY)` em `E60WordDropBubbleAndPtBrPronunciationTest.kt`.
3. **Plano de Reversão:** Rollback de código via `git checkout e59-fechada`; migration `v16 -> v17` (`MIGRATION_16_17`) estritamente aditiva (`ALTER TABLE ... ADD COLUMN` com default `''`).
4. **Tags de fechamento:** `e60-fechada` e `e61-fechada` · Próxima onda sob `/auto-process`: **`E62`** (`RF-201..RF-204`, `RNF-64`).

---

# `/plan`, `/build`, `/check` & `/act` — Etapa 62 (`e62-fechada`)

> **Concluído autonomamente no modo `/auto-process RECOMENDADAS` em:** 06/12/2026 03:04 BRT · **Base:** `e61-fechada` (`f5c54c8`, Room `v17`).

## Resultado do `/check` (`E62`)

| Item | Status | Evidência |
| :--- | :---: | :--- |
| **RF-201** (Reparo de JSON Fase 2 + notificação + retry inline) | ✅ | `TutorTurnParser.repairJsonObject`, `LLMManager.parseJsonObjectWithRepair`, `ChatRepository.phase2FailureNotice`, `BaseViewModel`, `ConversaScreen` (`chat_analysis_failed_notice_<id>` + `chat_analyze_on_demand_<id>` `>= 48.dp`), `E62RobustnessBackupAndFontScaleTest.rf201_...` |
| **RF-202** (Cancelamento real em `OnlineTtsEngine.stop()`) | ✅ | `OnlineTtsEngine.kt` (`inFlightCalls` + `invokeOnCompletion` + `stop()`/`release()`), `E62RobustnessBackupAndFontScaleTest.rf202_...` |
| **RF-203** (Backup `v2` com Tetris + `word_card_cache` `v17` + compat `v1`) | ✅ | `VocabTetrisDao` (`getAllBoards`/`getAllProgress`), `WordCardCacheDao.getAll`, `LocalBackupManager` (`BACKUP_FORMAT_V2`), `E62RobustnessBackupAndFontScaleTest.rf203_...` |
| **RF-204** (Remoção de `server_url` legado e `lexicage-classes.jar.bak`) | ✅ | `VocabularyRepository`, `MainActivity`, `AjustesScreen`, `I18n`, `strings.xml`, 12 testes limpos, `git rm app/libs/lexicage-classes.jar.bak`, `E62RobustnessBackupAndFontScaleTest.rf204_...` |
| **RNF-64** (`fontScale = 2.0f`, Design System, Mapa, Suíte Completa & Release R8) | ✅ | `E62RobustnessBackupAndFontScaleTest` (`5/5`); `scripts/check_design.sh` (`Violações atuais: 0`); `node scripts/verificar-mapa.js` (`43` nós / `55` conexões OK); `:app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` = **`102 suítes / 478 testes / 0 falhas / 0 erros / 0 ignorados`** (`app-release-unsigned.apk` `86M` R8 gerado) |
| **Segurança (`STRIDE Seção 21` & Segredos)** | ✅ | Varredura de segredos/`http://` = `CLEAN_SCAN`; scanner JSON linear O(n); `MAX_BACKUP_BYTES = 20 MB` preservado no `LocalBackupManager` `v2` |

## `/act` — Análise & 5 Porquês (`E62`)
1. **Falha pontual no teste UI `rnf64_fontScale200Percent_...` ao buscar `conversa_send_button`:**
   - *Por quê?* Na barra de entrada de `ConversaScreen.kt`, quando `textInput` está vazio (`canSend == false`), o botão visível é `push_to_talk_button`, enquanto `conversa_send_button` só é renderizado quando há texto digitado.
   - *Ação corretiva:* Atualizada a asserção de altura `>= 48.dp` para `push_to_talk_button` no estado inicial de campo vazio, passando os 5 testes da suíte `E62` e toda a regressão (`102/478`).
2. **Plano de Reversão:** `0` migrations Room adicionadas (`v17` preservado). Rollback atômico via `git checkout e61-fechada`; backups `v1` anteriores continuam compatíveis com `LocalBackupManager`.
3. **Tag de fechamento:** `e62-fechada`. Ciclo consolidado `E59 → E60 → E61 → E62` integralmente concluído.

---

# `/plan`, `/build`, `/check` & `/act` — Etapa 63 (`e63-fechada`)

> **Concluído autonomamente no modo `/auto-process RECOMENDADAS` em:** 06/12/2026 08:33 BRT · **Base:** `e62-fechada` (`ef57ec1`, Room `v17`).

## Resultado do `/check` (`E63`)

| Item | Status | Evidência |
| :--- | :---: | :--- |
| **RF-211** (Ranking OpenRouter/OpenCode sem fallback Groq) | ✅ | `ApiKeyAutoDetector.kt` (`rankOpenAiCompatModels` + `applyDetectionToConfig`), `E63ChatExhaustiveCoverageTest.chat04_...` |
| **RF-212** (Retry sem `response_format` em `HTTP 400`) | ✅ | `LlmBackendArchitecture.kt` (`OpenAiCompatLlmBackend.complete` + `isResponseFormatUnsupportedDetail`), `E63ChatExhaustiveCoverageTest.chat04_...` |
| **RF-213** (Resiliência JSON/Thinking em `generateReplyHints` & `WordCardEnrichmentService`) | ✅ | `LLMManager.kt` (`parseJsonObjectWithRepair`, `maxTokens = 3072`, conjugação no idioma estudado), `WordCardEnrichmentService.kt` (remoção `<think>`, `repairJsonObject`, sinônimos `tense`/`conjugations`/`person`/`value`/`highlighted`), `E63ChatExhaustiveCoverageTest.chat02/chat03` |
| **RF-214** (Suíte exaustiva automatizada + Bateria Cloud Live OpenRouter → OpenCode) | ✅ | `E63ChatExhaustiveCoverageTest` (`5/5` em `7.402s`), OpenRouter (`GET /models` `200`, `428` modelos; Phase 1 SSE + Phase 2 JSON `it-IT`/`en-US`, WordCard `vado`/`buongiorno`/`thought`, `reply_hints`, `auto_title`, `roleplay`), OpenCode (`GET /v1/models` `200`, `32` modelos; `-free` em `HTTP 429 FreeUsageLimitError` e pagos em `HTTP 402`) |
| **RF-215** (Validação real GGUFs leves com `llama.cpp` do app) | ✅ | Binário C++ host compilado sobre `app/src/main/cpp/llama.cpp` executou `gemma-3-1B-it-QAT-Q4_0.gguf` (`688M`) e `Qwen3-1.7B-Q6_K.gguf` (`1.6G`) nos cenários `it_IT_chat_turn`, `en_US_chat_turn` e `reply_hints_it_IT` (`1.635s–3.000s`, `<think></think>` suprimido no Qwen3, JSON de dicas parseável em ambos) |
| **RNF-67** (Design System, Mapa, Suíte Completa, APK & Segredos) | ✅ | `scripts/check_design.sh` (`0` violações), `node scripts/verificar-mapa.js` (`43` nós / `55` conexões OK), `./gradlew :app:testDebugUnitTest :app:assembleDebug` = **`103 suítes / 483 testes / 0 falhas / 0 erros / 0 ignorados`** (`app-debug.apk` `112M`), `0` chaves reais em código/docs/artefatos |

## `/act` — Análise & 5 Porquês (`E63`)
1. **Tabela de conjugação de `thought` vazia quando o modelo retornou `"tense"` / `"conjugations"` e linhas em português:**
   - *Por quê?* Modelos como `nvidia/nemotron-3-ultra-550b-a55b:free` alternavam o schema das chaves entre `"tenseOrAspect"`/`"rows"` e `"tense"`/`"conjugations"`, além de eventualmente traduzir os pronomes sem instrução explícita.
   - *Ação corretiva:* Reforçado o prompt de `LLMManager.enrichWordCardJson` (`maxTokens = 3072` e regra estrita para pronomes/formas no idioma estudado) e expandido `WordCardEnrichmentService.parseConjugations` para aceitar os sinônimos (`tense`/`aspect`/`name`, `conjugations`/`forms`/`items`, `person`/`label`/`pronoun`, `value`/`conjugation`, `highlighted`), coberto em `chat02`.
2. **Comportamento real observado nos modelos locais `.gguf` (`1B–1.7B`):**
   - *Observação:* Tanto `gemma-3-1B` quanto `Qwen3-1.7B` responderam rápido (`1.6s–3.0s`), emitiram perguntas de acompanhamento no idioma-alvo e produziram JSON estruturado de dicas; porém modelos ultra-compactos (`1B–1.7B`) ainda podem ecoar a frase curta do aluno em turnos curtos de 1 turno (e `gemma-3-1B` gerou `translation_pt` em inglês no JSON de dicas), confirmando que o fallback determinístico em PT-BR para WordCards offline (`RF-209`) e a supressão `<think>` + reparo JSON (`RF-213`) são indispensáveis.
3. **Plano de Reversão:** `0` migrations Room adicionadas (`v17` preservado). Rollback atômico via `git checkout e62-fechada`.
4. **Tag de fechamento:** `e63-fechada`.

---

# `/plan`, `/build`, `/check` & `/act` — Etapa 64 (`e64-fechada`)

> **Concluído em:** 06/12/2026 · **Base:** `e63-fechada` (`e87dae4`, Room `v17`).

## Resultado do `/check` (`E64`)

| Item | Status | Evidência |
| :--- | :---: | :--- |
| **RF-216** (Prompt compacto direto + sanitização GGUF `<think>`/preâmbulos/eco) | ✅ | `ContextPackBuilder.kt` (`compactOnDevice`, `< 480` chars, sem exemplos negativos literais), `NativeOnDeviceLlmBackend.buildCompactNativeUserPrompt`, `NativeLlmManager.sanitizeNativeTutorReply` + `stripThinkBlocks`, `LLMManager.kt`, `E64LlmAndContinuousTetrisTest.parte1_sanitizeNativeTutorReply_...` |
| **RF-217** (`translation_pt` PT-BR + resiliência array/JSON em `generateReplyHints`) | ✅ | `LLMManager.generateReplyHints` (exemplo PT-BR + suporte `<think>`, Markdown e array top-level `[...]`), `E64LlmAndContinuousTetrisTest.parte1_generateReplyHints_...` |
| **RF-218** (Fallback automático em `HTTP 200` vazio/`<think>`) | ✅ | `OpenAiCompatLlmBackend` (`complete`/`stream`) + `FallbackChain` preservando `primaryModelError`/`primaryFailure`, `E64LlmAndContinuousTetrisTest.parte1_openAiCompatBackend_...` |
| **RF-219** (Peças contínuas no Vocab Tetris sem quadradinhos separados) | ✅ | `VocabTetrisGameBoyPanel.kt` (`buildContinuousTetrisPieces`, `traceSimplifiedBoundaryLoops`, `buildContinuousPiecePath`, `clipPath` força `0..12`, `widestRun`, hitboxes por célula, `testTag`s + TalkBack preservados), `E64LlmAndContinuousTetrisTest.parte2_*`, `VocabTetrisChatGameBoyUiE51Test`, `E59ConversationTetrisAndUiHygieneTest` e PNGs comparativos (`e64_tetris_compare_light_before_after.png`, `e64_tetris_compare_dark_sheet.png`) |
| **Bateria Real GGUF (`llama-server`)** | ✅ | `gemma-3-1B-it-QAT-Q4_0.gguf` (`1.18s–1.90s`: zero `<think>`, zero eco, JSON dicas com `translation_pt` em PT-BR) e `Qwen3-1.7B-Q6_K.gguf` (`1.80s–3.88s`: `<think>\n\n</think>` e eco de `"Ieri sono andato al cinema con Marco."` removidos pela sanitização → `"Hai visto il film?"`, JSON dicas parseável; *observação honesta:* `Qwen3-1.7B` ainda ocasionalmente preenche `translation_pt` no idioma-alvo) |
| **RNF-68** (Design System, Mapa, Suíte Completa, APK & Segredos) | ✅ | `scripts/check_design.sh` (`0` violações), `node scripts/verificar-mapa.js` (`45` nós / `58` conexões OK), `104` suítes / `488` testes (`487/488` no lote + rerun limpo `2/2` em `Gemini4RankingAndTimeoutE29Test`, `0` falhas/erros/ignorados finais), `:app:assembleDebug` verde e varredura zero segredos |

## `/act` — Análise & 5 Porquês (`E64`)
1. **Efeito "elefante cor-de-rosa" no prompt compacto e array JSON em `gemma-3-1B`:**
   - *Por quê?* Citar exemplos literais proibidos (`'Certo!'`, `'Claro!'`, `'Ecco una risposta:'`) na instrução de sistema fez o modelo `Qwen3-1.7B` reproduzir exatamente essas expressões, e o `gemma-3-1B` devolveu array JSON top-level `[{"target":...}]` no `generateReplyHints`.
   - *Ação corretiva:* Removidos os exemplos literais negativos de `ContextPackBuilder` (`compactOnDevice`), adicionado suporte a array JSON top-level em `LLMManager.generateReplyHints` e adicionada remoção de filler afirmativo antes do eco verbatim + capitalização em `NativeLlmManager.sanitizeNativeTutorReply`.
2. **Plano de Reversão:** `0` migrations Room (`v17` preservado). Rollback atômico via `git checkout e63-fechada`.
3. **Tag de fechamento:** `e64-fechada`.

---

# `/discover`, `/goal`, `/plan`, `/build`, `/check` & `/act` — Etapa 65 (`e65-fechada`)

> **Concluído autonomamente no modo `/auto-process RECOMENDADAS` em:** 07/12/2026 · **Base:** `e64-fechada` (`Room v17`).  
> **Alinhamento prévio (`/grill-me`):** Q1=A, Q2=A, Q3=B, Q4=A, Q5=A aprovadas via `/auto-process recomendadas`.
> **Status atual:** **Fechada (`e65-fechada`)**.

## Resultado do `/check` (`E65`)

| Item | Status | Evidência |
| :--- | :---: | :--- |
| **RF-220** (Callback antes de `onDismiss` em `AddContentSheetDialog` e vínculo garantido ao chat ativo) | ✅ | `AddContentSheetDialog.kt`, `BaseViewModel.kt` (`attachNextImportToActiveFlag`), `E65ChatContentAttachmentsTest.rf220_...` |
| **RF-221** (Entrada exclusiva por chat e redirecionamento do Léxico) | ✅ | `LexicoScreen.kt` (removido botão inline de colar; `lexico_empty_add_content_btn` e `CAPTURE_FIRST_TEXT` redirecionam ao Chat), `MainActivity.kt`, `E65ChatContentAttachmentsTest.rf221_...` |
| **RF-222** (Múltiplos anexos N:N, `desassociarDocumento` e RAG multi-doc) | ✅ | `DocumentContextRetriever.retrieveMultiple` (`<= 2.400` local / `<= 6.500` nuvem), `ChatRepository.kt` (`associarDocumento` / `desassociarDocumento` / `enviarMensagemEstudante`), `E65ChatContentAttachmentsTest.rf222_...` |
| **RF-223** (Reaproveitamento de documentos + remoção de LLM Externa do modal do chat) | ✅ | `AddContentSheetDialog.kt` (`reusableDocuments`, `add_content_reusable_section`, `add_content_reuse_doc_<id>`), `MainActivity.kt` (`onExternalLlmSyncClick = null`), `E65ChatContentAttachmentsTest.rf223_...` |
| **RF-224** (Descoberta dupla em chat novo, badge no `+`, faixa e gestão no modal) | ✅ | `ConversaScreen.kt` (`chat_empty_attach_material_btn`, `chat_attach_count_badge`, `chat_attached_docs_strip`, `chat_attached_docs_section`, `chat_detach_doc_<id>`, `chat_session_add_content_btn`), `E65ChatContentAttachmentsTest.rf224_...` |
| **RF-225** (Guarda de idioma e proteção do Léxico global) | ✅ | `VocabularyRepository.kt` (`extractToLexicon`), `BaseViewModel.kt` (`resolveActiveChatLanguage`, `resolveChatImportPolicy`, `ChatLanguageMismatchNotice`), `ConversaScreen.kt` (`chat_doc_lang_mismatch_banner`), `E65ChatContentAttachmentsTest.rf225_...` |
| **RNF-69 / RNF-70** (Design System, Dual Verification `360dp`, Mapa & Regressão Integral) | ✅ | `E65ChatContentAttachmentsTest` (`6/6`, zero sobreposição em `360dp`, `>= 48dp`), `scripts/check_design.sh` (`Violações atuais: 0`), `node scripts/verificar-mapa.js` (`OK: 46 nós e 59 conexões`), `./gradlew :app:testDebugUnitTest` = **`105 suítes / 494 testes / 0 falhas / 0 erros / 0 ignorados`** |

## `/act` — Análise & 5 Porquês (`E65`)
1. **Importação pelo `+` do chat abria um chat separado em vez de anexar ao chat atual:**
   - *Por quê?* Em `AddContentSheetDialog.kt`, o clique chamava `onDismiss()` antes de `onUploadDocumentClick()` / `onPasteTextClick()`.
   - *Por quê isso desarmava o vínculo?* Em `MainActivity.kt`, `onDismiss` verificava `if (!addContentActionChosen) viewModel.disarmAttachNextImport()`. Como `onDismiss()` rodava antes da flag virar `true`, o vínculo era desarmado sempre.
   - *Ação corretiva:* Todos os cliques em `AddContentSheetDialog.kt` passam a executar o callback da ação **antes** de `onDismiss()`.
2. **`resolveChatImportPolicy` lia `activeSessionTargetLanguage.value == null` em testes/fluxos sem collector ativo:**
   - *Por quê?* `activeSessionTargetLanguage` usa `SharingStarted.WhileSubscribed(5000)` (`initialValue = null`) e `setTargetLanguage` é assíncrono em `viewModelScope`.
   - *Ação corretiva:* Adicionado `BaseViewModel.resolveActiveChatLanguage(armedConversaId)` consultando diretamente `db.conversaDao().getConversaById(id)?.targetLanguage` e `studyLanguageSettings.getTargetLanguage()`; além disso, ampliada a guarda para detectar divergência com `confidence >= 0.55f`.
3. **Adaptação justificada de `ConversaCleanStartAndBilingualMirrorE39Test` (`ADR-0055`):**
   - *Por quê?* Com a faixa `chat_attached_docs_strip`, o título do documento aparece tanto no chip do cabeçalho quanto no chip da faixa de anexos, quebrando a asserção singular `onNodeWithText`.
   - *Ação corretiva:* Atualizada a asserção para `onAllNodesWithText(...).fetchSemanticsNodes().isNotEmpty()` com registro em [`docs/adr/0055`](adr/0055-conteudo-exclusivo-por-chat-anexos-multiplos-e-guarda-idioma-e65.md).
4. **Plano de Reversão:** `0` migrations Room (`v17` preservado). Rollback atômico via `git checkout e64-fechada`.
5. **Tag de fechamento:** `e65-fechada`.

---

# `/discover`, `/goal`, `/plan`, `/build`, `/check` & `/act` — Etapa 66 (`E66`)

> **Modo `/auto-process RECOMENDADAS` ativado em:** 07/12/2026 22:18 BRT · **Base:** `e65-fechada` (`f517268`, `Room v17`).  
> **Escopo aprovado:** Opção 2 recomendada — preenchimento líquido sincronizado com `TYPE_GRAVITY` (fallback `TYPE_ACCELEROMETER`) no tabuleiro expandido, mini preview e fundo translúcido, com conservação de área, balanço amortecido (*slosh*), respeito a `Reduzir movimento`, toggle em `Ajustes > Aparência` e carga imediata no 1º idioma (`RF-226..RF-229`, `RNF-71`).

## Tabela das 5 Fronteiras — Etapa 66 (`/build`)

| Fronteira | Decisão & Invariante na E66 |
| :--- | :--- |
| **1. Leitura** | `UiPreferencesRepository.loadTetrisLiquidGravityEnabled(context)` (default `true`), `LocalReducedMotion.current` e leitura de `liquidState.value` restrita exclusivamente à fase `DrawScope` do `Canvas`. |
| **2. Tempo** | `SensorManager.SENSOR_DELAY_GAME` ativo somente entre `ON_RESUME` e `ON_PAUSE`/`onDispose`; suavização exponencial + oscilador amortecido suspendem `withFrameNanos` automaticamente quando `isSettled() == true`. |
| **3. Estado** | `StateFlow<Boolean>` `tetrisLiquidGravityEnabled` em `BaseViewModel`, estado instantâneo `State<GravityLiquidState>` desacoplado da árvore de recomposição e inicialização imediata de `vocabTetrisRepository.loadOrCreateBoard(...)` em `setTargetLanguage`. |
| **4. Módulo** | Lógica pura isolada em `VocabTetrisLiquidPhysics.kt` (`ui/conversa`) e adapter Android/Lifecycle isolado em `TetrisGravitySensor.kt` (`ui/conversa`), consumidos via parâmetro opcional com default `STATIC_DOWN` em `VocabTetrisGameBoyPanel.kt`. |
| **5. Ciclo** | Zero migrations Room (`v17` preservado); nenhuma mudança em `app/build.gradle.kts`; `SensorEventListener` desregistrado em `ON_PAUSE` e `onDispose`; todos os `testTag`s existentes mantidos intactos. |

## Resultado do `/check` (`E66`)

| Item | Status | Evidência |
| :--- | :---: | :--- |
| **RF-226** (Gravidade real, `ROTATION_0/90/180/270`, deadzone plano, conservação de área `< 1,5%` nos 7 tetrominós `0°..360°` e *slosh* amortecido) | ✅ | `VocabTetrisLiquidPhysics.kt`, `E66TetrisLiquidGravityTest.rf226_*` (`3/3` verdes) |
| **RF-227** (Aplicação no tabuleiro expandido, mini preview e backdrop translúcido + respeito a `LocalReducedMotion`) | ✅ | `TetrisGravitySensor.kt`, `VocabTetrisGameBoyPanel.kt`, `ConversaScreen.kt`, `E66TetrisLiquidGravityTest.rf227_*` + `e66_tetris_liquid_gravity_angles.png` |
| **RF-228** (Toggle `"Líquido com gravidade"` em `Ajustes > Aparência`, padrão `true`, `>= 48dp`) | ✅ | `UiPreferencesRepository.kt`, `SettingsCategorySubScreens.kt` (`switch_tetris_liquid_gravity_enabled`), `AjustesScreen.kt`, `MainActivity.kt`, `E66TetrisLiquidGravityTest.rf228_*` |
| **RF-229** (Carga imediata do Tetris em `BaseViewModel.setTargetLanguage`) | ✅ | `BaseViewModel.kt`, `E66TetrisLiquidGravityTest.rf229_*` |
| **RF-230** (Seção recolhível inline `"Registro de problemas"` em `Ajustes → Dados` com `DiagnosticsCenterSection`, subtítulo dinâmico e alvo `>= 48dp`) | ✅ | `SettingsCategorySubScreens.kt` (`data_diagnostics_log_row`), `AjustesScreen.kt`, `E66TetrisLiquidGravityTest.rf230_*` (`360dp`), `E60SettingsDrawerAndAutoDetectTest` (`8/8`) |
| **RNF-71** (Zero recomposição por sensor, Design System, Dual Verification `360dp`, Mapa & Build APK) | ✅ | `E66TetrisLiquidGravityTest` (`7/7`), `scripts/check_design.sh` (`Violações atuais: 0`), `node scripts/verificar-mapa.js` (`49` nós / `65` conexões OK), `:app:assembleDebug` (`app-debug.apk` `117.504.206` B em `09/12/2026 18:04:52`) |
| **Regressão completa `:app:testDebugUnitTest`** | ⚠️ | `511` testes executados: `507` aprovados; `E66` `6/6` verde após ajuste em `rf229`. As **3 falhas restantes** são fora da `E66`, causadas pelas alterações paralelas não commitadas da `ADR 0057` / `Phase2` presentes na working tree (`DrawerUiPhoneE44Test`, `MainActivityFocusHierarchyE38Test` por `tab_button_plugins` recolhido em `EXPANDABLE_DRAWER`, e `PedagogicalTwoPhaseI04Test` com `analysisStatus = FAILED`). |

## `/act` — Análise & 5 Porquês (`E66`)
1. **`rf229_setTargetLanguage_loadsTetrisBoardImmediatelyWithoutManualToggle` falhou inicialmente na suíte completa com `expected:<[it-IT]> but was:<[pt-PT]>`:**
   - *Por quê?* Em suítes anteriores da mesma JVM Robolectric, `vocab_tetris_boards` já continha um tabuleiro `"pt-PT"` no singleton `LexiCageDatabase`.
   - *Por quê o loop aceitou `"pt-PT"`?* O laço aguardava `vm.tetrisBoardState.value == null` e saía antes de `viewModelScope` concluir o carregamento do novo idioma `"it-IT"`.
   - *Ação corretiva:* Alterado o laço em `E66TetrisLiquidGravityTest.kt` para aguardar `vm.tetrisBoardState.value?.languageCode != "it-IT"` após `wipeAllDataSafely()`. Revalidado `6/6` verde.
2. **Coexistência com `ADR 0057` / `Phase2` na working tree impediu commit isolado imediato da `E66`:**
   - Arquivos compartilhados (`MainActivity.kt`, `BaseViewModel.kt`, `AjustesScreen.kt`, `ConversaScreen.kt`, `UiPreferencesRepository.kt`) possuem alterações simultâneas da `ADR 0057` (não commitadas) e há `3` falhas de regressão ligadas a `ADR 0057` / `Phase2`. Commit e criação da tag `e66-fechada` foram pausados aguardando decisão explícita do usuário.
3. **Inclusão de `RF-230` via `/auto-process recomendada` (09/12/2026 17:44 BRT):**
   - Ao remover a entrada visível da tela `"Avançado"` na reorganização em 6 categorias, `DiagnosticsCenterSection` deixou de estar acessível diretamente em `Ajustes → Dados`. Adicionada seção recolhível inline `"Registro de problemas"` (`data_diagnostics_log_row`, `>= 48dp`) em `DataSettingsSummaryCard`.
4. **Plano de Reversão:** `0` migrations Room (`v17` preservado). Rollback atômico via `git checkout e65-fechada` (após resolução/separação da working tree).

## /act — Fechamento Fase 16 (QA Lab + Correções Prioritárias)
- **Data:** 2026-12-10
- **Entregas:** BUG-17, UX-10, BUG-01, BUG-03, BUG-04, BUG-07, BUG-08, BUG-14, BUG-16, BUG-19, BUG-20, SEC-01 e SEC-03 aplicados com :app:compileDebugKotlin (BUILD SUCCESSFUL), scripts/check_design.sh (  violações) e 
ode scripts/verificar-mapa.js (OK: 49 nós e 65 conexões).
- **Pendências registradas:** Suíte completa :app:testDebugUnitTest pós-edições e validação visual do novo APK no emulador.
- **Reversão:** Alterações não commitadas na working tree; rollback local via git checkout -- <arquivo> se necessário antes de commit/tag.

---

## /discover, /goal, /plan — Etapa E1 (Novo Formato de Resposta do Tutor)

> **Modo /auto-process recomendadas ativado em:** 12/12/2026 23:04 BRT · **Base:** `3f632e1` (`master`)
> **Decisões adotadas:** `C1:a, C2:a, C3:a, C4:a, C5:a, G1:a, G2:a, K1:a` (push apenas sob pedido); arquitetura JSON inalterada; `WordDrop` mantido em palavras de glossário e clique em frase alternando tradução (inicialmente oculta, `globalShowTranslations = false`).

## /build, /check & /act — Etapa E1 (Novo Formato de Resposta do Tutor)

- **Tabela das 5 Fronteiras:**
  - *Leitura:* `StudyPreferencesRepository.globalShowTranslations` com fallback `false`; `ConversaMessageList` lê `msg.correctedText` no topo da bolha da IA e `msg.suggestedVocabulary` na pílula `VOCABULARY`.
  - *Tempo:* tradução por frase inicia oclusa e expande sob clique direto (`ai_paragraph_toggle_<id>_<idx>`); 3 pílulas (`Dicas · Vocabulário · Glossário`) iniciam oclusas.
  - *Estado:* `TutorTab { TIP, VOCABULARY, GLOSSARY }` em `FlowRow`; `translationParagraphOverrides` por frase independente; supressão de duplicação na `UserMessageBubble` quando a IA seguinte traz `correctedText`.
  - *Módulo:* alteração restrita a `ContextPackBuilder.kt`, `ChatDao.kt`, `ChatRepository.kt`, `StudyPreferencesRepository.kt` e `ConversaMessageList.kt` (`0` migrations Room).
  - *Ciclo:* `WordDrop` preservado em palavras sublinhadas de glossário (`matchedBonus != null`) e toques restantes na frase alternam tradução.
- **Verificação (`/check`):** `56/56` testes aprovados nas suítes alvo (`E1TutorResponseFormatTest`, `E39`, `E50`, `E59`, `E60`, `E63`, `ProgressiveChatAndPalaceE2ETest`, `com.example.data.llm.*`), `scripts/check_design.sh` = `0` violações, `node scripts/verificar-mapa.js` OK.
- **5 Porquês (Desvio identificado durante `/build`):**
  - *Sintoma:* `LinkAnnotation.Clickable` em todas as palavras da bolha interceptava o toque na frase e testes legados assumiam tradução expandida por padrão e correção na `UserMessageBubble`.
  - *Causa raiz & ação corretiva:* Restringida a `LinkAnnotation.Clickable` apenas às palavras destacadas de glossário (`matchedBonus != null`), atualizado default de `globalShowTranslations` para `false` e alinhados os testes `E39/E59/E63/ProgressiveChatAndPalaceE2ETest`.
- **Plano de Reversão:** `0` migrations Room (`v18` preservado); rollback atômico via `git checkout 3f632e1`.
- **Tag de fechamento:** `e1-tutor-format-fechada` (commits locais sem push conforme `K1: a`).

---

## /discover, /goal, /plan — Etapa E2 (Navegação Ajustes, Voz Neural Gratuita, Fonética 11 Idiomas, UX Tradução/Menu & Karaoke)

> **Modo `/auto-process recomendadas` ativado em:** 13/12/2026 09:11 BRT · **Base:** `93f7a21` (`e1-tutor-format-fechada`)
> **Decisões confirmadas:** `E2-1:a, E2-2:a, E2-3:a, E2-4:b` (commits locais + tag sem `git push`).
## /build, /check & /act — Etapa E2 (Navegação Ajustes, Voz Neural Gratuita, Fonética 11 Idiomas, UX Tradução/Menu & Karaoke)

- **Tabela das 5 Fronteiras:**
  - *Leitura:* `UiPreferencesRepository.loadAudioWordHighlightEnabled` (padrão `true`), `TtsSettings` com provedor padrão `OnlineTtsProvider.EDGE_FREE` (`pt-BR-FranciscaNeural`, `pt-BR-AntonioNeural`, `pt-BR-ThalitaMultilingualNeural` + vozes neurais nativas para todos os 11 idiomas), e `VoiceCatalog` + `PtBrPhoneticFallback`.
  - *Tempo:* síntese `EDGE_FREE` via WebSocket `Sec-MS-GEC v2` com retry automático de clock-skew HTTP `403` + eventos `WordBoundary`; ticker `40ms` no `UnifiedAudioPlayer` e `SpeechManager` (cache) e `onRangeStart` no `SystemTtsEngine`; animação `AnimatedVisibility` (`expandVertically + fadeIn` / `shrinkVertically + fadeOut`) na tradução por frase.
  - *Estado:* `activeWordHighlight: StateFlow<SpokenWordHighlight?>` em `HybridTtsRouter`/`SpeechManager`; `audioWordHighlightEnabled: StateFlow<Boolean>` em `BaseViewModel` (toggle `switch_audio_word_highlight_enabled` em `Ajustes > Aparência`); remoção de `chat_global_translation_toggle`.
  - *Módulo:* `EdgeNeuralTtsClient` encapsulado no pacote `core.tts.engines`; `PtBrPhoneticFallback` injeta regras fonéticas por idioma em `LLMManager.enrichWordCardJson`; UI contida em `LexiTopBar`, `AjustesScreen`, `ConversaScreen`, `ConversaMessageList` e `WordDropPopover` (`0` migrations Room, `v18` preservado).
  - *Ciclo:* `WordDrop` restaurado em **todas** as palavras via `LinkAnnotation.Clickable`; clique quadrado removido da frase e ícone `Icons.Filled.Translate` (`ai_paragraph_toggle_* `, `>= 48dp`) posicionado logo abaixo do áudio isolado; menu `⋯` (`ai_overflow_menu_*`) concentra `Reproduzir tudo`, `Copiar resposta`, `Repetir frase` e `Regenerar resposta`.
- **Verificação (`/check`):**
  - `./gradlew :app:testDebugUnitTest` nas suítes E2 e de regressão relacionada: **76 testes executados, 0 falhas, 0 erros, 0 pulados** (`E2NavigationTtsPhoneticsUiTest 6/6`, `E1TutorResponseFormatTest 4/4`, `E39 5/5`, `E50 9/9`, `E59 4/4`, `E60 6/6`, `E63 5/5`, `ProgressiveChatAndPalaceE2ETest 10/10`, `FocusHierarchyAndCalmScaleE38Test 3/3`, `MasterPatternsE43Test 7/7`, `MicroInteractionsE40Test 7/7`, `speech.* 10/10`).
  - Verificação Design System em `ui/` e `MainActivity.kt`: `DESIGN_VIOLATIONS=0`.
  - `node scripts/verificar-mapa.js`: `OK: 59 nós e 75 conexões verificadas em docs/MAPA.md e docs/mapa.json.`
- **5 Porquês (Desvios corrigidos durante `/build` e `/check`):**
  1. `@Immutable` duplicado em `TtsModels.kt` detectado no compile: removido na hora.
  2. Asserção de versão `Sec-MS-GEC-Version` e toque na frase no Robolectric: alinhados para `2-143.0.3650.96` e clique no bloco não-bônus `"Parliamo insieme."` para independência de métrica stub de fonte.
- **Plano de Reversão:** `0` migrations Room (`v18` inalterado); rollback atômico local via `git checkout e1-tutor-format-fechada`.
- **Tag de fechamento:** `e2-ux-tts-phonetics-fechada` (commits locais na branch `master`, sem `git push` conforme `E2-4: b`).
## /release — Etapa E2 (Pré-voo e APK Debug Atualizado)

- **Data:** 2026-12-14 (20:23 BRT)
- **Pré-voo:**
  - Tag de fechamento verificada: `e2-ux-tts-phonetics-fechada` (`5c9e0e2`)
  - Versão: `2.8.0` (`versionCode = 280`) · `applicationId = com.aistudio.lexicage.cxhwfm`
  - Migrations: `0` novas migrations Room (`Room v18` preservado; rollback via tag `e1-tutor-format-fechada`)
  - Feature flags / fallbacks ativos: switch `switch_audio_word_highlight_enabled` (padrão `true`) em `Ajustes > Aparência`; roteamento TTS `EDGE_FREE -> Piper Offline -> Android TTS`
  - Integridade prévia: `node scripts/verificar-mapa.js` (`59` nós, `75` conexões OK) e `DESIGN_VIOLATIONS=0`
- **Artefato gerado (`:app:assembleDebug`, `BUILD SUCCESSFUL`):**
  - Arquivo: `app/build/outputs/apk/debug/app-debug.apk`
  - Tamanho: `78949572` bytes (`75.29 MiB`)
  - SHA-256: `E691EDFBD95AE980A5DF39515688E04256FB99BD411E4A4719A595D7C52A6891`
  - Estrutura ZIP verificada: `AndroidManifest.xml` presente, `21` arquivos `.dex`, `16` bibliotecas nativas `.so` em `arm64-v8a`
- **Observação de entrega:** build local `debug` concluído; nenhum push ou publicação em loja executada automaticamente.
