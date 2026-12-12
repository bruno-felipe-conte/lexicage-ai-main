package com.example.ui.perf

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.ceil

/**
 * Determina se a janela progressiva deve pré-carregar o próximo lote ao atingir [threshold] (75%)
 * dos itens atualmente expostos (E41 / RF-84).
 */
fun shouldExpandProgressiveWindow(
    lastVisibleIndex: Int,
    currentWindowSize: Int,
    totalCount: Int,
    threshold: Float = 0.75f
): Boolean {
    if (totalCount <= 0 || currentWindowSize >= totalCount || currentWindowSize <= 0) return false
    val triggerIndex = ((currentWindowSize - 1) * threshold.coerceIn(0.1f, 1.0f)).toInt()
    return lastVisibleIndex >= triggerIndex
}

fun computeNextProgressiveWindowSize(
    currentWindowSize: Int,
    totalCount: Int,
    pageIncrement: Int = 40
): Int {
    if (totalCount <= 0) return 0
    return (currentWindowSize + pageIncrement.coerceAtLeast(1)).coerceAtMost(totalCount)
}

@Composable
fun rememberProgressiveWindowSize(
    totalCount: Int,
    listState: LazyListState,
    resetKey: Any?,
    initialPageSize: Int = 40,
    pageIncrement: Int = 40,
    threshold: Float = 0.75f
): State<Int> {
    val windowState = remember(resetKey) {
        mutableIntStateOf(initialPageSize.coerceAtLeast(1))
    }

    LaunchedEffect(totalCount, resetKey) {
        val minInitial = initialPageSize.coerceAtLeast(1)
        if (totalCount > minInitial && windowState.intValue < minInitial) {
            windowState.intValue = minInitial
        }
    }

    LaunchedEffect(listState, totalCount, resetKey) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { lastVisible ->
                val current = windowState.intValue
                if (shouldExpandProgressiveWindow(lastVisible, current, totalCount, threshold)) {
                    val minNeeded = ceil((lastVisible + 1) / threshold.toDouble()).toInt()
                    val expanded = maxOf(
                        computeNextProgressiveWindowSize(current, totalCount, pageIncrement),
                        minNeeded.coerceAtMost(totalCount)
                    )
                    windowState.intValue = expanded
                }
            }
    }

    return windowState
}
