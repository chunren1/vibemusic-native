package com.cyk666.vibemusic

import org.junit.Assert.assertEquals
import org.junit.Test

/** 通知栏 ♡ 用到的收藏共享态（2026-12-16）。 */
class FavStateTest {

    @Test
    fun setAndUpdateReflectLatestState() {
        FavState.clear()
        FavState.setIds(setOf("a", "b"))
        assertEquals(setOf("a", "b"), FavState.ids)

        FavState.update("c", true)
        assertEquals(setOf("a", "b", "c"), FavState.ids)

        FavState.update("a", false)
        assertEquals(setOf("b", "c"), FavState.ids)

        FavState.clear()
        assertEquals(emptySet<String>(), FavState.ids)
    }
}
