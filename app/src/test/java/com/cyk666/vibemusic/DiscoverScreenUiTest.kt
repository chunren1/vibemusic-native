package com.cyk666.vibemusic

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 首页（Discover）UI 断言（2026-12-15 质量体系 B1）。
 * 钉住：区块标题、歌曲渲染、偶遇区块的空态提示。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DiscoverScreenUiTest {

    @get:Rule
    val compose = createComposeRule()

    private val song = Song(
        sourceId = "s1", name = "测试歌", artist = "测试歌手", album = "专辑",
        coverUrl = "https://example.com/c.jpg", durationSec = 200, platform = "netease"
    )

    private fun setHome(daily: List<Song> = emptyList(), encounter: List<Song> = emptyList()) {
        compose.setContent {
            MaterialTheme {
                DiscoverScreen(
                    dailySongs = daily,
                    dailyReason = "",
                    dailyLoading = false,
                    dailyError = null,
                    onRetryDaily = {},
                    onRefreshDaily = {},
                    onPlayDaily = {},
                    guessSongs = emptyList(),
                    guessLoading = false,
                    guessError = null,
                    onRetryGuess = {},
                    onPlayGuess = {},
                    encounterSongs = encounter,
                    hotPlaylists = emptyList(),
                    hotLoading = false,
                    hotError = null,
                    onRetryHot = {},
                    onPlaylistTap = {},
                    refreshing = false,
                    onPullRefresh = {}
                )
            }
        }
    }

    @Test
    fun showsDailySectionAndSong() {
        setHome(daily = listOf(song))
        compose.onNodeWithText("每日推荐").assertExists()
        compose.onNodeWithText("测试歌").assertExists()
    }

    @Test
    fun encounterSectionShowsEmptyHint() {
        setHome()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("偶遇心动单曲"))
        compose.onNodeWithText("偶遇心动单曲").assertExists()
        // 猜你喜欢与偶遇都为空的同一文案：断言至少出现一处（含偶遇区块）
        val hints = compose.onAllNodesWithText("暂无推荐，下拉刷新试试").fetchSemanticsNodes().size
        org.junit.Assert.assertTrue("应出现空态提示（实际 $hints 处）", hints >= 1)
    }

    @Test
    fun encounterSectionShowsSongWhenPresent() {
        setHome(encounter = listOf(song))
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("偶遇心动单曲"))
        compose.onNodeWithText("测试歌").assertExists()
    }
}
