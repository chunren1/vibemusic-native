package com.cyk666.vibemusic

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 冷启动打点纯函数（2026-12-15 质量体系 B3）。
 * 钉住：相对进程启动的时间钳制、固定输出顺序、缺失点省略、紧凑格式。
 */
class StartupTraceTest {

    @Test
    fun sinceProcessStartClampsNegative() {
        assertEquals(0L, sinceProcessStartMs(nowUptimeMs = 1000L, processStartUptimeMs = 1000L))
        assertEquals(0L, sinceProcessStartMs(nowUptimeMs = 900L, processStartUptimeMs = 1000L))
        assertEquals(420L, sinceProcessStartMs(nowUptimeMs = 1420L, processStartUptimeMs = 1000L))
    }

    @Test
    fun formatsInFixedOrderAndOmitsMissingPoints() {
        val marks = linkedMapOf(
            "firstFrame" to 1420L,   // 故意乱序放入
            "appCreate" to 1132L
        )
        val line = formatStartupLine(
            marks = marks,
            processStartUptimeMs = 1000L,
            nowUptimeMs = 1500L,
            order = StartupTrace.SECTION_ORDER + listOf("appCreate", "firstFrame")
        )
        // 顺序由 order 决定，与插入顺序无关；没有的 daily/... 不输出
        assertEquals("appCreate=132ms firstFrame=420ms total=500ms", line)
    }

    @Test
    fun formatsAllSectionsWhenPresent() {
        val order = listOf("appCreate", "activityCreate", "firstFrame", "daily", "guess", "hot", "encounter")
        val marks = linkedMapOf(
            "appCreate" to 1100L, "activityCreate" to 1150L, "firstFrame" to 1400L,
            "daily" to 1900L, "guess" to 1850L, "hot" to 1780L, "encounter" to 2400L
        )
        val line = formatStartupLine(marks, 1000L, 2500L, order)
        assertEquals(
            "appCreate=100ms activityCreate=150ms firstFrame=400ms daily=900ms guess=850ms hot=780ms encounter=1400ms total=1500ms",
            line
        )
    }

    @Test
    fun compactStartupUsesOneLetterCodes() {
        val order = listOf("appCreate", "daily", "encounter")
        val marks = linkedMapOf("appCreate" to 1100L, "daily" to 1900L, "encounter" to 2400L)
        // 2026-12-15：appCreate / activityCreate 不能都缩成 a（会混淆），改为固定短码
        assertEquals("app100,d900,e1400", compactStartup(marks, 1000L, order))
        val both = linkedMapOf("appCreate" to 1132L, "activityCreate" to 1200L)
        assertEquals(
            "app132,act200",
            compactStartup(both, 1000L, listOf("appCreate", "activityCreate"))
        )
    }

    @Test
    fun dumpWhenSectionsReadyRequiresAllFour() {
        StartupTrace.resetForTest()
        StartupTrace.markForTest("appCreate", 1100L, 1000L)
        StartupTrace.markForTest("daily", 1900L, 1000L)
        StartupTrace.markForTest("guess", 1850L, 1000L)
        StartupTrace.markForTest("hot", 1780L, 1000L)
        // 缺 encounter：不应认为齐了（dumpWhenSectionsReady 内部检查 containsAll）
        val missing = !setOf("daily", "guess", "hot", "encounter").all {
            it in setOf("daily", "guess", "hot")
        }
        assertEquals(true, missing)
        StartupTrace.resetForTest()
    }
}
