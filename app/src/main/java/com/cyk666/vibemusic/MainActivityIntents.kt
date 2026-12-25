package com.cyk666.vibemusic

// Activity intent 入口（2026-12-25 从 MainActivity.kt 抽出，控制主文件体量）。
// 外部音频 intent → 一次性交接给 Compose；通知栏「词」extra → 消费并回调打开歌词。

import android.content.Intent

/** 通知栏「词」/未登录点♡ 拉起 App 时的 extra：直接打开播放页歌词视图。 */
const val EXTRA_OPEN_LYRICS = "open_lyrics"

internal fun handleLocalAudioIntent(intent: Intent?) {
    val uris = LocalAudioIntent.urisFrom(intent)
    if (uris.isNotEmpty()) LocalAudioIntent.submit(uris)
}

internal fun handleLyricsIntent(intent: Intent?, onOpenLyrics: () -> Unit) {
    if (intent?.getBooleanExtra(EXTRA_OPEN_LYRICS, false) == true) {
        try {
            intent.removeExtra(EXTRA_OPEN_LYRICS)
        } catch (_: Exception) {
        }
        onOpenLyrics()
    }
}
