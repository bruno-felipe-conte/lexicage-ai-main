# ADR 0037 — Composer Estilo Antigravity IDE em 2 Andares com Seletor de IA Embutido

> **Data:** 29/11/2026  
> **Status:** Aceito (`E48` via `/auto-process`)  
> **Relacionados:** [ADR 0007](0007-atelier-editorial-ancorado-revisao-arquitetural.md), [ADR 0029](0029-hierarquia-foco-unico-e-escala-calma.md), [ADR 0031](0031-micro-interacoes-tateis-e-fluidez-percebida.md), [ADR 0035](0035-navegacao-drawer-estilo-gemini-e-historico-conversas.md)

## 1. Contexto
Na Etapa 46 (`E46`), a inclusão do botão `+` (`chat_attach_button`) ao lado do `OutlinedTextField`, microfone/envio e hands-free em uma única linha comprimiu o campo de digitação em telas de `360dp`–`412dp`, enquanto o seletor de provedor (`LexiProviderSelector`) ocupava espaço na `LexiTopBar`. O usuário solicitou adaptar a ergonomia do composer do **Antigravity IDE** para o LexiCage AI mantendo 100% da identidade visual *Atelier Editorial Ancorado* (6 temas).

## 2. Decisões
1. **Cartão arredondado único de contorno duplo em 2 andares (`RF-117`):**
   - Invólucro externo (`tokens.radiusModal + 2.dp`, `padding = 2.dp`, borda `colors.border.copy(alpha = 0.55f)` / `colors.accent.copy(alpha = 0.30f)` no foco) e cartão interno (`tokens.radiusModal`, `colors.card`, borda animada `inputFocusBorderColor`), eliminando a caixa separada ao redor do campo e devolvendo `>= 260dp` de largura útil ao `conversa_text_input` mesmo em `360dp`.
   - `Modifier.lexiClarityMask()` mantido diretamente no `BasicTextField`.
   - O gravador inline (`chat_waveform_recorder`) renderiza dentro do mesmo cartão durante `isListening = true`.
2. **Realocação do `LexiProviderSelector` para o composer (`RF-118`, `PENDENTE-E48-01 = Opção A ⭐`):**
   - `LexiProviderSelector` ganha parâmetro retrocompatível `composerMode: Boolean = false` e helper `resolveAiModelShortName(config)`.
   - Na aba Conversa (`activeTab == 1`), o seletor deixa a `LexiTopBar` (que fica limpa apenas com hambúrguer, título e `top_bar_new_chat_button`) e passa para o Andar 2 do `ChatInputBar`, ao lado de `+`. O modo padrão (`composerMode = false`) permanece intacto para reutilização e compatibilidade com `DrawerPhase3E46Test`.
3. **Ergonomia direita de Voz & Envio (`RF-119`, `PENDENTE-E48-02 = Opção A ⭐`):**
   - Com input vazio: Microfone (`push_to_talk_button`) discreto + botão circular principal destacado (`hands_free_toggle_button`, ícone `GraphicEq`, `gentlePulse` quando ativo).
   - Com texto: morphing de Microfone + Hands-Free para botão circular Enviar (`conversa_send_button`, `ArrowUpward`), preservando a alternância mútua `push_to_talk_button` ↔ `conversa_send_button` testada em `MicroInteractionsE40Test`.
   - Durante `isGenerating = true`: `chat_stop_generation_button` circular em `colors.warning`.
4. **Escopo enxuto e paridade no Design System (`PENDENTE-E48-03/04 = Opção A ⭐`):**
   - Sem autocomplete `@` ou `/` nesta etapa (fora do escopo do produto atual; placeholder vivo editorial em PT/IT via `I18n`).
   - `LexiGlassInputBar` (`LexiDesignComponents.kt`) atualizado para a mesma arquitetura em 2 andares de contorno duplo, mantendo sua assinatura pública.

## 3. Consequências
- **Positivas:** mais área de digitação em smartphones (`>= 260dp` em `360dp`), TopBar mais calma e acesso imediato ao modelo ativo junto do campo de texto sem perder nenhum `testTag` nem alvo tátil `>= 48dp`.
- **Reversibilidade:** alteração puramente visual e de composição em UI (`ConversaScreen.kt`, `LexiProviderSelector.kt`, `LexiDesignComponents.kt`, `MainActivity.kt`), sem migrations Room ou mudanças na camada LLM/SRS.
