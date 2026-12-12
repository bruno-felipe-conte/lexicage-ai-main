# Contrato Versionado `word-card-ptbr-v2` — Card & Balão-Gota com Pronúncia para PT-BR e Áudio Isolado

- **Versão:** `v2` (evolução aditiva e retrocompatível do contrato de card enriquecido `E50`)
- **Etapa de Origem:** `E60` (`ADR 0051`)
- **Produtores / Consumidores:** `LLMManager.enrichWordCardJson`, `WordCardEnrichmentService`, `PtBrPhoneticFallback`, `WordCardCacheEntity` (`Room v17`), `SpeechManager` / `HybridTtsRouter`, `WordDropPopover`, `EnrichedWordCardModal`
- **Compatibilidade:** Estritamente aditiva sobre `Room v16` (`MIGRATION_16_17` adicionando colunas `TEXT NOT NULL DEFAULT ''`). Todos os novos parâmetros de funções e modelos têm valores padrão para zero quebra em chamadores legados.

---

## 1. Schema JSON de Borda (`LLMManager.enrichWordCardJson` → `WordCardEnrichmentService`)

```json
{
  "conceptStudied": "Explicação curta do conceito no idioma estudado (BCP-47)",
  "conceptNative": "Conceito claro em português do Brasil (priorizando a frase de contexto, quando informada)",
  "translation": "Tradução direta",
  "meaning": "Significado prático, nuances de uso e breves sentidos alternativos comuns",
  "pronunciation": "/IPA/ ou transliteração oficial (exibida discretamente no Card Completo)",
  "pronunciationPtBr": "Leitura aportuguesada silabada com tônica em MAIÚSCULAS (ex.: 'buôn-DJÔR-no', 'tót')",
  "articulationTipPtBr": "1 dica curta de posição de boca/língua para som ausente no PT-BR (ou '')",
  "exampleSentence": "Frase curta e natural no idioma estudado",
  "exampleTranslation": "Tradução da frase de exemplo em pt-BR",
  "isVerb": false,
  "verbInfinitive": "",
  "conjugationGroup": "",
  "currentFormLabel": "",
  "conjugationSections": []
}
```

### Limites e Sanitização na Borda
| Campo / Entrada | Limite / Regra | Fallback / Defesa |
| :--- | :--- | :--- |
| `word` | `trim().take(120)` (prompt) / `MAX_FIELD_LENGTH = 500` (parse) | Rejeita string vazia antes de chamar rede/cache. |
| `sentenceContext` | Quebras de linha e caracteres de controle normalizados para espaço; `trim().take(240)`; aspas duplas neutralizadas para simples antes de compor o prompt. | Omitido do prompt quando em branco. Não altera `cacheKey` (`lang\|word\|nativeLang`) para manter abertura em `0ms`. |
| Todos os campos textuais de saída (`conceptStudied`, `conceptNative`, `translation`, `meaning`, `pronunciation`, `pronunciationPtBr`, `articulationTipPtBr`, `exampleSentence`, `exampleTranslation`, etc.) | Remoção de tags HTML/XML (`<[^>]{1,120}>`), colapso de múltiplos espaços em 1 espaço e `.take(500)`. | Se `pronunciationPtBr` vier vazio ou ausente da IA, `WordCardEnrichmentService.parseAiResponseToCard` preenche via `PtBrPhoneticFallback.estimate(languageCode, word)` (e aproveita `articulationTipPtBr` local se também vazio). |

---

## 2. Persistência Room `v17` & Re-enriquecimento Silencioso (`word_card_cache`)

- **Chave primária imutável:** `cacheKey = "<langBcp47>|<word.lowercase()>|<nativeBcp47>"`.
- **Colunas adicionadas na `MIGRATION_16_17`:**
  - `pronunciationPtBr TEXT NOT NULL DEFAULT ''`
  - `articulationTipPtBr TEXT NOT NULL DEFAULT ''`
- **Política de leitura e re-enriquecimento (`C1:a` / `RF-208`):**
  1. Se `cachedCard != null && cachedCard.pronunciationPtBr.isNotBlank()` → retorna `Loaded(cachedCard, needsBackgroundPtBrRefresh = false)` em **`0ms`** sem rede.
  2. Se `cachedCard != null && cachedCard.pronunciationPtBr.isBlank()` (registro legado `v16`) → retorna imediatamente `Loaded` preenchido na hora por `PtBrPhoneticFallback.estimate(...)`, com `needsBackgroundPtBrRefresh = allowCloudFetch`.
  3. Quando `needsBackgroundPtBrRefresh == true`, `BaseViewModel` dispara re-enriquecimento silencioso em segundo plano via nuvem e atualiza o estado somente se a mesma palavra ainda estiver aberta (falhas em segundo plano são silenciadas mantendo o fallback local visível).

---

## 3. Regra Offline / Provedor Nativo `1B–1.7B` (`RF-209`)

- Quando `allowCloudFetch == false` (dispositivo offline ou `llmConfig.provider == LLMProvider.NATIVE`):
  - **Proibido** invocar `LLMManager.enrichWordCardJson` ou o modelo local `1B–1.7B` (zero latência e zero alucinação fonética).
  - Se houver cache em `word_card_cache`, retorna o cache completado por `PtBrPhoneticFallback` com aviso `Offline/local: exibindo versão salva em cache.`.
  - Se não houver cache, retorna `EnrichedWordCardUiState.Loaded(buildLocalFallbackCard(...), notice = "Modo offline/local: pronúncia aproximada para PT-BR. Toque em 'Enriquecer com IA' quando estiver online.")` com tradução local (quando disponível via `LemmaItem` ou glossário) + aproximação fonética PT-BR determinística + IPA aproximado (`LanguageCatalog.approximateIpaFor`).

---

## 4. Contrato de Áudio Isolado por Taxa (`SpeechManager` & `HybridTtsRouter`)

- **Constantes canônicas em `SpeechManager`:**
  - `ISOLATED_NORMAL_RATE = 1.0f`
  - `ISOLATED_SLOW_RATE = 0.65f`
- **API pública:**
  - `SpeechManager.speakIsolatedWord(word: String, rate: Float = ISOLATED_NORMAL_RATE)`
  - `HybridTtsRouter.speak(rawText: String, locale: String = "", speedOverride: Float? = null)`
- **Invariante obrigatória (`RF-207`):** reproduzir uma palavra em `1.0f` ou `0.65f` calcula `effectiveRate = rate.coerceIn(0.5f, 2.0f)` apenas para a chave de cache `TtsAudioCache.computeKey` e para `TtsRequest.speed` daquela reprodução. **`_speechRate.value` do `SpeechManager` e `TtsSettings.speed` do `HybridTtsRouter` jamais podem ser mutados por `speakIsolatedWord` / `speedOverride`.**
