package com.example.myapplication.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.model.MainTab
import com.example.myapplication.core.model.NearbyListener
import com.example.myapplication.core.model.Track
import com.example.myapplication.core.model.ReportReason
import com.example.myapplication.core.model.ProfileArtist
import com.example.myapplication.core.model.MusicSearchResult
import com.example.myapplication.core.model.ProfilePrivacySettings
import com.example.myapplication.core.model.ProfileTrack
import com.example.myapplication.audio.MusicPreviewPlayer
import com.example.myapplication.data.DemoMelodyRepository
import com.example.myapplication.data.MelodyRepository
import com.example.myapplication.data.AvatarCustomization
import com.example.myapplication.data.presence.PresenceSyncCoordinator
import com.example.myapplication.data.remote.AuthRepository
import com.example.myapplication.data.remote.ApiClient
import com.example.myapplication.data.remote.MusicSearchRepository
import com.example.myapplication.data.remote.TokenResponse
import com.example.myapplication.data.local.SecureTokenStore
import com.example.myapplication.data.local.StoredSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

private const val NEARBY_PREVIEW_TRACK_STABILITY_MILLIS = 700L
private const val STOPPED_PREVIEW_FOLLOW_KEY = "\u0000stopped"
internal fun List<NearbyListener>.findPreviewSource(
    nearbyHandle: String?,
    profileHandle: String?,
): NearbyListener? {
    val normalizedProfile = profileHandle?.trim()?.takeIf(String::isNotEmpty)?.lowercase()
    return normalizedProfile?.let { profile ->
        firstOrNull { it.profileHandle?.trim()?.lowercase() == profile }
    } ?: nearbyHandle?.let { handle -> firstOrNull { it.nearbyHandle == handle } }
}

sealed interface LoginUiState {
    data object Idle : LoginUiState
    data object Loading : LoginUiState
    data class Success(
        val expiresInSeconds: Long,
        val isNewUser: Boolean = false,
        val onboardingComplete: Boolean = false,
    ) : LoginUiState
    data class ReauthenticationRequired(val accountAlias: String?) : LoginUiState
    data class Error(val message: String) : LoginUiState
}

sealed interface EmailAvailabilityUiState {
    data object Idle : EmailAvailabilityUiState
    data object Loading : EmailAvailabilityUiState
    data class Available(val email: String) : EmailAvailabilityUiState
    data class Unavailable(val email: String) : EmailAvailabilityUiState
    data class Error(val message: String) : EmailAvailabilityUiState
}

sealed interface MusicSearchUiState {
    data object Idle : MusicSearchUiState
    data class Loading(val query: String) : MusicSearchUiState
    data class Success(
        val query: String,
        val results: List<MusicSearchResult>,
    ) : MusicSearchUiState
    data class Error(val query: String, val message: String) : MusicSearchUiState
}

data class GenreCatalogUiState(
    val genres: List<String> = emptyList(),
    val loading: Boolean = false,
    val errorMessage: String? = null,
)

class MelodyViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: MelodyRepository = DemoMelodyRepository(application)
    private val authRepository by lazy { AuthRepository() }
    private val musicSearchRepository by lazy { MusicSearchRepository() }
    private val presenceCoordinator = PresenceSyncCoordinator.get(application)
    private val musicPreviewPlayer = MusicPreviewPlayer(application)
    private val _loginState = MutableStateFlow<LoginUiState>(LoginUiState.Idle)
    private val _emailAvailabilityState = MutableStateFlow<EmailAvailabilityUiState>(EmailAvailabilityUiState.Idle)
    @Volatile private var accessToken: String? = null
    private var refreshToken: String? = null
    private var removeAccessTokenListener: (() -> Unit)? = null
    private val tokenStore = SecureTokenStore(application)
    private val sessionProfileApi by lazy { ApiClient.createProfileApi() }
    private val _musicSearchState = MutableStateFlow<MusicSearchUiState>(MusicSearchUiState.Idle)
    private val _genreCatalogState = MutableStateFlow(GenreCatalogUiState())
    private var musicSearchJob: Job? = null
    private var nowPlayingPreviewJob: Job? = null
    private var previewLookupJob: Job? = null
    private var followedNearbyTransitionJob: Job? = null
    private var followedNearbyHandle: String? = null
    private var followedNearbyProfileHandle: String? = null
    private var followedNearbyTrackKey: String? = null
    private var followedNearbyPendingTrackKey: String? = null

    val uiState = repository.state
    val loginState = _loginState.asStateFlow()
    val emailAvailabilityState = _emailAvailabilityState.asStateFlow()
    val musicSearchState = _musicSearchState.asStateFlow()
    val genreCatalogState = _genreCatalogState.asStateFlow()
    val previewPlaybackState = musicPreviewPlayer.state

    init {
        loadGenreCatalog()
        removeAccessTokenListener = ApiClient.addAccessTokenListener { refreshedToken ->
            viewModelScope.launch {
                accessToken = refreshedToken
                repository.refreshSession(refreshedToken)
            }
        }
        ApiClient.configureSession(tokenStore) {
            viewModelScope.launch {
                repository.logout()
                accessToken = null
                refreshToken = null
                _loginState.value = LoginUiState.ReauthenticationRequired(null)
            }
        }
        tokenStore.load()?.let { stored ->
            val storedRefresh = stored.refreshToken
            if (storedRefresh == null) {
                restoreAccessOnlySession(stored, showLoading = true)
            } else {
                _loginState.value = LoginUiState.Loading
                viewModelScope.launch {
                    authRepository.refresh(storedRefresh)
                        .onSuccess(::acceptSession)
                        .onFailure(::handleSessionRestoreFailure)
                }
            }
        }
        viewModelScope.launch {
            repository.state.collect { state ->
                if (followedNearbyHandle == null && followedNearbyProfileHandle == null) {
                    return@collect
                }
                val listener = state.nearbyListeners.findPreviewSource(
                    followedNearbyHandle,
                    followedNearbyProfileHandle,
                )
                listener?.let {
                    followedNearbyHandle = it.nearbyHandle
                    followedNearbyProfileHandle = it.profileHandle ?: followedNearbyProfileHandle
                }
                val track = listener?.currentTrack
                val preview = musicPreviewPlayer.state.value
                val previewActive = preview.isPlaying || preview.isPaused || preview.isLoading
                if (!previewActive) {
                    followedNearbyTransitionJob?.cancel()
                    followedNearbyTransitionJob = null
                    followedNearbyPendingTrackKey = null
                    return@collect
                }
                val trackKey = track?.previewFollowKey()
                if (trackKey == followedNearbyTrackKey) {
                    followedNearbyTransitionJob?.cancel()
                    followedNearbyTransitionJob = null
                    followedNearbyPendingTrackKey = null
                    return@collect
                }
                val candidateKey = trackKey ?: STOPPED_PREVIEW_FOLLOW_KEY
                if (followedNearbyTransitionJob?.isActive == true &&
                    followedNearbyPendingTrackKey == candidateKey
                ) {
                    // Presence snapshots arrive about once per second. Do not restart the
                    // stability window for an unchanged candidate or a 1.5 second debounce can
                    // never finish.
                    return@collect
                }
                followedNearbyTransitionJob?.cancel()
                followedNearbyPendingTrackKey = candidateKey
                followedNearbyTransitionJob = viewModelScope.launch {
                    delay(NEARBY_PREVIEW_TRACK_STABILITY_MILLIS)
                    val latestListener = repository.state.value.nearbyListeners.findPreviewSource(
                        followedNearbyHandle,
                        followedNearbyProfileHandle,
                    )
                    latestListener?.let {
                        followedNearbyHandle = it.nearbyHandle
                        followedNearbyProfileHandle = it.profileHandle ?: followedNearbyProfileHandle
                    }
                    val latestTrack = latestListener?.currentTrack
                    val latestCandidateKey = latestTrack?.previewFollowKey()
                        ?: STOPPED_PREVIEW_FOLLOW_KEY
                    followedNearbyTransitionJob = null
                    followedNearbyPendingTrackKey = null
                    if (latestCandidateKey != candidateKey) {
                        return@launch
                    } else if (latestTrack == null) {
                        stopMusicPreview()
                    } else if (latestTrack.previewFollowKey() != followedNearbyTrackKey) {
                        playMusicPreview(
                            title = latestTrack.title,
                            artist = latestTrack.artist,
                            sourceNearbyHandle = latestListener.nearbyHandle,
                            sourceNearbyProfileHandle = latestListener.profileHandle,
                        )
                    }
                }
            }
        }
    }

    fun loadGenreCatalog() {
        if (_genreCatalogState.value.loading) return
        viewModelScope.launch {
            _genreCatalogState.value = _genreCatalogState.value.copy(loading = true, errorMessage = null)
            runCatching { musicSearchRepository.genres() }
                .onSuccess { genres ->
                    _genreCatalogState.value = if (genres.isEmpty()) {
                        GenreCatalogUiState(errorMessage = "장르 목록이 비어 있어요. 다시 불러와 주세요.")
                    } else {
                        GenreCatalogUiState(genres = genres)
                    }
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    _genreCatalogState.value = GenreCatalogUiState(
                        genres = _genreCatalogState.value.genres,
                        errorMessage = "장르 목록을 준비하지 못했어요.",
                    )
                }
        }
    }

    private fun acceptSession(response: TokenResponse) {
        accessToken = response.accessToken
        refreshToken = response.refreshToken
        tokenStore.save(response.accessToken, response.refreshToken)
        repository.authenticate(response.accessToken)
        if (response.onboardingComplete) repository.completeOnboarding()
        _loginState.value = LoginUiState.Success(
            response.expiresInSeconds,
            response.isNewUser,
            response.onboardingComplete,
        )
    }

    private fun restoreAccessOnlySession(
        stored: StoredSession,
        showLoading: Boolean,
    ) {
        if (showLoading) _loginState.value = LoginUiState.Loading
        viewModelScope.launch {
            runCatching { sessionProfileApi.me("Bearer ${stored.accessToken}") }
                .onSuccess {
                    accessToken = stored.accessToken
                    repository.authenticate(stored.accessToken)
                    _loginState.value = LoginUiState.Success(
                        expiresInSeconds = 0,
                        onboardingComplete = repository.state.value.isOnboardingComplete,
                    )
                }
                .onFailure { error ->
                    if (showLoading) handleSessionRestoreFailure(error)
                }
        }
    }

    private fun handleSessionRestoreFailure(error: Throwable) {
        tokenStore.clear()
        accessToken = null
        refreshToken = null
        _loginState.value = if (error is HttpException && error.code() in setOf(401, 403)) {
            LoginUiState.ReauthenticationRequired(null)
        } else {
            LoginUiState.Error("온라인 세션을 복구하지 못했어요. 다시 로그인해 주세요.")
        }
    }

    fun login(email: String, password: String) {
        if (_loginState.value == LoginUiState.Loading) return
        viewModelScope.launch {
            _loginState.value = LoginUiState.Loading
            authRepository.login(email, password)
                .onSuccess(::acceptSession)
                .onFailure { error ->
                    _loginState.value = LoginUiState.Error(
                        when {
                            error is HttpException && error.code() == 401 ->
                                "이메일 또는 비밀번호가 일치하지 않아요."
                            isNetworkFailure(error) ->
                                "서버에 연결하지 못했어요. 인터넷 연결을 확인해 주세요."
                            else -> "로그인하지 못했습니다. 잠시 후 다시 시도해 주세요."
                        }
                    )
                }
        }
    }

    fun checkEmailAvailability(email: String) {
        if (_emailAvailabilityState.value == EmailAvailabilityUiState.Loading) return
        viewModelScope.launch {
            _emailAvailabilityState.value = EmailAvailabilityUiState.Loading
            authRepository.emailAvailability(email)
                .onSuccess { response ->
                    _emailAvailabilityState.value = if (response.available) {
                        EmailAvailabilityUiState.Available(response.email)
                    } else {
                        EmailAvailabilityUiState.Unavailable(response.email)
                    }
                }
                .onFailure {
                    _emailAvailabilityState.value = EmailAvailabilityUiState.Error(
                        "중복 확인에 실패했습니다. 잠시 후 다시 시도해 주세요."
                    )
                }
        }
    }

    fun resetEmailAvailability() {
        _emailAvailabilityState.value = EmailAvailabilityUiState.Idle
    }

    fun signup(email: String, password: String, passwordConfirmation: String, displayName: String) {
        if (_loginState.value == LoginUiState.Loading) return
        viewModelScope.launch {
            _loginState.value = LoginUiState.Loading
            authRepository.signup(email, password, passwordConfirmation, displayName)
                .onSuccess(::acceptSession)
                .onFailure { error ->
                    _loginState.value = LoginUiState.Error(
                        if (error is HttpException && error.code() == 409) "이미 가입된 이메일입니다."
                        else "회원가입하지 못했습니다. 입력 내용을 다시 확인해 주세요."
                    )
                }
        }
    }

    fun logout() {
        val stored = tokenStore.load()
        val access = stored?.accessToken ?: accessToken
        val refresh = stored?.refreshToken ?: refreshToken
        clearSession()
        viewModelScope.launch {
            if (access != null) authRepository.logout(access, refresh)
        }
    }

    private fun clearSession() {
        repository.logout()
        accessToken = null
        refreshToken = null
        tokenStore.clear()
        _loginState.value = LoginUiState.Idle
    }

    fun deleteAccount() {
        val access = tokenStore.load()?.accessToken ?: accessToken ?: return
        viewModelScope.launch {
            authRepository.deleteAccount(access)
                .onSuccess { clearSession() }
                .onFailure { repository.clearFeedback() }
        }
    }

    private fun isNetworkFailure(error: Throwable): Boolean = error is IOException ||
        error.cause is IOException

    fun loginWithGoogle(idToken: String) {
        if (_loginState.value == LoginUiState.Loading) return
        viewModelScope.launch {
            _loginState.value = LoginUiState.Loading
            authRepository.googleLogin(idToken)
                .onSuccess(::acceptSession)
                .onFailure {
                    _loginState.value = LoginUiState.Error(
                        "Google 로그인에 실패했습니다. 잠시 후 다시 시도해주세요."
                    )
                }
        }
    }

    fun searchMusic(keyword: String) {
        val query = keyword.trim()
        if (query.isBlank()) {
            clearMusicSearch()
            return
        }
        musicSearchJob?.cancel()
        musicSearchJob = viewModelScope.launch {
            _musicSearchState.value = MusicSearchUiState.Loading(query)
            runCatching { musicSearchRepository.search(query) }
                .onSuccess { results ->
                    _musicSearchState.value = if (results.isEmpty()) {
                        MusicSearchUiState.Error(query, "검색 결과가 없어요. 다른 이름으로 찾아보세요.")
                    } else {
                        MusicSearchUiState.Success(query, results)
                    }
                }
                .onFailure { error ->
                    if (error !is CancellationException) {
                        _musicSearchState.value = MusicSearchUiState.Error(
                            query,
                            "음악을 검색하지 못했어요. 연결을 확인하고 다시 시도해 주세요.",
                        )
                    }
                }
        }
    }

    fun clearMusicSearch() {
        musicSearchJob?.cancel()
        musicSearchJob = null
        _musicSearchState.value = MusicSearchUiState.Idle
    }

    fun autoPlayPublicProfileNowPlaying(profile: com.example.myapplication.core.model.PublicProfile?) {
        val currentPreview = musicPreviewPlayer.state.value
        if (currentPreview.isPlaying || currentPreview.isPaused || currentPreview.isLoading) return
        clearFollowedNearbyPreview()
        nowPlayingPreviewJob?.cancel()
        musicPreviewPlayer.stop()
        val nowPlaying = profile?.nowPlaying
            ?.takeIf { !profile.isSelf && it.isPlaying }
            ?: return
        repository.state.value.nearbyListeners
            .firstOrNull { it.profileHandle == profile.profileHandle }
            ?.let { listener ->
                followedNearbyHandle = listener.nearbyHandle
                followedNearbyProfileHandle = listener.profileHandle
                followedNearbyTrackKey = previewFollowKey(nowPlaying.title, nowPlaying.artist)
            }
        nowPlayingPreviewJob = viewModelScope.launch {
            musicPreviewPlayer.beginLookup(nowPlaying.title, nowPlaying.artist, nowPlaying.artworkUrl)
            runCatching { musicSearchRepository.findTrackMedia(nowPlaying.title, nowPlaying.artist) }
                .onSuccess { match ->
                    match?.previewUrl?.let { previewUrl ->
                        musicPreviewPlayer.play(
                            previewUrl,
                            nowPlaying.title,
                            nowPlaying.artist,
                            match.artworkUrl ?: nowPlaying.artworkUrl,
                        )
                    } ?: musicPreviewPlayer.stop("정확한 미리듣기를 찾지 못했어요.")
                }
                .onFailure { musicPreviewPlayer.stop("미리듣기를 찾지 못했어요.") }
        }
    }

    fun completeOnboarding(
        genres: List<String>,
        favoriteArtists: List<ProfileArtist>,
        signatureTracks: List<ProfileTrack>,
    ) {
        repository.completeOnboarding()
        val current = _loginState.value as? LoginUiState.Success
        if (current != null) _loginState.value = current.copy(onboardingComplete = true)
        val profile = repository.state.value.profile
        repository.updateProfile(
            profile.accountAlias, profile.colorHex, profile.bio, genres,
        )
        repository.updateProfileCuration(signatureTracks, favoriteArtists)
        clearMusicSearch()
        val access = accessToken ?: return
        viewModelScope.launch {
            authRepository.completeOnboarding(access, genres)
        }
    }
    fun selectTab(tab: MainTab) = repository.selectTab(tab)
    fun selectNearby(handle: String?) {
        repository.selectNearby(handle)
    }
    fun openChat(roomId: String) = repository.openChat(roomId)
    fun closeChat(roomId: String) = repository.closeChat(roomId)
    fun leaveChat(roomId: String) = repository.leaveChat(roomId)
    fun startSharing() = repository.startSharing()
    fun stopSharing() = repository.stopSharing()
    fun sharingPermissionRequired() = repository.setSharingPermissionRequired()
    fun sharingStartFailed() = repository.setSharingStartFailed()
    fun retrySharing() = repository.retrySharing()
    fun follow(handle: String) = repository.follow(handle)
    fun react(handle: String, reactionLabel: String) = repository.react(handle, reactionLabel)
    fun block(handle: String) = repository.block(handle)
    fun report(handle: String, reason: ReportReason = ReportReason.OTHER, description: String? = null) =
        repository.report(handle, reason, description)
    fun loadBlockedUsers() = repository.loadBlockedUsers()
    fun unblock(blockId: String) = repository.unblock(blockId)
    fun loadSocialConnections() = repository.loadSocialConnections()
    fun unfollowRelationship(relationshipId: String) = repository.unfollowRelationship(relationshipId)
    fun loadPublicProfile(profileHandle: String) = repository.loadPublicProfile(profileHandle)
    fun clearPublicProfile() = repository.clearPublicProfile()
    fun followPublicProfile() = repository.followPublicProfile()
    fun sendChat(roomId: String, content: String) = repository.sendChat(roomId, content)
    fun markInboxRead() = repository.markInboxRead()
    fun clearNotifications() = repository.clearNotifications()
    fun deleteNotification(notificationId: String) = repository.deleteNotification(notificationId)
    fun setDiscoverable(enabled: Boolean) = repository.setDiscoverable(enabled)
    fun setAllowReactions(enabled: Boolean) = repository.setAllowReactions(enabled)
    fun setMusicVisibility(label: String) = repository.setMusicVisibility(label)
    fun updateDiscoveryRadius(radiusMeters: Int) = repository.updateDiscoveryRadius(radiusMeters)

    fun updatePresenceSettings(discoverabilityScope: String, musicVisibility: String) =
        repository.updatePresenceSettings(discoverabilityScope, musicVisibility)
    fun updateProfile(displayName: String, colorHex: Long, bio: String, genres: List<String>) =
        repository.updateProfile(displayName, colorHex, bio, genres)
    fun customizeAvatar(customization: AvatarCustomization) = repository.customizeAvatar(customization)
    fun updateProfileCuration(signatureTracks: List<ProfileTrack>, favoriteArtists: List<ProfileArtist>) =
        repository.updateProfileCuration(signatureTracks, favoriteArtists)
    fun updateProfilePrivacy(settings: ProfilePrivacySettings) =
        repository.updateProfilePrivacy(settings)
    fun playMusicPreview(
        title: String,
        artist: String,
        previewUrl: String? = null,
        artworkUrl: String? = null,
        sourceNearbyHandle: String? = null,
        sourceNearbyProfileHandle: String? = null,
    ) {
        previewLookupJob?.cancel()
        followedNearbyTransitionJob?.cancel()
        followedNearbyTransitionJob = null
        followedNearbyPendingTrackKey = null
        val requestedTrackKey = previewFollowKey(title, artist)
        val latestSource = if (sourceNearbyHandle == null && sourceNearbyProfileHandle == null) {
            null
        } else {
            repository.state.value.nearbyListeners.findPreviewSource(
                sourceNearbyHandle,
                sourceNearbyProfileHandle,
            )
        }
        // The clicked listener object can be one snapshot behind the repository. Resolve it again
        // after registering the follow target so a track change racing with the tap cannot start
        // (and then keep) the previous song's preview.
        val latestTrack = latestSource?.currentTrack
        val resolvedTitle = latestTrack?.title ?: title
        val resolvedArtist = latestTrack?.artist ?: artist
        val resolvedArtworkUrl = latestTrack?.artworkUrl ?: artworkUrl
        val resolvedTrackKey = previewFollowKey(resolvedTitle, resolvedArtist)
        val resolvedPreviewUrl = previewUrl.takeIf { requestedTrackKey == resolvedTrackKey }
        (latestSource?.profileHandle ?: sourceNearbyProfileHandle)?.let {
            repository.recordTasteFeedback(it, "PREVIEW_PLAY")
        }
        if (sourceNearbyHandle == null) {
            clearFollowedNearbyPreview()
        } else {
            followedNearbyHandle = latestSource?.nearbyHandle ?: sourceNearbyHandle
            followedNearbyProfileHandle = latestSource?.profileHandle ?: sourceNearbyProfileHandle
                ?: repository.state.value.nearbyListeners
                    .firstOrNull { it.nearbyHandle == sourceNearbyHandle }
                    ?.profileHandle
            followedNearbyTrackKey = resolvedTrackKey
        }
        if (!resolvedPreviewUrl.isNullOrBlank()) {
            musicPreviewPlayer.play(
                resolvedPreviewUrl,
                resolvedTitle,
                resolvedArtist,
                resolvedArtworkUrl,
            )
            return
        }
        musicPreviewPlayer.beginLookup(resolvedTitle, resolvedArtist, resolvedArtworkUrl)
        previewLookupJob = viewModelScope.launch {
            runCatching { musicSearchRepository.findTrackMedia(resolvedTitle, resolvedArtist) }
                .onSuccess { match ->
                    val url = match?.previewUrl
                    if (url == null) {
                        musicPreviewPlayer.stop("정확한 미리듣기를 찾지 못했어요.")
                    } else {
                        musicPreviewPlayer.play(
                            url,
                            resolvedTitle,
                            resolvedArtist,
                            match.artworkUrl ?: resolvedArtworkUrl,
                        )
                    }
                }
                .onFailure { musicPreviewPlayer.stop("미리듣기를 찾지 못했어요.") }
        }
    }

    fun stopMusicPreview() {
        previewLookupJob?.cancel()
        previewLookupJob = null
        clearFollowedNearbyPreview()
        musicPreviewPlayer.stop()
    }
    fun toggleMusicPreviewPause() = musicPreviewPlayer.togglePauseResume()

    private fun clearFollowedNearbyPreview() {
        followedNearbyTransitionJob?.cancel()
        followedNearbyTransitionJob = null
        followedNearbyPendingTrackKey = null
        followedNearbyHandle = null
        followedNearbyProfileHandle = null
        followedNearbyTrackKey = null
    }

    private fun Track.previewFollowKey(): String = previewFollowKey(title, artist)

    private fun previewFollowKey(title: String, artist: String): String =
        "${title.trim().lowercase()}\u0000${artist.trim().lowercase()}"

    fun clearFeedback() = repository.clearFeedback()

    override fun onCleared() {
        removeAccessTokenListener?.invoke()
        removeAccessTokenListener = null
        musicPreviewPlayer.release()
        repository.close()
        super.onCleared()
    }
}

internal fun List<MusicSearchResult>.matchingPreviewUrl(title: String, artist: String): String? {
    val normalizedTitle = title.normalizedMusicIdentity()
    val normalizedArtist = artist.withoutParentheticalQualifier().normalizedMusicIdentity()
    val exactTitleCandidates = filter { result ->
        result.title.normalizedMusicIdentity() == normalizedTitle &&
            result.previewUrl?.startsWith("https://") == true
    }
    exactTitleCandidates.firstOrNull { result ->
        result.artist.withoutParentheticalQualifier().normalizedMusicIdentity() == normalizedArtist
    }?.previewUrl?.let { return it }

    // The Korean iTunes storefront localizes some artist names even when the
    // device reports the same artist in Latin characters (for example,
    // RESCENE -> 리센느). Only accept this fallback when the title has one
    // unambiguous result and the artist names use different writing systems.
    return exactTitleCandidates.singleOrNull()
        ?.takeIf { artist.usesDifferentWritingSystemFrom(it.artist) }
        ?.previewUrl
}

internal fun musicPreviewSearchTerm(title: String, artist: String): String =
    listOf(title.trim(), artist.withoutParentheticalQualifier())
        .filter(String::isNotBlank)
        .joinToString(" ")

internal fun String.withoutParentheticalQualifier(): String =
    replace(PARENTHETICAL_QUALIFIER, " ")
        .replace(Regex("\\s+"), " ")
        .trim()

private fun String.usesDifferentWritingSystemFrom(other: String): Boolean {
    fun String.hasLatinLetter() = any { it in 'A'..'Z' || it in 'a'..'z' }
    fun String.hasNonLatinLetter() = any { it.isLetter() && it !in 'A'..'Z' && it !in 'a'..'z' }
    return (hasLatinLetter() && other.hasNonLatinLetter()) ||
        (hasNonLatinLetter() && other.hasLatinLetter())
}

private fun String.normalizedMusicIdentity(): String =
    lowercase().filter(Char::isLetterOrDigit)

private val PARENTHETICAL_QUALIFIER = Regex("\\([^)]*\\)|（[^）]*）")
