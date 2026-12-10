package com.example.myapplication.core.model

fun nearbyRadiusLabel(radiusMeters: Int): String =
    if (radiusMeters == MAX_NEARBY_RADIUS_METERS) "1km" else "${radiusMeters}m"

fun MelodyUiState.canExpandNearbyRadius(): Boolean =
    sharingState == SharingState.ACTIVE &&
        nearbyLoadState in setOf(NearbyLoadState.READY, NearbyLoadState.EMPTY) &&
        discoveryRadiusMeters == DEFAULT_NEARBY_RADIUS_METERS &&
        nearbyListeners.size < 3

/** Ignore responses from a search that was in flight before the radius changed. */
fun MelodyUiState.acceptsNearbySnapshot(radiusMeters: Int?): Boolean =
    !nearbyRadiusUpdating && (radiusMeters == null || radiusMeters == discoveryRadiusMeters)

fun List<NearbyListener>.withinDiscoveryRadius(radiusMeters: Int): List<NearbyListener> =
    filter { radiusMeters > DEFAULT_NEARBY_RADIUS_METERS || it.proximity != Proximity.WITHIN_1000M }
