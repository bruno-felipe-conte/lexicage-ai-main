# Documento de Requisitos (Discovery): Redesign dos Plugins & Balões Adaptativos

> **Fase:** `/discover` (Etapa 0 - Fundação)  
> **Status:** Concluído e alinhado via `/grill-me`  
> **Data:** 17/11/2026  

---

## 1. Visão Geral e Alinhamento (/grill-me)

Após a rodada de esclarecimento e entrevistas do `/grill-me`, foram consolidadas as diretrizes centrais para o redesign dos plugins e a solução definitiva para o dimensionamento dos textos em balões:

1. **Correção dos Balões (Liquid Adaptive Bubble):** Substituição de qualquer contenção rígida ou truncamento forçado por balões 100% auto-expansíveis em altura (`wrapContentHeight`), com quebra segura de palavras longas (`overflow-wrap: anywhere`), padding dinâmico e auto-scaling tipográfico progressivo (14sp a 12.5sp quando o texto exceder 250 caracteres).
2. **Escopo da Onda 1 de Plugins:** Foco total nos 5 Workspaces Nativos Ativos + Catálogo da Loja de Plugins (`PluginStoreScreen`, `StorieFilosofiaWorkspace`, `FSRSFlashcardsWorkspace`, `ImitazioneShadowingWorkspace`, `VocabolarioExplorerWorkspace`, `DialoghiContextualWorkspace`).
3. **Padrão Cápsula Líquida Unificada:** Aplicação uniforme da metáfora do **Cilindro Translúcido com Água Dentro (Liquid Glass)** em todos os componentes, com reflexo de menisco luminoso superior, cantos arredondados de 18dp/28dp, microinterações `bouncingClickable` e ausência absoluta de itens de bancada de testes.
4. **Estratégia de Entrega Dupla Integrada:** Prototipação e captura de telas em alta fidelidade no Stitch Canvas paralelamente à implementação nos componentes Kotlin Jetpack Compose do app Android.

---

## 2. Requisitos Funcionais (RF)

| ID | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :--- | :--- | :--- |
| **RF-01** | Balão Adaptativo Fluido | Componente de balão de mensagem e parágrafo com altura dinâmica que expande conforme o texto cresce. | Nenhuma mensagem é cortada ou truncada; textos longos expandem sem limites rígidos de altura. |
| **RF-02** | Auto-Scaling Tipográfico | Redução gradual e suave do tamanho da fonte para textos de alta densidade (> 250 caracteres). | Fonte reduz suavemente de 14sp até 12.5sp sem quebrar o alinhamento visual ou legibilidade. |
| **RF-03** | Redesign da Loja de Plugins | Interface da Loja com cards vítreos (`LexiSurfaceCard`), filtros por categoria, status de instalação e tags de permissões. | Navegação fluida entre categorias (Ferramentas, Áudio, Conectores) e exibição limpa sem elementos de laboratório. |
| **RF-04** | Redesign do Workspace Storie | Interface de leitura clássica interlinear com tradução em espelho e margem fonética IPA em cápsula líquida. | Parágrafos italiano/português alinhados e adaptativos; lemas do ciclo 3+2 destacados com destaque translúcido. |
| **RF-05** | Redesign do Workspace Flashcards | Cartão FSRS-4.5 com física de mola elástica, métricas em tempo real e 4 botões de avaliação graduada. | Exibição clara de Estabilidade ($S$), Dificuldade ($D$) e Probabilidade de Retenção ($R$) com microinteração tátil. |
| **RF-06** | Redesign do Workspace Shadowing | Desafio de pronúncia com visualização de contorno de ondas sonoras, transcrição IPA e botão Push-to-Talk vítreo. | Comparação percentual de precisão acústica (0-100%) legível e botão com feedback de XP. |
| **RF-07** | Redesign do Workspace Vocabulário | Dicionário das 5.000 palavras com filtros facetados por classe gramatical e cluster semântico. | Navegação rápida por Pareto Tiers e cards de lema com etimologia e família lexical. |
| **RF-08** | Redesign dos Diálogos Contextuais | Simulação situacional de conversação turno a turno com balões adaptativos fluidos e notas culturais. | Balões do interlocutor e do usuário sem corte de texto e botões de resposta responsivos. |
| **RF-09** | Guia Canônico de Portabilidade | Manual técnico em `docs/guia-liquid-glass-portabilidade.md` documentando a transferência do design para outros apps. | Guia completo cobrindo arquitetura, tokens, regras de uso e checklist de implementação. |
| **RF-10** | Mecanismo Óptico do Liquid Glass | Detalhamento técnico da física visual em 4 camadas (Menisco luminoso de topo, Desfoque perolado translúcido, Borda volumétrica e Mola elástica). | Explicação detalhada dos shaders, brushes, filtros e microinterações táteis. |
| **RF-11** | Matriz Canônica dos 6 Temas | Especificação dos 3 temas claros e 3 escuros com tabela de hexadecimais, contraste WCAG 2.2 AA e lógica de inversão de luz. | Tabela exata de tokens de cores, regras de legibilidade e menisco d'água claro vs. escuro. |
| **RF-12** | Starter Kit Multiplataforma | Snippets funcionais e modulares prontos para copiar e colar para Jetpack Compose (Android), CSS/Tailwind (Web) e SwiftUI (iOS). | Código compilável/funcional de dock flutuante, card translúcido e input bar nas 3 stacks. |
| **RF-21** | Feedback de OCR & Inserção no Box Manual | Ao converter a caligrafia, o texto reconhecido é inserido diretamente no box de digitação manual (Text Area), expandindo-o se estiver recolhido, com banner/toast de confirmação imediata. | Usuário vê exatamente onde o texto foi parar e o status de sucesso da transcrição. |
| **RF-22** | Mensagem Transparente de Erro no OCR | Em caso de falha de conexão, chave ou API, exibir mensagem clara de erro ("Falha na transcrição: verifique conexão/chave") mantendo os traços intactos na tela para não perder o que foi escrito. | Nenhum traço é perdido e nenhuma mensagem genérica/falsa silenciosa é injetada. |
| **RF-23** | Modo Caneta Exclusiva (Palm Rejection) | Seletor na barra de ferramentas do Canvas para ativar o modo "Apenas Caneta". Quando ativado, toques de 1 dedo e repouso da palma são 100% ignorados para desenho (apenas a caneta desenha). | Escrita com a mão apoiada na tela do tablet sem gerar riscos acidentais. |
| **RF-24** | Isolamento de Escopo da Rejeição de Palma | O bloqueio de toque de dedo aplica-se exclusivamente à área do Canvas de escrita. Botões da toolbar, controles de desfazer/limpar e abas globais continuam respondendo a dedo. | Usuário apoia a mão no Canvas mas consegue tocar nos botões normalmente com a ponta dos dedos. |
| **RF-25** | Borracha de Traço Inteligente (Stroke Eraser) | Modo borracha detecta o traço específico que foi tocado ou cruzado e o remove individualmente do Canvas, em vez de pintar de branco ou apagar tudo. | Tocar num traço com a borracha remove apenas aquele traço; histórico de Undo/Redo preservado. |
| **RF-26** | Flutuação Overlay Total do Liquid Glass | O conteúdo das telas rola de ponta a ponta na tela inteira passando continuamente por trás da TopBar e do BottomDock, sem cortes de innerPadding rígidos. | Listas e cards visíveis através das barras translúcidas com refração durante o scroll. |
| **RF-27** | Refração & Translucidez do Bottom Dock | O dock inferior adota translucidez de 70% a 76%, menisco de reflexo d'água perolado, borda volumétrica chanfrada e pílula elástica deslizante translúcida. | Efeito genuíno de cilindro de água com cards rolando por trás do dock. |
| **RF-28** | LexiGlassTopBar com Menisco & Frosted Glass | A barra de topo adota superfície vítrea perolada translúcida (72% a 78%), menisco superior com gradiente especular e sombra sutil. | Barra de topo flutuante sobre os cabeçalhos das telas com visualização do conteúdo ao rolar. |
| **RF-29** | LiquidGlassInputBar Flutuante na Conversa | A barra de entrada de texto do chat flutua suspensa com cápsula vítrea líquida com reflexo especular de topo. | Mensagens de chat deslizam suavemente por trás da barra de input translúcida. |
| **RF-30** | Toolbar Líquida do Canvas de Caligrafia | A barra de ferramentas de caligrafia (caneta, borracha, pautas) ganha acabamento translúcido vítreo perolado. | Harmonização completa com o Liquid Glass em todos os pontos focais de entrada. |
| **RF-31** | Contraste no clarityTier do Palácio | Texto da palavra e tradução sempre com 100% de opacidade (WCAG AA/AAA). Efeito de névoa aplicado exclusivamente no background, borda tracejada e badge de Tier. | Zero perda de contraste nos temas Pergaminho e Midnight Obsidian. |
| **RF-32** | Exclusão Mútua e Botão Adiar no SRS | Ocultar linha de sugestões quando o card SRS estiver ativo; botão "Agora não" com alvo >= 48dp oculta o card sem alterar dueAt. | Espaço vertical preservado no chat sem esmagamento do histórico. |
| **RF-33** | Chip Pinned no "Praticar no Chat" | Chip vindo do Palácio permanece fixado durante a digitação de frases longas; recolhe se usado, descartado manualmente ou ao enviar a mensagem. | Suporte completo a verbos irregulares e conjugações sem perder a referência visual. |
| **RF-34** | Expansão Textual sem Overshoot | Expansão vertical das abas do tutor com `dampingRatio = Spring.DampingRatioNoBouncy` (1.0f). | Zero pulo ou jitter no scroll durante a revelação progressiva. |
| **RF-35** | Alvo de Toque 48dp no Selo de Correção | `user_correction_badge_*` com altura mínima de 48dp mantendo clique no balão completo do usuário. | Atendimento estrito aos critérios de acessibilidade WCAG 2.2 AA. |
| **RF-36** | Empty State Convidativo nos Cômodos CEFR | Cartão afetuoso e incentivador exibido em cômodos vazios ao filtrar; cômodo compacto na visão Todos. | UX elegante e motivadora nos níveis avançados com 0 palavras. |

---

## 3. Requisitos Não-Funcionais (RNF)

| ID | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :--- | :--- | :--- |
| **RNF-01** | Conformidade Liquid Glass | Uso exclusivo dos tokens semânticos (`theme.colors.*`), raios (`18.dp`/`28.dp`) e realce de menisco luminoso. | `scripts/check_design.sh` executa com **0 violações**. |
| **RNF-02** | Proibição de Bancadas de Testes | Nenhuma tela de produção pode conter sliders de calibração, diagramas de raios ou widgets de teste. | Interface 100% voltada ao usuário final, sem controles de laboratório óptico. |
| **RNF-03** | Compatibilidade de Tema | Suporte total aos 6 temas dinâmicos (3 claros e 3 escuros). | Todos os componentes adaptam cores de fundo, superfície, borda e acento instantaneamente. |
| **RNF-04** | Acessibilidade e Toque | Alvos de toque $\ge 48\,\text{dp}$ e conformidade de contraste WCAG 2.2 AA. | Rótulos legíveis, `contentDescription` em ícones acionáveis e feedback tátil em botões. |
| **RNF-05** | Integridade de Testes | Preservação incondicional de todos os `testTag`s existentes. | Todos os testes unitários e de integração existentes continuam passando sem regressão. |
| **RNF-06** | Eficiência de GPU e Desempenho | Os efeitos vítreos e animações de menisco devem rodar a 60/120 fps sem sobrecarga de renderização. | Uso exclusivo de aceleração por hardware (GPU), desfoques eficientes e interpolações sem recálculo de layout. |
| **RNF-07** | Pureza de Código Multiplataforma | Códigos do Starter Kit devem ser idiomáticos em suas respectivas tecnologias sem dependências desnecessárias. | Compose usa APIs modernas do Material3; Tailwind usa classes utilitárias padrão; SwiftUI usa visual effect nativo. |
| **RNF-11** | Rejeição Estrita de Dedo no Canvas | No modo Caneta Exclusiva, toques de 1 dedo na área de desenho não criam pontos ou traços sob nenhuma circunstância. | Área do canvas 100% imune a rabiscos acidentais da palma da mão. |
| **RNF-12** | Preservação de Traços em Caso de Erro | Qualquer falha na transcrição mantém os traços existentes no Canvas inalterados. | Nenhum traço do usuário é perdido por falha de requisição ou rede. |
| **RNF-13** | Integridade do Histórico de Desfazer/Refazer | A borracha de traço insere o traço apagado na pilha de desfazer para permitir recuperação imediata caso apagado por engano. | O botão de desfazer restaura perfeitamente o traço apagado pela borracha. |
| **RNF-14** | Contraste e Legibilidade WCAG 2.2 AA no Vidro | Todo texto, ícone e controle interativo sobre as superfícies vítreas translúcidas mantém contraste mínimo de 4.5:1 nos 6 temas. | Textos e ícones nítidos mesmo com elementos passando por trás. |
| **RNF-15** | Performance de Renderização GPU 60/120 fps | Os gradientes de menisco e overlays translúcidos utilizam aceleração por GPU do Compose sem recomposição desnecessária. | Rolagem a 60/120 fps sem quedas de frames ou travamento. |

### Requisitos Funcionais — Onda 5 (Refração Real do Liquid Glass & Overlay Flutuante - E5)
- **`RF-26` (Flutuação Overlay Total):** Conteúdo das abas rola de ponta a ponta na tela inteira passando continuamente por trás da TopBar e do BottomDock.
- **`RF-27` (Refração & Translucidez do Bottom Dock):** Superfície translúcida de 70% a 76%, menisco de reflexo d'água superior e pílula elástica deslizante.
- **`RF-28` (LexiGlassTopBar com Menisco & Frosted Glass):** Superfície vítrea perolada translúcida (72% a 78%), menisco superior com gradiente especular e sombra sutil.
- **`RF-29` (LiquidGlassInputBar Flutuante na Conversa):** Barra de digitação flutuante com cápsula vítrea líquida permitindo rolagem fluida do chat por baixo.
- **`RF-30` (Toolbar Líquida do Canvas de Caligrafia):** Barra de ferramentas com acabamento em cápsula de vidro líquido perolada com menisco.

### Requisitos Funcionais — Onda 3 (Conectores & Áudio Avançado - E3)
- **`RF-13` (Conector Anki via `SlotPluginConnector`):** Exportação de cartões FSRS do usuário com metadados (lema, tradução, IPA, exemplo e parâmetros S/D) no formato padrão de intercâmbio Anki.
- **`RF-14` (Conector Notion / Obsidian / Markdown):** Exportação estruturada de anotações de leitura bilíngue e vocabulário aprendido para arquivos Markdown com frontmatter YAML e payload Notion-ready.
- **`RF-15` (Módulo de Áudio Avançado & Cache TTS - `BUR-04`):** Cache persistente em disco para pronúncia e sentenças de áudio, eliminando latência em repetições de Shadowing e Diálogos.
- **`RF-16` (Automação de Testes de Contraste WCAG - `BUR-03`):** Script automatizado para auditoria de contraste de cores WCAG 2.2 AA sobre a matriz dos 6 temas dinâmicos.

### Requisitos Funcionais — Onda 4 (Otimização Gráfica, Offline & Release Final - E4)
- **`RF-17` (Estabilidade de Recomposição Compose 60/120 fps):** Otimização de renderização com anotações `@Immutable`/`@Stable` em modelos e chaves em LazyColumn/LazyRow para eliminação de recomposições redundantes.
- **`RF-18` (Operação 100% Offline On-Device):** Isolamento e funcionamento do chat/vocabulário sem conexão de rede (motor nativo GGUF llama.cpp + SQLite + TTS cache).
- **`RF-19` (Auditoria de Segurança MASVS/STRIDE):** Proteção de componentes em `AndroidManifest.xml`, sanitização de inputs e regras ProGuard/R8 para liberação segura.
- **`RF-20` (Empacotamento de Release e Encerramento PDCA):** Build de release otimizado, tag e documentação final consolidada.

### Requisitos Não-Funcionais — Onda 3 (E3)
- **`RNF-08` (Sandbox e Menor Privilégio nos Conectores):** Conectores externos não enviam telemetria não autorizada; exportações são geradas em arquivos locais com validação estrita de permissões.

### Requisitos Não-Funcionais — Onda 4 (E4)
- **`RNF-09` (Eficiência Energética e Renderização GPU):** Consumo mínimo de bateria durante inferência on-device e renderização gráfica a 60/120 fps sem jank.
- **`RNF-10` (Ofuscação e Minimização de APK):** R8 e ProGuard ativados removendo código morto e ofuscando classes internas sensíveis.

---

## 4. Matriz de Rastreabilidade

| Requisito | Etapa do Projeto | Teste Associado | Status |
| :--- | :---: | :--- | :---: |
| **RF-01** (Balão Adaptativo) | E1/E2 | `ConversaScreenTest` / Teste visual de overflow | Aprovado |
| **RF-02** (Auto-Scaling) | E1/E2 | Teste unitário de métricas de escala | Aprovado |
| **RF-03** (Loja de Plugins) | E1/E2 | `AllTwelvePluginsEndToEndTest` | Aprovado |
| **RF-04** (Storie & Filosofia) | E1/E2 | `StorieFilosofiaWorkspaceTest` | Aprovado |
| **RF-05** (Flashcards FSRS) | E1/E2 | `FSRSUnitTest` | Aprovado |
| **RF-06** (Shadowing Fonético) | E1/E2 | `ContinuousAcousticWaveform` Canvas | Aprovado |
| **RF-07** (Vocabulário Dinâmico) | E1/E2 | `LearnedWordsRuleTest` | Aprovado |
| **RF-08** (Diálogos Contextuais)| E1/E2 | `ThemeConfigTest` (Alto Contraste) | Aprovado |
| **RF-09** (Guia de Portabilidade) | E1 | Revisão estrutural do guia de portabilidade | Aprovado |
| **RF-10** (Mecanismo Óptico) | E1 | Auditoria de física visual e shaders | Aprovado |
| **RF-11** (Matriz dos 6 Temas) | E1 | Validação de contraste WCAG e hexadecimais | Aprovado |
| **RF-12** (Starter Kit Multiplataforma)| E1 | Validação de compilação/sintaxe dos snippets | Aprovado |
| **RF-13** (Conector Anki) | E3 | `AllTwelvePluginsEndToEndTest` | Aprovado |
| **RF-14** (Conector Obsidian/Notion)| E3 | `AllTwelvePluginsEndToEndTest` | Aprovado |
| **RF-15** (Cache TTS / Áudio Lab)| E3 | `SpeechManagerAudioCacheIntegrationTest` | Aprovado |
| **RF-16** (Auditoria A11y Automatizada)| E3 | `ThemeContrastAccessibilityTest` | Aprovado |
| **RF-17** (Estabilidade Compose 60/120 fps)| E4 | `ModelStabilityAndSecurityTest` | Aprovado |
| **RF-18** (Operação 100% Offline)| E4 | `NativeLlmIntegrationTest` | Aprovado |
| **RF-19** (Auditoria MASVS/STRIDE)| E4 | `ModelStabilityAndSecurityTest` | Aprovado |
| **RF-20** (Build de Release Final)| E4 | `assembleRelease` / `check_design.sh` | Aprovado |
| **RF-21** (Feedback OCR & Inserção Rascunho)| E2.5 | `DrawingCanvasEraserAndTouchTest` | Aprovado |
| **RF-22** (Mensagem Clara de Erro OCR)| E2.5 | `DrawingCanvasEraserAndTouchTest` | Aprovado |
| **RF-23** (Modo Caneta Exclusiva / Palm Rejection)| E2.5 | `DrawingCanvasEraserAndTouchTest` | Aprovado |
| **RF-24** (Isolamento de Escopo da Rejeição de Palma)| E2.5 | `DrawingCanvasEraserAndTouchTest` | Aprovado |
| **RF-25** (Borracha de Traço Inteligente / Stroke Eraser)| E2.5 | `DrawingCanvasEraserAndTouchTest` | Aprovado |
| **RF-26** (Flutuação Overlay Total do Liquid Glass)| E5 | `MainActivityAndTabsEndToEndTest` | Aprovado |
| **RF-27** (Refração & Translucidez do Bottom Dock)| E5 | `LexiDesignComponentsTest` | Aprovado |
| **RF-28** (LexiGlassTopBar com Menisco & Frosted Glass)| E5 | `LexiTopBarTest` | Aprovado |
| **RF-29** (LiquidGlassInputBar Flutuante na Conversa)| E5 | `ConversaScreenTest` | Aprovado |
| **RF-30** (Toolbar Líquida do Canvas de Caligrafia)| E5 | `DrawingCanvasTest` | Aprovado |
| **RF-31** (Contraste no clarityTier do Palácio)| E7.1 | `ThemeContrastAccessibilityTest` & `PalaceWordCard` | Aprovado |
| **RF-32** (Exclusão Mútua & Botão Adiar SRS)| E7.1 | `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RF-33** (Chip Pinned & Limpeza ao Enviar)| E7.1 | `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RF-34** (Expansão Textual sem Overshoot)| E7.1 | `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RF-35** (Alvo 48dp no Selo de Correção)| E7.1 | `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RF-36** (Empty State nos Cômodos CEFR)| E7.1 | `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RF-40** (Renderização de `streamingReply` respeitando Foco Auditivo) | E14 | `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RF-41** (Foco Auditivo API 24–36 + TalkBack + `DisableSelection`) | E14 | `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RF-42** (Dica gramatical por mensagem + migração `"" -> null` + `ChatTurnError`) | E14 | `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RF-43** (Trava atômica de envio + Auto-scroll condicional `isNearBottom`) | E14 | `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RF-44** (Alvos de toque $\ge 48\,\text{dp}$ reais + `Role.Button`) | E14 | `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RF-45** (Streaming com suporte a `\uXXXX` + Hardening `TutorTurnParser`) | E14 | `TutorTurnParserTest` | Aprovado |
| **RF-46** (SRS no ViewModel + `SrsRating.AGAIN (0)` +12h + `LiveRegionMode.Polite`) | E14 | `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RF-47** (Refatoração de `ConversaScreen` + `imePadding()` + Remoção de Código Morto) | E14 | `ProgressiveChatAndPalaceE2ETest` / `scripts/check_design.sh` | Aprovado |
| **RF-48** ("Salvar no SRS" em `BonusWord` + Destaque Clicável Inline `LinkAnnotation` suprimido sob `shouldBlur`) | E14.1 | `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RNF-01** (Design Tokens) | E1/E2 | `scripts/check_design.sh` | Aprovado |
| **RNF-02** (Zero Bancadas) | E1/E2 | Inspeção estática de layout | Aprovado |
| **RNF-03** (6 Temas) | E1/E2 | `ThemeConfigTest` | Aprovado |
| **RNF-04** (Acessibilidade) | E1/E2/E3 | Verificação de contrastes e targets $\ge 48\,\text{dp}$ | Aprovado |
| **RNF-05** (testTags intactos) | E1/E2/E3 | `MainActivityAndTabsEndToEndTest` (60 testes verdes) | Aprovado |
| **RNF-06** (Eficiência de GPU) | E1/E4 | Inspeção de performance e renderização | Aprovado |
| **RNF-07** (Pureza Multiplataforma) | E1 | Inspeção estática de código idiomático | Aprovado |
| **RNF-08** (Sandbox Conectores) | E3 | Validação estrita de HTTPS e SAF | Aprovado |
| **RNF-09** (Eficiência Energética) | E4 | Auditoria de CPU/GPU e threading nativo | Aprovado |
| **RNF-10** (Ofuscação R8) | E4 | Verificação de regras ProGuard/R8 | Aprovado |
| **RNF-11** (Rejeição Estrita de Dedo na Área do Canvas)| E2.5 | `DrawingCanvasEraserAndTouchTest` | Aprovado |
| **RNF-12** (Preservação de Traços em Caso de Erro)| E2.5 | `DrawingCanvasEraserAndTouchTest` | Aprovado |
| **RNF-13** (Desfazer/Refazer na Remoção de Traço)| E2.5 | `DrawingCanvasEraserAndTouchTest` | Aprovado |
| **RNF-14** (Contraste e Legibilidade WCAG 2.2 AA no Vidro)| E5 | `ThemeContrastAccessibilityTest` | Aprovado |
| **RNF-15** (Performance de Renderização GPU 60/120 fps)| E5 | Inspeção de Hardware Layers | Aprovado |
| **RF-31** (`AjustesScreen` Liquid Glass) | E6 | `LiquidGlassHarmonizationE2ETest` | Aprovado |
| **RF-32** (`PluginStoreScreen` WCAG 48dp & Liquid Glass) | E6 | `AccessibilityAndThemesE2ETest` | Aprovado |
| **RF-33** (Modais Vítreos `ImportTextDialog` & Workspace 24dp) | E6 | `NarrowViewport360dpAccessibilityTest` | Aprovado |
| **RF-34** (Memória Deslizante 4 Turnos + JSON Estrito + `needs_correction` com Fallback Seguro) | E7 | `TutorTurnParserTest` / `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RF-35** (Cadência SRS Anti-Fadiga: `dueAt = now + 12h`, `post_turn_hook` a cada 4 turnos, teto 3/15min) | E7 | `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RF-36** (Revelação Progressiva no Balão do Usuário: indicador discreto + diff inline sob demanda) | E7 | `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RF-37** (Revelação Progressiva no Balão do Tutor: 3 pílulas $\ge 48\,\text{dp}$ mutuamente exclusivas `Traduzir`/`Dica`/`Glossário`) | E7 | `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RF-38** (Chips de `suggested_vocabulary` acima do input + Card SRS Inline Não-Bloqueante) | E7 | `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RF-39** (Palácio da Memória: 5 Cômodos CEFR A1→C1, `clarity_tier` 1..4 e loop *"Praticar no Chat"*) | E7 | `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RNF-18** (Migration Aditiva `MIGRATION_6_7` no Room v7 sem perda de dados) | E7 | `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RNF-19** (Alvos Táteis $\ge 48\,\text{dp}$ nas pílulas do chat/SRS/Palácio e `0` violações em `check_design.sh`) | E7 | `scripts/check_design.sh` / `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RF-40** (Shell Ancorado Sem Sobreposição `TopBar -> Conteúdo weight(1f) -> BottomBar`) | E8 | `ProgressiveChatAndPalaceE2ETest` / Emulador `emulator-5554` | Aprovado |
| **RF-41** (Superfícies Sólidas Editoriais — Fim do Liquid Glass Flutuante) | E8 | `scripts/check_design.sh` / Emulador `emulator-5554` | Aprovado |
| **RF-42** (Dock de Entrada Ancorado na `ConversaScreen`) | E8 | `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RF-43** (Preservação Integral dos 6 Temas: 3 Claros e 3 Escuros) | E8 | `ThemeContrastAccessibilityTest` | Aprovado |
| **RF-44** (Motor FSRS-4.5 Real: `S' = S*(1+growth)`, `nextForgetStability`, checagem `reps==0` antes de `r==1`, pesos oficiais, precisão `Double` sem arredondar ao persistir, `dueAt` no início do dia local e escala unificada `0..3` derivada de `reps` e `stability`) | E9 | `FsrsAndTextAnalyzerUnitTest` | Aprovado |
| **RF-45** (Banner de Revisão em Fila Reativa por `dueAt <= now` sem índice manual + 3 Botões FSRS `Errei / Lembrei / Fácil` $\ge 48\,\text{dp}$) | E9 | `FsrsAndTextAnalyzerUnitTest` / `ProgressiveChatAndPalaceE2ETest` | Aprovado |
| **RF-46** (Room v8 `MIGRATION_7_8` Aditiva: fim do `REPLACE` destrutivo em `DocumentoDao`, colunas FSRS/favoritos/idioma em `lemas`, índices `dueAt`/`cefrRoom` e tabela `lema_ocorrencias`) | E9 | `FsrsAndTextAnalyzerUnitTest` | Aprovado |
| **RF-47** (`TextAnalyzer` $O(V)$ com tratamento de elisões italianas `dell'uomo`, stopwords expandidas, lematização sem falsos `startsWith`, frase original preservada e seleção Top-N por `priorityScore` sem `"termo: xyz"`) | E9 | `FsrsAndTextAnalyzerUnitTest` | Aprovado |
| **RF-48** (Plano Diário 3+2 Persistido por Dia, `matchSpokenInput` com fronteira de palavra + NFD, Cobertura por Documento `0..100%`, Backup JSON Completo, Escape CSV Anki e Rejeição de Lixo Binário/XML/PDF) | E9 | `FsrsAndTextAnalyzerUnitTest` | Aprovado |
| **RNF-20** (`SupervisorJob() + CoroutineExceptionHandler` com `applicationContext` em `VocabularyRepository`, `rememberSaveable` e subcomponentes modulares em `LexicoScreen`) | E9 | `FsrsAndTextAnalyzerUnitTest` / `scripts/check_design.sh` | Aprovado |
| **RF-49** (Enriquecimento em Lote JSON via LLM para lemas com `traducao == ""` via `LemmaTranslationEnricher`) | E10 | `Etapa10PdfEnricherAndRefactorTest` | Aprovado |
| **RF-50** (Extração Nativa de `.pdf` On-Device via `com.tom-roush:pdfbox-android:2.0.27.0`, limite 10 MB / 100 págs) | E10 | `Etapa10PdfEnricherAndRefactorTest` | Aprovado |
| **RF-51** (Modularização física de `LexicoScreen.kt` em `com.example.ui.lexico/*` e 100% I18n `PT/IT`) | E10 | `ProgressiveChatAndPalaceE2ETest` / `scripts/check_design.sh` | Aprovado |
| **RF-52** (Projeção leve `getAllLemasLight()` + carga sob demanda de variações e remoção de `Flashcard.kt` legado) | E10 | `FsrsAndTextAnalyzerUnitTest` / `Etapa10PdfEnricherAndRefactorTest` | Aprovado |
| **RNF-21** (Pré-voo `/release`: plano de reversão da `MIGRATION_7_8`, APK `v1.4.8` validado e tag `e10-fechada`) | E10 | Checklist `/release` | Aprovado |

---

## 5. Portão de Aprovação (Fim do /discover — Etapa 9)

O levantamento de requisitos para a **Etapa 9 (Motor FSRS-4.5 Real, Integridade Room v8, `TextAnalyzer` $O(V)$ e Modularização da UI)** foi confirmado pelo usuário (`C1:a, C2:a, E1:a, C3:a, C4:a, D1:a, E2:a, G1:a`) e iniciado em modo autônomo **`/auto-process`**.

---

## 11. Requisitos da Etapa 18 (E18) — WritingLab Hardening, Rejeição de Palma & Design System

> **Fase:** `/discover`  
> **Modo:** `/auto-process`  
> **Decisões:** Todas as opções recomendadas adotadas (`WL-01: a`, `WL-02: a`, `WL-03: a`, `WL-04: a`, `WL-05: a`).

| ID | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :--- | :--- | :--- |
| **RF-49** | Refatoração Robusta de `WritingLabScreen` | Foco via enum `WritingFocus` (garante $\ge 1$ seção aberta), `rememberSaveable` para preservar foco em rotação, `trackDrawingActivity` para travar `verticalScroll` durante escrita na caneta, destaque visual de erros e correções via `highlightSnippets`, aviso de análise obsoleta ao editar texto e botão "Limpar análise". | Nenhuma perda de estado ao rotacionar; scroll não salta nem interfere durante desenho; análise velha sinalizada com aviso claro. |
| **RF-50** | Rejeição de Palma Estrita no Compose (`DrawingCanvas`) | Validação estrita de `change.type == PointerType.Stylus \|\| change.type == PointerType.Eraser` no loop Compose quando `isStylusOnlyMode = true`. | Toques de dedo acidentais e repouso da palma não registram traços nem poluem o histórico de Undo quando no modo caneta exclusiva. |
| **RF-51** | Gestão de Estado de OCR e Pareto Assíncrono | Suporte a `dismissOcrNotice()` e `onClearAnalysis` no `WritingLabViewModel`, contagem eficiente de palavras e debounce no recálculo de Pareto. | Banner de OCR fechável com dismiss bidirecional sem persistência indevida; Pareto não causa jank de recomposição na digitação. |
| **RNF-13** | Acessibilidade e Liquid Glass no WritingLab | Componentes com alvos de toque $\ge 48\,\text{dp}$ (`Role.Button`), `LiveRegionMode.Polite` para leitores de tela e conformidade estrita com `ThemeConfig.colors.*` e `scripts/check_design.sh`. | 0 violações no script `check_design.sh`; alvos WCAG 2.2 AA em todos os botões e seletores. |

---

### Matriz de Rastreabilidade E18

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-49** | E18 | `DrawingCanvasEraserAndTouchTest` / `WritingLabScreenRobolectricTest` | Em Execução |
| **RF-50** | E18 | `DrawingCanvasEraserAndTouchTest` | Em Execução |
| **RF-51** | E18 | `DrawingCanvasEraserAndTouchTest` | Em Execução |
| **RNF-13** | E18 | `bash scripts/check_design.sh` | Em Execução |

---

## Ciclo `v2.0.0` (Etapas E24–E27) — OCR 100% Offline & Graduação dos Módulos `Beta` (`I-08`)

> **Discovery fechado em:** 25/11/2026 · **Respostas confirmadas:** `A1=a, C1=a, C2=a, C3=a, C4=a, E1=a, K1=b` · **PENDENTES bloqueantes:** 0

### Requisitos Funcionais (`RF-53`..`RF-60`) e Não-Funcionais (`RNF-22`..`RNF-25`)

| ID | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :--- | :--- | :--- |
| **RF-53** | OCR 100% Offline via ML Kit Digital Ink | Capturar timestamps reais por ponto nos traços de `DrawingCanvas` (`CanvasStroke`) e reconhecer escrita manuscrita localmente nos 7 idiomas de `LanguagePreset` usando ML Kit Digital Ink Recognition quando offline/modo `NATIVE` (ou sob escolha). | `button_convert_ocr` funciona 100% offline sem Gemini Vision quando o modelo Digital Ink do idioma estiver instalado; traços sem erro e texto inserido no editor consolidado. |
| **RF-54** | Gestão Sob Demanda de Modelos Digital Ink | Baixar (~20 MB/idioma), verificar status e exibir progresso/erro de download do modelo Digital Ink por idioma ativo da sessão, sem inflar o APK. | Download sob demanda com estado claro (não baixado / baixando / pronto / erro) e cache local; fallback amigável se offline sem modelo baixado. |
| **RF-55** | Obsidian Vault Sync via SAF (`OpenDocumentTree`) | Substituir o campo texto livre por seletor real de diretório via SAF (`OpenDocumentTree` + `takePersistableUriPermission`) e gravar **1 arquivo `.md` atômico por lema** com frontmatter YAML e wikilinks `[[...]]`. | Seleção real de pasta persistida entre reinícios; geração de 1 `.md` por lema via `DocumentFile`; opção de exportar `.md` único preservada como fallback. |
| **RF-56** | Sincronização Incremental Segura no Obsidian | Ao re-sincronizar o Vault, atualizar apenas notas gerenciadas pelo LexiCage (marcadas via `lexicage_managed: true` no frontmatter), preservando notas manuais do usuário sem sobrescrevê-las. | Notas manuais com mesmo nome não são destruídas; notas gerenciadas são atualizadas de forma idempotente; módulo graduado (`isExperimental = false`). |
| **RF-57** | Anki `.tsv` Real via SAF & Filtros | Exportar arquivo `.tsv` importável diretamente no AnkiDroid/Anki Desktop (`#separator:tab`, `#html:false`) via SAF (`CreateDocument`), com filtro por idioma da sessão e status SRS (todos / para revisão / dominados). | Arquivo `.tsv` válido gravado via SAF, campos escapados corretamente, contagem exata conforme filtro selecionado. |
| **RF-58** | Notion Webhook Confiável (Teste, Retry & Histórico) | Adicionar botão "Testar Webhook" (`POST https://` leve), retry automático em erros transitórios (5xx/timeout) e persistência do histórico do último sync (data, quantidade, status HTTP) em `SharedPreferences`. | URL `http://` rejeitada na borda; teste de conexão retorna feedback claro; histórico persistido; módulo graduado (`isExperimental = false`). |
| **RF-59** | LyricWordSync: Áudio Local + `.lrc`/JSON `word_timestamps` | Permitir importar faixa de áudio local (`.mp3`/`.m4a`/`.ogg` via SAF) e legenda sincronizada `.lrc` ou JSON `word_timestamps` (compatível com `music-lyrics-transcriber`), persistindo biblioteca local em JSON (`filesDir`). | Parser `.lrc` e JSON `word_timestamps` validados em testes unitários; faixas importadas persistem após reiniciar o app; amostras de demonstração mantidas como fallback. |
| **RF-60** | LyricWordSync: Player Real, Cloze & Captura SRS | Reproduzir o áudio real (`MediaPlayer`) com sincronia palavra-a-palavra, busca por toque na palavra, modo cloze interativo e ação de 1 toque para salvar palavra desconhecida no SRS (respeitando `bridge.activeTargetLanguage`). | Play/Pause/Seek reais com liberação correta de `MediaPlayer` no `DisposableEffect`; clique em palavra salva no SRS; módulo graduado (`isExperimental = false`). |
| **RNF-22** | Zero Migrations Room (`E1=a`) | Toda nova persistência (metadados de sync, histórico de webhook, URI do Vault SAF, catálogo de faixas `LyricWordSync`) usa `SharedPreferences` (com `SecretCipher` para segredos) e arquivos JSON em `filesDir`. | `LexiCageDatabase` permanece em v9 sem alterações de schema. |
| **RNF-23** | Segurança de Rede & SAF (`MASVS`) | Webhooks continuam exigindo estritamente `https://` (`usesCleartextTraffic="false"`); URIs SAF são validadas e tratadas com tratamento de revogação de permissão sem crash; sem credenciais em logs. | Testes unitários validam bloqueio `http://` e revogação graciosa de URI SAF. |
| **RNF-24** | Design System Liquid Glass & WCAG 2.2 AA | Todos os novos controles (botões, filtros, seletores de faixa/pasta, player) respeitam `theme.colors.*`, `LocalLexiTokens.current`, alvos $\ge 48\,\text{dp}$ e os 6 temas dinâmicos. | `bash scripts/check_design.sh` = `0` violações; nenhum `testTag` existente removido ou renomeado. |
| **RNF-25** | Regressão Acumulada & Isolamento por Onda | Cada etapa (`E24..E27`) fecha com ADR, testes unitários/Compose dedicados, regressão acumulada verde e tag `eN-fechada` antes de abrir a próxima. | 100% dos testes existentes + novos passando em `:app:testDebugUnitTest`. |

### Matriz de Rastreabilidade — Ciclo `v2.0.0` (E24–E27)

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-53** | E24 | `OfflineDigitalInkOcrE24Test` | Aprovado (E24) |
| **RF-54** | E24 | `OfflineDigitalInkOcrE24Test` | Aprovado (E24) |
| **RF-55** | E25 | `ObsidianVaultSyncE25Test` | Aprovado (E25) |
| **RF-56** | E25 | `ObsidianVaultSyncE25Test` | Aprovado (E25) |
| **RF-57** | E26 | `AnkiNotionConnectorE26Test` | Aprovado (E26) |
| **RF-58** | E26 | `AnkiNotionConnectorE26Test` | Aprovado (E26) |
| **RF-59** | E27 | `LyricWordSyncE27Test` | Aprovado (E27) |
| **RF-60** | E27 | `LyricWordSyncE27Test` | Aprovado (E27) |
| **RNF-22** | E24–E27 | `P0SecurityMigrationAndGgufTest` + suíte completa | Aprovado |
| **RNF-23** | E25–E27 | `ObsidianVaultSyncE25Test` / `AnkiNotionConnectorE26Test` | Aprovado |
| **RNF-24** | E24–E27 | `scripts/check_design.sh` | Aprovado |
| **RNF-25** | E24–E27 | `./gradlew :app:testDebugUnitTest` | Aprovado |
| **RF-61** (Núcleo `AppErrorReporter` + Taxonomia `ERR-<DOMINIO>-<CODIGO>` + Persistência Rotativa `error_log.jsonl` + `last_crash.json`) | E24-Diag | `AppErrorReporterTest` | Aprovado |
| **RF-62** (Instrumentação Transversal: LLMs Cloud/Local, Speech/TTS/STT, Digital Ink OCR, PDF, Keystore e ViewModels) | E24-Diag | `AppErrorReporterTest` | Aprovado |
| **RF-63** (Central de Diagnóstico em `Ajustes > Dados` + Modal `ErrorDetailModal` e botão `"Ver Causa"` inline no Chat) | E24-Diag | `AppErrorReporterTest` | Aprovado |
| **RNF-26** (`SensitiveDataRedactor` mascarando `AIza`/`sk-`/`gsk_`/`Bearer` + relançamento estrito de `CancellationException`) | E24-Diag | `AppErrorReporterTest` | Aprovado |

---

## Ciclo `v2.1.3` (Etapa E33) — Telemetria de Usabilidade e UX com Microsoft Clarity sob Opt-in Estrito

> **Discovery fechado em:** 26/11/2026 · **Decisões:** `P1=Strict`, `P2=Opt-in (false por padrão)`, `P3=Mascaramento incondicional em Escrita, Chat e Chaves`, `P4=Produção com salvaguarda no-op em testes` · **PENDENTES bloqueantes:** 0

### Requisitos Funcionais (`RF-64`..`RF-65`) e Não-Funcionais (`RNF-27`)

| ID | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :--- | :--- | :--- |
| **RF-64** | Consentimento Opt-in e Gestão de Estado Clarity em `AjustesScreen` | Fornecer controle opt-in explícito (`false` por padrão) na aba "Preferências" de `AjustesScreen.kt` com descrição clara dos dados de mapa de calor e navegação coletados, persistido via `SharedPreferences`. | `ClarityAnalyticsManager.isOptInEnabled(context)` inicia falso; alternância no switch ativa/pausa telemetria imediatamente; alvo de toque $\ge 48\,\text{dp}$. |
| **RF-65** | Mascaramento Incondicional de Telas Sensíveis via `Modifier.clarityMask()` | Aplicar `Modifier.clarityMask()` nas superfícies onde dados do usuário, caligrafia, mensagens de chat ou chaves de API transitam (`WritingLabScreen`, `ConversaScreen` e campos de credenciais em `AjustesScreen`). | 100% dos campos de entrada de chave e áreas de redação/chat protegidos com `clarityMask`; zero conteúdo textual ou traço legível em gravações. |
| **RNF-27** | Regras ProGuard/R8 & Network Security Config para Clarity | Adicionar regras no `app/proguard-rules.pro` preservando classes do Clarity e garantir conformidade com transporte estrito HTTPS (`*.clarity.ms`). | Build minificado/R8 compila sem avisos ou quebras de ofuscação no Clarity; zero tráfego em texto claro. |

### Matriz de Rastreabilidade — Etapa E33

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-64** | E33 | `ClarityAnalyticsManagerTest` | Aprovado (E33) |
| **RF-65** | E33 | `ClarityAnalyticsManagerTest` | Aprovado (E33) |
| **RNF-27** | E33 | `bash scripts/check_design.sh` + ProGuard rules | Aprovado (E33) |

---

## Ciclo `v2.1.6` (Etapa E37) — Ajustes Básicos Limpos & Modo Avançado em Foco Total

> **Discovery fechado em:** 27/11/2026 · **Dependência:** `e36-fechada` (`83457af`) · **Decisões confirmadas:** `PENDENTE-01=A` (Básico com Conexão IA Essencial + 6 Temas + Idioma + Ritmo/Lembrete + entrada "Avançado"), `PENDENTE-02=A` (3 abas internas compactas no Avançado com zero abas do app), `PENDENTE-03=A` (seta `←` `48×48dp` no canto superior esquerdo + título discreto `"Avançado"` ao lado, sem outros botões), `PENDENTE-04=A` (atalho `"Configurar IA"` no Chat contextual), `PENDENTE-05=A` (card compacto Offline no Básico com botão `"Gerenciar Modelos Offline"` abrindo Avançado > Modelos Offline) · **PENDENTES bloqueantes:** 0

### Requisitos Funcionais (`RF-66`..`RF-67`) e Não-Funcionais (`RNF-28`)

| ID | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :--- | :--- | :--- |
| **RF-66** | Tela Básica Limpa de Ajustes (`BasicSettingsContent`) | Remover a barra superior de 3 sub-abas da aba Ajustes, exibindo fluxo vertical limpo com apenas: (1) Conexão IA Essencial (status + Nuvem/Offline + chave Gemini, ou resumo compacto para Custom/Ollama/Offline com atalho direto para o Avançado), (2) 6 Temas, (3) Idioma da Interface, (4) Ritmo de Estudo & Lembrete, encerrando na entrada dedicada `"Avançado"` (`heightIn(min = 56.dp)`). | Aba Ajustes exibe apenas os 5 blocos essenciais sem barra superior de 3 sub-abas; `ai_advanced_toggle` e `advanced_settings_entry_btn` presentes e acionáveis; card Offline compacto abre direto Avançado > Modelos Offline. |
| **RF-67** | Modo Avançado em Foco Total (`AdvancedSettingsScreen`) | Ao tocar em `"Avançado"`, ocultar integralmente o chrome do app (`LexiTopBar`, `import_ui_state_banner` e `LexiGlassBottomDock` com todas as 5 abas inferiores) via estado elevado em `MainActivity`, exibindo 100% da área útil com topo fixo minimalista (`advanced_settings_top_bar` contendo seta `←` `advanced_settings_back_btn` $\ge 48\times 48\,\text{dp}$ + título discreto `"Avançado"`), 3 abas internas compactas (`IA & Provedores · Modelos Offline · Dados & Diagnóstico`) preservando 100% dos controles técnicos existentes, e retorno via seta `←` ou `BackHandler` do Android. | No modo Avançado, `LexiTopBar`, `import_ui_state_banner` e `LexiGlassBottomDock` não são renderizados; seta `←` (`≥ 48dp`) e `BackHandler` restauram Ajustes Básicos e o chrome completo do app sem perda de estado; 100% dos controles técnicos preservados com seus `testTag`s. |
| **RNF-28** | Conformidade Liquid Glass, WCAG 2.2 AA, Estabilidade & Regressão Acumulada | Preservar 100% dos `testTag`s existentes, alvos táteis $\ge 48\,\text{dp}$, suporte aos 6 temas (contraste WCAG 2.2 AA), modelos `@Immutable`, zero migrations Room, zero violações em `scripts/check_design.sh`, atualização das suítes Compose legadas sob `ADR 0028` e validação visual real em emulador Android (`Medium_Phone_API_37.0`). | `bash scripts/check_design.sh` = `0` violações; `:app:testDebugUnitTest` 100% verde (`286` existentes + `AdvancedSettingsFocusModeE37Test`); evidências visuais capturadas no emulador comparando Básico vs. Avançado em Foco Total. |

### Matriz de Rastreabilidade — Etapa E37

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-66** | E37 | `AdvancedSettingsFocusModeE37Test` + suítes Compose atualizadas (`ADR 0028`) | Aprovado (E37) |
| **RF-67** | E37 | `AdvancedSettingsFocusModeE37Test` + validação no emulador `Medium_Phone_API_37.0` | Aprovado (E37) |
| **RNF-28** | E37 | `bash scripts/check_design.sh` + `./gradlew :app:testDebugUnitTest` | Aprovado (E37) |

---

## Ciclo `v2.1.7` (Etapa E38) — Hierarquia Visual por Objeto de Foco & Escala Calma

> **Discovery registrado em:** 27/11/2026 · **Dependência:** `e37-fechada` (`1c76676` — Ajustes Básicos Limpos & Modo Avançado em Foco Total já concluída; portanto a fundação de tokens de escala calma e sua aplicação sistemática consolidam-se na **E38**) · **Respostas confirmadas:** `A1=a, G1=a, G2=a, G3=c, G4=a, G5=a, K1=a` · **Ferramentas autorizadas:** Terminal/Gradle (JDK 17), `scripts/check_design.sh`, Stitch CLI (`scratch/`), Emulador Android, Graphify · **PENDENTES bloqueantes:** 0

### Requisitos Funcionais (`RF-68`..`RF-72`) e Não-Funcionais (`RNF-29`..`RNF-30`)

| ID | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :--- | :--- | :--- |
| **RF-68** | Hierarquia Visual por Objeto de Foco Único por Aba (`A1=a`, `G4=a`) | Definir 3 níveis explícitos de peso visual (Nível 1 Protagonista, Nível 2 Apoio discreto/ghost, Nível 3 Secundário/recolhido), garantindo que cada aba direcione a atenção ao seu objeto central (Léxico: palavras/revisão; Conversa: diálogo + entrada; Escrita: folha/canvas; Plugins: ferramentas; Ajustes: básico já entregue + Avançado em foco total) e limitando a no máximo 1 CTA preenchido com `accent` por tela. | Nenhuma aba apresenta mais de 1 botão primário sólido `accent` simultâneo na mesma dobra; controles secundários usam estilo neutro/ghost sem bordas pesadas competindo com o conteúdo principal. |
| **RF-69** | TopBar Global Contextual por Aba (`G1=a`) | Tornar `LexiTopBar` contextual para que a barra de cobertura Pareto e o botão `+ Conteúdo` apareçam completos apenas onde são relevantes (Léxico), assumindo forma mínima/silenciosa ou integrada ao contexto em Conversa, Escrita, Plugins e Ajustes (e totalmente oculta no Modo Avançado em Foco Total da E37). | Barra de cobertura Pareto não ocupa espaço vertical em Conversa, Escrita, Plugins ou Ajustes; acesso a `+ Conteúdo` permanece preservado nos pontos de entrada esperados sem quebrar `testTag`s existentes. |
| **RF-70** | Escala Visual Calma com Desacoplamento Visual × Hitbox Tátil (`G2=a`, `G3=c`) | Introduzir tokens de escala visual no Design System (`LexiDesignTokens` e componentes `Lexi*`) separando a altura visual desenhada (`30–34dp` para chips/pílulas, `34–38dp` para segmentos/botões secundários, `40–44dp` para CTA primário) da área de toque acessível invisível ($\ge 48\,\text{dp}$), aplicando foco seletivo para encolher o ruído de cromo e ampliar a área útil do conteúdo principal. | Caixas visuais de chips/segmentos/botões secundários seguem a nova escala compacta enquanto a área clicável/semântica mantém $\ge 48\,\text{dp}$ (WCAG 2.2 AA). |
| **RF-71** | Barra Inferior de Abas Silenciosa (`LexiGlassBottomDock` — `G5=a`) | Refinar o `LexiGlassBottomDock` para reduzir sua altura visual e peso cromático, removendo o bloco/pílula `accentSoft` chamativo e diferenciando a aba ativa com ícone/rótulo mais nítido enquanto abas inativas permanecem discretas. | `LexiGlassBottomDock` sem bloco de fundo saturado competindo com o conteúdo; todas as 5 abas e seus `testTag`s (`tab_button_*`) preservados com alvo tátil $\ge 48\,\text{dp}$. |
| **RF-72** | Cabeçalhos Secundários Compactos nas Abas (`G3=c`, `G4=a`) | Condensar cabeçalhos empilhados que hoje consomem excesso de altura (ex.: na aba Conversa, reduzir as 2 linhas de 5 caixas de 48dp para 1 faixa fina e discreta; em Escrita e Plugins, reduzir cabeçalhos e seletores acima da área principal), devolvendo área vertical ao conteúdo central. | Redução mensurável da altura ocupada pelo cromo acima da área principal em Conversa, Escrita, Léxico e Plugins, sem remoção de funcionalidades nem de `testTag`s existentes. |
| **RNF-29** | Conformidade WCAG 2.2 AA, Design System & 6 Temas | Todas as alterações de escala e hierarquia devem usar exclusivamente tokens de `LexiDesignTokens.kt` e `theme.colors.*`, mantendo contraste $\ge 4{,}5:1$ nos 6 temas, `0` violações em `scripts/check_design.sh`, sem clipping em `412×915 dp` e `360 dp`, e preservando `lexiClarityMask()` e `@Immutable`. | `bash scripts/check_design.sh` = `0` violações; `ThemeContrastAccessibilityTest` e testes de largura `360dp` 100% verdes. |
| **RNF-30** | Sequenciamento Limpo (`E37` → `E38`) & Regressão Acumulada com ADR 0029 (`K1=a`) | Com **E37** concluída (`e37-fechada`), executar **E38** (fundação de tokens de escala calma + aplicação sistemática de foco único nas abas Léxico, Conversa, Escrita, Plugins e escala nos Ajustes) registrando decisões no `ADR 0029` e mantendo suíte Robolectric/Compose 100% verde até `e38-fechada`. | Nenhuma etapa pulada; regressão acumulada verde em `:app:testDebugUnitTest`; `ADR 0029` criado; `graphify` atualizado; evidências visuais em `412dp`/`360dp`; tag `e38-fechada`. |

### Matriz de Rastreabilidade — Hierarquia Visual & Escala Calma (E38)

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :--- |
| **RF-68** | E38 | `FocusHierarchyAndCalmScaleE38Test` + `AdvancedSettingsFocusModeE37Test` | Fechado (`e38-fechada`) |
| **RF-69** | E38 | `FocusHierarchyAndCalmScaleE38Test` + `MainActivityAndTabsEndToEndTest` | Fechado (`e38-fechada`) |
| **RF-70** | E38 | `AccessibilityAndThemesE2ETest` + `FocusHierarchyAndCalmScaleE38Test` | Fechado (`e38-fechada`) |
| **RF-71** | E38 | `MainActivityAndTabsEndToEndTest` + `LiquidGlassHarmonizationE2ETest` | Fechado (`e38-fechada`) |
| **RF-72** | E38 | `ConversaAndProviderSelectE23Test` + `FocusHierarchyAndCalmScaleE38Test` | Fechado (`e38-fechada`) |
| **RNF-29** | E38 | `bash scripts/check_design.sh` + `ThemeContrastAccessibilityTest` | Fechado (`e38-fechada`) |
| **RNF-30** | E38 | `./gradlew :app:testDebugUnitTest` + capturas visuais emulador 5 abas + `e38-fechada` | Fechado (`e38-fechada`) |

---

## Ciclo `v2.2.0` (Previsto para Etapa E39) — Redesign da Conversa: Início Limpo, Conexão com Conteúdo & Espelho Bilíngue Nativo

> **Discovery registrado em:** 27/11/2026 · **Dependência:** `e38-fechada` · **Decisões confirmadas:** `D1=b` (Tela limpa sem mensagens fakes de IA + pílula sutil de documento ativo), `D2=a` (Tom de 2 amigos entusiasmados trocando novidades com conexão imediata ao conteúdo adicionado), `D3=b` (Espelho bilíngue com texto estrangeiro + áudio 🔊 + divisor sutil + tradução em itálico com toggle de visibilidade "olho"), `D4=b` (Espelho parágrafo a parágrafo / bloco a bloco), `D5=b` (Pronúncia completa no balão + toque em palavra para áudio e dicionário), `D6=a` (Linguagem adaptativa ao CEFR/lemas do aluno) · **PENDENTES bloqueantes:** 0

### Requisitos Funcionais (`RF-73`..`RF-76`) e Não-Funcionais (`RNF-31`)

| ID | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :--- | :--- | :--- |
| **RF-73** | Início Limpo do Chat & Indicador Sutil de Documento Ativo (`D1=b`) | Remover mensagem inicial estática e fictícia de IA (`buildWelcomeMessagesForLanguage`). A tela vazia exibe apenas a área de mensagens limpa e a barra de digitação inferior com botão de microfone e entrada de texto. Se houver documento ativo carregado (`activeDocument != null`), renderizar pílula sutil acima da barra indicando o conteúdo pronto para conversa (ex: *"📄 Estudando: Capítulo 1"*). | Chat vazio não exibe mensagens de IA fabricadas; pílula de documento ativo visível apenas quando há documento ativo; microfone e campo de texto acessíveis no rodapé. |
| **RF-74** | Persona de Dois Amigos & Conexão Imediata ao Conteúdo (`D2=a`, `D6=a`) | Instruir o tutor no prompt (`ContextPackBuilder`) a atuar com persona calorosa de "dois amigos trocando novidades", saudando com espontaneidade e puxando assunto diretamente sobre uma ideia, fato intrigante ou pergunta do documento adicionado no primeiro turno. Calibrar a complexidade léxica ao nível CEFR estimado do aluno. | Resposta da IA no primeiro turno aborda ativamente o conteúdo do documento com tom amigável e natural, sem introduções robóticas ou saudações genéricas. |
| **RF-75** | Espelho Bilíngue Nativo no Balão da IA (`D3=b`, `D4=b`) | Redesenhar o balão da IA (`AiMessageBubble`) com espelho bilíngue estruturado: texto no idioma de estudo com áudio 🔊, seguido de divisor sutil e tradução em português em itálico e cor suave (`Plus Jakarta Sans`), quebrando bloco a bloco / parágrafo a parágrafo. Incluir botão/ícone sutil de "olho" para alternar a exibição da tradução (modo desafio). | Tradução em português visível abaixo do texto estrangeiro com separação sutil; botão de alternância oculta/revela o espelho; suporte a múltiplos blocos alinhados. |
| **RF-76** | Pronúncia Contínua e Exploração Léxica por Toque (`D5=b`) | Preservar botão 🔊 para reprodução contínua da resposta completa via TTS, e habilitar interação por toque em palavras do texto principal para acionar pronúncia isolada e abertura do card/modal com lema, tradução e IPA. | Toque no botão 🔊 reproduz o texto completo; toque na palavra reproduz pronúncia isolada e permite salvar no vocabulário SRS. |
| **RNF-31** | Conformidade Visual Liquid Glass, WCAG 2.2 AA & 0 Violações | Layout perfeitamente integrado aos 6 temas, alvos de toque $\ge 48\,\text{dp}$, modelos Compose `@Immutable`, preservação do mascaramento de privacidade `lexiClarityMask()` e zero violações em `scripts/check_design.sh`. | `bash scripts/check_design.sh` = `0` violações; nenhum `testTag` existente quebrado; contraste de texto $\ge 4{,}5:1$. |

### Matriz de Rastreabilidade — Etapa E39 (`e39-fechada`)

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-73** | E39 | `ConversaCleanStartAndBilingualMirrorE39Test` | Fechado (`e39-fechada`) |
| **RF-74** | E39 | `ConversaCleanStartAndBilingualMirrorE39Test` | Fechado (`e39-fechada`) |
| **RF-75** | E39 | `ConversaCleanStartAndBilingualMirrorE39Test` + `ProgressiveChatAndPalaceE2ETest` | Fechado (`e39-fechada`) |
| **RF-76** | E39 | `ConversaCleanStartAndBilingualMirrorE39Test` | Fechado (`e39-fechada`) |
| **RNF-31** | E39 | `bash scripts/check_design.sh` + suíte unitária | Fechado (`e39-fechada`) |

---

## Ciclo `v2.2.1` (Etapa E40) — Catálogo de Micro-Interações Táteis & Fluidez Percebida

> **Modo `/auto-process` aplicado em:** 28/11/2026 · **Dependência:** `e39-fechada` (`d40b701`) · **Curadoria Compose Android:** itens mobile-nativos adotados integralmente; itens desktop/web-only (hover de cursor, `Ctrl K` hints, contorno CSS de navegador e seleção em massa sem caso de uso) explicitamente descartados por YAGNI/touch no `ADR 0031`. · **PENDENTES bloqueantes:** 0

### Requisitos Funcionais (`RF-77`..`RF-80`) e Não-Funcionais (`RNF-32`)

| ID | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :--- | :--- | :--- |
| **RF-77** | Botões e Ações Contextuais Táteis | Unificar Microfone ↔ Enviar em slot único na barra da Conversa (morphing suave mantendo mesmo espaço físico); criar `LexiInlineConfirmButton` (3s auto-reset em exclusões de sessão), `LexiHoldToConfirmButton` (1,2s progresso contínuo), `LexiCopyMorphButton` (cópia + `✓` 1,5s), `LexiUndoBanner` (5s barra encolhendo) e In-Place Loading sem variação de largura em `LexiActionButton`. | Alternância `push_to_talk_button` ↔ `conversa_send_button` sem deslocar layout; `LexiInlineConfirmButton` exige 2º toque em 3s; `LexiActionButton(isLoading = true)` preserva largura original; alvos $\ge 48\,\text{dp}$. |
| **RF-78** | Campos de Texto, Chat e Áudio Fluídos | Barra de digitação elástica (auto-grow `1..5` linhas), transformação inline em gravador Waveform durante `isListening == true`, placeholder vivo com rotação a cada 4s, contador tardio apenas a partir de `75%` do teto (`450/600` na Conversa, `900/1200` na Escrita), focus dimming leve no editor de Escrita e transição suave da borda de foco. | `chat_waveform_recorder` aparece no lugar da barra durante `isListening`; `conversa_late_char_counter` oculto com texto curto e visível com `>= 450` chars; `writing_late_char_counter` visível com `>= 900` chars. |
| **RF-79** | Navegação, Scroll e Indicadores Deslizantes | Indicador físico deslizante (`animateDpAsState` + `spring`) em `LexiGlassBottomDock` e `LexiSegmentedControl`; pílula magnética de retorno (`↓`, `chat_scroll_to_bottom_pill`) quando scroll sobe na Conversa; linha fina de progresso de leitura `2.dp` (`lexico_reading_progress_bar`) + botão "Voltar ao Topo" tardio (`lexico_scroll_to_top_pill`) no Léxico; gradiente `Modifier.horizontalEdgeFade` em faixas roláveis. | Indicadores acompanham seleção/scroll sem saltos secos; todos os botões de retorno mantêm hitbox $\ge 48\,\text{dp}$. |
| **RF-80** | Animação de Listas & Pensamento Orgânico | `Modifier.animateItem()` em listas dinâmicas (Conversa, Léxico, Plugins) e `LexiBreathingStatusRow` (`chat_breathing_status`) pulsando suavemente acima do shimmer durante `isGenerating == true`. | `chat_breathing_status` exibido com ponto pulsante em `colors.accent` antes do primeiro token streaming. |
| **RNF-32** | Conformidade Liquid Glass, WCAG 2.2 AA & 0 Violações | Uso exclusivo de `theme.colors.*`, `LocalLexiTokens.current`, `LexiFonts.*`, `Modifier.lexiClarityMask()`, 6 temas dinâmicos, 0 violações em `scripts/check_design.sh`, suíte completa verde e tag `e40-fechada`. | `bash scripts/check_design.sh` = `0` violações; `:app:testDebugUnitTest` 100% verde; emulador sem crashes. |

### Matriz de Rastreabilidade — Etapa E40

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-77** | E40 | `MicroInteractionsE40Test` + `MainActivityAndTabsEndToEndTest` | Fechado (`e40-fechada`) |
| **RF-78** | E40 | `MicroInteractionsE40Test` | Fechado (`e40-fechada`) |
| **RF-79** | E40 | `MicroInteractionsE40Test` + `FocusHierarchyAndCalmScaleE38Test` | Fechado (`e40-fechada`) |
| **RF-80** | E40 | `MicroInteractionsE40Test` | Fechado (`e40-fechada`) |
| **RNF-32** | E40 | `bash scripts/check_design.sh` + suíte completa + emulador | Fechado (`e40-fechada`) |

---

## Ciclo `v2.2.2` (Etapa E41 — Fechada `e41-fechada`) — Motor de Performance Instantânea, Espelho Bilíngue Nativo & Conexão Afetuosa com Conteúdo

> **Status:** Fechada via `/auto-process` (`e41-fechada`) em 28/11/2026 sobre a base `e42-fechada` (`5817dd7`).
> **Planejamento & Execução:** [`docs/plan-e41-instant-performance-engine.md`](plan-e41-instant-performance-engine.md) · **ADR:** [`docs/adr/0032-motor-performance-instantanea-e-fidelidade-tatil.md`](adr/0032-motor-performance-instantanea-e-fidelidade-tatil.md) · **Integração:** Prefetch tátil conectado diretamente ao `HybridTtsRouter` (`ADR 0033` / `E42`). · **PENDENTES bloqueantes:** 0.

### Requisitos Funcionais (`RF-81`..`RF-86`) e Não-Funcionais (`RNF-33`)

| ID | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :--- | :--- | :--- |
| **RF-81** | Optimistic UI no FSRS & Envio de Chat | No `QuickReviewBanner` (`LexicoScreen`), ao avaliar (`Errei`, `Lembrei`, `Fácil`), avançar a fila no frame 0 (bloqueando duplo clique via `OptimisticQueueController`), despachando `reviewLemmaWithFsrs` em `Dispatchers.IO` com rollback e aviso em erro de I/O. No chat (`BaseViewModel` + `ConversaScreen`), exibir bolha otimista do usuário imediatamente antes da confirmação no Room e reconciliar por UUID único sem duplicar. | Transição de card e bolha do usuário no frame 0; bloqueio de duplo clique; rollback funcional em falha simulada; reconciliação sem duplicação no Room. |
| **RF-82** | Prefetch Tátil (`PointerEventType.Press`) + Cache L1/L2 | Criar `Modifier.intentPrefetch` em `com.example.ui.perf` (`PointerEventType.Press` em `PointerEventPass.Initial`, sem consumir o gesto) nos botões 🔊 da Conversa, Léxico e `QuickReviewBanner` para disparar `SpeechManager.prefetchAudio(text)` durante o toque inicial. Adicionar L1 RAM (`LruCache` 4 MB) em `TtsAudioCache` e L1 em `LemmaCacheManager`, movendo lookup/preparo de áudio para `Dispatchers.IO`. | `Press` dispara pré-aquecimento antes do `Release`; L1 hit retorna sem tocar disco; nenhum I/O de áudio/disco na Main Thread. |
| **RF-83** | Estado Granular, Query Leve & Trabalho Fora da Main Thread | Extrair `ChatInputBar` isolado em `ConversaScreen` (sem recompor `LazyColumn` ao digitar); isolar coleta de `WritingLabViewModel`, `streamingReply` e memoizar `savedLemmaWords` em `MainActivity`; memoizar `nicheCount`/`masteredCount` em `LexicoScreen`; debounce `200ms` em `Dispatchers.Default` no Pareto de `WritingLabViewModel.updateDraftText`; query leve `LemaDao.getLemaById` (sem JOIN) em `reviewLemmaWithFsrs`; escrita JSONL assíncrona em `Dispatchers.IO` no `AppMetricsTracker`. | Digitar no chat não recompõe a lista de mensagens; digitar na Escrita não roda Pareto na Main Thread; `reviewLemmaWithFsrs` sem JOIN; telemetria não bloqueia UI. |
| **RF-84** | Animações GPU-Only (`graphicsLayer`), Scroll Progressivo & SWR | Migrar Waveform da Conversa (`scaleY`), barra de leitura do Léxico (`scaleX` + `TransformOrigin(0f, 0.5f)`), `lexiShimmer` (`drawWithCache`) e espelho bilíngue para composição pura em GPU sem relayout por frame; adicionar `contentType` + janela progressiva (`ProgressiveWindowState`) com pré-carregamento aos 75% do scroll em `LexicoScreen`; persistir catálogo de modelos Gemini com TTL (SWR) em `BaseViewModel`. | Nenhuma animação contínua altera `width`/`height` em `dp`; rolagem de listas extensas pré-carrega próximo lote a 75%; SWR serve catálogo em 0ms no cold start. |
| **RF-85** | Espelho Bilíngue Nativo Integrado com Áudio Inline por Bloco | Na renderização de mensagens do tutor (`AiMessageTextContent`), cada bloco é composto por: texto no idioma alvo (Lora Serif) acompanhado de ícone de áudio 🔊 inline com `intentPrefetch` por toque; linha divisória sutil (`border.copy(alpha = 0.55f)`); e tradução espelhada em português logo abaixo em itálico e cor secundária (`textSecondary`). | Segue com exatidão a referência visual; cada bloco tem seu próprio áudio inline de 0ms; tradução visível por padrão sem atrito ou sobrecarga. |
| **RF-86** | Início Desimpedido & Persona Amigo com Novidades | Abertura de conversa nova/vazia é limpa, sem mensagens estáticas protocolares ("come posso aiutarla?"); ao receber a primeira mensagem do usuário, a IA responde calorosa e já puxa um gancho ou curiosidade diretamente do documento ativo (`<documento_contexto>`), como dois amigos se encontrando com novidades sobre aquela leitura. | Conversa vazia exibe apenas tela calma com input e microfone prontos; resposta do 1º turno é contextualizada e entusiasta com o conteúdo do documento importado. |
| **RNF-33** | Orçamento 60/120 FPS, Design System Liquid Glass & Zero Regressão | Alvos de toque $\ge 48\,\text{dp}$, modelos `@Immutable`, 6 temas, `Modifier.lexiClarityMask()` preservado, todos os `testTag` mantidos, 0 migrations Room, `scripts/check_design.sh` = `0` violações e suíte `:app:testDebugUnitTest` 100% verde. | `bash scripts/check_design.sh` = `0` violações; compilação Kotlin e todos os testes unitários/Robolectric anteriores e novos 100% verdes. |

### Matriz de Rastreabilidade — Etapa E41

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-81** | E41 | `InstantPerformanceEngineE41Test` (`OptimisticQueueController` + UUID reconciliation) | Fechado (`e41-fechada`) |
| **RF-82** | E41 | `InstantPerformanceEngineE41Test` (L1 RAM `TtsAudioCache`/`LemmaCacheManager` + `intentPrefetch`) | Fechado (`e41-fechada`) |
| **RF-83** | E41 | `InstantPerformanceEngineE41Test` (`getLemaById`, debounce Pareto 200ms, `AppMetricsTracker` IO) | Fechado (`e41-fechada`) |
| **RF-84** | E41 | `InstantPerformanceEngineE41Test` + `MicroInteractionsE40Test` + `FocusHierarchyAndCalmScaleE38Test` | Fechado (`e41-fechada`) |
| **RF-85** | E41 | `InstantPerformanceEngineE41Test` + `ConversaCleanStartAndBilingualMirrorE39Test` | Fechado (`e41-fechada`) |
| **RF-86** | E41 | `InstantPerformanceEngineE41Test` + `TutorTurnParserTest` | Fechado (`e41-fechada`) |
| **RNF-33** | E41 | `bash scripts/check_design.sh` + `./gradlew :app:testDebugUnitTest :app:assembleRelease` + Emulador | Fechado (`e41-fechada`) |








---

## Ciclo `v2.3.0` (Etapa E42) — Motor de Voz Híbrido Multi-Idioma (Online Multi-Provedor + Offline Piper Neural + Fallback Nativo)

> **Planejamento via `/auto-process`:** 28/11/2026 · **Base:** `e40.1-fechada` / `v2.2.0` (pulando `E41` conforme priorização do usuário) · **ADR de Referência:** [`docs/adr/0033-motor-voz-hibrido-multi-provedor-e-piper-offline.md`](adr/0033-motor-voz-hibrido-multi-provedor-e-piper-offline.md)

### Requisitos Funcionais (`RF-87`..`RF-91`) e Não-Funcionais (`RNF-34`)

| ID | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :--- | :--- | :--- |
| **RF-87** | Sanitização & Buffer de Streaming por Frase | `SpeechFormatter` remove blocos de código (` ```...``` ` → `"Bloco de código omitido."`), Markdown e LaTeX simples + `escapeXmlForSsml` contra XML Injection. `SentenceStreamBuffer` libera frases em `.`, `?`, `!`, `;` ou `\n` apenas com $\ge 25$ chars preservando abreviações (`Dr.`, `ex.`). | Blocos de código, Markdown/LaTeX higienizados; XML escapado; abreviações não quebram frases prematuramente; `flush()` emite restante. |
| **RF-88** | Cache LRU em Disco (`50 MB`) & Detecção Instantânea de Rede | `TtsDiskCache` em `cacheDir/tts_cache/` com chave SHA-256 (`provider|voiceId|speed|cleanSentence`), gravação atômica `.tmp`, atualização de `lastModified` em hits e poda LRU para `< 40 MB` ao exceder `50 MB`. `NetworkValidator` via `ConnectivityManager` (`NET_CAPABILITY_VALIDATED`) garante salto de `0 ms` para offline. | Hit atualiza timestamp LRU; poda reduz abaixo de 40 MB quando passar de 50 MB; rede inválida retorna `OfflineException` em 0 ms sem aguardar HTTP. |
| **RF-89** | Camada 1 Online Multi-Provedor & Proxy `POST /api/tts` | `OnlineTtsEngine` (OkHttp timeout 4,5s) + `server.py` `POST /api/tts` unificado suportando Google Cloud TTS (`Chirp3-HD-*` sem `ssml`/`speakingRate`/`pitch` no payload e velocidade no player; `Neural2-*` com `speakingRate`), Azure AI Speech (SSML com escape XML obrigatório) e Gemini Native TTS (`gemini-2.5-flash-preview-tts`, inclusive BYOK direto com WAV RIFF para `audio/L16`). | Contratos dos 3 provedores validados; header `X-TTS-Provider`; erro `400` para texto vazio/`> 1000` chars; zero chaves embutidas no APK. |
| **RF-90** | Camada 2 Offline Neural Piper (Sherpa-ONNX) & Camada 3 Nativa | `PiperOfflineEngine` com `SherpaOnnxReflectiveRuntime`, download via `PiperModelDownloadWorker` (`WorkManager` + progresso `0..100` + SHA-256 + `.downloading` atômico), Lazy Load, `numThreads = 2`, auto-release TTL `60s` e `onTrimMemory(TRIM_MEMORY_RUNNING_LOW)`. Fallback automático para `SystemTtsEngine` (`TextToSpeech` filtrado pelo idioma ativo e qualidade). | Download corrompido/SHA inválido é descartado sem corromper; Piper libera RAM após TTL 60s ou `onTrimMemory`; offline sem Piper cai automaticamente no `SystemTtsEngine`. |
| **RF-91** | `UnifiedAudioPlayer`, `HybridTtsRouter` & UX em Ajustes | Canal produtor/consumidor `Channel(capacity = 2)` com prefetch de até 2 frases, `MediaPlayer` (`PlaybackParams.setSpeed`) + `AudioTrack` (`RawPcm`), `AudioFocusRequest` ducking, `ACTION_AUDIO_BECOMING_NOISY` e barge-in `stopAll()` `< 100 ms`. UX limpa em `AjustesScreen` (Básico: Modo, Velocidade `0.8x–1.5x`, Piper download/remover, Testar Voz) e `AdvancedSettingsScreen` (Provedores Google/Azure/Gemini, vozes por idioma, `stylePrompt`, URL HTTPS do Proxy e limpeza de cache). | Troca dos 3 modos e 3 provedores funcional; barge-in interrompe fila e reprodução; validação HTTPS na borda; `testTag`s e alvos $\ge 48\,\text{dp}$ preservados. |
| **RNF-34** | Multi-Idioma, Segurança de Chaves, R8 & Regressão Zero | Suporte aos 7 presets (`pt-BR`, `it-IT`, `en-US`, `es-ES`, `fr-FR`, `de-DE`, `ja-JP`), `SecretCipher` no token opcional do proxy + `Modifier.lexiClarityMask()`, `0` migrations Room, `scripts/check_design.sh = 0`, auditoria do APK R8 sem chaves e `0` crashes no emulador. | `test_server_tts.py`, `check_design.sh`, `HybridTtsEngineE42Test`, suíte completa, auditoria APK release e emulador E2E 100% verdes. |

### Matriz de Rastreabilidade — Etapa E42

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-87** | E42 | `HybridTtsEngineE42Test` + `scripts/test_server_tts.py` | Fechado (`e42-fechada`) |
| **RF-88** | E42 | `HybridTtsEngineE42Test` + `SpeechManagerAudioCacheIntegrationTest` | Fechado (`e42-fechada`) |
| **RF-89** | E42 | `HybridTtsEngineE42Test` + `scripts/test_server_tts.py` | Fechado (`e42-fechada`) |
| **RF-90** | E42 | `HybridTtsEngineE42Test` + `LlmAndSpeechPipelineTest` | Fechado (`e42-fechada`) |
| **RF-91** | E42 | `HybridTtsEngineE42Test` + Emulador `Medium_Phone_API_37.0` | Fechado (`e42-fechada`) |
| **RNF-34** | E42 | `HybridTtsEngineE42Test` + Emulador | Fechado (`e42-fechada`) |

---

## Ciclo `v2.4.0` (Etapa E43) — Padrões Mestres: Controle Nativo de IA, Acessibilidade Sensorial, Resiliência & Retenção Ética

> **Planejamento via `/plan`:** 28/11/2026 · **Dependências:** `e41-fechada` (`98903eb`) + `e42-fechada` (`5817dd7`) · **ADR de Referência:** [`docs/adr/0034-padroes-mestres-ai-ux-resiliencia-acessibilidade.md`](adr/0034-padroes-mestres-ai-ux-resiliencia-acessibilidade.md) · **Plano:** [`docs/plan-e43-master-patterns-ai-ux-resilience.md`](plan-e43-master-patterns-ai-ux-resilience.md)

### Requisitos Funcionais (`RF-92`..`RF-96`) e Não-Funcionais (`RNF-35`)

| ID | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :--- | :--- | :--- |
| **RF-92** | Controle Nativo da Geração de IA (`Stop`, `Partial`, `Regenerate`, `Edit`) | `BaseViewModel` gerencia `activeGenerationJob`: `stopGeneration()` cancela coroutine + `GgufInferenceEngine.cancelGeneration()` + `SpeechManager.stopAll()` preservando resposta parcial não vazia no Room; `regenerateLastResponse()` e `editAndResubmitLastUserMessage()` atualizam o histórico de forma idempotente em `ConversaScreen`. | `Stop` interrompe streaming/GGUF/áudio e preserva texto parcial sem duplicar; `Regenerate` e `Edit & Resubmit` produzem novo turno limpo com alvos $\ge 48\,\text{dp}$. |
| **RF-93** | Transparência/Exclusão de Contexto & `ChatDraftStore` | Seletor leve em `chat_active_document_pill` permite excluir temporariamente o documento apenas do próximo turno (`excludeDocumentFromNextTurn`) com chip `chat_context_excluded_chip`; `ChatDraftStore` salva rascunho digitado no chat por `conversaId` e limpa no envio ou em `wipeAllDataSafely()`. | Turno com exclusão temporária omite `<documento_contexto>` e restaura no turno seguinte; rascunho sobrevive à troca de aba/conversa e é apagado em wipe. |
| **RF-94** | Acessibilidade Sensorial (`Reduced Motion`, `LexiHaptics`, `tnum`) | Novo módulo `com.example.ui.ux`: `ReducedMotionProvider` (`Settings.Global.ANIMATOR_DURATION_SCALE` + preferência em Ajustes) integrado a `MotionUtils.kt`/Waveform/Shimmer; `LexiHaptics` opcional por toggle; `fontFeatureSettings = "tnum"` em métricas numéricas de `LexicoScreen` e `ConversaScreen`. | Com movimento reduzido ativo, `gentlePulse` e animações contínuas permanecem estáticas; preferências respeitadas sem usar vibração como canal único. |
| **RF-95** | Resiliência & Observabilidade (`Offline Pill`, `Circuit Breaker`, `correlationId`) | `ConnectivityStatusObserver` exibe `offline_status_pill` discreto sem bloquear uso local; `LlmCircuitBreaker` por `backendId` (`3` falhas `5xx`/rede/timeout → aberto `30s` → `HALF_OPEN`, ignorando `400/401/403`); `correlationId` propagado do turno até `AppErrorReporter`/`AppMetricsTracker` e `"Ver Causa"`. | Sem rede, pílula aparece sem travar UI local; `3` falhas `5xx` abrem o circuito e sonda após cooldown recupera; `401` nunca abre o circuito; `correlationId` registrado. |
| **RF-96** | Retenção Ética (`Quiet Hours` & Retomada Gentil) | `DailyStudyReminderWorker` respeita `Quiet Hours` (`22h–07h` configurável) antes de notificar; `StudyRhythmRepository` expõe `daysSinceLastStudy` e `LexicoScreen` exibe banner dispensável `gentle_reengagement_banner` quando $\ge 3$ dias sem estudo, sem linguagem punitiva. | Worker retorna sucesso silencioso dentro de `Quiet Hours`; banner aparece apenas após $\ge 3$ dias de pausa e pode ser dispensado sem penalidade. |
| **RNF-35** | Qualidade, Design System Liquid Glass, MASVS & Zero Regressão | Alvos $\ge 48\,\text{dp}$, contraste WCAG 2.2 AA nos 6 temas, `Modifier.lexiClarityMask()` preservado em rascunhos/chat, `0` migrations Room, `0` novas dependências Gradle, `scripts/check_design.sh = 0` e suíte `:app:testDebugUnitTest` + Release R8 + Emulador verdes. | `MasterPatternsE43Test` verde; `bash scripts/check_design.sh = 0`; build Debug/Release R8 e suíte completa 100% verdes. |

### Matriz de Rastreabilidade — Etapa E43

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-92** | E43 | `MasterPatternsE43Test` + `InstantPerformanceEngineE41Test` | Fechado (`e43-fechada`) |
| **RF-93** | E43 | `MasterPatternsE43Test` + `ConversaCleanStartAndBilingualMirrorE39Test` | Fechado (`e43-fechada`) |
| **RF-94** | E43 | `MasterPatternsE43Test` + `MicroInteractionsE40Test` | Fechado (`e43-fechada`) |
| **RF-95** | E43 | `MasterPatternsE43Test` + `ApiHealthDiagnosticE32Test` + `LlmAndSpeechPipelineTest` | Fechado (`e43-fechada`) |
| **RF-96** | E43 | `MasterPatternsE43Test` + `StudyRhythmAndGoalTest` | Fechado (`e43-fechada`) |
| **RNF-35** | E43 | `MasterPatternsE43Test` + `bash scripts/check_design.sh` + `./gradlew :app:testDebugUnitTest :app:assembleDebug` (`338/338`) | Fechado (`e43-fechada`) |

---

## Ciclo `v2.4.1` (Etapa E43.1) — Blindagem de Erros E43 & Sincronização dos Plugins (`E42`/`E43`)

> **Execução via `/auto-process`:** 29/11/2026 · **Base:** `e43-fechada` (`230e0eb`)

### Requisitos Funcionais (`RF-97`..`RF-98`) e Não-Funcionais (`RNF-36`)

| ID | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :--- | :--- | :--- |
| **RF-97** | Blindagem Total de Erros no Núcleo `E43` & `BaseViewModel` | Tratar exceções com `CancellationException` + `AppErrorReporter` em `BaseViewModel` (`persistPartialInterruptedAiMessage`, `stopGeneration`, `regenerateLastResponse`, `editAndResubmitLastUserMessage`, `analyzeMessageOnDemand`, `wipeAllUserData`), `ChatDraftStore`, `UxSensoryPrefsRepository` e `ConnectivityStatusObserver` (cold-start offline real fora do Robolectric); impedir stampede `HALF_OPEN` com single-probe em `LlmCircuitBreaker` e blindar `FallbackChain` contra exceções inesperadas de backend. | `stopGeneration()` cancela o job mesmo se áudio falhar e registra `ERR-STOP-AUDIO`; `HALF_OPEN` libera 1 sonda concorrente; `ConnectivityStatusObserver` reporta `false` quando `activeNetwork == null` fora do Robolectric; `FallbackChain` avança após `RuntimeException` e contabiliza no circuit breaker. |
| **RF-98** | Sincronização dos Plugins com `E42`/`E43` | Estender `LexiCoreBridge` com `isDeviceOnlineState` e `sharedLlmManager`; exibir banner `plugin_offline_status_pill` em `ActivePluginWorkspaceModal`; atualizar plugins de IA (`GradedStorytellerWorkspace`, `SocraticCageRoleplayWorkspace`, `StorieFilosofiaWorkspace`), Flashcards (`FSRSFlashcardsWorkspace`), Conectores (`GoogleDocsConnectorWorkspace`, `AnkiNotionConnectorWorkspace`, `ObsidianVaultSyncWorkspace`) e Áudio (`LyricWordSyncWorkspace`) com `try/catch/finally`, `CancellationException`, `AppErrorReporter`, botão `Stop`, `LexiHaptics` e `LocalReducedMotion`. | Banner offline visível nos workspaces quando offline; workspaces IA usam `sharedLlmManager`, tratam falhas com `AppErrorReporter`, resetam loading no `finally` e oferecem botão `Stop` $\ge 48\,\text{dp}$; animações próprias respeitam `LocalReducedMotion`. |
| **RNF-36** | Qualidade, Regressão Zero & Rastreabilidade `E43.1` | `0` migrations Room (`v9`), `0` novas dependências Gradle, `scripts/check_design.sh = 0` violações, nova suíte `ErrorHardeningAndPluginsE43_1Test` + suíte completa `:app:testDebugUnitTest :app:assembleDebug` 100% verdes. | `ErrorHardeningAndPluginsE43_1Test` verde; `bash scripts/check_design.sh = 0`; build Debug e todos os testes unitários/Robolectric sem falhas. |

### Matriz de Rastreabilidade — Etapa E43.1

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-97** | E43.1 | `ErrorHardeningAndPluginsE43_1Test` + `MasterPatternsE43Test` + `LlmAndSpeechPipelineTest` | Fechado (consolidado em `e44-fechada`) |
| **RF-98** | E43.1 | `ErrorHardeningAndPluginsE43_1Test` + `PluginStoreE2ETest` + `ConnectorPluginsTest` | Fechado (consolidado em `e44-fechada`) |
| **RNF-36** | E43.1 | `bash scripts/check_design.sh` + `./gradlew :app:testDebugUnitTest :app:assembleDebug` | Fechado (consolidado em `e44-fechada`) |

---

## Ciclo `v2.5.0` (Etapas E44–E46) — Navegação por Drawer Estilo Gemini

> **Spec:** [`docs/specs/drawer-estilo-gemini.md`](specs/drawer-estilo-gemini.md) · **ADR:** [`docs/adr/0035-navegacao-drawer-estilo-gemini-e-historico-conversas.md`](adr/0035-navegacao-drawer-estilo-gemini-e-historico-conversas.md)

### Requisitos Funcionais (`RF-99`..`RF-105`) e Não-Funcionais (`RNF-37`..`RNF-38`) — Fase 1 (`E44`)

| ID | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :--- | :--- | :--- |
| **RF-99** | Migration Room `9 → 10` (Histórico Rico) | Adicionar `isPinned: Boolean = false`, `titleSource: String = "DEFAULT"` (`DEFAULT`/`AUTO`/`USER`) e índice `(isPinned, atualizadaEm)` em `conversas` via `MIGRATION_9_10` aditiva. | `DrawerHistoryE44Test` valida migração 9→10 preservando conversas e mensagens existentes com defaults corretos. |
| **RF-100** | Ordenação, Renomeação e Fixação sem Reordenar Data | `getAllConversasFlow` ordena por `isPinned DESC, atualizadaEm DESC` mantendo `'' AS resumo`; `renameConversa` (marca `USER`) e `setPinned` não alteram `atualizadaEm`. | Testes DAO/Repository comprovam `isPinned` primeiro e `atualizadaEm` inalterado após rename e pin. |
| **RF-101** | Busca Local com Escape SQL e Debounce `250 ms` | `searchConversaIds` busca em `conversas.titulo` e `mensagens.texto` escapando `%`, `_` e `\`, exposto no `BaseViewModel` com debounce de `250 ms`. | Consulta com `%` ou `_` literais não casa curingas; resultados substituem a lista e exibem estado vazio compacto quando vazio. |
| **RF-102** | Reuso da Conversa Livre Vazia (`startNewFreeConversa`) | Se a conversa ativa tiver `mode` `FREE`/`FREE_CHAT` e `0` mensagens, navegar para aba 1 sem duplicar; caso contrário criar nova conversa livre. | Acionar "Nova conversa" em conversa vazia reutiliza o mesmo ID; com mensagens cria nova sessão. |
| **RF-103** | Título Automático Assíncrono Pós-1ª Resposta IA | Após 1ª resposta da IA em conversa livre com `titleSource == DEFAULT`, gerar título ≤ 5 palavras no idioma da UI via `scope.launch` (heurística local no `NATIVE`; `generateConversationTitle` na nuvem) sem nunca sobrescrever `USER`. | Heurística e sanitização produzem ≤ 5 palavras; `updateAutoTitleIfDefault` ignora `USER`; falha de rede não quebra o turno. |
| **RF-104** | `LexiNavigationDrawer` Responsivo, Filtros & Ações de Histórico | Drawer modal `< 840dp` e permanente colapsável `>= 840dp` (`280dp`, persistido); header com busca/recolher, `Nova conversa`, `Léxico`, `Escrita`, `Conversas` (funil Fixadas/Com documento/Idioma + chips + subseções Fixadas/Recentes + menu `⋮` Renomear/Fixar/Excluir) e `Ajustes` fixo no rodapé. | `DrawerUiE44Test` valida `412dp`, `360dp`, `tablet`, filtros, renomeação em `LexiGlassModalContainer`, pin e confirmação de exclusão. |
| **RF-105** | Integração Shell (`MainActivity`, `LexiTopBar`, `ConversaScreen`) | Hambúrguer (`chat_sessions_button`) na `LexiTopBar`, `gesturesEnabled` protegido na aba Escrita, `BackHandler` fecha drawer antes do estado interno, ocultação em `hideAppChrome` e remoção de `chat_sessions_modal` de `ConversaScreen`. | Navegação completa via hambúrguer/swipe/drawer mantendo `LexiGlassBottomDock` funcional na Fase 1 e regressão acumulada verde. |
| **RNF-37** | Conformidade Visual, 6 Temas, Alvos ≥ `48dp` & I18n | Uso estrito de `theme.colors.*`, `LocalLexiTokens.current`, `LexiFonts.*`, `bouncingClickable`, `I18n` (PT/IT), zero literais de cor/fonte e validação visual em `412dp`/`360dp`/tablet claro e escuro. | `bash scripts/check_design.sh` = `0` violações e capturas inspecionadas sem sobreposições. |
| **RNF-38** | Privacidade & Segurança STRIDE (`E44`) | `Modifier.lexiClarityMask()` em busca e diálogo de renomear; queries parametrizadas com `ESCAPE '\'`; sanitização do auto-título LLM. | Revisão STRIDE em `docs/threat-model.md` e testes de escape SQL passando. |

### Matriz de Rastreabilidade — Etapa E44 (Fase 1)

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-99..RF-103** | E44 | `DrawerHistoryE44Test` | Fechado (`e44-fechada`) |
| **RF-104..RF-105** | E44 | `DrawerUiPhoneE44Test` + `DrawerUiCompact360E44Test` + `DrawerUiTabletE44Test` + `MainActivityAndTabsEndToEndTest` + `FocusHierarchyAndCalmScaleE38Test` + `MainActivityAdvancedFocusModeE37Test` + `MainActivityRealWorldJourneyE2ETest` | Fechado (`e44-fechada`) |
| **RNF-37..RNF-38** | E44 | `bash scripts/check_design.sh` (`0` violações) + `testDebugUnitTest` + 6 capturas visuais (`412dp`/`360dp`/tablet, claro/escuro) | Fechado (`e44-fechada`) |

---

## Ciclo `v2.5.1` (Etapa E47) — Harmonização Visual, Micro-Interações & Motor de Performance nos 13 Workspaces de Plugins

> **Base:** `e44-fechada` (`ad612f4`, Room `v10`) · **ADR:** [`docs/adr/0036-harmonizacao-visual-ux-performance-workspaces-plugins.md`](adr/0036-harmonizacao-visual-ux-performance-workspaces-plugins.md) · **Plano:** [`docs/plan-e47-plugins-visual-ux-perf.md`](plan-e47-plugins-visual-ux-perf.md) · **Decisões `/auto-process`:** `A1=a, G1=a, G2=a, G3=a, H1=a, H2=a` ⭐

### Requisitos Funcionais (`RF-106`..`RF-110`) e Não-Funcionais (`RNF-39`)

| ID | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :--- | :--- | :--- |
| **RF-106** | Botões Editoriais `LexiActionButton`, `ActionEmphasis` & Escala Calma (`ADR 0029`) | Migrar os `42` botões Material 3 crus nos 13 workspaces para `LexiActionButton` com `1` `ActionEmphasis.PRIMARY` por tela/modal e `SECONDARY`/`GHOST` nas ações de apoio; garantir `LocalLexiTokens.current` nos 13 arquivos e aplicar `visualChipHeight`/`visualSecondaryControlHeight` mantendo hitbox `>= 48.dp`. | Auditoria estática mostra `0` ocorrências de `Button`/`OutlinedButton`/`TextButton` crus nos 13 arquivos e `13/13` com `LocalLexiTokens.current`; alvos `>= 48.dp`. |
| **RF-107** | Tipografia `MaterialTheme.typography.*` & Números Tabulares (`tnum`) | Migrar cabeçalhos, subtítulos, rótulos e badges dos 13 workspaces para `MaterialTheme.typography.*` (`Lora`/`Plus Jakarta Sans`/`JetBrains Mono`) e aplicar `fontFeatureSettings = "tnum"` em timers, XP, contadores e scores, preservando o conforto de leitura editorial em textos/cartões. | Títulos, labels e métricas dos workspaces usam `MaterialTheme.typography.*` com `tnum` nos contadores numéricos sem quebra de leitura. |
| **RF-108** | Micro-Interações Táteis nos Workspaces (`ADR 0031`) | Aplicar `Modifier.horizontalEdgeFade` antes de `.horizontalScroll(...)` nas barras horizontais de chips; `LexiCopyMorphButton` em cópia/exportação nos conectores (`AnkiNotion`, `ObsidianVault`, `GoogleDocs`); `LexiInlineConfirmButton` na exclusão customizada (`storie_delete_custom_button`); e `LexiBreathingStatusRow` em geração IA/sync, respeitando `LocalReducedMotion`. | `PluginsVisualUxPerfE47Test` comprova expansão/confirmação em 2 toques no `storie_delete_custom_button`, `LexiCopyMorphButton` funcional e renderização limpa com `reducedMotion = true`. |
| **RF-109** | Motor de Performance (`ADR 0032`) & `@Immutable` nos Plugins | Estender `LexiCoreBridge` com `onPrefetchAudio` e `onReviewLemmaOptimistic` (conectados em `MainActivity`); aplicar `Modifier.intentPrefetch` nos botões de áudio/🔊 dos 9 workspaces com TTS; integrar `OptimisticQueueController` na fila de revisão do `FSRSFlashcardsWorkspace`; anotar `ObsidianSyncResult` e structs locais de `StorieFilosofiaWorkspace` com `@Immutable`. | `intentPrefetch` dispara `onPrefetchAudio` no evento `Press`; FSRS avança otimisticamente, bloqueia duplo clique em voo e faz rollback limpo em falha. |
| **RF-110** | Paridade `tnum` e Tokens em `PluginStoreScreen.kt` | Aplicar `fontFeatureSettings = "tnum"` nos contadores de plugins ativos/total em `PluginStoreScreen.kt` mantendo 100% dos `testTag`s. | `PluginStoreE2ETest` e auditoria visual verdes sem regressão. |
| **RNF-39** | Qualidade, WCAG 2.2 AA, Segurança & Regressão Zero (`E47`) | 100% dos `testTag`s preservados, `0` novas migrations Room (`v10`), `0` novas dependências Gradle, `https://` e `Modifier.lexiClarityMask()` preservados, `scripts/check_design.sh = 0`, `PluginsVisualUxPerfE47Test` + suíte `:app:testDebugUnitTest` + `:app:assembleRelease` R8 (`APK_SECRET_HITS=0`) + emulador `Medium_Phone_API_37.0`. | Tudo 100% verde pós-última edição sem alterações de lógica de negócio. |

### Matriz de Rastreabilidade — Etapa E47

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :--- |
| **RF-106** | E47 | `PluginsVisualUxPerfE47Test` + auditoria estática + `AllTwelvePluginsEndToEndTest` | Fechado (`e47-fechada`) |
| **RF-107** | E47 | `PluginsVisualUxPerfE47Test` + validação visual no emulador `Medium_Phone_API_37.0` | Fechado (`e47-fechada`) |
| **RF-108** | E47 | `PluginsVisualUxPerfE47Test` + `MicroInteractionsE40Test` | Fechado (`e47-fechada`) |
| **RF-109** | E47 | `PluginsVisualUxPerfE47Test` + `StabilizationI07Test` + `InstantPerformanceEngineE41Test` | Fechado (`e47-fechada`) |
| **RF-110** | E47 | `PluginStoreE2ETest` + `PluginsVisualUxPerfE47Test` | Fechado (`e47-fechada`) |
| **RNF-39** | E47 | `bash scripts/check_design.sh` + `:app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` (`APK_SECRET_HITS=0`) + emulador | Fechado (`e47-fechada`) |

---

## Ciclo `v2.5.0` (Etapa E45 — Fase 2) — Seção "Plugins" no Drawer & Isolamento `BUR-13`

> **Base:** `e47-fechada` (`634cc05`) · **Spec:** [`docs/specs/drawer-estilo-gemini.md`](specs/drawer-estilo-gemini.md)

### Requisitos Funcionais (`RF-111`..`RF-112`) e Não-Funcionais (`RNF-40`)

| ID | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :--- | :--- | :--- |
| **RF-111** | Seção `"Plugins"` no `LexiNavigationDrawerContent` | Exibir seção `"Plugins"` entre `Escrita` e `Conversas` com os plugins instalados (`isPinnedToTopBar` primeiro, máx. `5`, `key = drawer_plugin_${it.id}`), usando `iconForPlugin(id)` e `plugin.title(lang)`, abrindo o workspace ao clicar + item `"Ver todos (N)"` ou `"Explorar plugins"` (quando `0` instalados) mantendo tag `drawer_tab_plugins`/`tab_button_plugins`. | `DrawerPluginsE45Test` valida casos com `0` e `7` plugins, ordenação por pin, limite `5` e alvos `>= 48.dp`. |
| **RF-112** | Isolamento Robolectric (`BUR-13`) & Saneamento `docs/05-buracos.md` | Configurar `forkEvery = 8L` e `maxParallelForks = 1` em `android.testOptions.unitTests.all` (`app/build.gradle.kts`) e reconciliar `BUR-09`, `BUR-10`, `BUR-12` e `BUR-13` em `docs/05-buracos.md`. | `DrawerPluginsE45Test` + `DrawerUi*E44Test` verdes e `BUR-13` fechado. |
| **RNF-40** | Design System, I18n & Regressão Zero (`E45`) | Novas strings via `I18n` (PT/IT), `theme.colors.*`, `LocalLexiTokens.current`, `LexiFonts.*`, `scripts/check_design.sh = 0` e alvos `>= 48.dp`. | `bash scripts/check_design.sh` = `0` violações e suítes Drawer verdes. |

### Matriz de Rastreabilidade — Etapa E45 (Fase 2)

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-111** | E45 | `DrawerPluginsE45Test` + `DrawerUiPhoneE44Test` + `DrawerUiTabletE44Test` | Fechado (`e45-fechada`) |
| **RF-112** | E45 | `app/build.gradle.kts` (`forkEvery = 8L`) + `docs/05-buracos.md` + `testDebugUnitTest` | Fechado (`e45-fechada`) |
| **RNF-40** | E45 | `bash scripts/check_design.sh` + `DrawerPluginsE45Test` + `DrawerHistoryE44Test` | Fechado (`e45-fechada`) |

---

## Ciclo `v2.5.0` (Etapa E46 — Fase 3) — `LexiProviderSelector` na TopBar, `+` na `ChatInputBar`, Vazio Editorial & `NAV_STYLE = DRAWER`

> **Base:** `e45-fechada` (`dba490b`) · **Spec:** [`docs/specs/drawer-estilo-gemini.md`](specs/drawer-estilo-gemini.md)

### Requisitos Funcionais (`RF-113`..`RF-116`) e Não-Funcionais (`RNF-41`)

| ID | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :--- | :--- | :--- |
| **RF-113** | `LexiProviderSelector` & Nova Conversa na `LexiTopBar` (`Conversa`) | Mover seletor de provedor (`chat_ai_status_chip`) para `LexiTopBar` (`TopBarMode.COMPACT` via `compactTrailingContent`), suportando Gemini + submenu de modelos, Custom, Ollama, Offline e link para Ajustes, bloqueado durante `isGenerating`, mais botão `top_bar_new_chat_button` (`>= 48.dp`); remover chip redundante de `ConversaScreen`. | `DrawerPhase3E46Test` valida troca de provedores/modelos, bloqueio durante geração, abertura de Ajustes e botão nova conversa `>= 48.dp`. |
| **RF-114** | `ChatInputBar` com Botão `+` (`chat_attach_button`) em `>= 360.dp` | Inserir botão `+` (`48x48dp`, `chat_attach_button`) à esquerda de `conversa_text_input` para abrir `AddContentSheetDialog`, garantindo largura mínima do campo `>= 140.dp` em telas `360.dp`. | `DrawerPhase3E46Test` comprova `chat_attach_button >= 48.dp`, campo `>= 140.dp` em `360.dp` e disparo de `onOpenAddContent`. |
| **RF-115** | Estado Vazio Editorial Centralizado | Quando `messages.isEmpty() && !isGenerating && chatTurnError == null`, exibir `Icon(AutoStories)` + saudação em `LexiFonts.Reading` via `I18n` (`chat_empty_editorial_greeting`) sem card nem botão fake. | `DrawerPhase3E46Test` e `ConversaCleanStartAndBilingualMirrorE39Test` verdes sem regressão. |
| **RF-116** | Cutover `NAV_STYLE = DRAWER` com Toggle em Ajustes | Definir `NavStyle.DRAWER` como padrão (ocultando `LexiGlassBottomDock` sem removê-lo e promovendo `tab_button_*` canônicos no Drawer) com alternância em Ajustes (`nav_style_drawer_btn`/`nav_style_dock_btn`). | `DrawerPhase3MainActivityE46Test` valida ocultação padrão do Dock e alternância reversível `DRAWER ↔ DOCK`. |
| **RNF-41** | Qualidade, Regressão Completa & Design Guard (`E46`) | `scripts/check_design.sh = 0` e suíte completa `:app:testDebugUnitTest` (`forkEvery = 8L`) com `0` falhas. | Tudo 100% verde pós-última edição. |

### Matriz de Rastreabilidade — Etapa E46 (Fase 3)

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-113..RF-116** | E46 | `DrawerPhase3E46Test` + `DrawerPhase3MainActivityE46Test` + `FocusHierarchyAndCalmScaleE38Test` + `AdvancedSettingsFocusModeE37Test` + `MainActivityAndTabsEndToEndTest` | Fechado (`e46-fechada`) |
| **RNF-41** | E46 | `bash scripts/check_design.sh` + `./gradlew --no-daemon :app:testDebugUnitTest` | Fechado (`e46-fechada`) |

---

## Ciclo `v2.5.2` (Etapa E48) — Barra de Digitação Estilo Antigravity IDE (2 Andares)

> **Modo `/auto-process`:** 29/11/2026 · **Base:** `7cbc4cf` (`v2.5.0` + higiene) · **ADR:** [`docs/adr/0037-composer-estilo-antigravity-dois-andares.md`](adr/0037-composer-estilo-antigravity-dois-andares.md) · **Decisões adotadas:** `PENDENTE-E48-01 = Opção A ⭐` (`LexiProviderSelector` embutido no composer + TopBar limpa), `PENDENTE-E48-02 = Opção A ⭐` (Microfone + botão circular principal Hands-Free/Enviar/Parar), `PENDENTE-E48-03 = Opção A ⭐` (sem `@` ou `/` nesta etapa), `PENDENTE-E48-04 = Opção A ⭐` (`ChatInputBar` + `LexiGlassInputBar` + `docs/design-system.md`). · **PENDENTES bloqueantes:** 0.

### Requisitos Funcionais (`RF-117`..`RF-119`) e Não-Funcionais (`RNF-42`)

| ID | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :--- | :--- | :--- |
| **RF-117** | Composer Editorial de Contorno Duplo em 2 Andares | Redesenhar `ChatInputBar` (`ConversaScreen.kt`) e `LexiGlassInputBar` (`LexiDesignComponents.kt`) com cartão único arredondado (`tokens.radiusModal`) de contorno duplo sutil: Andar 1 superior 100% largura (`BasicTextField` `conversa_text_input` 1–5 linhas, placeholder vivo, `Modifier.lexiClarityMask()`); Andar 2 inferior com `+` (`chat_attach_button`), seletor de IA à esquerda e controles de voz/envio à direita; `chat_waveform_recorder` mantido dentro do mesmo cartão durante `isListening`. | `AntigravityComposerE48Test` valida `chat_composer_container`, largura útil de `conversa_text_input >= 260.dp` em `360.dp` e `LexiGlassInputBar` retrocompatível. |
| **RF-118** | `LexiProviderSelector` Embutido (`composerMode = true`) & TopBar Limpa | Adicionar `resolveAiModelShortName(config)` e parâmetro opcional `composerMode: Boolean = false` em `LexiProviderSelector` para renderização inline limpa (`ponto + provedor + modelo curto + ⌄`, `chat_ai_status_chip`, hitbox `>= 48.dp`, desabilitado em `isGenerating`). Mover `LexiProviderSelector` da `LexiTopBar` da Conversa para o Andar 2 do `ChatInputBar`, deixando na TopBar apenas hambúrguer, título e `top_bar_new_chat_button`. | `AntigravityComposerE48Test` valida `resolveAiModelShortName` nos 4 provedores e troca/bloqueio no composer; `DrawerPhase3MainActivityE46Test` passa sem regressão. |
| **RF-119** | Ergonomia de Voz e Envio na Direita do Composer | Com texto vazio: exibir botão Microfone (`push_to_talk_button >= 48.dp`) + botão circular principal Hands-Free (`hands_free_toggle_button >= 48.dp`, `gentlePulse` quando ativo, ícone `GraphicEq`). Ao digitar texto: morphing de Microfone+Hands-Free para botão circular Enviar (`conversa_send_button >= 48.dp`, `ArrowUpward`). Durante geração ativa (`isGenerating`): exibir `chat_stop_generation_button` circular (`>= 48.dp`). | `AntigravityComposerE48Test`, `MicroInteractionsE40Test` e `MasterPatternsE43Test` aprovam todos os fluxos e alvos táteis `>= 48.dp`. |
| **RNF-42** | Conformidade Atelier Editorial, 6 Temas, 0 Violações & Capturas | Uso exclusivo de `theme.colors.*`, `LocalLexiTokens.current` e `LexiFonts.*`, `Modifier.lexiClarityMask()` preservado, 0 violações em `scripts/check_design.sh`, suíte Robolectric/Compose verde e inspeção visual em `412dp` claro/escuro e `360dp` escuro. | `bash scripts/check_design.sh = 0`, bateria Robolectric 100% verde e 3 PNGs validados sem sobreposições. |

### Matriz de Rastreabilidade — Etapa E48

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-117** | E48 | `AntigravityComposerE48Test` + `DrawerPhase3E46Test` + `ConversaCleanStartAndBilingualMirrorE39Test` | Fechado (`e48-fechada`) |
| **RF-118** | E48 | `AntigravityComposerE48Test` + `DrawerPhase3E46Test` + `DrawerPhase3MainActivityE46Test` | Fechado (`e48-fechada`) |
| **RF-119** | E48 | `AntigravityComposerE48Test` + `MicroInteractionsE40Test` + `MasterPatternsE43Test` + `MainActivityAndTabsEndToEndTest` | Fechado (`e48-fechada`) |
| **RNF-42** | E48 | `bash scripts/check_design.sh` (`0`) + `9` suítes (`39/39`) + capturas `412dp`/`360dp` | Fechado (`e48-fechada`) |

## Ciclo `v2.6.0` (Etapas E49, E50 e E51) — Configurações em Categorias, Idiomas Expandidos/Customizados, Cards & Verbos e Tetris de Vocabulário "Game Boy"

> **Descoberta via `/discover` + `/grill-me` aprovada em:** 01/12/2026 · **Base:** `0e0eb89` (`e48-fechada`, Room `v10`, `scripts/check_design.sh = 0`) · **PENDENTES bloqueantes:** 0.

### Decisões Consolidadas na Entrevista (`01/12/2026`)
1. **Sequência em 3 ondas (`E49 → E50 → E51`):** `E49` (Configurações em Categorias + Modo de Escrita + Idiomas) → `E50` (Cards Enriquecidos + Conjugação de Verbos) → `E51` (Tetris de Vocabulário "Game Boy").
2. **Aba Escrita (`WritingLabScreen`):** exibe exclusivamente o modo configurado em `Configurações > Prática` (padrão inicial `TYPED`, alternável para `HANDWRITING`), sem seletor de modo dentro da aba Escrita.
3. **Configurações estilo Android (`AjustesScreen`):** tela principal com lista limpa de categorias (**Prática**, **Idiomas**, **Aparência**, **Voz & Áudio**, **Inteligência Artificial**, **Dados**) + área **Avançado** recolhida/separada.
4. **Idiomas (11 nativos + perfil dinâmico híbrido):** suporte pronto de fábrica para **Inglês, Italiano, Russo, Chinês (Mandarim), Norueguês, Alemão, Tailandês**, Espanhol, Francês, Japonês e Português, mais cadastro dinâmico por BCP-47 (destravando ML Kit Digital Ink e TTS) com geração assistida por IA/edição manual de instruções pedagógicas.
5. **Cards & Verbos (`E50`):** enriquecimento sob demanda via IA com cache permanente no Room (conceito bilíngue, pronúncia/IPA/pinyin/transliteração, significado, exemplo e tabela de conjugação indicando a qual conjugação a palavra pertence).
6. **Tetris "Game Boy" (`E51`):** botão no topo da Conversa (desligado por padrão); telinha no topo em 3 tamanhos (`Pequeno`, `Médio`, `Grande`) + modo opcional `Fundo Translúcido`, preservando `>= 1` resposta da IA + `>= 1` mensagem do usuário nítidas embaixo com fade vertical ao subir e rolagem livre; tocar na peça abre o Card `E50` com botão de prática; grade padrão `8×8` (`16` palavras, configurável `8×6`/`8×8`/`8×12` em `Aparência`), degradê `cinza → azul → verde cheio` (`12` usos), uso no Chat (texto/voz, máx. `+1` por turno por palavra) + Escrita + FSRS somam `+1` direto no `Lema`, níveis infinitos com anti-desperdício fora do tabuleiro, eliminação de linha + gravidade (peça partida mantém palavra), sugestão de próxima palavra e esmaecimento visual opcional (desligado por padrão).

### Requisitos Funcionais (`RF-120`..`RF-132`) e Não-Funcionais (`RNF-43`..`RNF-45`)

| ID | Etapa | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :---: | :--- | :--- | :--- |
| **RF-120** | E49 | Configurações em Categorias Estilo Android | Lista raiz com categorias clicáveis (**Prática**, **Idiomas**, **Aparência**, **Voz & Áudio**, **Inteligência Artificial**, **Dados**) + seção **Avançado** separada/recolhida. | Cada categoria abre subtela dedicada com `BackHandler` e alvos `>= 48.dp`. |
| **RF-121** | E49 | Modo Exclusivo de Escrita via `Configurações > Prática` | Preferência persistida (`TYPED` padrão inicial / `HANDWRITING`); `WritingLabScreen` exibe exclusivamente o modo escolhido. | Controles internos de troca de modo removidos de `WritingLabScreen`; troca reflete apenas via `Configurações > Prática`. |
| **RF-122** | E49 | Catálogo Expandido (11 Idiomas) + Gerenciador `Meus Idiomas` | Presets nativos com BCP-47/OCR/TTS/tokenização para `IT, EN, RU, ZH, NB, DE, TH, ES, FR, JA, PT`; adicionar/selecionar idioma ativo/remover com confirmação. | Os 11 idiomas selecionáveis com mapeamento válido de OCR, TTS e idioma ativo na sessão. |
| **RF-123** | E49 | Perfil Dinâmico Híbrido para Idiomas Customizados | Cadastro de qualquer idioma extra via BCP-47 (destravando ML Kit Digital Ink e TTS dinamicamente) + geração assistida por IA ou edição manual de instruções pedagógicas persistidas localmente. | Novo idioma customizado persiste localmente, alimenta prompt do tutor e ativa OCR/TTS por BCP-47. |
| **RF-124** | E50 | Card de Palavra Enriquecido (Bilíngue + Pronúncia + Significado) | Exibe conceito no idioma nativo e estudado, tradução, significado, exemplo, pronúncia (IPA/pinyin/transliteração) e áudio TTS. | Renderiza todos os campos e funciona offline após o primeiro cache. |
| **RF-125** | E50 | Tabela de Conjugação Verbal com Destaque da Forma | Para verbos (ou tempos/aspectos conforme idioma), gera e exibe tabela estruturada destacando exatamente a conjugação/pessoa/tempo/grupo da palavra. | Formas verbais exibem tabela estruturada e destacam a flexão referente ao lema. |
| **RF-126** | E50 | Cache Local Permanente de Enriquecimento (Room Aditivo) | Enriquecimento sob demanda via IA salvo em tabela/colunas aditivas Room com fallback offline e `AppErrorReporter`. | Dados enriquecidos sobrevivem ao reinício sem nova chamada de IA. |
| **RF-127** | E51 | Gerador de Tabuleiro Tetris sem Buracos & Níveis Infinitos | Backtracking preenchendo grade `8×6`, `8×8` (padrão) ou `8×12` sem buracos; 1 tetrominó = 1 palavra; níveis infinitos (`1, 2, 3…`) consumindo palavras novas do idioma ativo (+ fallback essenciais). | Nenhuma célula vazia inicial; completar o tabuleiro gera o nível seguinte com próximo lote de palavras. |
| **RF-128** | E51 | Progresso Persistente na Palavra (`0..12`), Degradê & Anti-Desperdício | Cor derivada (`cinza → azul → verde cheio` em `12` usos); Chat (texto/voz) + Escrita + FSRS somam `+1` direto no `Lema`; palavras fora do tabuleiro atual acumulam usos para níveis futuros. | Uso fora do tabuleiro atual persiste no `Lema` e entra já parcialmente aceso/dominado em níveis posteriores. |
| **RF-129** | E51 | Eliminação de Linha, Gravidade por Coluna & Peça Partida | Linha com todas as células em `12/12` anima e é eliminada; células acima descem por coluna preservando vínculo peça→palavra mesmo quando partida. | Linha completa desaparece, blocos superiores caem por coluna mantendo ID/palavra originais. |
| **RF-130** | E51 | Telinha "Game Boy" no Topo da Conversa + Fade Vertical | Botão no topo da Conversa (desligado por padrão); 3 tamanhos (`Pequeno`/`Médio`/`Grande`) + modo opcional `Fundo Translúcido`; mantém `>= 1` resposta IA + `>= 1` msg usuário nítidas embaixo com fade vertical suave ao subir e rolagem livre; tocar na peça abre Card `E50`. | Desligado mantém chat normal; ligado exibe Game Boy com redimensionamento, fade e abertura do Card ao tocar na peça. |
| **RF-131** | E51 | Sugestão Inteligente de Próxima Palavra & Esmaecimento Opcional | Destaca a palavra que deixa mais linhas perto de completar; toggle opcional de esmaecimento visual (desligado por padrão) em Configurações. | Sugestão aponta peça mais vantajosa e esmaecimento só reduz força visual quando habilitado (sem restaurar linhas eliminadas). |
| **RF-132** | E51 | Preferências Visuais do Tetris em `Configurações > Aparência` | Escolha de cor de fundo do Tetris (preto/cinza escuro ou tema) e tamanho do tabuleiro (`8×6` / `8×8` / `8×12`). | Alterações em Aparência refletem imediatamente no tabuleiro da Conversa. |
| **RNF-43** | E49 | Qualidade, Acessibilidade & Design Guard (`E49`) | `scripts/check_design.sh = 0`, 6 temas, `>= 48.dp`, `Modifier.lexiClarityMask()`, `AppErrorReporter`, testes Robolectric verdes. | Build, lint de design e suíte `SettingsCategoriesAndLanguagesE49Test` 100% verdes. |
| **RNF-44** | E50 | Qualidade, Migration Aditiva & Offline (`E50`) | Migration Room estritamente aditiva, zero perda de dados prévios, fallback offline seguro, `scripts/check_design.sh = 0`. | `WordCardsAndVerbConjugationE50Test` + teste de migração Room 100% verdes. |
| **RNF-45** | E51 | Qualidade, Performance 60/120fps & `LocalReducedMotion` (`E51`) | Modelos `@Immutable` no tabuleiro, respeito a `LocalReducedMotion` (desativa pulso/animação de linha), `scripts/check_design.sh = 0`. | `VocabTetrisEngineE51Test` + `VocabTetrisChatGameBoyUiE51Test` + validação visual 100% verdes. |

### Matriz de Rastreabilidade Inicial — Etapas E49–E51

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-120..RF-123, RNF-43** | E49 | `SettingsCategoriesAndLanguagesE49Test` + `OfflineDigitalInkOcrE24Test` + `AdvancedSettingsFocusModeE37Test` + `check_design.sh` | Fechado (`e49-fechada`) |
| **RF-124..RF-126, RNF-44** | E50 | `WordCardsAndVerbConjugationE50Test` + `DocumentArchitectureAndMigrationI02Test` + `check_design.sh` | Fechado (`e50-fechada`) |
| **RF-127..RF-132, RNF-45** | E51 | `VocabTetrisEngineE51Test` + `VocabTetrisChatGameBoyUiE51Test` + `check_design.sh` | Fechado (`e51-fechada`) |

---

## Ciclo `v2.7.0` (Etapa E52) — Ponte de Estudo em LLM Externa (Prompt Dinâmico + Importador JSON `lexicage_sync_v1`)

> **Descoberta via `/discover` (modo `/auto-process`, opções recomendadas `A1..K1 = a`) em:** 01/12/2026 · **Base:** `ad84aa1` (`e51-fechada`, Room `v12`) · **Contrato:** [`docs/contratos/lexicage-sync-v1.md`](contratos/lexicage-sync-v1.md) · **ADR:** [`docs/adr/0042-ponte-estudo-llm-externa-prompt-e-json-sync-v1.md`](adr/0042-ponte-estudo-llm-externa-prompt-e-json-sync-v1.md) · **PENDENTES bloqueantes:** 0.

### Decisões Consolidadas (`A1..K1 = a`)
1. **A1 (Posição):** Etapa **`E52`** aberta após `e51-fechada`, preservando Room `v12` (`0` migrations).
2. **C1 (Escopo JSON `lexicage_sync_v1`):** Completo — palavras novas/revisadas (FSRS + `+1` prática Tetris), `UsoPalavra`, `ErroGramatica`, sessão/resumo (`Conversa`) e atividade no `StudyRhythmRepository`.
3. **C2 (Prompt):** Dinâmico por idioma ativo com checkboxes opcionais (meta diária, difíceis/vencidas, top 5 erros recorrentes, tema opcional) e gatilho `/exportar`.
4. **C3 (Merge):** Conservador — preenche tradução só se vazia, soma `+1` prática, aplica FSRS e nunca rebaixa `MASTERED` (`retentionState >= 3`).
5. **C4 (Validação):** Pré-visualização revisável (*dry-run* com contagens e checkboxes por item antes de oficializar).
6. **E1 (Privacidade & Idempotência):** Nunca expõe chaves de API ou histórico completo (aplica `SensitiveDataRedactor`); deduplica por `sessionKey`/SHA-256.
7. **G1 (UX):** Acesso em `+ Conteúdo` (`AddContentSheetDialog`) e em `Configurações > Dados` (`DataSettingsSummaryCard`).

### Requisitos Funcionais (`RF-133`..`RF-136`) e Não-Funcionais (`RNF-46`)

| ID | Etapa | Nome do Requisito | Descrição | Critério de Aceite |
| :--- | :---: | :--- | :--- | :--- |
| **RF-133** | E52 | Gerador Dinâmico de Prompt para LLM Externa | Monta prompt com idioma ativo, meta do dia, palavras difíceis/vencidas e top 5 erros recorrentes (com toggles opcionais e tema), instruindo a LLM a emitir JSON `lexicage_sync_v1` ao receber `/exportar`, sem vazar API keys ou histórico completo. | Prompt inclui apenas itens habilitados, gatilho `/exportar`, schema `lexicage_sync_v1` e passa por `SensitiveDataRedactor`. |
| **RF-134** | E52 | Parser Tolerante & Validação na Borda (`lexicage_sync_v1`) | Extrai JSON puro ou cercado por texto/Markdown (` ```json `), remove *trailing commas*, sanitiza HTML/controles, valida limites (`<= 256 KB`, `<= 100` palavras, `<= 50` erros) e normaliza idioma/datas. | Aceita resposta real de LLM com texto/cercas e rejeita payload vazio, gigante ou schema inválido com erro claro. |
| **RF-135** | E52 | Pré-visualização (*Dry-Run*), Merge Conservador & Idempotência | Exibe resumo e checkboxes antes de gravar; oficializa novas palavras, FSRS, `UsoPalavra`, `ErroGramatica`, `+1` prática (Tetris `E51`), sessão `Conversa` e ritmo diário; nunca rebaixa `MASTERED` nem sobrescreve tradução existente; bloqueia reimportação duplicada por `sessionKey`/hash salvo confirmação explícita. | Itens desmarcados não gravam; `MASTERED` permanece `3`; tradução antiga preservada; reimportar mesmo JSON é bloqueado por padrão. |
| **RF-136** | E52 | UI Liquid Glass Dual (`+ Conteúdo` & `Configurações > Dados`) | Modal `ExternalLlmSyncDialog` com abas `Copiar Prompt` e `Importar JSON` (colar + arquivo `.json` opcional + dry-run), conectado a `AddContentSheetDialog` e `DataSettingsSummaryCard`. | Entradas acessíveis nos dois pontos, todos os alvos interativos `>= 48.dp` e `Modifier.lexiClarityMask()` no input JSON. |
| **RNF-46** | E52 | Qualidade, Segurança, Zero Migrations & Design Guard (`E52`) | `0` migrations Room (`v12` intacto), modelos `@Immutable`, `AppErrorReporter`, zero segredos/HTTP claro, `scripts/check_design.sh = 0` e suíte completa verde. | `ExternalLlmSyncE52Test`, regressão acumulada e `check_design.sh` 100% verdes. |

### Matriz de Rastreabilidade — Etapa E52 (`e52-fechada`)

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-133** | E52 | `ExternalLlmSyncE52Test.rf133_promptBuilder_injectsContextOptions_andRedactsSecrets` | Fechado (`e52-fechada`) |
| **RF-134** | E52 | `ExternalLlmSyncE52Test.rf134_parser_handlesMarkdownFences_trailingCommas_andRejectsInvalidOrOversized` | Fechado (`e52-fechada`) |
| **RF-135** | E52 | `ExternalLlmSyncE52Test.rf135_commitSync_conservativeMerge_protectsMastered_recordsUsageErrorsAndTetris_andPreventsDuplicates` | Fechado (`e52-fechada`) |
| **RF-136** | E52 | `ExternalLlmSyncE52Test.rf136_addContentEntryPoint_rendersExternalLlmOption_with48dpTarget` + `rf136_uiEntryPoints_andDryRunDialog_checkboxDeselection_andTouchTargets` | Fechado (`e52-fechada`) |
| **RNF-46** | E52 | `ExternalLlmSyncE52Test` + `check_design.sh` | Fechado (`e52-fechada`) |

---

## Ciclo E49–E51 (Linha Idioma `pt-BR` Fixo & Unificação `E53`) — Idioma Nativo pt-BR Fixo, Idioma-Alvo Configurável & Evolução Flashcards/Chat (P0 → P2)

> **Modo `/discover` + `/plan`:** 01/12/2026 · **Worktree/Branch E49:** `e49-idioma-p0` (`e49.1-idioma-p0-fechada`) · **Unificação `E53`:** `e53-unificacao-idioma-p0` (`e53-unificacao-fechada`) · **ADRs:** [`ADR 0043`](adr/0043-idioma-nativo-ptbr-alvo-configuravel-e-p0-flashcards-chat.md) e [`ADR 0044`](adr/0044-unificacao-main-e52-e-idioma-p0-room-v13.md). · **PENDENTES bloqueantes:** 0.

### Requisitos Funcionais E49 (`RF-120`..`RF-131`) e Não-Funcionais (`RNF-43`..`RNF-45`)

| ID | Origem | Nome do Requisito | Descrição & Critério de Aceite |
| :--- | :---: | :--- | :--- |
| **RF-120** | A2 | `LanguageCatalog`, `NativeLanguage` & `StudyLanguageSettings` | Unificar fontes de idioma em `LanguageCatalog` (BCP-47, nome em pt-BR, bandeira, `Locale` TTS/STT, voz Piper recomendada, tag OCR/script), definir `NativeLanguage = "pt-BR"` fixo e persistir `StudyLanguageSettings.targetLanguage: String?` (`null` por padrão) via DataStore exposto como `Flow`. |
| **RF-121** | A3 | Estado "Sem Idioma-Alvo" & Proteção de Entrada | Instalação limpa (`targetLanguage == null`) exibe estado vazio editorial (`"Escolha o idioma que você quer aprender"`) com botão para Ajustes → Idioma de estudo em Conversa, Léxico e Flashcards; Conversa bloqueia envio de mensagem sem idioma-alvo; importação de documento exige escolha/confirmação de idioma (nunca assume `"it"`). |
| **RF-122** | A4 | Seção "Idioma de estudo" & Filtragem por Idioma | Em Ajustes, adicionar seção `"Idioma de estudo"` com seletor do `LanguageCatalog` (nomes em pt-BR) e texto fixo informando que o idioma nativo é português (Brasil). Trocar o idioma não apaga dados: Léxico, Flashcards, histórico e documentos passam a ser filtrados por `language == idiomaAtivo`. Chip `"Documento + Idioma"` no chat reflete o documento ativo; modal de sessão altera apenas aquela sessão. |
| **RF-123** | A5 | `res/values/strings.xml` (`pt-BR`) & Zero UI em Italiano | Migrar strings novas/alteradas de UI para `res/values/strings.xml` em `pt-BR` usando placeholders (`%1$s` alimentados por `LanguageCatalog.nameOf(targetLanguage)`), remover `AppLanguage.IT`, `itStrings`, seletor de idioma de interface e qualquer texto de UI em italiano. |
| **RF-124** | A6 | Parametrização Completa de Prompts do LLM | Parametrizar 100% dos prompts (`ContextPackBuilder`, `LLMManager`, `LemmaTranslationEnricher`, leitura bilíngue, análise de escrita, workspaces gerativos) com `{targetLanguageName}`, `{targetLanguageCode}` e `{nativeLanguageName}="português brasileiro"`. Contrato JSON Fase 2 preservado (`reply_translation` e `main_tip` em pt-BR; `reply` e `corrected_text` no idioma-alvo). CEFR com fallback genérico para idiomas sem CEFR. |
| **RF-125** | A7 | Voz (TTS/STT), OCR & `PiperVoiceResolver` | TTS, STT e OCR resolvem `Locale`/tag via `LanguageCatalog`. Nova camada `PiperVoiceResolver` resolve apenas a voz Piper do idioma-alvo ou direciona para TTS do sistema no `Locale` correto sem editar `PiperModelDownloadWorker.kt` (`BUR-14`). |
| **RF-126** | A8 | Entidades Room sem Default `"it"`, Migração `v10 → v11` & Remoção de Seeds | Remover defaults `"it"` em entidades Room e `LemmaItem`; queries aceitam `language` por parâmetro; migração aditiva `10 → 11` normaliza ISO-2 legado (`"it" → "it-IT"`, `"en" → "en-US"`, ...) sem apagar registros e infere `targetLanguage` inicial pelo idioma mais frequente quando houver dados (sem dados → `null`); remover auto-seed de `"Il Gattopardo"`. |
| **RF-127** | A4/D4 | Plugins Curados Parametrizados | Remover UI em italiano dos plugins/workspaces (`PluginManager`, `PluginRegistry`, `PluginStoreScreen`, workspaces); mover amostras italianas para `LanguageCatalog` e ocultar acervos exclusivos italianos quando `targetLanguage != "it-IT"`. |
| **RF-128** | B1–B3 | Flashcards P0: Filtro Real, Reverso Parametrizado & Frente Limpa | Em `FSRSFlashcardsWorkspace`, usar `LanguageCatalog.nameOf` no modo Reverso, corrigir `"Revisão Devida"` de `it.reps in 1..2` para `dueAt <= now` com contador `1/N` consistente, e remover pílula `"Estabilidade FSRS: ..."` da frente do card (mantendo apenas na gaveta de Parâmetros). |
| **RF-129** | B4–B6 | `FSRS.previewIntervals` & `SrsRatingBar` Unificado | Criar `FSRS.previewIntervals(card, now): Map<FSRSRating, Duration>` sem mutação; fluxo `"Mostrar resposta"` → 4 botões com intervalo previsto (`+10m`, `+3d`, ...); criar `SrsRatingBar` único e reutilizar nos 3 pontos: `FSRSFlashcardsWorkspace`, `QuickReviewBanner` (passando a 4 botões após `"Ver resposta"`) e `post_turn_srs_card` no Chat. |
| **RF-130** | B7 | `TtsPlayButton` Reutilizável no Card | Criar `TtsPlayButton` (`>= 48dp`, `intentPrefetch`, Locale do idioma-alvo) e colocar 🔊 na frente (modo Normal), no verso (palavra) e na frase de exemplo. |
| **RF-131** | B8 | Chat sem Duplicação do Documento Ativo | Manter `chat_doc_language_chip` no topo do Chat, mover `"Pausar turno"` para o menu do chip e remover `chat_active_document_pill`. |
| **RNF-43** | Aceite-1 | Guarda Automática `"Sem Literal de Idioma"` | Teste `NoHardcodedLanguageLiteralTest` falha se surgir literal de italiano em Kotlin/XML fora de `LanguageCatalog`, migrations históricas, testes explícitos e allowlist temporária documentada (`BUR-14`). |
| **RNF-44** | Geral | Atelier Editorial, Segurança & Regressão Zero | Conformidade WCAG 2.2 AA (`>= 48dp`), Shape Lock `8/12/16/20dp`, `scripts/check_design.sh = 0`, validação BCP-47 segura contra injection em prompts/queries, `:app:compileDebugKotlin` e `:app:testDebugUnitTest` 100% verdes. |
| **RNF-45** | Regras | Isolamento de Arquivos Paralelos & Worktree | Nenhum arquivo protegido (`cpp/*`, `NativeLlmManager.kt`, `GgufInferenceEngine.kt`, `PiperModelDownloadWorker.kt`, `VoiceSettingsCards.kt`, `NativeLlmCatalogCard.kt`, `libs.versions.toml`, `CHANGELOG.md`, `README.md`, `app/build.gradle.kts`, `docs/release-checklist.md`, `local.properties`) alterado em `e49-idioma-p0`. |

### Escopo Macro Previsto para Próximas Etapas (após `/check` da E49 aprovado)
- **E50 (Parte C — P1):** `C1` Desfazer última avaliação FSRS; `C2/C7` Metas/limites diários, resumo de sessão, heatmap, previsão 7d e `desired retention` configurável (`0.85–0.95`); `C3` Modo Misto adaptativo por estabilidade `S` + *bury siblings*; `C4` Notas sugeridas em Ortografia/Sobrevivência/Escuta; `C5/C6` Menu ⋯ do card (suspender/enterrar/"já sei"/editar) e detecção de *leech* (`lapses >= 8`); `C8` Lembrete diário WorkManager (`POST_NOTIFICATIONS`, só com vencidos); `C9–C15` Chat avançado (card de correção, resumo pós-sessão, alvos do dia, controles pedagógicos no `ContextPackBuilder`, modos de conversa, balão IA enxuto, dica de resposta `<= A2`); `C16` Ponte `"Sessão do dia"` e retorno Chat ↔ Card.
- **E51 (Parte D — P2):** `D1` Shadowing genérico no Locale alvo com WER; `D2` Busca FTS em mensagens + Favoritos filtrados por idioma; `D3` Export/import CSV + backup/restore SAF (e avaliação `.apkg`); `D4` Widget Glance; `D5` SPIKE/ADR de otimizador FSRS on-device.

### Matriz de Rastreabilidade — Etapa E49

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-120..RF-122** | E49 | `E49LanguageAndSrsOverhaulTest` + `LanguageSystemI03Test` + `DocumentArchitectureAndMigrationI02Test` | Fechado (`e49-idioma-p0-fechada`) |
| **RF-123..RF-125** | E49 | `E49LanguageAndSrsOverhaulTest` + `HybridTtsEngineE42Test` + `OfflineDigitalInkOcrE24Test` | Fechado (`e49-idioma-p0-fechada`) |
| **RF-126..RF-127** | E49 | `E49LanguageAndSrsOverhaulTest` + `PluginsMultiLanguageE21Test` + `PluginsVisualUxPerfE47Test` | Fechado (`e49-idioma-p0-fechada`) |
| **RF-128..RF-131** | E49 | `E49LanguageAndSrsOverhaulTest` + `ErrorHardeningAndPluginsE43_1Test` + `StabilizationI07Test` | Fechado (`e49-idioma-p0-fechada`) |
| **RNF-43..RNF-45** | E49 | `NoHardcodedLanguageLiteralTest` + `scripts/check_design.sh` + `:app:testDebugUnitTest` + `git diff` | Fechado (`e49-idioma-p0-fechada`) |

---

### Requisitos Funcionais E50 — Parte C (`RF-138`..`RF-153`) e Não-Funcionais (`RNF-47`..`RNF-48`)

| ID | Origem | Nome do Requisito | Descrição & Critério de Aceite |
| :--- | :---: | :--- | :--- |
| **RF-138** | C1 | Desfazer Última Avaliação FSRS | Guardar snapshot pré-avaliação no `FlashcardReviewLog`/`FsrsReviewReceipt` e exibir botão `"Desfazer"` após avaliar; reverter FSRS, remover log e restaurar card na fila otimista. |
| **RF-139** | C2 | Limites Diários, Meta, Streak & Tela de Resumo | Ajustes → `"Novos por dia"` (`10`) e `"Revisões por dia"` (`100`) configuráveis; meta diária com streak real; resumo ao fim da sessão com `%` acertos, tempo e 5 cards mais difíceis. |
| **RF-140** | C3 | Modo Misto Adaptativo (`S`) & *Bury Siblings* | 7º modo `MIXED` escolhendo `NORMAL` (`S < 3d`), `CONTEXT`/`LISTENING` (`3–14d`), `SPELLING`/`REVERSE` (`> 14d`) por constantes configuráveis; impedir repetição do mesmo lema no mesmo dia em outro modo. |
| **RF-141** | C4 | Nota Sugerida em Ortografia, Sobrevivência & Escuta | Ortografia normaliza acentos e caixa (exato → `Bom`, edição ≤ 1 → `"Quase"`/`Difícil`, erro → `Repetir`, editável); timeout/erro em Sobrevivência/Escuta → sugere `Repetir`. |
| **RF-142** | C5 | Menu `⋯` do Card & Reativação de Suspensos | Menu `⋯` no card com suspender, enterrar hoje, `"já sei"` (ignorar lema) e editar tradução/frase; suspensos e enterrados saem da fila; filtro `"Suspensos"` permite reativar. |
| **RF-143** | C6 | Detecção *Leech* (`lapses >= 8`) & Ações de Recuperação | Cards com `lapses >= 8` exibem badge *Leech* e oferecem geração de mnemônico IA (salvo no card), nova frase de exemplo IA e `"Praticar no Chat"`. |
| **RF-144** | C7 | Estatísticas FSRS & Retenção Desejada Configurável | Painel com heatmap de revisões, previsão de vencimentos para 7 dias, contagem novo/aprendendo/revisão e retenção real vs. desejada (`0.85–0.95`, padrão `0.90`) repassada ao `FSRS`. |
| **RF-145** | C8 | Lembrete Diário WorkManager com `POST_NOTIFICATIONS` | `DailyStudyReminderWorker` com horário configurável, canal próprio e pedido de permissão no Android 13+; silencia quando `targetLanguage == null` ou `dueCount == 0`. |
| **RF-146** | C9 | Erro do Chat vira Card de Correção | Botão `"Criar card de correção"` no badge de forma natural cria card cloze `errada → certa`, origem `"Correção do chat"`, no idioma da sessão; ação em lote disponível no resumo (C10). |
| **RF-147** | C10 | Resumo Pós-Sessão (`>= 3` turnos) sem Chamada Extra | Derivar erros recorrentes, correções acumuladas (`END_ONLY`) e palavras novas (`bonusWords` + `suggestedVocabulary`) ao iniciar Nova conversa/sair; salvamento em lote no deck. |
| **RF-148** | C11 | Faixa de Alvos do Dia Acima do Composer | Exibir 2–3 lemas devidos acima do composer; toque revela tradução; vereditos positivos da Fase 2 marcam o alvo como `"usado"`. |
| **RF-149** | C12 | Controles Pedagógicos no `ContextPackBuilder` | DataStore (`CorrectionRigor`, `ResponseLength`, `manualCefrLevel`) injetado nos prompts Fase 1/Fase 2; em `END_ONLY`, correções acumulam para o resumo da sessão. |
| **RF-150** | C13 | Modos de Conversa (`Livre`, `Debate`, `Roleplay`) | Catálogo de cenários de roleplay em `strings.xml` (`pt-BR`), seletor no menu do `chat_doc_language_chip` e diretiva dinâmica no prompt parametrizado. |
| **RF-151** | C14 | Balão da IA Enxuto & Olho Global Compacto | Cabeçalho do balão IA exibe apenas `🔊` e menu `⋯` (copiar, regenerar, mostrar/ocultar tradução); olho global de tradução na faixa compacta da sessão. |
| **RF-152** | C15 | Dica de Resposta (`"Como responder?"`) para Nível `<= A2` | Botão visível apenas quando nível estimado ou fixado for `A1`/`A2`; gera sob demanda 2 respostas no idioma-alvo com tradução pt-BR. |
| **RF-153** | C16 | Ponte `"Sessão do dia"` no Léxico & `"Voltar ao card"` | Máquina de estados persistida encadeando (1) vencidos → (2) chat com difíceis → (3) resumo; botão `"Voltar ao card"` no Chat e registro de revisão via `post_turn_srs_card`. |
| **RNF-47** | E50 | Migration Room Aditiva `v13 → v14` & Filtragem por Idioma | `MIGRATION_13_14` preserva 100% dos registros existentes e inclui `language` em `flashcard_review_logs`. |
| **RNF-48** | E50 | Qualidade, Zero Literais de Idioma & Design System | `NoHardcodedLanguageLiteralTest`, `scripts/check_design.sh = 0`, `BUR-14` intocado e `:app:testDebugUnitTest` 100% verde. |

### Matriz de Rastreabilidade — Etapa E50 (`e50-p1-fechada`)

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-138..RF-145** | E50 | `E50PartCFeaturesTest` + `StudyRhythmAndReminderE18Test` | Fechado (`e50-p1-fechada`) |
| **RF-146..RF-153** | E50 | `E50PartCFeaturesTest` + suítes Conversa/FSRS | Fechado (`e50-p1-fechada`) |
| **RNF-47..RNF-48** | E50 | `DocumentArchitectureAndMigrationI02Test` + `NoHardcodedLanguageLiteralTest` + `scripts/check_design.sh` | Fechado (`e50-p1-fechada`) |

---

### Requisitos Funcionais E51 — Parte D (`RF-154`..`RF-158`) e Não-Funcionais (`RNF-49`)

| ID | Origem | Nome do Requisito | Descrição & Critério de Aceite |
| :--- | :---: | :--- | :--- |
| **RF-154** | D1 | Shadowing Genérico com WER & Destaque Palavra a Palavra | Botão `"Repetir esta frase"` nas mensagens da IA no Chat e nos cards de Flashcard abre diálogo de shadowing com STT no `Locale` do idioma-alvo, WER normalizado (`0..100`) e destaque por palavra (`MATCH`/`SUBSTITUTION`/`MISSING`). |
| **RF-155** | D2 | Busca Full-Text FTS4 & Favoritos no Chat por Idioma | Favoritar mensagens em `ConversaScreen`, filtrar conversas/mensagens por `"Favoritos"` no drawer e pesquisar texto completo via Room `@Fts4` (`mensagens_fts`) com sanitização de query e isolamento por `targetLanguage`. |
| **RF-156** | D3 | Export/Import CSV & Backup/Restore Local via SAF (Merge-Only) | Codec CSV RFC-4180 (`palavra,traducao,frase,tags,idioma`) e backup/restore JSON local via SAF que apenas mescla dados sem apagar registros existentes nem assumir `"it"` quando `targetLanguage == null`. Decisão sobre `.apkg` formalizada no ADR 0046. |
| **RF-157** | D4 | Widget `"N cards vencidos"` & Deep-Link Revisão Devida | Widget na tela inicial exibindo contagem de vencidos do idioma ativo e abrindo Flashcards diretamente no filtro `"Revisão Devida"` (`DUE_REVIEW`), implementado via `AppWidgetProvider` + `RemoteViews` sem alterar `app/build.gradle.kts` (`BUR-14`). |
| **RF-158** | D5 | SPIKE & ADR do Otimizador de Parâmetros FSRS | Análise formal documentada no ADR 0046 (mínimo `>= 1000` revisões / `>= 100` cards, validação cruzada e decisão de manter parâmetros FSRS padrão nesta etapa). |
| **RNF-49** | E51 | Migration Aditiva Room `v14 → v15`, Zero Perda de Dados & Guardas | `MIGRATION_14_15` preserva mensagens e cria tabela virtual FTS4 + triggers; `NoHardcodedLanguageLiteralTest`, `scripts/check_design.sh = 0`, `BUR-14` intocado e `:app:testDebugUnitTest` 100% verde. |

### Matriz de Rastreabilidade — Etapa E51 (`e51-p2-fechada`)

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-154..RF-157** | E51 | `E51PartDFeaturesTest` + `DocumentArchitectureAndMigrationI02Test` | Fechado (`e51-p2-fechada`) |
| **RF-158** | E51 | [`ADR 0046`](adr/0046-parte-d-shadowing-fts-backup-widget-e-spike-fsrs.md) | Fechado (`e51-p2-fechada` / SPIKE) |
| **RNF-49** | E51 | `E51PartDFeaturesTest` + `NoHardcodedLanguageLiteralTest` + `scripts/check_design.sh` | Fechado (`e51-p2-fechada`) |

---

### Requisitos da Etapa E54 (`RF-159`, `RNF-50`) — Convergência `main`, `BUR-14` e `BUR-15`

| ID | Etapa | Nome do Requisito | Descrição & Critério de Aceite |
| :--- | :---: | :--- | :--- |
| **RF-159** | E54 | Convergência Única na `main` & Resolução `BUR-14` (`PiperVoiceResolver`) | Fundir `e51-p2` na `main` já com a frente `v2.6.0`/C++/Piper/Oracle (`5ba7c2b`), remover os literais residuais de italiano em `VoiceSettingsCards.kt`, `NativeLlmCatalogCard.kt` e `README.md`, integrar `PiperModelDownloadWorker.enqueueForTargetLanguage` via `PiperVoiceResolver` e restaurar os 2 testes Piper `.tar.bz2`/HTTP 206 em `HybridTtsEngineE42Test`. |
| **RNF-50** | E54 | Compatibilidade ARMv8-a, Limpeza SwiftPM & Allowlist Zero (`BUR-15`/`RNF-43`) | Alterar `CMakeLists.txt` para `GGML_CPU_ARM_ARCH="armv8-a"`, remover os 5 symlinks quebrados no Windows em `app/src/main/cpp/llama.cpp/spm-headers/*`, zerar `bur14ParallelAllowlist` em `NoHardcodedLanguageLiteralTest` e aprovar `test_server_tts.py`, `check_design.sh = 0` e a suíte completa Android (`90` suítes / `422/422`). |

### Matriz de Rastreabilidade — Etapa E54 (`e54-fechada`)

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-159** | E54 | `HybridTtsEngineE42Test` (com 2 testes `.tar.bz2`/HTTP 206 restaurados) + `OfflineAudioErrorAndLocalChatFixTest` + `GgufJniAndStreamingE22Test` | Fechado (`e54-fechada`) |
| **RNF-50** | E54 | `NoHardcodedLanguageLiteralTest` (`bur14ParallelAllowlist = emptySet()`) + `scripts/test_server_tts.py` + `scripts/check_design.sh` + `:app:testDebugUnitTest` (`422/422`) | Fechado (`e54-fechada`) |


---

### Requisitos da Etapa E55 (`RF-160..RF-165`, `RNF-51`) — Simplificação Editorial, Títulos Humanos & Fluxo de Conversa

| ID | Etapa | Nome do Requisito | Descrição & Critério de Aceite |
| :--- | :---: | :--- | :--- |
| **RF-160** | E55 | Remoção de `+ Conteúdo` redundante na `LexiTopBar` | Remover o botão `+ Conteúdo` da barra superior (`TopBarMode.FULL` na aba Léxico), mantendo a importação pelo onboarding da tela vazia, Drawer e `+` do compositor do chat. |
| **RF-161** | E55 | Remoção de filtros redundantes na Loja de Plugins | Remover o seletor segmentado `Catálogo | Instalados` do topo de `PluginStoreScreen`, mantendo apenas a barra horizontal única (`Todos`, `Instalados`, `Disponíveis`, categorias) e badge resumido no topo. |
| **RF-162** | E55 | Gaveta recolhida `"Meu Progresso"` na aba Escrita | Mover o painel de evolução na aba Escrita para uma gaveta recolhida por padrão (`initiallyExpanded = false`), reduzindo ruído visual. |
| **RF-163** | E55 | Bloco compacto `"Recite o texto"` com microfone | Simplificar `"Ditado por Voz & Gaiola Léxica"` para uma linha compacta `"Recite o texto"` + subtítulo curto + botão com ícone de microfone ao lado (`>= 48dp`). |
| **RF-164** | E55 | Pop-up informativo periódico do modo de escrita | Substituir o banner permanente `"Modo ativo: ..."` por um pop-up pequeno na 1ª visita e no máximo 1x por dia se o usuário não clicar em `"Não ver mais"` (persistido em `UiPreferencesRepository`). |
| **RF-165** | E55 | Anexar documento à conversa atual via `+` do chat | Ao importar documento ou colar texto a partir do botão `+` do compositor na aba Conversa, associar o documento à conversa ativa em vez de criar/abrir outra sessão separada. |
| **RNF-51** | E55 | Títulos humanos na UI principal (`check_design.sh = 0`) | Reformular títulos técnicos na UI principal (Léxico, Escrita, Conversa, Plugins, Ajustes básicos) para linguagem natural de estudo, mantendo termos técnicos apenas em *Ajustes > Avançado* e preservando `0` violações em `scripts/check_design.sh`. |

### Matriz de Rastreabilidade — Etapa E55

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-160..RF-165** | E55 | `E55UxSimplificationTest` + `MainActivityAndTabsEndToEndTest` | Fechado (`e55-fechada`) |
| **RNF-51** | E55 | `E55UxSimplificationTest` + `scripts/check_design.sh` + `NoHardcodedLanguageLiteralTest` | Fechado (`e55-fechada`) |


---

### Requisitos da Etapa E56 (`RF-166..RF-176`, `RNF-52..RNF-54`) — Estabilidade Crítica P0 (`AUD-01..AUD-17`)

| ID | Etapa | Nome do Requisito | Descrição & Critério de Aceite |
| :--- | :---: | :--- | :--- |
| **RF-166** | E56 | Isolamento na Troca de Idioma e Importação Limpa (`AUD-01`/`AUD-02`) | `selectActiveStudyLanguage` e `removeStudyLanguage` não sobrescrevem `conversas.targetLanguage` de conversas antigas; importar documento com `targetLanguage == null` define `setTargetLanguage(lang)` e usa modal sob `MyApplicationTheme` com `verticalScroll`. |
| **RF-167** | E56 | Veredito Ortográfico Visível pós-Flip (`AUD-04`) | Badges `fsrs_spelling_almost_badge` / `fsrs_spelling_wrong_badge` permanecem visíveis na face traseira do card após clicar `"Validar Escrita"`. |
| **RF-168** | E56 | CTA Real de Documento de Amostra (`AUD-05`) | `"Carregar Documento de Amostra"` em `FSRSFlashcardsWorkspace`, `DialoghiContextualWorkspace` e `VocabolarioExplorerWorkspace` persiste lemas reais no Room via `LexiCoreBridge`. |
| **RF-169** | E56 | Retorno `"Voltar ao card"` & `"Sessão do dia"` (`AUD-06`) | `returnToFlashcard(cardId)` posiciona o card exato via `initialCardId`; `startOrResumeDailySession()` abre `"Revisão Devida"` quando há vencidos. |
| **RF-170** | E56 | Reprodução PCM Piper & Deferrer de `SystemTtsEngine` (`AUD-07`/`AUD-08`) | `playRawPcm` escreve PCM em chunks e aguarda `playbackHeadPosition` antes de liberar; `SystemTtsEngine` em fila `UnifiedAudioPlayer` só fala no `consumer` (sem sobreposição). |
| **RF-171** | E56 | Proteção contra Crash em `Imitazione` & Serviço Real (`AUD-11`/`AUD-12`) | `ImitazioneShadowingWorkspace` trata lista vazia/sem idioma sem divisão por zero; `ImitazioneSpeechService` é instanciado em `MainActivity` e auto-avaliação falsa 100% é removida. |
| **RF-172** | E56 | Backup Merge-Only & Sync Atômico (`AUD-13`) | `LocalBackupManager` e `ExternalLlmSyncManager` operam em `db.withTransaction` sem `INSERT OR REPLACE` destrutivo em `Lema` ou `Conversa`, preservando `Variacao`, `Flashcard`, `LemaOcorrencia`, `mensagens` e `erros_gramatica`. |
| **RF-173** | E56 | Exclusão Segura FTS4 em Conversas (`AUD-14`) | Excluir conversa remove `mensagens` explicitamente dentro de `@Transaction` antes de apagar `conversas`, garantindo disparo de `BEFORE DELETE` em `mensagens_fts`. |
| **RF-174** | E56 | Proxy TTS Não-Bloqueante em `server.py` (`AUD-10`) | `proxy_tts` roda fora do event loop asyncio (endpoint síncrono em threadpool Starlette) com `_PIPER_SEMAPHORE` limitando concorrência do binário Piper. |
| **RF-175** | E56 | Widget Exportado no Manifesto (`AUD-15`) | `LexiDueCardsWidgetProvider` declarado com `android:exported="true"` para `APPWIDGET_UPDATE`. |
| **RF-176** | E56 | PDF/JSON Assíncrono & Temas Claros sob Dark Mode do SO (`AUD-16`) | Leitura/extração PDFBox e JSON movidos para `Dispatchers.IO`; `Theme.kt` usa exclusivamente `themeConfig.isDark` para decidir `isThemeDark`. |
| **RNF-52** | E56 | Segurança de Ciclo de Vida JNI GGUF (`AUD-03`) | `cancel_requested` e `delete instance` sincronizados sob `instance->mtx` em `llama_android_jni.cpp` + espera cooperativa no `GgufInferenceEngine`. |
| **RNF-53** | E56 | Thread-Safety de `UnifiedAudioPlayer` (`AUD-09`) | `MediaPlayer`/`AudioTrack` geridos com `AtomicReference`, preparo fora da Main Thread e `release()` único sem race condition em `stopImmediate()`. |
| **RNF-54** | E56 | Proteção de Segredos Release & Backup (`AUD-17`) | `BuildConfig.GEMINI_API_KEY` restrito a `BuildConfig.DEBUG` e `android:allowBackup="false"` em `AndroidManifest.xml`. |

### Matriz de Rastreabilidade — Etapa E56 (`AUD-01..AUD-17`)

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-166..RF-176** | E56 | `E56CriticalP0FixesTest` + `E56CriticalP0ComposeUiTest` + `scripts/test_server_tts.py` (`15/15`) + bateria `:app:testDebugUnitTest` (`434/434`) | Fechado (`e56-fechada`) |
| **RNF-52..RNF-54** | E56 | `E56CriticalP0FixesTest` + `BuildConfig.java` (`release`: `GEMINI_API_KEY = ""`) + `scripts/check_design.sh` (`0`) | Fechado (`e56-fechada`) |


---

### Requisitos da Etapa E57 (`RF-177..RF-188`, `RNF-55..RNF-58`) — Qualidade P1: Idiomas, Lembrete Único, IA/FSRS/Voz, UX/WCAG & R8 (`AUD-18..AUD-48`)

| ID | Etapa | Nome do Requisito | Descrição & Critério de Aceite |
| :--- | :---: | :--- | :--- |
| **RF-177** | E57 | Endurecimento Estático de Idiomas & Detector CJK/Tailandês (`AUD-18`, `AUD-20`) | `NoHardcodedLanguageLiteralTest` proíbe `?: italianIsoCode` e padrões italianos residuais em UI; `LanguageDetector` distingue `zh-CN` de `ja-JP` e detecta `th-TH`; `wipeAllUserData` limpa 100% das tabelas/caches. |
| **RF-178** | E57 | Isolamento Cross-Language em Escrita, DAOs & Drawer (`AUD-19`, `AUD-37`) | `WritingLabScreen` exibe `TargetLanguageEmptyState` quando sem idioma-alvo; `WritingLabViewModel`, `UsoPalavraDao`, `ErroGramaticaDao`, `ChatDao` e `LexiNavigationDrawer` filtram por código BCP-47 normalizado ativo. |
| **RF-179** | E57 | Ajustes Limpos & Lembrete Único `Q2:a` (`AUD-21`, `AUD-22`) | Remover card duplicado de idioma em Ajustes; unificar lembrete em `DailyReviewReminderWorker` com `PendingIntent` (deep-link Flashcards), Quiet Hours e silêncio sem idioma/vencidos. |
| **RF-180** | E57 | Migration Room `v15 → v16`, Backup SAF `"wt"` & Widget Otimizado (`AUD-38`, `AUD-39`, `AUD-40`) | `MIGRATION_15_16` normaliza todos os códigos do `LanguageCatalog` + índices (`16.json`); `LocalBackupManager` usa `"wt"`, cap `20 MB` e histórico completo; Widget usa `countDueActiveByLanguage` e `MainActivity` consome extras. |
| **RF-181** | E57 | Resiliência JNI, `FallbackChain` & Conversa (`AUD-23..AUD-27`) | Guardas de contexto `n_ctx`/Qwen3 `<think>`, `FallbackChain` mantendo `primaryFailure`/`backendId` em timeout e reset no retry, `maxTokens >= 2048` + `performHandwritingOcr(lang)` + toggle individual de tradução e rigor `NONE` no Chat. |
| **RF-182** | E57 | FSRS Fuso Local, Undo `C1` & Banners Ativos (`AUD-28..AUD-30`) | `epochDay` calculado em fuso local; pendência de Undo `C1` preservada entre trocas; Leech/QuickReviewBanner/post_turn respeitando `isDueActive` e `desiredRetention`. |
| **RF-183** | E57 | Piper/TtsCache, `ShadowingPracticeDialog` & `server.py` (`AUD-31..AUD-33`) | `piperModelForLocaleOrNull` sem fallback `pt-BR`; `TtsDiskCache` chaveado por `locale`/`stylePrompt`; `PiperModelDownloadWorker` preserva `.part`; `ShadowingPracticeDialog` com permissão `RECORD_AUDIO` e CER CJK; `server.py` valida `isfinite(speed)` e `candidates=[]`. |
| **RF-184** | E57 | Hardening dos Plugins & Sync Externo (`AUD-34..AUD-36`) | Ajustes em `GradedStoryteller`, `Dialoghi`, `Storie`, `SocraticCage`, `LyricWordSync`, `Imitazione` e `ExternalLlmSyncParser` (`rating 1..4`, `isLenient = false`). |
| **RNF-55** | E57 | Acessibilidade WCAG 2.2 AA & Layout Responsivo (`AUD-41`, `AUD-42`, `AUD-43`) | Contraste em botões escuros, alvos $\ge 48\,\text{dp}$, `contentDescription` em campos de senha, sem overflow em `chat_compact_header_bar` e harmonia Dock/Drawer em tablet. |
| **RNF-56** | E57 | Ciclo de Vida, Memória & Performance GPU (`AUD-44`, `AUD-45`) | `NativeLlmManager.onTrimMemory`, `WebView.destroy()`, `@Immutable`, `bouncingClickable` e Waveform em `graphicsLayer`. |
| **RNF-57** | E57 | Segurança Fail-Closed, HTTPS & Redação (`AUD-46`) | `SecretCipher` fail-closed, `hf_token_input` com `lexiClarityMask`, `SensitiveDataRedactor` (`hf_`/`ya29.`) e validador `HttpUrl` `https://`. |
| **RNF-58** | E57 | Endurecimento R8, Higiene Gradle & Fim de Flake (`AUD-47`, `AUD-48`) | Regras `proguard-rules.pro` (`GgufInferenceEngine`/`GgufTokenCallback`/`ListenableWorker`) + `isShrinkResources = true`, remoção de deps Gradle não usadas e eliminação de flake em `TwoPhaseStreamingE14Test` (`CountDownLatch`). |

### Matriz de Rastreabilidade — Etapa E57 (`AUD-18..AUD-48`)

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-177..RF-180** | E57 | `E57Slice1LanguagesMigrationWidgetTest` + `NoHardcodedLanguageLiteralTest` + `DocumentArchitectureAndMigrationI02Test` (`97` suítes / `452/452`) | Fechado (`e57-fechada`) |
| **RF-181..RF-184** | E57 | `E57Slice2LlmFsrsVoiceTest` + `HybridTtsEngineE42Test` + `test_server_tts.py` (`17/17`) + `E57Slice3PluginsWcagPerfR8Test` (`452/452`) | Fechado (`e57-fechada`) |
| **RNF-55..RNF-58** | E57 | `E57Slice3PluginsWcagPerfR8Test` + `scripts/check_design.sh` (`0`) + `:app:testDebugUnitTest --rerun` (`452/452`) + `:app:assembleRelease` (`minifyReleaseWithR8` + `isShrinkResources`) | Fechado (`e57-fechada`) |

---

### Requisitos da Etapa E58 (`RF-185..RF-187`, `RNF-59..RNF-60`) — Acabamento Editorial, `values-night` Widget & Governança (`AUD-49..AUD-57`)

| ID | Etapa | Nome do Requisito | Descrição & Critério de Aceite |
| :--- | :---: | :--- | :--- |
| **RF-185** | E58 | Suporte `values-night` no Widget Nativo | `widget_due_cards.xml` usa tokens `@color/widget_due_cards_*` resolvidos entre `res/values/colors.xml` e `res/values-night/colors.xml` com contraste escuro/claro adequado. |
| **RF-186** | E58 | Mapa de Conexões do Projeto (`Q5:a`) | `docs/MAPA.md` e `docs/mapa.json` documentam `41` nós e `53` conexões arquiteturais; `scripts/verificar-mapa.js` (`npm run mapa:check`) valida existência de arquivos e integridade referencial. |
| **RF-187** | E58 | Higiene de Catálogo Gradle | Remoção de declarações/aliases órfãos em `build.gradle.kts` (`secrets`, `google-services`) e `gradle/libs.versions.toml` sem impacto em compilação Debug/Release nem nos testes. |
| **RNF-59** | E58 | Cobertura Automatizada de Governança e Tema do Widget | `E58GovernanceAndPolishTest` valida resolução dia/noite dos recursos do widget e integridade estrutural de `docs/MAPA.md` / `docs/mapa.json` / `scripts/verificar-mapa.js`. |
| **RNF-60** | E58 | Integridade Contínua Pós-E58 | `npm run mapa:check` (`EXIT 0`), `scripts/check_design.sh` (`0` violações), `scripts/test_server_tts.py` (`17/17`), `NoHardcodedLanguageLiteralTest` e `:app:assembleRelease` R8 verdes. |

### Matriz de Rastreabilidade — Etapa E58 (`AUD-49..AUD-57`)

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-185..RF-187** | E58 | `E58GovernanceAndPolishTest` + `npm run mapa:check` (`node scripts/verificar-mapa.js`) + `:app:assembleRelease` | Fechado (`e58-fechada`) |
| **RNF-59..RNF-60** | E58 | `E58GovernanceAndPolishTest` + `NoHardcodedLanguageLiteralTest` + `scripts/check_design.sh` (`0`) + `scripts/test_server_tts.py` (`17/17`) | Fechado (`e58-fechada`) |

---

### Decisões Consolidadas do `/discover` (`E59 → E60 → E61`, 05/12/2026)
- **C1 (`a`):** Topo da Conversa unifica `"20 palavras"` + `"Resumo"` no botão `"Sessão"` (sheet de abas `Palavras | Resumo`); `⚙` vira popover flutuante apenas com ações do chat (`🎧 Foco Auditivo`, `Pedir Dica`), removendo `Velocidade` da Conversa.
- **C2 (`a`):** Toque direto em cada parágrafo da resposta do tutor alterna a tradução apenas daquele parágrafo (sem conflitar com clique em palavra), mantendo `👁` global no topo e `ai_toggle_translation_<id>` no menu overflow.
- **C3 (`a`):** Mini-tabuleiro Tetris (`~96dp`) visível por padrão no topo quando há idioma ativo e tabuleiro pronto, ocultável em 2 toques pelo `+` do composer → sheet "Ferramentas da sessão" → linha `chat_tetris_toggle_btn` (P15: o toggle saiu do cabeçalho; a linha continua habilitada para desligar mesmo sem idioma de estudo).
- **G1 (`a`):** Tokens semânticos da paleta Tetris em `LexiDesignTokens.kt` adaptados aos 6 temas, preservando `scripts/check_design.sh = 0`.
- **C4 (`a`, E60):** Autodetecção de chave API usa prefixo só como prioridade (`AIza`/`AQ.`, `sk-or-`, `sk-ant-`, `gsk_`, `xai-`, `sk-`) e valida por `GET /models` em paralelo se ambíguo, com opção `"Servidor próprio (URL)"`.
- **E1 (`a`, E61):** Backup local (`LocalBackupManager`) inclui progresso do Tetris + cache de cards enriquecidos (`word_card_cache`).
- **K1 (`a`):** Ferramentas: terminal + `research` + `stitch` (quando aplicável), com execução por ondas (`E59 → E60 → E61`).

---

### Requisitos da Etapa E59 (`RF-188..RF-194`, `RNF-61..RNF-62`) — Higiene Imediata, Conversa Desempilhada & Tetris Mini/Sheet

| ID | Etapa | Nome do Requisito | Descrição & Critério de Aceite |
| :--- | :---: | :--- | :--- |
| **RF-188** | E59 | Ocultar Cartão Piper sem Runtime Sherpa-ONNX | Em `VoiceSettingsCards.kt`, ocultar todo o bloco de download/aviso do Piper quando `!SherpaOnnxReflectiveRuntime.isAvailable()`. |
| **RF-189** | E59 | Eliminar Redundância Visual de Lembrete e Meta | Remover `switch_daily_reminder_enabled` duplicado de `StudyRhythmCard` (`AjustesScreen.kt`) e remover o controle duplicado `dailyGoalTarget` de `StudyAndChatSettingsCards.kt`, preservando `Meta diária de palavras`, `Novos cartões por dia` e um único `Lembrete diário`. |
| **RF-190** | E59 | Eliminar Reticências em Botões e Chips Críticos | Em `AjustesScreen.kt`, `SettingsCategorySubScreens.kt`, `ConversaScreen.kt` e `VocabTetrisGameBoyPanel.kt`, substituir `maxLines = 1` + `Ellipsis` em botões/chips por `heightIn(min = tokens.touchTargetMin)`, `maxLines = 2`, `FlowRow` para quebra e `LexiFonts.Ui >= 12sp` (`LexiFonts.Mono` apenas para números). |
| **RF-191** | E59 | Conversa Desempilhada (1 Painel por Vez & Foco IME) | `ChatActiveOverlay` garante apenas 1 painel/sheet aberto por vez; `WindowInsets.ime` oculta `chat_compact_header_bar`, fecha sheets abertos e rola ao fim ao abrir teclado; `"Sessão"` unifica contagem + `Resumo` em sheet de 2 abas; `⚙` vira popover sem `Velocidade` e com `🎧` (`Icons.Filled.Headphones`); `Alvos do dia` usa ícone `🎯` em 1 linha horizontal; `"Como responder?"` vai para botão `💡` (`chat_reply_hint_btn`) na `ChatInputBar` com sheet (`<= 35%`); chip de modelo lista apenas provedores conectados sem `"Configurar IA…"`. |
| **RF-192** | E59 | Tradução Individual por Parágrafo | `AiMessageTextContent` segmenta fala e `replyTranslation` por `\n\n`; toque em um parágrafo alterna somente sua tradução sem conflitar com toque em palavras; `👁` global limpa overrides individuais e `ai_toggle_translation_<id>` alterna toda a mensagem. |
| **RF-193** | E59 | Mini-Tetris Fixo no Topo & Sheet Não Modal | `_isTetrisEnabled` inicia `true`; `VocabTetrisMiniStrip` (`~96dp`, `tetris_mini_board_trigger`) exibe mini-grade colorida sem texto + HUD (`Nv.N`, barra, `"N de M palavras"`). Tocar abre `VocabTetrisExpandedSheet` não modal (`<= 340dp`, sem scrim, mensagens roláveis acima). Controles P/M/G e Fundo saem do chat e vivem exclusivamente em `Ajustes > Aparência > Tetris` (`Escuro \| Tema \| Translúcido` + `Compacto \| Padrão \| Amplo` com legenda + `Esmaecer`). |
| **RF-194** | E59 | Estágios Visuais `0..12`, Sem Reticências & TalkBack | Tokens Tetris em `LexiDesignTokens.kt`; células exibem preenchimento proporcional crescente de `1..11`, destaque total em `12` (não dependendo só de cor), palavra inteira sem reticências (`11sp`→`9sp`), `semantics` `"<palavra>, <N> de 12 usos"` e suporte a `LocalReducedMotion`. |
| **RNF-61** | E59 | Conformidade Design System & Estabilidade Compose | `scripts/check_design.sh = 0`, `node scripts/verificar-mapa.js = EXIT 0`, alvos interativos `>= 48.dp` e `@Immutable` nos novos enums/estados. |
| **RNF-62** | E59 | Cobertura & Regressão Acumulada E59 | `E59ConversationTetrisAndUiHygieneTest` + adaptação justificada por `ADR-0049` em `VocabTetrisChatGameBoyUiE51Test`, `MainActivityAndTabsEndToEndTest` e `ProgressiveChatAndPalaceE2ETest`; suíte completa `:app:testDebugUnitTest :app:assembleDebug` verde (`0` falhas). |

### Requisitos Planejados — E61 e E62 (`Roadmap` reordenado após priorização da `E60`)

| ID | Etapa | Nome do Requisito | Escopo Resumido |
| :--- | :---: | :--- | :--- |
| **RF-195..RF-200** | E61 | Ajustes 6 Linhas, IA Autodetect, Drawer, Metas Unificadas & Limpeza Italiano | Remover `Avançado` (6 categorias sem perda de prefs); IA única com autodetecção de chave + `Testar conexão` + `Sincronizar LLM`; Voz única; Dados com 1 cartão `Exportar` (`JSON \| Anki TSV \| CSV`); Aparência com grade `3×2` de temas e seções `Tema`/`Conforto`/`Tetris`; Drawer `>= 48dp`; unificação de `StudyRhythmRepository` em `StudyPreferencesRepository` (sem `dailyGoalTarget`); limpeza de italiano fixo e plugins `isCuratedItalianOnly` restritos a italiano ativo. |
| **RNF-63** | E61 | Migração Zero-Loss de Preferências & Densidade Ajustes | `16sp`/`13sp`/divisor `14sp`, listas de seleção para >3 opções e testes unitários/UI completos. |
| **RF-201..RF-204** | E62 | Robustez Fase 2, `OnlineTtsEngine.stop()`, Backup Completo & Higiene Legada | Fase 2 com notificação de erro, nova tentativa e reparo de JSON; cancelamento real em `OnlineTtsEngine.stop()`; backup/restore local incluindo `vocab_tetris_*` e `word_card_cache` (já contemplando as colunas aditivas da `v17`) + testes cross-version; remoção de `server_url` legado / `lexicage-classes.jar.bak`. |
| **RNF-64** | E62 | Validação `fontScale = 2.0f` (`200%`) e Regressão R8 | Suíte Robolectric com `fontScale = 2.0f` nas telas principais e `:app:assembleRelease` verde. |

---

### Decisões Consolidadas do `/discover` (`E60` — Balão-Gota, Pronúncia PT-BR & Áudio Isolado, 05/12/2026)

Decisões alinhadas via `/grill-me` (6 pontos) + `/discover` (5 pontos), **zero `PENDENTE` bloqueante**:
- **Formato & Escopo (`Grill-1` / `Grill-6`):** Ao clicar em palavras nas **bolhas da IA** ou no **texto de correção sugerido pela IA** no Chat, abre um **balão em formato de gota** saindo da palavra tocada (substituindo `bonus_word_dialog`), com rodapé **`Salvar no SRS`** e **`Ver completo`** (que abre `EnrichedWordCardModal`). Léxico e Tetris continuam abrindo o Card Completo atualizado.
- **Pronúncia para Brasileiros (`Grill-2`):** Leitura aportuguesada por sílabas com tônica em **MAIÚSCULAS** (ex.: `buôn-DJÔR-no`, `tót`) + 1 dica curta de boca/língua para sons inexistentes no PT-BR; IPA/transliteração preservados de forma discreta no `Ver completo`.
- **Áudio Isolado (`Grill-3`):** Toca o som isolado da palavra automaticamente ao clicar (`1.0x`) + botões **`🔊 Normal`** e **`🐢 Devagar (~0.65x)`** no balão-gota e no Card Completo, sem alterar a taxa global do chat.
- **Conceito, Contexto & Cache (`Grill-4` / `C1:a`):** Cache permanente instantâneo (`0ms`) no Room. Na 1ª consulta via IA, envia a frase do chat como pista de contexto para priorizar o sentido usado ali (citando brevemente outros sentidos comuns). Cards antigos sem `pronunciationPtBr` abrem em `0ms` com aproximação PT-BR local imediata e atualizam silenciosamente via IA em segundo plano quando online/nuvem.
- **Offline / Nativo `1B–1.7B` (`Grill-5`):** Fallback local instantâneo sem chamar modelo local `1B–1.7B` (tradução local se houver no léxico/glossário + aproximação fonética PT-BR por regras locais + áudio offline normal/devagar + botão **`Enriquecer com IA`**).
- **Prioridade (`A1:a`):** Entrega priorizada imediatamente como etapa **`E60`** (reordenando Ajustes → `E61` e Fase 2/Backup → `E62`, sem perda de requisitos).
- **Persistência Room (`E1:a`):** Migration estritamente aditiva `MIGRATION_16_17` adicionando `pronunciationPtBr` e `articulationTipPtBr` (default `''`) em `word_card_cache` + exportação de `17.json`.
- **Âncora & Overlay (`G1:a`):** Balão-gota integrado ao `ChatActiveOverlay` (`E59`, 1 overlay por vez), ancorado no ponto exato do toque (invertendo para baixo perto do topo) e fechando ao tocar fora, rolar ou abrir o teclado.
- **Execução (`K1:a`):** Terminal + Subagentes + Stitch (se aplicável), com portões por fase (`/discover` → `/goal` → `/plan` → `/build` → `/check` → `/act`).

---

### Requisitos da Etapa E60 (`RF-205..RF-210`, `RNF-65..RNF-66`) — Balão-Gota de Palavra, Pronúncia PT-BR & Áudio Isolado

| ID | Etapa | Nome do Requisito | Descrição & Critério de Aceite |
| :--- | :---: | :--- | :--- |
| **RF-205** | E60 | Balão-Gota Translúcido Ancorado na Palavra (`ChatActiveOverlay`) | Ao tocar em palavra clicável nas bolhas da IA ou no texto de correção sugerido pela IA em `ConversaScreen.kt`, substitui `bonus_word_dialog` por balão translúcido em formato de gota ancorado nas coordenadas do toque (ponta saindo da palavra; inverte para baixo perto do topo). Integrado ao `ChatActiveOverlay` (`1` overlay por vez), fecha ao tocar fora, rolar ou abrir o teclado, exibe conceito em PT-BR, pronúncia PT-BR + dica articulatória, controles 🔊/🐢 e rodapé `Salvar no SRS` + `Ver completo`. |
| **RF-206** | E60 | Guia de Pronúncia para Falantes de PT-BR | `LLMManager.enrichWordCardJson` e `WordCardEnrichmentService` passam a produzir e validar `pronunciationPtBr` (leitura aportuguesada silabada com sílaba tônica em MAIÚSCULAS) e `articulationTipPtBr` (1 dica curta articulatória quando houver som ausente no PT-BR). O balão-gota exibe ambos sem poluição visual; `pronunciation` (IPA/transliteração) é preservado e exibido discretamente em `Ver completo`. |
| **RF-207** | E60 | Áudio Isolado Automático + Controles Normal (`1.0x`) e Devagar (`0.65x`) | O clique na palavra dispara imediatamente o áudio isolado em velocidade normal (`1.0x`) via `SpeechManager`/`HybridTtsRouter`. Tanto o balão-gota quanto o `EnrichedWordCardModal` oferecem botões `🔊 Normal` e `🐢 Devagar (~0.65x)` (`>= 48dp`) usando taxa transitória isolada por reprodução, sem alterar a velocidade global configurada pelo usuário para as falas do chat. |
| **RF-208** | E60 | Conceito Contextual + Cache Permanente Room `v17` & Re-enriquecimento Silencioso | `MIGRATION_16_17` estritamente aditiva acrescenta `pronunciationPtBr` e `articulationTipPtBr` (default `''`) em `word_card_cache` (`17.json`). Cliques em palavras cacheadas abrem em `0ms`; a 1ª consulta IA recebe a frase do chat como pista para priorizar o sentido contextual (mencionando outros sentidos comuns brevemente). Cards legados sem `pronunciationPtBr` abrem em `0ms` com aproximação PT-BR local e disparam atualização silenciosa em background quando há provedor nuvem ativo. |
| **RF-209** | E60 | Fallback Local Instantâneo Offline / Modo Nativo (`1B–1.7B`) | Quando offline ou com provedor `NATIVE` (`1B–1.7B`), não aciona inferência do modelo local; exibe fallback local instantâneo com tradução local (quando existir no léxico/glossário), aproximação fonética PT-BR gerada por regras determinísticas locais, áudio isolado normal/devagar offline e botão `Enriquecer com IA` para consulta quando voltar à nuvem. |
| **RF-210** | E60 | Card Completo Unificado (`Ver completo`, Léxico & Tetris) | O botão `Ver completo` do balão-gota abre `EnrichedWordCardModal` já enriquecido com `pronunciationPtBr`, `articulationTipPtBr`, IPA/transliteração discreta, botões `🔊 Normal` / `🐢 Devagar` e `Salvar no SRS` (quando a palavra ainda não estiver no SRS). Os fluxos existentes do Léxico e do Tetris herdam a melhoria no modal completo. |
| **RNF-65** | E60 | Design System Liquid Glass, Acessibilidade WCAG 2.2 AA & Estabilidade | Tokens exclusivos de `LocalLexiTokens.current` e `theme.colors.*` nos 6 temas dinâmicos; alvos interativos `>= 48.dp`; `bouncingClickable`; `@Immutable` nos novos modelos de UI; `semantics` para TalkBack; respeito a `LocalReducedMotion`; preservação de `testTag`s existentes; `scripts/check_design.sh = 0`. |
| **RNF-66** | E60 | Cobertura Automatizada, Migration `v17`, Integridade & Regressão | Suíte dedicada `E60WordDropBubbleAndPtBrPronunciationTest` (balão-gota, `ChatActiveOverlay`, pronúncia PT-BR, áudio isolado `1.0x`/`0.65x`, fallback offline/nativo e re-enriquecimento silencioso), teste de `MIGRATION_16_17` em `DocumentArchitectureAndMigrationI02Test`, `node scripts/verificar-mapa.js = EXIT 0`, `:app:testDebugUnitTest` e `:app:assembleDebug` sem falhas. |

---

### Matriz de Rastreabilidade — Ciclo `E59 → E60 → E61 → E62`

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-188..RF-194, RNF-61..RNF-62** | E59 | `E59ConversationTetrisAndUiHygieneTest` + `VocabTetrisChatGameBoyUiE51Test` + `check_design.sh` + `verificar-mapa.js` | Fechado (`e59-fechada`) |
| **RF-205..RF-210, RNF-65..RNF-66** | E60 | `E60WordDropBubbleAndPtBrPronunciationTest` (`6/6`) + `DocumentArchitectureAndMigrationI02Test` (`MIGRATION_16_17`) + `check_design.sh` (`0`) + `verificar-mapa.js` | Fechado (`e60-fechada`) |
| **RF-195..RF-200, RNF-63** | E61 | `E60SettingsDrawerAndAutoDetectTest` + suíte Ajustes/Drawer/Metas/Idiomas + `check_design.sh` (`0`) + `verificar-mapa.js` | Fechado (`e61-fechada`) |
| **RF-201..RF-204, RNF-64** | E62 | `E62RobustnessBackupAndFontScaleTest` (`5/5`) + suíte completa (`102/478`) + `:app:assembleRelease` R8 + `check_design.sh` (`0`) + `verificar-mapa.js` | Fechado (`e62-fechada`) |
| **RF-211..RF-215, RNF-67** | E63 | `E63ChatExhaustiveCoverageTest` (`5/5`) + bateria ao vivo OpenRouter/OpenCode + inferência real `Qwen3-1.7B` / `gemma-3-1B` (`llama.cpp`) + suíte completa (`103/483`) + `check_design.sh` (`0`) + `verificar-mapa.js` | Fechado (`e63-fechada`) |
| **RF-216** | E64 | Sanitização GGUF (`<think>`, preâmbulos meta, eco verbatim multi-palavra) e prompt compacto direto em `ContextPackBuilder` / `NativeLlmManager` / `LLMManager` | `E64LlmAndContinuousTetrisTest.parte1_sanitizeNativeTutorReply_stripsThinkPreamblesAndUserEcho` + bateria GGUF real | Fechado (`e64-fechada`) |
| **RF-217** | E64 | `LLMManager.generateReplyHints` com exemplo PT-BR explícito e parsing resiliente (`<think>`, Markdown e array top-level) | `E64LlmAndContinuousTetrisTest.parte1_generateReplyHints_...` + bateria GGUF real | Fechado (`e64-fechada`) |
| **RF-218** | E64 | Fallback automático em `OpenAiCompatLlmBackend` / `FallbackChain` para `HTTP 200` com conteúdo útil vazio preservando `primaryFailure` | `E64LlmAndContinuousTetrisTest.parte1_openAiCompatBackend_http200EmptyOrThinkOnly_...` | Fechado (`e64-fechada`) |
| **RF-219** | E64 | Peças contínuas unificadas no Vocab Tetris (mini preview, board expandido e backdrop translúcido), preenchimento único `0..12`, `widestRun` e hitboxes completos | `E64LlmAndContinuousTetrisTest.parte2_*` + `VocabTetrisChatGameBoyUiE51Test` + `E59ConversationTetrisAndUiHygieneTest` + PNGs comparativos | Fechado (`e64-fechada`) |
| **RNF-68** | E64 | Design System Liquid Glass (`check_design.sh = 0`), Mapa (`verificar-mapa.js = 0`), zero segredos e regressão integral | Suíte Gradle completa (`0` falhas) + APK debug + varredura zero segredos | Fechado (`e64-fechada`) |

---

### Requisitos da Etapa E65 (`RF-220..RF-225`, `RNF-69..RNF-70`) — Conteúdo Exclusivo por Chat, Anexos Múltiplos & Guarda de Idioma

| ID | Etapa | Nome do Requisito | Descrição & Critério de Aceite |
| :--- | :---: | :--- | :--- |
| **RF-220** | E65 | Correção do Vínculo ao Chat Atual em `AddContentSheetDialog` | Invocar `onUploadDocumentClick`, `onPasteTextClick`, `onSelectExistingDocument` e `onExternalLlmSyncClick` antes de `onDismiss()` para que `armAttachNextImportToActiveConversa()` não seja desarmado antes da importação; garantir que a importação armada sempre anexe ao chat ativo (criando conversa padrão apenas se vazio) sem abrir outra conversa. |
| **RF-221** | E65 | Entrada Exclusiva de Documentos e Texto Colado por Chat (Limpeza do Léxico) | Remover o botão inline de colar texto e o diálogo local de colagem de `LexicoScreen.kt`; o estado vazio do Léxico e a ação `CAPTURE_FIRST_TEXT` redirecionam para a aba Conversa abrindo o modal de adicionar conteúdo armado para o chat ativo (`lexico_empty_add_content_btn`). Workspaces de Plugins permanecem independentes. |
| **RF-222** | E65 | Múltiplos Anexos N:N por Chat, Desvinculação & RAG Multi-Documento | Permitir associar múltiplos documentos/textos a cada chat via `conversa_documentos`; atualizar `ChatRepository.desassociarDocumento` para promover o próximo documento restante para `primaryDocumentId` ou restaurar `mode = "FREE_CHAT"` quando vazio; implementar `DocumentContextRetriever.retrieveMultiple` respeitando orçamento de contexto (`<= 2.400` local / `<= 6.500` nuvem) entre até 4 documentos anexados. |
| **RF-223** | E65 | Reaproveitamento de Materiais & Remoção de LLM Externa do Modal do Chat | Quando aberto pelo chat, `AddContentSheetDialog` oculta `add_content_external_llm_btn` (`onExternalLlmSyncClick = null`, preservado em Ajustes) e exibe a seção `"Já importados em outros chats"` (`add_content_reusable_section` / `add_content_reuse_doc_<id>`) com itens `>= 48dp` para vincular materiais existentes sem reimportar. |
| **RF-224** | E65 | Descoberta Dupla em Chat Novo & Gestão de Anexos no Chat | Exibir CTA evidente no estado vazio de chat novo (`chat_empty_attach_material_btn`, preservando `chat_empty_editorial_greeting`), destacar `chat_attach_button` no compositor com badge numérico de anexos, exibir faixa `chat_attached_docs_strip` acima do compositor quando houver anexos e oferecer listagem, adição e desvinculação individual (`chat_attached_docs_section`, `chat_session_add_content_btn`, `chat_detach_doc_<id>`) no modal da sessão. |
| **RF-225** | E65 | Guarda de Idioma e Proteção do Léxico Global | Ao anexar documento/texto ao chat, nunca alterar silenciosamente `conversas.targetLanguage`; quando o idioma detectado com confiança diferir do idioma ativo do chat, indexar apenas como contexto (`extractToLexicon = false`) sem inserir palavras no Léxico global do idioma do chat e exibir banner discreto (`chat_doc_lang_mismatch_banner`) com ações `>= 48dp` para manter ou trocar o idioma da sessão. |
| **RNF-69** | E65 | Design System Liquid Glass, WCAG 2.2 AA & Dual Verification Geométrica | Todos os novos botões, chips e itens respeitam `theme.colors.*`, `LocalLexiTokens.current`, alvos `>= 48dp`, `bouncingClickable`, zero sobreposição geométrica em viewport `360dp`, zero violações novas em `scripts/check_design.sh` e atualização do mapa (`verificar-mapa.js = EXIT 0`). |
| **RNF-70** | E65 | Cobertura Automatizada E65 & Regressão Integral | Suíte `E65ChatContentAttachmentsTest` cobrindo `RF-220..RF-225` + verificação geométrica anti-sobreposição, `:app:compileDebugKotlin`, `:app:testDebugUnitTest` completo sem falhas e tag `e65-fechada`. |

### Matriz de Rastreabilidade — Etapa E65

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :--- |
| **RF-220..RF-225** | E65 | `E65ChatContentAttachmentsTest` (`6/6`) + `ConversaCleanStartAndBilingualMirrorE39Test` + `E55UxSimplificationTest` + `DocumentArchitectureAndMigrationI02Test` | Fechado (`e65-fechada`) |
| **RNF-69..RNF-70** | E65 | `E65ChatContentAttachmentsTest` (Dual Verification `360dp`) + `scripts/check_design.sh` (`0`) + `node scripts/verificar-mapa.js` (`46` nós / `59` conexões) + `:app:testDebugUnitTest` (`105` suítes / `494/494`) | Fechado (`e65-fechada`) |

---

### Requisitos da Etapa E66 (`RF-226..RF-229`, `RNF-71`) — Preenchimento Líquido com Gravidade no Vocab Tetris

| ID | Etapa | Nome do Requisito | Descrição & Critério de Aceite |
| :--- | :---: | :--- | :--- |
| **RF-226** | E66 | Física Líquida por Gravidade Real & Conservação de Área | Orientar a superfície do preenchimento (`0..12` usos) perpendicularmente ao vetor de gravidade na tela via `Sensor.TYPE_GRAVITY` (com fallback `Sensor.TYPE_ACCELEROMETER`, compensação de rotação `ROTATION_0/90/180/270` e deadzone para aparelho plano), conservando a fração real de área preenchida (`< 1,5%` de desvio) em todos os 7 tetrominós (`I, O, T, L, J, S, Z`) de `0°` a `360°`, com oscilador amortecido de balanço (*slosh*) e onda suave que estabiliza em repouso. |
| **RF-227** | E66 | Aplicação no Tabuleiro Expandido, Mini Preview & Respeito a Reduzir Movimento | Aplicar o preenchimento líquido dinâmico e menisco sutil no **tabuleiro expandido** (`VocabTetrisBoardGrid`), no **mini preview** (`VocabTetrisMiniPreviewGrid`) e no **fundo translúcido** (`VocabTetrisTranslucentBackdrop`), compartilhando um único listener em `ConversaScreen`; quando `LocalReducedMotion == true` ou não houver sensor disponível, reverter automaticamente para o preenchimento estático vertical (`STATIC_DOWN`). |
| **RF-228** | E66 | Toggle `"Líquido com gravidade"` em `Ajustes > Aparência` | Adicionar preferência persistida `KEY_TETRIS_LIQUID_GRAVITY_ENABLED` (padrão `true`) em `UiPreferencesRepository`, exposta via `BaseViewModel.tetrisLiquidGravityEnabled` / `setTetrisLiquidGravityEnabled` e controle `Switch` (`switch_tetris_liquid_gravity_enabled`) com alvo de toque `>= 48dp` em `TetrisAppearanceSlotCard`. |
| **RF-229** | E66 | Carga Imediata do Tabuleiro Tetris no 1º Idioma (`setTargetLanguage`) | Invocar `vocabTetrisRepository.loadOrCreateBoard(...)` também dentro de `BaseViewModel.setTargetLanguage` quando `normalized != null` e `_isTetrisEnabled.value == true`, eliminando o atraso em instalação limpa observado após escolher o primeiro idioma. |
| **RF-230** | E66 | Registro de Problemas Inline em `Ajustes → Dados` | Restaurar o acesso ao registro de erros e métricas (`DiagnosticsCenterSection`) como seção recolhível inline `"Registro de problemas"` (`data_diagnostics_log_row`, `>= 48dp`) dentro de `DataSettingsSummaryCard` logo abaixo de `"Privacidade e retenção"`, mantendo `scripts/check_design.sh = 0` e zero sobreposição em `360dp`. |
| **RNF-71** | E66 | Zero Recomposição por Sensor, Ciclo de Vida Seguro, Design System & Dual Verification | Ler `GravityLiquidState` apenas dentro do `Canvas` (zero recomposição por frame), registrar/desregistrar `SensorEventListener` exclusivamente entre `ON_RESUME` e `ON_PAUSE`/`onDispose`, suspender loop de onda em repouso (`isSettled()`), manter `scripts/check_design.sh = 0`, `node scripts/verificar-mapa.js = 0`, Dual Verification (`360dp`, 16/16 peças BOM, zero sobreposição) e validação visual em PNGs multi-ângulo. |

### Matriz de Rastreabilidade — Etapa E66

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-226..RF-230** | E66 | `E66TetrisLiquidGravityTest` (`7/7`: rotações, área `0°..360°`, slosh, `360dp` BOM `16/16`, switch, `setTargetLanguage` e `"Registro de problemas"` inline em Dados) + `E60SettingsDrawerAndAutoDetectTest` (`8/8`) | Verificado / Aguardando decisão git (`e66-fechada`) |
| **RNF-71** | E66 | `E66TetrisLiquidGravityTest` (Dual Verification `360dp`) + `scripts/check_design.sh` (`0`) + `node scripts/verificar-mapa.js` (`49` nós / `65` conexões) + `:app:assembleDebug` (`app-debug.apk` `117.504.206` B) + `e66_tetris_liquid_gravity_angles.png` | Verificado / Aguardando decisão git (`e66-fechada`) |

### Requisitos da Fase 6 (Relatório 2026-12-12)

| ID | Etapa | Título | Critério |
| :--- | :---: | :--- | :--- |
| **RF-231** | F6 | Vocabolario: busca, filtros e auto-teste | Contrato em ADR-0059: busca bidirecional, filtros por nível/favoritos/difíceis, auto-teste PT/alvo. |
| **RF-232** | F6 | Imitazione: avaliação fonética | Contrato em ADR-0060: pontuação 0–100% e IPA; XP efêmero de sessão. |
| **RF-233** | F6 | Dialoghi: cenários offline | Contrato em ADR-0061: templates locais costurados aos lemas, sem LLM. |
| **RF-234** | F6 | Leitor Curado: extração de até 10 palavras | Contrato em ADR-0062: acervo local curado e extração para o léxico com enriquecimento PL2. |
| **RF-235** | F6 | Roleplay Socrático: cobertura de alvo | Contrato em ADR-0063: cobertura exibida, sem `AUDIO_MIC`, aceita tema/palavras do chat. |
| **RF-236** | F6 | Contos Graduados: seleção por dificuldade | Contrato em ADR-0064: `recentWords` primeiro, depois retenção/lapsos/vencimento. |
| **RF-237** | F6 | Shadowing Lab: treino e avaliação | Contrato em ADR-0065: modelo TTS, gravação e avaliação com limiar 80. |

| **RF-238** | F6 | Botão "Reportar resposta" e Room v18 | Botão na bolha do tutor grava motivo/data no Room v18, backup v2, Ajustes › Dados e evento `USER-REPORTED-REPLY`. |

| **RF-239** | F6 | C9 parte 2: regeneração automática on-device | Em `NATIVE`/`OLLAMA` loopback, resposta fora do idioma-alvo dispara 1 regeneração reforçada silenciosa com sinal de reset de streaming e toggle `switch_native_language_regen`. |

| **RF-240** | F6 | PL4b: intenção no chat abrindo plugin com payload | `ChatIntentDetector` reconhece pedido explícito antes de chamar o LLM, confirma na faixa `chat_intent_banner` e envia `PluginLaunchContext` (`recentWords`, `topicHint`, `sourceIntentText`) aos workspaces. |

| **RF-241** | F6 | D4: App Startup, StrictMode debug e Baseline Profile | `DiagnosticsInitializer`, `I18nInitializer` e `ClarityInitializer` via `androidx.startup`, `StrictMode` com `penaltyLog()` apenas em `BuildConfig.DEBUG`, `pluginRegistry` lazy no `BaseViewModel`, `testTagsAsResourceId = true` na raiz e módulo `:baselineprofile`. |

| **RF-242** | F6 | A8: Migração Escrita/Dashboard/Canvas para Design System e lint estendido | Tokens `LocalLexiTokens.current` e `theme.colors.*` aplicados em `WritingLabScreen`, `VocabularyProgressDashboard` e `DrawingCanvas` (0 `testTag`s removidos), exportação OCR preto-no-branco isolada em `core/ocr/InkExport.kt` e `scripts/check_design.sh` estendido para `RoundedCornerShape(N.dp)` e `Color.White/Black`. |

### Matriz de Rastreabilidade — Fase 6

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-231..RF-237** | F6 | `AllTwelvePluginsEndToEndTest` + `PluginsMultiLanguageE21Test` | Verificado (`5/5` OK) |
| **RF-238** | F6 | `Fase6ReportarRespostaTest` + `DocumentArchitectureAndMigrationI02Test` | Verificado (`20/20` OK) |
| **RF-239** | F6 | `Fase6C9RegenIdiomaTest` + `Fase5QualidadeTest` + `Fase1ChatConfiavelTest` | Verificado (`21/21` OK) |
| **RF-240** | F6 | `Fase6PL4bChatIntentTest` + `Fase3PluginsIntegradosTest` | Verificado (`7/7` OK) |
| **RF-241** | F6 | `Fase6D4StartupTest` + `:baselineprofile:compileBenchmarkKotlin` | Verificado (`3/3` OK) |
| **RF-242** | F6 | `Fase6A8DesignSystemTest` + `scripts/check_design.sh` | Verificado (`4/4` OK) |

---

### Requisitos da Etapa E1 (Novo Formato de Resposta do Tutor — `RF-243..RF-248`)

> **Modo:** `/auto-process` (recomendações `C1:a, C2:a, C3:a, C4:a, C5:a, G1:a, G2:a, K1:a` aprovadas pelo usuário em 12/12/2026)

| ID | Etapa | Título | Critério |
| :--- | :---: | :--- | :--- |
| **RF-243** | E1 | 1ª linha da resposta: reformulação natural | `ContextPackBuilder` instrui que a 1ª linha da resposta seja a reformulação natural, contemporânea e idiomática do que o aluno quis dizer no idioma-alvo (sem explicações gramaticais extensas, sem saudações prévias e sem repetir a frase errada; mantendo-a se já estiver correta, inclusive traduzindo a intenção se o aluno escrever em português). |
| **RF-244** | E1 | Bloco superior discreto na bolha da IA | `ChatRepository` armazena a 1ª linha em `correctedText` da mensagem da IA e `texto` apenas com o corpo conversacional (TTS lê só `msg.text`); `AiMessageBubble` exibe a 1ª linha no topo com borda lateral/fundo sutil via tokens do Design System e sem duplicação na `UserMessageBubble`. |
| **RF-245** | E1 | Tradução por clique direto na frase | `buildSentenceTranslationPairs` divide resposta e tradução por frase; `globalShowTranslations` inicia como `false`; tocar na frase (incluindo a 1ª linha quando traduzida) alterna exibir/ocultar sua tradução sem botão/menu dedicado de tradução. |
| **RF-246** | E1 | Convivência WordDrop × clique na frase | `LinkAnnotation.Clickable` anexado apenas às palavras destacadas de glossário (`matchedBonus != null`); toques no restante da frase alternam a tradução. |
| **RF-247** | E1 | Dicas, Vocabulário e Glossário inicialmente oclusos | `TutorTab` com 3 abas recolhíveis na ordem **Dicas · Vocabulário · Glossário** (`tutor_tab_tip_*`, `tutor_tab_vocab_*`, `tutor_tab_glossary_*`), todas fechadas por padrão (`activeTab == null`) e altura >= 48dp. |
| **RF-248** | E1 | Verificação integral, Mapa e Design Check | Testes unitários/UI novos e atualizados passando, `scripts/check_design.sh` com 0 violações, `verificar-mapa.js` OK e tag `e1-tutor-format-fechada` criada sem push automático. |

### Matriz de Rastreabilidade — Etapa E1 (Novo Formato de Resposta do Tutor)

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-243..RF-247** | E1 | `E1TutorResponseFormatTest` (`4/4`) + `ConversaCleanStartAndBilingualMirrorE39Test` (`5/5`) + `E50PartCFeaturesTest` (`9/9`) + `E59ConversationTetrisAndUiHygieneTest` (`4/4`) + `E60WordDropBubbleAndPtBrPronunciationTest` (`6/6`) + `E63ChatExhaustiveCoverageTest` (`5/5`) + `ProgressiveChatAndPalaceE2ETest` (`10/10`) + `NativeRobustnessWarmupBatchTest` (`13/13`) | Verificado (`56/56`) |
| **RF-248** | E1 | `scripts/check_design.sh` (`0` violações) + `node scripts/verificar-mapa.js` + tag `e1-tutor-format-fechada` | Verificado |

---

### Requisitos da Etapa E2 (Navegação Ajustes, Voz Neural Gratuita, Fonética 11 Idiomas, UX Tradução & Karaoke — `RF-249..RF-256`)

> **Modo:** `/auto-process` (decisões `E2-1:a, E2-2:a, E2-3:a, E2-4:b` confirmadas pelo usuário em 13/12/2026)

| ID | Etapa | Título | Critério |
| :--- | :---: | :--- | :--- |
| **RF-249** | E2 | Saída explícita de Ajustes sem conversa prévia | `LexiTopBar` exibe botão `top_bar_back_to_chat_button` (`>= 48dp`) em `Você / Ajustes` para retornar à Conversa mesmo com 0 conversas; `BaseViewModel.startNewFreeConversa` também navega para a aba Conversa em fallback caso falte idioma configurado. |
| **RF-250** | E2 | Gerador de voz neural padrão gratuito (`EDGE_FREE`) | `OnlineTtsProvider.EDGE_FREE` ativo de fábrica (`TtsSettings` default) com cliente nativo `EdgeNeuralTtsClient` (protocolo Edge `Sec-MS-GEC v2` + `WordBoundary`), as 3 vozes do `nexomente` em `pt-BR` e vozes neurais nativas dedicadas para todos os 11 idiomas de estudo, com fallback transparente para `Piper` e `Android TTS`. |
| **RF-251** | E2 | Melhoria estrutural do "Como falar" nos 11 idiomas | `PtBrPhoneticFallback` cobre todos os 11 idiomas selecionáveis (`it, en, es, fr, de, pt, nb, ru, ja, zh, th`), `LLMManager.enrichWordCardJson` injeta regras fonéticas específicas por idioma e `WordDropPopover` exibe leitura silabada PT-BR + transcrição nativa/IPA + dica articulatória legível. |
| **RF-252** | E2 | Tradução sob ícone abaixo do áudio e WordDrop global | `AiMessageTextContent` remove o clique no contêiner da frase (fim da sombra quadrada), restaura `WordDrop` em todas as palavras e posiciona o ícone de tradução (`ai_paragraph_toggle_*`, `>= 48dp`) diretamente abaixo do botão de áudio da frase (`ai_block_speak_button_*`) com `AnimatedVisibility` suave; botão global `chat_global_translation_toggle` removido. |
| **RF-253** | E2 | Organização do menu `⋯` e rodapé limpo | Ações `Reproduzir tudo`, `Copiar resposta`, `Repetir frase (Shadowing)` e `Regenerar resposta` consolidadas no menu `⋯` (`ai_overflow_menu_*`); rodapé visível mantém Favoritar, Reportar e `⋯`. |
| **RF-254** | E2 | Destaque suave da palavra durante áudio (Karaoke) | `EdgeNeuralTtsClient` (`WordBoundary`), `SystemTtsEngine` (`onRangeStart`) e `UnifiedAudioPlayer` (interpolação por duração em cache/Piper) emitem `SpokenWordHighlight`; `AiMessageTextContent` destaca suavemente a palavra ativa usando `theme.colors.accent` / `accentSoft` nos 6 temas. |
| **RF-255** | E2 | Controle visual do destaque em `Ajustes > Aparência` | Toggle `switch_audio_word_highlight_enabled` (`>= 48dp`, padrão `true`) persistido em `UiPreferencesRepository`. |
| **RF-256** | E2 | Verificação integral E2, Mapa e Design System | Suíte `E2NavigationTtsPhoneticsUiTest` + regressão relacionadas verdes, `docs/MAPA.md` e `docs/mapa.json` atualizados (`verificar-mapa.js = EXIT 0`), `0` violações de Design System e tag local `e2-ux-tts-phonetics-fechada`. |

### Matriz de Rastreabilidade — Etapa E2

| Requisito | Etapa | Teste Alvo | Status |
| :--- | :---: | :--- | :---: |
| **RF-249..RF-255** | E2 | `E2NavigationTtsPhoneticsUiTest` (`6/6`) + `E1TutorResponseFormatTest` (`4/4`) + `ConversaCleanStartAndBilingualMirrorE39Test` (`5/5`) + `E50PartCFeaturesTest` (`9/9`) + `E59ConversationTetrisAndUiHygieneTest` (`4/4`) + `E60WordDropBubbleAndPtBrPronunciationTest` (`6/6`) + `E63ChatExhaustiveCoverageTest` (`5/5`) + `ProgressiveChatAndPalaceE2ETest` (`10/10`) + `FocusHierarchyAndCalmScaleE38Test` (`3/3`) + `MasterPatternsE43Test` (`7/7`) + `MicroInteractionsE40Test` (`7/7`) + `speech.*` (`10/10`) + `core.tts.*` | Verificado (`76/76`) |
| **RF-256** | E2 | `DESIGN_VIOLATIONS=0` (`check_ds.mjs`) + `node scripts/verificar-mapa.js` (`59` nós, `75` conexões) + tag `e2-ux-tts-phonetics-fechada` | Verificado |
