package com.cyk666.vibemusic

// 旋转黑胶封面（2026-12-25 从 PlayerFx.kt 抽出并升级质感）：
// 在原旋转逻辑不变的前提下，叠加黑胶同心纹路、暖金高光弧与描边环。

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest

/**
 * Rotating vinyl cover. The infinite clock is created UNCONDITIONALLY so a
 * play-state flap or a Crossfade branch switch can never dispose it mid-spin
 * (the 1.0.23 regression: the clock lived inside `if (isPlaying)` and its
 * SideEffect mirror starved, freezing the cover). Only the ANGLE is gated:
 * the live clock value is read during composition solely while
 * [vinylShouldSpin] holds, so the parent never recomposes per frame and a
 * paused cover costs no recomposition. Pause folds the current visual angle
 * into [baseAngle] (freeze, no snap); resume re-anchors the clock to that
 * base (continue, no jump); a new [spinKey] resets everything per song.
 */
@Composable
fun VinylCover(
    coverUrl: String?,
    isPlaying: Boolean,
    spinKey: Any?,
    scale: Float = 1f,
    cornerDp: Dp = 160.dp,
    fraction: Float = 0.72f,
    modifier: Modifier = Modifier
) {
    val running = vinylShouldSpin(isPlaying, spinKey != null)
    val spinTransition = rememberInfiniteTransition(label = "vinylSpin")
    val spinState = spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(VINYL_ROTATION_MS.toInt(), easing = LinearEasing)
        ),
        label = "vinylAngle"
    )
    var baseAngle by remember(spinKey) { mutableFloatStateOf(0f) }
    var anchorSpin by remember(spinKey) { mutableFloatStateOf(0f) }
    var wasRunning by remember(spinKey) { mutableStateOf(false) }
    val angle: Float = if (running) {
        val spin by spinState
        if (!wasRunning) {
            anchorSpin = spin
        }
        SideEffect { wasRunning = true }
        vinylSpinAngle(baseAngle, spin, anchorSpin)
    } else {
        SideEffect {
            if (wasRunning) {
                baseAngle = vinylSpinAngle(baseAngle, spinState.value, anchorSpin)
                wasRunning = false
            }
        }
        baseAngle
    }
    val ctx = LocalContext.current
    val discShape = RoundedCornerShape(cornerDp)
    val discModifier = modifier
        .fillMaxWidth(fraction)
        .aspectRatio(1f)
        .graphicsLayer {
            rotationZ = angle
            scaleX = scale
            scaleY = scale
        }
        .shadow(16.dp, discShape)
        .clip(discShape)
    val accent = UiAccent
    val ink = InkOnDark
    Box(modifier = discModifier) {
        if (coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = R.drawable.cover_default,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        } else {
            val request = remember(coverUrl, ctx) {
                ImageRequest.Builder(ctx)
                    .data(coverModelOrDefault(coverUrl))
                    .size(VINYL_COVER_REQ_PX)
                    .crossfade(true)
                    .error(R.drawable.cover_default)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
        // 黑胶质感层：同心纹路 + 金色高光弧 + 边缘环（不拦截手势）。
        Canvas(modifier = Modifier.matchParentSize()) {
            val c = center
            val r = size.minDimension / 2f
            listOf(0.94f, 0.86f, 0.78f).forEach { f ->
                drawCircle(
                    color = ink.copy(alpha = 0.07f),
                    radius = r * f,
                    center = c,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            drawArc(
                color = accent.copy(alpha = 0.26f),
                startAngle = -70f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(c.x - r * 0.90f, c.y - r * 0.90f),
                size = androidx.compose.ui.geometry.Size(r * 1.80f, r * 1.80f),
                style = Stroke(width = 5.dp.toPx())
            )
            drawCircle(
                color = accent.copy(alpha = 0.22f),
                radius = r * 0.985f,
                center = c,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
    }
}
