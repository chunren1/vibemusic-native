package com.cyk666.vibemusic

// 播放行为设置区（2026-12-25）：对齐网易云/QQ 的「点歌时仅添加单曲」开关。
// 默认关闭 = 搜索结果点歌用当前结果列表替换播放队列（网易云/QQ/Spotify 的默认行为）。

import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable

@Composable
internal fun PlaySettingSection(
    searchSingleOnly: Boolean,
    onToggle: (Boolean) -> Unit
) {
    SettingsSectionTitle("播放")
    MineSectionCard {
        SettingsRowShell(
            title = "点歌仅插播单曲",
            subtitle = if (searchSingleOnly) {
                "搜索结果点歌只插到当前歌曲后，保留原队列"
            } else {
                "搜索结果点歌用当前结果列表替换播放队列"
            },
            showChevron = false,
            trailing = {
                Switch(checked = searchSingleOnly, onCheckedChange = onToggle)
            },
            onClick = { onToggle(!searchSingleOnly) }
        )
    }
}
