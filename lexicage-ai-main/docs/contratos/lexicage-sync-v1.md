# Contrato Versionado `lexicage_sync_v1` — Ponte de Estudo em LLM Externa

- **Versão:** `v1` (`schema = "lexicage_sync_v1"`)
- **Etapa de Origem:** `E52` (`ADR 0042`)
- **Consumidores:** `ExternalLlmSyncParser`, `ExternalLlmSyncManager`, `ExternalLlmSyncDialog`
- **Compatibilidade:** Aditiva e conservadora (`0` migrations Room sobre schema `v12`).

---

## 1. Estrutura JSON Canônica

```json
{
  "schema": "lexicage_sync_v1",
  "session_id": "2026-12-01-cafe-roma",
  "language": "it",
  "title": "Conversa sobre cinema italiano",
  "summary": "Praticou passato prossimo e vocabulário de filmes italianos.",
  "session_date": "2026-12-01",
  "words": [
    {
      "lemma": "scena",
      "pos": "Sostantivo",
      "translation": "cena",
      "example": "Questa scena è indimenticabile.",
      "rating": "good",
      "used_correctly": true
    }
  ],
  "grammar_errors": [
    {
      "rule": "AUSILIARE",
      "snippet": "ho andato al cinema",
      "correction": "sono andato al cinema",
      "explanation": "O verbo andare usa essere como auxiliar no passado."
    }
  ]
}
```

---

## 2. Limites de Borda e Sanitização

| Campo | Tipo | Obrigatório | Limite / Validação |
| :--- | :--- | :---: | :--- |
| Payload bruto | UTF-8 | Sim | `<= 256 KB` (`262.144` bytes); parser extrai de cercas Markdown (` ```json `) e remove *trailing commas*. |
| `schema` | `String` | Recomendado | Deve ser `"lexicage_sync_v1"`; se ausente, exige ao menos `words` ou `grammar_errors`; schemas desconhecidos explícitos são rejeitados. |
| `session_id` | `String` | Não | `<= 120` chars; usado para compor `sessionKey` SHA-256 idempotente (fallback: hash do payload normalizado). |
| `language` | `String` | Não | Normalizado via `LanguagePresetRegistry.normalizeCode(...)` (fallback: idioma ativo no app). |
| `title` | `String` | Não | `<= 120` chars, sanitizado contra tags HTML/XML. |
| `summary` | `String` | Não | `<= 1200` chars, sanitizado contra tags HTML/XML. |
| `session_date` | `String` | Não | ISO-8601 `YYYY-MM-DD` convertido para `epochDay` (`LocalDate.toEpochDay()`); fallback: dia atual. |
| `words[]` | `Array` | Não* | Máx. `100` itens (deduplicados por `lemma.lowercase()`). `lemma <= 80`, `pos <= 40`, `translation <= 160`, `example <= 400`. |
| `words[].rating` | `String/Int` | Não | `"again"|"0"`, `"hard"|"1"`, `"good"|"2"`, `"easy"|"3"` → `FSRSRating` (ou `null`). |
| `words[].used_correctly` | `Boolean` | Não | `true` → `UsoPalavra("CORRETO")` + `+1` prática; `false` → `UsoPalavra("INCORRETO")`. |
| `grammar_errors[]` | `Array` | Não* | Máx. `50` itens. `rule <= 60`, `snippet <= 240`, `correction <= 240`, `explanation <= 500`. |

*\*Ao menos um de `words`, `grammar_errors` ou `summary` não-vazio deve estar presente.*

---

## 3. Regras de Merge Conservador & Idempotência

1. **Palavra inédita (`Lema` ausente para `(language, lemma)`):** cria `Lema`, `Variacao` e `LemaOcorrencia` associados ao documento virtual `doc_ext_<hash12>` (`tipoOrigem = "EXTERNAL_LLM"`), aplicando `rating` FSRS quando informado.
2. **Palavra existente:**
   - **Nunca sobrescreve** tradução já preenchida (`traducao` só é atualizada se estiver em branco).
   - **Nunca rebaixa `MASTERED`** (`retentionState >= 3` é restaurado/preservado mesmo após `rating = AGAIN`).
   - Se `used_correctly == true` ou `rating != null`, registra `+1` prática no `Lema` e no `VocabTetrisRepository` (respeitando teto `12` e progresso anti-desperdício).
3. **Pré-visualização (*Dry-Run*) & Idempotência:**
   - O usuário revisa contagens, marca/desmarca itens individuais e opta por salvar ou não o resumo na aba `Conversa` antes da gravação.
   - Reimportar o mesmo `sessionKey` ou `contentHash` aciona aviso de duplicata e é bloqueado por padrão (exige confirmação explícita).
