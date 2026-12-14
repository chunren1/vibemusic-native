package com.cyk666.vibemusic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 系统返回键的目标（单 Activity + 手写导航没有返回栈）。
 *
 * 三条用户实测反馈钉在这里：
 * ① 播放页按返回必须回来源页，不能退到桌面；
 * ② 从「我的」进的歌单详情，返回要回「我的」，不是歌单管理页；
 * ③ tab 页按返回退出 App 是预期，返回 null。
 */
class BackTargetTest {

    @Test
    fun playerReturnsToOriginNotLauncher() {
        assertEquals(
            Screen.Discover,
            mainBackTarget(Screen.Player, playerOrigin = Screen.Discover,
                playlistOrigin = Screen.Playlists, loginReturnTo = Screen.Mine)
        )
        assertEquals(
            Screen.Search,
            mainBackTarget(Screen.Player, playerOrigin = Screen.Search,
                playlistOrigin = Screen.Playlists, loginReturnTo = Screen.Mine)
        )
    }

    @Test
    fun playlistDetailReturnsToItsOrigin() {
        assertEquals(
            Screen.Mine,
            mainBackTarget(Screen.PlaylistDetail(PLAYLIST), playerOrigin = Screen.Discover,
                playlistOrigin = Screen.Mine, loginReturnTo = Screen.Mine)
        )
        assertEquals(
            Screen.Playlists,
            mainBackTarget(Screen.PlaylistDetail(PLAYLIST), playerOrigin = Screen.Discover,
                playlistOrigin = Screen.Playlists, loginReturnTo = Screen.Mine)
        )
    }

    @Test
    fun queueReturnsToPlayer() {
        assertEquals(
            Screen.Player,
            mainBackTarget(Screen.Queue, playerOrigin = Screen.Discover,
                playlistOrigin = Screen.Playlists, loginReturnTo = Screen.Mine)
        )
    }

    @Test
    fun tabsExitButSecondLevelGoesMine() {
        for (tab in listOf(Screen.Discover, Screen.Search, Screen.Assistant, Screen.Mine)) {
            assertNull(mainBackTarget(tab, Screen.Discover, Screen.Playlists, Screen.Mine))
        }
        assertEquals(Screen.Mine, mainBackTarget(Screen.Settings, Screen.Discover, Screen.Playlists, Screen.Mine))
        assertEquals(Screen.Mine, mainBackTarget(Screen.History, Screen.Discover, Screen.Playlists, Screen.Mine))
        assertEquals(Screen.Mine, mainBackTarget(Screen.Favorites, Screen.Discover, Screen.Playlists, Screen.Mine))
    }

    private companion object {
        val PLAYLIST = Playlist(id = "1", name = "测试", coverUrl = "", songCount = 0)
    }
}
