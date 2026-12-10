package com.example.myapplication.music.playback

import android.content.Context
import android.content.Intent
import com.example.myapplication.core.model.PreviewPlaybackState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/** One requested song, one explicitly selected provider. All entry points share this player. */
class MusicServicePlayer internal constructor(
    context: Context,
    private val backendFactory: (MusicService) -> PlaybackBackend,
    private val searchSpotify: suspend (PlaybackRequest) -> List<SpotifyTrackChoice>,
) {
    constructor(context: Context) : this(context, { service ->
        if (service == MusicService.SPOTIFY) SpotifyPlaybackBackend(context.applicationContext)
        else SessionPlaybackBackend(context.applicationContext, service)
    }, { SpotifyAccount.get(context).search(it) })
    private val context = context.applicationContext
    private val preferences = context.getSharedPreferences("music-service-playback", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableState = MutableStateFlow(PreviewPlaybackState())
    val state = mutableState.asStateFlow()
    private val mutableService = MutableStateFlow(MusicService.entries.firstOrNull { it.name == preferences.getString("service", null) })
    val service = mutableService.asStateFlow()
    val choices = MutableStateFlow<List<SpotifyTrackChoice>>(emptyList())
    private var request: PlaybackRequest? = null
    private var backend: PlaybackBackend? = null
    private var job: Job? = null
    private var timeout: Job? = null
    private var generation = 0L
    private var confirmed = false
    private var chosenUri: String? = null

    fun isInstalled(service: MusicService): Boolean = runCatching {
        context.packageManager.getApplicationInfo(service.packageName, 0).enabled
    }.getOrDefault(false)

    fun selectService(value: MusicService) {
        stop()
        mutableService.value = value
        preferences.edit().putString("service", value.name).apply()
    }

    fun play(title: String, artist: String, artworkUrl: String? = null) {
        val next = PlaybackRequest(title.trim(), artist.trim(), artworkUrl)
        stop()
        request = next
        if (next.title.isBlank() || next.artist.isBlank()) {
            fail("곡 제목과 아티스트 정보가 필요해요.", PlaybackAction.RETRY)
            return
        }
        val selected = service.value
        if (selected == null) { fail("재생할 음악 앱을 선택해 주세요.", PlaybackAction.CHOOSE_APP); return }
        if (!isInstalled(selected)) { fail("${selected.displayName} 앱을 먼저 설치해 주세요.", PlaybackAction.CHOOSE_APP); return }
        mutableState.value = PreviewPlaybackState(title = next.title, artist = next.artist,
            artworkUrl = next.artworkUrl, isLoading = true, providerName = selected.displayName)
        val id = generation
        job = scope.launch {
            try {
                if (selected == MusicService.SPOTIFY) {
                    val results = searchSpotify(next)
                    if (id != generation) return@launch
                    val exact = results.filter { TrackIdentity.matches(next, it.title, it.artist) }
                    if (exact.size == 1) {
                        chosenUri = exact.single().uri
                    } else if (results.isNotEmpty()) {
                        choices.value = results
                        mutableState.value = mutableState.value.copy(isLoading = false)
                        return@launch
                    } else {
                        throw PlaybackFailure(PlaybackAction.OPEN_APP, "Spotify에서 이 곡을 찾지 못했어요.")
                    }
                }
                startBackend(next, selected, id)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { if (id == generation) handleFailure(error) }
        }
    }

    fun chooseSpotifyTrack(choice: SpotifyTrackChoice) {
        if (choice !in choices.value || service.value != MusicService.SPOTIFY) return
        val next = request ?: return
        chosenUri = choice.uri
        choices.value = emptyList()
        mutableState.value = mutableState.value.copy(isLoading = true)
        val id = generation
        job = scope.launch {
            try { startBackend(next, MusicService.SPOTIFY, id) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { if (id == generation) handleFailure(error) }
        }
    }

    private suspend fun startBackend(next: PlaybackRequest, selected: MusicService, id: Long) {
        val target = backendFactory(selected)
        backend = target
        timeout = scope.launch {
            delay(25_000)
            if (id == generation && !confirmed) {
                job?.cancel()
                target.close()
                fail("${selected.displayName}에서 요청한 곡의 재생을 확인하지 못했어요. 음악 앱에서 곡과 이용권을 확인해 주세요.", PlaybackAction.OPEN_APP)
            }
        }
        withTimeout(22_000) {
            target.start(next, chosenUri, update = { snapshot ->
                if (id != generation) return@start
                val matches = if (selected == MusicService.SPOTIFY) snapshot.uri == chosenUri
                    else TrackIdentity.matches(next, snapshot.title, snapshot.artist)
                if (!matches) {
                    if (confirmed) {
                        // The user or provider changed tracks. Stop following; do not pause their new song.
                        confirmed = false
                        timeout?.cancel()
                        target.close()
                        fail("음악 앱에서 다른 곡으로 변경됐어요.", PlaybackAction.RETRY)
                    }
                    return@start
                }
                if (confirmed && snapshot.ended) {
                    confirmed = false
                    target.close()
                    mutableState.value = mutableState.value.copy(isPlaying = false, isPaused = false)
                    return@start
                }
                // A paused snapshot can be the previous session state before the search is handled.
                if (!confirmed && !snapshot.playing) return@start
                if (!snapshot.playing && !snapshot.paused) return@start
                confirmed = true
                timeout?.cancel()
                mutableState.value = PreviewPlaybackState(title = snapshot.title, artist = snapshot.artist,
                    artworkUrl = next.artworkUrl, isPlaying = snapshot.playing, isPaused = snapshot.paused,
                    providerName = selected.displayName, positionMs = snapshot.positionMs, durationMs = snapshot.durationMs)
            }, failure = {
                if (id == generation) {
                    confirmed = false
                    target.close()
                    fail("음악 앱 연결이 끊겼어요. 다시 재생해 주세요.", PlaybackAction.RETRY)
                }
            })
        }
    }

    private fun handleFailure(error: Throwable) {
        backend?.close(); backend = null; timeout?.cancel()
        val failure = error as? PlaybackFailure
        fail(failure?.message ?: "음악 앱 연결에 실패했어요. 잠시 후 다시 시도해 주세요.", failure?.action ?: PlaybackAction.RETRY)
    }
    private fun fail(message: String, action: PlaybackAction) {
        mutableState.value = PreviewPlaybackState(title = request?.title.orEmpty(), artist = request?.artist.orEmpty(),
            artworkUrl = request?.artworkUrl, providerName = service.value?.displayName,
            errorMessage = message, playbackAction = action)
    }
    fun retry() { request?.let { play(it.title, it.artist, it.artworkUrl) } }
    fun clearError() { mutableState.value = mutableState.value.copy(errorMessage = null, playbackAction = null) }
    fun disconnectSpotify() {
        stop()
        scope.launch { SpotifyAccount.get(context).disconnect() }
    }
    fun togglePauseResume() {
        if (!confirmed) return
        runCatching { if (state.value.isPaused) backend?.resume() else backend?.pause() }
            .onFailure(::handleFailure)
    }
    fun openSelectedApp() {
        val selected = service.value ?: return
        val launch = context.packageManager.getLaunchIntentForPackage(selected.packageName)
        if (launch == null) { fail("음악 앱을 열 수 없어요.", PlaybackAction.CHOOSE_APP); return }
        runCatching { context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { fail("음악 앱을 열 수 없어요.", PlaybackAction.RETRY) }
    }
    fun stop() {
        generation++
        job?.cancel(); job = null; timeout?.cancel(); timeout = null
        if (confirmed) runCatching { backend?.pause() }
        backend?.close(); backend = null; confirmed = false; chosenUri = null
        choices.value = emptyList(); request = null
        mutableState.value = PreviewPlaybackState()
    }
    /** No delayed search may start a new song after the user leaves Sync. */
    fun onBackground() { if (state.value.isLoading || choices.value.isNotEmpty()) stop() }
    fun release() { stop(); scope.cancel() }
}
