package com.example.myapplication.music.playback

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.text.HtmlCompat
import com.example.myapplication.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class YouTubeTrackChoice(val url: String, val title: String, val channel: String)

/** Catalog metadata only. The installed YouTube Music app owns playback and subscription checks. */
internal class YouTubeMusicCatalog(private val context: Context) {
    private val http = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build()

    suspend fun search(request: PlaybackRequest): List<YouTubeTrackChoice> = withContext(Dispatchers.IO) {
        if (BuildConfig.YOUTUBE_DATA_API_KEY.isBlank()) throw PlaybackFailure(
            PlaybackAction.RETRY, "YouTube 곡 검색 설정이 필요해요.")
        val url = "https://youtube.googleapis.com/youtube/v3/search".toHttpUrl().newBuilder()
            .addQueryParameter("part", "snippet")
            .addQueryParameter("q", "${request.artist} ${request.title}")
            .addQueryParameter("type", "video")
            .addQueryParameter("videoCategoryId", "10")
            .addQueryParameter("regionCode", "KR")
            .addQueryParameter("relevanceLanguage", "ko")
            .addQueryParameter("maxResults", "5")
            .addQueryParameter("fields", "items(id/videoId,snippet/title,snippet/channelTitle)")
            .build()
        // Keep the key out of URLs and logs. Configure Android + YouTube Data API restrictions.
        val call = Request.Builder().url(url)
            .header("X-Goog-Api-Key", BuildConfig.YOUTUBE_DATA_API_KEY)
            .header("X-Android-Package", context.packageName)
            .header("X-Android-Cert", signingSha1()).build()
        http.newCall(call).execute().use { response ->
            if (!response.isSuccessful) throw PlaybackFailure(PlaybackAction.RETRY,
                if (response.code == 403 || response.code == 429)
                    "현재 YouTube 곡 검색을 사용할 수 없어요. 검색 한도와 연결 설정을 확인해 주세요."
                else "YouTube 곡 검색에 실패했어요. 잠시 후 다시 시도해 주세요.")
            parseChoices(response.body?.string().orEmpty())
        }
    }

    @Suppress("DEPRECATION")
    private fun signingSha1(): String {
        val signatures = if (Build.VERSION.SDK_INT >= 28) {
            context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                .signingInfo?.apkContentsSigners
        } else context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
        val certificate = signatures?.firstOrNull()?.toByteArray() ?: error("Missing signing certificate")
        return MessageDigest.getInstance("SHA-1").digest(certificate).joinToString("") { "%02X".format(it) }
    }

    companion object {
        internal fun parseChoices(json: String): List<YouTubeTrackChoice> {
            val items = JSONObject(json).optJSONArray("items") ?: return emptyList()
            return (0 until items.length()).mapNotNull { index ->
                val item = items.optJSONObject(index) ?: return@mapNotNull null
                val id = item.optJSONObject("id")?.optString("videoId").orEmpty()
                if (!YouTubeMusicLink.isVideoId(id)) return@mapNotNull null
                val snippet = item.optJSONObject("snippet") ?: return@mapNotNull null
                fun text(key: String) = HtmlCompat.fromHtml(snippet.optString(key), HtmlCompat.FROM_HTML_MODE_LEGACY).toString().trim()
                val title = text("title")
                if (title.isEmpty()) return@mapNotNull null
                YouTubeTrackChoice("https://music.youtube.com/watch?v=$id", title, text("channelTitle"))
            }.distinctBy { it.url }
        }
    }
}

internal object YouTubeMusicLink {
    private val videoId = Regex("[A-Za-z0-9_-]{11}")
    fun isVideoId(value: String): Boolean = videoId.matches(value)

    /** Accept only explicit single-video links; never launch arbitrary URLs or playlist redirects. */
    fun canonicalize(value: String?): String? {
        val url = value?.trim()?.toHttpUrlOrNull() ?: return null
        if (url.scheme != "https" || url.port != 443 || url.username.isNotEmpty() || url.password.isNotEmpty()) return null
        val id = when (url.host) {
            "music.youtube.com", "www.youtube.com", "youtube.com", "m.youtube.com" -> {
                if (url.encodedPath != "/watch" || url.queryParameterValues("v").size != 1) return null
                url.queryParameter("v")
            }
            "youtu.be" -> url.pathSegments.singleOrNull()
            else -> return null
        } ?: return null
        if (!isVideoId(id)) return null
        return "https://music.youtube.com/watch?v=$id"
    }
}
