package com.cyk666.vibemusic

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class HttpClientCoreConcurrencyTest {
    @Test
    fun perHostLimitAllowsEightConcurrentConnectionsToSameHost() = runBlocking {
        assertEquals(8, HttpClientCore.dispatcher.maxRequestsPerHost)
        val server = ServerSocket(0, 64, InetAddress.getByName("127.0.0.1"))
        val activeCount = AtomicInteger(0)
        val allEightActive = CountDownLatch(8)
        val release = CountDownLatch(1)
        val acceptLoop = Thread {
            try {
                repeat(8) {
                    val sock = server.accept()
                    Thread {
                        try {
                            sock.getInputStream().bufferedReader().let { r -> while (!r.readLine().isNullOrEmpty()) {} }
                            activeCount.incrementAndGet()
                            allEightActive.countDown()
                            release.await(10, TimeUnit.SECONDS)
                            val body = "ok".toByteArray()
                            sock.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Length: " + body.size + "\r\nConnection: close\r\n\r\n").toByteArray() + body)
                            sock.getOutputStream().flush()
                        } catch (_: Exception) {
                        } finally {
                            try { sock.close() } catch (_: Exception) {}
                        }
                    }.apply { isDaemon = true; start() }
                }
            } catch (_: Exception) {}
        }.apply { isDaemon = true; start() }

        // 使用与业务共享同一 Dispatcher 的客户端：同域并发上限来自 HttpClientCore.dispatcher。
        val client = OkHttpClient.Builder().dispatcher(HttpClientCore.dispatcher).build()
        val url = "http://127.0.0.1:" + server.localPort + "/same"
        val jobs = (1..8).map {
            async(Dispatchers.IO) {
                try { client.newCall(Request.Builder().url(url).get().build()).execute().use { it.code } } catch (_: Exception) { -1 }
            }
        }
        try {
            val reached = allEightActive.await(3, TimeUnit.SECONDS)
            release.countDown()
            jobs.forEach { it.join() }
            assertTrue("期望同域同时有 8 个请求并发在途（实际峰值=${activeCount.get()}），默认 perHost=5 会卡在 5", reached)
        } finally {
            release.countDown()
            server.close()
            client.dispatcher.cancelAll()
        }
    }
}
