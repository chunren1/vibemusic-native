package com.cyk666.vibemusic

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * 非致命上报限流器（时间注入、纯内存、可单测）：
 * - 同一 code 在 [perCodeCooldownMs] 内最多放行一次；
 * - 任意两次放行的全局间隔不小于 [minGlobalGapMs]，防集中爆发打爆崩溃后台。
 */
internal class SilentFailRateLimiter(
    private val perCodeCooldownMs: Long = 5 * 60_000L,
    private val minGlobalGapMs: Long = 30_000L
) {
    private val lastByCode = HashMap<String, Long>()
    private var lastGlobalMs: Long = Long.MIN_VALUE

    @Synchronized
    fun tryAcquire(code: String, nowMs: Long): Boolean {
        if (lastGlobalMs != Long.MIN_VALUE && nowMs - lastGlobalMs < minGlobalGapMs) return false
        val last = lastByCode[code]
        if (last != null && nowMs - last < perCodeCooldownMs) return false
        lastGlobalMs = nowMs
        lastByCode[code] = nowMs
        return true
    }

    @Synchronized
    fun reset() {
        lastByCode.clear()
        lastGlobalMs = Long.MIN_VALUE
    }
}

/**
 * In-memory tally of swallowed exceptions.
 *
 * This app swallows failures on purpose in many best-effort paths (cache
 * writes, cache reads, optional UI work), but until now a swallowed failure
 * left no trace at all — "it silently did nothing" was untriageable. This is
 * the cheap evidence layer for exactly those catch blocks.
 *
 * Why not [PlayDiag]: that one parses a JSON ring and writes SharedPreferences
 * on every call. Putting it inside hot catch paths would turn a swallowed
 * exception into disk I/O, i.e. the cure would be worse than the disease.
 * This keeps two in-memory structures only:
 *
 *  - a per-code counter (what failed, how often)
 *  - a bounded ring of the last [RING_MAX] codes (ordering for crash triage)
 *
 * Counts are never persisted. The value is realized in two ways once Bugly
 * is initialized (`VibeApp.initBugly`): [summary] rides on crash reports, and
 * rate-limited non-fatal reports go to Bugly on a daemon thread. Counting
 * itself never throws, never blocks on disk or network.
 */
object SilentFail {

    /** Bounded ordering buffer: enough to see a crash's immediate lead-up. */
    const val RING_MAX = 24

    /** Distinct codes kept before the counter map is considered saturated. */
    const val DISTINCT_MAX = 64

    private val counts = ConcurrentHashMap<String, AtomicInteger>()
    private val ring = ArrayDeque<String>(RING_MAX)
    private val lock = Any()

    @Volatile
    private var nonFatalReporter: ((Throwable, String) -> Unit)? = null

    private val limiter = SilentFailRateLimiter()
    private val reportExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "silent-fail-report").apply { isDaemon = true }
    }

    /** 注入非致命异常上报器（生产由 VibeApp 接 Bugly postCatchedException；测试可注入桩）。 */
    internal fun setNonFatalReporter(reporter: ((Throwable, String) -> Unit)?) {
        nonFatalReporter = reporter
    }

    /** Wall-clock ms of the most recent note; 0 when nothing was swallowed yet. */
    @Volatile
    var lastTsMs: Long = 0L
        private set

    /**
     * Record one swallowed failure. [code] should be stable and greppable,
     * e.g. `"PlaybackService.restoreQueue"` — not a free-form message.
     * 计数/环同步写内存；非致命上报经限流后投到独立守护线程，绝不阻塞或抛出到宿主路径。
     */
    fun note(code: String) = record(code, null)

    /** 带原始异常的重载：上报载荷保留 cause 链，message 带稳定 [code] 便于聚合。 */
    fun note(code: String, error: Throwable?) = record(code, error)

    private fun record(code: String, error: Throwable?) {
        if (code.isBlank()) return
        val counter = counts[code]
        when {
            counter != null -> counter.incrementAndGet()
            counts.size < DISTINCT_MAX -> counts.putIfAbsent(code, AtomicInteger(1))
            // Saturated: drop entirely rather than half-record it (a code in the
            // ring but absent from the counters would make the summary lie).
            else -> return
        }
        val now = System.currentTimeMillis()
        lastTsMs = now
        synchronized(lock) {
            if (ring.size >= RING_MAX) ring.removeFirst()
            ring.addLast(code)
        }
        val reporter = nonFatalReporter ?: return
        if (!limiter.tryAcquire(code, now)) return
        val summaryText = summary()
        val payload = IllegalStateException("SilentFail: " + code, error)
        try {
            reportExecutor.execute {
                try {
                    reporter(payload, summaryText)
                } catch (_: Exception) {
                    // 上报通道自身异常绝不反噬宿主流程
                }
            }
        } catch (_: Exception) {
            // 执行器极端拒绝场景忽略，内存计数已完成
        }
    }

    /**
     * One-line triage summary for crash reports:
     * `total=7 distinct=3 top=A x4,B x2,C x1 recent=A>B>C`.
     * Empty string when nothing has been swallowed (keeps Bugly payload clean).
     */
    fun summary(): String {
        if (counts.isEmpty()) return ""
        val total = counts.values.sumOf { it.get() }
        val top = counts.entries
            .sortedByDescending { it.value.get() }
            .take(6)
            .joinToString(",") { "${it.key} x${it.value.get()}" }
        val recent = synchronized(lock) { ring.joinToString(">") }
        return buildString {
            append("total=").append(total)
            append(" distinct=").append(counts.size)
            append(" top=").append(top)
            if (recent.isNotEmpty()) append(" recent=").append(recent)
        }
    }

    /** Test hook: clear all state (含上报器与限流状态) so cases stay independent. */
    fun resetForTest() {
        counts.clear()
        synchronized(lock) { ring.clear() }
        lastTsMs = 0L
        nonFatalReporter = null
        limiter.reset()
    }
}
