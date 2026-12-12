# Contrato Versionado v1 — Etapa 10 (`PdfTextExtractor`, `LemmaTranslationEnricher` & Projeção Leve Room)

- **Versão do Contrato:** `1.0.0`
- **Etapa:** `E10`
- **ADR:** [`docs/adr/0009-enriquecimento-lote-llm-pdfbox-e-modularizacao-lexico.md`](../adr/0009-enriquecimento-lote-llm-pdfbox-e-modularizacao-lexico.md)

---

## 1. Contrato de Borda: `PdfTextExtractor`

```kotlin
sealed class PdfExtractionResult {
    data class Success(val text: String, val pagesRead: Int) : PdfExtractionResult()
    data class Error(val userMessage: String) : PdfExtractionResult()
}
```
- **Limites de borda:**
  - `MAX_PDF_BYTES = 10 * 1024 * 1024` (10 MB)
  - `MAX_PDF_PAGES = 100`
  - Detecção de assinatura `%PDF-` nos primeiros 5 bytes.
  - Se `text.isBlank()` após extração $\rightarrow$ retorna `Error("PDF escaneado ou sem texto selecionável.")`.

---

## 2. Contrato de Borda: `LemmaTranslationEnricher` (JSON Estrito)

- **Entrada sanitizada:** até **20 lemas** com `traducao.isBlank()`, cada um filtrado por `Regex("^[\\p{L}\\s'-]{2,32}$")`.
- **Formato de resposta JSON esperado do LLM:**
```json
{
  "translations": {
    "crepuscolo": "crepúsculo, entardecer",
    "salone": "salão nobre"
  }
}
```
- **Validação na borda:**
  - Aceita apenas chaves que pertencem exatamente ao lote enviado (case-insensitive).
  - Descarta valores vazios, placeholders (`"termo:..."`), ou strings $> 80$ caracteres.
  - Em caso de falha de rede, timeout (`20s`) ou JSON inválido $\rightarrow$ retorna `emptyMap()` sem propagar exceção.

---

## 3. Contrato de Borda: Projeção Leve Room (`LemaDao` / `VariacaoDao`)

- `LemaDao.getAllLemasLight(): Flow<List<Lema>>` — consulta sem `@Relation` de variações para listagens extensas.
- `VariacaoDao.getVariacoesByLemaId(lemaId: String): List<Variacao>` — carregada sob demanda ao expandir um card.
- `LemaDao.getAllLemasComVariacoes()` mantido intacto para compatibilidade retroativa com backup JSON/Anki e testes existentes.
