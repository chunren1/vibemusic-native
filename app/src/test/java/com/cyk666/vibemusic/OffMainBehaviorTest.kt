package com.cyk666.vibemusic

import android.os.Looper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class OffMainBehaviorTest {

    @Test
    fun offMain_runsBlockOnBackgroundAndResumesOnCallerMainThread() = runBlocking {
        val caller = Thread.currentThread()
        assertEquals(Looper.getMainLooper().thread, caller)
        val pair = offMain { Looper.myLooper() to Thread.currentThread() }
        assertNull(pair.first)
        assertNotSame(caller, pair.second)
        assertEquals(caller, Thread.currentThread())
    }

    @Test
    fun offMain_rethrowsExceptionAndCancellationWithoutStallingCaller() = runBlocking {
        val caller = Thread.currentThread()
        try {
            offMain { throw IllegalArgumentException("bad-json") }
            fail("expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertEquals("bad-json", e.message)
        }
        assertEquals(caller, Thread.currentThread())

        val slow = async { offMain { delay(30_000); 1 } }
        withTimeout(2_000) {
            slow.cancelAndJoin()
        }
        assertTrue(slow.isCancelled)

        try {
            offMain { throw CancellationException("explicit") }
            fail("expected CancellationException")
        } catch (_: CancellationException) {
            // 取消异常必须原样透传
        }
        assertEquals(caller, Thread.currentThread())
    }

    @Test
    fun readHotspotDecoded_decodesOffMainAndPreservesCacheHitSemantics() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        HotspotStore.clear(ctx)
        try {
            HotspotStore.write(ctx, "guess", "raw-payload")
            val caller = Thread.currentThread()
            val res = readHotspotDecoded(ctx, "guess") { payload ->
                assertEquals("raw-payload", payload)
                Thread.currentThread()
            }
            assertNotNull(res)
            assertTrue(res!!.first > 0L)
            assertNotSame(caller, res.second)
            assertEquals(caller, Thread.currentThread())

            // 缓存文件存在但内容解码失败：仍算缓存命中（second=null），供调用方置 dailySettled 等标记。
            val nullDecoded = readHotspotDecoded<String>(ctx, "guess") { null }
            assertNotNull(nullDecoded)
            assertNull(nullDecoded!!.second)

            // 未写入的 key：返回 null（缓存未命中），且不执行 decode。
            var decodeCalled = false
            val miss = readHotspotDecoded(ctx, "hot") { decodeCalled = true; "x" }
            assertNull(miss)
            assertTrue(!decodeCalled)
        } finally {
            HotspotStore.clear(ctx)
        }
        Unit
    }
}
