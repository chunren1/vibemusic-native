package com.cyk666.vibemusic

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/**
 * 主题枚举的解析与稳定性。
 *
 * <p>持久化存的是 name，解析必须对未知值兜底——旧版本写进去的键名、
 * 或以后删掉某个主题，都不能让应用起不来。</p>
 */
class AppThemeTest {

    @Test
    fun parse_knownNames() {
        assertEquals(AppTheme.OBSIDIAN, AppTheme.parse("OBSIDIAN"))
        assertEquals(AppTheme.OLED, AppTheme.parse("OLED"))
        assertEquals(AppTheme.WARM_GRAY, AppTheme.parse("WARM_GRAY"))
        assertEquals(AppTheme.PAPER, AppTheme.parse("PAPER"))
    }

    @Test
    fun parse_unknownFallsBackToObsidian() {
        assertEquals(AppTheme.OBSIDIAN, AppTheme.parse(null))
        assertEquals(AppTheme.OBSIDIAN, AppTheme.parse(""))
        assertEquals(AppTheme.OBSIDIAN, AppTheme.parse("SOME_REMOVED_THEME"))
    }

    @Test
    fun themes_areDistinct() {
        assertEquals(4, AppTheme.entries.size)
        assertEquals(4, AppTheme.entries.map { it.label }.toSet().size)
        assertNotEquals(AppTheme.OBSIDIAN.bg, AppTheme.OLED.bg)
        assertNotEquals(AppTheme.OBSIDIAN.bg, AppTheme.WARM_GRAY.bg)
        assertNotEquals(AppTheme.OBSIDIAN.bg, AppTheme.PAPER.bg)
        assertTrue(AppTheme.PAPER.isLight)
        assertEquals(3, AppTheme.entries.count { !it.isLight })
    }

    @Test
    fun themes_haveReadableContrast() {
        for (t in AppTheme.entries) {
            assertTrue(t.label + " 正文对比度不足", contrast(t.ink, t.bg) >= 7.0)
            assertTrue(t.label + " 次要文字对比度不足", contrast(t.muted, t.bg) >= 4.5)
            assertTrue(t.label + " 强调色文字对比度不足", contrast(t.accent, t.bg) >= 4.0)
            // 强调色实底上的前景（onPrimary = bg）必须可读
            assertTrue(t.label + " 强调色按钮前景对比度不足", contrast(t.bg, t.accent) >= 4.5)
        }
    }

    private fun lum(hex: Int): Double {
        fun ch(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * ch((hex shr 16) and 0xFF) +
            0.7152 * ch((hex shr 8) and 0xFF) +
            0.0722 * ch(hex and 0xFF)
    }

    private fun toRgb(c: Color): Int {
        val r = (c.red * 255f + 0.5f).toInt()
        val g = (c.green * 255f + 0.5f).toInt()
        val b = (c.blue * 255f + 0.5f).toInt()
        return (r shl 16) or (g shl 8) or b
    }

    private fun contrast(a: Color, b: Color): Double {
        val la = lum(toRgb(a))
        val lb = lum(toRgb(b))
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }
}
