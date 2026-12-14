package com.cyk666.vibemusic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 通知播放键"点了没反应"的真机诊断（格式化）与焦点被拒补试策略。
 *
 * 诊断设计意图：复现一次后只看设置页那一行就能定位卡在哪环——
 * 没有新记录=事件没到 App；cold=进程被清；resume-*=官方恢复钩子结果；
 * focus-blocked=音频焦点被拒；playing=真的出声。
 */
class PlayDiagTest {

    @Test
    fun emptyDiag_showsPlaceholder() {
        assertTrue(playDiagLabel("", 0L).contains("暂无记录"))
    }

    @Test
    fun diagLabel_mapsCodeAndTimestamp() {
        val label = playDiagLabel("focus-blocked", 1_700_000_000_000L)
        assertTrue(label.contains("音频焦点拒绝"))
        assertTrue(label.contains(":")) // HH:mm:ss
    }

    @Test
    fun diagCode_coldStartExplained() {
        assertEquals("服务冷启动（进程曾被杀）", mapPlayDiagCode("cold"))
    }

    @Test
    fun diagCode_resumeOkIsReadable() {
        assertEquals("已交回队列快照，等待播放", mapPlayDiagCode("resume-ok:20@3"))
    }

    @Test
    fun diagCode_resumeFailIsReadable() {
        assertEquals("队列快照交回失败", mapPlayDiagCode("resume-fail:no-snapshot"))
    }

    @Test
    fun diagCode_focusRetryIsReadable() {
        // 实际发射码带档位后缀（focus-retry-3），精确相等会漏（2026-10-19 修）
        assertEquals("焦点被拒后已自动补试", mapPlayDiagCode("focus-retry-3"))
    }

    @Test
    fun diagCode_unknownPassthrough() {
        assertEquals("whatever", mapPlayDiagCode("whatever"))
    }

    // ---- 焦点被拒补试阶梯（2026-10-10 二版）：只补"用户点了播放却被拒"，不补"播放中被打断" ----

    @Test
    fun deniedPlay_afterUserTap_startsLadder() {
        // 用户点按被拒（isRetryProbe=false）→ 开启新轮，用阶梯第 0 档
        assertEquals(0, nextFocusRetryIndex(playedBefore = false, retriesDone = 0, isRetryProbe = false))
    }

    @Test
    fun interruptionWhilePlaying_retriesOnShortLadder() {
        // 2026-12-15：播放中被语音助手抢焦点（永久 LOSS，框架不回发 GAIN）→ 允许补试，
        // 但只用前 FOCUS_RESUME_MAX_PROBES 档（3/6/12/24s），不让长打断自动抢回。
        assertEquals(0, nextFocusRetryIndex(playedBefore = true, retriesDone = 0, isRetryProbe = false))
        assertEquals(2, nextFocusRetryIndex(playedBefore = true, retriesDone = 2, isRetryProbe = true))
        assertEquals(FOCUS_RESUME_MAX_PROBES - 1,
            nextFocusRetryIndex(playedBefore = true, retriesDone = FOCUS_RESUME_MAX_PROBES - 1, isRetryProbe = true))
    }

    @Test
    fun interruptionWhilePlaying_stopsAfterShortLadder() {
        // 超过短阶梯 → -1（长视频/开会这类打断仍交给用户手动恢复）
        assertEquals(-1, nextFocusRetryIndex(playedBefore = true, retriesDone = FOCUS_RESUME_MAX_PROBES, isRetryProbe = true))
        // 短阶梯必须比"点按被拒"那套 10 分钟窗口短得多
        assertTrue(FOCUS_RESUME_MAX_PROBES < FOCUS_RETRY_DELAYS_MS.size)
    }

    @Test
    fun ladderAdvancesWithinEpisode() {
        // 补试探测被拒（isRetryProbe=true）→ 沿阶梯推进
        assertEquals(1, nextFocusRetryIndex(playedBefore = false, retriesDone = 1, isRetryProbe = true))
        assertEquals(
            FOCUS_RETRY_DELAYS_MS.lastIndex,
            nextFocusRetryIndex(playedBefore = false, retriesDone = FOCUS_RETRY_DELAYS_MS.size - 1, isRetryProbe = true)
        )
    }

    @Test
    fun ladderExhaustedWithinEpisode_returnsMinusOne() {
        assertEquals(-1, nextFocusRetryIndex(playedBefore = false, retriesDone = FOCUS_RETRY_DELAYS_MS.size, isRetryProbe = true))
    }

    @Test
    fun newUserTap_resetsMidLadder() {
        // 用户中途再点按（isRetryProbe=false）→ 无视已推进的计数，重置为新一轮 0 档
        assertEquals(0, nextFocusRetryIndex(playedBefore = false, retriesDone = 3, isRetryProbe = false))
        // 阶梯已用尽后用户再点 → 同样重开
        assertEquals(0, nextFocusRetryIndex(playedBefore = false, retriesDone = FOCUS_RETRY_DELAYS_MS.size, isRetryProbe = false))
    }

    @Test
    fun fullFailedSequence_advancesMonotonicallyToExhaustion() {
        // 钉死首版计时器缺陷（距上次拒绝 >15s 误判为新点按 → 24s 档自我清零死循环）：
        // 连续补试探测全部被拒（isRetryProbe=true）时，无论阶梯间隔多长（最长 60s），
        // 都必须严格单调推进到用尽 -1，绝不能被清零重开。
        var retries = 0
        FOCUS_RETRY_DELAYS_MS.indices.forEach { round ->
            val idx = nextFocusRetryIndex(playedBefore = false, retriesDone = retries, isRetryProbe = true)
            assertEquals("第 $round 次探测不得跳档/回卷", round, idx)
            retries = idx + 1
        }
        assertEquals(-1, nextFocusRetryIndex(playedBefore = false, retriesDone = retries, isRetryProbe = true))
    }

    @Test
    fun ladderSpansAboutTenMinutes() {
        val total = FOCUS_RETRY_DELAYS_MS.sum()
        assertTrue("阶梯总时长应 ≈10 分钟，实际 ${total}ms", total in 480_000..720_000)
    }

    // ---- 补试意愿门（2026-10-11：被打断停歌后未点按不得自动续播）----

    @Test
    fun probeGate_neverFiresWithoutUserTap() {
        // 本进程用户从未点过播放 → 禁止开火（无论多安静）
        assertFalse(shouldFireRetryProbe(userPlayMs = 0L, userPauseMs = 0L, isPlaying = false, playWhenReady = false))
    }

    @Test
    fun probeGate_userPauseAfterTapCancelsProbe() {
        // 点过播、随后按了暂停 → pending 探测作废
        assertFalse(shouldFireRetryProbe(userPlayMs = 1000L, userPauseMs = 2000L, isPlaying = false, playWhenReady = false))
        // 点过播、没按过暂停 → 放行（等对端放手的合法补试）
        assertTrue(shouldFireRetryProbe(userPlayMs = 1000L, userPauseMs = 0L, isPlaying = false, playWhenReady = false))
    }

    @Test
    fun probeGate_alreadyAudibleNeverFires() {
        // 已经在响 / 想播为 true → 不需要补试
        assertFalse(shouldFireRetryProbe(userPlayMs = 1000L, userPauseMs = 0L, isPlaying = true, playWhenReady = false))
        assertFalse(shouldFireRetryProbe(userPlayMs = 1000L, userPauseMs = 0L, isPlaying = false, playWhenReady = true))
    }

    // ---- 播放救援看门狗 ----
    // 已于 2026-10-26 整体删除（生产被 PLAY_RESCUE_ENABLED=false 永久截断，
    // 且真实根因是息屏/后台 CPU 被挂起，与"焦点等待卡死"假设不符；
    // 修复见 1ce8087 的 WAKE_LOCK + setWakeMode）。对应 4 个用例一并移除。
}
