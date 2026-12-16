package com.cyk666.vibemusic

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * 收藏状态的进程内共享副本（2026-12-16 通知栏 ♡ 按钮）。
 *
 * MainActivity 拿到 favIds 后同步进来；PlaybackService 读它决定通知里的心形
 * 实心/空心。不落盘：冷启动先按未收藏显示，服务拿到登录态后拉一次 favIds 纠正。
 * 用 StateFlow 而不是裸 var：通知栏切换收藏后 Activity 侧也能实时收到（并刷新
 * 通知心形），后台线程写入也安全。
 */
object FavState {
    private val _ids = MutableStateFlow<Set<String>>(emptySet())
    val idsFlow: StateFlow<Set<String>> = _ids
    val ids: Set<String> get() = _ids.value

    fun setIds(ids: Set<String>) {
        _ids.value = ids
    }

    fun clear() {
        _ids.value = emptySet()
    }

    fun update(songId: String, faved: Boolean) {
        _ids.update { cur -> if (faved) cur + songId else cur - songId }
    }
}
