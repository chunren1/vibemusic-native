package com.cyk666.vibemusic

import android.content.Context
import android.os.Process
import android.os.SystemClock
import android.util.Log

/**
 * 冷启动打点（2026-12-15 质量体系 B3）。
 *
 * 目标：把「冷启动多久」从感觉变成可对比的数字。只在进程内记 8 个点：
 *
 *   appCreate        VibeApp.onCreate（Application 入口）
 *   activityCreate   MainActivity.onCreate 开头
 *   contentSet       setContent 之前
 *   firstFrame       首帧绘制（decorView 第一次 onDraw）
 *   daily / guess / hot / encounter  首页四个区块首次有内容
 *
 * 输出一条 logcat：`adb logcat -s VibeStartup`
 *   VibeStartup: appCreate=132ms activityCreate=180ms firstFrame=420ms daily=900ms ...
 *
 * 纯计算部分（[sinceProcessStartMs] / [formatStartupLine]）抽成函数，单测覆盖。
 */
object StartupTrace {

    const val TAG = "VibeStartup"

    /** 首页四区块（也是输出顺序的一部分）。 */
    val SECTION_ORDER = listOf("daily", "guess", "hot", "encounter")

    private val marks = LinkedHashMap<String, Long>()
    private var processStartUptime = 0L
    private var began = false
    private var dumped = false

    private val ORDER = listOf(
        "appCreate", "activityCreate", "contentSet", "firstFrame",
        "daily", "guess", "hot", "encounter"
    )

    /** VibeApp.onCreate 调用一次：记下进程启动时刻与 appCreate。 */
    fun begin() {
        try {
            if (began) return
            began = true
            processStartUptime = try {
                Process.getStartUptimeMillis()
            } catch (_: Throwable) {
                0L
            }
            mark("appCreate")
        } catch (_: Throwable) {
        }
    }

    /** 第一次调用为准（重复调用忽略）。任何异常都吞掉：打点绝不参与启动路径。 */
    fun mark(name: String) {
        try {
            synchronized(marks) {
                if (marks.containsKey(name)) return
                marks[name] = SystemClock.uptimeMillis()
            }
        } catch (_: Throwable) {
        }
    }

    /**
     * 输出一行启动摘要（只输出一次）。失败绝不抛：打点只用于观察，
     * 不能影响启动路径。
     */
    fun dumpIfReady(context: Context, reason: String = "") {
        if (dumped) return
        dumped = true
        try {
            val snapshot = synchronized(marks) { LinkedHashMap(marks) }
            val line = formatStartupLine(
                marks = snapshot,
                processStartUptimeMs = processStartUptime,
                nowUptimeMs = SystemClock.uptimeMillis(),
                order = ORDER
            )
            Log.i(TAG, line + if (reason.isNotBlank()) " (via " + reason + ")" else "")
            PlayDiag.observe(context, "startup " + compactStartup(snapshot, processStartUptime, ORDER))
        } catch (_: Throwable) {
            // 打点永远不能影响启动路径
        }
    }

    /** 四区块都拿到内容时调用（只输出一次）。 */
    fun dumpWhenSectionsReady(context: Context) {
        if (marks.keys.containsAll(SECTION_ORDER)) dumpIfReady(context, "sections")
    }

    /** 供单测复位。 */
    internal fun resetForTest() {
        marks.clear()
        processStartUptime = 0L
        began = false
        dumped = false
    }

    /** 供单测/日志拼装。 */
    internal fun markForTest(name: String, uptimeMs: Long, processStartUptimeMs: Long) {
        if (processStartUptime == 0L) processStartUptime = processStartUptimeMs
        marks[name] = uptimeMs
    }
}

/** 相对进程启动的毫秒数；时钟异常（now < start）一律钳到 0。 */
fun sinceProcessStartMs(nowUptimeMs: Long, processStartUptimeMs: Long): Long =
    (nowUptimeMs - processStartUptimeMs).coerceAtLeast(0L)

/**
 * 纯函数：输出 "appCreate=132ms activityCreate=180ms ..."（缺的点省略，顺序固定）。
 */
fun formatStartupLine(
    marks: Map<String, Long>,
    processStartUptimeMs: Long,
    nowUptimeMs: Long,
    order: List<String>
): String {
    val sb = StringBuilder()
    for (name in order) {
        val t = marks[name] ?: continue
        if (sb.isNotEmpty()) sb.append(' ')
        sb.append(name).append('=').append(sinceProcessStartMs(t, processStartUptimeMs)).append("ms")
    }
    sb.append(" total=").append(sinceProcessStartMs(nowUptimeMs, processStartUptimeMs)).append("ms")
    return sb.toString()
}

/** 紧凑码表：appCreate 与 activityCreate 不能都缩成 a（会混淆），给固定短码。 */
val STARTUP_SHORT_CODES = mapOf(
    "appCreate" to "app",
    "activityCreate" to "act",
    "contentSet" to "cs",
    "firstFrame" to "ff",
    "daily" to "d",
    "guess" to "g",
    "hot" to "h",
    "encounter" to "e"
)

/** 环形缓冲用的紧凑版（PlayDiag 存短码，如 "app132,act200,d900"）。 */
fun compactStartup(
    marks: Map<String, Long>,
    processStartUptimeMs: Long,
    order: List<String>
): String = order.mapNotNull { n ->
    marks[n]?.let { (STARTUP_SHORT_CODES[n] ?: n.take(1)) + sinceProcessStartMs(it, processStartUptimeMs) }
}.joinToString(",")
