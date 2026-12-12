# ADR 0050 — Ajustes em 6 Categorias, Drawer Compacto, Autodetecção de IA e Higiene de Idiomas (`E60`)

- **Data:** 2026-12-05
- **Status:** Aceita (`/auto-process` pós-`e59-fechada`)
- **Evolui:** [ADR 0049](0049-conversa-desempilhada-tetris-mini-sheet-e-higiene-ui-e59.md), [ADR 0044](0044-drawer-lateral-e-unificacao-conversas-sessoes.md)

## Contexto
Após a `E59` desempilhar a aba **Conversa**, a análise estrutural de **Ajustes**, **Drawer** e fluxos internos mostrou novos atritos:
1. A tela inicial de **Ajustes** ainda exibia um atalho paralelo para **"Avançado"**, dividindo configurações de IA, Voz na Nuvem, Modelos Offline, Sincronização LLM e Privacidade entre duas navegações.
2. Em **IA**, o usuário precisava escolher provedor manualmente antes de colar a chave, sem detectar automaticamente prefixos modernos (`AIza`, `AQ.`, `sk-or-`, `sk-ant-`, `gsk_`, `xai-`, `pplx-`, `sk-`) ou URL de servidor próprio (`https://` / Ollama local).
3. Em **Voz & Áudio** e **Dados**, ações relacionadas estavam fragmentadas (catálogo de vozes/cache em cards separados, exportações espalhadas sem seletor unificado).
4. Em **Aparência**, a grade `2×3` de temas exibia legendas extensas em cada cartão; em **Prática**, o nível CEFR estava em linha horizontal estreita sujeita a corte com fonte ampliada (`fontScale = 2.0f`).
5. O **LexiNavigationDrawer** empilhava cabeçalho, botão separado de "Nova conversa", atalhos verticais (`Léxico`, `Escrita`) e lista densa de plugins/histórico, desperdiçando altura útil.
6. Resíduos de italiano fixo permaneciam em fallbacks de `LLMManager`, `ExternalLlmPromptBuilder`, `ExternalLlmSyncParser` e `PluginStoreScreen` (exibindo plugins exclusivos de italiano quando já instalados mesmo com outro idioma ativo), além de `dailyGoalTarget` e `DailyStudyReminderWorker` legados em `StudyPreferencesRepository`.

## Decisões
1. **Ajustes em 6 Categorias Estritas (`RF-195`, `RNF-63`):**
   - A raiz (`settings_categories_home`) exibe **exatamente 6 categorias**: `Prática`, `Idiomas`, `Aparência`, `Voz & Áudio`, `Inteligência Artificial`, `Dados`, **removendo a entrada `"Avançado"`**.
   - Padrão visual unificado: linhas com altura mínima de `48.dp`, título `16.sp`, legenda `13.sp` (até 2 linhas), cabeçalhos de seção `14.sp` com divisores leves (`HorizontalDivider`) evitando cartão dentro de cartão, e rótulos em sans-serif (monospace reservado a números/chaves).
2. **IA em Tela Única & `ApiKeyAutoDetector` (`RF-196`):**
   - `ApiKeyAutoDetector` classifica chaves (`AIza`/`AQ.` → `GEMINI`, `sk-or-`/`sk-ant-`/`gsk_`/`xai-`/`pplx-`/`sk-` → `CUSTOM_API` com baseUrl apropriada, e URLs `https://` ou loopback local → `CUSTOM_API`/`OLLAMA`) sem rejeitar novos formatos via regex restritiva, testando endpoints candidatos via `GET /models` e aplicando `SensitiveDataRedactor`.
   - A tela única **Inteligência Artificial** unifica entrada/chip de detecção automática, `"Testar conexão"` (substituindo o botão de diagnóstico separado), `"Servidor próprio"`, `"Modelos offline"`, `"Sincronizar LLM"` (migrado de Dados) e `"Mais opções"` recolhido (temperatura, fallback e resposta em 2 fases).
3. **Voz & Áudio, Dados, Aparência e Prática Consolidados (`RF-197`, `RF-198`):**
   - **Voz & Áudio** (tela única): voz do dispositivo como padrão, alternância para voz na nuvem reutilizando a chave Gemini, seletor de vozes em sheet com botão preview `▶`, slider de velocidade + `"Ouvir exemplo"`, barra compacta `"$cacheMb / 50 MB · Limpar"` e `"Nuvem e proxy"` recolhido.
   - **Dados**: cartão único `"Exportar"` com seletor `JSON | Anki TSV | CSV`, além de `"Backup e restaurar"`, `"Privacidade e retenção"` (incluindo opt-in Clarity) e `"Apagar dados"` com confirmação explícita.
   - **Aparência**: seções leves `Tema` (grade `3×2` de peças iguais, até 2 linhas de nome + 3 bolinhas de cor, **sem legenda**), `Conforto` e `Tetris`.
   - **Prática**: seleção de nível **CEFR** (> 3 opções) convertida em lista vertical/seletor expansível sem cortes ou truncamento.
4. **Drawer Compacto (`RF-199`):**
   - Cabeçalho em 1 linha com logo/título, botão `🔍` (`drawer_search_toggle`) e botão `✎` (`chat_new_free_session_btn`), removendo a linha avulsa `"Nova conversa"`.
   - Atalhos `Léxico` e `Escrita` dispostos lado a lado (`>= 48.dp`), 1 faixa horizontal de plugins fixados filtrados pelo idioma ativo + botão `"Todos"`, filtro `★` e itens de conversa (`>= 48.dp`, `15.sp`) ocultando bandeira quando houver apenas 1 idioma.
5. **Higiene de Idioma Alvo & Unificação de Metas/Lembrete (`RF-200`):**
   - Remoção definitiva de `dailyGoalTarget` / `setDailyGoalTarget` em `StudyPreferencesRepository` e eliminação do `DailyStudyReminderWorker` legado, com migração idempotente única de `lexicage_study_rhythm` (`reminder_enabled`, `reminder_hour`) para `StudyPreferences`.
   - Remoção de fallbacks fixos em italiano (`"it"`, `"Sostantivo"`, `approximateItalianIpa` automático para qualquer idioma) em `LLMManager`, `ExternalLlmPromptBuilder` e `ExternalLlmSyncParser`.
   - Em `PluginStoreScreen` e no Drawer, plugins marcados `isCuratedItalianOnly` são exibidos apenas quando `activeTargetLanguage` é italiano (`it`) ou nulo/vazio, evitando vazamento para outros idiomas mesmo se previamente instalados.

## Impacto nos Testes Existentes
As suítes que verificavam a entrada `"Avançado"`, a grade `2×3` com subtítulos de tema, a fila vertical do Drawer ou a classe removida `DailyStudyReminderWorker` são atualizadas junto da entrega da `E60`:
- `AdvancedSettingsFocusModeE37Test`, `AccessibilityAndThemesE2ETest`, `MainActivityAndTabsEndToEndTest`, `LiquidGlassHarmonizationE2ETest`, `LlmAndUiPolishTest`, `DrawerUiE44Test`, `StudyRhythmAndReminderE18Test`, `HybridTtsEngineE42Test`, `StabilizationI07Test`, `MasterPatternsE43Test` e `ConversaAndProviderSelectE23Test`.
