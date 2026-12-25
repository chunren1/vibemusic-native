package com.cyk666.vibemusic

// 播放页环境光（2026-12-25）：从当前封面采样主色，在模糊背景上叠一层随播放呼吸的
// 径向光晕（封面主色 + 主题暖金）。不引入任何第三方库，只用 Android Bitmap + Canvas。

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import coil.imageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 纯函数：从 ARGB 像素里取一个「代表性主色」（偏好有彩度、中间亮度的像素，
 * 避免把大块黑边/白字算进去）。空数组或权重为 0 时返回 [fallback]。
 */
internal fun dominantColorFromPixels(pixels: IntArray, fallback: Int): Int {
    if (pixels.isEmpty()) return fallback
    var rSum = 0.0
    var gSum = 0.0
    var bSum = 0.0
    var weightSum = 0.0
    val step = maxOf(1, pixels.size / 64)
    var i = 0
    while (i < pixels.size) {
        val c = pixels[i]
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val sat = if (max == 0) 0.0 else (max - min).toDouble() / max
        val bright = max / 255.0
        val weight = 0.05 + sat * (1.0 - kotlin.math.abs(bright - 0.55) * 1.2).coerceAtLeast(0.0)
        rSum += r * weight
        gSum += g * weight
        bSum += b * weight
        weightSum += weight
        i += step
    }
    if (weightSum <= 0.0) return fallback
    val r = (rSum / weightSum).toInt().coerceIn(0, 255)
    val g = (gSum / weightSum).toInt().coerceIn(0, 255)
    val b = (bSum / weightSum).toInt().coerceIn(0, 255)
    return -0x1000000 or (r shl 16) or (g shl 8) or b
}

/** 异步采样封面主色；没有封面/加载失败回落到主题强调色。 */
@Composable
internal fun rememberCoverTint(coverUrl: String?): Color {
    val ctx = LocalContext.current
    val fallback = UiAccent
    var tint by remember(coverUrl, fallback) { mutableStateOf(fallback) }
    LaunchedEffect(coverUrl, fallback) {
        if (coverUrl.isNullOrBlank()) {
            tint = fallback
            return@LaunchedEffect
        }
        val sampled = withContext(Dispatchers.Default) {
            runCatching {
                val req = ImageRequest.Builder(ctx)
                    .data(coverModelOrDefault(coverUrl))
                    .size(48)
                    .allowHardware(false)
                    .build()
                val result = ctx.imageLoader.execute(req)
                val bmp: Bitmap = (result.drawable as? BitmapDrawable)?.bitmap
                    ?: return@runCatching null
                val w = bmp.width
                val h = bmp.height
                if (w <= 0 || h <= 0) return@runCatching null
                val pixels = IntArray(w * h)
                bmp.getPixels(pixels, 0, w, 0, 0, w, h)
                dominantColorFromPixels(pixels, fallback.toArgb())
            }.getOrNull()
        }
        if (sampled != null && sampled != 0) tint = Color(sampled)
    }
    return tint
}

/** 播放页模糊背景上的呼吸环境光：封面主色（左上）+ 主题暖金（右下）。 */
@Composable
internal fun BoxScope.PlayerAmbientGlow(coverUrl: String?, isPlaying: Boolean) {
    val tint = rememberCoverTint(coverUrl)
    val accent = UiAccent
    val transition = rememberInfiniteTransition(label = "playerAmbient")
    val breath by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200), RepeatMode.Reverse),
        label = "breath"
    )
    val strength = if (isPlaying) breath else 0.45f
    Canvas(modifier = Modifier.matchParentSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(tint.copy(alpha = 0.42f * strength), Color.Transparent),
                center = Offset(w * 0.25f, h * 0.18f),
                radius = w * 0.95f
            ),
            size = size
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.22f * strength), Color.Transparent),
                center = Offset(w * 0.85f, h * 0.78f),
                radius = w * 0.75f
            ),
            size = size
        )
    }
}
