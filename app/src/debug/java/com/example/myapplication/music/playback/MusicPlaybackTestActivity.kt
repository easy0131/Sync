package com.example.myapplication.music.playback

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.myapplication.ui.components.MusicServiceDialogs
import com.example.myapplication.ui.components.PreviewNowPlayingBar
import com.example.myapplication.ui.theme.MelodyBubbleTheme

/** Debug only. Exercises the production player/UI without bypassing Sync's account authentication. */
class MusicPlaybackTestActivity : ComponentActivity() {
    private val holder by lazy { ViewModelProvider(this, viewModelFactory {
        initializer { PlayerHolder(MusicServicePlayer(applicationContext)) }
    })[PlayerHolder::class.java] }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val player = holder.player
            val state by player.state.collectAsState()
            val service by player.service.collectAsState()
            var picker by remember { mutableStateOf(false) }
            var title by rememberSaveable { mutableStateOf("밤편지") }
            var artist by rememberSaveable { mutableStateOf("아이유") }
            var youtubeLink by rememberSaveable { mutableStateOf("") }
            MelodyBubbleTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Sync · 음악 재생 테스트")
                        Text("정식 화면과 같은 재생 연결을 사용해요. 로그인·라운지 서버는 사용하지 않아요.")
                        OutlinedButton(onClick = { picker = true }) { Text("음악 앱: ${service?.displayName ?: "선택하기"}") }
                        OutlinedTextField(title, { title = it }, label = { Text("곡 제목") })
                        OutlinedTextField(artist, { artist = it }, label = { Text("아티스트") })
                        if (service == MusicService.YOUTUBE_MUSIC) {
                            OutlinedTextField(youtubeLink, { youtubeLink = it }, label = { Text("YouTube 곡 링크 (테스트용, 선택)") })
                        }
                        Button(onClick = { player.play(title, artist, externalUrl = youtubeLink.takeIf { service == MusicService.YOUTUBE_MUSIC }) }) { Text("이 곡 듣기") }
                        OutlinedButton(onClick = { title = "Dynamite"; artist = "BTS"; youtubeLink = "" }) { Text("다른 곡 입력: Dynamite") }
                        if (state.isLoading || state.isPlaying || state.isPaused) {
                            PreviewNowPlayingBar(state, player::togglePauseResume, player::stop, player::openSelectedApp)
                        }
                        Text("상태: ${when { state.isPlaying -> "재생 중"; state.isPaused -> "일시정지"; state.isLoading -> "연결 중"; else -> "대기" }}")
                        Text("현재 곡: ${state.title} / ${state.artist}")
                        Text("재생 위치: ${state.positionMs / 1000}초 / ${state.durationMs / 1000}초")
                        OutlinedButton(onClick = player::openSelectedApp) { Text("선택한 음악 앱 열기") }
                    }
                    MusicServiceDialogs(player, picker) { picker = false }
                }
            }
        }
    }
    override fun onStop() {
        if (!isChangingConfigurations) holder.player.onBackground()
        super.onStop()
    }
    class PlayerHolder(val player: MusicServicePlayer) : ViewModel() {
        override fun onCleared() = player.release()
    }
}
