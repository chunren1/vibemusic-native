package com.cyk666.vibemusic

// 空态插画（2026-12-25）：只用 Canvas 画的黑胶 + 声波线稿，零图片资源、零新依赖。
// 配色取主题 accent/muted，随四套主题自动变色；克制不抢戏。

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun EmptyStateArt(modifier: Modifier = Modifier, size: Dp = 88.dp) {
    val accent = UiAccent
    val muted = UiMuted
    Canvas(modifier = modifier.size(size)) {
        val c = center
        val r = this.size.minDimension / 2f
        // 底部柔光
        drawCircle(
            brush = Brush.radialGradient(
                listOf(accent.copy(alpha = 0.16f), Color.Transparent),
                center = c,
                radius = r
            ),
            radius = r,
            center = c
        )
        // 黑胶唱片纹路
        listOf(0.86f, 0.70f, 0.54f, 0.38f).forEach { f ->
            drawCircle(
                color = muted.copy(alpha = 0.35f),
                radius = r * f,
                center = c,
                style = Stroke(width = 1.2.dp.toPx())
            )
        }
        drawCircle(color = accent.copy(alpha = 0.85f), radius = r * 0.14f, center = c)
        // 横向声波：两侧短柱，中间高，带圆头
        val bars = listOf(0.18f, 0.34f, 0.52f, 0.34f, 0.18f)
        val gap = 9.dp.toPx()
        val barW = 3.dp.toPx()
        val startX = c.x - (bars.size - 1) * gap / 2f
        bars.forEachIndexed { i, h ->
            val half = r * h
            drawLine(
                color = accent.copy(alpha = 0.55f + 0.08f * i),
                start = Offset(startX + i * gap, c.y - half),
                end = Offset(startX + i * gap, c.y + half),
                strokeWidth = barW,
                cap = StrokeCap.Round
            )
        }
        // 右上角小星芒
        val star = Path().apply {
            val cx = c.x + r * 0.62f
            val cy = c.y - r * 0.62f
            val s = r * 0.14f
            moveTo(cx, cy - s)
            quadraticTo(cx, cy, cx + s, cy)
            quadraticTo(cx, cy, cx, cy + s)
            quadraticTo(cx, cy, cx - s, cy)
            quadraticTo(cx, cy, cx, cy - s)
            close()
        }
        drawPath(star, accent.copy(alpha = 0.9f))
    }
}
