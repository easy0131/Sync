package com.example.myapplication.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.ReportGmailerrorred
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.core.model.ConnectionState
import com.example.myapplication.core.model.MelodyUiState
import com.example.myapplication.core.model.NearbyListener
import com.example.myapplication.core.model.NearbyLoadState
import com.example.myapplication.core.model.nearbyRingFractions
import com.example.myapplication.core.model.nearbyRadiusLabel
import com.example.myapplication.core.model.canExpandNearbyRadius
import com.example.myapplication.core.model.DEFAULT_NEARBY_RADIUS_METERS
import com.example.myapplication.core.model.MAX_NEARBY_RADIUS_METERS
import com.example.myapplication.core.model.nearbyMapMarkers
import com.example.myapplication.core.model.shouldZoomNearbyMap
import com.example.myapplication.core.model.PopularTrack
import com.example.myapplication.core.model.matchesTasteThreshold
import com.example.myapplication.core.model.RelationshipStatus
import com.example.myapplication.core.model.SharingState
import com.example.myapplication.core.model.Track
import com.example.myapplication.ui.components.MelodyBubbleColors
import com.example.myapplication.ui.components.MelodyCard
import com.example.myapplication.ui.components.SectionTitle
import com.example.myapplication.ui.components.SharingStatusCard
import coil3.compose.AsyncImage

private val ScreenHorizontalPadding = 20.dp

private enum class MusicMatchLevel {
    NONE,
    ALBUM_OR_ARTIST,
    SONG
}

@Composable
private fun screenTopInsets(): WindowInsets = WindowInsets.safeDrawing.only(
    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
)

/**
 * Home overview. Navigation is deliberately owned by the parent Scaffold so all main tabs share it.
 */
@Composable
fun HomeScreen(
    state: MelodyUiState,
    modifier: Modifier = Modifier,
    onStartSharing: () -> Unit = {},
    onStopSharing: () -> Unit = {},
    onOpenNearby: () -> Unit = {},
    onRadiusChange: (Int) -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onSelectListener: (NearbyListener) -> Unit = {},
    onOpenTrack: (Track) -> Unit = {},
    onPlayPreview: (Track) -> Unit = {},
) {
    val isSharingActive = state.sharingState == SharingState.ACTIVE
    val visibleListeners = if (isSharingActive) state.nearbyListeners else emptyList()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MelodyBubbleColors.Background)
            .windowInsetsPadding(screenTopInsets()),
        contentPadding = PaddingValues(
            start = ScreenHorizontalPadding,
            top = 18.dp,
            end = ScreenHorizontalPadding,
            bottom = 0.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            HomeHeader(
                unreadNotificationCount = state.unreadNotificationCount,
                onOpenNotifications = onOpenNotifications,
            )
        }
        item {
            SharingStatusCard(
                sharingState = state.sharingState,
                connectionState = state.connectionState,
                scopeLabel = "주변 공개 사용자",
                onStart = onStartSharing,
                onStop = onStopSharing,
            )
        }
        item { NearbyRadiusControl(state, onRadiusChange) }
        item {
            CompactRadar(
                listeners = visibleListeners,
                radiusMeters = state.discoveryRadiusMeters,
                onOpenNearby = onOpenNearby
            )
        }
        item {
            MyCurrentTrackCard(
                track = state.detectedTrack.takeIf { state.detectedTrackPlaying },
            )
        }
        item {
            SectionTitle(
                title = "주변 인기 음악",
                subtitle = "개인을 특정할 수 없는 집계 데이터"
            )
        }
        item {
            PopularTrackCarousel(
                tracks = state.popularTracks,
                onOpenTrack = onOpenTrack,
                onPlayPreview = onPlayPreview,
            )
        }
    }
}

/**
 * Nearby discovery. [com.example.myapplication.core.model.DisplayPosition] is a server-provided
 * drawing coordinate: its radius carries only the 100 m, 100-500 m or 500-1000 m band while its angle never
 * represents physical bearing.
 */
@Composable
fun NearbyScreen(
    state: MelodyUiState,
    modifier: Modifier = Modifier,
    similarityThreshold: Int = 0,
    onSimilarityThresholdChange: (Int) -> Unit = {},
    onRetry: () -> Unit = {},
    onRadiusChange: (Int) -> Unit = {},
    onSelectListener: (NearbyListener) -> Unit = {},
    onOpenListenerDetail: (NearbyListener) -> Unit = {},
    onOpenTrack: (Track) -> Unit = {},
    onReact: (NearbyListener, String) -> Unit = { _, _ -> },
    onFollow: (NearbyListener) -> Unit = {},
    onPlayPreview: (NearbyListener, Track) -> Unit = { _, _ -> },
    onSearchInMusicApp: (Track) -> Unit = {},
) {
    val reactionTarget = remember { mutableStateOf<NearbyListener?>(null) }
    val isSharingActive = state.sharingState == SharingState.ACTIVE
    val visibleListeners = if (isSharingActive) state.nearbyListeners else emptyList()
    val currentTrack = state.currentTrack
    // A missing score means that there is not enough evidence yet; keep that user visible and
    // describe the state honestly instead of inventing a midpoint percentage.
    val filteredListeners = visibleListeners.filter { it.matchesTasteThreshold(similarityThreshold) }
    val selected = filteredListeners.firstOrNull {
        it.nearbyHandle == state.selectedNearbyHandle
    }
    val selectedClusterHandles = remember { mutableStateOf(emptyList<String>()) }
    val selectedCluster = selectedClusterHandles.value.mapNotNull { handle ->
        filteredListeners.firstOrNull { it.nearbyHandle == handle }
    }.takeIf { it.size > 1 }.orEmpty()
    val selectedListeners = selectedCluster.ifEmpty { listOfNotNull(selected) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MelodyBubbleColors.Background)
            .windowInsetsPadding(screenTopInsets()),
        contentPadding = PaddingValues(
            start = ScreenHorizontalPadding,
            top = 18.dp,
            end = ScreenHorizontalPadding,
            bottom = 0.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionTitle(
                title = "근처",
                subtitle = when {
                    state.connectionState == ConnectionState.LIVE -> "공유 중 · 실시간 연결"
                    state.connectionState == ConnectionState.RECONNECTING -> "서버에 다시 연결하는 중이에요"
                    state.sharingState == SharingState.FAILED -> "공유를 시작하지 못했어요"
                    else -> "위치 공유가 꺼져 있어 주변 버블을 볼 수 없어요"
                }
            )
        }
        item { NearbyRadiusControl(state, onRadiusChange) }
        if (state.nearbyLoadState == NearbyLoadState.ERROR ||
            state.nearbyLoadState == NearbyLoadState.LOADING ||
            state.nearbyLoadState == NearbyLoadState.EMPTY
        ) {
            item {
                NearbyInlineStatus(
                    state = state.nearbyLoadState,
                    message = state.nearbyErrorMessage,
                    onRetry = onRetry,
                )
            }
        }
        item {
            SimilarityFilter(
                threshold = similarityThreshold,
                resultCount = filteredListeners.size,
                onThresholdChange = onSimilarityThresholdChange,
            )
        }
        item {
            Column {
                AbstractNearbyMap(
                    listeners = filteredListeners,
                    radiusMeters = state.discoveryRadiusMeters,
                    selectedHandle = selected?.nearbyHandle,
                    currentTrack = currentTrack,
                    onSelectListeners = { listeners ->
                        selectedClusterHandles.value = if (listeners.size > 1) {
                            listeners.map(NearbyListener::nearbyHandle)
                        } else emptyList()
                        listeners.firstOrNull()?.let(onSelectListener)
                    }
                )
                Text(
                    text = "버블 위치는 정확한 실제 위치가 아닌 익명화된 랜덤 분포예요.",
                    modifier = Modifier.fillMaxWidth().padding(top = 5.dp, end = 4.dp),
                    color = MelodyBubbleColors.TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.End,
                )
            }
        }
        item {
            SectionTitle(
                title = "선택한 리스너",
                subtitle = when {
                    !isSharingActive -> "위치 공유를 켜야 주변 리스너를 확인할 수 있어요"
                    state.nearbyLoadState == NearbyLoadState.ERROR -> "서버 연결을 확인한 뒤 다시 시도해 주세요"
                    filteredListeners.isEmpty() -> "조건에 맞는 주변 리스너가 없어요"
                    selectedListeners.isEmpty() -> "레이더의 이름을 눌러 상세를 확인하세요"
                    selectedListeners.size > 1 -> "겹쳐 있던 리스너 ${selectedListeners.size}명 · 가로로 넘겨 확인하세요"
                    else -> null
                }
            )
        }
        item {
            if (selectedListeners.isEmpty()) {
                NoListenerResult(
                    threshold = similarityThreshold,
                    message = when {
                        !isSharingActive -> "위치 공유안함 상태예요"
                        state.nearbyLoadState == NearbyLoadState.ERROR -> "주변 목록을 불러오지 못했어요"
                        filteredListeners.isEmpty() -> "주변에 공개된 버블이 없어요"
                        else -> "확인할 리스너를 선택해 주세요"
                    }
                )
            } else {
                SelectedListenerCarousel(
                    listeners = selectedListeners,
                    onOpenDetail = onOpenListenerDetail,
                    onPlayPreview = onPlayPreview,
                    onSearchInMusicApp = onSearchInMusicApp,
                    onOpenTrack = onOpenTrack,
                    onReact = { reactionTarget.value = it },
                    onFollow = onFollow,
                )
            }
        }
    }
    reactionTarget.value?.let { listener ->
        ReactionSheet(
            listener = listener,
            onDismiss = { reactionTarget.value = null },
            onReactionSelected = { reaction ->
                onReact(listener, reaction)
                reactionTarget.value = null
            },
        )
    }
}

@Composable
private fun NearbyInlineStatus(
    state: NearbyLoadState,
    message: String?,
    onRetry: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (state) {
            NearbyLoadState.LOADING -> CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
            )
            NearbyLoadState.ERROR -> Icon(
                Icons.Outlined.ReportGmailerrorred,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MelodyBubbleColors.Danger,
            )
            else -> Unit
        }
        Text(
            text = message ?: when (state) {
                NearbyLoadState.LOADING -> "주변 탐색 중"
                NearbyLoadState.EMPTY -> "주변에 공개된 버블이 없어요"
                NearbyLoadState.ERROR -> "주변 연결을 확인해 주세요"
                else -> ""
            },
            modifier = Modifier.weight(1f),
            color = if (state == NearbyLoadState.ERROR) {
                MelodyBubbleColors.Danger
            } else MelodyBubbleColors.TextMuted,
            style = MaterialTheme.typography.bodySmall,
        )
        if (state == NearbyLoadState.ERROR) {
            TextButton(onClick = onRetry) { Text("다시 연결") }
        }
    }
}

/**
 * Stateless detail surface. The caller owns reaction-sheet visibility and all domain actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserDetailScreen(
    listener: NearbyListener,
    modifier: Modifier = Modifier,
    reactionSheetVisible: Boolean = false,
    onBack: () -> Unit = {},
    onShowReactionSheet: () -> Unit = {},
    onDismissReactionSheet: () -> Unit = {},
    onReact: (NearbyListener, String) -> Unit = { _, _ -> },
    onFollow: (NearbyListener) -> Unit = {},
    onOpenProfile: (NearbyListener) -> Unit = {},
    onOpenChat: (NearbyListener) -> Unit = {},
    onBlock: (NearbyListener) -> Unit = {},
    onReport: (NearbyListener) -> Unit = {}
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MelodyBubbleColors.Background)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(screenTopInsets()),
            contentPadding = PaddingValues(
                start = ScreenHorizontalPadding,
                top = 8.dp,
                end = ScreenHorizontalPadding,
                bottom = 0.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "뒤로 가기",
                            tint = MelodyBubbleColors.Text
                        )
                    }
                    Text(
                        text = "사용자 상세",
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() },
                        color = MelodyBubbleColors.Text,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.size(48.dp))
                }
            }
            item {
                ListenerIdentity(listener, onShowReactionSheet) { onFollow(listener) }
            }
            item {
                CommonTasteCard(listener = listener)
            }
            if (listener.profileHandle != null) {
                item {
                    OutlinedButton(
                        onClick = { onOpenProfile(listener) },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(15.dp),
                    ) {
                        Text("음악 프로필 전체 보기", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Outlined.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
            if (listener.relationship == RelationshipStatus.MUTUAL) {
                item {
                    Button(
                        onClick = { onOpenChat(listener) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MelodyBubbleColors.Primary,
                            contentColor = MelodyBubbleColors.OnPrimary
                        )
                    ) {
                        Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("채팅하기", fontWeight = FontWeight.Bold)
                    }
                }
            }
            item {
                HorizontalDivider(color = MelodyBubbleColors.Border)
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = { onBlock(listener) },
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MelodyBubbleColors.TextMuted
                        )
                    ) {
                        Icon(Icons.Outlined.Block, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("차단")
                    }
                    TextButton(
                        onClick = { onReport(listener) },
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MelodyBubbleColors.Danger
                        )
                    ) {
                        Icon(Icons.Outlined.ReportGmailerrorred, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("신고")
                    }
                }
            }
        }

        if (reactionSheetVisible) {
            ReactionSheet(
                listener = listener,
                onDismiss = onDismissReactionSheet,
                onReactionSelected = { reaction ->
                    onReact(listener, reaction)
                    onDismissReactionSheet()
                }
            )
        }
    }
}

@Composable
private fun HomeHeader(
    unreadNotificationCount: Int,
    onOpenNotifications: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.logo_sync_wordmark),
                    contentDescription = "Sync",
                    modifier = Modifier.width(72.dp).height(24.dp),
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(MelodyBubbleColors.Primary),
                )
            }
            Text(
                text = "지금 주변의 음악을 가볍게 발견해요",
                color = MelodyBubbleColors.TextMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Box {
            IconButton(
                onClick = onOpenNotifications,
                modifier = Modifier
                    .size(44.dp)
                    .background(MelodyBubbleColors.Surface, CircleShape)
                    .border(1.dp, MelodyBubbleColors.Border, CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsNone,
                    contentDescription = "알림 열기",
                    tint = MelodyBubbleColors.Text,
                )
            }
            if (unreadNotificationCount > 0) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-4).dp),
                    shape = CircleShape,
                    color = MelodyBubbleColors.Danger,
                    border = BorderStroke(2.dp, MelodyBubbleColors.Background),
                ) {
                    Text(
                        text = unreadNotificationCount.coerceAtMost(99).toString(),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                    )
                }
            }
        }
    }
}

@Composable
private fun MyCurrentTrackCard(
    track: Track?,
) {
    MelodyCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TrackArtwork(
                artworkUrl = track?.artworkUrl,
                title = track?.title,
                modifier = Modifier.size(44.dp),
                fallbackIcon = Icons.Outlined.GraphicEq,
            )
            Spacer(Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "현재 음악",
                    color = MelodyBubbleColors.TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = track?.title ?: "재생 중인 음악이 없어요",
                    color = MelodyBubbleColors.Text,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track?.let { listOfNotNull(it.artist, it.album).joinToString(" · ") }
                        ?: "음악 앱에서 재생하면 자동으로 표시돼요",
                    color = MelodyBubbleColors.TextMuted,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun NearbyRadiusControl(state: MelodyUiState, onRadiusChange: (Int) -> Unit) {
    val expanded = state.discoveryRadiusMeters > DEFAULT_NEARBY_RADIUS_METERS
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "탐색 반경 ${nearbyRadiusLabel(state.discoveryRadiusMeters)}",
            color = MelodyBubbleColors.Text,
            style = MaterialTheme.typography.labelLarge,
        )
        if (expanded || state.canExpandNearbyRadius() || state.nearbyRadiusUpdating) {
            TextButton(
                enabled = !state.nearbyRadiusUpdating,
                onClick = { onRadiusChange(if (expanded) DEFAULT_NEARBY_RADIUS_METERS else MAX_NEARBY_RADIUS_METERS) },
            ) {
                Text(when {
                    state.nearbyRadiusUpdating -> "변경 중…"
                    expanded -> "500m로 돌아가기"
                    else -> "1km까지 더 보기"
                })
            }
        }
    }
}

@Composable
private fun CompactRadar(
    listeners: List<NearbyListener>,
    radiusMeters: Int,
    onOpenNearby: () -> Unit
) {
    val zoomed = shouldZoomNearbyMap(listeners)
    val markers = nearbyMapMarkers(listeners, zoomed, radiusMeters = radiusMeters)
    MelodyCard(
        onClick = onOpenNearby,
        onClickLabel = "근처 화면 열기",
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics {
                        contentDescription = if (zoomed) {
                            "100미터 안으로 확대된 추상 주변 레이더, 리스너 ${listeners.size}명"
                        } else {
                            "${nearbyRadiusLabel(radiusMeters)} 이내 추상 주변 레이더, 리스너 ${listeners.size}명. 원은 거리 구간이며 버블 방향은 실제 방향이 아님"
                        }
                    }
            ) {
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                (if (zoomed) listOf(0.44f) else nearbyRingFractions(radiusMeters)).forEach { scale ->
                    drawCircle(
                        color = MelodyBubbleColors.Border.copy(alpha = 0.82f),
                        radius = size.minDimension * scale,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
                val clusterLabelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.WHITE
                    textAlign = android.graphics.Paint.Align.CENTER
                    textSize = 10.dp.toPx()
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                }
                markers.take(6).forEach { marker ->
                    val position = marker.position.safePosition()
                    val center = Offset(size.width * position.x, size.height * position.y)
                    drawCircle(
                        color = if (marker.isCluster) MelodyBubbleColors.Primary else MelodyBubbleColors.Text,
                        radius = (if (marker.isCluster) 13.dp else 7.dp).toPx(),
                        center = center,
                    )
                    if (marker.isCluster) {
                        drawContext.canvas.nativeCanvas.drawText(
                            "+${marker.listeners.size}",
                            center.x,
                            center.y - (clusterLabelPaint.ascent() + clusterLabelPaint.descent()) / 2,
                            clusterLabelPaint,
                        )
                    }
                }
                drawCircle(
                    color = MelodyBubbleColors.Primary,
                    radius = 8.dp.toPx(),
                    center = center
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.58f)
                    .padding(18.dp)
            ) {
                Text(
                    text = "Sync Map",
                    color = MelodyBubbleColors.Text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!zoomed) {
                    Text(
                        text = "반경 ${nearbyRadiusLabel(radiusMeters)} · 방향을 숨긴 분포",
                        color = MelodyBubbleColors.TextMuted,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (zoomed) "100m로 확대됨" else if (radiusMeters > DEFAULT_NEARBY_RADIUS_METERS) "링 100m · 500m · 1km" else "링 100m · 500m",
                    color = MelodyBubbleColors.Primary,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "탐색하기",
                    color = MelodyBubbleColors.Primary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = MelodyBubbleColors.Primary
                )
            }
        }
    }
}

@Composable
private fun NearbyMusicCard(
    listener: NearbyListener,
    onClick: () -> Unit
) {
    val track = listener.currentTrack ?: return
    MelodyCard(
        onClick = onClick,
        onClickLabel = "${listener.displayAlias} 상세 보기"
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ListenerAvatar(
                listener = listener,
                size = 58.dp,
                showWave = true
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (listener.isDirectlyDetected) "바로 근처" else listener.proximity.label,
                        color = MelodyBubbleColors.Primary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = " · ${listener.displayAlias}",
                        color = MelodyBubbleColors.TextMuted,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = track.title,
                    color = MelodyBubbleColors.Text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    color = MelodyBubbleColors.TextMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MelodyBubbleColors.TextFaint
            )
        }
    }
}

@Composable
private fun EmptyMusicCard() {
    MelodyCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Headphones,
                contentDescription = null,
                tint = MelodyBubbleColors.TextMuted
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "재생 중인 주변 음악이 아직 없어요",
                color = MelodyBubbleColors.TextMuted,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun ListenerStrip(
    listeners: List<NearbyListener>,
    onSelectListener: (NearbyListener) -> Unit
) {
    if (listeners.isEmpty()) {
        Text(
            text = "공유를 시작하면 주변의 익명 버블이 여기에 나타나요.",
            color = MelodyBubbleColors.TextMuted,
            style = MaterialTheme.typography.bodyMedium
        )
        return
    }
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(end = 4.dp)
    ) {
        items(listeners, key = { it.nearbyHandle }) { listener ->
            Surface(
                modifier = Modifier
                    .width(112.dp)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "${listener.displayAlias} 상세 보기",
                        onClick = { onSelectListener(listener) }
                    ),
                shape = RoundedCornerShape(20.dp),
                color = MelodyBubbleColors.Surface,
                border = BorderStroke(1.dp, MelodyBubbleColors.Border)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ListenerAvatar(listener, size = 48.dp, showWave = false)
                    Spacer(Modifier.height(9.dp))
                    Text(
                        text = listener.displayAlias,
                        color = MelodyBubbleColors.Text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listener.tasteSimilarityLabel(),
                        color = MelodyBubbleColors.TextMuted,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun PopularTrackCarousel(
    tracks: List<PopularTrack>,
    onOpenTrack: (Track) -> Unit,
    onPlayPreview: (Track) -> Unit,
) {
    if (tracks.isEmpty()) {
        EmptyMusicCard()
        return
    }
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(end = 4.dp)
    ) {
        items(tracks, key = { it.track.id }) { popularTrack ->
            PopularTrackCompactCard(
                popularTrack = popularTrack,
                onOpenTrack = { onOpenTrack(popularTrack.track) },
                onPlayPreview = { onPlayPreview(popularTrack.track) },
            )
        }
    }
}

@Composable
private fun PopularTrackCompactCard(
    popularTrack: PopularTrack,
    onOpenTrack: () -> Unit,
    onPlayPreview: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .width(176.dp)
            .pointerInput(onOpenTrack, onPlayPreview) {
                detectTapGestures(
                    onTap = { onPlayPreview() },
                    onDoubleTap = { onOpenTrack() },
                )
            },
        shape = RoundedCornerShape(20.dp),
        color = MelodyBubbleColors.Surface,
        border = BorderStroke(1.dp, MelodyBubbleColors.Border)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                TrackArtwork(
                    artworkUrl = popularTrack.track.artworkUrl,
                    title = popularTrack.track.title,
                    modifier = Modifier.size(52.dp),
                )
                if (popularTrack.track.hasExternalMusicLink()) {
                    IconButton(
                        onClick = onOpenTrack,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.IosShare,
                            contentDescription = "${popularTrack.track.title} 내 폰으로 듣기",
                            tint = MelodyBubbleColors.Primary
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = popularTrack.track.title,
                color = MelodyBubbleColors.Text,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = popularTrack.track.artist,
                color = MelodyBubbleColors.TextMuted,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "${popularTrack.listenerCount}명 · 공감 ${popularTrack.reactionCount}",
                color = MelodyBubbleColors.PrimarySoft,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PopularTrackRow(
    popularTrack: PopularTrack,
    onClick: () -> Unit
) {
    MelodyCard(
        onClick = onClick,
        onClickLabel = "${popularTrack.track.title} 선택",
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TrackArtwork(
                artworkUrl = popularTrack.track.artworkUrl,
                title = popularTrack.track.title,
                modifier = Modifier.size(48.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = popularTrack.track.title,
                    color = MelodyBubbleColors.Text,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = popularTrack.track.artist,
                    color = MelodyBubbleColors.TextMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${popularTrack.listenerCount}명 재생",
                    color = MelodyBubbleColors.PrimarySoft,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "공감 ${popularTrack.reactionCount}",
                    color = MelodyBubbleColors.TextFaint,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun TrackArtwork(
    artworkUrl: String?,
    title: String?,
    modifier: Modifier = Modifier,
    fallbackIcon: ImageVector = Icons.Outlined.MusicNote,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MelodyBubbleColors.SurfaceSelected,
    ) {
        if (artworkUrl.isNullOrBlank()) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = null,
                    modifier = Modifier.size(21.dp),
                    tint = MelodyBubbleColors.Primary,
                )
            }
        } else {
            AsyncImage(
                model = artworkUrl,
                contentDescription = title?.let { "$it 앨범 커버" },
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
private fun SimilarityFilter(
    threshold: Int,
    resultCount: Int,
    onThresholdChange: (Int) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "취향 유사도",
                color = MelodyBubbleColors.Text,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "$resultCount 버블",
                color = MelodyBubbleColors.TextMuted,
                style = MaterialTheme.typography.labelMedium
            )
        }
        Spacer(Modifier.height(8.dp))
        Slider(
            value = threshold.toFloat(),
            onValueChange = { onThresholdChange((it / 10f).toInt() * 10) },
            valueRange = 0f..100f,
            steps = 9,
        )
        Text(
            text = "$threshold% 이상",
            modifier = Modifier.fillMaxWidth(),
            color = MelodyBubbleColors.Primary,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AbstractNearbyMap(
    listeners: List<NearbyListener>,
    radiusMeters: Int,
    selectedHandle: String?,
    currentTrack: Track,
    onSelectListeners: (List<NearbyListener>) -> Unit
) {
    val zoomed = shouldZoomNearbyMap(listeners)
    val markers = nearbyMapMarkers(listeners, zoomed, radiusMeters = radiusMeters)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.96f),
        shape = RoundedCornerShape(28.dp),
        color = MelodyBubbleColors.Surface,
        border = BorderStroke(1.dp, MelodyBubbleColors.Border)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics {
                        contentDescription = if (zoomed) {
                            "100미터 안으로 확대된 추상 근처 버블맵"
                        } else {
                            "${nearbyRadiusLabel(radiusMeters)} 이내 추상 근처 버블맵. 원은 거리 구간이며 버블 방향은 실제 방향이 아님"
                        }
                    }
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                (if (zoomed) listOf(0.44f) else nearbyRingFractions(radiusMeters)).forEach { factor ->
                    drawCircle(
                        color = MelodyBubbleColors.Border,
                        radius = size.minDimension * factor,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
                drawCircle(
                    color = MelodyBubbleColors.Primary.copy(alpha = 0.10f),
                    radius = 20.dp.toPx(),
                    center = center
                )
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(20.dp)
                    .semantics { contentDescription = "내 버블" },
                shape = CircleShape,
                color = MelodyBubbleColors.Primary,
                border = BorderStroke(2.dp, MelodyBubbleColors.Primary.copy(alpha = 0.20f))
            ) {}

            Surface(
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                shape = RoundedCornerShape(999.dp),
                color = MelodyBubbleColors.Primary.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, MelodyBubbleColors.Primary.copy(alpha = 0.45f)),
            ) {
                Text(
                    text = if (zoomed) "100m로 확대됨" else if (radiusMeters > DEFAULT_NEARBY_RADIUS_METERS) "100m · 500m · 1km" else "100m · 500m",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    color = MelodyBubbleColors.Primary,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            markers.forEach { marker ->
                key(marker.stableKey) {
                    val selected = marker.listeners.any { it.nearbyHandle == selectedHandle }
                    val musicMatchLevel = marker.listeners.maxOf { it.musicMatchLevel(currentTrack) }
                    val pointSize = if (musicMatchLevel == MusicMatchLevel.SONG) 22.dp else 16.dp
                    val labelWidth = 96.dp
                    val position = marker.position.safePosition()
                    val targetX = (maxWidth * position.x - labelWidth / 2)
                        .coerceIn(0.dp, maxWidth - labelWidth)
                    val targetY = (maxHeight * position.y - 19.dp)
                        .coerceIn(0.dp, maxHeight - 54.dp)
                    val animatedX by animateDpAsState(
                        targetValue = targetX,
                        label = "nearby-bubble-x",
                    )
                    val animatedY by animateDpAsState(
                        targetValue = targetY,
                        label = "nearby-bubble-y",
                    )
                    val markerModifier = Modifier
                        .offset(x = animatedX, y = animatedY)
                        .width(labelWidth)
                    if (marker.isCluster) {
                        ListenerClusterMapBubble(
                            listeners = marker.listeners,
                            selected = selected,
                            modifier = markerModifier,
                            onClick = { onSelectListeners(marker.listeners) },
                        )
                    } else {
                        val listener = marker.listeners.single()
                        ListenerMapBubble(
                            listener = listener,
                            selected = selected,
                            musicMatchLevel = musicMatchLevel,
                            pointSize = pointSize,
                            modifier = markerModifier,
                            onClick = { onSelectListeners(listOf(listener)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListenerClusterMapBubble(
    listeners: List<NearbyListener>,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClickLabel = "겹친 리스너 ${listeners.size}명 선택",
                onClick = onClick,
            )
            .semantics {
                contentDescription = "겹친 리스너 ${listeners.size}명" +
                    if (selected) ", 선택됨" else ""
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            modifier = Modifier.size(42.dp),
            shape = CircleShape,
            color = if (selected) MelodyBubbleColors.Primary else MelodyBubbleColors.Text,
            border = BorderStroke(3.dp, MelodyBubbleColors.PrimarySoft),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "+${listeners.size}",
                    color = if (selected) MelodyBubbleColors.OnPrimary else MelodyBubbleColors.Background,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Black,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${listeners.size}명 모임",
            color = if (selected) MelodyBubbleColors.PrimarySoft else MelodyBubbleColors.Text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@Composable
private fun ListenerMapBubble(
    listener: NearbyListener,
    selected: Boolean,
    musicMatchLevel: MusicMatchLevel,
    pointSize: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClickLabel = "${listener.displayAlias} 선택",
                onClick = onClick
            )
            .semantics {
                contentDescription = buildString {
                    append(listener.displayAlias)
                    append(", ${listener.tasteSimilarityLabel()}")
                    append(", ${if (listener.isDirectlyDetected) "바로 근처" else listener.proximity.label}")
                    if (listener.isPlaying) append(", 음악 재생 중")
                    if (musicMatchLevel == MusicMatchLevel.SONG) append(", 같은 노래 재생 중")
                    if (musicMatchLevel == MusicMatchLevel.ALBUM_OR_ARTIST) append(", 같은 앨범 또는 가수")
                    if (selected) append(", 선택됨")
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(
                    when {
                        musicMatchLevel == MusicMatchLevel.SONG -> 38.dp
                        musicMatchLevel == MusicMatchLevel.ALBUM_OR_ARTIST || selected -> 32.dp
                        else -> 26.dp
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (musicMatchLevel != MusicMatchLevel.NONE) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(
                            if (musicMatchLevel == MusicMatchLevel.SONG) {
                                MelodyBubbleColors.Primary.copy(alpha = 0.18f)
                            } else {
                                Color.Transparent
                            }
                        )
                        .border(
                            width = if (musicMatchLevel == MusicMatchLevel.SONG) 3.dp else 2.dp,
                            color = if (musicMatchLevel == MusicMatchLevel.SONG) {
                                MelodyBubbleColors.Primary
                            } else {
                                MelodyBubbleColors.PrimarySoft.copy(alpha = 0.85f)
                            },
                            shape = CircleShape
                        )
                )
            }
            Box(
                modifier = Modifier
                    .size(pointSize)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) MelodyBubbleColors.PrimarySoft else Color.White.copy(alpha = 0.35f),
                        shape = CircleShape
                    )
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = listener.displayAlias,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
            color = if (selected) MelodyBubbleColors.PrimarySoft else MelodyBubbleColors.Text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SelectedListenerCarousel(
    listeners: List<NearbyListener>,
    onOpenDetail: (NearbyListener) -> Unit,
    onOpenTrack: (Track) -> Unit,
    onReact: (NearbyListener) -> Unit,
    onFollow: (NearbyListener) -> Unit,
    onPlayPreview: (NearbyListener, Track) -> Unit,
    onSearchInMusicApp: (Track) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(end = if (listeners.size > 1) 24.dp else 0.dp),
        ) {
            items(listeners, key = NearbyListener::nearbyHandle) { listener ->
                SelectedListenerCard(
                    listener = listener,
                    modifier = Modifier.width(maxWidth),
                    onOpenDetail = { onOpenDetail(listener) },
                    onPlayPreview = { listener.currentTrack?.let { onPlayPreview(listener, it) } },
                    onSearchInMusicApp = { listener.currentTrack?.let(onSearchInMusicApp) },
                    onOpenTrack = { listener.currentTrack?.let(onOpenTrack) },
                    onReact = { onReact(listener) },
                    onFollow = { onFollow(listener) },
                )
            }
        }
    }
}

@Composable
private fun SelectedListenerCard(
    listener: NearbyListener,
    modifier: Modifier = Modifier,
    onOpenDetail: () -> Unit,
    onOpenTrack: () -> Unit,
    onReact: () -> Unit,
    onFollow: () -> Unit,
    onPlayPreview: () -> Unit,
    onSearchInMusicApp: () -> Unit,
) {
    MelodyCard(
        modifier = modifier,
        onClick = onOpenDetail,
        onClickLabel = "${listener.displayAlias} 상세 열기"
    ) {
        Row(verticalAlignment = Alignment.Top) {
            ListenerAvatar(listener, size = 56.dp, showWave = listener.isPlaying)
            Spacer(Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = listener.displayAlias,
                        color = MelodyBubbleColors.Text,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (listener.isNew) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MelodyBubbleColors.Primary.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = "NEW",
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                color = MelodyBubbleColors.Primary,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Text(
                    text = listener.tasteSimilarityLabel(),
                    color = MelodyBubbleColors.TextMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = listener.currentTrack?.let { "${it.title} · ${it.artist}" }
                            ?: "현재 공개된 음악 없음",
                        modifier = Modifier.weight(1f).clickable(enabled = listener.currentTrack != null) { onPlayPreview() },
                        color = MelodyBubbleColors.PrimarySoft,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (listener.currentTrack != null) {
                        IconButton(onClick = onSearchInMusicApp, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Outlined.Search, contentDescription = "음악 앱에서 검색", modifier = Modifier.size(18.dp), tint = MelodyBubbleColors.Primary)
                        }
                    }
                }
            }
            if (listener.currentTrack?.hasExternalMusicLink() == true) {
                IconButton(
                    onClick = onOpenTrack,
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.IosShare,
                        contentDescription = "${listener.currentTrack.title} 내 폰으로 듣기",
                        tint = MelodyBubbleColors.Primary
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = MelodyBubbleColors.TextFaint
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onReact,
                enabled = listener.canReact,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                border = BorderStroke(1.dp, MelodyBubbleColors.BorderStrong),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MelodyBubbleColors.Text
                )
            ) {
                Text("리액션", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onFollow,
                enabled = listener.relationship != RelationshipStatus.BLOCKED &&
                    listener.relationship != RelationshipStatus.MUTUAL,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MelodyBubbleColors.Primary,
                    contentColor = MelodyBubbleColors.OnPrimary,
                    disabledContainerColor = MelodyBubbleColors.SurfaceRaised,
                    disabledContentColor = MelodyBubbleColors.TextMuted
                )
            ) {
                Text(listener.relationship.followLabel(), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun NoListenerResult(
    threshold: Int,
    message: String = "유사도 $threshold% 이상인 버블이 없어요"
) {
    MelodyCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.Radar,
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                tint = MelodyBubbleColors.TextMuted
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = message,
                color = MelodyBubbleColors.Text,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "필터를 낮추면 더 많은 음악 취향을 발견할 수 있어요.",
                color = MelodyBubbleColors.TextMuted,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ListenerIdentity(
    listener: NearbyListener,
    onReact: () -> Unit,
    onFollow: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ListenerAvatar(listener, size = 88.dp, showWave = listener.isPlaying)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = listener.displayAlias,
                color = MelodyBubbleColors.Text,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = listener.tasteSimilarityLabel(),
                color = MelodyBubbleColors.TextMuted,
                style = MaterialTheme.typography.bodySmall,
            )
            if (listener.isNew) {
                Spacer(Modifier.height(7.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MelodyBubbleColors.Primary.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = "새로 발견",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        color = MelodyBubbleColors.Primary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            CompactProfileAction(
                icon = Icons.Outlined.FavoriteBorder,
                label = "리액션",
                enabled = listener.relationship != RelationshipStatus.BLOCKED && listener.canReact,
                onClick = onReact,
            )
            CompactProfileAction(
                icon = Icons.Outlined.PersonAddAlt,
                label = when (listener.relationship) {
                    RelationshipStatus.FOLLOWS_ME -> "맞팔"
                    RelationshipStatus.MUTUAL -> "맞팔 중"
                    RelationshipStatus.FOLLOWING -> "팔로잉"
                    RelationshipStatus.BLOCKED -> "차단됨"
                    RelationshipStatus.NONE -> "팔로우"
                },
                enabled = listener.relationship != RelationshipStatus.BLOCKED &&
                    listener.relationship != RelationshipStatus.MUTUAL,
                onClick = onFollow,
            )
        }
    }
}

@Composable
private fun CompactProfileAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (enabled) MelodyBubbleColors.Primary.copy(alpha = 0.12f) else MelodyBubbleColors.SurfaceRaised,
        contentColor = if (enabled) MelodyBubbleColors.Primary else MelodyBubbleColors.TextFaint,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
    }
}

private fun Track.hasExternalMusicLink(): Boolean = externalUrl?.startsWith("https://") == true

@Composable
private fun CommonTasteCard(listener: NearbyListener) {
    val taste = listener.tasteMatch
    MelodyCard {
        Text(
            text = "공통 취향",
            color = MelodyBubbleColors.TextMuted,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(10.dp))
        if (taste == null || taste.score == null) {
            Text(
                text = "취향을 분석할 데이터가 조금 더 필요해요",
                color = MelodyBubbleColors.TextMuted,
                style = MaterialTheme.typography.bodyMedium
            )
        } else if (taste.metrics.isEmpty()) {
            Text(
                text = "취향 유사도 ${taste.score}% · 신뢰도 ${taste.confidence.toKoreanConfidence()}",
                color = MelodyBubbleColors.Text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
            )
        } else {
            Text(
                text = "취향 유사도 ${taste.score}% · 신뢰도 ${taste.confidence.toKoreanConfidence()}",
                color = MelodyBubbleColors.Text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                taste.metrics.forEach { metric ->
                    AssistChip(
                        onClick = {},
                        modifier = Modifier.height(48.dp),
                        label = { Text("${metric.label} ${metric.score}%") },
                        enabled = false,
                        colors = AssistChipDefaults.assistChipColors(
                            disabledContainerColor = MelodyBubbleColors.SurfaceSelected,
                            disabledLabelColor = MelodyBubbleColors.PrimarySoft
                        ),
                        border = AssistChipDefaults.assistChipBorder(
                            enabled = false,
                            borderColor = MelodyBubbleColors.Border,
                            disabledBorderColor = MelodyBubbleColors.Border
                        )
                    )
                }
            }
        }
    }
}

private fun NearbyListener.tasteSimilarityLabel(): String =
    tasteMatch?.score?.let { "취향 유사도 $it%" } ?: "취향 분석 중"

private fun String.toKoreanConfidence(): String = when (uppercase()) {
    "HIGH" -> "높음"
    "MEDIUM" -> "보통"
    else -> "낮음"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReactionSheet(
    listener: NearbyListener,
    onDismiss: () -> Unit,
    onReactionSelected: (String) -> Unit
) {
    val reactions = listOf(
        "이 곡 좋아요",
        "취향이 닮았어요",
        "선곡 멋져요",
        "같이 듣고 싶어요"
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MelodyBubbleColors.Surface,
        contentColor = MelodyBubbleColors.Text,
        dragHandle = {
            Surface(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 44.dp, height = 4.dp),
                shape = CircleShape,
                color = MelodyBubbleColors.BorderStrong
            ) {}
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
                )
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp)
        ) {
            Text(
                text = "${listener.displayAlias}에게 리액션",
                modifier = Modifier.semantics { heading() },
                color = MelodyBubbleColors.Text,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "안전한 대화를 위해 정해진 문구만 보낼 수 있어요.",
                color = MelodyBubbleColors.TextMuted,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(18.dp))
            reactions.forEach { reaction ->
                OutlinedButton(
                    onClick = { onReactionSelected(reaction) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    border = BorderStroke(1.dp, MelodyBubbleColors.Border),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MelodyBubbleColors.Text
                    )
                ) {
                    Text(
                        text = reaction,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Start,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun ListenerAvatar(
    listener: NearbyListener,
    size: Dp,
    showWave: Boolean
) {
    Surface(
        modifier = Modifier
            .size(size)
            .semantics {
                contentDescription = buildString {
                    append("${listener.displayAlias} 익명 버블")
                    if (showWave) append(", 음악 재생 중")
                }
            },
        shape = CircleShape,
        color = Color(listener.colorHex),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f))
    ) {
        if (listener.avatarUrl.isNullOrBlank()) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (showWave) Icons.Outlined.GraphicEq else Icons.Outlined.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(size * 0.38f),
                    tint = MelodyBubbleColors.OnPrimary
                )
            }
        } else AsyncImage(
            model = listener.avatarUrl,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
    }
}

private fun com.example.myapplication.core.model.DisplayPosition.safePosition() = copy(
    x = x.coerceIn(0.08f, 0.92f),
    y = y.coerceIn(0.10f, 0.90f)
)

private fun NearbyListener.musicMatchLevel(currentTrack: Track): MusicMatchLevel {
    val listenerTrack = this.currentTrack ?: return MusicMatchLevel.NONE
    return when {
        listenerTrack.title.equals(currentTrack.title, ignoreCase = true) &&
            listenerTrack.artist.equals(currentTrack.artist, ignoreCase = true) -> MusicMatchLevel.SONG
        listenerTrack.artist.equals(currentTrack.artist, ignoreCase = true) ||
            sameNonBlank(listenerTrack.album, currentTrack.album) -> MusicMatchLevel.ALBUM_OR_ARTIST
        else -> MusicMatchLevel.NONE
    }
}

private fun sameNonBlank(first: String?, second: String?): Boolean =
    !first.isNullOrBlank() && !second.isNullOrBlank() && first.equals(second, ignoreCase = true)

private fun RelationshipStatus.followLabel(): String = when (this) {
    RelationshipStatus.NONE -> "팔로우"
    RelationshipStatus.FOLLOWING -> "팔로잉"
    RelationshipStatus.FOLLOWS_ME -> "맞팔하기"
    RelationshipStatus.MUTUAL -> "맞팔 중"
    RelationshipStatus.BLOCKED -> "차단됨"
}
