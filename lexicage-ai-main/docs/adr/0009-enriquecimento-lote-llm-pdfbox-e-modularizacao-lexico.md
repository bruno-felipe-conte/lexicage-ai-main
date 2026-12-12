# ADR-0009: Enriquecimento Assíncrono em Lote via LLM, Extração Nativa de PDF (`pdfbox-android`) e Modularização Final de `LexicoScreen` / Room (Etapa 10)

- **Status:** Proposto (em aprovação via `/plan`)
- **Data:** 23/11/2026
- **Decisores:** Produto & Engenharia (LexiCage AI)

---

## 1. Contexto

Após o fechamento da Etapa 9 (`e9-fechada`), o núcleo FSRS-4.5, a migração Room v8 (`MIGRATION_7_8`) e o `TextAnalyzer` $O(V)$ estão operacionais. Restaram 4 frentes de acabamento arquitetural e de qualidade de produto:

1. **Traduções Pendentes (`traducao == ""`):** Palavras extraídas fora do dicionário embarcado ficam sem tradução até o usuário buscar manualmente.
2. **Leitura Nativa de `.pdf`:** O `TextAnalyzer` já protege contra binários `%PDF-`, mas usuários que clicam em `+ Importar Doc` e escolhem um PDF real recebem aviso para converter para `.txt`.
3. **Modularização & Escalabilidade de UI/Room:**
   - `LexicoScreen.kt` (~1.480 linhas) concentra banner de revisão, Palácio da Memória e lista Pareto num único arquivo e ainda contém strings fixas fora de `I18n.kt`.
   - `LemaDao.getAllLemasComVariacoes()` emite todas as variações em cada atualização de estado de qualquer lema.
   - O modelo legado `com.example.flashcards.Flashcard` está duplicado em relação a `com.example.model.FSRSCard`.
4. **Fechamento de Release (`v1.4.8`):** Pré-voo completo com plano de reversão de `MIGRATION_7_8`, testes de regressão acumulada e preparação para `git push`.

---

## 2. Decisão

1. **Enriquecimento em Lote via LLM (`LemmaTranslationEnricher`):**
   - Criar serviço desacoplado `LemmaTranslationEnricher` acionado em `Dispatchers.IO` após `processAndSaveTextSuspend`, buscando até 20 lemas com `traducao = ""` por lote, enviando um único prompt JSON estrito ao `LLMManager` ativo (Gemini / Custom API / Ollama / Local) e persistindo as traduções validadas via `lemaDao.updateTranslation(id, traducao)`.
   - Quando offline ou sem chave, falha silenciosamente sem travar a importação e exibe etiqueta localizada discreta (*"Tradução pendente"* / *"Traduzione in attesa"*) na UI.
2. **Extração Nativa de PDF On-Device (`com.tom-roush:pdfbox-android:2.0.27.0`):**
   - Adicionar `com.tom-roush:pdfbox-android:2.0.27.0` (versão estável oficial no Maven Central) com inicialização lazy `PDFBoxResourceLoader.init(appContext)` em um extrator dedicado `PdfTextExtractor`.
   - Em `VocabularyRepository.ingestDocument`, detectar assinatura `%PDF-` / extensão `.pdf`, extrair o texto em `Dispatchers.IO` com limite de segurança (máx. 100 páginas / 10 MB para evitar OOM em dispositivos com pouca RAM) e alimentar `TextAnalyzer.analyzeText(...)`. Se o PDF for apenas imagem escaneada (texto extraído vazio), exibir aviso claro ao usuário.
3. **Limpeza Arquitetural de UI e Room:**
   - Extrair da `LexicoScreen.kt` os subarquivos coesos no pacote `com.example.ui.lexico`:
     - `QuickReviewBanner.kt`
     - `PalaceContent.kt`
     - `LemmaListContent.kt`
   - Mover as strings fixas restantes (`"Praticar no Chat"`, `"Tier 1 · Neblina"`..`"Tier 4 · Dominada"`, `"Variações:"`, `contentDescription` dos chevrons) para `I18n.kt` (PT e IT).
   - Adicionar consulta leve em `LemaDao` (`getAllLemasLight(): Flow<List<Lema>>` + `getVariacoesByLemaId(lemaId: String): List<Variacao>`) mantendo `getAllLemasComVariacoes()` para compatibilidade de testes/backup.
   - Remover a classe legada duplicada `com.example.flashcards.Flashcard` e o método não utilizado `FSRS.sanitizeCard`, consolidando `com.example.model.FSRSCard` como modelo único.

---

## 3. Consequências

- **Positivas:** Importação de livros `.pdf` funciona 100% offline on-device; traduções fora do dicionário base são enriquecidas automaticamente em 1 chamada JSON em lote; `LexicoScreen` fica modular, legível e 100% internacionalizada (PT/IT); Room evita tráfego redundante de variações em listas extensas.
- **Trade-offs:** `pdfbox-android:2.0.27.0` adiciona ~4.5 MB ao APK (aceitável dentro do orçamento de um app com inferência local).
