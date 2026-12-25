package com.cyk666.vibemusic

// 播放页控件（2026-12-25 从 PlayerScreen.kt 抽出，释放体量棘轮并升级微交互）：
// 播放/切歌按钮的弹簧缩放与触觉反馈、播放键柔光晕、进度条拖动时轨道加粗与高亮。

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun HeroControls(
    isPlaying: Boolean,
    enabled: Boolean,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    heroSize: Dp = 64.dp,
    playMode: PlayMode = PlayMode.SEQUENTIAL,
    onCycleMode: () -> Unit = {},
    onOpenQueue: () -> Unit = {}
) {
    val tap = rememberTapHaptic()
    val glyphScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 1.06f,
        animationSpec = bouncySpring(),
        label = "heroGlyphScale"
    )
    val glow by animateFloatAsState(
        targetValue = if (isPlaying) 0.42f else 0.22f,
        animationSpec = tween(Motion.SLOW_MS),
        label = "heroGlow"
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = { tap(); onCycleMode() },
            enabled = enabled,
            modifier = Modifier.size(48.dp).pressFeedback().semantics {
                contentDescription = "播放模式：" + playMode.label + "，点击切换"
            }
        ) {
            AppIcon(playModeIconKind(playMode), if (enabled) InkOnDark else GrayMuted)
        }
        Spacer(Modifier.width(8.dp))
        IconButton(
            onClick = { tap(); onPrev() },
            enabled = enabled,
            modifier = Modifier.size(48.dp).pressFeedback()
        ) {
            AppIcon(AppIconKind.PREV, if (enabled) InkOnDark else GrayMuted)
        }
        Spacer(Modifier.width(8.dp))
        Box(contentAlignment = Alignment.Center) {
            // 柔光晕：金色播放键外圈的低透明度径向渐变，播放中更亮。
            Box(
                modifier = Modifier
                    .size(heroSize + 18.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(UiAccent.copy(alpha = glow), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .size(heroSize)
                    .pressFeedback(enabled = enabled, pressedScale = 0.9f)
                    .clip(CircleShape)
                    .background(if (enabled) UiAccent else GrayMuted.copy(alpha = 0.4f))
                    .clickable(enabled = enabled) { tap(); onPlayPause() },
                contentAlignment = Alignment.Center
            ) {
                // 金色实底上的前景必须用 onPrimary（近黑）：白字对 #D4A24E 只有 2.3:1。
                Box(
                    modifier = Modifier.graphicsLayer {
                        scaleX = glyphScale
                        scaleY = glyphScale
                    }
                ) {
                    AppIcon(
                        kind = if (isPlaying) AppIconKind.PAUSE else AppIconKind.PLAY,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        size = heroSize * 0.45f
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        IconButton(
            onClick = { tap(); onNext() },
            enabled = enabled,
            modifier = Modifier.size(48.dp).pressFeedback()
        ) {
            AppIcon(AppIconKind.NEXT, if (enabled) InkOnDark else GrayMuted)
        }
        Spacer(Modifier.width(8.dp))
        IconButton(
            onClick = { tap(); onOpenQueue() },
            enabled = enabled,
            modifier = Modifier.size(48.dp).pressFeedback()
        ) {
            AppIcon(AppIconKind.QUEUE, if (enabled) InkOnDark else GrayMuted)
        }
    }
}

@Composable
internal fun PlayerSeekSection(
    positionMs: Long,
    durationMs: Long,
    enabled: Boolean,
    onSeek: (Long) -> Unit
) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableLongStateOf(0L) }
    val shownMs = if (dragging) dragValue else positionMs
    val sliderMax = durationMs.coerceAtLeast(1L).toFloat()
    val trackHeight by animateDpAsState(
        targetValue = if (dragging) 7.dp else 5.dp,
        animationSpec = bouncySpring(),
        label = "seekTrackHeight"
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (dragging) 1.15f else 1f,
        animationSpec = bouncySpring(),
        label = "seekThumbScale"
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        // 5dp custom track drawn under a transparent-track Slider:
        // the value-based Slider in material3 1.3.0 has no track/thumb
        // slots (only the experimental SliderState overload does), so
        // the thick track is an overlay and the Slider itself supplies
        // the drag handling + thumb.
        val sliderValue = shownMs.coerceIn(0L, durationMs.coerceAtLeast(0L)).toFloat()
            .coerceIn(0f, sliderMax)
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(RoundedCornerShape(3.dp))
                    .background(GrayMuted.copy(alpha = 0.35f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth((sliderValue / sliderMax).coerceIn(0f, 1f))
                        .background(
                            Brush.horizontalGradient(listOf(UiAccent, UiAccentSoft))
                        )
                )
            }
            Slider(
                value = sliderValue,
                onValueChange = {
                    dragging = true
                    dragValue = it.toLong()
                },
                onValueChangeFinished = {
                    dragging = false
                    onSeek(dragValue.coerceIn(0L, durationMs.coerceAtLeast(0L)))
                },
                valueRange = 0f..sliderMax,
                enabled = enabled && durationMs > 0,
                colors = SliderDefaults.colors(
                    thumbColor = if (dragging) UiAccent else UiAccentSoft,
                    activeTrackColor = Color.Transparent,
                    inactiveTrackColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = thumbScale
                        scaleY = thumbScale
                    }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDuration((shownMs / 1000).toInt()),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.Monospace
                ),
                color = InkOnDark
            )
            Text(
                text = formatDuration((durationMs.coerceAtLeast(0L) / 1000).toInt()),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.Monospace
                ),
                color = GrayMuted
            )
        }
    }
}

@Composable
internal fun LyricOffsetRow(
    offsetMs: Long,
    onStep: (Int) -> Unit,
    onReset: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(
            onClick = { onStep(-1) },
            enabled = offsetMs > -LYRIC_OFFSET_MAX_MS,
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text("−0.1秒")
        }
        Text(
            text = "歌词校准 " + formatLyricOffset(offsetMs),
            style = MaterialTheme.typography.bodySmall,
            color = GrayMuted,
            maxLines = 1
        )
        TextButton(
            onClick = { onStep(1) },
            enabled = offsetMs < LYRIC_OFFSET_MAX_MS,
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text("+0.1秒")
        }
        if (offsetMs != 0L) {
            TextButton(
                onClick = onReset,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("复位")
            }
        }
    }
}
