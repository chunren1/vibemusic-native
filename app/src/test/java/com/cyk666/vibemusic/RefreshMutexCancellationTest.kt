package com.cyk666.vibemusic

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class RefreshMutexCancellationTest {
    @Test
    fun cancellingRefresh_releasesMutexForNextRefresh() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        VibeApi.init(ctx)
        VibeApi.clearCookiesForTest()
        AuthToken.sessionEnded = false
        AuthToken.bumpSessionEpoch()
        AuthStore.save(ctx, "old-acc", "alice", "Alice", "old-ref")
        val ss = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        val arrived = CountDownLatch(1)
        val release = CountDownLatch(1)
        Thread {
            try {
                ss.accept().use { s ->
                    s.getInputStream().bufferedReader().let { r -> while (!r.readLine().isNullOrEmpty()) {} }
                    arrived.countDown()
                    release.await(15, TimeUnit.SECONDS)
                }
            } catch (_: Exception) {}
        }.apply { isDaemon = true; start() }
        val client = OkHttpClient.Builder().connectTimeout(3, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()
        try {
            val slow = async(Dispatchers.IO) { VibeApi.trySilentRefreshWith("old-acc", "http://127.0.0.1:" + ss.localPort + "/api/auth/refresh", client) }
            assertTrue(arrived.await(5, TimeUnit.SECONDS))
            slow.cancel()
            // 旧实现 suspendCoroutine 不可取消：refreshMutex 仍被占住直到 20s readTimeout。
            // 新实现应在 3s 内结束挂起并释放锁；随后在 3s 内完成下一轮刷新。
            withTimeout(3_000) { slow.join() }
            release.countDown()
            Thread.sleep(200)
            val fastSs = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
            Thread {
                try {
                    fastSs.accept().use { s ->
                        s.getInputStream().bufferedReader().let { r -> while (!r.readLine().isNullOrEmpty()) {} }
                        val body = JSONObject().put("code", 200).put("data", JSONObject().put("token", "new-acc").put("refreshToken", "new-ref")).toString().toByteArray()
                        s.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Length: " + body.size + "\r\nConnection: close\r\n\r\n").toByteArray() + body)
                        s.getOutputStream().flush()
                    }
                } catch (_: Exception) {}
            }.apply { isDaemon = true; start() }
            try {
                val outcome = withTimeout(4_000) {
                    VibeApi.trySilentRefreshWith("old-acc", "http://127.0.0.1:" + fastSs.localPort + "/api/auth/refresh", client)
                }
                assertEquals(RefreshOutcome.REFRESHED, outcome)
            } finally { fastSs.close() }
        } finally {
            release.countDown(); ss.close()
            AuthToken.sessionEnded = false
        }
    }
}