package com.cyk666.vibemusic

// 设置页的屏幕方向 / 版本检查行（2026-12-25 从 SettingsScreen.kt 抽出，控制屏文件体量）。

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun OrientationModeRow(
    mode: OrientationMode,
    onSelect: (OrientationMode) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "屏幕方向",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = orientationModeSubtitle(mode),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        TextButton(
            onClick = { onSelect(OrientationMode.LOCK_PORTRAIT) },
            enabled = mode != OrientationMode.LOCK_PORTRAIT
        ) {
            Text(if (mode == OrientationMode.LOCK_PORTRAIT) "✓锁定竖屏" else "锁定竖屏")
        }
        TextButton(
            onClick = { onSelect(OrientationMode.FOLLOW_SYSTEM) },
            enabled = mode != OrientationMode.FOLLOW_SYSTEM
        ) {
            Text(if (mode == OrientationMode.FOLLOW_SYSTEM) "✓跟随系统" else "跟随系统")
        }
    }
}

@Composable
fun VersionRow(
    versionLabel: String,
    checking: Boolean,
    onCheck: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = versionLabel.ifBlank { formatVersionLabel("") },
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        TextButton(onClick = onCheck, enabled = !checking) {
            if (checking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(6.dp))
            }
            Text("检查更新")
        }
    }
}
