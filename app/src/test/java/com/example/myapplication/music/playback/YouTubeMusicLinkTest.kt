package com.example.myapplication.music.playback

import org.junit.Assert.*
import org.junit.Test

class YouTubeMusicLinkTest {
    @Test fun normalizesSingleTrackLinksWithoutTrackingOrPlaylistParameters() {
        val expected = "https://music.youtube.com/watch?v=abcdefghijk"
        assertEquals(expected, YouTubeMusicLink.canonicalize("https://youtu.be/abcdefghijk?si=tracking"))
        assertEquals(expected, YouTubeMusicLink.canonicalize("https://www.youtube.com/watch?v=abcdefghijk&list=playlist"))
        assertEquals(expected, YouTubeMusicLink.canonicalize(expected))
    }
    @Test fun rejectsOtherOriginsCredentialsInvalidIdsAndAmbiguousVideoParameters() {
        listOf("http://music.youtube.com/watch?v=abcdefghijk", "https://music.youtube.com.evil.test/watch?v=abcdefghijk",
            "https://user@music.youtube.com/watch?v=abcdefghijk", "https://music.youtube.com:8443/watch?v=abcdefghijk",
            "https://music.youtube.com/watch?v=short", "https://music.youtube.com/watch?v=abcdefghijk&v=01234567890",
            "https://youtu.be/abcdefghijk/extra", "https://music.youtube.com/playlist?list=abcdefghijk",
            "intent://music.youtube.com/watch?v=abcdefghijk", "").forEach { assertNull(it, YouTubeMusicLink.canonicalize(it)) }
    }
}
