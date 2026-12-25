package com.cyk666.vibemusic

// 「下一首播放」的异步插入流程（2026-12-25 从 MainActivity.kt 抽出，控制主文件体量）。
// 与 playAt 同一套门禁：离线不可播拒绝、playGen 失效保护、controller 重绑保护；
// 插入不改当前曲目、不去重（菜单手动追加保留重复条目）。

import android.content.Context
import androidx.media3.session.MediaController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun enqueuePlayNext(
    scope: CoroutineScope,
    context: Context,
    controller: MediaController,
    queue: List<Song>,
    currentIndex: Int,
    song: Song,
    isStale: () -> Boolean,
    onError: (String) -> Unit,
    onExpandTimeline: suspend () -> Unit,
    onAdded: (List<Song>) -> Unit
) {
    scope.launch {
        val placed = insertPlayNext(queue, currentIndex, song)
        val online = isNetworkAvailable(context)
        val avail = withContext(Dispatchers.IO) {
            try {
                buildOfflineAvailability(context, placed.queue)
            } catch (_: Exception) {
                OfflineAvailability()
            }
        }
        if (isStale()) return@launch
        if (!avail.isGatePlayable(song, online)) {
            onError("无网络且未缓存")
            return@launch
        }
        val item = withContext(Dispatchers.IO) {
            song.toPlayMediaItem(context, avail)
        }
        if (isStale()) return@launch
        try {
            onExpandTimeline()
            if (isStale()) return@launch
            val at = placed.index.coerceIn(0, controller.mediaItemCount)
            controller.addMediaItem(at, item)
            onAdded(placed.queue)
        } catch (e: Exception) {
            onError(diagnosableError("添加下一首失败", e))
        }
    }
}
