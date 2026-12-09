package com.example.myapplication.ui.screens

import androidx.compose.runtime.saveable.SaverScope
import com.example.myapplication.core.model.ProfileArtist
import com.example.myapplication.core.model.ProfileTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfileDraftSaversTest {
    private val scope = SaverScope { it is String }

    @Test fun selectedArtistsSurviveSavedStateWithOrderAndOptionalMetadata() {
        val artists = listOf(
            ProfileArtist(1, "ITUNES", "42", "아이유", "https://example.test/artist.jpg", listOf("K-pop")),
            ProfileArtist(2, name = "공백 · 특수문자 \"아티스트\""),
        )
        val saved = with(ProfileArtistsSaver) { scope.save(artists) }!!
        assertEquals(artists, ProfileArtistsSaver.restore(saved))
    }

    @Test fun selectedTracksSurviveSavedStateWithOrderAndOptionalMetadata() {
        val tracks = listOf(
            ProfileTrack(1, "ITUNES", "81", "곡 제목", "아티스트", "앨범", "https://example.test/track.jpg", listOf("Pop", "Soul")),
            ProfileTrack(2, title = "두 번째", artist = "가수"),
        )
        val saved = with(ProfileTracksSaver) { scope.save(tracks) }!!
        assertEquals(tracks, ProfileTracksSaver.restore(saved))
    }

    @Test fun invalidSavedStateDoesNotCrashScreenRestoration() {
        assertNull(ProfileArtistsSaver.restore("invalid"))
        assertNull(ProfileTracksSaver.restore("null"))
    }
}
