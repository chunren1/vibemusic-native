package com.cyk666.vibemusic

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class PlayDiagAsyncTest {
    private fun context(): Context = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        context().getSharedPreferences("play_diag", Context.MODE_PRIVATE).edit().clear().commit()
        PlayDiag.resetForTest()
    }

    @Test
    fun mark_updatesMemoryImmediatelyAndFlushPersistsToSharedPreferences() {
        val ctx = context()
        PlayDiag.mark(ctx, "cold")
        // 内存立即生效（无需等异步落盘）
        assertEquals("cold", PlayDiag.lastCode(ctx))
        assertTrue(PlayDiag.lastTs(ctx) > 0L)
        assertEquals(listOf("cold"), PlayDiag.recent(ctx, 5).map { it.code })

        PlayDiag.flushForTest()
        val sp = ctx.getSharedPreferences("play_diag", Context.MODE_PRIVATE)
        assertEquals("cold", sp.getString("last_code", ""))
        assertEquals(listOf("cold"), parseDiagRing(sp.getString("ring_entries", "").orEmpty()).map { it.code })
    }

    @Test
    fun observeBurst_keepsRingMaxEntriesInMemoryAndOnFlush() {
        val ctx = context()
        val total = PlayDiag.RING_MAX + 20
        repeat(total) { PlayDiag.observe(ctx, "e${it + 1}") }

        val mem = PlayDiag.recent(ctx, 99)
        assertEquals(PlayDiag.RING_MAX, mem.size)
        assertEquals("e$total", mem.first().code)

        PlayDiag.flushForTest()
        val sp = ctx.getSharedPreferences("play_diag", Context.MODE_PRIVATE)
        val disk = parseDiagRing(sp.getString("ring_entries", "").orEmpty())
        assertEquals(PlayDiag.RING_MAX, disk.size)
        assertEquals(mem.map { it.code }, disk.reversed().map { it.code })
        // 落盘不串改主槽（observe 不动 last_code）
        assertEquals("", sp.getString("last_code", "") ?: "")
    }

    @Test
    fun newCodes_haveReadableLabels() {
        assertTrue(mapPlayDiagCode("ctrl-rej:com.example.unknown").contains("拒绝"))
        assertTrue(mapPlayDiagCode("ctrl-rej:com.example.unknown").contains("com.example.unknown"))
        assertTrue(mapPlayDiagCode("notif-fav-click").contains("通知栏"))
        assertEquals("通知栏已收藏当前歌曲", mapPlayDiagCode("notif-fav-ok:true"))
        assertEquals("通知栏已取消收藏", mapPlayDiagCode("notif-fav-ok:false"))
        assertTrue(mapPlayDiagCode("notif-fav-fail:AuthException").contains("失败"))
        assertTrue(mapPlayDiagCode("notif-fav-fail:AuthException").contains("AuthException"))
    }
}
