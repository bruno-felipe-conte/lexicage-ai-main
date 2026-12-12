# ADR 0010: Segurança e Privacidade BYOK — Keystore AES-GCM, Header `x-goog-api-key`, Toggle Explícito de Nuvem e Delimitadores `<texto>`

> **Status:** Aprovado (Etapa 11 — E11)  
> **Data:** 21/11/2026  
> **Contexto:** Seção 3 da auditoria técnica (Segurança e privacidade).

---

## Decisões Tomadas

1. **Zero chaves em Query String:** Removida a última ocorrência de `?key=` em `LLMManager.tryGemini`; todas as chamadas Gemini usam exclusivamente o header `x-goog-api-key`.
2. **Criptografia de Segredos em Repouso (`SecretCipher`):**
   - Criado `com.example.data.security.SecretCipher` baseado em `AndroidKeyStore` (`AES/GCM/NoPadding`, 256 bits) com formato prefixado `enc_v1:<iv_b64>:<ct_b64>`.
   - Chaves `geminiApiKey`, `customApiKey` e `hfToken` passam a ser gravadas criptografadas, com migração retrocompatível automática de valores legados em texto claro.
3. **Consentimento Explícito de Nuvem no Modo Offline (`allowCloudFallbackInNative`):**
   - Adicionado `LLMConfig.allowCloudFallbackInNative: Boolean = false` (persistido).
   - Quando `provider == LLMProvider.NATIVE` e `allowCloudFallbackInNative == false`, o app nunca envia chat, história ou imagem OCR para a nuvem silenciosamente.
4. **Delimitadores Anti-Injection:** Substituído `\"\"\"` literal em `analyzeWriting` por `<texto>...</texto>` com instrução explícita de tratar o conteúdo como dado literal.
