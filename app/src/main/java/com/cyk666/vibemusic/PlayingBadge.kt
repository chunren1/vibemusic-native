package com.cyk666.vibemusic

// 「正在播放」等化器角标（2026-12-04）。
//
// 起因：全 App 只有队列页高亮当前曲目，搜索结果 / 歌单详情 / 收藏 / 最近播放 /
// 首页都不标。用户刷列表时不知道哪首在放。主流音乐 App 会在列表行封面上叠一个
// 跳动的等化器角标。
//
// 为什么叠在封面上而不是行首竖条：竖条要占水平空间（360dp 屏上歌名已经很挤），
// 角标叠在封面右下角不占布局位置，任何列表都能无侵入接入。
//
// 判定逻辑是纯函数 [isRowPlaying]（VisualFx.kt，有单测）；本文件只负责画。

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp

/**
 * 正在播放角标：三根跳动的等化器柱子，叠在封面右下角。
 *
 * @param playing false 时不渲染任何东西（调用方不必自己判可见性）
 * @param size 角标整体边长；默认 22dp 适配 52–56dp 的列表封面
 */
@Composable
fun PlayingBadge(playing: Boolean, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 22.dp) {
    if (!playing) return
    val transition = rememberInfiniteTransition(label = "eqBadge")
    // 每根柱子一个独立动画，相位错开：整齐划一会像加载动画而不是「在放」。
    // 必须在 Canvas 外面读：Canvas 的 lambda 是 DrawScope，不是 Composable 上下文，
    // 在里面调 animateFloat 会编译失败。
    val phases = List(EQ_BAR_COUNT) { i ->
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = EQ_BAR_PERIOD_MS + i * 130,
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "eqBar$i"
        )
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size / 4))
            // 半透明近黑底：压在任意封面图上都能看清柱子，且不引入新的主题色
            .background(AppBg.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        val barColor = UiAccent
        Canvas(modifier = Modifier.size(size * 0.56f)) {
            val gap = this.size.width * 0.09f
            val barW = (this.size.width - gap * (EQ_BAR_COUNT - 1)) / EQ_BAR_COUNT
            if (barW <= 0f) return@Canvas
            repeat(EQ_BAR_COUNT) { i ->
                val h = this.size.height * phases[i].value
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(i * (barW + gap), this.size.height - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }
        }
    }
}
