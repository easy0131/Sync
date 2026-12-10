package com.example.myapplication.music.playback

import java.text.Normalizer
import java.util.Locale

enum class MusicService(val displayName: String, val packageName: String) {
    MELON("멜론", "com.iloen.melon"),
    SPOTIFY("Spotify", "com.spotify.music"),
    APPLE_MUSIC("Apple Music", "com.apple.android.music"),
    YOUTUBE_MUSIC("YouTube Music", "com.google.android.apps.youtube.music");
}

data class PlaybackRequest(val title: String, val artist: String, val artworkUrl: String? = null, val externalUrl: String? = null)
data class SpotifyTrackChoice(val uri: String, val title: String, val artist: String, val album: String = "")
enum class PlaybackAction { CHOOSE_APP, NOTIFICATION_ACCESS, CONNECT_SPOTIFY, OPEN_APP, RETRY }

/** Conservative: a title substring (e.g. a cover/live version) is never an exact match. */
internal object TrackIdentity {
    private fun normalize(value: String) = Normalizer.normalize(value, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT).filter(Char::isLetterOrDigit)

    private fun artistNames(value: String): Set<String> = buildSet {
        add(normalize(value))
        // Providers often append the Latin alias: 아이유 (IU).
        Regex("[()（）]").split(value).map(::normalize).filter(String::isNotEmpty).forEach(::add)
    }

    fun matches(request: PlaybackRequest, title: String, artist: String): Boolean =
        normalize(request.title).isNotEmpty() && normalize(request.title) == normalize(title) &&
            artistNames(request.artist).intersect(artistNames(artist)).any(String::isNotEmpty)
}
