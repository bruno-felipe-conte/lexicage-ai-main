# ADR 0005: Padronização e Portabilidade do Design System Liquid Glass Multiplataforma

## Status
Aceito e em planejamento (/plan).

## Contexto
O design system do **LexiCage AI**, fundamentado na metáfora do **Cilindro Translúcido com Água Dentro (Liquid Glass)** e nas **6 paletas dinâmicas** (3 claras e 3 escuras), atingiu maturidade, estabilidade de layout e conformidade total (baseline zero de violações em `scripts/check_design.sh`).
Entretanto, essa identidade visual estava restrita ao ecossistema Android nativo (Jetpack Compose) e acoplada ao código interno do aplicativo. Para permitir que novos projetos, extensões web (React/Tailwind) e clientes iOS (SwiftUI) herdem exatamente a mesma estética, ergonomia tátil e sofisticação visual sem retrabalho, torna-se necessário formalizar uma arquitetura de portabilidade canônica.

## Decisão
1. **Formalização da Arquitetura Óptica em 4 Camadas:**
   - Desacoplar a física do Liquid Glass em 4 camadas independentes de plataforma: (1) Desfoque translúcido perolado (`backdrop-filter` / `BlurEffect`), (2) Menisco luminoso superior (`borderLight` / `LinearGradient`), (3) Borda perimetral hairline volumétrica e (4) Microinteração de mola elástica (*Spring Physics*).
2. **Matriz Canônica dos 6 Temas Dinâmicos:**
   - Exportar a tabela canônica com os valores hexadecimais imutáveis dos 3 modos claros (*Cupertino Pure Light*, *Pergaminho & Âmbar Editorial*, *Sálvia Nórdico Minimal*) e dos 3 modos escuros (*Espresso Dark Edition*, *Midnight Obsidian*, *Floresta Nórdica & Sálvia Escura*), com contrastes certificados sob **WCAG 2.2 AA**.
   - Estabelecer a regra de **Inversão Óptica do Menisco**: no tema claro, a luz superior é reflexiva/branca translúcida; no tema escuro, o menisco emite refração volumétrica da cor de acento com leve transparência.
3. **Criação do Starter Kit Multiplataforma de 3 Componentes Essenciais:**
   - Fornecer código idiomático, autocontido e pronto para copiar e colar para **Jetpack Compose (Android)**, **Tailwind CSS + HTML (Web)** e **SwiftUI (iOS)** dos três elementos-chave:
     - *Floating Liquid Dock* (cápsula inferior com indicador de gota deslizante).
     - *Liquid Glass Card* (superfície translúcida com menisco luminoso).
     - *Floating Input Bar* (barra de entrada vítrea para digitação e ações táteis).
4. **Proibição Inegociável de Bancadas de Teste:**
   - Nenhum snippet ou documentação de transferência conterá controles de refração, sliders de calibração ou ferramentas de laboratório. O design exportado é 100% voltado para produtos reais de produção.

## Consequências
- **Positivas:** Qualquer novo aplicativo (mobile, web ou desktop) pode ser construído em minutos com a mesma estética refinada do LexiCage AI; zero dependências de bibliotecas externas pesadas; manutenção da consistência de marca.
- **Negativas / Cuidados:** Desenvolvedores web e iOS devem garantir o suporte adequado a `backdrop-filter` e `.ultraThinMaterial`, mantendo fallbacks sólidos de opacidade para navegadores ou hardwares legados.
