package com.cyk666.vibemusic

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * 底部导航栏（从 MainActivity.kt 抽出，2026-11-09）。
 *
 * 选中态仍是外部传进的下标：screen → tab 的映射属于导航语义，留在 Activity。
 *
 * 2026-12-25 视觉升级：Material3 NavigationBar 换成自绘玻璃胶囊栏 ——
 * 悬浮圆角容器 + 顶部发丝描边 + 渐变表面；选中项有暖金药丸底、图标 spring 弹跳
 * 与配色过渡，点击给轻触觉反馈。四项语义（首页/搜索/助手/我的）保持不变。
 */
private data class BottomTab(val screen: Screen, val label: String, val icon: AppIconKind)

@Composable
internal fun AppBottomBar(
    selectedTab: Int,
    onSelect: (Screen) -> Unit
) {
    val tap = rememberTapHaptic()
    val tabs = remember {
        listOf(
            BottomTab(Screen.Discover, "首页", AppIconKind.EXPLORE),
            BottomTab(Screen.Search, "搜索", AppIconKind.SEARCH),
            BottomTab(Screen.Assistant, "助手", AppIconKind.SPARK),
            BottomTab(Screen.Mine, "我的", AppIconKind.PERSON)
        )
    }
    val shape = RoundedCornerShape(Radius.xl)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .shadow(Elevation.floating, shape)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            AppSurfaceHigh.copy(alpha = 0.97f),
                            AppSurface.copy(alpha = 0.98f)
                        )
                    )
                )
                .border(1.dp, UiOutline, shape)
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, tab ->
                val selected = selectedTab == index
                val tint by animateColorAsState(
                    targetValue = if (selected) UiAccent else GrayMuted,
                    animationSpec = tween(Motion.BASE_MS),
                    label = "tabTint"
                )
                val pill by animateColorAsState(
                    targetValue = if (selected) UiAccent.copy(alpha = 0.16f) else Color.Transparent,
                    animationSpec = tween(Motion.BASE_MS),
                    label = "tabPill"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.12f else 1f,
                    animationSpec = bouncySpring(),
                    label = "tabIconScale"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(Radius.lg))
                        .background(pill)
                        .pressFeedback()
                        .clickable {
                            tap()
                            onSelect(tab.screen)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        AppIcon(
                            kind = tab.icon,
                            tint = tint,
                            filled = selected,
                            size = 22.dp,
                            contentDescription = null
                        )
                    }
                    Text(
                        text = tab.label,
                        style = AppType.Label,
                        color = tint
                    )
                }
            }
        }
    }
}
