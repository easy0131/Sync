package com.example.myapplication.ui.screens

import androidx.compose.runtime.saveable.Saver
import com.example.myapplication.core.model.ProfileArtist
import com.example.myapplication.core.model.ProfileTrack
import com.google.gson.Gson

// Only the small, user-selected profile drafts enter saved instance state. No tokens or location.
private val draftJson = Gson()

internal val ProfileArtistsSaver = Saver<List<ProfileArtist>, String>(
    save = { draftJson.toJson(it) },
    restore = { json ->
        runCatching { draftJson.fromJson(json, Array<ProfileArtist>::class.java).toList() }.getOrNull()
    },
)

internal val ProfileTracksSaver = Saver<List<ProfileTrack>, String>(
    save = { draftJson.toJson(it) },
    restore = { json ->
        runCatching { draftJson.fromJson(json, Array<ProfileTrack>::class.java).toList() }.getOrNull()
    },
)
