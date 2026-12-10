package com.example.myapplication.music.playback

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.net.Uri
import com.example.myapplication.BuildConfig
import com.example.myapplication.service.NowPlayingNotificationListenerService
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.client.CallResult
import com.spotify.protocol.client.Subscription
import com.spotify.protocol.types.PlayerState
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal data class PlaybackSnapshot(
    val title: String, val artist: String, val playing: Boolean, val paused: Boolean,
    val positionMs: Long = 0, val durationMs: Long = 0, val uri: String? = null,
    val ended: Boolean = false,
)

internal interface PlaybackBackend {
    suspend fun start(request: PlaybackRequest, playbackUri: String?, update: (PlaybackSnapshot) -> Unit, failure: () -> Unit)
    fun pause()
    fun resume()
    /** Unsubscribe only. Closing Sync must not stop independently owned music. */
    fun close()
}

internal class SessionPlaybackBackend(private val context: Context, private val service: MusicService) : PlaybackBackend {
    private var controller: MediaController? = null
    private var callback: MediaController.Callback? = null
    private val handler = Handler(Looper.getMainLooper())
    private var polling: Runnable? = null

    override suspend fun start(request: PlaybackRequest, playbackUri: String?, update: (PlaybackSnapshot) -> Unit, failure: () -> Unit) {
        val youtubeUrl = if (service == MusicService.YOUTUBE_MUSIC) {
            YouTubeMusicLink.canonicalize(playbackUri)
                ?: throw PlaybackFailure(PlaybackAction.RETRY, "YouTube Music 곡 링크를 확인해 주세요.")
        } else null
        if (!NowPlayingNotificationListenerService.isEnabled(context))
            throw PlaybackFailure(PlaybackAction.NOTIFICATION_ACCESS, "음악 앱을 제어하려면 Sync의 알림 접근을 허용해 주세요.")
        val manager = context.getSystemService(MediaSessionManager::class.java)
        val component = ComponentName(context, NowPlayingNotificationListenerService::class.java)
        fun activeController(): MediaController? {
            val sessions = try { manager.getActiveSessions(component) } catch (_: SecurityException) {
                throw PlaybackFailure(PlaybackAction.NOTIFICATION_ACCESS, "Sync의 알림 접근 권한을 확인해 주세요.")
            }
            return sessions.filter { it.packageName == service.packageName }
                .maxByOrNull { if (it.playbackState?.state == PlaybackState.STATE_PLAYING) 1 else 0 }
        }
        val selected = activeController()
            ?: throw PlaybackFailure(PlaybackAction.OPEN_APP, "${service.displayName}에서 로그인하고 곡을 한 번 재생한 뒤 돌아와 주세요.")
        controller = selected
        fun refresh() {
            val metadata = selected.metadata ?: return
            val state = selected.playbackState ?: return
            update(PlaybackSnapshot(
                metadata.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
                metadata.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
                state.state == PlaybackState.STATE_PLAYING, state.state == PlaybackState.STATE_PAUSED,
                state.position.coerceAtLeast(0), metadata.getLong(MediaMetadata.METADATA_KEY_DURATION),
                metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_ID),
                state.state == PlaybackState.STATE_STOPPED || state.state == PlaybackState.STATE_NONE || state.state == PlaybackState.STATE_ERROR,
            ))
        }
        callback = object : MediaController.Callback() {
            override fun onMetadataChanged(metadata: MediaMetadata?) = refresh()
            override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
            override fun onSessionDestroyed() = failure()
        }.also { selected.registerCallback(it, handler) }
        // Do not request audio focus: the selected music app owns the audio output.
        if (youtubeUrl != null) {
            selected.transportControls.playFromUri(Uri.parse(youtubeUrl), null)
        } else selected.transportControls.playFromSearch("${request.artist} ${request.title}", null)
        polling = object : Runnable {
            override fun run() {
                runCatching { refresh() }.onFailure { failure() }
                if (controller === selected) handler.postDelayed(this, 1000)
            }
        }.also { handler.postDelayed(it, 500) }
    }
    override fun pause() { controller?.transportControls?.pause() }
    override fun resume() { controller?.transportControls?.play() }
    override fun close() {
        polling?.let(handler::removeCallbacks)
        callback?.let { controller?.unregisterCallback(it) }
        polling = null; callback = null; controller = null
    }
}

internal class SpotifyPlaybackBackend(private val context: Context) : PlaybackBackend {
    private var remote: SpotifyAppRemote? = null
    private var subscription: Subscription<PlayerState>? = null
    private var failure: (() -> Unit)? = null
    private val handler = Handler(Looper.getMainLooper())
    private var polling: Runnable? = null

    override suspend fun start(request: PlaybackRequest, playbackUri: String?, update: (PlaybackSnapshot) -> Unit, failure: () -> Unit) {
        checkNotNull(playbackUri)
        this.failure = failure
        val connected = suspendCancellableCoroutine<SpotifyAppRemote> { continuation ->
            val params = ConnectionParams.Builder(BuildConfig.SPOTIFY_CLIENT_ID)
                .setRedirectUri(SpotifyAccount.REDIRECT_URI).showAuthView(false).build()
            SpotifyAppRemote.connect(context, params, object : Connector.ConnectionListener {
                override fun onConnected(appRemote: SpotifyAppRemote) {
                    if (continuation.isActive) continuation.resume(appRemote, onCancellation = { _, value, _ ->
                        SpotifyAppRemote.disconnect(value)
                    }) else SpotifyAppRemote.disconnect(appRemote)
                }
                override fun onFailure(throwable: Throwable) {
                    if (continuation.isActive) continuation.resumeWithException(
                        PlaybackFailure(PlaybackAction.CONNECT_SPOTIFY, "Spotify 연결을 확인해 주세요. 앱을 열고 로그인한 뒤 다시 연결할 수 있어요."))
                }
            })
        }
        remote = connected
        if (!connected.userApi.capabilities.awaitResult().canPlayOnDemand)
            throw PlaybackFailure(PlaybackAction.OPEN_APP, "Spotify에서 곡을 지정해 재생할 수 있는 이용권이 필요해요.")
        fun emitState(state: PlayerState) {
            if (remote !== connected) return
            val track = state.track ?: return
            update(PlaybackSnapshot(track.name, track.artist.name, !state.isPaused, state.isPaused,
                state.playbackPosition, track.duration, track.uri))
        }
        subscription = connected.playerApi.subscribeToPlayerState().also { events ->
            events.setEventCallback(::emitState)
            events.setErrorCallback { if (remote === connected) failure() }
        }
        connected.playerApi.play(playbackUri).awaitResult()
        polling = object : Runnable {
            override fun run() {
                if (remote !== connected) return
                connected.playerApi.playerState.setResultCallback(::emitState)
                    .setErrorCallback { if (remote === connected) failure() }
                handler.postDelayed(this, 1000)
            }
        }.also { handler.postDelayed(it, 1000) }
    }
    override fun pause() { remote?.playerApi?.pause()?.setErrorCallback { failure?.invoke() } }
    override fun resume() { remote?.playerApi?.resume()?.setErrorCallback { failure?.invoke() } }
    override fun close() {
        polling?.let(handler::removeCallbacks); polling = null
        subscription?.cancel(); subscription = null
        remote?.let(SpotifyAppRemote::disconnect); remote = null; failure = null
    }
    private suspend fun <T> CallResult<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
        setResultCallback { if (continuation.isActive) continuation.resume(it) }
        setErrorCallback { if (continuation.isActive) continuation.resumeWithException(
            PlaybackFailure(PlaybackAction.RETRY, "Spotify가 곡 재생 요청을 처리하지 못했어요.")) }
        continuation.invokeOnCancellation { cancel() }
    }
}
