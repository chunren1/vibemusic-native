package com.cyk666.vibemusic

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 底部导航升级后的冒烟：四个 tab 可渲染、点击回调正确。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppBottomBarUiTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun rendersFourTabs_andClickSelects() {
        var picked: Screen? = null
        compose.setContent {
            MaterialTheme {
                AppBottomBar(selectedTab = 0) { picked = it }
            }
        }
        compose.onNodeWithText("首页").assertExists()
        compose.onNodeWithText("搜索").assertExists()
        compose.onNodeWithText("助手").assertExists()
        compose.onNodeWithText("我的").assertExists()
        compose.onNodeWithText("搜索").performClick()
        assertEquals(Screen.Search, picked)
        compose.onNodeWithText("我的").performClick()
        assertEquals(Screen.Mine, picked)
    }
}
