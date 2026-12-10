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
import java.security.MessageDigest

/** One requested song, one explicitly selected provider. All entry points share this player. */
class MusicServicePlayer internal constructor(
    context: Context,
    private val backendFactory: (MusicService) -> PlaybackBackend,
    private val searchSpotify: suspend (PlaybackRequest) -> List<SpotifyTrackChoice>,
    private val searchYouTube: suspend (PlaybackRequest) -> List<YouTubeTrackChoice> = { emptyList() },
) {
    constructor(context: Context) : this(context, { service ->
        if (service == MusicService.SPOTIFY) SpotifyPlaybackBackend(context.applicationContext)
        else SessionPlaybackBackend(context.applicationContext, service)
    }, { SpotifyAccount.get(context).search(it) }, YouTubeMusicCatalog(context.applicationContext)::search)
    private val context = context.applicationContext
    private val preferences = context.getSharedPreferences("music-service-playback", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableState = MutableStateFlow(PreviewPlaybackState())
    val state = mutableState.asStateFlow()
    private val mutableService = MutableStateFlow(MusicService.entries.firstOrNull { it.name == preferences.getString("service", null) })
    val service = mutableService.asStateFlow()
    val choices = MutableStateFlow<List<SpotifyTrackChoice>>(emptyList())
    val youtubeChoices = MutableStateFlow<List<YouTubeTrackChoice>>(emptyList())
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

    fun selectService(value: MusicService, retryPending: Boolean = false) {
        val pending = request.takeIf { retryPending && state.value.playbackAction == PlaybackAction.CHOOSE_APP }
        stop()
        mutableService.value = value
        preferences.edit().putString("service", value.name).apply()
        pending?.let { play(it.title, it.artist, it.artworkUrl, it.externalUrl) }
    }

    fun play(title: String, artist: String, artworkUrl: String? = null, externalUrl: String? = null) {
        val next = PlaybackRequest(title.trim(), artist.trim(), artworkUrl, externalUrl)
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
                if (selected == MusicService.YOUTUBE_MUSIC) {
                    chosenUri = YouTubeMusicLink.canonicalize(next.externalUrl) ?: cachedYouTubeLink(next)
                    if (chosenUri == null) {
                        val results = searchYouTube(next).filter { YouTubeMusicLink.canonicalize(it.url) != null }
                        if (id != generation) return@launch
                        if (results.isEmpty()) throw PlaybackFailure(PlaybackAction.RETRY, "YouTube에서 이 곡을 찾지 못했어요.")
                        // Search results include covers and music videos. Never auto-play a guessed result.
                        youtubeChoices.value = results
                        mutableState.value = mutableState.value.copy(isLoading = false)
                        return@launch
                    }
                } else if (selected == MusicService.SPOTIFY) {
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

    fun chooseYouTubeTrack(choice: YouTubeTrackChoice) {
        if (choice !in youtubeChoices.value || service.value != MusicService.YOUTUBE_MUSIC) return
        val next = request ?: return
        chosenUri = YouTubeMusicLink.canonicalize(choice.url) ?: return
        youtubeChoices.value = emptyList()
        mutableState.value = mutableState.value.copy(isLoading = true)
        val id = generation
        job = scope.launch {
            try { startBackend(next, MusicService.YOUTUBE_MUSIC, id) }
            catch (cancelled: CancellationException) { throw cancelled }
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
                // Providers can temporarily clear metadata while loading the requested URI.
                if (snapshot.title.isBlank() || snapshot.artist.isBlank()) return@start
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
                if (!confirmed && selected == MusicService.YOUTUBE_MUSIC) {
                    // Cache only after matching metadata and actual playing state, never a search guess.
                    val key = youtubeCacheKey(next)
                    preferences.edit().putString(key, chosenUri)
                        .putLong("$key:expires", System.currentTimeMillis() + 7 * 24 * 60 * 60 * 1000L).apply()
                }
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
    fun retry() { request?.let { play(it.title, it.artist, it.artworkUrl, it.externalUrl) } }
    fun forgetYouTubeChoice() {
        val previous = request ?: return
        val key = youtubeCacheKey(previous)
        preferences.edit().remove(key).remove("$key:expires").apply()
        play(previous.title, previous.artist, previous.artworkUrl)
    }
    private fun youtubeCacheKey(request: PlaybackRequest): String {
        val identity = "${request.title}\u0000${request.artist}".toByteArray(Charsets.UTF_8)
        return "youtube:" + MessageDigest.getInstance("SHA-256").digest(identity).joinToString("") { "%02x".format(it) }
    }
    private fun cachedYouTubeLink(request: PlaybackRequest): String? {
        val key = youtubeCacheKey(request)
        if (preferences.getLong("$key:expires", 0) <= System.currentTimeMillis()) {
            preferences.edit().remove(key).remove("$key:expires").apply()
            return null
        }
        return YouTubeMusicLink.canonicalize(preferences.getString(key, null))
    }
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
        choices.value = emptyList(); youtubeChoices.value = emptyList(); request = null
        mutableState.value = PreviewPlaybackState()
    }
    /** No delayed search may start a new song after the user leaves Sync. */
    fun onBackground() { if (state.value.isLoading || choices.value.isNotEmpty() || youtubeChoices.value.isNotEmpty()) stop() }
    fun release() { stop(); scope.cancel() }
}
