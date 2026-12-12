# ADR 0020 — Plugins Multi-idioma, Metadados no `PluginRegistry` e Triagem `I-08` (Etapa 21)

- **Status:** Aceito e Implementado (Etapa 21 — `e21-fechada`)
- **Data:** 24/11/2026
- **Decisores:** Equipe LexiCage AI

## Contexto

1. Os workspaces geradores (`GradedStorytellerWorkspace`, `SocraticCageRoleplayWorkspace`, `DialoghiContextualWorkspace`) ignoravam `bridge.activeTargetLanguage`, gerando histórias e diálogos em italiano mesmo em sessões de inglês/espanhol/francês.
2. `PluginCatalogCard` mantinha um `setOf(...)` hardcoded para decidir quando exibir a badge `🇮🇹 Acervo IT`.
3. Os módulos pendentes de triagem `I-08` (`AnkiNotionConnector`, `ObsidianVaultSync`, `LyricWordSync`) precisavam de sinalização explícita `Beta` (`isExperimental = true`) orientada a dados.

## Decisão

1. Adicionar `isCuratedItalianOnly` e `isExperimental` ao `PluginDescriptor`, populados diretamente em `PluginRegistry.DEFAULT_CATALOG` e consumidos dinamicamente em `PluginCatalogCard`.
2. Injetar `LanguagePresetRegistry.forCode(bridge.activeTargetLanguage)` nos prompts e cenários de `GradedStorytellerWorkspace`, `SocraticCageRoleplayWorkspace` e `DialoghiContextualWorkspace`.
