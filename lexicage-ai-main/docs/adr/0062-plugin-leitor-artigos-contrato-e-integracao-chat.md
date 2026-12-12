# ADR-0062: Leitor de Artigos Curados — contrato funcional e integração com o chat

- **Status:** Aceita (Fase 6 / §6 do relatório 2026-12-12)

## Contexto
- id: `PluginRegistry.PLUGIN_ITALIAN_READER` (`"reader_italian_news"`), workspace: `ui/screens/plugins/ItalianArticleReaderWorkspace.kt`, permissões: `READ_LEXICON`, `MUTATE_3PLUS2_STAGE`, `AUDIO_PLAYBACK`.
- O catálogo prometia "extração das palavras mais frequentes". O código (CONFIRMADO):
  - Artigos locais curados via `LanguageCatalog.curatedArticlesFor`; fora do idioma curado mostra estado vazio (`ItalianArticleReaderWorkspace.kt:65-86`).
  - Extração (`button_extract_article_1click`, `:188-207`): até 10 palavras distintas com mais de 3 letras ainda ausentes do léxico — **não é Pareto real**; chama `bridge.onExtractLemmas`, que dispara o enriquecimento em lote (PL2).

## Decisão
- Objetivo: ler texto real e capturar palavras novas para revisão.
- Acervo é local/curado; a extração é "até 10 palavras novas". Sem LLM no workspace (o enriquecimento ocorre depois, PL2).
- Saídas: `onExtractLemmas` (grava lemas); SRS via FSRS.
- Estados: sem idioma, sem acervo, lendo, extraído.
- Fora de escopo: importação de artigos da web.

## Requisitos
| RF | Descrição | Teste de aceite |
|---|---|---|
| RF-234 | Extrair até 10 palavras novas do artigo e enviá-las ao léxico | `button_extract_article_1click`, `button_listen_italian_article` |

## Consequências
- `descriptionPt`: "Leitura de artigos curados em italiano com áudio integrado e captura em 1 toque de até 10 palavras novas do texto para o seu léxico com enriquecimento automático."