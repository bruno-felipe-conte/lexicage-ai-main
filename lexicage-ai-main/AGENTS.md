# LexiCage AI — Regras para agentes e contribuidores

## UI / Design (obrigatório)

Toda alteração visual segue [docs/design-system.md](docs/design-system.md) e a metáfora do **Cilindro Translúcido com Água Dentro (Liquid Glass)**. Resumo:

1. Cores sólidas só via `theme.colors.*`; superfícies translúcidas (`surfaceTranslucent`, `surfaceModalTranslucent`), raios (`radiusSmall`/`Medium`/`Large`/`Modal`), espaços e `touchTargetMin` só via `LocalLexiTokens.current`; tipografia preferencialmente via `MaterialTheme.typography.*` (já mapeada para `Lora`, `Plus Jakarta Sans` e `JetBrains Mono`).
2. Reutilize `LexiSurfaceCard`, `LexiGlassBottomDock`, `LexiGlassInputBar`, `LexiPillBadge`, `LexiSectionHeader`, `LexiSegmentedControl`, `LexiActionButton`, `LexiEmptyState` antes de criar qualquer componente.
3. Clicáveis customizados usam `bouncingClickable`; estados ativos contínuos usam `gentlePulse(active = ...)`.
4. **Alvos de Toque (WCAG 2.2 AA):** Todo elemento interativo (botões, pílulas, seletores segmentados, chips) DEVE ter dimensão mínima de toque de 48dp (`minHeight = 48.dp` ou `heightIn(min = 48.dp)`).
5. **Proibição de Bancada de Testes:** Provas de conceito e mockups enviados que contenham sliders de calibração, diagramas de raios, controles de dispersão óptica ou bancadas de laboratório servem apenas como referência visual de estilo. NUNCA coloque esses controles na interface do aplicativo real; implemente exclusivamente as abas e recursos do produto final.
6. Suporte aos 7 temas dinâmicos (3 claros: Cupertino Pure, Pergaminho, Sálvia; 4 escuros: Espresso, Midnight, Floresta, Agent Dark).
7. **Estabilidade Compose (60/120 fps):** Modelos de dados transmitidos a telas e listas (`LazyColumn`/`LazyRow`) DEVEM usar `@androidx.compose.runtime.Immutable` para evitar recomposições redundantes.
8. **Segurança de Rede & Conectores:** Webhooks e APIs externas DEVEM exigir protocolo seguro `https://` na validação de borda do cliente; tráfego em texto claro é estritamente proibido (`usesCleartextTraffic="false"`).
9. Nunca remova nem renomeie `testTag` existente; nunca altere lógica ao mexer em visual.
10. Rode `scripts/check_design.sh` e `:app:compileDebugKotlin` antes de concluir.

Decisões de origem: [docs/adr/0002-design-system-e-identidade-visual-lexicage.md](docs/adr/0002-design-system-e-identidade-visual-lexicage.md) e [docs/adr/0003-liquid-glass-dock-e-reformulacao-visual.md](docs/adr/0003-liquid-glass-dock-e-reformulacao-visual.md).

## Validação Visual & Screenshots

Em ambientes WSL2/headless sem emulador Android (AVD) ativo, gere capturas visuais de alta fidelidade via pipeline Stitch CLI (`scratch/build_*_renders.js`), renderizando páginas com os tokens Liquid Glass exatos e salvando PNGs no diretório de artefatos.

## Build & Testes

- Use `JAVA_HOME` apontando para um JDK 17 ao rodar `./gradlew`.
- Nunca execute duas tarefas `./gradlew testDebugUnitTest` concorrentemente no mesmo workspace (compartilham `app/build/test-results/testDebugUnitTest/binary/` e causam `NoSuchFileException`); serialize sempre.
- Em testes Compose com `Dialog(usePlatformDefaultWidth = false)` aberto (`LexiGlassModalContainer`), use `onAllNodes(isRoot()).onFirst()` em vez de `onRoot()`.
- `PluginRegistry.getInstance(context)` persiste estado em `SharedPreferences` entre testes Robolectric; higienize o estado inicial antes de testar fluxos da aba `AVAILABLE`.

## Git & Ambiente Híbrido (WSL2 / Windows)

- **Numeração de Etapas PDCA:** Antes de redigir `/goal` ou criar tags de fechamento de etapa (`eN-fechada`), consulte sempre `git tag -l "*fechada" | sort -V` para identificar a sequência real mais recente e evitar colisões de tags existentes.
- **Sincronização com GitHub (Push):** No ambiente WSL2 sem credencial interativa, instrua o usuário a executar o push no PowerShell do Windows sempre acompanhado do `cd` explícito para a pasta do projeto:
  `cd "C:\Users\bruno\Downloads\lexicage-ai (1)"; git push origin main --tags`
- **Configuração de Credenciais:** Nunca configure `credential.helper` com caminhos de Linux (`/mnt/c/...`) no `.git/config` local compartilhado, pois o Git nativo do Windows compartilha este arquivo e gerará avisos de arquivo inexistente.

## Arquitetura LLM & Provedores (Invariantes)

Ao alterar `LLMManager.kt`, `LlmBackendArchitecture.kt`, `ApiHealthDiagnostic.kt`, `ContextPackBuilder.kt` ou `BaseViewModel.kt`, preserve obrigatoriamente:

- **Isolamento de fallbacks por provedor (OpenRouter / OpenAI-compat):** Nunca envie modelos de fallback específicos de um provedor (ex.: `llama-3.1-8b-instant` do Groq) para outra `baseUrl` (OpenRouter, Hugging Face Router, OpenCode). Filtre modelos incompatíveis por `baseUrl` e continue a cadeia de fallback em `HTTP 400` de modelo indisponível (`"Model is unavailable"`, `"not a valid model"`, `"Upstream request failed"`).
- **Preservação do erro primário (`FallbackChain` + `LLMManager`):** Quando o provedor principal falhar (ex.: `gemini` com `HTTP 503`) e o fallback secundário também falhar (ex.: `custom` com `HTTP 400`), preserve `primaryFailure` e reporte o `backendId` real que falhou — nunca mascare o erro principal nem rotule erro de um backend com o nome de outro.
- **Orçamento de tokens & compatibilidade de modelos *thinking*:** Mantenha `maxTokens >= 2048` nas Fases 1 e 2 em nuvem para evitar cortes no meio da palavra quando `thoughtsTokenCount` consome o orçamento (ex.: `gemini-4-hydrogen`). Não injete `thinkingConfig` globalmente em sondas/chamadas, pois modelos como `gemini-3.5-flash-lite` retornam `HTTP 400`.
- **Diagnóstico & códigos de erro limpos:** Singletons de `LlmError` devem ser `data object` (evita vazamento de endereço JVM `LlmError$Auth@...` em logs/métricas). Em `ApiHealthDiagnostic`, mantenha `readTimeout >= 25s`, classifique `HTTP 400` de modelo indisponível como `API_PROVIDER_DOWN`, e em `probeNative()` sem modelo ativo reporte `NETWORK_OR_DEVICE` (nunca `API_KEY_INVALID`). Em `BaseViewModel`, mapeie `LlmTurnException.llmError` diretamente sem reutilizar `AppErrorReporter.lastErrorEvent` antigo.
- **Prompt compacto on-device (`GGUF` / `llama.cpp`):** Modelos locais compactos (`0.5B`–`1.7B`) devem usar `compactOnDevice = true` (~40 palavras) e `buildCompactNativeUserPrompt`, evitando eco da pergunta causado por system prompts longos (`1200+ chars`) ou sufixos `"\nTutor:"` no bloco `user`.

