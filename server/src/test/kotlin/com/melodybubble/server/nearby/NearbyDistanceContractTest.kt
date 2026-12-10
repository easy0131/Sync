package com.melodybubble.server.nearby

import kotlin.math.sqrt
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NearbyDistanceContractTest {
    @Test
    fun `classifies boundaries at 100 500 and 1000 meters`() {
        listOf(0.0, 99.9, 100.0).forEach { assertEquals(ProximityBand.WITHIN_100M, proximityBand(it)) }
        listOf(100.01, 499.9, 500.0).forEach { assertEquals(ProximityBand.WITHIN_500M, proximityBand(it)) }
        listOf(500.01, 999.9, 1000.0).forEach { assertEquals(ProximityBand.WITHIN_1000M, proximityBand(it)) }
        listOf(-1.0, 1000.01, Double.NaN, Double.POSITIVE_INFINITY).forEach { assertNull(proximityBand(it)) }
    }

    @Test
    fun `abstract coordinates stay inside normalized map and distinct rings`() {
        val handle = "n_test_opaque_handle"
        val ranges = listOf(0.03f..0.12f, 0.18f..0.28f, 0.34f..0.41f)
        ProximityBand.entries.forEachIndexed { i, band ->
            val position = abstractPosition(handle, band)
            assertEquals(position, abstractPosition(handle, band))
            assertTrue(position.radius() in ranges[i])
            assertTrue(position.x in 0f..1f && position.y in 0f..1f)
        }
    }

    @Test
    fun `distance confidence respects the new band boundaries`() {
        val accuracy = combinedHorizontalAccuracyMeters(20.0, 20.0)
        listOf(50.0, 300.0, 750.0).forEach { assertEquals(DistanceConfidence.HIGH, distanceConfidence(it, accuracy)) }
        listOf(100.0, 500.0, 1000.0).forEach { assertEquals(DistanceConfidence.LOW, distanceConfidence(it, accuracy)) }
        assertEquals(DistanceConfidence.UNKNOWN, distanceConfidence(300.0, null))
    }

    @Test
    fun `legacy direct measurements map to inner band without changing their meaning`() {
        listOf("WITHIN_5M", "WITHIN_10M", "WITHIN_15M", "WITHIN_20M", "CLOSE", "AROUND").forEach {
            assertEquals(ProximityBand.WITHIN_100M, proximityBandFromWire(it))
        }
        assertEquals(ProximityBand.WITHIN_1000M, proximityBandFromWire("WITHIN_1000M"))
        assertNull(proximityBandFromWire("WITHIN_5000M"))
    }

    @Test
    fun `only supported radii and former fixed radius are accepted`() {
        assertEquals(500, supportedDiscoveryRadius(20))
        assertEquals(500, supportedDiscoveryRadius(500))
        assertEquals(1000, supportedDiscoveryRadius(1000))
        listOf(-1, 0, 501, 2000).forEach { assertNull(supportedDiscoveryRadius(it)) }
    }

    private fun AbstractPosition.radius(): Float {
        val dx = x - 0.5f
        val dy = y - 0.5f
        return sqrt(dx * dx + dy * dy)
    }
}
