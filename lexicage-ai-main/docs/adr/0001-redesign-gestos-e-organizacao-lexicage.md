# ADR 0001: Arquitetura de Gestos no Canvas de Escrita e Reorganização Modular de Telas

## Contexto
O LexiCage AI foi exportado com código funcional em Jetpack Compose, mas apresentava fricções críticas:
1. `DrawingCanvas.kt` utilizava a função padrão `detectDragGestures()`, que descarta toques rápidos sem arrasto (como pontos de pontuação ou pingos nos "i") e impede o gesto de pan com dois dedos para navegar no espaço de escrita.
2. A tela `AjustesScreen.kt` acumulava mais de 1.250 linhas em um único scroll monolítico, dificultando a configuração de IA e temas.
3. A inicialização carregava dados mockados mesmo quando o usuário desejava um app limpo.

## Opções Avaliadas
- **Opção 1 (Simples):** Manter `detectDragGestures` e adicionar um botão de "Inserir Ponto" e barras de rolagem convencionais.
  - *Desvantagem:* Experiência de escrita não natural para caneta stylus/dedo e invasiva visualmente.
- **Opção 2 (Canônica / Escolhida):** Reescrever o tratador de gestos do `DrawingCanvas` com `awaitPointerEventScope` de baixo nível, diferenciando:
  - 1 ponteiro (Stylus ou Dedo único): ciclo Down -> Move -> Up. Se percorrido < touchSlop, registra ponto com diâmetro `strokeWidth`.
  - 2 ponteiros simultâneos: entra em modo de Pan / Navegação bidirecional na folha sem traçar riscos.
  - Modularizar `AjustesScreen` e `PluginStoreScreen` em sub-abas limpas (Segmented Tabs).
  - Transformar o carregamento forçado do *"Il Gattopardo"* em um botão de ação de Empty State ("Testar com texto de exemplo").

## Decisão
Implementar a **Opção 2**:
1. Gestos multi-touch customizados com `awaitPointerEventScope` no Compose.
2. Renderização explícita de `drawCircle` para traços de ponto único no Canvas e no exportador Bitmap.
3. Empty states expressivos para documentos e escrita.
4. Navegação animada via `AnimatedContent` no `MainActivity`.

## Consequências
- Escrita fluida e autêntica tanto para stylus quanto toque.
- App abre limpo e sem poluição, com possibilidade de demonstrar o valor sob demanda do usuário.
- Interface visualmente organizada, responsiva e alinhada às diretrizes do Material 3.
