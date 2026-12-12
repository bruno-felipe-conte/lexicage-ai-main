# ADR-0007: Transição do Liquid Glass Flutuante para Arquitetura "Atelier Editorial Ancorado" (Etapa 8)

- **Status:** Proposto (em aprovação via `/plan`)
- **Data:** 21/11/2026
- **Decisores:** Produto & Engenharia (LexiCage AI)
- **Substitui parcialmente:** [ADR-0003](0003-liquid-glass-dock-e-reformulacao-visual.md) e [ADR-0005](0005-padronizacao-portabilidade-liquid-glass-multiplataforma.md) no que tange a barras flutuantes em overlay e efeitos de vidro translúcido/menisco.

---

## 1. Contexto e Problema

Ao inspecionar o aplicativo `lexicage-ai-v1.4.5-debug.apk` rodando ao vivo no emulador Android real (`Medium_Phone_API_37.0`, `1080x2400`, `enableEdgeToEdge()`), constatamos que a abordagem de **barras flutuantes translúcidas em overlay** (`LexiTopBar`, `LexiGlassBottomDock` e `LexiGlassInputBar` com alpha `0.72f–0.76f`, menisco d'água e gradientes volumétricos) introduziu problemas reais de ergonomia e legibilidade:

1. **Colisão e Sobreposição de Cabeçalhos (`zIndex(10f)`):** Quando há plugins fixados na `LexiTopBar`, a altura da barra cresce dinamicamente (`~166.dp` considerando a barra de status), sobrepondo os seletores superiores (`Lista & Pareto` vs. `Palácio da Memória`), a sub-barra de controles da `ConversaScreen` e o título do `WritingLabScreen`.
2. **Ruído Visual sob Rolagem:** Como o Jetpack Compose sem blur nativo multi-camada renderiza superfícies translúcidas via `alpha`, o texto que rola por trás da `LexiTopBar`, da `LexiGlassInputBar` e do `LexiGlassBottomDock` cria interferência óptica (texto sobre texto), prejudicando a leitura focada exigida por um app literário e de idiomas.
3. **Diretrizes `/appllama-app-design-skill` (Anti-Slop & Native Fidelity Laws):**
   - *Anti-Slop Law #1 & #4:* Evitar glassmorphism generalizado em todos os cartões e barras; travar uma escala de raios limpa e consistente (`16.dp` para cards, `12.dp` para botões/inputs/segmented controls, `8.dp` para badges/chips).
   - *Native Fidelity Law #8 & #9:* Barras de navegação superior e inferior pertencem à estrutura do `Scaffold` (ancoradas com `innerPadding` exato e divisor hairline `1.dp`), garantindo que a área útil de conteúdo nunca colida com o chrome de navegação.

---

## 2. Opções Consideradas

### Opção 1: Manter o Liquid Glass Flutuante e apenas aumentar os paddings fixos das telas
- **Prós:** Menor alteração de código.
- **Contras:** Continua gerando ruído de texto passando por trás das barras semi-transparentes durante a rolagem e mantém o visual de "botões flutuantes de vidro" que o usuário avaliou que não ficou bom.

### Opção 2 (⭐ Escolhida): Arquitetura "Atelier Editorial Ancorado" (Superfícies Sólidas + Scaffold Estruturado + 6 Temas Preservados)
- **Prós:**
  - **Zero sobreposição estrutural:** `Scaffold` Material 3 nativo onde `topBar` (`LexiTopBar`) e `bottomBar` (`LexiGlassBottomDock` reestilizado como barra de navegação editorial sólida ancorada) entregam `innerPadding` exato para todas as 5 abas (`LexicoScreen`, `ConversaScreen`, `WritingLabScreen`, `AjustesScreen`, `PluginStoreScreen`).
  - **Superfícies Sólidas de Alto Contraste:** `surfaceTranslucent` e `surfaceModalTranslucent` passam a resolver para cores 100% opacas (`colors.surface` / `colors.card`), eliminando meniscos artificiais (`drawBehind`) e bordas de vidro furta-cor, substituídos por **bordas hairline sólidas (`1.dp`, `colors.border`)** e elevação sutil (`0.dp–2.dp`).
  - **Preservação Integral dos 3 Modos Claros e 3 Modos Escuros:**
    - **Claros:** *Cupertino Pure*, *Pergaminho & Âmbar*, *Sálvia Nórdico*.
    - **Escuros:** *Espresso Dark*, *Midnight Obsidian*, *Floresta Nórdica*.
  - **Preservação de 100% dos `testTag`s e assinaturas de componentes:** Nenhum teste unitário ou E2E quebra.

---

## 3. Decisão

Adotar a **Opção 2 — Atelier Editorial Ancorado**, atualizando:
1. [`LexiDesignTokens.kt`](../../app/src/main/java/com/example/ui/theme/LexiDesignTokens.kt):
   - Escala de cantos travada (*Shape Lock*): `radiusSmall = 8.dp`, `radiusMedium = 16.dp`, `radiusLarge = 16.dp`, `radiusModal = 20.dp`. **Revisada em dez/2026 — ver seção 5.**
   - Superfícies sólidas (`alpha = 1.0f`): `surfaceTranslucent = c.surface`, `surfaceModalTranslucent = c.card`, `borderHairline = 1.dp`.
2. [`LexiDesignComponents.kt`](../../app/src/main/java/com/example/ui/components/LexiDesignComponents.kt):
   - `Modifier.lexiWaterMeniscus` torna-se no-op limpo (`this`) para não desenhar reflexos de água.
   - `LexiSurfaceCard`: fundo sólido `colors.card`, borda limpa `1.dp` (`colors.border` ou `colors.accent` quando destacado), raio `16.dp`.
   - `LexiSegmentedControl`: container retangular contínuo (`12.dp`) com fundo `colors.surface`, item ativo em `colors.card` com borda `1.dp` e altura mínima `48.dp`.
   - `LexiGlassBottomDock`: barra de navegação inferior **ancorada** de largura total (`fillMaxWidth()`), fundo sólido `colors.surface`, divisor superior `1.dp` (`colors.border`), indicador ativo em pílula `12.dp` com `colors.accentSoft` e sem animação de slide entre abas (*Motion Law: Tabs are peers*).
   - `LexiGlassInputBar`: dock de entrada **ancorado** na base da `ConversaScreen` com fundo `colors.surface`, divisor superior `1.dp` (`colors.border`), campo de texto sólido `colors.card` (`12.dp`) e botões táteis de `48.dp` (`12.dp` rounded).
3. [`LexiTopBar.kt`](../../app/src/main/java/com/example/ui/LexiTopBar.kt):
   - Cabeçalho editorial sólido ancorado no topo (`colors.surface` com `statusBarsPadding()`), divisor inferior `1.dp` (`colors.border`), sem sombra flutuante nem menisco.
4. [`MainActivity.kt`](../../app/src/main/java/com/example/MainActivity.kt) e Telas (`LexicoScreen`, `ConversaScreen`, `WritingLabScreen`, `AjustesScreen`, `PluginStoreScreen`):
   - Layout estruturado em `Column` / `Scaffold` onde `LexiTopBar` fica no topo, o conteúdo central ocupa `Modifier.weight(1f)` (sem paddings mágicos hardcoded de `78.dp`/`82.dp`/`120.dp`/`128.dp` que causavam sobreposição!) e `LexiGlassBottomDock` fica ancorado na base com `navigationBarsPadding()`.

---

## 4. Consequências

- **Positivas:** Eliminação definitiva de qualquer colisão/sobreposição entre a barra superior, o conteúdo das 5 abas e a barra inferior; legibilidade editorial cristalina nos 3 temas claros e 3 escuros; performance máxima de GPU (sem `alpha` compositing multi-camada sobre listas roláveis); aderência total ao `/appllama-app-design-skill`.
- **Negativas / Trade-offs:** Descontinuação do efeito visual de vidro translúcido flutuante da Etapa 5, documentada neste ADR e refletida em `docs/02-roadmap.md` e `docs/03-arquitetura.md`.

---

## 5. Atualização (dez/2026): Shape Lock revisado, ColorScheme completo e 7º tema

- **Status:** Aceito (relatório de design/UX, prompt P6 + parte de P15).
- **Motivo:** a escala anterior tinha degraus repetidos (`radiusMedium = radiusLarge = 16.dp`) e uma "pílula" de `12.dp` que não era pílula; o `MaterialTheme` não recebia `shapes`, então componentes M3 (diálogos, menus, sheets) usavam os raios padrão; e ~200 `RoundedCornerShape(N.dp)` literais (10/14/18/999) fugiam da escala.
- **Nova escala (Shape Lock v2)** em [`Shape.kt`](../../app/src/main/java/com/example/ui/theme/Shape.kt) (`LexiShapes`, passado ao `MaterialTheme`) e em [`LexiDesignTokens.kt`](../../app/src/main/java/com/example/ui/theme/LexiDesignTokens.kt):

  | Slot M3 | Token | Raio | Uso |
  |---|---|---|---|
  | `extraSmall` | `radiusExtraSmall` | 8dp | badges, tags |
  | `small` | `radiusSmall` | 12dp | botões, campos, chips retangulares |
  | `medium` | `radiusMedium` | 16dp | cartões, balões |
  | `large` | `radiusLarge` | 24dp | sheets, painéis, composer |
  | `extraLarge` | `radiusModal` | 28dp | modais e diálogos |
  | — | `LexiPillShape` | `CircleShape` | pílulas e botões circulares |

  `radiusPill` foi mantido só por compatibilidade de API e vale `999.dp` (visualmente igual a `CircleShape`); código novo usa `LexiPillShape`. Migração dos literais (P7): `10→small`, `14/18→medium`, `999→CircleShape`.
- **ColorScheme completo:** `Theme.kt` passa a mapear todos os slots do M3 a partir do tema (`secondary`, `tertiary`, `error`, `surfaceContainer*`, `outlineVariant`, `inverse*`, `surfaceTint` transparente), com `on*` calculado por luminância (`onColorFor`).
- **7º tema "Agent Dark"** (escuro neutro estilo Antigravity, acento `#8AB4F8`) somado aos 3 claros e 3 escuros originais, e modo opcional "Seguir sistema" (`MyApplicationTheme(followSystem = true)`) que troca o tema pelo seu par de polaridade oposta sem alterar o comportamento padrão dos demais temas.
- **Consequências:** superfícies e bordas hairline continuam iguais; os cantos de cartões grandes, sheets e modais ficam mais suaves (24/28dp) e as pílulas viram cápsulas reais. Telas que ainda usam literais seguem funcionando até a migração do P7.