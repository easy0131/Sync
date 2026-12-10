package com.example.myapplication.music.playback

import android.app.Application
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
class YouTubeMusicCatalogTest {
    @Test fun parsesVideoResultsWithoutTrustingChannelTitlesAsArtistIdentity() {
        val choices = YouTubeMusicCatalog.parseChoices("""{"items":[
          {"id":{"videoId":"abcdefghijk"},"snippet":{"title":"Song &amp; Title","channelTitle":"Example - Topic"}},
          {"id":{"videoId":"abcdefghijk"},"snippet":{"title":"Duplicate","channelTitle":"Example"}},
          {"id":{"channelId":"channel"},"snippet":{"title":"Not a video"}},
          {"id":{"videoId":"invalid"},"snippet":{"title":"Bad id"}},
          {"id":{"videoId":"01234567890"},"snippet":{"title":""}}
        ]}""")
        assertEquals(listOf(YouTubeTrackChoice("https://music.youtube.com/watch?v=abcdefghijk", "Song & Title", "Example - Topic")), choices)
    }
}
