package com.cyk666.vibemusic

// 动效基建（2026-12-25）：全 App 统一的时长/弹簧曲线 + 可复用的按压缩放、入场揭示、触觉反馈。
//
// 放在独立文件而不是每个屏各自写 animateXxxAsState：动效参数必须像颜色/圆角一样收口成 token，
// 否则各页面手感不一致（有的 150ms 有的 400ms、有的硬切有的回弹）。

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.delay

/** 全 App 动效时长（ms）与 stagger 参数。 */
internal object Motion {
    const val FAST_MS = 120
    const val BASE_MS = 240
    const val SLOW_MS = 420
    const val STAGGER_STEP_MS = 45
    const val STAGGER_MAX_STEPS = 6
}

/** 纯函数：第 [index] 项入场延迟（ms），封顶 [Motion.STAGGER_MAX_STEPS] 步，避免长列表越往后等越久。 */
internal fun staggerDelayMs(index: Int): Int {
    if (index <= 0) return 0
    return minOf(index, Motion.STAGGER_MAX_STEPS) * Motion.STAGGER_STEP_MS
}

/** 轻弹簧：无回弹，用于页面/数值变化。 */
internal fun <T> gentleSpring(): SpringSpec<T> =
    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

/** 回弹弹簧：用于图标/按钮这类小元素的活跃反馈。 */
internal fun <T> bouncySpring(): SpringSpec<T> =
    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)

/**
 * 入场揭示：首次组合时从下方 [distanceDp] 淡入，按 [index] 错峰（stagger）。
 * [enabled] 为 false 时直接显示（测试/无动效场景）。
 *
 * 只驱动 graphicsLayer 的 alpha/translationY，不触发布局重排。
 */
@Composable
internal fun Modifier.entranceReveal(
    index: Int = 0,
    enabled: Boolean = true,
    distanceDp: Float = 10f
): Modifier {
    var revealed by remember { mutableStateOf(!enabled) }
    LaunchedEffect(enabled, index) {
        if (!enabled) {
            revealed = true
            return@LaunchedEffect
        }
        val delayMs = staggerDelayMs(index)
        if (delayMs > 0) delay(delayMs.toLong())
        revealed = true
    }
    val progress by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(Motion.SLOW_MS, easing = FastOutSlowInEasing),
        label = "entranceReveal"
    )
    return this.graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * distanceDp * density
    }
}

/**
 * 按压缩放：手指按下时轻微缩小、松手回弹。必须放在 clickable/combinedClickable 之前
 * （外层先看到 DOWN 事件），本修饰符不消费事件，不影响点击。
 */
@Composable
internal fun Modifier.pressFeedback(enabled: Boolean = true, pressedScale: Float = 0.97f): Modifier {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = bouncySpring(),
        label = "pressScale"
    )
    return this
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                pressed = true
                try {
                    waitForUpOrCancellation()
                } finally {
                    pressed = false
                }
            }
        }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
}

/** 轻触觉反馈：关键操作（切歌/播放/收藏/tab）统一一声极短触感。 */
@Composable
internal fun rememberTapHaptic(): () -> Unit {
    val haptic = LocalHapticFeedback.current
    return remember(haptic) {
        { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }
}
