package com.cyk666.vibemusic

import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import java.util.concurrent.TimeUnit

/**
 * Process-wide OkHttp plumbing.
 *
 * The app intentionally builds four clients: the authenticated API client, the
 * cookie-refresh client (must NOT carry the Bearer interceptor), the update
 * check client and the update-download fallback client. That separation is
 * deliberate and stays. What was accidental is that each builder also created
 * its own [Dispatcher] and [ConnectionPool] — four thread pools and four
 * idle-connection pools for a single-user app.
 *
 * Sharing these two objects changes no request semantics (interceptors, cookie
 * jars, timeouts and redirect policy all stay per-client) while collapsing the
 * pools to one set and letting requests to the same host reuse sockets.
 *
 * Limits: global maxRequests=64 (unchanged); maxRequestsPerHost raised 5→8 so cold-start
 * parallel sections (daily/guess/hot/encounter/covers) do not queue behind 5 sockets;
 * maxIdleConnections raised 5→8 to keep those warm sockets reusable (5 min TTL).
 */
internal object HttpClientCore {
    val dispatcher: Dispatcher = Dispatcher().apply {
        maxRequests = 64
        maxRequestsPerHost = 8
    }

    val connectionPool: ConnectionPool = ConnectionPool(8, 5, TimeUnit.MINUTES)
}
