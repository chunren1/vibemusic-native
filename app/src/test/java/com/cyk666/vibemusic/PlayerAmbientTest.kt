package com.cyk666.vibemusic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerAmbientTest {

    @Test
    fun dominantColor_emptyPixels_returnsFallback() {
        assertEquals(0xFF123456.toInt(), dominantColorFromPixels(IntArray(0), 0xFF123456.toInt()))
    }

    @Test
    fun dominantColor_saturatedPixels_recoverHue() {
        val pixels = IntArray(100) { 0xFFFF0000.toInt() }
        val c = dominantColorFromPixels(pixels, 0xFF000000.toInt())
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        assertTrue("红色应占主导，实际 r=$r g=$g b=$b", r > 200 && g < 40 && b < 40)
    }

    @Test
    fun dominantColor_saturatedBeatsGrayNoise() {
        // 一半高饱和绿，一半灰/黑：饱和像素权重更高
        val pixels = IntArray(80) { i ->
            if (i % 2 == 0) 0xFF00C853.toInt() else 0xFF202020.toInt()
        }
        val c = dominantColorFromPixels(pixels, 0xFF000000.toInt())
        val g = (c shr 8) and 0xFF
        val r = (c shr 16) and 0xFF
        assertTrue("绿色权重应高于灰噪，实际 r=$r g=$g", g > r + 20)
    }
}
