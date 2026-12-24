package com.cyk666.vibemusic

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** 传输层失败（保留 IOException 类型，便于鉴权链路识别为网络失败而非凭据死亡）。 */
internal class HttpTransportException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * 可取消 OkHttp 执行器：在 OkHttp 回调线程（response.use 内）读取/解析响应，再恢复调用方。
 * - 协程取消 → call.cancel()，不遗留后台请求；
 * - call 自身被取消 → continuation 走取消，不吞成业务异常；
 * - 挂起恢复前判 isActive，避免对已完成/已取消 continuation 二次 resume。
 */
internal suspend fun <T> Call.awaitBody(transform: (Response) -> T): T =
    suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation {
            try {
                cancel()
            } catch (_: Exception) {
                // cancel 尽力而为
            }
        }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (call.isCanceled() || !cont.isActive) {
                    cont.cancel(e)
                    return
                }
                cont.resumeWithException(
                    HttpTransportException("Request failed: " + (e.message ?: e.javaClass.simpleName), e)
                )
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    response.use { res ->
                        val value = transform(res)
                        if (cont.isActive) cont.resume(value)
                    }
                } catch (e: Exception) {
                    if (!cont.isActive) return
                    if (e is CancellationException) cont.cancel(e) else cont.resumeWithException(e)
                }
            }
        })
    }