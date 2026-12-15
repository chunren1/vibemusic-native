package com.cyk666.vibemusic

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 返回键的 UI 级回归（2026-12-15 质量体系 B1 收尾）。
 *
 * 纯函数 BackTargetTest 只钉了"返回去哪"的决策；这里把 BackHandler 真正挂进
 * Activity 的 OnBackPressedDispatcher，验证：
 * ① 歌词页按系统返回 → 回封面（PlayerScreen 内部 BackHandler）；
 * ② 播放页封面按返回 → 回 playerOrigin，不退出 Activity（宿主接线）；
 * ③ 歌单详情按返回 → 回 playlistOrigin（我的 / 歌单管理页）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackNavigationUiTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val song = Song(
        sourceId = "s1", name = "测试歌", artist = "测试歌手", album = "专辑",
        coverUrl = "https://example.com/c.jpg", durationSec = 200, platform = "netease"
    )

    /** 与 MainActivity 相同的宿主接线：screen + BackHandler(mainBackTarget)。 */
    @androidx.compose.runtime.Composable
    private fun Host(
        initial: Screen,
        playerOrigin: Screen = Screen.Discover,
        playlistOrigin: Screen = Screen.Playlists,
        onScreen: (Screen) -> Unit = {}
    ) {
        var screen by remember { mutableStateOf(initial) }
        val backTarget = mainBackTarget(screen, playerOrigin, playlistOrigin, loginReturnTo = Screen.Mine)
        BackHandler(enabled = backTarget != null) {
            backTarget?.let { screen = it; onScreen(it) }
        }
        if (screen is Screen.Player) {
            PlayerScreen(
                queue = listOf(song), currentIndex = 0, isPlaying = false,
                positionMs = 1000L, durationMs = 200_000L, lyricState = null,
                sleepLabel = "", onSleepClick = {}, onPlayPause = {},
                onNext = {}, onPrev = {}, onSeek = {}, onClose = {}
            )
        } else {
            androidx.compose.material3.Text("当前页: " + (screen::class.simpleName ?: "?"))
        }
    }

    private fun pressBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun systemBackFromLyricsReturnsToCover() {
        compose.setContent { MaterialTheme { Host(Screen.Player) } }
        compose.onNodeWithContentDescription("查看歌词").performClick()
        compose.onNodeWithContentDescription("返回封面").assertExists()

        pressBack()
        // 回封面：又是"查看歌词"入口，Activity 没有退出
        compose.onNodeWithContentDescription("查看歌词").assertExists()
        assertFalse(compose.activity.isFinishing)
    }

    @Test
    fun backOnPlayerCoverReturnsToOriginNotLauncher() {
        var last: Screen? = null
        compose.setContent {
            MaterialTheme {
                Host(Screen.Player, playerOrigin = Screen.Discover, onScreen = { last = it })
            }
        }
        pressBack()
        assertEquals(Screen.Discover, last)
        assertFalse(compose.activity.isFinishing)
    }

    @Test
    fun playlistDetailBackReturnsToMyOrigin() {
        var last: Screen? = null
        compose.setContent {
            MaterialTheme {
                Host(Screen.PlaylistDetail(PLAYLIST), playlistOrigin = Screen.Mine, onScreen = { last = it })
            }
        }
        pressBack()
        assertEquals(Screen.Mine, last)
    }

    @Test
    fun playlistDetailBackReturnsToManageOrigin() {
        var last: Screen? = null
        compose.setContent {
            MaterialTheme {
                Host(Screen.PlaylistDetail(PLAYLIST), playlistOrigin = Screen.Playlists, onScreen = { last = it })
            }
        }
        pressBack()
        assertEquals(Screen.Playlists, last)
    }

    private companion object {
        val PLAYLIST = Playlist(id = "p1", name = "测试歌单", coverUrl = "", songCount = 0)
    }
}
