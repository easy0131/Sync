package com.example.myapplication.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.myapplication.music.playback.MusicService
import com.example.myapplication.music.playback.MusicServicePlayer
import com.example.myapplication.music.playback.PlaybackAction
import com.example.myapplication.music.playback.SpotifyConnectActivity

@Composable
fun MusicServiceDialogs(player: MusicServicePlayer, showPicker: Boolean = false, dismissPicker: () -> Unit = {}) {
    val state by player.state.collectAsState()
    val choices by player.choices.collectAsState()
    val youtubeChoices by player.youtubeChoices.collectAsState()
    val selected by player.service.collectAsState()
    val context = LocalContext.current
    if (showPicker || state.playbackAction == PlaybackAction.CHOOSE_APP) {
        AlertDialog(
            onDismissRequest = { player.clearError(); dismissPicker() },
            title = { Text("재생할 음악 앱") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("내 계정과 이용권으로 재생해요. 음악 앱이 소리를 재생하고 Sync에서 곡과 재생 상태를 확인할 수 있어요.")
                    Text("YouTube Music은 처음 듣는 곡의 검색 결과를 확인한 뒤 Sync 화면에서 재생해요.")
                    MusicService.entries.forEach { service ->
                        val installed = player.isInstalled(service)
                        OutlinedButton(onClick = {
                            player.selectService(service, retryPending = true)
                            dismissPicker()
                        }, enabled = installed, modifier = Modifier.fillMaxWidth()) {
                            Text(service.displayName + if (!installed) " · 설치 필요" else if (service == selected) " · 선택됨" else "")
                        }
                    }
                    if (selected == MusicService.SPOTIFY) {
                        TextButton(onClick = { player.disconnectSpotify(); dismissPicker() }) { Text("이 기기에서 Spotify 연결 해제") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { player.clearError(); dismissPicker() }) { Text("닫기") } },
        )
    } else if (youtubeChoices.isNotEmpty()) {
        AlertDialog(onDismissRequest = player::stop, title = { Text("YouTube Music에서 재생할 곡") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("원하는 음원을 선택해 주세요. 실제 재생된 제목과 아티스트도 확인해요.")
                youtubeChoices.forEach { choice -> TextButton(onClick = { player.chooseYouTubeTrack(choice) }) {
                    Text("${choice.title}\n${choice.channel}")
                } }
                Text("검색 결과: YouTube")
            } }, confirmButton = { TextButton(onClick = player::stop) { Text("취소") } })
    } else if (choices.isNotEmpty()) {
        AlertDialog(onDismissRequest = player::stop, title = { Text("Spotify에서 재생할 곡 확인") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("정확히 일치하는 곡을 확정하지 못했어요. 원하는 버전을 선택해 주세요.")
                choices.forEach { choice -> TextButton(onClick = { player.chooseSpotifyTrack(choice) }) {
                    Text("${choice.title} · ${choice.artist}" + choice.album.takeIf(String::isNotBlank)?.let { "\n$it" }.orEmpty())
                } }
            } }, confirmButton = { TextButton(onClick = player::stop) { Text("취소") } })
    } else if (state.errorMessage != null) {
        AlertDialog(onDismissRequest = player::clearError,
            title = { Text(state.providerName ?: "음악 재생") },
            text = { Text(state.errorMessage.orEmpty()) },
            confirmButton = {
                Column {
                    when (state.playbackAction) {
                        PlaybackAction.NOTIFICATION_ACCESS -> Button(onClick = {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        }) { Text("알림 접근 설정") }
                        PlaybackAction.CONNECT_SPOTIFY -> Button(onClick = {
                            context.startActivity(Intent(context, SpotifyConnectActivity::class.java))
                        }) { Text("Spotify 연결") }
                        PlaybackAction.OPEN_APP -> Button(onClick = player::openSelectedApp) { Text("음악 앱 열기") }
                        else -> Unit
                    }
                    TextButton(onClick = player::retry) { Text("다시 재생") }
                    if (selected == MusicService.YOUTUBE_MUSIC) {
                        TextButton(onClick = player::forgetYouTubeChoice) { Text("다른 검색 결과 선택") }
                    }
                }
            }, dismissButton = { TextButton(onClick = player::clearError) { Text("닫기") } })
    }
}
