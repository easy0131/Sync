package com.example.myapplication.core.model

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

const val DEFAULT_NEARBY_RADIUS_METERS = 500
const val MAX_NEARBY_RADIUS_METERS = 1000

fun nearbyMapScale(radiusMeters: Int): Float = if (radiusMeters > DEFAULT_NEARBY_RADIUS_METERS) 1f else 0.44f / 0.30f

fun nearbyRingFractions(radiusMeters: Int): List<Float> =
    Proximity.entries.take(if (radiusMeters > DEFAULT_NEARBY_RADIUS_METERS) 3 else 2)
        .map { it.outerRadiusFraction * nearbyMapScale(radiusMeters) }

val NearbyRingFractions = nearbyRingFractions(DEFAULT_NEARBY_RADIUS_METERS)

/** Stable demo/fallback placement. Its angle never derives from a physical bearing. */
fun abstractDisplayPosition(handle: String, proximity: Proximity): DisplayPosition {
    val angle = stableHash(handle, 360) * PI / 180.0
    val jitter = stableHash("radius:$handle", 1_000) / 1_000f
    val radius = when (proximity) {
        Proximity.WITHIN_100M -> 0.03f + jitter * 0.09f
        Proximity.WITHIN_500M -> 0.18f + jitter * 0.10f
        Proximity.WITHIN_1000M -> 0.34f + jitter * 0.07f
    }
    return DisplayPosition(
        x = (0.5 + cos(angle) * radius).toFloat(),
        y = (0.5 + sin(angle) * radius).toFloat(),
    )
}

/** Picks a privacy-preserving point inside a band; callers keep it until the band changes. */
fun randomDisplayPosition(
    proximity: Proximity,
    random: Random = Random.Default,
): DisplayPosition {
    val angle = random.nextDouble(0.0, 2.0 * PI)
    val (innerRadius, outerRadius) = when (proximity) {
        Proximity.WITHIN_100M -> 0.03 to 0.12
        Proximity.WITHIN_500M -> 0.18 to 0.28
        Proximity.WITHIN_1000M -> 0.34 to 0.41
    }
    val radius = sqrt(
        random.nextDouble(
            innerRadius * innerRadius,
            outerRadius * outerRadius,
        ),
    )
    return DisplayPosition(
        x = (0.5 + cos(angle) * radius).toFloat(),
        y = (0.5 + sin(angle) * radius).toFloat(),
    )
}

fun DisplayPosition.radiusFromCenter(): Float {
    val dx = x - 0.5f
    val dy = y - 0.5f
    return sqrt(dx * dx + dy * dy)
}

private fun stableHash(value: String, modulo: Int): Int =
    (value.hashCode().toUInt().toLong() % modulo).toInt()
