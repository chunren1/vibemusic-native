package com.cyk666.vibemusic

import android.content.Context
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowToast
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
class NotificationActionsInjectTest {
    private lateinit var player: ExoPlayer
    private lateinit var scope: CoroutineScope
    private val ctx: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        ShadowToast.reset()
        FavState.setIds(emptySet())
        AuthToken.token = ""
        AuthToken.sessionEnded = false
        player = ExoPlayer.Builder(ctx).build()
        player.setMediaItem(
            MediaItem.Builder()
                .setUri("https://example.com/song-1.mp3")
                .setMediaId("song-1")
                .setMediaMetadata(MediaMetadata.Builder().setTitle("测试歌").setArtist("歌手").build())
                .build()
        )
        shadowOf(Looper.getMainLooper()).idle()
    }

    @After
    fun tearDown() {
        scope.cancel()
        player.release()
        shadowOf(Looper.getMainLooper()).idle()
        FavState.setIds(emptySet())
        AuthToken.token = ""
    }

    private fun actions(
        ensureToken: suspend (Context) -> String,
        toggle: suspend (Song, String) -> Boolean
    ) = NotificationActions(
        context = ctx,
        scope = scope,
        currentPlayer = { player },
        session = { null },
        ensureToken = ensureToken,
        toggleFavorite = toggle
    )

    @Test
    fun guest_showsLoginToastAndSkipsNetworkToggle() {
        val toggleCalls = AtomicInteger(0)
        val a = actions(
            ensureToken = { "" },
            toggle = { _, _ -> toggleCalls.incrementAndGet(); true }
        )
        a.handleFav()
        assertEquals("请先登录后再收藏", ShadowToast.getTextOfLatestToast())
        assertEquals(0, toggleCalls.get())
        assertFalse("song-1" in FavState.ids)
        // 未登录会拉起 App
        assertNotNull(shadowOf(ctx as android.app.Application).nextStartedActivity)
    }

    @Test
    fun success_updatesFavStateAndReleasesBusyFlagForNextTap() {
        val results = ArrayList<Boolean>(listOf(true, false))
        val a = actions(
            ensureToken = { "acc-token" },
            toggle = { song, _ ->
                assertEquals("song-1", song.sourceId)
                results.removeAt(0)
            }
        )
        a.handleFav()
        assertTrue("song-1" in FavState.ids)
        // 第二次点击成功执行并切回未收藏：证明 favBusy 已释放
        a.handleFav()
        assertFalse("song-1" in FavState.ids)
    }

    @Test
    fun failure_showsRetryToastKeepsStateAndReleasesBusyFlag() {
        val first = AtomicInteger(0)
        val a = actions(
            ensureToken = { "acc-token" },
            toggle = { _, _ ->
                if (first.incrementAndGet() == 1) throw RuntimeException("network-down")
                true
            }
        )
        a.handleFav()
        assertEquals("收藏失败，请稍后重试", ShadowToast.getTextOfLatestToast())
        assertFalse("song-1" in FavState.ids)
        // 失败后 busy 标志也已复位，下一次重试可成功
        a.handleFav()
        assertEquals(2, first.get())
        assertTrue("song-1" in FavState.ids)
    }

    @Test
    fun doubleTapWhileInFlight_isDebouncedByBusyFlag() {
        val calls = AtomicInteger(0)
        val gate = CompletableDeferred<Boolean>()
        val a = actions(
            ensureToken = { "acc-token" },
            toggle = { _, _ -> calls.incrementAndGet(); gate.await() }
        )
        a.handleFav() // 在 gate.await 挂起，favBusy 仍为 true
        a.handleFav() // 第二次点击被 busy 拦截
        assertEquals(1, calls.get())
        gate.complete(true)
        assertTrue("song-1" in FavState.ids)
        a.handleFav() // 已完成，busy 释放，可再次触发
        assertEquals(2, calls.get())
        gate.complete(true)
    }
}
