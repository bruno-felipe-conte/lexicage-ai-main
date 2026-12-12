# Relatório de Verificação Independente — `/check`
## Etapa 21 (E21): Plugins Multi-idioma, Metadados no `PluginRegistry` & Triagem `I-08`

> **Etapa:** E21 · **Fase:** C (Verificação) · **Data:** 24/11/2026  
> **ADR Vinculado:** [ADR 0020](adr/0020-plugins-multi-idioma-metadados-e-triagem-i08.md)  
> **Status:** ✅ **100% APROVADO**

---

## 1. Critérios de Aceite × Evidência

| Item | Critério de Aceite | Evidência de Verificação | Status |
| :--- | :--- | :--- | :---: |
| **Metadados `PluginRegistry` + Triagem `I-08`** | `isCuratedItalianOnly` e `isExperimental` em `PluginDescriptor`; hardcode `"Acervo IT"` removido de `PluginCatalogCard`; badge `Beta` nos 3 módulos `I-08` (`AnkiNotion`, `Obsidian`, `LyricSync`) | [`PluginManager.kt`](../app/src/main/java/com/example/data/PluginManager.kt), [`PluginRegistry.kt`](../app/src/main/java/com/example/data/PluginRegistry.kt), [`PluginStoreScreen.kt`](../app/src/main/java/com/example/ui/screens/PluginStoreScreen.kt) + [`PluginsMultiLanguageE21Test.kt`](../app/src/test/java/com/example/PluginsMultiLanguageE21Test.kt) | ✅ |
| **Geradores Multi-idioma** | `GradedStorytellerWorkspace`, `SocraticCageRoleplayWorkspace` e `DialoghiContextualWorkspace` injetam `LanguagePresetRegistry.forCode(bridge.activeTargetLanguage)` | 3 workspaces atualizados + teste de `buildScenariosFromLemmas` em inglês (`en`) verde | ✅ |
| **Design & Regressão** | 0 violações + `AllTwelvePluginsEndToEndTest` + `StudyIntentAndFsrsBridgeE17Test` verdes | `scripts/check_design.sh` = **0 violações**; **BUILD SUCCESSFUL** | ✅ |
