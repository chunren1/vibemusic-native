package com.cyk666.vibemusic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 相似歌曲路径拼装（A1）。钉住：参数编码、limit 钳制、空 sourceId 不出现。
 */
class SimilarPathTest {

    @Test
    fun encodesSpecialCharacters() {
        val path = buildSimilarPath("七里香 (Live)", "周杰伦/费玉清", "s 1", 12)
        assertTrue(path.startsWith("api/recommend/similar?"))
        // URLEncoder 口径：空格→+，括号/斜杠按 UTF-8 百分号编码
        assertEquals(
            "api/recommend/similar?name=%E4%B8%83%E9%87%8C%E9%A6%99+%28Live%29" +
                "&artist=%E5%91%A8%E6%9D%B0%E4%BC%A6%2F%E8%B4%B9%E7%8E%89%E6%B8%85" +
                "&limit=12&sourceId=s+1",
            path
        )
    }

    @Test
    fun clampsLimitAndOmitsBlankSourceId() {
        assertTrue(buildSimilarPath("a", "b", null, 0).contains("limit=1"))
        assertTrue(buildSimilarPath("a", "b", "", 999).contains("limit=30"))
        assertFalse(buildSimilarPath("a", "b", "", 12).contains("sourceId"))
        assertFalse(buildSimilarPath("a", "b", null, 12).contains("sourceId"))
    }
}
