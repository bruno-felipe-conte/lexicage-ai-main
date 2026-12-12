# ADR 0019 — Escrita Multi-idioma, UX OCR Offline e Enriquecimento de Lemas por Idioma com Throttling Nativo (Etapa 20)

- **Status:** Aceito e Implementado (Etapa 20 — `e20-fechada`)
- **Data:** 24/11/2026
- **Decisores:** Equipe LexiCage AI

## Contexto

A auditoria funcional pós-`I-07` identificou três falhas de impacto alto em sessões multi-idioma e modo offline:
1. `WritingLabViewModel.analyzeConsolidatedText` e `BaseViewModel.runWritingAnalysis` não repassavam `activeSessionTargetLanguage` para `LLMManager.analyzeWriting`, e `generateNativeWritingAnalysis` aplicava regras fixas de italiano a qualquer idioma.
2. No modo 100% offline (`provider == NATIVE && !allowCloudFallbackInNative`), `button_convert_ocr` continuava habilitado até falhar no clique.
3. `LemmaTranslationEnricher` usava o idioma do primeiro lema pendente para todo o lote de 20 lemas (corrompendo traduções em filas mistas) e não reduzia o lote nem pausava durante turnos de chat ativos no motor nativo.

## Decisão

1. Propagar `targetLanguageCode` de `MainActivity` → `WritingLabViewModel` / `BaseViewModel` → `LLMManager.analyzeWriting(..., targetLanguageCode)`.
2. Tornar `generateNativeWritingAnalysis` agnóstico de idioma com métricas universais (espaços duplicados, pontuação final, repetição lexical, contagem de palavras), restringindo as verificações ortográficas italianas exclusivamente a `normalizedLang == "it"` (preservando 100% da regressão E10).
3. Desabilitar `button_convert_ocr` em `DrawingCanvas` com aviso claro quando `isOcrOfflineBlocked == true`.
4. Em `LemmaTranslationEnricher`, agrupar por `LanguagePresetRegistry.normalizeCode(entity.language)`, usar `batchSize = 4` no modo `NATIVE` (`20` online) e pausar automaticamente enquanto `llmManager.isNativeInferenceRunning()` estiver ativo.
