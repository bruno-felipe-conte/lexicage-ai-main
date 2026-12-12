# ADR 0030 — Redesign da Conversa: Início Limpo, Pílula de Conteúdo & Espelho Bilíngue Nativo

- **Status:** Aceito e Implementado (Etapa 39 `E39` — `e39-fechada`)
- **Data:** 27/11/2026
- **Requisitos:** `RF-73`, `RF-74`, `RF-75`, `RF-76`, `RNF-31`

## Contexto
Mesmo após o refinamento de cromo da `E38`, a aba Conversa ainda apresentava três fricções centrais:
1. O estado inicial vazio exibia uma saudação estática sintética (`buildWelcomeMessagesForLanguage`) e um card extra `chat_empty_add_content`, competindo com a área de entrada.
2. A tradução `replyTranslation` já persistida no Room e gerada na Fase 2 ficava escondida atrás da aba inferior `tutor_tab_translate_*`, exigindo toque extra por turno em vez de oferecer leitura bilíngue nativa imediata.
3. Somente `bonusWords` eram clicáveis no texto da IA; tocar em qualquer outra palavra não disparava pronúncia isolada nem abertura do fluxo SRS.

## Decisões
1. **Início limpo sem quebrar contratos de idioma (`PENDENTE-02=a`):** `BaseViewModel.messages` passa a emitir `emptyList()` quando `activeMensagensFlow` está vazio e o card `chat_empty_add_content` é removido de `ConversaScreen`. `LanguagePresetRegistry.welcomeGreeting` permanece preservado para compatibilidade de API e suítes unitárias existentes (`ConversaAndProviderSelectE23Test`, `LlmAndUiPolishTest`, `P1ArchitectureAndResilienceTest`). Quando `activeDocument != null`, exibe-se apenas a pílula translúcida `chat_active_document_pill` acima da barra de entrada (`>= 48dp` clicável para abrir o modal do documento).
2. **Espelho Bilíngue Nativo bloco-a-bloco e substituição da aba `Traduzir` (`PENDENTE-01=a`):** `AiMessageBubble` renderiza cada parágrafo do texto no idioma de estudo pareado com sua tradução em português em itálico (`Plus Jakarta Sans`, `colors.textSecondary`) separada por divisor fino `colors.border`, controlada pelo ícone "olho" `ai_toggle_translation_${msg.id}` ($\ge 48\,\text{dp}$) no cabeçalho do balão. Com isso, a pílula redundante `tutor_tab_translate_*` no rodapé do balão é removida (mantendo `Dica` e `Glossário`), e `ProgressiveChatAndPalaceE2ETest` passa a validar o espelho nativo e seu toggle "olho" sob este ADR.
3. **Toque em qualquer palavra & preservação de invariantes:** Todas as palavras do balão da IA passam a ser clicáveis via `LinkAnnotation.Clickable` (mantendo destaque visual nos itens de `bonusWords`), acionando pronúncia isolada (`onSpeakText`) e abertura do diálogo `bonus_word_dialog` para salvar no SRS. Sob Foco Auditivo (`shouldBlur == true`), nenhuma linha estrangeira ou traduzida é exibida em claro. Nos prompts (`ContextPackBuilder`), o bloco `compactOnDevice = true` para modelos locais GGUF permanece compacto (~40 palavras).

## Consequências
- Melhora imediata da clareza inicial e da leitura bilíngue sem migração de banco de dados (0 migrations no Room; `replyTranslation` já existente).
- Atualização direcionada e justificada da asserção de `tutor_tab_translate_a1` em `ProgressiveChatAndPalaceE2ETest`.
