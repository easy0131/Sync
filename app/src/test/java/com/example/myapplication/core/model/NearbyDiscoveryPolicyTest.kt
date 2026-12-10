package com.example.myapplication.core.model

import com.example.myapplication.data.DemoCatalog
import org.junit.Assert.*
import org.junit.Test

class NearbyDiscoveryPolicyTest {
    private val state = DemoCatalog.initialState(true).copy(
        sharingState = SharingState.ACTIVE,
        nearbyLoadState = NearbyLoadState.READY,
        discoveryRadiusMeters = 500,
    )

    @Test
    fun expansionIsOfferedOnlyAfterSparseSuccessfulSearch() {
        val sparse = state.copy(nearbyListeners = state.nearbyListeners.take(2))
        assertTrue(sparse.canExpandNearbyRadius())
        assertTrue(sparse.copy(nearbyListeners = emptyList(), nearbyLoadState = NearbyLoadState.EMPTY).canExpandNearbyRadius())
        assertFalse(state.copy(nearbyListeners = state.nearbyListeners.take(3)).canExpandNearbyRadius())
        assertFalse(sparse.copy(nearbyLoadState = NearbyLoadState.ERROR).canExpandNearbyRadius())
        assertFalse(sparse.copy(nearbyLoadState = NearbyLoadState.LOADING).canExpandNearbyRadius())
        assertFalse(sparse.copy(sharingState = SharingState.STOPPED).canExpandNearbyRadius())
        assertFalse(sparse.copy(discoveryRadiusMeters = 1000).canExpandNearbyRadius())
    }

    @Test
    fun staleResultsCannotUndoTheConfirmedRadiusOrReintroduceOuterUsers() {
        assertTrue(state.acceptsNearbySnapshot(500))
        assertFalse(state.acceptsNearbySnapshot(1000))
        assertFalse(state.copy(nearbyRadiusUpdating = true).acceptsNearbySnapshot(500))
        val expanded = state.copy(discoveryRadiusMeters = 1000)
        assertTrue(expanded.acceptsNearbySnapshot(1000))
        assertFalse(expanded.acceptsNearbySnapshot(500))
        val base = state.nearbyListeners.first()
        val users = Proximity.entries.map { base.copy(nearbyHandle = it.name, proximity = it) }
        assertEquals(2, users.withinDiscoveryRadius(500).size)
        assertEquals(3, users.withinDiscoveryRadius(1000).size)
    }

    @Test
    fun expandedMapKeepsThreeBandsInsideCanvasAndPrioritizesNearUsers() {
        val base = state.nearbyListeners.first()
        val users = Proximity.entries.reversed().map { band ->
            base.copy(nearbyHandle = band.name, proximity = band, displayPosition = abstractDisplayPosition(band.name, band))
        }
        val markers = nearbyMapMarkers(users, radiusMeters = 1000)
        assertEquals(Proximity.entries, markers.map { it.listeners.single().proximity })
        markers.forEach { assertTrue(it.position.radiusFromCenter() <= 0.44f) }
        assertEquals(listOf(0.15f, 0.30f, 0.44f), nearbyRingFractions(1000))
        assertEquals(0.44f, nearbyRingFractions(500).last(), 0.0001f)
        assertEquals(Proximity.WITHIN_1000M, Proximity.fromWire("WITHIN_1000M"))
    }
}
