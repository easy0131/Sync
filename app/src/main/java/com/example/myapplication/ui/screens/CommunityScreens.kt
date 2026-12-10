package com.example.myapplication.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.BluetoothSearching
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.example.myapplication.core.model.ChatMessage
import com.example.myapplication.core.model.ChatPreview
import com.example.myapplication.core.model.DeliveryState
import com.example.myapplication.core.model.InboxNotification
import com.example.myapplication.data.AvatarProfileResolver
import com.example.myapplication.data.AvatarCustomization
import com.example.myapplication.core.model.MusicSearchResult
import com.example.myapplication.core.model.ProfileSettings
import com.example.myapplication.core.model.PreviewPlaybackState
import com.example.myapplication.core.model.ProfileArtist
import com.example.myapplication.core.model.ProfilePrivacySettings
import com.example.myapplication.core.model.ProfileTrack
import com.example.myapplication.core.model.PublicProfile
import com.example.myapplication.core.model.RelationshipStatus
import com.example.myapplication.core.model.SocialConnection
import com.example.myapplication.core.model.Track
import com.example.myapplication.ui.theme.MossOutline
import com.example.myapplication.ui.theme.MossSurface
import com.example.myapplication.ui.theme.MossSurfaceHigh
import com.example.myapplication.ui.theme.MutedMint
import com.example.myapplication.ui.theme.PaleMint
import com.example.myapplication.ui.theme.SignalGreen
import com.example.myapplication.ui.components.MelodyCard
import com.example.myapplication.ui.components.MelodyBubbleColors
import com.example.myapplication.ui.components.ProfileAvatar
import com.example.myapplication.ui.MusicSearchUiState
import com.example.myapplication.ui.GenreCatalogUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun OnboardingScreen(
    musicSearchState: MusicSearchUiState,
    genreCatalogState: GenreCatalogUiState,
    onRetryGenreCatalog: () -> Unit,
    onSearchMusic: (String) -> Unit,
    onClearMusicSearch: () -> Unit,
    onPreviewMusic: (MusicSearchResult) -> Unit = {},
    onComplete: (List<String>, List<ProfileArtist>, List<ProfileTrack>) -> Unit,
    modifier: Modifier = Modifier
) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var acceptedTerms by rememberSaveable { mutableStateOf(false) }
    var genres by rememberSaveable { mutableStateOf(emptySet<String>()) }
    var favoriteArtists by rememberSaveable(stateSaver = ProfileArtistsSaver) {
        mutableStateOf<List<ProfileArtist>>(emptyList())
    }
    var signatureTracks by rememberSaveable(stateSaver = ProfileTracksSaver) {
        mutableStateOf<List<ProfileTrack>>(emptyList())
    }
    var selectionDialogSection by rememberSaveable { mutableStateOf<String?>(null) }
    val titles = listOf(
        "약관을 확인해 주세요",
        "좋아하는 장르를 골라요",
        "최애 아티스트를 찾아요",
        "나를 설명하는 곡을 골라요",
        "공개는 내가 시작해요",
    )
    val descriptions = listOf(
        "서비스 이용약관과 개인정보 처리방침에 동의해야 Sync를 시작할 수 있어요.",
        "좋아하는 장르를 선택해 주세요. 추천과 주변 취향 유사도에 사용됩니다.",
        "이름을 검색해 프로필에 보여줄 아티스트를 최대 3명까지 선택해 주세요.",
        "검색 결과에서 내 음악 취향을 대표하는 곡을 최대 3곡까지 골라 주세요.",
        "주변 공유는 자동으로 켜지지 않아요. 홈에서 직접 시작하고 언제든 알림에서 중지할 수 있어요."
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(5) { index ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (index <= page) SignalGreen else MossOutline)
                )
            }
        }
        if (page > 0) {
            TextButton(
                onClick = {
                    onClearMusicSearch()
                    page -= 1
                },
                modifier = Modifier.padding(top = 6.dp),
            ) { Text("이전") }
        } else {
            Spacer(Modifier.height(42.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                modifier = Modifier.size(68.dp),
                shape = RoundedCornerShape(22.dp),
                color = SignalGreen.copy(alpha = 0.15f),
                border = androidx.compose.foundation.BorderStroke(1.dp, SignalGreen.copy(alpha = 0.45f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when (page) {
                            0 -> Icons.Outlined.Radio
                            1 -> Icons.Outlined.Tune
                            2 -> Icons.Outlined.PeopleOutline
                            3 -> Icons.Outlined.MusicNote
                            else -> Icons.Outlined.Shield
                        },
                        contentDescription = null,
                        tint = SignalGreen,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Text(
                text = "SYNC · ONBOARDING",
                style = MaterialTheme.typography.labelLarge,
                color = SignalGreen
            )
            Text(text = titles[page], style = MaterialTheme.typography.displaySmall)
            Text(
                text = descriptions[page],
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (page == 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = acceptedTerms,
                        onCheckedChange = { acceptedTerms = it },
                        modifier = Modifier.testTag("onboarding_terms_checkbox"),
                    )
                    Text("이용약관 및 개인정보 처리방침에 동의합니다")
                }
            }
            if (page == 1) {
                GenreCatalogPicker(
                    title = "선호 장르",
                    state = genreCatalogState,
                    selected = genres.toList(),
                    onChange = { genres = it.toSet() },
                    onRetry = onRetryGenreCatalog,
                )
            }
            if (page == 2) {
                MusicCatalogSearch(
                    state = musicSearchState,
                    placeholder = "아티스트 이름 · 예: 아이유",
                    onSearch = onSearchMusic,
                    onClear = onClearMusicSearch,
                    selectedCount = favoriteArtists.size,
                    onOpenSelected = { selectionDialogSection = "ARTISTS" },
                )
                val artistResults = (musicSearchState as? MusicSearchUiState.Success)
                    ?.results
                    ?.distinctBy { it.artistId?.toString() ?: it.artist.lowercase() }
                    .orEmpty()
                    .take(6)
                artistResults.forEach { result ->
                    val selected = favoriteArtists.any {
                        it.providerArtistId == result.artistId?.toString() ||
                            it.name.equals(result.artist, ignoreCase = true)
                    }
                    MusicCatalogResultRow(
                        result = result,
                        title = result.artist,
                        subtitle = "${result.genre.ifBlank { "Music" }} · ${result.title}",
                        artworkUrl = result.artistImageUrl ?: result.artworkUrl,
                        artworkFallbackLabel = result.artist,
                        selected = selected,
                        enabled = selected || favoriteArtists.size < 3,
                    ) {
                        favoriteArtists = if (selected) {
                            favoriteArtists.filterNot {
                                it.providerArtistId == result.artistId?.toString() ||
                                    it.name.equals(result.artist, ignoreCase = true)
                            }
                        } else {
                            favoriteArtists + result.toProfileArtist(favoriteArtists.size + 1)
                        }.mapIndexed { index, artist -> artist.copy(rank = index + 1) }
                    }
                }
            }
            if (page == 3) {
                if (favoriteArtists.isNotEmpty()) {
                    Text("선택한 아티스트로 바로 검색", color = MutedMint, style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        favoriteArtists.take(3).forEach { artist ->
                            FilterChip(
                                selected = false,
                                onClick = { onSearchMusic(artist.name) },
                                label = { Text(artist.name, maxLines = 1) },
                            )
                        }
                    }
                }
                MusicCatalogSearch(
                    state = musicSearchState,
                    placeholder = "곡 또는 아티스트 검색",
                    onSearch = onSearchMusic,
                    onClear = onClearMusicSearch,
                    selectedCount = signatureTracks.size,
                    onOpenSelected = { selectionDialogSection = "TRACKS" },
                )
                val trackResults = (musicSearchState as? MusicSearchUiState.Success)?.results.orEmpty().take(6)
                trackResults.forEach { result ->
                    val selected = signatureTracks.any { it.providerTrackId == result.id.toString() }
                    MusicCatalogResultRow(
                        result = result,
                        title = result.title,
                        subtitle = "${result.artist} · ${result.album}",
                        selected = selected,
                        enabled = selected || signatureTracks.size < 3,
                    ) {
                        onPreviewMusic(result)
                        signatureTracks = if (selected) {
                            signatureTracks.filterNot { it.providerTrackId == result.id.toString() }
                        } else {
                            signatureTracks + result.toProfileTrack(signatureTracks.size + 1)
                        }.mapIndexed { index, track -> track.copy(rank = index + 1) }
                    }
                }
            }
            if (page == 4) {
                AppPanel {
                    InfoLine("표시 범위", "캠퍼스 주변")
                    InfoLine("정확한 거리·방향", "공개 안 함")
                    InfoLine("프로필", "내가 선택한 음악 취향")
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                if (page < 4) {
                    onClearMusicSearch()
                    page += 1
                } else {
                    onComplete(genres.toList(), favoriteArtists, signatureTracks)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(18.dp),
            enabled = when (page) {
                0 -> acceptedTerms
                1 -> genres.isNotEmpty()
                2 -> favoriteArtists.isNotEmpty()
                3 -> signatureTracks.isNotEmpty()
                else -> true
            }
        ) {
            Text(if (page < 4) "계속" else "시작하기")
        }
    }

    selectionDialogSection?.let { section ->
        SelectedCurationDialog(
            section = section,
            tracks = signatureTracks,
            artists = favoriteArtists,
            onRemoveTrack = { removed ->
                signatureTracks = signatureTracks
                    .filterNot { it.providerTrackId == removed.providerTrackId }
                    .mapIndexed { index, track -> track.copy(rank = index + 1) }
            },
            onRemoveArtist = { removed ->
                favoriteArtists = favoriteArtists
                    .filterNot {
                        it.providerArtistId == removed.providerArtistId && it.name == removed.name
                    }
                    .mapIndexed { index, artist -> artist.copy(rank = index + 1) }
            },
            onDismiss = { selectionDialogSection = null },
        )
    }
}

@Composable
private fun MusicCatalogSearch(
    state: MusicSearchUiState,
    placeholder: String,
    onSearch: (String) -> Unit,
    onClear: () -> Unit = {},
    selectedCount: Int = 0,
    onOpenSelected: (() -> Unit)? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("음악 검색", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.weight(1f))
            if (selectedCount > 0 && onOpenSelected != null) {
                OutlinedButton(
                    onClick = onOpenSelected,
                    modifier = Modifier.height(40.dp).testTag("music_selected_button"),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 11.dp),
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("선택 $selectedCount", fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(80) },
                modifier = Modifier.weight(1f).testTag("music_search_input"),
                placeholder = { Text(placeholder, maxLines = 1) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = {
                            query = ""
                            onClear()
                        }) {
                            Icon(Icons.Outlined.Close, contentDescription = "검색어 지우기")
                        }
                    }
                } else null,
                shape = RoundedCornerShape(18.dp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    query.trim().takeIf(String::isNotEmpty)?.let(onSearch)
                }),
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { onSearch(query.trim()) },
                enabled = query.isNotBlank() && state !is MusicSearchUiState.Loading,
                modifier = Modifier.size(56.dp).testTag("music_search_button"),
                shape = RoundedCornerShape(18.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
            ) {
                if (state is MusicSearchUiState.Loading) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.Search, contentDescription = "검색")
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        when (state) {
            is MusicSearchUiState.Idle -> Text(
                "곡명이나 아티스트를 입력해 검색하세요.",
                color = MutedMint,
                style = MaterialTheme.typography.bodySmall,
            )
            is MusicSearchUiState.Loading -> {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                    color = SignalGreen,
                    trackColor = MossSurfaceHigh,
                )
                Spacer(Modifier.height(5.dp))
                Text("‘${state.query}’ 검색 중", color = MutedMint, style = MaterialTheme.typography.bodySmall)
            }
            is MusicSearchUiState.Error -> Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ) {
                Text(state.message, Modifier.padding(horizontal = 12.dp, vertical = 9.dp), style = MaterialTheme.typography.bodySmall)
            }
            is MusicSearchUiState.Success -> Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = SignalGreen, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("${state.results.size}개의 검색 결과", color = MutedMint, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun MusicCatalogResultRow(
    result: MusicSearchResult,
    title: String,
    subtitle: String,
    artworkUrl: String? = result.artworkUrl,
    artworkFallbackLabel: String? = null,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clickable(enabled = enabled, onClick = onClick),
        color = if (selected) SignalGreen.copy(alpha = 0.16f) else MossSurfaceHigh,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) SignalGreen else MossOutline),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (artworkFallbackLabel == null) {
                ProfileArtwork(artworkUrl, SignalGreen, 54.dp)
            } else {
                ArtistArtwork(artworkUrl, artworkFallbackLabel, SignalGreen, 54.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = MutedMint, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.width(8.dp))
            if (selected) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = "선택됨", tint = SignalGreen)
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (enabled) SignalGreen.copy(alpha = 0.12f) else MossSurface,
                    contentColor = if (enabled) SignalGreen else MutedMint,
                ) {
                    Text(
                        if (enabled) "추가" else "최대 3개",
                        Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectedArtistSummary(
    artists: List<ProfileArtist>,
    showHeading: Boolean = true,
    onRemove: (ProfileArtist) -> Unit,
) {
    if (artists.isEmpty()) return
    if (showHeading) Text("선택한 아티스트 ${artists.size}/3", fontWeight = FontWeight.Bold)
    artists.forEach { artist ->
        Surface(
            modifier = Modifier.fillMaxWidth().padding(top = 7.dp),
            shape = RoundedCornerShape(16.dp),
            color = MossSurfaceHigh,
        ) {
            Row(Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                ArtistArtwork(artist, SignalGreen, 42.dp)
                Spacer(Modifier.width(10.dp))
                Text(artist.name, Modifier.weight(1f), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = { onRemove(artist) }) {
                    Icon(Icons.Outlined.Close, contentDescription = "${artist.name} 삭제", tint = MutedMint)
                }
            }
        }
    }
}

@Composable
private fun SelectedTrackSummary(
    tracks: List<ProfileTrack>,
    showHeading: Boolean = true,
    onRemove: (ProfileTrack) -> Unit,
) {
    if (tracks.isEmpty()) return
    if (showHeading) Text("선택한 대표곡 ${tracks.size}/3", fontWeight = FontWeight.Bold)
    tracks.forEach { track ->
        Surface(
            modifier = Modifier.fillMaxWidth().padding(top = 7.dp),
            shape = RoundedCornerShape(16.dp),
            color = MossSurfaceHigh,
        ) {
            Row(Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                ProfileArtwork(track.artworkUrl, SignalGreen, 42.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(track.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, color = MutedMint, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { onRemove(track) }) {
                    Icon(Icons.Outlined.Close, contentDescription = "${track.title} 삭제", tint = MutedMint)
                }
            }
        }
    }
}

@Composable
private fun SelectedCurationDialog(
    section: String,
    tracks: List<ProfileTrack>,
    artists: List<ProfileArtist>,
    onRemoveTrack: (ProfileTrack) -> Unit,
    onRemoveArtist: (ProfileArtist) -> Unit,
    onDismiss: () -> Unit,
) {
    val isTrackSection = section == "TRACKS"
    val count = if (isTrackSection) tracks.size else artists.size
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("selected_curation_dialog"),
        title = {
            Column {
                Text(if (isTrackSection) "선택한 대표곡" else "선택한 아티스트")
                Text(
                    "$count/3 선택됨",
                    color = MutedMint,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Normal,
                )
            }
        },
        text = {
            Column(Modifier.fillMaxWidth()) {
                if (count == 0) {
                    Text("아직 선택한 항목이 없어요.", color = MutedMint)
                } else if (isTrackSection) {
                    SelectedTrackSummary(tracks, showHeading = false, onRemove = onRemoveTrack)
                } else {
                    SelectedArtistSummary(artists, showHeading = false, onRemove = onRemoveArtist)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("검색으로 돌아가기", fontWeight = FontWeight.Bold) }
        },
    )
}

private fun MusicSearchResult.toProfileTrack(rank: Int) = ProfileTrack(
    rank = rank,
    provider = "ITUNES",
    providerTrackId = id.toString(),
    title = title,
    artist = artist,
    album = album.ifBlank { null },
    artworkUrl = artworkUrl,
    genreTags = listOfNotNull(genre.takeIf(String::isNotBlank)),
)

private fun MusicSearchResult.toProfileArtist(rank: Int) = ProfileArtist(
    rank = rank,
    provider = "ITUNES",
    providerArtistId = artistId?.toString(),
    name = artist,
    imageUrl = artistImageUrl ?: artworkUrl,
    genreTags = listOfNotNull(genre.takeIf(String::isNotBlank)),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    chats: List<ChatPreview>,
    onOpenChat: (String) -> Unit,
    onLeaveChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var startChatSheetVisible by rememberSaveable { mutableStateOf(false) }
    val activeChats = chats.filter { it.hasMessages && !it.isHidden }
    val mutualChatCandidates = chats
        .filter { it.relationship == RelationshipStatus.MUTUAL }
        .distinctBy(ChatPreview::roomId)
        .sortedBy(ChatPreview::peerAlias)

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            ScreenTitle(
                eyebrow = "PRIVATE CHAT",
                title = "채팅",
                subtitle = "맞팔 사용자와 나눈 대화를 보여요"
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (activeChats.isEmpty()) {
                item {
                    AppPanel(color = SignalGreen.copy(alpha = 0.08f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = SignalGreen)
                            Spacer(Modifier.width(10.dp))
                            Text("맞팔이 성립된 사용자만 자유 메시지를 보낼 수 있어요")
                        }
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { startChatSheetVisible = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SignalGreen,
                                contentColor = MelodyBubbleColors.OnPrimary,
                            ),
                        ) {
                            Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("채팅 시작하기", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            items(activeChats, key = { it.roomId }) { chat ->
                val swipeState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        if (value == SwipeToDismissBoxValue.EndToStart) {
                            onLeaveChat(chat.roomId)
                            false
                        } else {
                            value == SwipeToDismissBoxValue.Settled
                        }
                    },
                )
                SwipeToDismissBox(
                    state = swipeState,
                    enableDismissFromStartToEnd = false,
                    backgroundContent = {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(18.dp))
                                .background(MelodyBubbleColors.Danger.copy(alpha = 0.16f))
                                .padding(horizontal = 18.dp),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "채팅방 나가기",
                                tint = MelodyBubbleColors.Danger,
                            )
                        }
                    },
                ) {
                    AppPanel(
                        modifier = Modifier.clickable(
                            enabled = chat.relationship == RelationshipStatus.MUTUAL
                        ) { onOpenChat(chat.roomId) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProfileAvatar(chat.peerAvatarUrl, chat.peerAlias, chat.peerColorHex, 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(chat.peerAlias, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    chat.lastMessage,
                                    color = MutedMint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (chat.unreadCount > 0) {
                                Surface(shape = CircleShape, color = SignalGreen) {
                                    Text(
                                        chat.unreadCount.toString(),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        color = MelodyBubbleColors.OnPrimary,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (startChatSheetVisible) {
        ModalBottomSheet(onDismissRequest = { startChatSheetVisible = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("대화할 맞팔 선택", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("메시지를 보낼 사용자를 선택하세요", color = MutedMint)
                if (mutualChatCandidates.isEmpty()) {
                    AppPanel {
                        Text("메시지를 보낼 수 있는 맞팔이 아직 없어요", color = MutedMint)
                    }
                } else {
                    mutualChatCandidates.forEach { chat ->
                        AppPanel(
                            modifier = Modifier.clickable {
                                startChatSheetVisible = false
                                onOpenChat(chat.roomId)
                            },
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ProfileAvatar(chat.peerAvatarUrl, chat.peerAlias, chat.peerColorHex, 44.dp)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    chat.peerAlias,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = "채팅 시작")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationScreen(
    notifications: List<InboxNotification>,
    onViewed: () -> Unit,
    onBack: () -> Unit,
    onClearAll: () -> Unit,
    onDelete: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val animationScope = rememberCoroutineScope()
    var removingIds by remember { mutableStateOf(emptySet<String>()) }
    var clearingAll by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { onViewed() }
    LaunchedEffect(notifications.map(InboxNotification::id)) {
        removingIds = removingIds.intersect(notifications.map(InboxNotification::id).toSet())
        if (notifications.isEmpty()) clearingAll = false
    }
    Column(modifier = modifier.fillMaxSize()) {
        BackHeader(onBack = onBack, title = "알림", subtitle = "새로운 활동을 확인하세요")
        HorizontalDivider(color = MossOutline)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("알림", color = MutedMint, modifier = Modifier.weight(1f))
                    Text(
                        "모두 지우기",
                        color = SignalGreen,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = notifications.isNotEmpty() && !clearingAll) {
                                clearingAll = true
                                animationScope.launch {
                                    notifications.asReversed().forEachIndexed { index, notification ->
                                        if (index > 0) delay(45)
                                        removingIds = removingIds + notification.id
                                    }
                                    delay(240)
                                    onClearAll()
                                }
                            }
                            .padding(12.dp),
                    )
                }
            }
            if (notifications.isEmpty()) {
                item {
                    AppPanel {
                        Text("아직 새로운 알림이 없어요", color = MutedMint)
                    }
                }
            }
            items(notifications, key = { it.id }) { notification ->
                AnimatedVisibility(
                    modifier = Modifier.fillMaxWidth(),
                    visible = notification.id !in removingIds,
                    exit = slideOutHorizontally(targetOffsetX = { -it }) +
                        shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                ) {
                    val swipeState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart) {
                                if (notification.id !in removingIds) {
                                    removingIds = removingIds + notification.id
                                    animationScope.launch {
                                        delay(220)
                                        onDelete(notification.id)
                                    }
                                }
                                false
                            } else {
                                value == SwipeToDismissBoxValue.Settled
                            }
                        },
                    )
                    SwipeToDismissBox(
                        modifier = Modifier.fillMaxWidth(),
                        state = swipeState,
                        enableDismissFromStartToEnd = false,
                        backgroundContent = { Spacer(Modifier.fillMaxSize()) },
                    ) {
                        AppPanel(
                            color = if (notification.isRead) MossSurface else MossSurfaceHigh,
                            contentPadding = 8.dp,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.clickable(
                                        enabled = notification.actorProfileHandle != null,
                                        onClick = { notification.actorProfileHandle?.let(onOpenProfile) },
                                    ),
                                ) {
                                    if (notification.actorAlias != null) {
                                        ProfileAvatar(
                                            avatarUrl = notification.actorAvatarUrl,
                                            name = notification.actorAlias,
                                            colorHex = notification.actorColorHex ?: 0xFFB8A7FFL,
                                            size = 36.dp,
                                            stableIdentity = notification.actorProfileHandle,
                                        )
                                    } else {
                                        Surface(
                                            modifier = Modifier.size(36.dp),
                                            shape = CircleShape,
                                            color = MelodyBubbleColors.Primary.copy(alpha = 0.18f),
                                        ) {
                                            Icon(
                                                Icons.Outlined.Radio,
                                                contentDescription = "Sync 알림",
                                                tint = MelodyBubbleColors.Primary,
                                                modifier = Modifier.padding(8.dp),
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        notification.actorAlias ?: "Sync",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.clickable(
                                            enabled = notification.actorProfileHandle != null,
                                            onClick = { notification.actorProfileHandle?.let(onOpenProfile) },
                                        ),
                                    )
                                    Text(
                                        notification.preview,
                                        color = MutedMint,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    notification.relativeTime,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedMint,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatScreen(
    chat: ChatPreview,
    messages: List<ChatMessage>,
    currentTrack: Track?,
    previewPlaybackState: PreviewPlaybackState = PreviewPlaybackState(),
    onTogglePreview: () -> Unit = {},
    onStopPreview: () -> Unit = {},
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    onOpenProfile: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var input by rememberSaveable(chat.roomId) { mutableStateOf("") }
    var inputFocused by remember { mutableStateOf(false) }
    val messageListState = rememberLazyListState()
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    val messageAnimationTracker = remember(chat.roomId) {
        ChatMessageEntryAnimationTracker(
            initialMessageIds = messages.map(ChatMessage::clientMessageId),
            awaitInitialHistory = messages.isEmpty() && chat.hasMessages,
        )
    }
    messageAnimationTracker.observe(messages.map(ChatMessage::clientMessageId))
    val timeline = remember(messages) { buildChatTimeline(messages) }

    val submitMessage = {
        if (input.isNotBlank()) {
            messageAnimationTracker.expectNextAppend()
            onSend(input)
            input = ""
        }
    }

    LaunchedEffect(messages.lastOrNull()?.clientMessageId, inputFocused, imeBottom) {
        if (messages.isNotEmpty()) {
            // The first item is the chat notice. A new AnimatedVisibility row starts at zero
            // height, so one early scroll leaves the fully-expanded bubble below the viewport.
            // Follow the entry/IME animation until layout settles and pin the actual last item.
            val latestItemIndex = timeline.size
            messageListState.animateScrollToItem(latestItemIndex)
            repeat(CHAT_LATEST_SCROLL_SETTLE_ATTEMPTS) {
                delay(CHAT_LATEST_SCROLL_SETTLE_DELAY_MILLIS)
                messageListState.scrollToItem(latestItemIndex)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "뒤로")
            }
            ProfileAvatar(
                chat.peerAvatarUrl, chat.peerAlias, chat.peerColorHex, 42.dp,
                stableIdentity = chat.peerHandle,
                modifier = Modifier.clickable { onOpenProfile(chat.peerHandle) },
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(chat.peerAlias, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                currentTrack?.let { track ->
                    Text("${track.title} 재생 중", color = MutedMint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (previewPlaybackState.isPlaying || previewPlaybackState.isPaused || previewPlaybackState.isLoading) {
                Spacer(Modifier.width(8.dp))
                ChatPreviewPlayer(
                    state = previewPlaybackState,
                    onToggle = onTogglePreview,
                    onStop = onStopPreview,
                )
            }
        }
        HorizontalDivider(color = MossOutline)
        LazyColumn(
            state = messageListState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item {
                Text(
                    "맞팔이 확인된 1:1 대화 · 링크와 파일은 MVP에서 지원하지 않아요",
                    color = MutedMint,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            items(timeline, key = { item ->
                when (item) {
                    is ChatTimelineItem.DateDivider -> "date_${item.dayKey}"
                    is ChatTimelineItem.Message -> item.message.clientMessageId
                }
            }) { item ->
                when (item) {
                    is ChatTimelineItem.DateDivider -> ChatDateDivider(item.label)
                    is ChatTimelineItem.Message -> {
                        val message = item.message
                        val animateEntry = remember(message.clientMessageId) {
                            messageAnimationTracker.claimEntryAnimation(message.clientMessageId)
                        }
                        ChatMessageRow(
                            chat = chat,
                            message = message,
                            showAvatar = item.showAvatar,
                            showTime = item.showTime,
                            timeLabel = item.timeLabel,
                            onOpenProfile = { onOpenProfile(chat.peerHandle) },
                            animateEntry = animateEntry,
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { if (it.length <= 1_000) input = it },
                placeholder = { Text("메시지 입력") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input")
                    .onFocusChanged { inputFocused = it.isFocused },
                shape = RoundedCornerShape(22.dp),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submitMessage() })
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = submitMessage,
                modifier = Modifier
                    .size(52.dp)
                    .background(SignalGreen, CircleShape)
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.Send,
                    contentDescription = "메시지 보내기",
                    tint = MelodyBubbleColors.OnPrimary
                )
            }
        }
    }
}

@Composable
private fun ChatDateDivider(label: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Surface(color = MossSurfaceHigh, shape = RoundedCornerShape(20.dp)) {
            Text(
                label,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                color = MutedMint,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun ChatMessageRow(
    chat: ChatPreview,
    message: ChatMessage,
    showAvatar: Boolean,
    showTime: Boolean,
    timeLabel: String,
    onOpenProfile: () -> Unit,
    animateEntry: Boolean,
) {
    var visible by remember(message.clientMessageId) { mutableStateOf(!animateEntry) }
    val entryOffsetPx = with(LocalDensity.current) { 14.dp.roundToPx() }

    LaunchedEffect(message.clientMessageId) {
        visible = true
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(
            initialAlpha = 0.45f,
            animationSpec = tween(durationMillis = 140),
        ) + slideInVertically(
            initialOffsetY = { fullHeight -> entryOffsetPx.coerceAtMost(fullHeight) },
            animationSpec = tween(
                durationMillis = 220,
                easing = FastOutSlowInEasing,
            ),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = if (message.isMine) Arrangement.End else Arrangement.Start,
        ) {
            if (!message.isMine) {
                if (showAvatar) {
                    ProfileAvatar(
                        chat.peerAvatarUrl, chat.peerAlias, chat.peerColorHex, 32.dp,
                        stableIdentity = chat.peerHandle,
                        modifier = Modifier.clickable(onClick = onOpenProfile),
                    )
                } else {
                    Spacer(Modifier.width(32.dp))
                }
                Spacer(Modifier.width(8.dp))
            }
            if (message.isMine && showTime) {
                ChatMessageMeta(message, timeLabel)
                Spacer(Modifier.width(6.dp))
            }
            Surface(
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = if (message.isMine) 18.dp else 5.dp,
                    bottomEnd = if (message.isMine) 5.dp else 18.dp,
                ),
                color = if (message.isMine) SignalGreen.copy(alpha = 0.22f) else MossSurfaceHigh,
                modifier = Modifier
                    .widthIn(max = 278.dp)
                    .testTag("chat_message_${message.clientMessageId}"),
            ) {
                Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
                    Text(message.content, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (!message.isMine && showTime) {
                Spacer(Modifier.width(6.dp))
                ChatMessageMeta(message, timeLabel)
            }
        }
    }
}

@Composable
private fun ChatMessageMeta(message: ChatMessage, timeLabel: String) {
    Column(horizontalAlignment = if (message.isMine) Alignment.End else Alignment.Start) {
        if (message.isMine) {
            Text(
                when (message.deliveryState) {
                    DeliveryState.PENDING -> "전송 중"
                    DeliveryState.SENT -> "안 읽음"
                    DeliveryState.READ -> "읽음"
                    DeliveryState.FAILED -> "전송 실패"
                },
                color = MutedMint,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        Text(timeLabel, color = MutedMint, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun ChatPreviewPlayer(
    state: PreviewPlaybackState,
    onToggle: () -> Unit,
    onStop: () -> Unit,
) {
    Surface(
        modifier = Modifier.width(174.dp),
        shape = RoundedCornerShape(14.dp),
        color = MossSurfaceHigh,
        border = androidx.compose.foundation.BorderStroke(1.dp, MossOutline),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(state.title.ifBlank { "재생 준비 중" }, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                Text(state.artist, color = MutedMint, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
            }
            IconButton(onClick = onToggle, enabled = !state.isLoading, modifier = Modifier.size(32.dp)) {
                Icon(
                    if (state.isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                    contentDescription = if (state.isPaused) "계속 재생" else "일시정지",
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(onClick = onStop, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Outlined.Stop, contentDescription = "정지", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun CenteredProfileEditorDialog(
    onDismissRequest: () -> Unit,
    scrollable: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.86f),
                shape = RoundedCornerShape(28.dp),
                color = MossSurface,
                contentColor = PaleMint,
                border = androidx.compose.foundation.BorderStroke(1.dp, MossOutline),
                shadowElevation = 18.dp,
            ) {
                val contentModifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 22.dp)
                Column(
                    modifier = if (scrollable) {
                        contentModifier.verticalScroll(rememberScrollState())
                    } else contentModifier,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    content = content,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyScreen(
    profile: ProfileSettings,
    profileSaving: Boolean,
    feedbackMessage: String?,
    followingCount: Int,
    followerCount: Int,
    nowPlayingTrack: Track?,
    nowPlayingActive: Boolean,
    onLoadConnections: () -> Unit,
    onOpenFollowing: () -> Unit,
    onOpenFollowers: () -> Unit,
    onOpenSettings: () -> Unit,
    onProfileUpdate: (String, Long, String, List<String>) -> Unit,
    onCustomizeAvatar: (AvatarCustomization) -> Unit,
    onProfileCurationUpdate: (List<ProfileTrack>, List<ProfileArtist>) -> Unit,
    musicSearchState: MusicSearchUiState,
    genreCatalogState: GenreCatalogUiState,
    onRetryGenreCatalog: () -> Unit,
    onSearchMusic: (String) -> Unit,
    onClearMusicSearch: () -> Unit,
    onPreviewMusic: (MusicSearchResult) -> Unit,
    avatarCustomizationLoader: suspend (String, String?) -> AvatarCustomization? = { seed, url ->
        AvatarProfileResolver.loadCurrentCustomization(seed, url)
    },
    bottomContentPadding: androidx.compose.ui.unit.Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(Unit) { onLoadConnections() }
    var editorSection by rememberSaveable { mutableStateOf<String?>(null) }
    var selectionDialogSection by rememberSaveable { mutableStateOf<String?>(null) }
    var awaitingProfileSave by rememberSaveable { mutableStateOf(false) }
    var profileSaveStarted by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable(profile.accountAlias) { mutableStateOf(profile.accountAlias) }
    var bio by rememberSaveable(profile.bio) { mutableStateOf(profile.bio) }
    var genres by rememberSaveable(profile.genres) { mutableStateOf(profile.genres) }
    var signatureTracks by rememberSaveable(profile.signatureTracks, stateSaver = ProfileTracksSaver) {
        mutableStateOf(profile.signatureTracks)
    }
    var favoriteArtists by rememberSaveable(profile.favoriteArtists, stateSaver = ProfileArtistsSaver) {
        mutableStateOf(profile.favoriteArtists)
    }
    val avatarEditorScope = rememberCoroutineScope()
    var avatarEditorVisible by remember { mutableStateOf(false) }
    var avatarEditorLoading by remember { mutableStateOf(false) }
    var avatarEditorLoadFailed by remember { mutableStateOf(false) }
    var avatarEditorRequestId by remember { mutableIntStateOf(0) }
    var avatarCustomization by remember(profile.avatarUrl) {
        mutableStateOf(AvatarProfileResolver.customizationFrom(profile.avatarUrl))
    }
    var avatarDialogCustomization by remember(profile.avatarUrl) {
        mutableStateOf(AvatarProfileResolver.customizationFrom(profile.avatarUrl))
    }
    var avatarCustomizationDirty by remember(profile.avatarUrl) { mutableStateOf(false) }
    var genreExpanded by rememberSaveable { mutableStateOf(false) }

    fun resetEditorDrafts() {
        name = profile.accountAlias
        bio = profile.bio
        genres = profile.genres
        signatureTracks = profile.signatureTracks
        favoriteArtists = profile.favoriteArtists
        avatarCustomization = AvatarProfileResolver.customizationFrom(profile.avatarUrl)
        avatarDialogCustomization = avatarCustomization
        avatarCustomizationDirty = false
        avatarEditorRequestId += 1
        avatarEditorVisible = false
        avatarEditorLoading = false
        avatarEditorLoadFailed = false
        genreExpanded = false
    }

    fun openAvatarEditor() {
        avatarEditorRequestId += 1
        val requestId = avatarEditorRequestId
        avatarEditorVisible = true
        avatarEditorLoadFailed = false

        if (avatarCustomizationDirty) {
            avatarDialogCustomization = avatarCustomization
            avatarEditorLoading = false
            return
        }

        val currentUrl = AvatarProfileResolver.currentUrl(profile.avatarSeed, profile.avatarUrl)
        AvatarProfileResolver.explicitCustomizationFrom(currentUrl)?.let { current ->
            avatarDialogCustomization = current
            avatarEditorLoading = false
            return
        }

        avatarEditorLoading = true
        avatarEditorScope.launch {
            val current = avatarCustomizationLoader(profile.avatarSeed, profile.avatarUrl)
            if (requestId != avatarEditorRequestId || !avatarEditorVisible) return@launch
            avatarEditorLoading = false
            avatarEditorLoadFailed = current == null
            current?.let { avatarDialogCustomization = it }
        }
    }

    fun dismissAvatarEditor() {
        avatarEditorRequestId += 1
        avatarEditorVisible = false
        avatarEditorLoading = false
        avatarEditorLoadFailed = false
    }

    fun dismissEditor() {
        resetEditorDrafts()
        editorSection = null
        selectionDialogSection = null
        onClearMusicSearch()
    }
    LaunchedEffect(profileSaving, feedbackMessage, awaitingProfileSave) {
        if (awaitingProfileSave && profileSaving) profileSaveStarted = true
        if (awaitingProfileSave && profileSaveStarted && !profileSaving) {
            awaitingProfileSave = false
            profileSaveStarted = false
            if (feedbackMessage == "프로필을 변경했어요" || feedbackMessage == "새 아바타를 적용했어요") {
                editorSection = null
            }
        }
    }
    if (editorSection != null) CenteredProfileEditorDialog(
        onDismissRequest = ::dismissEditor,
        scrollable = editorSection == "BASIC",
    ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        when (editorSection) {
                            "TRACKS" -> "대표곡 편집"
                            "ARTISTS" -> "최애 아티스트 편집"
                            else -> "기본 프로필 편집"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        when (editorSection) {
                            "TRACKS" -> "프로필을 설명하는 곡을 최대 3곡까지 골라요"
                            "ARTISTS" -> "취향을 보여줄 아티스트를 최대 3명까지 골라요"
                            else -> "이름, 소개와 취향 태그를 바꿔요"
                        },
                        color = MutedMint,
                    )
                }
                TextButton(onClick = ::dismissEditor) { Text("닫기") }
            }
            Spacer(Modifier.height(22.dp))
            if (editorSection == "BASIC") {
            ProfileAvatar(
                if (avatarCustomizationDirty) AvatarProfileResolver.customizedUrl(profile.avatarSeed, avatarCustomization) else profile.avatarUrl,
                name,
                profile.colorHex,
                112.dp,
            )
            OutlinedButton(onClick = ::openAvatarEditor, enabled = !profileSaving) {
                Text("아바타 꾸미기")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                name,
                { name = it.take(40) },
                Modifier.fillMaxWidth().testTag("profile_name_input"),
                label = { Text("프로필 이름") },
                singleLine = true,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                bio, { bio = it.take(160) }, Modifier.fillMaxWidth(), label = { Text("소개") },
                supportingText = { Text("${bio.length}/160") }, minLines = 3,
            )
            Spacer(Modifier.height(20.dp))
            ExpandableProfileTagSection(
                title = "장르",
                selectedCount = genres.size,
                expanded = genreExpanded,
                onToggle = { genreExpanded = !genreExpanded },
            ) {
                GenreCatalogPicker(
                    title = null,
                    state = genreCatalogState,
                    selected = genres,
                    onChange = { genres = it },
                    onRetry = onRetryGenreCatalog,
                )
            }
            Spacer(Modifier.height(26.dp))
            Button(
                onClick = {
                    awaitingProfileSave = true
                    profileSaveStarted = false
                    onProfileUpdate(name, profile.colorHex, bio, genres)
                    if (avatarCustomizationDirty) onCustomizeAvatar(avatarCustomization)
                },
                enabled = name.trim().length >= 2 && !awaitingProfileSave,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                if (awaitingProfileSave) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (awaitingProfileSave) "저장 중" else "프로필 저장", fontWeight = FontWeight.Bold)
            }
            if (!awaitingProfileSave && feedbackMessage?.contains("저장하지 못해") == true) {
                Text(feedbackMessage, color = MaterialTheme.colorScheme.error)
            }
            }
            if (editorSection == "TRACKS") {
                MusicCatalogSearch(
                    state = musicSearchState,
                    placeholder = "곡 또는 아티스트 검색",
                    onSearch = onSearchMusic,
                    onClear = onClearMusicSearch,
                    selectedCount = signatureTracks.size,
                    onOpenSelected = { selectionDialogSection = "TRACKS" },
                )
                val trackResults = (musicSearchState as? MusicSearchUiState.Success)
                    ?.results.orEmpty().take(30)
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f).testTag("profile_track_results"),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(trackResults, key = { it.id }) { result ->
                        val selected = signatureTracks.any { it.providerTrackId == result.id.toString() }
                        MusicCatalogResultRow(
                            result = result,
                            title = result.title,
                            subtitle = "${result.artist} · ${result.album}",
                            selected = selected,
                            enabled = selected || signatureTracks.size < 3,
                        ) {
                            onPreviewMusic(result)
                            signatureTracks = if (selected) {
                                signatureTracks.filterNot { it.providerTrackId == result.id.toString() }
                            } else {
                                signatureTracks + result.toProfileTrack(signatureTracks.size + 1)
                            }.mapIndexed { index, track -> track.copy(rank = index + 1) }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        onProfileCurationUpdate(signatureTracks, favoriteArtists)
                        editorSection = null
                        selectionDialogSection = null
                        onClearMusicSearch()
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text("대표곡 저장", fontWeight = FontWeight.Bold) }
            }
            if (editorSection == "ARTISTS") {
                MusicCatalogSearch(
                    state = musicSearchState,
                    placeholder = "아티스트 이름 · 예: 아이유",
                    onSearch = onSearchMusic,
                    onClear = onClearMusicSearch,
                    selectedCount = favoriteArtists.size,
                    onOpenSelected = { selectionDialogSection = "ARTISTS" },
                )
                val artistResults = (musicSearchState as? MusicSearchUiState.Success)
                    ?.results
                    ?.distinctBy { it.artistId?.toString() ?: it.artist.lowercase() }
                    .orEmpty()
                    .take(30)
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f).testTag("profile_artist_results"),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(artistResults, key = { it.artistId?.toString() ?: it.artist.lowercase() }) { result ->
                        val selected = favoriteArtists.any {
                            it.providerArtistId == result.artistId?.toString() ||
                                it.name.equals(result.artist, ignoreCase = true)
                        }
                        MusicCatalogResultRow(
                            result = result,
                            title = result.artist,
                            subtitle = "${result.genre.ifBlank { "Music" }} · ${result.title}",
                            artworkUrl = result.artistImageUrl ?: result.artworkUrl,
                            artworkFallbackLabel = result.artist,
                            selected = selected,
                            enabled = selected || favoriteArtists.size < 3,
                        ) {
                            favoriteArtists = if (selected) {
                                favoriteArtists.filterNot {
                                    it.providerArtistId == result.artistId?.toString() ||
                                        it.name.equals(result.artist, ignoreCase = true)
                                }
                            } else {
                                favoriteArtists + result.toProfileArtist(favoriteArtists.size + 1)
                            }.mapIndexed { index, artist -> artist.copy(rank = index + 1) }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        onProfileCurationUpdate(signatureTracks, favoriteArtists)
                        editorSection = null
                        selectionDialogSection = null
                        onClearMusicSearch()
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text("아티스트 저장", fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(28.dp))
    }

    selectionDialogSection?.let { section ->
        SelectedCurationDialog(
            section = section,
            tracks = signatureTracks,
            artists = favoriteArtists,
            onRemoveTrack = { removed ->
                signatureTracks = signatureTracks
                    .filterNot { it.providerTrackId == removed.providerTrackId }
                    .mapIndexed { index, track -> track.copy(rank = index + 1) }
            },
            onRemoveArtist = { removed ->
                favoriteArtists = favoriteArtists
                    .filterNot { it.providerArtistId == removed.providerArtistId && it.name == removed.name }
                    .mapIndexed { index, artist -> artist.copy(rank = index + 1) }
            },
            onDismiss = { selectionDialogSection = null },
        )
    }

    val canvas = MelodyBubbleColors.Background
    val ink = MelodyBubbleColors.Text
    val muted = MelodyBubbleColors.TextMuted
    val accent = MelodyBubbleColors.Primary
    val outline = MelodyBubbleColors.Border
    LazyColumn(
        modifier = modifier.fillMaxSize().background(canvas).testTag("my_profile_list"),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, top = 12.dp, end = 18.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("음악 프로필", color = ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, contentDescription = "설정", tint = ink) }
            }
        }
        item {
            ProfileLightPanel(outline = outline, ink = ink, onClick = {
                resetEditorDrafts()
                editorSection = "BASIC"
            }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProfileAvatar(profile.avatarUrl, profile.accountAlias, profile.colorHex, 82.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(profile.accountAlias, color = ink, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            profile.bio.ifBlank { "소개를 추가해 나를 표현해보세요." },
                            color = muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            profile.genres.distinct().take(3).forEach {
                                LightProfileTag(it.uppercase(), accent, outline)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(15.dp))
                Row(Modifier.fillMaxWidth()) {
                    LightProfileCount("팔로잉", followingCount, ink, muted, Modifier.weight(1f).clickable(onClick = onOpenFollowing))
                    LightProfileCount("팔로워", followerCount, ink, muted, Modifier.weight(1f).clickable(onClick = onOpenFollowers))
                }
            }
        }
        item {
            ProfileLightPanel(outline = outline, ink = ink) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("지금 듣는 음악", color = ink, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Surface(
                        color = if (nowPlayingActive) MelodyBubbleColors.Primary.copy(alpha = 0.14f) else MelodyBubbleColors.SurfaceSelected,
                        contentColor = if (nowPlayingActive) accent else muted,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            if (nowPlayingActive) "● LIVE" else "대기 중",
                            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (nowPlayingActive && nowPlayingTrack != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProfileArtwork(nowPlayingTrack.artworkUrl, accent, 52.dp)
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text(nowPlayingTrack.title, color = ink, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(nowPlayingTrack.artist, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                } else {
                    ProfileEmptyRow(
                        title = "재생 중인 음악이 아직 없어요",
                        description = "음악 앱에서 재생하면 이곳에 표시돼요.",
                        accent = accent,
                        muted = muted,
                    )
                }
            }
        }
        item {
            ProfileLightPanel(outline = outline, ink = ink, onClick = {
                signatureTracks = profile.signatureTracks
                favoriteArtists = profile.favoriteArtists
                editorSection = "TRACKS"
            }) {
                Text("요즘 나를 설명하는 3곡", color = ink, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(9.dp))
                if (profile.signatureTracks.isEmpty()) {
                    ProfileEmptyRow(
                        title = "아직 고른 곡이 없어요",
                        description = "프로필을 대표할 노래를 최대 3곡까지 추가해보세요.",
                        actionLabel = "3곡 고르기",
                        accent = accent,
                        muted = muted,
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        profile.signatureTracks.take(3).forEach { track ->
                            Column(Modifier.weight(1f).padding(4.dp)) {
                                ProfileArtwork(track.artworkUrl, accent, 64.dp)
                                Spacer(Modifier.height(7.dp))
                                Text(track.title, color = ink, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                                Text(track.artist, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
        item {
            ProfileLightPanel(outline = outline, ink = ink, onClick = {
                signatureTracks = profile.signatureTracks
                favoriteArtists = profile.favoriteArtists
                editorSection = "ARTISTS"
            }) {
                Text("최애 아티스트 3명", color = ink, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(9.dp))
                if (profile.favoriteArtists.isEmpty()) {
                    ProfileEmptyRow(
                        title = "좋아하는 아티스트를 알려주세요",
                        description = "내 취향을 가장 잘 보여주는 아티스트를 추가할 수 있어요.",
                        actionLabel = "아티스트 추가",
                        accent = accent,
                        muted = muted,
                    )
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        profile.favoriteArtists.take(3).forEach { artist ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                ArtistArtwork(artist, accent, 52.dp)
                                Spacer(Modifier.height(5.dp))
                                Text(artist.name, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
        val discoveredTaste = profile.tasteFingerprint.genres.take(4)
        val measuredTaste = discoveredTaste.filter { it.ratio > 0.0 }
        val discoveredLabels = discoveredTaste.map { it.label }.distinct().take(4)
        item {
            ProfileLightPanel(outline = outline, ink = ink) {
                Text("나의 음악 취향", color = ink, fontWeight = FontWeight.Bold)
                Text("프로필과 청취 정보를 바탕으로 정리해요", color = muted, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                when {
                    measuredTaste.isNotEmpty() -> measuredTaste.forEach { metric ->
                        ProfileTasteMetric(metric.label, (metric.ratio * 100).roundToInt(), ink, muted, accent)
                    }
                    discoveredLabels.isNotEmpty() -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        discoveredLabels.take(3).forEach { label -> LightProfileTag(label, accent, outline) }
                    }
                    else -> ProfileEmptyRow(
                        title = "취향 정보가 쌓이면 여기에 보여요",
                        description = "좋아하는 장르와 대표곡을 추가해보세요.",
                        accent = accent,
                        muted = muted,
                    )
                }
            }
        }
    }

    if (avatarEditorVisible) {
        AvatarCustomizationDialog(
            seed = profile.avatarSeed,
            customization = avatarDialogCustomization,
            loading = avatarEditorLoading,
            loadFailed = avatarEditorLoadFailed,
            onChange = { avatarDialogCustomization = it },
            onRetry = ::openAvatarEditor,
            onDismiss = ::dismissAvatarEditor,
            onSave = {
                avatarCustomization = avatarDialogCustomization
                avatarCustomizationDirty = AvatarProfileResolver.customizedUrl(profile.avatarSeed, avatarCustomization) != profile.avatarUrl
                dismissAvatarEditor()
            },
        )
    }
}

@Composable
private fun AvatarCustomizationDialog(
    seed: String,
    customization: AvatarCustomization,
    loading: Boolean,
    loadFailed: Boolean,
    onChange: (AvatarCustomization) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("아바타 꾸미기") },
        text = {
            when {
                loading -> AvatarCustomizationLoading("현재 아바타를 확인하고 있어요")
                loadFailed -> AvatarCustomizationLoading(
                    message = "현재 아바타 정보를 불러오지 못했어요",
                    actionLabel = "다시 시도",
                    onAction = onRetry,
                )
                else -> Column(
                    Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ProfileAvatar(
                        AvatarProfileResolver.customizedUrl(seed, customization),
                        "아바타 미리보기",
                        0xFF6750A4,
                        128.dp,
                    )
                    AvatarVariantRow("눈썹", "avatar_eyebrows_variant", AvatarCustomization.eyebrows, customization.eyebrowsVariant) {
                        onChange(customization.copy(eyebrowsVariant = it))
                    }
                    AvatarVariantRow("눈", "avatar_eyes_variant", AvatarCustomization.eyes, customization.eyesVariant) {
                        onChange(customization.copy(eyesVariant = it))
                    }
                    AvatarVariantRow("코", "avatar_nose_variant", AvatarCustomization.noses, customization.noseVariant) {
                        onChange(customization.copy(noseVariant = it))
                    }
                    AvatarVariantRow("입", "avatar_mouth_variant", AvatarCustomization.mouths, customization.mouthVariant) {
                        onChange(customization.copy(mouthVariant = it))
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("안경", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Switch(
                            checked = customization.glassesVariant != null,
                            onCheckedChange = {
                                onChange(customization.copy(glassesVariant = if (it) AvatarCustomization.glasses.first() else null))
                            },
                            modifier = Modifier.testTag("avatar_glasses_switch"),
                        )
                    }
                    customization.glassesVariant?.let { selected ->
                        AvatarVariantRow("안경 모양", "avatar_glasses_variant", AvatarCustomization.glasses, selected) {
                            onChange(customization.copy(glassesVariant = it))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("주근깨", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Switch(
                            checked = customization.freckles,
                            onCheckedChange = { onChange(customization.copy(freckles = it)) },
                            modifier = Modifier.testTag("avatar_freckles_switch"),
                        )
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onSave, enabled = !loading && !loadFailed) { Text("적용") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}

@Composable
private fun AvatarCustomizationLoading(
    message: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        Modifier.fillMaxWidth().height(220.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (actionLabel == null) CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
        Text(message, Modifier.padding(top = 14.dp), color = MutedMint)
        actionLabel?.let { TextButton(onClick = onAction) { Text(it) } }
    }
}

@Composable
private fun AvatarVariantRow(
    label: String,
    valueTestTag: String,
    variants: List<String>,
    selected: String,
    onSelected: (String) -> Unit,
) {
    val index = variants.indexOf(selected).coerceAtLeast(0)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
        TextButton(onClick = { onSelected(variants[(index - 1 + variants.size) % variants.size]) }) { Text("‹") }
        Text("${index + 1} / ${variants.size}", modifier = Modifier.width(68.dp).testTag(valueTestTag), maxLines = 1)
        TextButton(onClick = { onSelected(variants[(index + 1) % variants.size]) }) { Text("›") }
    }
}

@Composable
fun PublicProfileScreen(
    profile: PublicProfile?,
    loading: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onFollow: () -> Unit,
    onMessage: () -> Unit = {},
    onPlayNowPlaying: (String, String, String?) -> Unit = { _, _, _ -> },
    onPlayTrackPreview: (ProfileTrack) -> Unit = {},
    onOpenMusicApp: (String, String) -> Unit = { _, _ -> },
    bottomContentPadding: androidx.compose.ui.unit.Dp = 0.dp,
    modifier: Modifier = Modifier,
    onShare: () -> Unit = {},
    onMore: (() -> Unit)? = null,
) {
    val canvas = MelodyBubbleColors.Background
    val ink = MelodyBubbleColors.Text
    val muted = MelodyBubbleColors.TextMuted
    val lavender = MelodyBubbleColors.Primary
    val outline = MelodyBubbleColors.Border
    Column(modifier.fillMaxSize().background(canvas)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "뒤로", tint = ink)
            }
            Text(
                profile?.displayName ?: "음악 프로필",
                color = ink,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onShare) { Icon(Icons.Outlined.Share, contentDescription = "공유", tint = lavender) }
            onMore?.let { action ->
                IconButton(onClick = action) { Icon(Icons.Outlined.MoreVert, contentDescription = "더보기", tint = muted) }
            }
        }
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = lavender)
            }
            profile == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(errorMessage ?: "프로필을 불러오지 못했어요.", color = muted)
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = onRetry) { Text("다시 시도") }
                }
            }
            else -> LazyColumn(
                Modifier.fillMaxSize().testTag("public_profile_list"),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, top = 4.dp, end = 18.dp, bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    PublicProfileHero(
                        profile = profile,
                        ink = ink,
                        muted = muted,
                        accent = lavender,
                        outline = outline,
                        onFollow = onFollow,
                        onMessage = onMessage,
                    )
                }
                profile.nowPlaying?.let { nowPlaying ->
                    item {
                        ProfileLightPanel(
                            outline = outline,
                            ink = ink,
                            modifier = Modifier.pointerInput(nowPlaying.title, nowPlaying.artist) {
                                detectTapGestures(
                                    onTap = { onPlayNowPlaying(nowPlaying.title, nowPlaying.artist, nowPlaying.artworkUrl) },
                                    onDoubleTap = { onOpenMusicApp(nowPlaying.title, nowPlaying.artist) },
                                )
                            },
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("지금 듣는 음악", color = ink, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.weight(1f))
                                Surface(color = MelodyBubbleColors.Danger.copy(alpha = 0.14f), contentColor = MelodyBubbleColors.Danger, shape = RoundedCornerShape(12.dp)) {
                                    Text("● LIVE", Modifier.padding(horizontal = 9.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ProfileArtwork(nowPlaying.artworkUrl, lavender, 58.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(nowPlaying.title, color = ink, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(nowPlaying.artist, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val progress = if ((nowPlaying.durationMs ?: 0L) > 0L) {
                                        ((nowPlaying.positionMs ?: 0L).toFloat() / nowPlaying.durationMs!!.toFloat()).coerceIn(0f, 1f)
                                    } else 0f
                                    Spacer(Modifier.height(7.dp))
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier.fillMaxWidth().height(3.dp),
                                        color = lavender,
                                        trackColor = MelodyBubbleColors.SurfaceSelected,
                                    )
                                }
                            }
                        }
                    }
                }
                profile.commonTaste?.score?.let { score ->
                    item {
                        NormalizedTasteSimilarityPanel(
                            score = score,
                            outline = outline,
                            ink = ink,
                            muted = muted,
                        )
                    }
                }
                if (profile.signatureTracks.isNotEmpty()) {
                    item {
                        ProfileLightPanel(outline = outline, ink = ink) {
                            Text("요즘 나를 설명하는 3곡", color = ink, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                profile.signatureTracks.take(3).forEach { track ->
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .pointerInput(track.title, track.artist) {
                                                detectTapGestures(
                                                    onTap = { onPlayTrackPreview(track) },
                                                    onDoubleTap = { onOpenMusicApp(track.title, track.artist) },
                                                )
                                            }
                                            .padding(4.dp),
                                    ) {
                                        ProfileArtwork(track.artworkUrl, lavender, 64.dp)
                                        Spacer(Modifier.height(7.dp))
                                        Text(track.title, color = ink, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                                        Text(track.artist, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
                if (profile.favoriteArtists.isNotEmpty()) {
                    item {
                        ProfileLightPanel(outline = outline, ink = ink) {
                            Text("최애 아티스트 3명", color = ink, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(10.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                                profile.favoriteArtists.take(3).forEach { artist ->
                                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        ArtistArtwork(artist, lavender, 52.dp)
                                        Spacer(Modifier.height(5.dp))
                                        Text(artist.name, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    ProfileLightPanel(outline = outline, ink = ink, contentPadding = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Shield, null, tint = lavender)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("공개 범위는 항목별로 달라요", color = ink, fontWeight = FontWeight.Bold)
                                Text("지금 듣는 음악 · 청취 분석", color = muted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PublicProfileHero(
    profile: PublicProfile,
    ink: Color,
    muted: Color,
    accent: Color,
    outline: Color,
    onFollow: () -> Unit,
    onMessage: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProfileAvatar(profile.avatarUrl, profile.displayName, profile.colorHex, 88.dp)
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    profile.displayName,
                    color = ink,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth()) {
                    LightProfileCount("팔로워", profile.stats.followerCount, ink, muted, Modifier.weight(1f))
                    LightProfileCount("팔로잉", profile.stats.followingCount, ink, muted, Modifier.weight(1f))
                }
            }
        }
        profile.bio.trim().takeIf { it.isNotEmpty() }?.let { bio ->
            Spacer(Modifier.height(12.dp))
            Text(
                bio,
                color = ink,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        val tasteTags = profile.genres.distinct().take(4)
        if (tasteTags.isNotEmpty()) {
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                tasteTags.forEach { LightProfileTag(it.uppercase(), accent, outline) }
            }
        }
        SharedFollowerSummary(profile, muted)
        Spacer(Modifier.height(14.dp))
        PublicProfileActions(profile, accent, muted, onFollow, onMessage)
    }
}

@Composable
private fun ProfileLightPanel(
    outline: Color,
    ink: Color,
    modifier: Modifier = Modifier,
    contentPadding: androidx.compose.ui.unit.Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val panelModifier = modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    Surface(
        modifier = panelModifier,
        shape = RoundedCornerShape(18.dp),
        color = MelodyBubbleColors.Surface,
        contentColor = ink,
        border = androidx.compose.foundation.BorderStroke(1.dp, outline),
        shadowElevation = 0.dp,
    ) { Column(Modifier.padding(contentPadding), content = content) }
}

@Composable
private fun SharedFollowerSummary(profile: PublicProfile, muted: Color) {
    if (profile.sharedFollowerCount <= 0 || profile.sharedFollowers.isEmpty()) return
    Spacer(Modifier.height(14.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width((36 + (profile.sharedFollowers.take(3).size - 1) * 24).dp)
                .height(36.dp),
        ) {
            profile.sharedFollowers.take(3).forEachIndexed { index, follower ->
                Box(Modifier.padding(start = (index * 24).dp)) {
                    Surface(
                        shape = CircleShape,
                        border = androidx.compose.foundation.BorderStroke(2.dp, MelodyBubbleColors.Background),
                    ) {
                        ProfileAvatar(follower.avatarUrl, follower.displayName, profile.colorHex, 36.dp)
                    }
                }
            }
        }
        Spacer(Modifier.width(9.dp))
        val shownNames = profile.sharedFollowers.take(2).joinToString(", ") { it.displayName }
        val remainingCount = (profile.sharedFollowerCount - 2).coerceAtLeast(0)
        Text(
            if (remainingCount > 0) "$shownNames 외 ${remainingCount}명이 팔로우해요" else "$shownNames 님이 팔로우해요",
            modifier = Modifier.weight(1f),
            color = muted,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProfileEmptyRow(
    title: String,
    description: String,
    accent: Color,
    muted: Color,
    actionLabel: String? = null,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = RoundedCornerShape(12.dp),
            color = MelodyBubbleColors.SurfaceSelected,
            contentColor = accent,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.MusicNote, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = MelodyBubbleColors.Text, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            Text(description, color = muted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        actionLabel?.let {
            Spacer(Modifier.width(8.dp))
            Text(it, color = accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PublicProfileActions(
    profile: PublicProfile,
    accent: Color,
    muted: Color,
    onFollow: () -> Unit,
    onMessage: () -> Unit,
) {
    if (profile.isSelf) {
        Surface(
            color = MelodyBubbleColors.SurfaceSelected,
            contentColor = accent,
            shape = RoundedCornerShape(14.dp),
        ) {
            Text(
                "내 프로필",
                Modifier.fillMaxWidth().padding(vertical = 12.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                fontWeight = FontWeight.Bold,
            )
        }
        return
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (profile.following) {
            OutlinedButton(
                onClick = onFollow,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("팔로잉", fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        } else {
            Button(
                onClick = onFollow,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = MelodyBubbleColors.OnPrimary),
            ) {
                Text(
                    if (profile.relationship == RelationshipStatus.FOLLOWS_ME) "맞팔하기" else "팔로우",
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        OutlinedButton(
            onClick = onMessage,
            enabled = profile.mutual,
            modifier = Modifier.weight(1f).height(48.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("메시지 보내기", fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
    if (!profile.mutual) {
        Text(
            "서로 팔로우하면 메시지를 보낼 수 있어요",
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            color = muted,
            style = MaterialTheme.typography.labelSmall,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
        )
    }
}

@Composable
private fun LightProfileTag(label: String, accent: Color, outline: Color) {
    Surface(color = MelodyBubbleColors.SurfaceSelected, contentColor = accent, border = androidx.compose.foundation.BorderStroke(1.dp, outline), shape = RoundedCornerShape(10.dp)) {
        Text(label, Modifier.padding(horizontal = 7.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun LightProfileCount(label: String, count: Int, ink: Color, muted: Color, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(count.toString(), color = ink, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        Text(label, color = muted, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun ProfileArtwork(url: String?, accent: Color, size: androidx.compose.ui.unit.Dp, circle: Boolean = false) {
    val shape = if (circle) CircleShape else RoundedCornerShape(10.dp)
    Surface(modifier = Modifier.size(size), shape = shape, color = MelodyBubbleColors.SurfaceSelected, contentColor = accent) {
        if (url != null) {
            AsyncImage(model = url, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.MusicNote, null, tint = accent) }
        }
    }
}

@Composable
private fun ArtistArtwork(
    artist: ProfileArtist,
    accent: Color,
    size: androidx.compose.ui.unit.Dp,
) = ArtistArtwork(
    url = artist.imageUrl,
    name = artist.name,
    accent = accent,
    size = size,
)

@Composable
private fun ArtistArtwork(
    url: String?,
    name: String,
    accent: Color,
    size: androidx.compose.ui.unit.Dp,
) {
    Surface(
        modifier = Modifier.size(size),
        shape = CircleShape,
        color = accent.copy(alpha = 0.14f),
        contentColor = accent,
    ) {
        if (url.isNullOrBlank()) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = accent)
            }
        } else {
            AsyncImage(
                model = url,
                contentDescription = "$name 아티스트 이미지",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
private fun ProfileTasteMetric(label: String, score: Int, ink: Color, muted: Color, accent: Color) {
    val normalizedScore = score.coerceIn(0, 100)
    val progress = normalizedScore / 100f
    val gradientEnd = accent.copy(alpha = similarityGradientEndAlpha(normalizedScore))
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
        Text("$normalizedScore%", color = muted, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .width(68.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MelodyBubbleColors.SurfaceSelected)
        ) {
            if (progress > 0f) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress)
                        .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.12f), gradientEnd))),
                )
            }
        }
    }
}

internal fun similarityGradientEndAlpha(score: Int): Float =
    0.12f + (score.coerceIn(0, 100) / 100f) * 0.83f

@Composable
private fun NormalizedTasteSimilarityPanel(
    score: Int,
    outline: Color,
    ink: Color,
    muted: Color,
) {
    val normalizedScore = score.coerceIn(0, 100)
    val animatedProgress by animateFloatAsState(
        targetValue = normalizedScore / 100f,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "taste-similarity-progress",
    )
    val rainbow = listOf(
        Color(0xFFFF3B30),
        Color(0xFFFF9500),
        Color(0xFFFFCC00),
        Color(0xFF34C759),
        Color(0xFF00C7BE),
        Color(0xFF007AFF),
        Color(0xFFAF52DE),
    )

    ProfileLightPanel(outline = outline, ink = ink) {
        Text("취향 유사도", color = ink, fontWeight = FontWeight.Bold)
        Text(
            "장르 · 아티스트 · 대표곡 · 청취 기록을 하나의 점수로 정규화했어요",
            color = muted,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .size(142.dp)
                .align(Alignment.CenterHorizontally)
                .testTag("normalized_taste_similarity_ring")
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = normalizedScore.toFloat(),
                        range = 0f..100f,
                        steps = 100,
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val strokeWidth = 13.dp.toPx()
                val style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                inset(strokeWidth / 2f) {
                    drawArc(
                        color = MelodyBubbleColors.SurfaceSelected,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = style,
                    )
                    if (animatedProgress > 0f) {
                        rotate(degrees = -90f, pivot = center) {
                            drawArc(
                                brush = Brush.sweepGradient(rainbow, center = center),
                                startAngle = 0f,
                                sweepAngle = 359.99f * animatedProgress,
                                useCenter = false,
                                style = style,
                            )
                        }
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "$normalizedScore%",
                    color = ink,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Black,
                )
                Text("나와 겹치는 취향", color = muted, style = MaterialTheme.typography.labelSmall)
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun ConnectionCount(
    label: String,
    count: Int,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier,
        shape = RoundedCornerShape(18.dp),
        color = MossSurfaceHigh,
    ) {
        Column(Modifier.padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(count.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, color = MutedMint, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    profile: ProfileSettings,
    onBack: () -> Unit,
    onDiscoverableChange: (Boolean) -> Unit,
    onAllowReactionsChange: (Boolean) -> Unit,
    onMusicVisibilityChange: (String) -> Unit,
    onProfilePrivacyChange: (ProfilePrivacySettings) -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onOpenBlockedUsers: () -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit,
    onChooseMusicApp: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var visibilityEditing by rememberSaveable { mutableStateOf(false) }
    var deleteConfirm by rememberSaveable { mutableStateOf(false) }
    var draftPrivacy by remember(profile.privacy) { mutableStateOf(profile.privacy) }

    if (deleteConfirm) AlertDialog(
        onDismissRequest = { deleteConfirm = false },
        title = { Text("계정을 탈퇴할까요?") },
        text = { Text("프로필과 계정 데이터가 삭제되며 되돌릴 수 없습니다.") },
        confirmButton = { TextButton(onClick = { deleteConfirm = false; onDeleteAccount() }) { Text("탈퇴", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { deleteConfirm = false }) { Text("취소") } },
    )
    if (visibilityEditing) ModalBottomSheet(
        onDismissRequest = { visibilityEditing = false },
        containerColor = MossSurface,
        contentColor = PaleMint,
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp)) {
            Text("프로필 공개 범위", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("프로필의 각 정보를 누구에게 보여줄지 따로 정해요.", color = MutedMint)
            Spacer(Modifier.height(18.dp))
            Text("지금 듣는 음악", fontWeight = FontWeight.Bold)
            PrivacyChoiceRow(
                selected = draftPrivacy.currentMusicVisibility,
                options = listOf("EVERYONE" to "전체", "MUTUALS" to "맞팔", "PRIVATE" to "비공개"),
            ) { draftPrivacy = draftPrivacy.copy(currentMusicVisibility = it) }
            Spacer(Modifier.height(18.dp))
            SettingsToggle(
                Icons.Outlined.MusicNote,
                "청취 기반 취향 분석",
                "선택해야만 청취 데이터를 취향 계산에 사용해요",
                draftPrivacy.listeningInsightsEnabled,
            ) { draftPrivacy = draftPrivacy.copy(listeningInsightsEnabled = it) }
            if (draftPrivacy.listeningInsightsEnabled) {
                PrivacyChoiceRow(
                    selected = draftPrivacy.listeningInsightsVisibility,
                    options = listOf("EVERYONE" to "전체", "MUTUALS" to "맞팔", "PRIVATE" to "비공개"),
                ) { draftPrivacy = draftPrivacy.copy(listeningInsightsVisibility = it) }
            }
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    onProfilePrivacyChange(draftPrivacy)
                    onMusicVisibilityChange(
                        when (draftPrivacy.currentMusicVisibility) {
                            "MUTUALS" -> "맞팔에게만 공개"
                            "PRIVATE" -> "비공개"
                            else -> "제목과 아티스트 공개"
                        }
                    )
                    visibilityEditing = false
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("공개 범위 저장", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(28.dp))
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "뒤로")
                }
                Column(Modifier.padding(start = 8.dp)) {
                    Text("SETTINGS", color = SignalGreen, style = MaterialTheme.typography.labelLarge)
                    Text("설정", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
        item { SectionLabel("공개 및 연결") }
        item { SettingsLink(Icons.Outlined.Shield, "프로필 공개 범위", "현재 음악 · 청취 분석") { draftPrivacy = profile.privacy; visibilityEditing = true } }
        item { SettingsToggle(Icons.Outlined.Radio, "주변에서 발견 가능", "정확한 위치와 방향은 항상 숨겨요", profile.discoverable, onDiscoverableChange) }
        item { SettingsToggle(Icons.Outlined.FavoriteBorder, "음악 리액션 받기", "정해진 안전한 리액션만 받아요", profile.allowReactions, onAllowReactionsChange) }
        item { SettingsLink(Icons.Outlined.Block, "차단 사용자 관리", "차단 해제와 목록 확인", onOpenBlockedUsers) }
        item { SectionLabel("기기 기능") }
        item { SettingsLink(Icons.Outlined.Notifications, "자동 음악 감지", "재생 알림으로 현재 곡을 감지해요", onOpenNotificationAccess) }
        item { SectionLabel("계정") }
        item { OutlinedButton(onClick = onChooseMusicApp, Modifier.fillMaxWidth().height(50.dp)) { Text("재생할 음악 앱 선택") } }
        item { OutlinedButton(onClick = onLogout, Modifier.fillMaxWidth().height(50.dp)) { Text("로그아웃") } }
        item { TextButton(onClick = { deleteConfirm = true }, Modifier.fillMaxWidth()) { Text("회원 탈퇴", color = MaterialTheme.colorScheme.error) } }
    }
}

@Composable
private fun PrivacyChoiceRow(
    selected: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        options.chunked(2).forEach { rowOptions ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowOptions.forEach { (value, label) ->
                    FilterChip(
                        selected = selected == value,
                        onClick = { onSelect(value) },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowOptions.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun SocialConnectionsScreen(
    following: List<SocialConnection>,
    followers: List<SocialConnection>,
    loading: Boolean,
    initialFollowing: Boolean,
    onBack: () -> Unit,
    onUnfollow: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    bottomContentPadding: androidx.compose.ui.unit.Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(if (initialFollowing) 0 else 1) }
    var pendingRemoval by remember { mutableStateOf<SocialConnection?>(null) }
    val connections = if (selectedTab == 0) following else followers

    pendingRemoval?.let { connection ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = { Text(if (connection.mutual) "맞팔을 취소할까요?" else "팔로우를 취소할까요?") },
            text = { Text("${connection.displayAlias} 님과의 팔로우 관계가 변경됩니다.") },
            confirmButton = {
                TextButton(onClick = {
                    connection.relationshipId?.let(onUnfollow)
                    pendingRemoval = null
                }) { Text("취소하기", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingRemoval = null }) { Text("돌아가기") } },
        )
    }

    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "뒤로")
            }
            Text("팔로우 관계", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("팔로잉 ${following.size}") })
            Tab(selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("팔로워 ${followers.size}") })
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            if (!loading && connections.isEmpty()) item {
                Text(
                    if (selectedTab == 0) "아직 팔로우한 사용자가 없어요." else "아직 팔로워가 없어요.",
                    color = MutedMint,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                )
            }
            items(connections, key = { "${selectedTab}-${it.followedAt}-${it.displayAlias}" }) { connection ->
                MelodyCard(
                    Modifier.fillMaxWidth(),
                    onClick = { connection.profileHandle?.let(onOpenProfile) },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 11.dp, vertical = 9.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProfileAvatar(connection.avatarUrl, connection.displayAlias, connection.colorHex, 42.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(connection.displayAlias, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                if (connection.mutual) "서로 팔로우 중" else connection.bio.ifBlank { "음악으로 연결된 사용자" },
                                color = if (connection.mutual) SignalGreen else MutedMint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (connection.relationshipId != null) {
                            TextButton(onClick = { pendingRemoval = connection }) {
                                Text(if (connection.mutual) "맞팔 취소" else "취소")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandableProfileTagSection(
    title: String,
    selectedCount: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle),
        shape = RoundedCornerShape(16.dp),
        color = MossSurfaceHigh,
        border = androidx.compose.foundation.BorderStroke(1.dp, MossOutline),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Text("${selectedCount}개 선택", color = MutedMint, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.width(6.dp))
                Icon(
                    if (expanded) Icons.Outlined.KeyboardArrowDown else Icons.Outlined.ChevronRight,
                    contentDescription = if (expanded) "$title 접기" else "$title 펼치기",
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(Modifier.fillMaxWidth().padding(top = 10.dp), content = content)
            }
        }
    }
}

@Composable
private fun GenreCatalogPicker(
    title: String?,
    state: GenreCatalogUiState,
    selected: List<String>,
    onChange: (List<String>) -> Unit,
    onRetry: () -> Unit,
) {
    val options = stableProfileTagOptions(state.genres, selected)
    Column(Modifier.fillMaxWidth()) {
        if (title != null) {
            Text(title, fontWeight = FontWeight.Bold)
        }
        if (state.loading) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = SignalGreen)
        }
        state.errorMessage?.let { message ->
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(message, Modifier.weight(1f), color = MutedMint, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onRetry) { Text("다시 시도") }
            }
        }
        if (options.isNotEmpty()) {
            if (title != null || state.loading || state.errorMessage != null) Spacer(Modifier.height(8.dp))
            ProfileTagEditor(options = options, selected = selected, onChange = onChange)
        }
    }
}

internal fun stableProfileTagOptions(catalog: List<String>, selected: List<String>): List<String> {
    val catalogSet = catalog.toSet()
    return (catalog + selected.filterNot(catalogSet::contains)).distinct()
}

private const val CHAT_LATEST_SCROLL_SETTLE_ATTEMPTS = 3
private const val CHAT_LATEST_SCROLL_SETTLE_DELAY_MILLIS = 90L

@Composable
private fun ProfileTagEditor(
    options: List<String>,
    selected: List<String>,
    onChange: (List<String>) -> Unit,
    title: String? = null,
) {
    Column(Modifier.fillMaxWidth()) {
        if (title != null) {
            Text(title, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
        }
        options.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { tag ->
                    FilterChip(
                        selected = tag in selected,
                        onClick = { onChange(if (tag in selected) selected - tag else (selected + tag).take(6)) },
                        label = { Text(tag, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ScreenTitle(eyebrow: String, title: String, subtitle: String) {
    Column {
        Text(eyebrow, color = SignalGreen, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(6.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(subtitle, color = MutedMint, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun BackHeader(
    onBack: () -> Unit,
    title: String,
    subtitle: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "뒤로")
        }
        Spacer(Modifier.width(4.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleLarge)
            subtitle?.let { Text(it, color = MutedMint, style = MaterialTheme.typography.labelMedium) }
        }
    }
}

@Composable
private fun AppPanel(
    modifier: Modifier = Modifier,
    color: Color = MossSurface,
    contentPadding: androidx.compose.ui.unit.Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = color,
        border = androidx.compose.foundation.BorderStroke(1.dp, MossOutline)
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
private fun MiniTag(label: String, selected: Boolean = false) {
    Surface(
        shape = CircleShape,
        color = if (selected) SignalGreen.copy(alpha = 0.17f) else MossSurfaceHigh,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) SignalGreen.copy(alpha = 0.5f) else MossOutline
        )
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) SignalGreen else PaleMint
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(modifier = Modifier.padding(vertical = 5.dp)) {
        Text(label, color = MutedMint, modifier = Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun LiveDot(live: Boolean) {
    Box(
        modifier = Modifier
            .size(9.dp)
            .background(if (live) SignalGreen else MutedMint, CircleShape)
    )
}

@Composable
private fun SettingsLink(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    AppPanel(modifier = Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = SignalGreen)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = MutedMint, style = MaterialTheme.typography.bodyMedium)
            }
            Icon(Icons.Outlined.ChevronRight, contentDescription = "$title 열기")
        }
    }
}

@Composable
private fun SettingsToggle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    AppPanel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = SignalGreen)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = MutedMint, style = MaterialTheme.typography.bodyMedium)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
