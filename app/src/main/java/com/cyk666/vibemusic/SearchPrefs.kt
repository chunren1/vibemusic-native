package com.cyk666.vibemusic

// 搜索点歌行为偏好（2026-12-25）：对齐网易云/QQ 的「双击播放单曲时…」开关。
// 默认 false = 用当前搜索结果列表替换播放队列（大厂默认）；
// true = 仅把点的那一首插到当前歌曲后面，保留原队列。

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first

object SearchPlayPrefs {

    private val KEY = booleanPreferencesKey("search_single_enqueue_only")

    suspend fun load(context: Context): Boolean = try {
        context.playbackDataStore.data.first()[KEY] ?: false
    } catch (_: Exception) {
        SilentFail.note("SearchPlayPrefs.load")
        false
    }

    suspend fun save(context: Context, singleOnly: Boolean) {
        try {
            context.playbackDataStore.edit { it[KEY] = singleOnly }
        } catch (_: Exception) {
            SilentFail.note("SearchPlayPrefs.save")
        }
    }
}

class SearchPrefsHandle(val value: Boolean, val set: (Boolean) -> Unit)

@Composable
fun rememberSearchPrefs(context: Context): SearchPrefsHandle {
    var singleOnly by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect("search-play-pref") {
        singleOnly = SearchPlayPrefs.load(context)
        loaded = true
    }
    LaunchedEffect(singleOnly, loaded) {
        if (loaded) SearchPlayPrefs.save(context, singleOnly)
    }
    return SearchPrefsHandle(singleOnly) { picked -> singleOnly = picked }
}
