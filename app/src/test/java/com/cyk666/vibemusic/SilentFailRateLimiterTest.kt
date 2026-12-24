package com.cyk666.vibemusic

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class SilentFailRateLimiterTest {
    @After
    fun tearDown() = SilentFail.resetForTest()

    @Test
    fun limiterEnforcesGlobalGapAndPerCodeCooldown() {
        val limiter = SilentFailRateLimiter(perCodeCooldownMs = 300_000L, minGlobalGapMs = 30_000L)
        assertTrue(limiter.tryAcquire("A", 0L))
        // 全局限频窗口内：新码也被压下
        assertFalse(limiter.tryAcquire("B", 1_000L))
        assertFalse(limiter.tryAcquire("A", 2_000L))
        // 过了全局间隔但未过单码冷却：新码放行、旧码仍压
        assertFalse(limiter.tryAcquire("A", 31_000L))
        assertTrue(limiter.tryAcquire("B", 31_500L))
        // 单码冷却到期后可再次上报
        assertTrue(limiter.tryAcquire("A", 301_000L))
    }

    @Test
    fun noteReportsToInjectedReporterOnceAndKeepsSummarySynchronous() {
        SilentFail.resetForTest()
        val calls = ConcurrentLinkedQueue<Pair<Throwable, String>>()
        val firstLatch = CountDownLatch(1)
        SilentFail.setNonFatalReporter { t, s ->
            calls.add(t to s)
            firstLatch.countDown()
        }

        val cause = IllegalStateException("root-cause")
        SilentFail.note("Cache.write", cause)
        assertTrue("summary 同步可用", SilentFail.summary().contains("Cache.write"))
        assertTrue(firstLatch.await(3, TimeUnit.SECONDS))

        // 同码短时间重复 note：限流压下，不再触发第二次非致命上报
        repeat(10) { SilentFail.note("Cache.write", cause) }
        Thread.sleep(200)
        assertEquals(1, calls.size)
        val (reported, summary) = calls.first()
        assertTrue(reported.message.orEmpty().contains("Cache.write"))
        assertNotNull(reported.cause)
        assertEquals(cause, reported.cause)
        assertTrue(summary.contains("Cache.write"))
    }

    @Test
    fun throwingReporterNeverEscapesIntoCallerAndResetClearsReporter() {
        SilentFail.resetForTest()
        SilentFail.setNonFatalReporter { _, _ -> throw RuntimeException("bugly-down") }
        SilentFail.note("Cache.read")
        Thread.sleep(150)
        assertTrue(SilentFail.summary().contains("Cache.read"))

        SilentFail.resetForTest()
        // reset 后 reporter 清空，不会再触发任何上报（也不抛）
        SilentFail.note("After.reset")
        assertTrue(SilentFail.summary().contains("After.reset"))
    }
}
