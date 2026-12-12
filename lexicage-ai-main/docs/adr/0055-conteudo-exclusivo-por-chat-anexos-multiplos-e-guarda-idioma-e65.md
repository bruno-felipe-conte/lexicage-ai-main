# ADR 0055 — Conteúdo Exclusivo por Chat, Anexos Múltiplos N:N e Guarda de Idioma (E65)

> **Data:** 07/12/2026  
> **Status:** Aceito (`/auto-process` E65)  
> **Requisitos:** `RF-220..RF-225`, `RNF-69..RNF-70`

## Contexto

Na versão anterior (`e64-fechada`), o usuário não conseguia identificar facilmente onde anexar um documento ou colar um texto dentro de um chat novo, e mesmo quando clicava no ícone `+` da barra de digitação ocorria um bug de ciclo de vida: `AddContentSheetDialog` chamava `onDismiss()` antes do callback da ação, disparando `viewModel.disarmAttachNextImport()` em `MainActivity` e criando uma nova conversa separada em vez de anexar ao chat ativo. Além disso, a entrada de textos ficava duplicada na aba **Léxico**, `ChatRepository` lia apenas `primaryDocumentId` no RAG apesar de `conversa_documentos` já suportar relação N:N, e importar material em outro idioma podia poluir o Léxico global.

## Decisões

1. **Entrada exclusiva por chat (Q1:A):** Remover os controles diretos de colar texto e upload de arquivo da aba **Léxico** (`LexicoScreen.kt`). O estado vazio do Léxico e a recomendação `CAPTURE_FIRST_TEXT` passam a redirecionar o usuário para a aba **Conversa** já com o modal de adicionar conteúdo armado para a conversa ativa. Workspaces de Plugins especializados continuam autônomos.
2. **Ordem de callbacks e vínculo garantido (RF-220):** Em `AddContentSheetDialog.kt`, todos os botões acionam seu callback (`onUploadDocumentClick`, `onPasteTextClick`, `onSelectExistingDocument`, `onExternalLlmSyncClick`) **antes** de `onDismiss()`. Em `BaseViewModel`, quando o vínculo é armado em um chat vazio sem ID prévio, usa-se uma flag de vínculo armado para garantir que o documento seja associado ao chat ativo (criando a conversa padrão apenas se não houver nenhuma).
3. **Múltiplos anexos N:N por chat e RAG multi-documento (Q2:A):** `ChatRepository` passa a utilizar todos os documentos em `conversa_documentos` no envio de mensagens via `DocumentContextRetriever.retrieveMultiple` (orçamento rígido de até 4 documentos, `2.400` chars local / `6.500` chars nuvem). Ao desvincular um documento (`desassociarDocumento`), promove-se o próximo restante para `primaryDocumentId` ou restaura-se `mode = "FREE_CHAT"` quando nenhum restar.
4. **Reaproveitamento no modal e descoberta dupla no chat (Q3:B, Q4:A):**
   - `AddContentSheetDialog` oculta *LLM Externa* quando aberto pelo chat (`onExternalLlmSyncClick = null`, mantido em Ajustes) e exibe lista de documentos já importados para vínculo imediato em 1 toque.
   - `ConversaScreen` exibe CTA claro no estado vazio de chat novo (`chat_empty_attach_material_btn`, preservando `chat_empty_editorial_greeting`), botão `+` destacado com badge de contagem (`chat_attach_button`), faixa de anexos acima do compositor (`chat_attached_docs_strip`) e gestão completa (adicionar/desvincular) dentro do modal do chip de sessão (`chat_doc_language_chip`).
5. **Guarda de idioma e proteção do Léxico (Q5:A):** `VocabularyRepository` recebe `extractToLexicon: Boolean = true`. Quando o idioma detectado com confiança em um anexo diverge do idioma ativo do chat, o material é indexado apenas para o contexto RAG do chat (`extractToLexicon = false`), `conversas.targetLanguage` é preservado intacto e um banner discreto (`chat_doc_lang_mismatch_banner`) permite ao usuário manter ou trocar o idioma da sessão.

## Consequências

- **Positivas:** Descoberta imediata em chats novos, zero perda de vínculo por race de `onDismiss()`, cadernos de estudo com múltiplos textos/PDFs por conversa e Léxico livre de ruído cross-language.
- **Adaptação de teste justificada (`E39`):** Como a nova faixa `chat_attached_docs_strip` exibe chips de documentos anexados acima do compositor além do `chat_doc_language_chip` no topo, `ConversaCleanStartAndBilingualMirrorE39Test.kt` foi adaptado para `onAllNodesWithText(...).fetchSemanticsNodes().isNotEmpty()`.
- **Reversibilidade:** Nenhuma migration Room é necessária (`v17` preservado); todas as extensões de assinatura preservam parâmetros opcionais retrocompatíveis.
