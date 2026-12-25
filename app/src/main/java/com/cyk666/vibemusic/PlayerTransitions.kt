package com.cyk666.vibemusic

// 页面/播放页视图转场（2026-12-25）：把转场规格收成两个 composable，
// 调用方只替换一个函数名即可获得带缩放/位移的 AnimatedContent 过渡。

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable

/** 播放页「封面 ⇄ 歌词」转场：新视图放大淡入并轻微上移，旧视图缩小淡出。 */
@Composable
internal fun PlayerViewSwitch(target: PlayerView, content: @Composable (PlayerView) -> Unit) {
    AnimatedContent(
        targetState = target,
        transitionSpec = {
            (fadeIn(tween(280)) + scaleIn(initialScale = 0.94f, animationSpec = tween(340)) +
                slideInVertically(tween(340)) { it / 14 })
                .togetherWith(
                    fadeOut(tween(140)) + scaleOut(targetScale = 1.03f, animationSpec = tween(200)) +
                        slideOutVertically(tween(200)) { -it / 18 }
                )
        },
        label = "playerView"
    ) { v -> content(v) }
}

/** 底部 tab 切换转场：快速淡入淡出（原 150ms Crossfade 的平滑版本）。 */
@Composable
internal fun ScreenSwitch(target: Screen, content: @Composable (Screen) -> Unit) {
    AnimatedContent(
        targetState = target,
        transitionSpec = { fadeIn(tween(Motion.BASE_MS)) togetherWith fadeOut(tween(Motion.FAST_MS + 20)) },
        label = "tabSwitch"
    ) { s -> content(s) }
}
