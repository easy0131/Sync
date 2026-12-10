package com.example.myapplication.music.playback

import org.junit.Assert.*
import org.junit.Test

class SpotifyCallbackTest {
    @Test fun acceptsOnlyMatchingRecentState() {
        assertTrue(SpotifyAccount.isValidCallback("random-state", "random-state", 1000, 2000))
        assertFalse(SpotifyAccount.isValidCallback("random-state", "forged-state", 1000, 2000))
        assertFalse(SpotifyAccount.isValidCallback("random-state", null, 1000, 2000))
        assertFalse(SpotifyAccount.isValidCallback("", "", 1000, 2000))
        assertFalse(SpotifyAccount.isValidCallback("random-state", "random-state", 1000, 601001))
        assertFalse(SpotifyAccount.isValidCallback("random-state", "random-state", 2000, 1000))
    }
}
