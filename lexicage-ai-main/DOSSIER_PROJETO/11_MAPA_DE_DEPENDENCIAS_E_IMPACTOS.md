# 11 — Mapa de Dependências e Impacto de Alterações

> **Referências cruzadas:** [06_ARQUITETURA_TECNICA.md](06_ARQUITETURA_TECNICA.md) · [07_BANCO_DE_DADOS_E_MODELOS.md](07_BANCO_DE_DADOS_E_MODELOS.md) · [10_DIAGNOSTICO_ATUAL.md](10_DIAGNOSTICO_ATUAL.md)

Este guia orienta decisões de evolução do produto indicando o raio de impacto de cada mudança.

---

## 1. Matriz de Impacto Cruzado

| Elemento | Depende de | Arquivos Envolvidos | Impacto de Alteração | Riscos |
| :--- | :--- | :--- | :--- | :--- |
| **Schema do Banco Principal** | Room v6, DAOs, Repositórios | `LexiCageDatabase.kt`, `*Dao.kt`, `VocabularyRepository.kt`, `ChatRepository.kt` | Exige incremento de versão + `Migration` aditiva (ou perda de dados em usuários atuais) | Alto (quebra de inicialização se faltar migration) |
| **Contrato JSON do Chat IA** | `ContextPackBuilder` + `TutorTurnParser` | `ContextPackBuilder.kt`, `TutorTurnParser.kt`, `LLMManager.kt`, `ChatRepository.kt` | Alterar chaves exige atualizar prompt + parser + testes de compatibilidade (`TutorTurnParserTest`) | Médio (LLMs menores/antigos podem quebrar parsing) |
| **Regra de Aprendizado (3+2)** | `ChatRepository` + `UsageEvaluator` + `SpacedRepetitionEngine` | `ChatRepository.kt`, `UsageEvaluator.kt`, `SpacedRepetitionEngine.kt`, `ChatDao.kt` | Alterar limiares (`minUsos=3, minDias=2`) muda contagem de `learnedWords` e Pareto | Baixo/Médio (impacta métricas exibidas na UI e testes) |
| **Design System Liquid Glass** | Tokens, Temas, Linter | `LexiDesignTokens.kt`, `Theme.kt`, `LexiDesignComponents.kt`, `scripts/check_design.sh` | Mudanças de tokens propagam automaticamente para todas as telas e os 12 workspaces | Baixo se usar `theme.colors.*`; Alto se violar contraste WCAG |
| **Ponte de Plugins (`LexiCoreBridge`)** | `PluginRegistry`, `BaseViewModel`, 12 Workspaces | `LexiCoreBridge.kt`, `PluginContracts.kt`, `PluginRegistry.kt`, `MainActivity.kt`, `plugins/*.kt` | Adicionar novos campos obrigatórios no construtor quebra os 12 workspaces e testes E2E | Médio (mitigável usando parâmetros com valor padrão) |
| **Pipeline OCR Manuscrito** | `DrawingCanvas`, `WritingLabViewModel`, `LLMManager` | `DrawingCanvas.kt`, `WritingLabViewModel.kt`, `LLMManager.kt` | Mudanças no prompt ou formato PNG afetam fidelidade pedagógica sem autocorreção | Médio |
| **Backend `server.py`** | FastAPI, SpaCy, SQLite | `server.py`, `AjustesScreen.kt` | Atualmente isolado; alterações em `server.py` não afetam o app Android até que `/api/ingest` seja integrado | Baixo |

---

## 2. O que Pode Ser Alterado de Forma Independente
- **Textos, curadoria e lógica interna de qualquer um dos 12 workspaces** em `app/src/main/java/com/example/ui/screens/plugins/*.kt` (desde que mantenham os `testTag`s e o contrato de `LexiCoreBridge`).
- **Paletas e aparência de qualquer um dos 6 temas** em `ThemeConfig.kt` (validados por `ThemeContrastAccessibilityTest`).
- **Catálogo de modelos offline** em `NativeLlmModelSpec.CATALOG` (`NativeLlmModels.kt`).
- **Endpoint/implementação do `server.py`** enquanto não houver consumo ativo de `/api/ingest`.

## 3. Pontos Seguros de Extensão (Extension Slots)
1. **Novo Plugin:** Adicionar `PluginDescriptor` em `PluginRegistry.DEFAULT_CATALOG` + composable em `ui/screens/plugins/` + entrada no `when (pluginId)` de `PluginStoreScreen.kt`.
2. **Novo Provedor de LLM:** Adicionar entrada no enum `LLMProvider` (`LLMModels.kt`) + método `try*` em `LLMManager.kt` + card em `AjustesScreen.kt`.
3. **Novo Evento de Domínio:** Adicionar `data class` em `sealed interface LexiPluginEvent` (`LexiCoreBridge.kt`).
4. **Novo Idioma de Estudo:** Expandir tabelas Zipf/traduções em `VocabularyRepository.kt` e parametrizar o idioma no prompt de `ContextPackBuilder.kt`.

## 4. Decisões Necessárias Antes de Novas Mudanças
1. **Definir o destino do motor C++ `llama.cpp` e de `server.py`:** Ligar ao build / integrar ingestão PDF remota, ou remover código morto para enxugar o repositório.
2. **Definir política de armazenamento seguro de chaves:** Migrar `SharedPreferences` de chaves de API para `EncryptedSharedPreferences` / Keystore antes de qualquer release pública.
3. **Definir política HTTP local:** Permitir cleartext apenas para IPs locais (`network_security_config.xml`) caso Ollama e `server.py` sejam prioridades em produção.
