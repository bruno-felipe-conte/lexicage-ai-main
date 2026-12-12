package com.example.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Escala de formas do design system (Shape Lock revisado — ADR-0007, atualização de dezembro/2026).
 *
 * | Slot M3     | Raio  | Uso típico                                   |
 * |-------------|-------|----------------------------------------------|
 * | extraSmall  | 8dp   | badges, tags, indicadores                    |
 * | small       | 12dp  | botões, campos, chips retangulares            |
 * | medium      | 16dp  | cartões, balões de conversa                  |
 * | large       | 24dp  | sheets, painéis, composer                    |
 * | extraLarge  | 28dp  | modais e diálogos                            |
 * | pill        | Circle| pílulas, chips em cápsula, FAB circular      |
 *
 * Migração de literais: 10→small, 14/18→medium, 999→[LexiPillShape].
 */
val LexiShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/** Forma de cápsula/pílula canônica (substitui `RoundedCornerShape(tokens.radiusPill)` e `999.dp`). */
val LexiPillShape: Shape = CircleShape
