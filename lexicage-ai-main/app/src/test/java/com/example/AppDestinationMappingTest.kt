package com.example

import com.example.ui.AppDestination
import org.junit.Assert.assertEquals
import org.junit.Test

class AppDestinationMappingTest {

    @Test
    fun fromTabIndex_mapsLegacyTabsToDestinations() {
        assertEquals(AppDestination.BIBLIOTECA, AppDestination.fromTabIndex(0))
        assertEquals(AppDestination.CONVERSA, AppDestination.fromTabIndex(1))
        assertEquals(AppDestination.BIBLIOTECA, AppDestination.fromTabIndex(2))
        assertEquals(AppDestination.VOCE, AppDestination.fromTabIndex(3))
        assertEquals(AppDestination.VOCE, AppDestination.fromTabIndex(4))
    }

    @Test
    fun fromTabIndex_unknownIndexFallsBackToConversa() {
        assertEquals(AppDestination.CONVERSA, AppDestination.fromTabIndex(-1))
        assertEquals(AppDestination.CONVERSA, AppDestination.fromTabIndex(99))
    }

    @Test
    fun tabIndex_roundTripsThroughFromTabIndex() {
        AppDestination.values().forEach { dest ->
            assertEquals(dest, AppDestination.fromTabIndex(dest.tabIndex))
        }
        assertEquals(1, AppDestination.CONVERSA.tabIndex)
        assertEquals(0, AppDestination.BIBLIOTECA.tabIndex)
        assertEquals(3, AppDestination.VOCE.tabIndex)
    }

    @Test
    fun tabIndicesOf_coversEveryLegacyTabExactlyOnce() {
        val all = AppDestination.values().flatMap { AppDestination.tabIndicesOf(it) }
        assertEquals(listOf(0, 1, 2, 3, 4), all.sorted())
        AppDestination.values().forEach { dest ->
            AppDestination.tabIndicesOf(dest).forEach { tab ->
                assertEquals(dest, AppDestination.fromTabIndex(tab))
            }
        }
    }

    @Test
    fun resolveTabIndex_usesPrimaryTabWhenComingFromAnotherDestination() {
        assertEquals(1, AppDestination.resolveTabIndex(currentTabIndex = 0, destination = AppDestination.CONVERSA))
        assertEquals(0, AppDestination.resolveTabIndex(currentTabIndex = 1, destination = AppDestination.BIBLIOTECA))
        assertEquals(3, AppDestination.resolveTabIndex(currentTabIndex = 1, destination = AppDestination.VOCE))
    }

    @Test
    fun resolveTabIndex_preservesSubTabInsideSameDestination() {
        // Escrita (2) já pertence à Biblioteca.
        assertEquals(2, AppDestination.resolveTabIndex(currentTabIndex = 2, destination = AppDestination.BIBLIOTECA))
        // Loja de plugins (4) já pertence a Você.
        assertEquals(4, AppDestination.resolveTabIndex(currentTabIndex = 4, destination = AppDestination.VOCE))
    }

    @Test
    fun resolveTabIndex_settingsCategoryForcesSettingsTab() {
        assertEquals(
            3,
            AppDestination.resolveTabIndex(
                currentTabIndex = 4,
                destination = AppDestination.VOCE,
                hasSettingsCategory = true
            )
        )
        // Categoria só faz sentido em Você.
        assertEquals(
            1,
            AppDestination.resolveTabIndex(
                currentTabIndex = 0,
                destination = AppDestination.CONVERSA,
                hasSettingsCategory = true
            )
        )
    }
}
