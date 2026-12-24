package com.cyk666.vibemusic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/**
 * 返回引用恒定、内部调用最新 lambda 的回调：父 composable 重组时不生成新函数实例，
 * 子行（如列表项 SongRow）才能命中 Compose 的可跳过（skip）优化。
 */
@Composable
internal fun rememberStableCallback(block: () -> Unit): () -> Unit {
    val current by rememberUpdatedState(block)
    return remember { { current() } }
}
