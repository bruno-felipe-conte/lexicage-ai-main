# LexiCage AI — Área 01: Conversa, Streaming em 2 Fases, Áudio e Contador (Handoff 01)

> **Pré-requisito:** Leia junto com [`./00-arquitetura-global-e-navegacao.md`](./00-arquitetura-global-e-navegacao.md).  
> **Escopo:** Aba **Conversa** (`activeTab == 1`), streaming em 2 fases, contagem lexical (`WordCounter`), voz/TTS, SRS pós-turno e idioma da sessão.

---

## 1. Estado Atual (Única Fonte da Verdade)

### 1.1 Controles de Tela e Modais (`ConversaScreen`)

```mermaid
flowchart TD
    TopBar["LexiTopBar (cabeçalho global)"] --> SessBtn["chat_sessions_button -> drawer de sessões"]
    TopBar --> AiChip["chat_ai_status_chip -> Ajustes (activeTab = 3)"]

    Screen["ConversaScreen (activeTab == 1)"] --> Header["ChatCompactHeaderBar (chat_compact_header_bar, 1 linha)"]
    Screen --> Timeline["LazyColumn de Mensagens + Cards"]
    Screen --> ChipsRow["suggested_vocabulary_row (+ palavra)"]
    Screen --> InputBar["ChatInputBar / LexiGlassInputBar"]

    Header --> LangChip["chat_doc_language_chip -> chat_doc_language_modal"]
    Header --> WordPill["chat_word_count_pill (Sessão) -> chat_session_sheet / chat_word_count_breakdown"]
    Header --> ReturnBtn["chat_return_to_card_btn (só quando veio de um Flashcard)"]

    InputBar --> PlusBtn["'+' chat_session_tools_button (envolto por chat_audio_controls_toggle)"]
    PlusBtn --> ToolsSheet["SessionToolsSheet: session_tools_sheet (contêiner chat_actions_popover)"]
    ToolsSheet --> TetrisRow["chat_tetris_toggle_btn (liga/desliga Tetris)"]
    ToolsSheet --> TransRow["chat_global_translation_toggle (traduções da sessão)"]
    ToolsSheet --> HintRow["audio_hint_button -> LanguagePreset.buildAudioHint"]
    ToolsSheet --> FocusRow["auditory_focus_toggle (Borra bolhas AI)"]

    Timeline --> MsgAi["ai_bubble_id (pager + Traduzir/Dica/Glossário)"]
    Timeline --> MsgUser["user_bubble_id (correction badge + diff)"]
    Timeline --> ErrCard["chat_turn_error_card (Configurar IA / Tentar novamente)"]
    Timeline --> SrsCard["post_turn_srs_card (Esqueci / Lembrei / Fácil)"]

    InputBar --> TextIn["conversa_text_input"]
    InputBar --> SendBtn["conversa_send_button -> BaseViewModel.sendMessage"]
    InputBar --> PttBtn["push_to_talk_button -> SpeechManager.startListening"]
    InputBar --> HandsBtn["hands_free_toggle_button -> SpeechManager.setHandsFree"]
```

### 1.2 Fluxo de Turno (Streaming em 2 Fases + Contador + SRS)

```mermaid
sequenceDiagram
    actor User as Usuário
    participant UI as ConversaScreen
    participant VM as BaseViewModel
    participant LLM as LLMManager / FallbackChain
    participant DB as LexiCageDatabase (Room)
    participant TTS as SpeechManager

    User->>UI: Toca conversa_send_button ou push_to_talk_button
    UI->>VM: sendMessage(texto, onReplyReady)
    VM->>DB: Salva MensagemEntity do usuário + WordCounter (UsoPalavra)
    VM->>LLM: Fase 1 (Streaming SSE ou Nativo): resposta pedagógica
    loop Deltas em tempo real
        LLM-->>VM: chunk limpo (ThinkTagStreamFilter)
        VM-->>UI: streamingReply -> streaming_tutor_bubble
    end
    alt Sucesso na geração
        VM->>TTS: onReplyReady(reply) reproduz fala no locale da sessão
        VM->>DB: Salva MensagemEntity do tutor
        opt twoPhaseStreamingEnabled == true
            VM->>LLM: Fase 2 (Assíncrona): análise gramatical, tradução e bônus
            LLM-->>VM: JSON estruturado (correção + bonusWords)
            VM->>DB: Atualiza mensagem, ErroGramatica e post_turn_srs_card
        end
    else Falha HTTP / Rede / Auth
        LLM-->>VM: LlmResult.Fail(LlmError)
        VM-->>UI: Exibe chat_turn_error_card com Configurar IA / Tentar novamente
    end
```

### 1.3 Comportamento Visual e Multilíngue Vigente
- **Bolhas (definidas em `ConversaScreen`, aplicadas por `ChatMessageList` / `UserMessageBubble` em `ConversaMessageList.kt`):** `userBubbleBrush` e `tutorAvatarBrush` usam variação tonal limpa de `colors.accent` (`accent` → `accent.copy(alpha = 0.88f / 0.82f)`).
- **Saudação inicial (`BaseViewModel › messages`):** combina `chatRepository.activeMensagensFlow` e `activeSessionTargetLanguage`, exibindo `LanguagePresetRegistry.forCode(langCode).welcomeGreeting` nos 7 presets (`it`, `en`, `es`, `fr`, `de`, `pt`, `ja`).
- **Dica por áudio (`MainActivity › onAskHint`):** delega a `LanguagePresetRegistry.forCode(activeSessionTargetLanguage).buildAudioHint(unusedLemmas)`.

---

## 2. Backlog da Área Conversa

| ID | Pri | Item | Critério de Pronto |
| :--- | :---: | :--- | :--- |
| `CNV-01` | P1 | Mover prompts de sistema da conversa para `LanguagePreset` e adicionar teste parametrizado nos 7 presets (saudação, dica, locale e prompts distintos/não vazios) | Teste unitário parametrizado nos 7 idiomas passando |
| `CNV-02` | P1 | Integrar streaming token-a-token do motor GGUF (`callbackFlow` + cancelamento) na bolha `streaming_tutor_bubble` | Chat offline GGUF exibe deltas em tempo real e permite interromper |

---

## 3. Arquivos, Símbolos e `testTag` Canônicas

| Símbolo | `testTag` | Papel |
| :--- | :--- | :--- |
| `ConversaOverlays.kt › ChatCompactHeaderBar` (Cabeçalho) | `chat_compact_header_bar`, `chat_doc_language_chip`, `chat_word_count_pill`, `chat_return_to_card_btn` | Idioma/doc, botão "Sessão" (contador + resumo) e volta ao card de origem |
| `LexiTopBar.kt` / `LexiProviderSelector.kt` (Cabeçalho global) | `chat_sessions_button`, `chat_ai_status_chip` | Navegação de sessões e status da IA |
| `ConversaComposer.kt › ChatInputBar` ("+") | `chat_session_tools_button`, `chat_audio_controls_toggle` (contêiner externo do "+") | Abre/fecha o sheet "Ferramentas da sessão" |
| `ConversaScreen.kt › itens do SessionToolsSheet` (`components/SessionToolsSheet.kt`) | `session_tools_sheet`, `chat_actions_popover` (contêiner externo do sheet), `session_tool_<id>` (contêiner externo de cada linha), `chat_tetris_toggle_btn`, `chat_global_translation_toggle`, `audio_hint_button`, `auditory_focus_toggle`, `session_tools_close_btn`, `session_tool_plugin_<id>` | Tetris, traduções da sessão, dica falada localizada, foco auditivo e plugins instalados; as linhas liga/desliga expõem `Role.Switch` + `toggleableState` |
| `ConversaMessageList.kt › ChatMessageList` (Timeline) | `ai_bubble_${id}`, `user_bubble_${id}`, `streaming_tutor_bubble`, `chat_turn_error_card`, `chat_turn_configure_ai_button`, `chat_turn_retry_button` | Mensagens e erro recuperável |
| `ConversaComposer.kt › ChatPostTurnSrsSection` | `post_turn_srs_card`, `srs_dismiss_button`, `srs_reviewed_badge` | Revisão FSRS pós-turno |
| `ConversaOverlays.kt` (Modais e Painéis) | `chat_session_sheet`, `chat_word_count_breakdown`, `chat_doc_language_modal`, `chat_lang_override_${iso}` | Sheet de sessão, override de idioma |
| `components/WordDropPopover.kt` (via `ConversaOverlays.kt › ChatWordDropOverlay`) | `bonus_word_dialog`, `bonus_word_save_srs_button`, `bonus_word_listen_button`, `bonus_word_close_button` | Glossário bônus / balão-gota de palavra |
| `components/LexiNavigationDrawer.kt` (Histórico) | `chat_new_free_session_btn`, `chat_session_item_${id}`, `chat_session_delete_${id}` | Gestão de sessões no drawer |
| `ConversaComposer.kt › ChatInputBar` (Sugestões e entrada) | `suggested_vocabulary_row`, `suggested_vocab_chip_${word}`, `dismiss_pinned_chip_${word}`, `chat_reply_hint_btn`, `conversa_text_input`, `conversa_send_button`, `push_to_talk_button`, `hands_free_toggle_button` | Chips de palavras-alvo da meta diária, dicas de resposta e entrada da Conversa |
| `LexiDesignComponents › LexiGlassInputBar` (componente base reutilizável) | `conversa_text_input`, `conversa_send_button`, `push_to_talk_button`, `hands_free_toggle_button` | Entrada de texto, envio, PTT e modo mãos-livres |

> Localização verificada por `grep` em 12/12/2026 após a divisão de `ConversaScreen.kt` em `ConversaComposer.kt`, `ConversaMessageList.kt` e `ConversaOverlays.kt` (mapa completo de símbolos em [`docs/MAPA.md`](../MAPA.md#símbolos-da-conversa-por-arquivo)). As tags `speech_rate_toggle`, `chat_empty_add_content_btn` e `chat_sessions_modal`, citadas em versões anteriores deste handoff, não existem mais no código de `app/src/main` (o sheet de sessão usa `chat_session_sheet`). Desde o cabeçalho enxuto (P15), Tetris, traduções da sessão, Pedir Dica e Foco Auditivo saíram do cabeçalho e vivem só no sheet "Ferramentas da sessão" aberto pelo "+" do composer (2 toques), com as mesmas `testTag`s.
