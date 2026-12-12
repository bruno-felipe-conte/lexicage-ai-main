# LexiCage AI — Área 01: Conversa, Streaming em 2 Fases, Áudio e Contador (Handoff 01)

> **Pré-requisito:** Leia junto com [`./00-arquitetura-global-e-navegacao.md`](./00-arquitetura-global-e-navegacao.md).  
> **Escopo:** Aba **Conversa** (`activeTab == 1`), streaming em 2 fases, contagem lexical (`WordCounter`), voz/TTS, SRS pós-turno e idioma da sessão.

---

## 1. Estado Atual (Única Fonte da Verdade)

### 1.1 Controles de Tela e Modais (`ConversaScreen`)

```mermaid
flowchart TD
    Screen["ConversaScreen (activeTab == 1)"] --> Header["Cabeçalho 2 Linhas"]
    Screen --> Timeline["LazyColumn de Mensagens + Cards"]
    Screen --> ChipsRow["suggested_vocabulary_row (+ palavra)"]
    Screen --> InputBar["LexiGlassInputBar"]

    Header --> SessBtn["chat_sessions_button -> chat_sessions_modal"]
    Header --> LangChip["chat_doc_language_chip -> chat_doc_language_modal"]
    Header --> WordPill["chat_word_count_pill -> chat_word_count_breakdown"]
    Header --> AiChip["chat_ai_status_chip -> Ajustes (activeTab = 3)"]
    Header --> AudioToggle["chat_audio_controls_toggle -> Barra Secundária Áudio"]

    AudioToggle --> RateBtn["speech_rate_toggle (0.7x / 0.85x / 1.0x)"]
    AudioToggle --> HintBtn["audio_hint_button -> LanguagePreset.buildAudioHint"]
    AudioToggle --> FocusBtn["auditory_focus_toggle (Borra bolhas AI)"]

    Timeline --> EmptyCta["chat_empty_add_content_btn -> AddContentSheetDialog"]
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
- **Bolhas (`ConversaScreen`):** `userBubbleBrush` e `tutorAvatarBrush` usam variação tonal limpa de `colors.accent` (`accent` → `accent.copy(alpha = 0.88f / 0.82f)`).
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
| `ConversaScreen` (Cabeçalho) | `chat_sessions_button`, `chat_doc_language_chip`, `chat_word_count_pill`, `chat_word_count_breakdown`, `chat_ai_status_chip`, `chat_audio_controls_toggle` | Navegação de sessões, idioma/doc, contador e status da IA |
| `ConversaScreen` (Áudio) | `speech_rate_toggle`, `audio_hint_button`, `auditory_focus_toggle` | Velocidade TTS, dica falada localizada e foco auditivo |
| `ConversaScreen` (Timeline) | `chat_empty_add_content_btn`, `ai_bubble_${id}`, `user_bubble_${id}`, `streaming_tutor_bubble`, `chat_turn_error_card`, `chat_turn_configure_ai_button`, `chat_turn_retry_button`, `post_turn_srs_card`, `srs_dismiss_button`, `srs_reviewed_badge` | Mensagens, erro recuperável e revisão FSRS pós-turno |
| `ConversaScreen` (Modais e Painéis) | `chat_sessions_modal`, `chat_new_free_session_btn`, `chat_session_item_${id}`, `chat_session_delete_${id}`, `chat_doc_language_modal`, `chat_lang_override_${iso}`, `bonus_word_dialog`, `bonus_word_save_srs_button`, `bonus_word_listen_button`, `bonus_word_close_button` | Gestão de sessões, override de idioma e glossário bônus |
| `ConversaScreen` (Sugestões) | `suggested_vocabulary_row`, `suggested_vocab_chip_${word}`, `dismiss_pinned_chip_${word}` | Chips de palavras-alvo da meta diária |
| `LexiDesignComponents › LexiGlassInputBar` | `conversa_text_input`, `conversa_send_button`, `push_to_talk_button`, `hands_free_toggle_button` | Entrada de texto, envio, PTT e modo mãos-livres |
