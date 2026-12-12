# ADR 0031 — Catálogo de Micro-Interações Táteis & Fluidez Percebida

- **Status:** Aceito e Implementado (Etapa 40 `E40` — `e40-fechada`)
- **Data:** 28/11/2026
- **Requisitos:** `RF-77`, `RF-78`, `RF-79`, `RF-80`, `RNF-32`

## Contexto
O catálogo proposto abrange 29 micro-interações de UI/UX oriundas de padrões web/desktop e mobile. Para preservar KISS/YAGNI e a identidade tátil mobile-first do LexiCage AI em Jetpack Compose, é necessário separar o que gera valor real em dispositivos touch do que pertence exclusivamente a desktop/browser.

## Decisões
1. **Curadoria Mobile-First (Android / Compose):**
   - **Adotadas integralmente (`RF-77..RF-80`):** Morphing Microfone ↔ Enviar; Inline Confirm (3s); Hold-to-Confirm (1,2s); Copy → Check morph (1,5s); Undo Banner (5s); In-Place Loading sem variação de largura; Barra Elástica `1..5` linhas; Waveform inline ao gravar; Placeholder Vivo (4s); Focus Dimming na Escrita; Contador Tardio (`75%`/`90%`); Indicador de leitura `2.dp` e Voltar ao Topo tardio no Léxico; Pílula Magnética `↓` na Conversa; Indicador deslizante em Dock e SegmentedControl; `horizontalEdgeFade` nas listas horizontais; `Modifier.animateItem()`; `LexiBreathingStatusRow` durante geração; Borda de foco suave.
   - **Descartadas por YAGNI/Plataforma (Desktop/Web-only):** `Ghost Kbd Hints` (`Ctrl K`, `Enter ↵`) por ausência de fluxo focado em atalhos de teclado desktop; ações invisíveis dependentes de `:hover` de mouse (`Quiet Rows` opacidade 0 em repouso, que feririam descoberta e WCAG em telas touch); contorno CSS de browser; e barra flutuante de seleção em massa (`Floating Action Dock`) sem fluxo multi-seleção nas telas atuais.
2. **Unificação Microfone ↔ Enviar em Slot Único na Conversa:** Em vez de manter duas linhas (campo + enviar acima e barra larga "Toque para falar" abaixo), o botão de ação principal único (`48.dp`) à direita do `OutlinedTextField` exibe `push_to_talk_button` (Microfone) quando `textInput.isBlank()` e faz morphing para `conversa_send_button` (Enviar) assim que há texto digitado — liberando ~56dp verticais contínuos e preservando os contratos dos testes existentes (`MainActivityAndTabsEndToEndTest` digita texto antes de clicar `conversa_send_button`, e `ConversaCleanStartAndBilingualMirrorE39Test` verifica `push_to_talk_button` com campo vazio).
3. **Preservação de Segurança & Privacidade:** `LexiCopyMorphButton` só grava no `ClipboardManager` mediante clique explícito do usuário; `LexiInlineConfirmButton` mitiga toques acidentais ao excluir sessões de chat; `Modifier.lexiClarityMask()` permanece ativo nas áreas de entrada e mensagens.

## Consequências
- Interface visivelmente mais compacta na Conversa (barra única elástica) com feedback tátil imediato e 0 alertas/modais intrusivos em ações rotineiras.
- Primitivas em `LexiMicroInteractions.kt` reutilizáveis em futuras etapas sem duplicação de código.
