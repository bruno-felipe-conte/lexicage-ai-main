# Plano Técnico da Etapa 10 (E10): Enriquecimento em Lote via LLM, Extração Nativa de PDF (`pdfbox-android`), Modularização UI/Room & Pré-Voo de Release

> **Fase do Ciclo PDCA:** `P` (`/plan`)  
> **Status:** Aguardando `"aprovado"` do usuário para iniciar `/build` (ou `/auto-process`).  
> **ADR de Referência:** [`docs/adr/0009-enriquecimento-lote-llm-pdfbox-e-modularizacao-lexico.md`](adr/0009-enriquecimento-lote-llm-pdfbox-e-modularizacao-lexico.md)

---

## 1. Versões Oficiais Confirmadas (Fontes)

| Tecnologia / Biblioteca | Versão Estável | Finalidade | Fonte Oficial |
| :--- | :---: | :--- | :--- |
| **`com.tom-roush:pdfbox-android`** | `2.0.27.0` | Extração nativa de texto de arquivos `.pdf` on-device (Apache PDFBox portado para Android, sem dependências JNI pesadas). | Maven Central (`mvnrepository.com/artifact/com.tom-roush/pdfbox-android`) |
| **AndroidX Room + KSP** | Já fixada em `libs.versions.toml` | Projeção leve `getAllLemasLight()` e carga sob demanda de `Variacao`. | Android Developers (Room Persistence Library) |
| **Jetpack Compose Material 3** | Já fixada em `libs.versions.toml` | Modularização de `LexicoScreen` em subarquivos coesos no pacote `com.example.ui.lexico`. | Android Developers (Compose BOM) |

---

## 2. Arquitetura Modular e Fluxo de Dados (Mermaid)

```mermaid
flowchart TD
    subgraph Ingest ["Pipeline de Importação (Dispatchers.IO / Default)"]
        PICK["+ Importar Doc (.txt / .md / .pdf)"]
        PDF["PdfTextExtractor (pdfbox-android 2.0.27.0, limite 10MB / 100 págs)"]
        ANALYZER["TextAnalyzer O(V) (elisões, stopwords, sem 'termo: xyz')"]
        ENRICH["LemmaTranslationEnricher (Lote JSON <= 20 palavras via LLMManager)"]
    end

    subgraph Storage ["Room v8 (Zero Nova Migration Necessária)"]
        LIGHT["LemaDao.getAllLemasLight() (Projeção leve sem join de variações)"]
        LAZY_VAR["VariacaoDao.getVariacoesByLemaId(id) (Sob demanda ao expandir)"]
        FSRS_UNIQ["FSRS.kt + FSRSCard único (Flashcard.kt legado removido)"]
    end

    subgraph UI ["com.example.ui.lexico (Modular + 100% I18n PT/IT)"]
        SHELL["LexicoScreen.kt (Orquestrador <= 450 linhas)"]
        QRB["QuickReviewBanner.kt (Fila FSRS 3 botões >= 48dp)"]
        PAL["PalaceContent.kt (5 Cômodos CEFR + Modal)"]
        LST["LemmaListContent.kt (Filtros, Busca & Cards com variações sob demanda)"]
    end

    PICK -->|.pdf| PDF --> ANALYZER
    PICK -->|.txt/.md| ANALYZER
    ANALYZER --> LIGHT
    ANALYZER -->|traducao == ''| ENRICH --> LIGHT
    LIGHT --> SHELL
    SHELL --> QRB
    SHELL --> PAL
    SHELL --> LST
    LST -->|ao expandir card| LAZY_VAR
```

---

## 3. Tabela das 5 Fronteiras & Threat Model STRIDE (Delta Etapa 10)

### 3.1 Tabela das 5 Fronteiras

| Fronteira | Impacto na Etapa 10 | Garantia de Blindagem |
| :--- | :--- | :--- |
| **1. Leitura** | Leitura de arquivos `.pdf` externos via `InputStream` (SAF) e projeção leve do Room. | Limite rígido de tamanho (`10 MB`) e páginas (`100`) no `PdfTextExtractor`; fallback seguro para PDF escaneado sem texto. |
| **2. Tempo** | Enriquecimento em lote de traduções via rede/LLM. | Roda de forma 100% assíncrona e não-bloqueante em `Dispatchers.IO` com timeout (`20s`) e falha silenciosa quando offline. |
| **3. Estado** | Carga sob demanda de variações ao expandir card na `LexicoScreen`. | Cache local `remember` por `expandedLemmaId` + `LaunchedEffect(expandedLemmaId)`, sem bloquear a Main Thread. |
| **4. Módulo** | Divisão física de `LexicoScreen.kt` em `com.example.ui.lexico.*` e remoção de `Flashcard.kt`. | Assinatura pública de `LexicoScreen(...)` e **todos os `testTag`s** preservados intactos (0 quebra em testes). |
| **5. Ciclo** | Pré-voo `/release` da tag `e10-fechada` (com rollback documentado de `MIGRATION_7_8`). | Sem alteração destrutiva de schema (continua Room v8); rollback via tag `e9-fechada` ou `e8-fechada`. |

### 3.2 Delta STRIDE (Segurança — OWASP MASVS)

| Ameaça (STRIDE) | Superfície | Mitigação Obrigatória |
| :--- | :--- | :--- |
| **Denial of Service (DoS / OOM)** | PDF malformado, zip-bomb ou PDF gigante de 1.000 páginas em `PdfTextExtractor`. | Limitar leitura do `InputStream` a `10 MB` (`BoundedInputStream`), limitar `PDFTextStripper.endPage = 100` e encapsular `PDDocument.load` em `try/finally { doc.close() }` dentro de `runCatching`. |
| **Tampering / Prompt Injection** | Texto de PDF contendo instruções maliciosas enviadas ao `LemmaTranslationEnricher`. | Enviar ao LLM **apenas a lista sanitizada de lemas isolados** (máx. 20 palavras alfabéticas de até 32 chars), nunca trechos brutos do PDF, e validar o JSON de retorno descartando chaves inesperadas ou traduções $> 80$ chars. |
| **Information Disclosure** | Envio involuntário de dados privados ao LLM sem consentimento. | Só acionar `LemmaTranslationEnricher` quando o usuário já tiver um provedor LLM configurado/ativo; nunca logar chaves de API ou conteúdo integral do documento. |

---

## 4. Requisitos Cobertos & Matriz de Rastreabilidade (Etapa 10)

| ID | Requisito | Arquivos-Alvo | Teste / Critério de Aceite |
| :--- | :--- | :--- | :--- |
| **RF-49** | **Enriquecimento em Lote de Traduções via LLM:** Lemas com `traducao == ""` após importação são traduzidos em lote (JSON estrito, máx. 20 por chamada) via `LemmaTranslationEnricher` e salvos com `lemaDao.updateTranslation`. | `LemmaTranslationEnricher.kt`, `VocabularyRepository.kt`, `LLMManager.kt` | `Etapa10PdfEnricherAndRefactorTest` (parser JSON estrito + atualização em lote + fallback offline) |
| **RF-50** | **Extração Nativa de Texto `.pdf` (`pdfbox-android:2.0.27.0`):** `+ Importar Doc` lê arquivos `.pdf` com texto selecionável on-device (até 10 MB / 100 págs) e exibe aviso claro para PDFs escaneados/vazios. | `app/build.gradle.kts`, `gradle/libs.versions.toml`, `PdfTextExtractor.kt`, `VocabularyRepository.kt` | `Etapa10PdfEnricherAndRefactorTest` (geração de PDF real em memória via `PDDocument` + extração + limite) |
| **RF-51** | **Modularização de `LexicoScreen.kt` & 100% I18n (PT/IT):** Dividir em `QuickReviewBanner.kt`, `PalaceContent.kt` e `LemmaListContent.kt`; mover `"Praticar no Chat"`, `"Tier 1..4"`, `"Variações:"` e `contentDescription`s para `I18n.kt`. | `com.example.ui.lexico/*`, `LexicoScreen.kt`, `I18n.kt` | `ProgressiveChatAndPalaceE2ETest` + `scripts/check_design.sh` (`0` violações) |
| **RF-52** | **Projeção Leve Room & Remoção do Legado `Flashcard.kt`:** Adicionar `getAllLemasLight()` / carga sob demanda de variações em `LemaDao` e remover `com.example.flashcards.Flashcard` mantendo apenas `FSRSCard`. | `LemaDao.kt`, `VariacaoDao.kt`, `FSRS.kt`, remoção de `Flashcard.kt` | `FsrsAndTextAnalyzerUnitTest` + `Etapa10PdfEnricherAndRefactorTest` |
| **RNF-21** | **Pré-Voo de Release (`/release`):** Plano de reversão documentado da `MIGRATION_7_8`, suíte completa verde, APK `v1.4.8` validado no emulador e pronto para `git push`. | `docs/04-registro-pdca.md`, `docs/release-checklist.md` | Checklist `/release` 100% assinado |

---

## 5. Plano de Tarefas Atômicas (1 Commit por Fatia)

1. **Tarefa 10.1 — Dependência `pdfbox-android:2.0.27.0` + `PdfTextExtractor.kt`:**
   - Adicionar `pdfbox-android` em `gradle/libs.versions.toml` e `app/build.gradle.kts`.
   - Criar `PdfTextExtractor.kt` (limite 10 MB / 100 páginas, detecção de header `%PDF-`, fallback claro para PDF escaneado) e integrar em `VocabularyRepository.ingestDocument`.
2. **Tarefa 10.2 — `LemmaTranslationEnricher.kt` (Enriquecimento em Lote JSON via LLM):**
   - Criar `LemmaTranslationEnricher` com prompt JSON estrito, sanitização de entrada (apenas lemas $\le 32$ chars, lote $\le 20$), parser resiliente e persistência via `lemaDao.updateTranslation`.
   - Disparar de forma assíncrona após `processAndSaveTextSuspend` quando houver lemas com `traducao.isBlank()`.
3. **Tarefa 10.3 — Projeção Leve no `LemaDao` & Remoção de `Flashcard.kt`:**
   - Adicionar `getAllLemasLight()` e `getVariacoesByLemaId(lemaId)` no Room; remover `com.example.flashcards.Flashcard` e `FSRS.sanitizeCard`.
4. **Tarefa 10.4 — Modularização de `LexicoScreen.kt` + 100% I18n (`PT/IT`):**
   - Extrair `QuickReviewBanner.kt`, `PalaceContent.kt` e `LemmaListContent.kt` para `app/src/main/java/com/example/ui/lexico/`.
   - Mover strings fixas e `contentDescription`s para `I18n.kt`, preservando 100% dos `testTag`s.
5. **Tarefa 10.5 — Testes (`Etapa10PdfEnricherAndRefactorTest.kt`), Regressão, APK `v1.4.8` e Pré-Voo `/release`:**
   - Criar `Etapa10PdfEnricherAndRefactorTest.kt` (PDF real gerado em memória + parser de tradução em lote + projeção leve).
   - Executar `scripts/check_design.sh`, `testDebugUnitTest`, gerar `lexicage-ai-v1.4.8-debug.apk`, validar no `emulator-5554`, criar tag `e10-fechada` e apresentar checklist `/release` (com portão de aprovação antes de qualquer `git push`).
