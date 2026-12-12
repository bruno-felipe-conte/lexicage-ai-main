# ADR 0003: Reformulação Visual com Liquid Glass e Remoção de Artefatos de Teste

## Status
Aceito e em implementação (/plan).

## Contexto
Durante a fase de exploração visual, foram geradas e enviadas provas de conceito em HTML contendo tanto a linguagem visual de "Cilindro de Vidro com Água" quanto bancadas interativas de teste óptico (sliders de `feDisplacementMap`, simulação de raios com lentes e telemetria de calibração).
Na avaliação do usuário, esses controles de laboratório não devem existir no aplicativo real: o produto é uma ferramenta séria de aprendizado de idiomas que deve possuir suas 5 abas reais (**Léxico, Conversa, Escrita, Ajustes, Plugins**) integralmente preservadas em suas funções, porém reformuladas visualmente com base na estética de cilindro translúcido com água e nas 6 paletas de cores.

## Decisão
1. **Exclusão de Qualquer Elemento de Teste:** Nenhuma bancada óptica, indicador de refração em pixel ou diagrama de raios será incluído nas telas do produto.
2. **Criação do `LexiGlassBottomDock` Flutuante:** Substituir a `NavigationBar` retangular clássica por uma cápsula flutuante suspensa (`rounded = 28.dp`), com material translúcido vítreo, contorno iluminado sutil e indicador elástico deslizante (`sliding squircle pill`) entre as abas (`lexico`, `conversa`, `escrita`, `ajustes`, `plugins`).
3. **Refatoração da Aba Conversa:**
   - Balão do Tutor em `LexiSurfaceCard` perolado com destaques de lemas em chips translúcidos.
   - Balão do Usuário em cápsula de gradiente de alto contraste baseado no `theme.colors.accent`.
   - Floating Input Bar flutuante suspensa logo acima do dock inferior, com botão de envio e gravação push-to-talk tátil.
4. **Refatoração das Demais Telas:** Padronização dos cartões em Léxico, Escrita, Ajustes e Plugins utilizando os tokens de superfície translúcida, raios orgânicos e reflexos suaves inspirados na água.
5. **Preservação de Contratos:** Todos os `testTag`s, ViewModels, DAOs, e modelos de dados permanecem rigorosamente inalterados.

## Consequências
- **Positivas:** Interface elegante, limpa e de nível internacional (Apple HIG + Liquid Glass), sem qualquer poluição residual de testes; navegação tátil altamente responsiva e confortável.
- **Negativas / Cuidados:** Necessidade de gerenciar `WindowInsets.navigationBars` e `WindowInsets.ime` para que o dock flutuante e a floating input bar não sobreponham o conteúdo rolável nem fiquem atrás do teclado virtual.
