package com.cyk666.vibemusic

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BeautyPhase10Test {

    @Test
    fun touchFloor_is48dp() {
        // 2026-12-04：44 → 48。Material 规范的可点击目标是 48dp；项目里 IconButton
        // 早已普遍写死 48dp，只有走这个常量的几处是 44，同屏两种尺寸容易点空。
        assertEquals(48, MIN_TOUCH_DP)
    }

    @Test
    fun gestureConstants_matchSpec() {
        assertEquals(80f, PLAYER_SWIPE_THRESHOLD_DP)
        assertEquals(300L, GESTURE_DEBOUNCE_MS)
    }

    @Test
    fun toggle_coverGoesLyrics() {
        assertEquals(PlayerView.LYRICS, togglePlayerView(PlayerView.COVER))
    }

    @Test
    fun toggle_lyricsGoesCover() {
        assertEquals(PlayerView.COVER, togglePlayerView(PlayerView.LYRICS))
    }

    @Test
    fun toggle_doubleToggleIsIdentity() {
        assertEquals(PlayerView.COVER, togglePlayerView(togglePlayerView(PlayerView.COVER)))
    }

    @Test
    fun gesture_leftSwipeIsNext() {
        assertEquals(PlayerGesture.NEXT, resolvePlayerGesture(-100f, 5f, fromCoverZone = true))
    }

    @Test
    fun gesture_rightSwipeIsPrev() {
        assertEquals(PlayerGesture.PREV, resolvePlayerGesture(100f, -5f, fromCoverZone = true))
    }

    @Test
    fun gesture_swipeDownFromCoverCloses() {
        assertEquals(PlayerGesture.CLOSE, resolvePlayerGesture(10f, 120f, fromCoverZone = true))
    }

    @Test
    fun gesture_swipeDownOutsideCoverZoneIgnored() {
        assertEquals(PlayerGesture.NONE, resolvePlayerGesture(10f, 120f, fromCoverZone = false))
    }

    @Test
    fun gesture_smallDragsIgnored() {
        assertEquals(PlayerGesture.NONE, resolvePlayerGesture(30f, 20f, fromCoverZone = true))
        assertEquals(PlayerGesture.NONE, resolvePlayerGesture(-30f, 20f, fromCoverZone = true))
        assertEquals(PlayerGesture.NONE, resolvePlayerGesture(0f, 0f, fromCoverZone = true))
    }

    @Test
    fun gesture_upwardSwipeIgnored() {
        assertEquals(PlayerGesture.NONE, resolvePlayerGesture(0f, -100f, fromCoverZone = true))
    }

    @Test
    fun gesture_diagonalTakesDominantAxis() {
        assertEquals(PlayerGesture.PREV, resolvePlayerGesture(120f, 100f, fromCoverZone = true))
        assertEquals(PlayerGesture.NEXT, resolvePlayerGesture(-120f, 100f, fromCoverZone = true))
    }

    @Test
    fun gesture_exactDiagonalIsAmbiguous() {
        assertEquals(PlayerGesture.NONE, resolvePlayerGesture(100f, 100f, fromCoverZone = true))
    }

    @Test
    fun gesture_upwardDiagonalOutsideCoverIgnored() {
        assertEquals(PlayerGesture.NONE, resolvePlayerGesture(-100f, -120f, fromCoverZone = false))
        assertEquals(PlayerGesture.NONE, resolvePlayerGesture(-100f, -120f, fromCoverZone = true))
    }

    @Test
    fun gesture_exactThresholdFires() {
        assertEquals(PlayerGesture.PREV, resolvePlayerGesture(80f, 0f, fromCoverZone = true))
        assertEquals(PlayerGesture.NEXT, resolvePlayerGesture(-80f, 0f, fromCoverZone = true))
        assertEquals(PlayerGesture.CLOSE, resolvePlayerGesture(0f, 80f, fromCoverZone = true))
    }

    @Test
    fun gesture_justUnderThresholdIgnored() {
        assertEquals(PlayerGesture.NONE, resolvePlayerGesture(79.9f, 0f, fromCoverZone = true))
        assertEquals(PlayerGesture.NONE, resolvePlayerGesture(0f, 79.9f, fromCoverZone = true))
    }

    @Test
    fun gesture_customThresholdRespected() {
        assertEquals(
            PlayerGesture.NONE,
            resolvePlayerGesture(100f, 0f, fromCoverZone = true, thresholdDp = 120f)
        )
        assertEquals(
            PlayerGesture.PREV,
            resolvePlayerGesture(100f, 0f, fromCoverZone = true, thresholdDp = 60f)
        )
    }

    @Test
    fun debounce_firstFireAlwaysPasses() {
        assertTrue(shouldFireGesture(1000L, -1L))
    }

    @Test
    fun debounce_refireInsideWindowBlocked() {
        assertFalse(shouldFireGesture(1299L, 1000L))
        assertFalse(shouldFireGesture(1000L, 1000L))
    }

    @Test
    fun debounce_refireAtWindowEdgePasses() {
        assertTrue(shouldFireGesture(1300L, 1000L))
        assertTrue(shouldFireGesture(5000L, 1000L))
    }

    @Test
    fun listState_loadingWinsOverEverything() {
        assertEquals(ListState.LOADING, selectListState(true, "boom", true))
        assertEquals(ListState.LOADING, selectListState(true, null, false))
    }

    @Test
    fun listState_errorOnlyWhenNothingToShow() {
        assertEquals(ListState.ERROR, selectListState(false, "boom", true))
        assertEquals(ListState.CONTENT, selectListState(false, "boom", false))
    }

    @Test
    fun listState_emptyAndContent() {
        assertEquals(ListState.EMPTY, selectListState(false, null, true))
        assertEquals(ListState.CONTENT, selectListState(false, null, false))
    }

    @Test
    fun settings_hasFourRowsAndNoQualityRow() {
        val rows = buildSettingsRows(
            cacheLabel = "c",
            storageLabel = "s",
            versionLabel = "v1"
        )
        assertEquals(listOf("theme", "cache", "storage", "about"), rows.map { it.id })
        assertTrue(rows.none { it.id.contains("quality") || it.title.contains("音质") })
    }

    @Test
    fun settings_themeRowShowsCurrentTheme() {
        val rows = buildSettingsRows(
            cacheLabel = "c",
            storageLabel = "s",
            versionLabel = "v1"
        )
        val theme = rows.first { it.id == "theme" }
        // 默认主题名随配色改过一次（Obsidian Bloom → 曜石·金），只钉"有名字 + 标注当前"
        assertTrue(theme.subtitle.isNotBlank())
        assertTrue(theme.subtitle.contains("当前主题"))
    }

    @Test
    fun settings_aboutRowCarriesVersion() {
        val rows = buildSettingsRows(
            cacheLabel = "c",
            storageLabel = "s",
            versionLabel = "VibeMusic 1.0.19-ai"
        )
        assertEquals("VibeMusic 1.0.19-ai", rows.first { it.id == "about" }.subtitle)
    }

    @Test
    fun storage_zeroAndNegativeClamp() {
        assertEquals("0.0 MB", formatStorageMb(0L))
        assertEquals("0.0 MB", formatStorageMb(-99L))
    }

    @Test
    fun storage_formatsMegabytes() {
        assertEquals("1.5 MB", formatStorageMb(1_572_864L))
        assertEquals("150.0 MB", formatStorageMb(150L * 1024L * 1024L))
    }

    @Test
    fun storage_totalLabelSumsBothSides() {
        assertEquals(
            "缓存 0.0 MB · 下载 0.0 MB · 共 0.0 MB",
            storageTotalLabel(0L, 0L)
        )
        val label = storageTotalLabel(1_048_576L, 2_097_152L)
        assertTrue(label.contains("缓存 1.0 MB"))
        assertTrue(label.contains("下载 2.0 MB"))
        assertTrue(label.contains("共 3.0 MB"))
    }

    @Test
    fun dirAudioBytes_sumsOnlyMp3() {
        val dir = Files.createTempDirectory("p10dl").toFile()
        try {
            File(dir, "a.mp3").writeBytes(ByteArray(10))
            File(dir, "b.mp3").writeBytes(ByteArray(25))
            File(dir, "note.txt").writeBytes(ByteArray(1000))
            File(dir, "song.meta").writeBytes(ByteArray(50))
            assertEquals(35L, dirAudioBytes(dir))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun dirAudioBytes_missingDirIsZero() {
        assertEquals(0L, dirAudioBytes(File("/nonexistent-p10-dir-xyz")))
    }

    @Test
    fun `迷你条进度_正常位置算出比例`() {
        assertEquals(0.25f, miniProgressFraction(30_000L, 120_000L)!!, 0.001f)
    }

    @Test
    fun `迷你条进度_无时长时不渲染`() {
        assertEquals(null, miniProgressFraction(30_000L, 0L))
    }

    @Test
    fun `迷你条进度_越界钳制到01`() {
        assertEquals(1f, miniProgressFraction(999_000L, 120_000L)!!, 0.001f)
        assertEquals(0f, miniProgressFraction(-5_000L, 120_000L)!!, 0.001f)
    }

    // ---- 后台保活（2026-09-18）：白名单状态 → 文案/入口 的纯决策 ----

    @Test
    fun `后台保活_已开启显示已完成态`() {
        val row = keepAliveRow(ignoring = true)
        assertEquals("后台保活", row.title)
        assertTrue(row.subtitle.contains("已开启"))
    }

    @Test
    fun `后台保活_未开启为可选项`() {
        // 2026-11-06：不再是"建议开启"的强引导——1.9.4 之后原假设已不成立，
        // 只在文案里保留"通知键没反应时可自救"的说明。
        val row = keepAliveRow(ignoring = false)
        assertTrue(row.title == "后台保活")
        assertTrue(row.subtitle.contains("可选"))
        assertTrue(row.subtitle.contains("通知栏播放键"))
    }

    @Test
    fun `白名单入口_已开启无需动作`() {
        assertTrue(batteryOptActions(ignoring = true).isEmpty())
    }

    @Test
    fun `白名单入口_未开启先申请后回退设置列表`() {
        assertEquals(
            listOf(BatteryOptAction.REQUEST_EXEMPTION, BatteryOptAction.OPEN_SETTINGS_LIST),
            batteryOptActions(ignoring = false)
        )
    }

    @Test
    fun `厂商指引_覆盖vivo三项与通知恢复提示`() {
        assertTrue(KEEP_ALIVE_VENDOR_HINT.contains("vivo"))
        assertTrue(KEEP_ALIVE_VENDOR_HINT.contains("后台高耗电"))
        assertTrue(KEEP_ALIVE_VENDOR_HINT.contains("自启动"))
        assertTrue(KEEP_ALIVE_VENDOR_HINT.contains("锁定"))
        assertTrue(KEEP_ALIVE_VENDOR_HINT.contains("通知正文"))
    }

    // ---- 被杀诊断联动提示（2026-10-10：cold 诊断 → 保活设置引导）----

    @Test
    fun `被杀提示_cold且未开白名单才显示`() {
        assertTrue(shouldShowKilledHint(playDiagCode = "cold", keepAliveIgnoring = false))
        assertEquals(false, shouldShowKilledHint(playDiagCode = "cold", keepAliveIgnoring = true))
    }

    @Test
    fun `被杀提示_cold带后缀同样显示`() {
        // 诊断码未来可能带时间戳/计数后缀（如 cold:12345），前缀匹配才稳。
        assertTrue(shouldShowKilledHint(playDiagCode = "cold:1728471234567", keepAliveIgnoring = false))
    }

    @Test
    fun `被杀提示_非cold记录不显示`() {
        assertEquals(false, shouldShowKilledHint(playDiagCode = "playing", keepAliveIgnoring = false))
        assertEquals(false, shouldShowKilledHint(playDiagCode = "", keepAliveIgnoring = false))
        assertEquals(false, shouldShowKilledHint(playDiagCode = "focus-blocked", keepAliveIgnoring = false))
        assertEquals(false, shouldShowKilledHint(playDiagCode = "resume-ok:3@0", keepAliveIgnoring = false))
    }

    @Test
    fun `被杀提示_文案点明播放键与保活`() {
        assertTrue(KILLED_HINT_TEXT.contains("播放键"))
        assertTrue(KILLED_HINT_TEXT.contains("保活"))
    }
}
