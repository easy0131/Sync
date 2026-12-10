package com.example.myapplication.music.playback

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.example.myapplication.ui.theme.MelodyBubbleTheme
import com.spotify.sdk.android.auth.AuthorizationClient
import com.spotify.sdk.android.auth.AuthorizationResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Official Auth SDK owns native login and its browser callback. This activity is not exported. */
class SpotifyConnectActivity : ComponentActivity() {
    private var status by mutableStateOf("Spotify 연결을 진행해 주세요.")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        status = savedInstanceState?.getString("status") ?: status
        setContent {
            MelodyBubbleTheme {
                Column(Modifier.safeDrawingPadding().padding(32.dp)) {
                    Text(status)
                    Button(onClick = ::connect) { Text("Spotify 공식 로그인") }
                    Button(onClick = { finish() }) { Text("Sync로 돌아가기") }
                }
            }
        }
        if (savedInstanceState == null) connect()
    }
    private fun connect() {
        runCatching {
            val request = SpotifyAccount.get(this).authorizationRequest()
            status = "Spotify에서 로그인·연결 동의를 직접 완료해 주세요."
            AuthorizationClient.openLoginActivity(this, AUTH_REQUEST, request)
        }.onFailure { status = "Spotify 설정과 설치 상태를 확인해 주세요." }
    }
    @Deprecated("Official Spotify Auth SDK activity result entry point")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != AUTH_REQUEST) return
        val response = AuthorizationClient.getResponse(resultCode, data)
        if (response.type != AuthorizationResponse.Type.CODE) {
            status = "Spotify 연결이 취소되었거나 완료되지 않았어요. 다시 연결해 주세요."
            return
        }
        lifecycleScope.launch {
            status = "Spotify 로그인 확인 중…"
            try {
                val callback = Uri.parse(SpotifyAccount.REDIRECT_URI).buildUpon()
                    .appendQueryParameter("code", response.code)
                    .appendQueryParameter("state", response.state).build()
                SpotifyAccount.get(this@SpotifyConnectActivity).completeAuthorization(callback)
                status = "Spotify 연결 완료. Sync로 돌아가 다시 재생해 주세요."
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) {
                status = (error as? PlaybackFailure)?.message ?: "로그인 응답 확인에 실패했어요. 다시 연결해 주세요."
            }
            // Authorization codes, tokens and callback URIs must never enter logs or saved state.
        }
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("status", status)
        super.onSaveInstanceState(outState)
    }
    private companion object { const val AUTH_REQUEST = 7321 }
}
