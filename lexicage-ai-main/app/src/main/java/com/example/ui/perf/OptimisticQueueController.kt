package com.example.ui.perf

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Controlador de fila otimista para revisões FSRS no frame 0 (E41 / RF-81).
 * - Bloqueia duplo clique enquanto um item está em voo (`inFlightIds`).
 * - Oculta imediatamente o card avaliado (`dismissedIds`) antes do roundtrip SQLite.
 * - Suporta `rollback(id)` se a persistência falhar e `reconcile(activeIds)` quando o Room atualizar.
 */
@Stable
class OptimisticQueueController {
    var dismissedIds by mutableStateOf<Set<String>>(emptySet())
        private set

    var inFlightIds by mutableStateOf<Set<String>>(emptySet())
        private set

    fun tryAdvance(id: String): Boolean {
        if (id.isBlank() || id in inFlightIds || id in dismissedIds) return false
        inFlightIds = inFlightIds + id
        dismissedIds = dismissedIds + id
        return true
    }

    fun markSettled(id: String) {
        if (id in inFlightIds) {
            inFlightIds = inFlightIds - id
        }
    }

    fun rollback(id: String) {
        if (id in dismissedIds) dismissedIds = dismissedIds - id
        if (id in inFlightIds) inFlightIds = inFlightIds - id
    }

    fun reconcile(activeIds: Set<String>) {
        val remainingDismissed = dismissedIds.intersect(activeIds)
        if (remainingDismissed != dismissedIds) {
            dismissedIds = remainingDismissed
        }
    }

    fun <T> filterVisible(items: List<T>, idSelector: (T) -> String): List<T> {
        if (dismissedIds.isEmpty()) return items
        return items.filter { idSelector(it) !in dismissedIds }
    }
}

@Composable
fun rememberOptimisticQueueController(): OptimisticQueueController =
    remember { OptimisticQueueController() }
