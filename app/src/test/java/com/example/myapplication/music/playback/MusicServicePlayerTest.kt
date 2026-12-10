package com.example.myapplication.music.playback

import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.os.Looper
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
class MusicServicePlayerTest {
    private lateinit var player: MusicServicePlayer
    private val backends = mutableListOf<Pair<MusicService, FakeBackend>>()
    private var search: suspend (PlaybackRequest) -> List<SpotifyTrackChoice> = { emptyList() }
    private var youtubeSearch: suspend (PlaybackRequest) -> List<YouTubeTrackChoice> = { emptyList() }

    @Before fun setUp() {
        val app = RuntimeEnvironment.getApplication()
        MusicService.entries.forEach { service ->
            shadowOf(app.packageManager).installPackage(PackageInfo().apply {
                packageName = service.packageName
                applicationInfo = ApplicationInfo().apply { packageName = service.packageName; enabled = true }
            })
        }
        app.getSharedPreferences("music-service-playback", Context.MODE_PRIVATE).edit().clear().commit()
        player = MusicServicePlayer(app, { service -> FakeBackend().also { backends += service to it } }, { search(it) }, { youtubeSearch(it) })
    }
    @After fun tearDown() { player.release(); idle() }
    private fun idle() { shadowOf(Looper.getMainLooper()).idle() }
    private fun start(service: MusicService = MusicService.MELON) {
        player.selectService(service); player.play("밤편지", "아이유"); idle()
    }
    private fun song(title: String = "밤편지", playing: Boolean = true) = PlaybackSnapshot(title, "아이유", playing, !playing)

    @Test fun targetsChosenAppAndRejectsWrongTrack() {
        start(MusicService.APPLE_MUSIC)
        assertEquals(MusicService.APPLE_MUSIC, backends.single().first)
        val backend = backends.single().second
        backend.update(song(playing = false))
        assertTrue(player.state.value.isLoading)
        assertFalse(player.state.value.isPaused)
        backend.update(song("다른 곡"))
        assertFalse(player.state.value.isPlaying)
        assertTrue(player.state.value.isLoading)
        backend.update(song())
        assertTrue(player.state.value.isPlaying)
        player.togglePauseResume()
        assertEquals(1, backend.pauses)
        backend.update(song(playing = false))
        player.togglePauseResume()
        assertEquals(1, backend.resumes)
    }

    @Test fun staleCallbacksCannotChangeNewRequestAndStopPausesOnlyConfirmedSong() {
        start()
        val old = backends.last().second
        old.update(song())
        player.play("새 노래", "다른 가수"); idle()
        assertEquals(1, old.pauses)
        assertTrue(old.closed)
        old.update(song())
        assertEquals("새 노래", player.state.value.title)
        assertFalse(player.state.value.isPlaying)
        player.stop()
        assertEquals(0, backends.last().second.pauses)
    }

    @Test fun leavingSyncCancelsPendingSearchButKeepsConfirmedPlayback() {
        val deferred = CompletableDeferred<List<SpotifyTrackChoice>>()
        search = { deferred.await() }
        start(MusicService.SPOTIFY)
        player.onBackground()
        deferred.complete(listOf(SpotifyTrackChoice("spotify:track:3P3UA61WRQqwCXaoFOTENd", "밤편지", "아이유")))
        idle()
        assertTrue(backends.isEmpty())
        start()
        val backend = backends.single().second
        backend.update(song())
        player.onBackground()
        assertTrue(player.state.value.isPlaying)
        assertEquals(0, backend.pauses)
    }

    @Test fun ambiguousSpotifyResultNeedsExplicitChoice() {
        val choice = SpotifyTrackChoice("spotify:track:3P3UA61WRQqwCXaoFOTENd", "Through the Night", "IU")
        search = { listOf(choice) }
        start(MusicService.SPOTIFY)
        assertTrue(backends.isEmpty())
        assertEquals(listOf(choice), player.choices.value)
        player.chooseSpotifyTrack(choice); idle()
        assertEquals(choice.uri, backends.single().second.uri)
        backends.single().second.update(PlaybackSnapshot(choice.title, choice.artist, true, false, uri = choice.uri))
        assertTrue(player.state.value.isPlaying)
    }

    @Test fun manualTrackChangeDetachesWithoutPausingUsersNewSong() {
        start()
        val backend = backends.single().second
        backend.update(song())
        backend.update(song("직접 고른 곡"))
        player.stop()
        assertTrue(backend.closed)
        assertEquals(0, backend.pauses)
    }

    @Test fun transientEmptyMetadataDoesNotDetachConfirmedTrack() {
        start()
        val backend = backends.single().second
        backend.update(song())
        backend.update(PlaybackSnapshot("", "", true, false))
        assertTrue(player.state.value.isPlaying)
        assertFalse(backend.closed)
        backend.update(song(playing = false))
        assertTrue(player.state.value.isPaused)
        backend.update(song("다른 곡"))
        assertTrue(backend.closed)
    }

    @Test fun youtubeSearchRequiresChoiceAndCachesOnlyConfirmedPlayback() {
        var searches = 0
        val choice = YouTubeTrackChoice("https://music.youtube.com/watch?v=abcdefghijk", "밤편지", "IU")
        youtubeSearch = { searches++; listOf(choice) }
        start(MusicService.YOUTUBE_MUSIC)
        assertTrue(backends.isEmpty())
        assertEquals(listOf(choice), player.youtubeChoices.value)
        player.chooseYouTubeTrack(choice); idle()
        val first = backends.last().second
        assertEquals(choice.url, first.uri)
        first.update(song("다른 곡"))
        assertFalse(player.state.value.isPlaying)
        player.retry(); idle()
        assertEquals(2, searches)
        player.chooseYouTubeTrack(choice); idle()
        backends.last().second.update(song())
        assertTrue(player.state.value.isPlaying)
        player.stop()
        player.play("밤편지", "아이유"); idle()
        assertEquals(2, searches)
        assertEquals(choice.url, backends.last().second.uri)
        player.forgetYouTubeChoice(); idle()
        assertEquals(3, searches)
        assertEquals(listOf(choice), player.youtubeChoices.value)
    }

    @Test fun youtubeDirectLinkUsesUriWithoutCatalogSearchAndCanBeRetried() {
        youtubeSearch = { fail("Direct track URL must not invoke search"); emptyList() }
        player.selectService(MusicService.YOUTUBE_MUSIC)
        player.play("밤편지", "아이유", externalUrl = "https://youtu.be/abcdefghijk?si=ignored"); idle()
        assertEquals("https://music.youtube.com/watch?v=abcdefghijk", backends.single().second.uri)
        player.retry(); idle()
        assertEquals("https://music.youtube.com/watch?v=abcdefghijk", backends.last().second.uri)
        assertEquals(MusicService.YOUTUBE_MUSIC, backends.last().first)
    }

    @Test fun firstProviderSelectionKeepsPendingYoutubeLink() {
        youtubeSearch = { fail("Choosing a provider must retain the direct track URL"); emptyList() }
        player.play("밤편지", "아이유", externalUrl = "https://youtu.be/abcdefghijk"); idle()
        assertEquals(PlaybackAction.CHOOSE_APP, player.state.value.playbackAction)
        assertTrue(backends.isEmpty())
        player.selectService(MusicService.YOUTUBE_MUSIC, retryPending = true); idle()
        assertEquals("https://music.youtube.com/watch?v=abcdefghijk", backends.single().second.uri)
        backends.single().second.update(song())
        assertTrue(player.state.value.isPlaying)
    }

    @Test fun backgroundCancelsYoutubeLookupAndDismissesPendingChoices() {
        val pending = CompletableDeferred<List<YouTubeTrackChoice>>()
        val choice = YouTubeTrackChoice("https://music.youtube.com/watch?v=abcdefghijk", "밤편지", "IU")
        youtubeSearch = { pending.await() }
        start(MusicService.YOUTUBE_MUSIC)
        player.onBackground()
        pending.complete(listOf(choice)); idle()
        assertTrue(backends.isEmpty())
        assertTrue(player.youtubeChoices.value.isEmpty())
        youtubeSearch = { listOf(choice) }
        start(MusicService.YOUTUBE_MUSIC)
        player.onBackground()
        player.chooseYouTubeTrack(choice); idle()
        assertTrue(backends.isEmpty())
        assertTrue(player.youtubeChoices.value.isEmpty())
    }

    private class FakeBackend : PlaybackBackend {
        lateinit var update: (PlaybackSnapshot) -> Unit
        var pauses = 0; var resumes = 0; var closed = false; var uri: String? = null
        override suspend fun start(request: PlaybackRequest, playbackUri: String?, update: (PlaybackSnapshot) -> Unit, failure: () -> Unit) {
            this.update = update; uri = playbackUri
        }
        override fun pause() { pauses++ }
        override fun resume() { resumes++ }
        override fun close() { closed = true }
    }
}
