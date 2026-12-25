package com.cyk666.vibemusic

// 我的页纯函数（2026-12-25 从 MineScreen.kt 抽出，控制屏文件体量）。

fun avatarInitial(name: String): String {
    for (ch in name.trim()) {
        if (ch.isLetterOrDigit()) return ch.uppercaseChar().toString()
    }
    return "♪"
}

fun shouldShowMineBg(bgImage: String): Boolean = bgImage.isNotBlank()
