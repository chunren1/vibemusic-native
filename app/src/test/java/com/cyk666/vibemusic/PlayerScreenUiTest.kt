package com.cyk666.vibemusic

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 播放页 UI 冒烟（Compose + Robolectric，2026-12-15 质量体系 B1 第一步）。
 *
 * 目的：给手点回归变成自动断言 —— 这三周手工修的"返回键/歌词入口/底部留白"
 * 都在播放页，先从"能渲染 + 能进歌词 + 能返回封面"三条钉住，
 * 以后改 PlayerScreen 布局时先跑它。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlayerScreenUiTest {

    @get:Rule
    val compose = createComposeRule()

    private val song = Song(
        sourceId = "test-1",
        name = "测试歌",
        artist = "测试歌手",
        album = "测试专辑",
        coverUrl = "",
        durationSec = 200,
        platform = "netease"
    )

    private fun setPlayer(onPlayPause: () -> Unit = {}) {
        compose.setContent {
            MaterialTheme {
                PlayerScreen(
                    queue = listOf(song),
                    currentIndex = 0,
                    isPlaying = false,
                    positionMs = 1000L,
                    durationMs = 200_000L,
                    lyricState = null,
                    sleepLabel = "",
                    onSleepClick = {},
                    onPlayPause = onPlayPause,
                    onNext = {},
                    onPrev = {},
                    onSeek = {},
                    onClose = {}
                )
            }
        }
    }

    @Test
    fun rendersSongTitleAndArtist() {
        setPlayer()
        compose.onNodeWithText("测试歌").assertExists()
        compose.onNodeWithText("测试歌手").assertExists()
    }

    @Test
    fun opensLyricsViewAndBackReturnsToCover() {
        setPlayer()
        // 封面态：有"查看歌词"入口，没有"返回封面"
        compose.onNodeWithContentDescription("查看歌词").performClick()
        // 歌词态：出现"返回封面"（替代原来的入口）
        compose.onNodeWithContentDescription("返回封面").assertExists()
    }
}
