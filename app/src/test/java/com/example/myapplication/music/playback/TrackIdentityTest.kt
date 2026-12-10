package com.example.myapplication.music.playback

import org.junit.Assert.*
import org.junit.Test

class TrackIdentityTest {
    @Test fun matchesProviderArtistAliasAndSpacing() {
        assertTrue(TrackIdentity.matches(PlaybackRequest("밤편지", "아이유"), "밤편지", "아이유 (IU)"))
        assertTrue(TrackIdentity.matches(PlaybackRequest("Dynamite", "BTS"), "DYNAMITE", "BTS"))
    }
    @Test fun refusesWrongArtistAndAlternateVersion() {
        assertFalse(TrackIdentity.matches(PlaybackRequest("밤편지", "아이유"), "밤편지 (Live)", "아이유"))
        assertFalse(TrackIdentity.matches(PlaybackRequest("밤편지", "아이유"), "밤편지", "다른 가수"))
        assertFalse(TrackIdentity.matches(PlaybackRequest("", ""), "", ""))
    }
}
