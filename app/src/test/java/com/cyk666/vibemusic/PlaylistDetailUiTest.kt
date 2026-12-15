package com.cyk666.vibemusic

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 歌单详情页 UI 断言（2026-12-15 质量体系 B1）。
 * 钉住：歌单名 + 曲目正常渲染；空歌单给出去搜索的引导文案。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlaylistDetailUiTest {

    @get:Rule
    val compose = createComposeRule()

    private val playlist = Playlist(id = "p1", name = "测试歌单", coverUrl = "", songCount = 1)
    private val song = Song(
        sourceId = "s1", name = "测试歌", artist = "测试歌手", album = "专辑",
        coverUrl = "https://example.com/c.jpg", durationSec = 200, platform = "netease"
    )

    @Test
    fun rendersPlaylistNameAndSongs() {
        compose.setContent {
            MaterialTheme {
                PlaylistDetailScreen(
                    playlist = playlist,
                    songs = listOf(song),
                    songsLoading = false
                )
            }
        }
        // 歌单名可能在标题栏与编辑区各出现一次：按"至少一个"断言
        compose.onAllNodesWithText("测试歌单").fetchSemanticsNodes().isNotEmpty().let {
            org.junit.Assert.assertTrue("歌单名应渲染", it)
        }
        compose.onAllNodesWithText("测试歌").fetchSemanticsNodes().isNotEmpty().let {
            org.junit.Assert.assertTrue("曲目应渲染", it)
        }
        compose.onAllNodesWithText("测试歌手").fetchSemanticsNodes().isNotEmpty().let {
            org.junit.Assert.assertTrue("曲目歌手应渲染", it)
        }
    }

    @Test
    fun emptyPlaylistShowsUploadGuide() {
        compose.setContent {
            MaterialTheme {
                PlaylistDetailScreen(
                    playlist = playlist,
                    songs = emptyList(),
                    songsLoading = false
                )
            }
        }
        compose.onNodeWithText("歌单是空的，去搜索页把喜欢的歌加进来吧").assertExists()
    }
}
