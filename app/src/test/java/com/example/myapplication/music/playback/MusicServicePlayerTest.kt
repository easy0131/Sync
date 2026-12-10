package com.example.myapplication.music.playback

import android.app.Application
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

    @Before fun setUp() {
        val app = RuntimeEnvironment.getApplication()
        MusicService.entries.forEach { service ->
            shadowOf(app.packageManager).installPackage(PackageInfo().apply {
                packageName = service.packageName
                applicationInfo = ApplicationInfo().apply { packageName = service.packageName; enabled = true }
            })
        }
        player = MusicServicePlayer(app, { service -> FakeBackend().also { backends += service to it } }, { search(it) })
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

    private class FakeBackend : PlaybackBackend {
        lateinit var update: (PlaybackSnapshot) -> Unit
        var pauses = 0; var resumes = 0; var closed = false; var uri: String? = null
        override suspend fun start(request: PlaybackRequest, spotifyUri: String?, update: (PlaybackSnapshot) -> Unit, failure: () -> Unit) {
            this.update = update; uri = spotifyUri
        }
        override fun pause() { pauses++ }
        override fun resume() { resumes++ }
        override fun close() { closed = true }
    }
}
