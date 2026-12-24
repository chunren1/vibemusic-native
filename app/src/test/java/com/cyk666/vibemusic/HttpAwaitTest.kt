package com.cyk666.vibemusic

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class HttpAwaitTest {
    @Test
    fun awaitBody_readsResponseBody() = runBlocking {
        val ss = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        Thread {
            try {
                ss.accept().use { s ->
                    s.getInputStream().bufferedReader().let { r -> while (!r.readLine().isNullOrEmpty()) {} }
                    val bytes = "hello-body".toByteArray()
                    val out = s.getOutputStream()
                    out.write(("HTTP/1.1 200 OK\r\nContent-Length: " + bytes.size + "\r\nConnection: close\r\n\r\n").toByteArray())
                    out.write(bytes); out.flush()
                }
            } catch (_: Exception) {}
        }.apply { isDaemon = true; start() }
        try {
            val body = OkHttpClient().newCall(Request.Builder().url("http://127.0.0.1:" + ss.localPort + "/t").get().build()).awaitBody { res -> res.body?.string().orEmpty() }
            assertEquals("hello-body", body)
        } finally { ss.close() }
    }

    @Test
    fun cancellingCoroutine_cancelsUnderlyingHttpCall() {
        val ss = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        val arrived = CountDownLatch(1)
        val release = CountDownLatch(1)
        Thread {
            try {
                ss.accept().use { s ->
                    s.getInputStream().bufferedReader().let { r -> while (!r.readLine().isNullOrEmpty()) {} }
                    arrived.countDown()
                    release.await(10, TimeUnit.SECONDS)
                }
            } catch (_: Exception) {}
        }.apply { isDaemon = true; start() }
        val canceled = CountDownLatch(1)
        val client = OkHttpClient.Builder().eventListener(object : EventListener() {
            override fun canceled(call: okhttp3.Call) { canceled.countDown() }
        }).connectTimeout(3, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()
        val call = client.newCall(Request.Builder().url("http://127.0.0.1:" + ss.localPort + "/slow").get().build())
        val job = CoroutineScope(Dispatchers.IO).async { call.awaitBody { it.code } }
        try {
            assertTrue("server should receive request", arrived.await(5, TimeUnit.SECONDS))
            job.cancel()
            assertTrue("underlying OkHttp call must be canceled", canceled.await(3, TimeUnit.SECONDS))
        } finally {
            release.countDown(); ss.close()
        }
    }
}