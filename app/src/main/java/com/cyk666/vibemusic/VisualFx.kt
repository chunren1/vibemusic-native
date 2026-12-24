package com.cyk666.vibemusic

import kotlin.math.sqrt

// Track B pure visual helpers (zero new dependencies — framework APIs only).
// Composables live in PlayerFx.kt / UiAtoms.kt; everything testable lives here
// with no Android dependency so plain JUnit covers it.

/** Spectrum bars rendered per frame (24–32 window per spec). */
const val SPECTRUM_BAR_COUNT = 28

/** Visualizer sampling cadence: ~30fps ticker (33ms loop in PlayerFx). */
const val SPECTRUM_SAMPLE_INTERVAL_MS = 33L

/**
 * Pure run predicate for the spectrum sampler: sample ONLY while actually
 * playing AND the host lifecycle is at least STARTED AND the audio session
 * is valid. Single source of truth for SpectrumVisualizer's gating — the
 * composition survives backgrounding, so isPlaying alone would keep the
 * 30fps FFT loop + Compose state writes running off-screen.
 */
fun spectrumShouldSample(isPlaying: Boolean, isForeground: Boolean, audioSessionId: Int): Boolean =
    isPlaying && isForeground && audioSessionId > 0

/** Blur radius (px) for the Player RenderEffect backdrop on API 31+. */
const val PLAYER_BACKDROP_BLUR_PX = 28f

/**
 * Coil request size (px, square) for the vinyl cover image.
 * The cover displays at ~0.72 × screen width (≈280–300dp); 560px covers
 * xhdpi densities without decoding the full (often 1000px+) source bitmap,
 * which was the main frame-time cost of the rotation.
 */
const val VINYL_COVER_REQ_PX = 560

/**
 * Coil request size (px, square) for the blurred backdrop image.
 * It renders under a 28px blur + dark scrim, so a thumbnail is
 * indistinguishable from full-res and decodes ~10× faster.
 */
const val PLAYER_BACKDROP_REQ_PX = 256

/**
 * Full vinyl rotation period (ms). 20s/rev: slow enough to read as ambient
 * motion without visible stepping on 60Hz panels.
 */
const val VINYL_ROTATION_MS = 20_000L

/**
 * Pure: vinyl angle in degrees for [elapsedMs] into a [periodMs] revolution.
 * Linear 0→360 wrap; non-positive period → 0 (never NaN); negative elapsed
 * wraps positively so pause/resume mirrors stay continuous.
 */
fun vinylAngleDeg(elapsedMs: Long, periodMs: Long = VINYL_ROTATION_MS): Float {
    if (periodMs <= 0L) return 0f
    val m = ((elapsedMs % periodMs) + periodMs) % periodMs
    return (m.toFloat() / periodMs.toFloat()) * 360f
}

/**
 * Pure run predicate for the vinyl cover: spins ONLY while actually playing
 * a track. Single source of truth for VinylCover's play-state gating —
 * pausing, empty queue, and missing track all freeze the cover.
 */
fun vinylShouldSpin(isPlaying: Boolean, hasTrack: Boolean): Boolean =
    isPlaying && hasTrack

/**
 * Pure: compose the displayed vinyl angle from a frozen base, the live
 * infinite-clock value, and the clock value captured at the last resume.
 * Positive-mod 360 so pause/resume mirrors never snap or go negative.
 */
fun vinylSpinAngle(baseDeg: Float, spinDeg: Float, anchorDeg: Float): Float {
    val v = (baseDeg + spinDeg - anchorDeg) % 360f
    return if (v < 0f) v + 360f else v
}

/** Tab-switch crossfade duration (ms). */
const val TAB_CROSSFADE_MS = 150

/** Player cover↔lyrics view crossfade duration (ms). */
const val PLAYER_VIEW_CROSSFADE_MS = 200

/**
 * 封面图加载完成的淡入时长（ms）。列表封面与播放页背景/唱片共用同一口径，
 * 避免「列表跳出来、播放页淡入」两种观感。180ms 是 Coil 默认值，
 * 比 tab 切换略长——图片解码完到显示之间需要一个可感知的过渡。
 */
const val COVER_CROSSFADE_MS = 180

// ---- 「正在播放」指示（2026-12-04）----
//
// 起因：全 App 只有队列页高亮当前曲目，搜索结果 / 歌单详情 / 收藏 / 最近播放 /
// 首页都不标。用户刷列表时不知道哪首在放。主流音乐 App 会在列表行封面上叠一个
// 跳动的等化器角标 + 强调色。
//
// 判定用纯函数 [isRowPlaying]：给一行歌曲与「当前播放键」（platform:sourceId），
// 返回是否正在播放它。键格式与 OfflineStore.playKey / PlaylistLocate 一致，
// 三处共用同一口径，不各自拼字符串。

/** 等化器角标每根柱子的跳动周期（ms）。三根错开相位，避免整齐划一像加载动画。 */
const val EQ_BAR_PERIOD_MS = 620

/** 等化器角标柱数。 */
const val EQ_BAR_COUNT = 3

/**
 * Pure: 这一行是否正在播放。
 *
 * @param rowKey 该行的播放键（platform:sourceId，用 [playKey] 生成）
 * @param currentPlayingKey 当前播放键；null/空 = 没有正在播放的曲目
 */
fun isRowPlaying(rowKey: String, currentPlayingKey: String?): Boolean =
    rowKey.isNotBlank() && !currentPlayingKey.isNullOrBlank() && rowKey == currentPlayingKey

/**
 * Pure version gate for the RenderEffect blur backdrop: API 31+ only.
 * Callers pass [Build.VERSION.SDK_INT] implicitly; tests pass explicit ints.
 * API 26–30 keeps the existing alpha+scrim path — never crash.
 */
@androidx.annotation.ChecksSdkIntAtLeast(api = android.os.Build.VERSION_CODES.S)
fun supportsRenderEffectBlur(sdkInt: Int = android.os.Build.VERSION.SDK_INT): Boolean =
    sdkInt >= android.os.Build.VERSION_CODES.S

/**
 * Pure: map a Visualizer FFT byte array to [barCount] 0..1 bar heights.
 *
 * getFft layout is (real, imag) byte pairs per bin; bin 0 is DC (skipped).
 * Magnitude per bar bin is normalized by 128 and gamma-lifted (sqrt) so quiet
 * passages stay visible. Defensive: empty/short input → all zeros, never
 * throws; outputs always clamped to 0..1; non-positive [barCount] → empty.
 */
fun mapFftToBars(fft: ByteArray, barCount: Int = SPECTRUM_BAR_COUNT): List<Float> {
    if (barCount <= 0) return emptyList()
    if (fft.size < 4) return List(barCount) { 0f }
    val bins = fft.size / 2
    val usable = (bins - 1).coerceAtLeast(1)
    return List(barCount) { i ->
        val bin = 1 + (i * usable / barCount).coerceIn(0, usable - 1)
        val re = fft[2 * bin].toInt()
        val im = fft[2 * bin + 1].toInt()
        val mag = sqrt((re * re + im * im).toDouble()) / 128.0
        sqrt(mag.coerceIn(0.0, 1.0)).toFloat().coerceIn(0f, 1f)
    }
}

/**
 * Pure: diagonal shimmer sweep offset for [progress] 0..1 across a box of
 * [widthPx]. Band travels left→right: -width at 0, +width at 1 (monotonic).
 * Callers feed it into a linearGradient start/end Offset.
 */
fun shimmerTranslateX(progress: Float, widthPx: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val w = widthPx.coerceAtLeast(0f)
    return -w + p * 2f * w
}
