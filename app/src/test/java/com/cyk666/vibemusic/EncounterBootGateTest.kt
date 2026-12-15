package com.cyk666.vibemusic

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 首页「偶遇心动单曲」的并发加载规则（2026-12-15 性能改造）。
 *
 * 旧流程要等 daily / guess 都落地后才发偶遇请求 → 首屏最坏 3.5s + 1.4s ≈ 4.9s。
 * 新规则：
 * ① 进入首页立刻并发请求（排除列表用当前已知的缓存 ids）；
 * ② 首次无缓存时可能和 daily/guess 重复 → 它们回来后重叠加静默重拉。
 */
class EncounterBootGateTest {

    @Test
    fun loadsImmediatelyWhenEmpty() {
        assertTrue(shouldLoadEncounterOnEnter(hasSongs = false, loading = false))
    }

    @Test
    fun skipsWhenAlreadyHaveSongsOrLoading() {
        assertFalse(shouldLoadEncounterOnEnter(hasSongs = true, loading = false))
        assertFalse(shouldLoadEncounterOnEnter(hasSongs = false, loading = true))
    }

    @Test
    fun reloadsOnlyWhenOverlapAndIdle() {
        val enc = listOf("a", "b")
        val dup = listOf("b", "c")
        val disjoint = listOf("x", "y")
        assertTrue(shouldReloadEncounter(enc, dup, loading = false))
        assertFalse(shouldReloadEncounter(enc, disjoint, loading = false))
        assertFalse(shouldReloadEncounter(enc, dup, loading = true))
        assertFalse(shouldReloadEncounter(emptyList(), dup, loading = false))
        // 空/空白 id 不算重叠（防止把无 id 的歌当重复）
        assertFalse(shouldReloadEncounter(listOf("", "  "), listOf("", " "), loading = false))
    }
}
