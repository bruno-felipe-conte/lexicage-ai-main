# Guia Canônico de Portabilidade: Design System Liquid Glass & 6 Temas Dinâmicos

> **Versão:** 1.0.0 (Canônica)  
> **Origem:** LexiCage AI ([ADR 0002](adr/0002-design-system-e-identidade-visual-lexicage.md), [ADR 0003](adr/0003-liquid-glass-dock-e-reformulacao-visual.md), [ADR 0005](adr/0005-padronizacao-portabilidade-liquid-glass-multiplataforma.md))  
> **Público:** Engenheiros e Designers implementando a identidade em **Android (Jetpack Compose)**, **Web (CSS / Tailwind)** e **iOS (SwiftUI)**.

---

## 1. Fundamentos & A Metáfora Central

O design system do **LexiCage AI** baseia-se na metáfora física do **Cilindro Translúcido com Água Dentro (Liquid Glass)** combinada com a sobriedade tipográfica do **Atelier Editorial Contemporâneo**.

```
                   LUZ DE TOPO / FONTE ESPECULAR
                               │
       ╭───────────────────────▼───────────────────────╮
       │ ────── Menisco Luminoso Superior (1-2px) ───── │ ◄── Tensão superficial / Reflexo
       │  ~ ~ ~ ~ ~ ~ ~ ~ ~ ~ ~ ~ ~ ~ ~ ~ ~ ~ ~ ~ ~ ~  │
       │                                               │
       │      Corpo Translúcido Perolado (Água)        │ ◄── Transparência (92%-96%) + Blur
       │        Refração do Conteúdo de Fundo          │
       │                                               │
       │ ───────────────────────────────────────────── │
       ╰───────────────────────▲───────────────────────╯
                               │
                  Sombra Difusa Volumétrica
```

### O que o Liquid Glass É:
- **Vidro Vivo e Fluido:** A superfície não é um vidro fosco opaco genérico (frosted glass tradicional), mas sim um fluido calmo contido em uma cápsula de bordas orgânicas suaves (`18.dp` em cards, `28.dp` no dock).
- **Menisco Óptico Real:** A água forma uma curva de tensão superficial na borda superior. Visualmente, isso se traduz em um gradiente vertical sutil com uma linha de luz no topo.
- **Profundidade sem Peso:** Ausência total de sombras pretas pesadas. A elevação é gerada pelo contraste luminoso entre a borda iluminada superior e a penumbra inferior.
- **Física de Mola Tátil:** Qualquer elemento clicável responde com amortecimento elástico (*Spring Physics*), transmitindo a sensação de empurrar suavemente uma película líquida.

### O que o Liquid Glass NÃO É (Regra Inegociável):
- **PROIBIÇÃO DE BANCADAS DE TESTE:** Provas de conceito de laboratório que contenham sliders de calibração, diagramas de raios ópticos, controles de refração em pixel ou widgets de teste servem apenas como estudo de laboratório. **NUNCA** inclua esses controles na interface de produção do seu aplicativo. A interface final deve conter exclusivamente os componentes do produto real.

---

## 2. O Mecanismo Óptico em 4 Camadas

Todo componente Liquid Glass é composto por quatro camadas de renderização sobrepostas:

```mermaid
flowchart TD
    C1["<b>Camada 1: Desfoque Translúcido Perolado</b><br>Fundo com alpha entre 0.92 e 0.96 combinado com desfoque de fundo (16px a 24px)"]
    C2["<b>Camada 2: Menisco Luminoso Superior</b><br>Gradiente linear vertical: luz branca translúcida no topo decaindo para 0% no centro"]
    C3["<b>Camada 3: Borda Volumétrica Especular</b><br>Contorno perimetral hairline (0.75dp a 1px) com cores derivadas do tema"]
    C4["<b>Camada 4: Resposta Tátil sob Mola Elástica</b><br>Física Spring: escala de compressão de 0.96 com retorno amortecido sem bounce exagerado"]

    C1 --> C2 --> C3 --> C4
```

### Camada 1: Desfoque Translúcido Perolado (Corpo do Fluido)
- **Opacidade:** Entre `0.92` (92%) e `0.96` (96%). Opacidades menores que 90% comprometem o contraste de texto e falham no padrão WCAG 2.2 AA. Opacidades de 100% matam a sensação vítrea.
- **Desfoque (`Backdrop Blur`):** Raio de `16px` a `24px`. Suaviza os elementos que passam por baixo da cápsula sem gerar ruído visual.

### Camada 2: Menisco Luminoso Superior (Tensão Superficial)
- **Gradiente Linear Vertical:**
  - Ponto `0.0` (Topo): Luz branca translúcida (`rgba(255, 255, 255, 0.40)` no modo claro; fluorescência da cor de acento `accent.copy(alpha = 0.25)` no modo escuro).
  - Ponto `0.15` (15% da altura): Decaimento para `rgba(255, 255, 255, 0.05)`.
  - Ponto `0.50` a `1.0` (Base): `rgba(0, 0, 0, 0.0)`.

### Camada 3: Borda Volumétrica Especular (A Cápsula)
- **Espessura Hairline:** Rigorosamente `0.75dp` a `1px`. Bordas grossas (2dp+) quebram a elegância do vidro.
- **Raios Orgânicos:**
  - Cards e painéis: `18.dp` (`RoundedCornerShape(18.dp)`).
  - Docks flutuantes e botões de ação: `28.dp` ou formato pílula total (`999.dp`).

### Camada 4: Resposta Tátil sob Mola Elástica (Interação)
- Ao pressionar: escala reduz instantaneamente para `0.96` (96% do tamanho original).
- Ao soltar: a mola restaura para `1.0` utilizando parâmetros de amortecimento crítico (*Stiffness MediumBouncy*, sem oscilações infinitas de desenho animado).

---

## 3. Matriz Canônica dos 6 Temas Dinâmicos

O sistema suporta 6 modos de cor intercambiáveis: 3 modos claros (dia) e 3 modos escuros (noite).

### ☀️ Modos Claros

| Token | 1. Cupertino Pure Light (Apple Minimal) | 2. Pergaminho Editorial (Clássico LexiCage) | 3. Sálvia Nórdico Minimal (Orgânico Escandinavo) |
|---|---|---|---|
| `background` | `#FFFFFF` | `#FAF7F2` (Papel aquecido) | `#F2F6F4` (Névoa mineral) |
| `surface` | `#F8F9FA` (96% perolado) | `#F2ECE1` (Linho claro) | `#E8EFEA` (Sálvia claro) |
| `card` | `#FFFFFF` (Branco puro) | `#FFFFFF` (Marfim puro) | `#FFFFFF` (Alabastro) |
| `textPrimary` | `#111827` (Preto titânio) | `#1E1B18` (Grafite profundo) | `#15241C` (Verde escuro florestal) |
| `textSecondary` | `#6B7280` (Cinza neutro) | `#5C554E` (Bronze mineral) | `#4A5E53` (Musgo sutil) |
| `accent` | `#0071E3` (Azul água Apple) | `#B45309` (Âmbar queimado) | `#2D6A4F` (Verde esmeralda sálvia) |
| `accentSoft` | `#E8F2FF` (Céu translúcido) | `#F7E8D0` (Ouro suave) | `#E2F1E8` (Brotamento sálvia) |
| `border` | `#E5E7EB` | `#E6DDD0` (Hairline papiro) | `#D8E3DC` (Mármore verde) |
| **Luz do Menisco** | `#FFFFFF` com 40% alpha | `#FFFFFF` com 45% alpha | `#FFFFFF` com 35% alpha |

### 🌙 Modos Escuros

| Token | 4. Espresso Dark Edition (Cafeteria Noturna) | 5. Midnight Obsidian (Vidro Aeroespacial) | 6. Floresta Nórdica (Coníferas Boreais) |
|---|---|---|---|
| `background` | `#140F0C` (Café torrado escuro) | `#0A0D14` (Obsidiana cósmica) | `#0D1813` (Abeto boreal profundo) |
| `surface` | `#1F1814` (Mogno escuro translúcido) | `#101726` (Ardósia espacial) | `#14231C` (Pinho escuro) |
| `card` | `#261E1A` (Madeira aquecida) | `#161F33` (Vidro temperado azul) | `#1A2C23` (Turfa mineral) |
| `textPrimary` | `#FDFBF7` (Creme brilhante) | `#F8FAFC` (Gelo estelar) | `#F2F7F4` (Neve sobre pinheiros) |
| `textSecondary` | `#A89F91` (Café com leite) | `#94A3B8` (Titânio aeroespacial) | `#8FA397` (Líquen suave) |
| `accent` | `#F59E0B` (Caramelo âmbar luminoso) | `#0EA5E9` (Ciano ionizado / Safira) | `#4ADE80` (Aurora boreal esmeralda) |
| `accentSoft` | `#3D2914` (Mel denso) | `#0C2B45` (Profundidade oceânica) | `#163A26` (Sombra de conífera) |
| `border` | `#382C24` | `#24324D` | `#22382C` |
| **Luz do Menisco** | `#F59E0B` com 20% alpha | `#0EA5E9` com 25% alpha | `#4ADE80` com 20% alpha |

### Regra de Inversão Óptica do Menisco:
- **Nos Temas Claros:** A luz superior é **branca pura com transparência** (`Color.White.copy(alpha = 0.40f)`), criando o brilho de reflexão da lâmpada de teto sobre a água.
- **Nos Temas Escuros:** A luz superior é a **cor de acento com fluorescência suave** (`accent.copy(alpha = 0.22f)`), criando o efeito de refração volumétrica interna do fluido luminoso.

---

## 4. Tipografia & Hierarquia de Voz (Atelier Editorial)

O sistema exige 3 famílias tipográficas com propósitos estritamente separados:

1. **Tipografia de Leitura & Títulos (`Reading`):**  
   - Família: **`Lora`** (Serifada editorial clássica).
   - Uso: Títulos principais de tela, citações, parágrafos literários e provérbios.
2. **Tipografia de Interface & Sistema (`Ui`):**  
   - Família: **`Plus Jakarta Sans`** (Sem serifa moderna geométrica).
   - Uso: Rótulos de botões, menus, itens de navegação, abas e balões curtos.
3. **Tipografia de Dados & Métricas (`Mono`):**  
   - Família: **`JetBrains Mono`** (Monoespaçada refinada).
   - Uso: Transcrições fonéticas IPA, pontuações de XP, contadores de repetição espaçada, códigos e números.

---

## 5. Starter Kit: Código Pronto para Copiar e Colar

### 5.1. Android — Jetpack Compose (Kotlin)

Copie este arquivo para o seu projeto Android (ex.: `ui/theme/LiquidGlassComponents.kt`):

```kotlin
package com.example.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 1. Microinteração Tátil com Física de Mola Elástica
 */
fun Modifier.liquidBounceClick(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = this.then(
    Modifier.composed {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (isPressed && enabled) 0.96f else 1.0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "liquidBounce"
        )
        this
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
    }
)

/**
 * 2. Liquid Glass Card com Menisco Luminoso Superior
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    containerColor: Color = Color(0xF2F2ECE1), // 95% surface
    borderColor: Color = Color(0x33B45309),     // Hairline border
    meniscusColor: Color = Color.White.copy(alpha = 0.40f), // Luz de topo
    cornerRadius: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    
    Box(
        modifier = modifier
            .shadow(elevation = 3.dp, shape = shape, spotColor = Color(0x1A000000))
            .clip(shape)
            .background(containerColor)
            .border(width = 0.75.dp, color = borderColor, shape = shape)
    ) {
        // Camada de Menisco Luminoso (Gradiente vertical no topo)
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to meniscusColor,
                        0.12f to meniscusColor.copy(alpha = 0.05f),
                        0.35f to Color.Transparent
                    )
                )
        )
        // Conteúdo
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

/**
 * 3. Floating Liquid Glass Bottom Dock (Cápsula Flutuante)
 */
@Composable
fun LiquidGlassBottomDock(
    items: List<String>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color(0xFAF2ECE1),
    accentColor: Color = Color(0xFFB45309)
) {
    val shape = RoundedCornerShape(28.dp)
    
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .height(64.dp)
            .shadow(elevation = 8.dp, shape = shape, spotColor = Color(0x26000000)),
        shape = shape,
        color = containerColor,
        border = androidx.compose.foundation.BorderStroke(0.75.dp, accentColor.copy(alpha = 0.20f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            items.forEachIndexed { index, title ->
                val isSelected = selectedIndex == index
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) accentColor.copy(alpha = 0.15f) else Color.Transparent)
                        .liquidBounceClick { onItemSelected(index) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = if (isSelected) accentColor else Color(0xFF5C554E),
                        fontWeight = if (isSelected) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Medium,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}
```

---

### 5.2. Web — Tailwind CSS + HTML / React

Adicione ao seu `tailwind.config.js`:

```javascript
module.exports = {
  theme: {
    extend: {
      colors: {
        liquid: {
          pergaminho: '#FAF7F2',
          linho: 'rgba(242, 236, 225, 0.94)',
          ambar: '#B45309',
          ambarSoft: 'rgba(180, 83, 9, 0.12)',
          grafite: '#1E1B18',
          borda: 'rgba(230, 221, 208, 0.85)',
        }
      },
      borderRadius: {
        'liquid-card': '18px',
        'liquid-dock': '28px',
      },
      boxShadow: {
        'liquid-subtle': '0 4px 20px -2px rgba(30, 27, 24, 0.06), inset 0 1px 0 0 rgba(255, 255, 255, 0.50)',
        'liquid-dock': '0 10px 30px -4px rgba(30, 27, 24, 0.12), inset 0 1.5px 0 0 rgba(255, 255, 255, 0.60)',
      }
    }
  }
}
```

Snippet dos Componentes em HTML / Tailwind:

```html
<!-- 1. Liquid Glass Card com Menisco Luminoso -->
<div class="relative overflow-hidden rounded-liquid-card bg-liquid-linho backdrop-blur-md border border-liquid-borda shadow-liquid-subtle p-6 transition-transform active:scale-[0.98] duration-150 ease-out">
  <!-- Menisco Luminoso Superior (Simulação de tensão superficial) -->
  <div class="absolute inset-x-0 top-0 h-8 bg-gradient-to-b from-white/40 via-white/5 to-transparent pointer-events-none"></div>

  <h3 class="font-serif text-lg text-liquid-grafite font-bold">Título Editorial Lora</h3>
  <p class="font-sans text-sm text-liquid-grafite/80 mt-1">
    Conteúdo adaptativo dentro da cápsula vítrea líquida.
  </p>
</div>

<!-- 2. Floating Liquid Glass Bottom Dock -->
<nav class="fixed bottom-6 inset-x-4 max-w-lg mx-auto h-16 rounded-liquid-dock bg-liquid-linho/95 backdrop-blur-lg border border-liquid-ambar/20 shadow-liquid-dock flex items-center justify-around px-3 z-50">
  <button class="px-4 py-2 rounded-2xl bg-liquid-ambarSoft text-liquid-ambar font-sans font-bold text-sm transition-transform active:scale-95">
    Léxico
  </button>
  <button class="px-4 py-2 rounded-2xl text-liquid-grafite/70 font-sans font-medium text-sm transition-transform active:scale-95 hover:text-liquid-ambar">
    Conversa
  </button>
  <button class="px-4 py-2 rounded-2xl text-liquid-grafite/70 font-sans font-medium text-sm transition-transform active:scale-95 hover:text-liquid-ambar">
    Plugins
  </button>
</nav>
```

---

### 5.3. iOS — SwiftUI (Apple)

Copie este arquivo para o seu projeto Xcode (`LiquidGlassView.swift`):

```swift
import SwiftUI

// 1. Modificador de Efeito Mola Tátil
struct LiquidBounceModifier: ViewModifier {
    @State private var isPressed = false
    
    func body(content: Content) -> some View {
        content
            .scaleEffect(isPressed ? 0.96 : 1.0)
            .animation(.spring(response: 0.3, dampingFraction: 0.6), value: isPressed)
            .simultaneousGesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { _ in isPressed = true }
                    .onEnded { _ in isPressed = false }
            )
    }
}

extension View {
    func liquidBounce() -> some View {
        self.modifier(LiquidBounceModifier())
    }
}

// 2. Liquid Glass Card
struct LiquidGlassCard<Content: View>: View {
    let content: Content
    
    init(@ViewBuilder content: () -> Content) {
        self.content = content()
    }
    
    var body: some View {
        ZStack(alignment: .top) {
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .fill(.ultraThinMaterial)
                .overlay(
                    RoundedRectangle(cornerRadius: 18, style: .continuous)
                        .stroke(Color.white.opacity(0.3), lineWidth: 0.75)
                )
                .shadow(color: Color.black.opacity(0.06), radius: 8, x: 0, y: 4)
            
            // Menisco luminoso superior
            LinearGradient(
                colors: [Color.white.opacity(0.45), Color.white.opacity(0.0)],
                startPoint: .top,
                endPoint: .center
            )
            .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
            .frame(height: 32)
            
            VStack(alignment: .leading, spacing: 12) {
                content
            }
            .padding(18)
        }
        .liquidBounce()
    }
}

// 3. Floating Liquid Glass Bottom Dock
struct LiquidGlassBottomDock: View {
    let items: [String]
    @Binding var selectedIndex: Int
    
    var body: some View {
        HStack {
            ForEach(0..<items.count, id: \.self) { index in
                Button(action: { selectedIndex = index }) {
                    Text(items[index])
                        .font(.system(size: 13, weight: selectedIndex == index ? .bold : .medium))
                        .foregroundColor(selectedIndex == index ? Color(hex: "#B45309") : Color.secondary)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 8)
                        .background(
                            selectedIndex == index ? Color(hex: "#B45309").opacity(0.12) : Color.clear
                        )
                        .clipShape(Capsule())
                }
                .liquidBounce()
            }
        }
        .padding(.horizontal, 12)
        .frame(height: 60)
        .background(.ultraThinMaterial)
        .clipShape(Capsule())
        .overlay(
            Capsule()
                .stroke(Color.white.opacity(0.35), lineWidth: 0.75)
        )
        .shadow(color: Color.black.opacity(0.12), radius: 12, x: 0, y: 6)
        .padding(.horizontal, 20)
    }
}
```

---

## 6. Checklist de Adoção para Novos Aplicativos

Antes de dar como concluída a aplicação do design em outro app, valide esta lista:

- [ ] **1. Todas as cores vêm de tokens centrais:** Zero `Color(0xFF...)` ou classes arbitrárias espalhadas no código das telas.
- [ ] **2. Menisco presente em cards e docks:** Borda superior com gradiente de luz sutil simulando tensão superficial.
- [ ] **3. Transparência segura (92%-96%):** Texto de fundo permanece legível sob conformidade WCAG 2.2 AA (mínimo 4.5:1).
- [ ] **4. Raios orgânicos padronizados:** `18.dp` / `18px` para cartões de conteúdo; `28.dp` ou pílula total para docks flutuantes e inputs.
- [ ] **5. Feedback tátil Spring:** Botões e cards encolhem para 96% sob toque e voltam com mola elástica suave.
- [ ] **6. ZERO BANCADAS DE TESTE:** Nenhuma interface de produção deve conter controles de refração, sliders de calibração ou widgets de teste.
- [ ] **7. Script de Governança Ativo:** Rodar a verificação estática antes de cada PR para garantir baseline zero de cores soltas.

---

## 7. Script de Governança Portável (`check_design.sh`)

Copie este script bash para a pasta `scripts/` do seu novo projeto para impedir desvios de design no CI/CD:

```bash
#!/usr/bin/env bash
# Impede o uso de cores hexadecimais soltas ou fontes instanciadas fora dos tokens.
set -u
ALLOWED='theme/|tokens/|DesignTokens'
PATTERN='Color\(0x[0-9A-Fa-f]+\)|#([0-9A-Fa-f]{3,8})\b'

files=$(git ls-files '*.kt' '*.tsx' '*.jsx' '*.swift' 2>/dev/null | grep -vE "$ALLOWED" || true)
violations=0

for f in $files; do
  count=$(grep -cE "$PATTERN" "$f" 2>/dev/null || true)
  if [ "$count" -gt 0 ]; then
    echo "VIOLAÇÃO: $f possui $count cores hardcoded. Use os tokens de tema."
    violations=$((violations + count))
  fi
done

echo "Total de violações encontradas: $violations"
[ "$violations" -eq 0 ]
```
