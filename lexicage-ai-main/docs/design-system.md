# Design System — Liquid Glass & Atelier Editorial Contemporâneo

Regras obrigatórias de desenvolvimento de UI no LexiCage AI. Decisões de origem: [ADR 0002](adr/0002-design-system-e-identidade-visual-lexicage.md) e [ADR 0003](adr/0003-liquid-glass-dock-e-reformulacao-visual.md). Verificação automática: `scripts/check_design.sh`.

> Regra de ouro: **nenhuma tela define visual próprio.** Cor, fonte, raio, espaçamento, elevação e movimento vêm dos tokens e dos componentes `Lexi*`. Se faltar algo, estenda o design system; não improvise na tela. Provas de conceito enviadas por usuários servem exclusivamente como referência visual: **NUNCA inclua elementos de bancada de testes, sliders de calibração ou controles de laboratório nas telas finais do app**.

## 1. Fontes da verdade (onde cada coisa vive)

| Assunto | Arquivo | API |
|---|---|---|
| Paleta de cores | [ThemeConfig.kt](../app/src/main/java/com/example/model/ThemeConfig.kt) | `theme.colors.*` (via `LocalLexiThemeConfig`) com suporte a 7 temas (`ThemeConfig.OFFICIAL_THEME_JSONS`) |
| Tokens estruturais | [LexiDesignTokens.kt](../app/src/main/java/com/example/ui/theme/LexiDesignTokens.kt) | `LocalLexiTokens.current` (raios, espaços, `densityScale`, `favorite`, `tetris*`, `thinkingGradient`) |
| Mapeamento Material 3 | [Theme.kt](../app/src/main/java/com/example/ui/theme/Theme.kt), [Shape.kt](../app/src/main/java/com/example/ui/theme/Shape.kt) | `MaterialTheme.colorScheme` (todos os slots derivados do tema, `onColorFor`), `MaterialTheme.shapes` (`LexiShapes`), `LexiPillShape` |
| Tipografia | [Type.kt](../app/src/main/java/com/example/ui/theme/Type.kt) | `LexiFonts.Reading / Ui / Mono`, `MaterialTheme.typography` (escala M3 completa), `LexiTextStyles.chatBody / chatMeta / chipLabel` (também `MaterialTheme.typography.chatBody` etc.) |
| Movimento | [MotionUtils.kt](../app/src/main/java/com/example/ui/theme/MotionUtils.kt) | `LexiMotion` (durações 150/300/500 ms, `Emphasized`, `springDefault`, `springPress`, `PressScale = 0.97`), `bouncingClickable`, `bounceClick`, `gentlePulse`, `LexiStaggeredReveal` |
| Componentes Base | [LexiDesignComponents.kt](../app/src/main/java/com/example/ui/components/LexiDesignComponents.kt) | `LexiSurfaceCard`, `LexiPillBadge`, `LexiSectionHeader`, `LexiSegmentedControl`, `LexiActionButton`, `LexiEmptyState` |
| Navegação por Drawer | [LexiNavigationDrawer.kt](../app/src/main/java/com/example/ui/components/LexiNavigationDrawer.kt), [LexiDrawerItem.kt](../app/src/main/java/com/example/ui/components/LexiDrawerItem.kt), [LexiProviderSelector.kt](../app/src/main/java/com/example/ui/components/LexiProviderSelector.kt), [LexiLanguageDrawerSelector.kt](../app/src/main/java/com/example/ui/components/LexiLanguageDrawerSelector.kt) | `LexiNavigationDrawerContent`, `LexiDrawerItem`, `LexiProviderSelector` (`composerMode` inline na E48), `LexiLanguageDrawerSelector` ([ADR 0057](adr/0057-gaveta-idiomas-e-modos-plugins-drawer.md)), `PERMANENT_DRAWER_MIN_WIDTH_DP`, `DRAWER_PANEL_WIDTH_DP` |
| Componentes Liquid Glass | [LexiDesignComponents.kt](../app/src/main/java/com/example/ui/components/LexiDesignComponents.kt) | `LexiGlassBottomDock`, `LexiGlassInputBar`, `LexiGlassModalContainer`, `lexiWaterMeniscus`, `lexiVolumetricGlassBorder` |

## 2. Identidade Visual (Atelier Editorial Ancorado & 7 Modos de Tema)

- **Metáfora & Evolução ([ADR 0007](adr/0007-transicao-liquid-glass-para-atelier-editorial-ancorado.md)):** Evolução da metáfora *Liquid Glass* para o padrão **Atelier Editorial Ancorado** em [LexiDesignTokens.kt](../app/src/main/java/com/example/ui/theme/LexiDesignTokens.kt). Superfícies 100% sólidas e ancoradas (`surfaceTranslucent = colors.surface`, `surfaceModalTranslucent = colors.card`, `meniscusHighlight = Color.Transparent`), bordas hairline `1.dp` (`cardElevatedBorder = colors.border`), escala de cantos travada (*Shape Lock* revisado, dez/2026: `MaterialTheme.shapes` = `extraSmall 8` / `small 12` / `medium 16` / `large 24` / `extraLarge 28` dp; tokens `radiusExtraSmall = 8.dp`, `radiusSmall = 12.dp`, `radiusMedium = 16.dp`, `radiusLarge = 24.dp`, `radiusModal = 28.dp`; pílulas em `CircleShape` via `LexiPillShape` — `radiusPill` ficou como alias legado de `999.dp`) e alvos interativos mínimos de `48.dp` (`touchTargetMin`).
- **Navegação Global:** Drawer lateral estilo Gemini (`LexiNavigationDrawerContent`, modal abaixo de `840.dp` e painel permanente colapsável a partir de `840.dp`) como padrão (`NavStyle.DRAWER`), com opção reversível para o `LexiGlassBottomDock` legado (`NavStyle.DOCK`) em Ajustes.
- **Hierarquia de Conversa:**
  - Balão do Tutor: `LexiSurfaceCard` alinhado à esquerda, com lemas-alvo destacados em pílulas dinâmicas.
  - Balão do Usuário: alinhado à direita com preenchimento sólido da cor de destaque (`accent`) e texto de alto contraste (`card` no claro / `background` no escuro).
  - Entrada de Texto: `LexiGlassInputBar` e `ChatInputBar` ([ConversaComposer.kt](../app/src/main/java/com/example/ui/ConversaComposer.kt)) em formato de cartão arredondado de contorno duplo em 2 andares (`tokens.radiusModal`, estilo Antigravity IDE): campo `BasicTextField` em 100% da largura no topo + linha de ações embutida na base (`+`, `LexiProviderSelector(composerMode = true)` à esquerda; Microfone + botão circular principal Hands-Free/Enviar/Parar à direita).
- **Matriz Oficial dos 7 Temas Dinâmicos (Conformidade WCAG 2.2 AA `>= 4.5:1` validada em `ThemeContrastAccessibilityTest`):**
  1. ☀️ **Cupertino Pure Light:** Apple HIG minimalista, branco puro (`#FFFFFF`), superfícies `#F5F5F7`, texto secundário `#5E5E63` e acento `#005BBF`.
  2. 📜 **Pergaminho & Âmbar Editorial:** Clássico aquecido, fundo papel pergaminho (`#FCF9F3`), texto castanho escuro (`#1C1C18`), acento `#A34A08` e sucesso `#225C42`.
  3. 🌿 **Sálvia Nórdico Minimal:** Orgânico escandinavo, névoa menta (`#F2F6F4`), texto secundário `#4A5B52` e verde mineral botânico (`#2F5946` sobre `#DFECE6`).
  4. ☕ **Espresso Dark Edition:** Cafeteria noturna, fundo café torrado profundo (`#140F0C`), superfícies mogno (`#1F1814`) e reflexos âmbar (`#F59E0B`).
  5. 🌌 **Midnight Obsidian:** Vidro aeroespacial escuro, fundo obsidiana (`#0A0D14`), ardósia espacial (`#101726`) e ciano/safira acessível (`#38BDF8`).
  6. 🌲 **Floresta Nórdica & Sálvia Escura:** Coníferas boreais, fundo verde abeto profundo (`#0D1813`), pinho escuro (`#14231C`) e esmeralda (`#4ADE80`).
  7. 🛰️ **Agent Dark (7º tema, estilo Antigravity):** escuro neutro e denso, quase preto (`#0B0C0F`), superfícies `#121317` / `#17181D` / `surfaceVariant #1E2026`, bordas `#2A2C33`, texto `#E8EAED` / `#9AA0A6`, um único acento azul (`#8AB4F8`), sucesso `#81C995` e erro `#F28B82`. É o primeiro tema a definir as chaves opcionais `surfaceVariant` e `error` no JSON.
- **Seguir sistema:** `MyApplicationTheme(followSystem = true, darkTheme = isSystemInDarkTheme())` troca o tema escolhido pelo seu par de polaridade oposta (`ThemeConfig.resolveForSystem`: Cupertino ↔ Agent Dark, Pergaminho ↔ Espresso, Sálvia ↔ Floresta, Midnight → Cupertino). Com `followSystem = false` (padrão) cada tema mantém a própria polaridade.
- **Densidade:** `LexiDensity.Comfortable` (padrão, `densityScale = 1.0`) e `LexiDensity.Compact` (`0.85`) escalam `spacing*` e as alturas visuais (`visualChipHeight`, `visualSecondaryControlHeight`, `visualPrimaryCtaHeight`); `touchTargetMin` continua `48.dp` em qualquer densidade.
- **Hierarquia Tipográfica:** `Plus Jakarta Sans` (`LexiFonts.Ui`) em display, headline, title e label; serifa editorial `Lora` (`LexiFonts.Reading`) no corpo de leitura (`bodyLarge`/`bodyMedium`, `chatBody`); números, pronúncia IPA e tags em `JetBrains Mono` (`LexiFonts.Mono`, `LexiTextStyles.mono`). Escala: displaySmall 36/44, headlineSmall 24/32, titleLarge 22/28, titleMedium 16/24 (600), bodyLarge 16/24, bodyMedium 14/20, labelLarge 14/20 (500), labelMedium 12/16, labelSmall 11/16; semânticos `chatBody` 15/22, `chatMeta` 12/16, `chipLabel` 13/18.
- **Fontes variáveis (pesos reais):** `res/font` traz as variable fonts oficiais do [google/fonts](https://github.com/google/fonts) — `plus_jakarta_sans_vf.ttf` (eixo `wght` 200–800), `lora_vf.ttf` (400–700) e `jetbrains_mono_vf.ttf` (100–800). Em API 26+ `LexiFonts` declara uma `Font(R.font.x_vf, weight = W, variationSettings = FontVariation.Settings(FontVariation.weight(W)))` por peso usado (Jakarta 400/500/600/700/800; Lora 400–700, pesos acima resolvem para 700; JetBrains 400/500/700), então `Medium`/`SemiBold`/`Bold` são desenhados com contornos reais, sem negrito sintético. Em API 24–25 (sem suporte a eixos de variação) cada família usa só o `.ttf` estático de peso 400 (`plus_jakarta_sans.ttf`, `lora.ttf`, `jetbrains_mono.ttf`) como `FontWeight.Normal`, e a plataforma sintetiza o negrito em 600/700 (500 seria desenhado como 400). Por isso os rótulos com ênfase — `labelLarge`/`labelMedium`/`labelSmall`, `chipLabel` e `chatMeta` — usam `LabelEmphasisWeight` (`Type.kt`): `Medium` (500) em API 26+ e `SemiBold` (600, sintético) em API 24–25, para botões e chips não virarem texto comum nessas versões. Todas as três famílias são licenciadas sob a **SIL Open Font License 1.1**; os textos de licença ficam em [`docs/licenses/fonts`](licenses/fonts) (`OFL-PlusJakartaSans.txt`, `OFL-Lora.txt`, `OFL-JetBrainsMono.txt`) e devem acompanhar qualquer redistribuição das fontes. Novas famílias/pesos só entram em `ui/theme/Type.kt`.

## 3. Regras (MUST / MUST NOT)

### Cor
- MUST usar `theme.colors.*`. Para tons derivados, `color.copy(alpha = …)`.
- MUST NOT escrever `Color(0x…)`/`Color.Red` etc. em telas. Exceção: `Color.White` sobre fundo de destaque claro (em temas escuros, `LexiActionButton` usa `theme.colors.background` sobre `accent`) e cores definidas em `ThemeConfig.kt`.
- MUST NOT hardcodar hex de tema fora de `ThemeConfig.kt` e `LexiDesignTokens.kt`.
- Novo tema = novo JSON em `ThemeConfig.kt` (incluído em `OFFICIAL_THEME_JSONS`, no seletor de `AjustesScreen` e no par de `resolveForSystem`); todos os temas devem preencher as mesmas chaves obrigatórias e passar em `ThemeContrastAccessibilityTest` (`>= 4.5:1`). `surfaceVariant` e `error` são opcionais (sem eles: `card` e o erro neutro M3).
- `MaterialTheme.colorScheme` é totalmente derivado do tema (`Theme.kt`): `secondary = textSecondary`, `tertiary = success`, `error` do tema ou neutro M3, `surfaceContainer*` = background/surface/card/surfaceVariant, `outlineVariant = border` a 50%, `surfaceTint` transparente; `on*` por luminância (`onColorFor`). Nenhum roxo padrão do M3 deve aparecer em diálogos, snackbars ou switches.
- Cores semânticas derivadas ficam em `LexiDesignTokens.fromTheme`: `favorite = colorScheme.error`, fundo do Tetris GameBoy (`tetrisDarkBgStart/End`) a partir de background/surface (claros: tinta do texto), `thinkingGradient` (escuro: `#4285F4 → #9B72CB → #D96570`; claro: primary/tertiary/error a 35%).

### Tipografia
- MUST usar `MaterialTheme.typography.*` (ou `LexiTextStyles.*`); `LexiFonts.*` só quando nenhum estilo serve. MUST NOT instanciar `FontFamily(...)` em composable.
- Texto de leitura (corpo, balões): `Reading`. Títulos, rótulos, botões, menus: `Ui`. Métricas, versões, permissões: `Mono`.
- Tamanhos vêm do `Typography`; evite `fontSize` solto.

### Espaçamento, raio, elevação
- MUST usar `LocalLexiTokens.current` (`spacingXs/Sm/Md/Lg`, `radiusExtraSmall/Small/Medium/Large/Modal`, `touchTargetMin = 48.dp`, `elevationSubtle/Card/Floating`, `borderHairline`, `surfaceTranslucent`, `surfaceModalTranslucent`, `meniscusHighlight`).
- Cartões: borda hairline (`1.dp`) + elevação sutil (`0.dp`/`1.dp`). MUST NOT usar sombra acima de `elevationFloating`.
- Formas: prefira `MaterialTheme.shapes.*` (`LexiShapes`) ou os tokens equivalentes; pílulas e botões circulares → `LexiPillShape` (`CircleShape`). Migração de literais: `10.dp`→`small`, `14/18.dp`→`medium`, `999.dp`→`CircleShape`.
- Modais e diálogos: raio canônico `tokens.radiusModal` (`28.dp`, = `shapes.extraLarge`) e superfície `tokens.surfaceModalTranslucent` (`colors.card`) via `LexiGlassModalContainer`.

### Componentes
- Cartão/painel → `LexiSurfaceCard(translucent = ..., showMeniscus = ...)`. Aplica `tokens.surfaceTranslucent` (ou `colors.card`), borda `1.dp` (`borderHairline`) e escala de cantos travada (*Shape Lock*).
- Selo/etiqueta → `LexiPillBadge`. Título de seção → `LexiSectionHeader`.
- Abas internas/seletores de modo → `LexiSegmentedControl(scrollable = ..., translucent = ...)`. Renderizado em cápsula (`radiusPill`), rolagem horizontal opcional (`scrollable = true` para barras com 4+ abas) e altura mínima de toque `48.dp` (`touchTargetMin`) por segmento.
- Botão principal/secundário → `LexiActionButton`. Garante internamente `heightIn(min = 48.dp)` (WCAG 2.2 AA), `bouncingClickable`, texto sem quebra (`maxLines = 1, softWrap = false`) e contraste automático em temas escuros (`theme.colors.background` sobre `accent`).
- Diálogos/Modais → `LexiGlassModalContainer` (raio `tokens.radiusModal = 28.dp`, `surfaceModalTranslucent`).
- Estado vazio → `LexiEmptyState` (ícone + título + descrição + ações).
- Antes de criar um componente novo, procure em `ui/components/`. Só abstraia na 3ª repetição real; então adicione-o ao arquivo de componentes e a esta tabela.

### Movimento
- MUST usar `bouncingClickable` (ou `bounceClick`) em elementos clicáveis customizados. Estado ativo contínuo (ex.: gravando) → `gentlePulse(active)`. Listas/blocos que entram → `LexiStaggeredReveal(index)`.
- Animar só `alpha`, `scale`, `translation` (GPU). MUST NOT animar layout pesado nem usar animações infinitas sem estado ativo que as justifique.
- Durações de `LexiMotion` (`Short 150`, `Medium 300`, `Long 500` ms; `Emphasized` = `CubicBezierEasing(0.2, 0, 0, 1)`); molas calmas (`springDefault`: damping 0.9 / `StiffnessMediumLow`; `springPress`: `DampingRatioNoBouncy`). MUST NOT usar `Spring.DampingRatioMediumBouncy`/`HighBouncy`. Escala ao pressionar `0.97` (`LexiMotion.PressScale`). Sempre respeitar `LocalReducedMotion`.

### Estados obrigatórios de tela
Carregando, vazio (`LexiEmptyState`), erro, sucesso e offline, quando aplicável.

### Acessibilidade e responsividade
- Alvos de toque ≥ 48 dp; contraste WCAG 2.2 AA; `contentDescription` em ícones acionáveis.
- Texto em linha com botão: use `Modifier.weight(1f)` no lado de texto e `maxLines`/`softWrap = false` no botão, para não espremer o título (problema corrigido em `VocabularyProgressDashboard`, `ImitazioneShadowingWorkspace`).
- Badges longos: empilhar abaixo do texto em vez de ficar na mesma linha (padrão de `ProviderSelectCard`).
- Validar em 412×915 dp e em largura menor (ex.: 360 dp).

### Preservação
- MUST NOT remover/renomear `testTag` existente: testes e automações dependem deles (ex.: `tab_button_*`, `focus_button_*`, `plugin_main_tab_*`, `push_to_talk_button`).
- Mudança visual não pode alterar lógica, dados ou comportamento.

## 4. Verificação automática e dívida existente

`scripts/check_design.sh` detecta `Color(0x…)` e `FontFamily(...)` fora de `ui/theme/`, `ThemeConfig.kt` e `LexiDesignComponents.kt`.

- A dívida anterior foi zerada: `scripts/design_baseline.txt` está vazio e qualquer nova ocorrência faz o script falhar.
- Cores semânticas sem equivalente no tema (ex.: favorito) ficam em `LexiDesignTokens` (`LocalLexiTokens.current.favorite`), nunca na tela.
- `scripts/check_design.sh --list` mostra todas as ocorrências.
- O script cobre só cor literal e `FontFamily`; as demais regras (tokens de espaço, componentes, movimento) dependem de revisão pelo checklist abaixo.

## 5. Checklist de PR de UI

- [ ] Sem `Color(0x…)`, `FontFamily(...)`, `fontSize` ou `dp` mágicos novos em telas (`scripts/check_design.sh`).
- [ ] ZERO itens de teste/bancada: sem controles de calibração, sliders de refração, diagramas de raios ou elementos de laboratório na UI final do app.
- [ ] Reutiliza componentes `Lexi*` e segue a metáfora de Liquid Glass (Cilindro Translúcido com Água Dentro); sem duplicação de cartão/botão/selo.
- [ ] Todos os estados (vazio/erro/carregando) cobertos.
- [ ] Clicáveis com microinteração (`bouncingClickable`); sem animação de layout pesada.
- [ ] `testTag`s preservados.
- [ ] Suporte validado nos 7 temas oficiais (3 claros e 4 escuros, incluindo Agent Dark).
- [ ] `:app:compileDebugKotlin` sem warnings novos.
- [ ] Capturas antes/depois anexadas (largura 412 dp e uma menor).
- [ ] Se criou componente/token novo: documentado aqui e, se for decisão arquitetural, em ADR.

## 6. Como evoluir o design system

1. Proponha a mudança (token/componente) com justificativa.
2. Implemente em `ui/theme/` ou `ui/components/`, nunca na tela.
3. Atualize este documento (e abra ADR se mudar a identidade).
4. Só então consuma na tela.
