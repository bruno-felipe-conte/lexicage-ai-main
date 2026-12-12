# ADR 0049 — Conversa Desempilhada, Tetris Mini-Sheet Acessível e Higiene Imediata de UI (`E59`)

- **Data:** 2026-12-05
- **Status:** Aceita (`/auto-process` pós-`e58-fechada`)
- **Evolui:** [ADR 0041](0041-tetris-vocabulario-game-boy-e-progresso-room-v12.md)

## Contexto
Após a `E58`, uma auditoria de UX e densidade em dispositivos de largura reduzida revelou quatro atritos principais:
1. Na aba **Conversa**, múltiplas faixas podiam empilhar simultaneamente acima do compositor (cabeçalho, controles de áudio em 2ª linha, Tetris inline, card pós-turno, `Alvos do dia` com texto longo e cartões de `Como responder?`), reduzindo drasticamente a área útil de mensagens com o teclado aberto.
2. No **Tetris de Vocabulário**, as configurações `P/M/G` e `Fundo` duplicavam `Ajustes > Aparência`, células cortavam palavras com reticências e o progresso dependia principalmente de cor.
3. Em **Ajustes**, o cartão Piper oferecia botão de download sem o AAR Sherpa-ONNX no APK, e `StudyRhythmCard` / `StudyAndChatSettingsCards` duplicavam lembrete e metas (`dailyGoalTarget`).
4. Botões e chips críticos usavam `maxLines = 1` com `TextOverflow.Ellipsis`, truncando rótulos em português.

## Decisões
1. **Regra de Overlay Único na Conversa (`ChatActiveOverlay`):** apenas 1 painel/sheet pode estar aberto por vez (`NONE`, `SESSION_SHEET`, `TETRIS_SHEET`, `AUDIO_POPOVER`, `REPLY_HINTS_SHEET`). Quando `WindowInsets.ime` está visível, o cabeçalho `chat_compact_header_bar` oculta e os sheets (`TETRIS_SHEET`, `SESSION_SHEET`, `AUDIO_POPOVER`) fecham automaticamente, rolando a lista de mensagens para o fim.
2. **Consolidação de Ações do Chat (`RF-191`):**
   - `chat_word_count_pill` (`"Sessão"`) unifica contagem de palavras e resumo pós-sessão em um sheet com duas abas (`Palavras | Resumo`).
   - `⚙` (`chat_audio_controls_toggle`) torna-se um `DropdownMenu` popover flutuante com `🎧 Foco Auditivo` (`Icons.Filled.Headphones`) e `Pedir Dica`, **removendo `speech_rate_toggle` da Conversa** (velocidade permanece exclusivamente em `Ajustes > Voz & Áudio`).
   - `"Como responder?"` passa para um botão `💡` (`chat_reply_hint_btn`) na `ChatInputBar`, abrindo um painel compacto sob demanda (`<= 35%` da altura).
   - O chip de provedor/modelo na `ChatInputBar` exibe apenas provedores já conectados e remove `"Configurar IA…"`.
3. **Tradução por Parágrafo (`RF-192`):** `AiMessageTextContent` divide texto e `replyTranslation` por `\n\n` e permite alternar a tradução tocando no bloco de cada parágrafo sem interferir no toque sobre palavras individuais; `👁` (`chat_global_translation_toggle`) e `ai_toggle_translation_<msgId>` permanecem como controles globais/por mensagem.
4. **Tetris Mini-Strip + Sheet Não Modal (`RF-193`, `RF-194`):**
   - `_isTetrisEnabled` passa a iniciar `true`, exibindo `VocabTetrisMiniStrip` (`~96.dp`, `tetris_mini_board_trigger`) com mini-grade sem texto e HUD de progresso; `chat_tetris_toggle_btn` oculta/reexibe em 1 toque.
   - Tocar no mini-tabuleiro abre `VocabTetrisExpandedSheet` **não modal** (sem scrim escuro, `<= 340.dp`), removendo os botões P/M/G e Fundo da barra do chat.
   - As opções `Tamanho` (`Compacto`, `Padrão`, `Amplo`), `Fundo` (`Escuro`, `Tema`, `Translúcido`) e `Esmaecer` vivem exclusivamente em `Ajustes > Aparência > Tetris`.
   - Tokens da paleta Tetris são declarados em `LexiDesignTokens.kt` (`scripts/check_design.sh = 0`). Cada célula exibe barra proporcional de força `0..12`, palavra inteira (`11sp`→`9sp` sem reticências) e `semantics` `"<palavra>, <N> de 12 usos"`.

## Impacto nos Testes Existentes
Três suítes prévias verificavam a UX anterior e foram atualizadas para refletir o novo contrato:
- `VocabTetrisChatGameBoyUiE51Test`: adaptado para mini-strip visível por padrão + abertura do `tetris_expanded_sheet` + modo `TRANSLUCENT_CHAT`.
- `MainActivityAndTabsEndToEndTest` e `ProgressiveChatAndPalaceE2ETest`: adaptados pela remoção intencional de `speech_rate_toggle` do popover da Conversa, passando a validar `auditory_focus_toggle` e `audio_hint_button`.
