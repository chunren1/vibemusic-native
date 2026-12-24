package com.cyk666.vibemusic

import android.content.Context
import android.content.Intent

/**
 * 系统分享面板（后台保活入口已下线，对应系统跳转代码一并清理）。返回 null 表示成功，否则返回失败原因（调用方用
 * [diagnosableError] 拼提示 —— 原来就是带原始报错的，别降级成固定文案）。
 * 标题固定"分享歌单"—— 原实现如此，不改文案。
 */
fun shareText(context: Context, text: String, chooserTitle: String = "分享歌单"): Exception? =
    try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
        null
    } catch (e: Exception) {
        e
    }
