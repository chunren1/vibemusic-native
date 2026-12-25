package com.cyk666.vibemusic

// 迷你播放条（2026-12-25 从 BeautyPhase10.kt 抽出并升级）：
// 玻璃胶囊容器 + 发丝描边 + 柔光进度条（数值动画平滑，不是每 500ms 跳一格）。

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun MiniPlayerBar(
    song: Song?,
    isPlaying: Boolean,
    onTap: () -> Unit,
    onPlayPause: () -> Unit,
    positionMs: Long = 0L,
    durationMs: Long = 0L,
    onOpenQueue: () -> Unit = {}
) {
    if (song == null) return
    val progress = miniProgressFraction(positionMs, durationMs)
    val animatedProgress by animateFloatAsState(
        targetValue = progress ?: 0f,
        animationSpec = tween(500, easing = LinearEasing),
        label = "miniProgress"
    )
    val tap = rememberTapHaptic()
    val shape = RoundedCornerShape(Radius.lg)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .shadow(Elevation.raised, shape)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        AppSurfaceHigh.copy(alpha = 0.96f),
                        AppSurface.copy(alpha = 0.98f)
                    )
                )
            )
            .border(1.dp, UiOutline, shape)
            .pressFeedback()
            .clickable(onClick = onTap)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 进度条：自绘圆角细线，填充段带暖金渐变，数值变化由 animateFloatAsState 平滑。
            if (progress != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .padding(horizontal = 10.dp)
                        .clip(RoundedCornerShape(Radius.xs))
                        .background(GrayMuted.copy(alpha = 0.28f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                            .background(Brush.horizontalGradient(listOf(UiAccent, UiAccentSoft)))
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.shadow(Elevation.card, RoundedCornerShape(Radius.md))) {
                    CoverImage(
                        coverUrl = song.coverUrl,
                        size = 42.dp,
                        cornerDp = Radius.md,
                        iconSize = 20.dp
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.name.ifBlank { "(untitled)" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkOnDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = GrayMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { tap(); onPlayPause() },
                    modifier = Modifier.size(46.dp).pressFeedback(pressedScale = 0.9f)
                ) {
                    AppIcon(
                        kind = if (isPlaying) AppIconKind.PAUSE else AppIconKind.PLAY,
                        tint = UiAccent,
                        contentDescription = null
                    )
                }
                IconButton(
                    onClick = { tap(); onOpenQueue() },
                    modifier = Modifier.size(46.dp).pressFeedback()
                ) {
                    AppIcon(kind = AppIconKind.QUEUE, tint = GrayMuted)
                }
            }
        }
    }
}
