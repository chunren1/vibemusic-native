package com.cyk666.vibemusic

/**
 * 收藏状态的进程内共享副本（2026-12-16 通知栏 ♡ 按钮）。
 *
 * MainActivity 拿到 favIds 后同步进来；PlaybackService 读它决定通知里的心形
 * 实心/空心。不落盘：冷启动先按未收藏显示，服务拿到登录态后拉一次 favIds 纠正。
 */
object FavState {
    @Volatile
    var ids: Set<String> = emptySet()
        private set

    fun setIds(ids: Set<String>) {
        this.ids = ids
    }

    fun clear() {
        ids = emptySet()
    }

    fun update(songId: String, faved: Boolean) {
        ids = if (faved) ids + songId else ids - songId
    }
}
