# ADR 0012: Repositório Dedicado de Configurações LLM (`LlmSettingsRepository`), Switches de Privacidade/Ollama na UI e Limpeza de Legado

> **Status:** Aprovado (Etapa 13 — E13)  
> **Data:** 22/11/2026  
> **Contexto:** Frente 1 de polimento pós-auditoria (desacoplamento de persistência, UI de controles de privacidade/Ollama, remoção de código duplicado legado e correção de `BUR-07`).

---

## Decisões Tomadas

1. **Fonte Única de Persistência (`LlmSettingsRepository`):**
   - Criado `com.example.data.llm.LlmSettingsRepository` unificando leitura/escrita de `LLMConfig` (com `SecretCipher` AES-GCM para chaves BYOK) usada tanto por `BaseViewModel` quanto por `LLMManager`.
   - `LLMManager.rememberObservedConfig` deixa de regravar `SharedPreferences` a cada requisição HTTP.
   - Removido o acoplamento circular `LLMManager.bindContext` do construtor de `NativeLlmManager`.
2. **Controles Explícitos em `AjustesScreen`:**
   - Adicionados switches com alvo de toque `>= 48.dp` para `ollamaEnabled` (`switch_ollama_enabled`) e `allowCloudFallbackInNative` (`switch_allow_cloud_fallback_native`).
3. **Eliminação de Legado Duplicado:**
   - `LLMManager.generate` marcado como `@Deprecated("Use generateTutorTurn")` e roteado pela `FallbackChain`, eliminando `tryGemini`, `tryCustomApiWithFallback`, `tryOllama` e `tryNativeChat`.
4. **Resolução de `BUR-07`:**
   - Em `MainActivityRealWorldJourneyE2ETest`, aguardada a conclusão assíncrona do download simulado do plugin antes de clicar em `button_open_plugin_flashcards_3plus2` (`waitUntil`).
