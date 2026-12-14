package com.cyk666.vibemusic

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 首页「偶遇心动单曲」的启动加载门。
 *
 * 2026-12-15 用户实测：每次打开首页偶遇区块都空，只有下拉刷新才出现。
 * 根因是缓存新鲜时 SWR 不发请求 → daily/guess 的 settled 一直 false →
 * 依赖它们的启动加载永远不触发。这里把门钉死：**缓存落地也算 settled**。
 */
class EncounterBootGateTest {

    @Test
    fun loadsWhenBothSettledAndEmpty() {
        assertTrue(shouldLoadEncounter(hasSongs = false, loading = false, dailySettled = true, guessSettled = true))
    }

    @Test
    fun waitsForBothSections() {
        assertFalse(shouldLoadEncounter(false, false, dailySettled = true, guessSettled = false))
        assertFalse(shouldLoadEncounter(false, false, dailySettled = false, guessSettled = true))
        assertFalse(shouldLoadEncounter(false, false, dailySettled = false, guessSettled = false))
    }

    @Test
    fun skipsWhenAlreadyLoadedOrLoading() {
        assertFalse(shouldLoadEncounter(hasSongs = true, loading = false, dailySettled = true, guessSettled = true))
        assertFalse(shouldLoadEncounter(hasSongs = false, loading = true, dailySettled = true, guessSettled = true))
    }
}
