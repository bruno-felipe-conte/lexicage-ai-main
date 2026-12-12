# ADR-0021: Conector Google Docs REST v1 (`docs.googleapis.com`) e Expansão do Catálogo de Plugins (12 → 13)

- **Data:** 2026-11-25
- **Status:** Aceita
- **Etapa:** Etapa 22 (`e22-fechada`)

## Contexto
O LexiCage AI precisava integrar leitura e escrita de documentos do Google Docs (`https://docs.googleapis.com/v1`) sem adicionar SDKs pesados da Google ao APK nem exigir escopos OAuth 2.0 restritos/sensíveis (`auth/documents`).

## Decisão
1. **Cliente REST nativo em `OkHttp` (`GoogleDocsApiClient`):** implementa diretamente os 3 métodos canônicos da Google Docs API v1 (`documents.get?includeTabsContent=true`, `documents.create`, `documents.batchUpdate` com `writeControl.requiredRevisionId` e `updateTextStyle`), com backoff exponencial + jitter em `HTTP 429` e validação estrita de `documentId` na borda contra SSRF/path traversal.
2. **Escopo mínimo `drive.file` + `SecretCipher` + Slot `GoogleDocsAuthProvider`:** utiliza `https://www.googleapis.com/auth/drive.file` (não-sensível), cifra o Access Token OAuth 2.0 no Android Keystore via `SecretCipher` e define a interface `GoogleDocsAuthProvider` como slot de extensão para Google Play Services `AuthorizationClient`.
3. **Expansão do catálogo de plugins (12 → 13):** adiciona `PLUGIN_GOOGLE_DOCS = "connector_google_docs"` (`category = CONNECTOR`, `status = EXPERIMENTAL`) ao `PluginRegistry.DEFAULT_CATALOG` e ao mapa `PLUGIN_WORKSPACE_RENDERERS`.

## Consequências
- As asserções de contagem total do catálogo em `AllTwelvePluginsEndToEndTest` e `P1ArchitectureAndResilienceTest` são atualizadas de `12` para `13`, mantendo 100% dos plugins cobertos ponta a ponta sem apagar nenhum teste.
- Nenhuma nova dependência Gradle é introduzida; o APK permanece enxuto.
