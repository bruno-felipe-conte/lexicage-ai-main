# ADR 0045 — Parte C (`E50`): Evolução de Flashcards, Chat Pedagógico e Ponte Sessão do Dia (Room v14)

- **Status:** Aceito  
- **Data:** 2026-12-03  
- **Branch:** `e50-p1` (derivada de `e53-unificacao-fechada`)  

## Contexto
Com a base unificada em `e53-unificacao-fechada` (Room `v13`, idioma nativo `pt-BR` fixo e idioma-alvo em `StudyLanguageSettings` sem default implícito), precisamos implementar todos os recursos P1 da Parte C (`C1`–`C16`):
- **Flashcards (`C1`–`C8`):** Desfazer última avaliação revertendo estado FSRS e log na fila otimista; limites diários configuráveis + meta + tela de resumo; Modo Misto adaptativo por estabilidade `S` + *bury siblings*; avaliação ortográfica tolerante a acentos/caixa com nota sugerida (`"Quase"` -> `Difícil`) e sugerido `Repetir` em timeout/erro de Sobrevivência/Escuta; ações no card via menu `⋯` (suspender, enterrar hoje, ignorar/"já sei", editar tradução/frase) e filtro de suspensos; badge *leech* (`lapses >= 8`) com mnemônico IA salvo no card, nova frase e ponte para o Chat; estatísticas completas (heatmap, previsão 7d, novo/aprendendo/revisão, retenção real vs. desejada configurável `0.85–0.95`); e lembrete diário WorkManager condicionado a vencidos e `POST_NOTIFICATIONS`.
- **Chat (`C9`–`C15`):** Card de correção a partir do badge de sugestão natural; resumo da sessão (`>= 3` turnos) com erros recorrentes e salvamento em lote sem chamada extra obrigatória; faixa de Alvos do Dia acima do composer integrada aos vereditos da Fase 2; controles pedagógicos (rigor da correção, tamanho de resposta, nível fixado); modos de conversa (Livre, Debate do documento, Roleplay situacional em `strings.xml`); balão da IA enxuto (`🔊` + menu `⋯`, movendo olho global de tradução para a faixa compacta); e dica de resposta (`"Como responder?"`) restrita a níveis `<= A2`.
- **Ponte (`C16`):** Fluxo encadeado `"Sessão do dia"` no Léxico com máquina de estados persistida e botão `"Voltar ao card"` no Chat integrando revisões em `post_turn_srs_card`.

## Decisões de Arquitetura
1. **Room `v14` (`MIGRATION_13_14` aditiva):**
   - Em `Lema`, adicionamos `isSuspended`, `buriedUntilEpochDay`, `isIgnored`, `mnemonicText` e `sourceOrigin` com valores default seguros.
   - Criamos a tabela `flashcard_review_logs` (com `language` indexado e snapshot pré-avaliação completo) para suportar `C1` (Desfazer real do card e do log), `C2` (contagem diária de novos/revisões e streak), `C3` (*bury siblings* no mesmo dia por `lemmaId` / lema) e `C7` (heatmap + retenção real vs. desejada).
2. **Preferências e Máquina de Estados em `com.example.core.study`:**
   - `StudyPreferencesRepository` centraliza limites FSRS, `desiredRetention` (`0.85–0.95`, padrão `0.90`), horário do lembrete e controles pedagógicos do Chat com cache síncrono + `DataStore` seguro para testes Robolectric.
   - `DailySessionRepository` persiste a máquina de estados da `"Sessão do dia"` por `(language, epochDay)`, permitindo retomar ou pular etapas e voltar do Chat ao card de origem.
3. **Evolução compatível de `DailyStudyReminderWorker` (`C8`):**
   - Reaproveitamos `DailyStudyReminderWorker` existente (`e18`/`e43`), adicionando verificação de idioma-alvo ativo, contagem real de lemas ativos devidos no idioma, checagem explícita de `POST_NOTIFICATIONS` no Android 13+, canal dedicado e agendamento configurável por hora/minuto.
4. **Balão da IA enxuto (`C14`) preservando acessibilidade e `testTag`s:**
   - Cabeçalho exibe apenas `🔊` (`ai_speak_button_{id}`) e botão `⋯` (`ai_overflow_menu_{id}`) com alvos `>= 48.dp`. As ações de copiar (`ai_copy_button_{id}`), regenerar (`ai_regenerate_button_{id}`) e alternar tradução (`ai_toggle_translation_{id}`) ficam no menu suspenso `⋯`, mantendo nomes e contratos limpos.
5. **Isolamento `BUR-14`:**
   - Nenhuma dependência Gradle externa adicionada e nenhum arquivo da lista `BUR-14` tocado.

## Consequências
- Usuários existentes em `v13` migram de forma 100% aditiva para `v14` sem perda de nenhum dado.
- Todo texto novo está em `res/values/strings.xml` (`pt-BR`), todo prompt novo parametriza `{targetLanguageName}`, `{targetLanguageCode}` e `{nativeLanguageName}`, e `NoHardcodedLanguageLiteralTest` permanece sem novas exceções.
