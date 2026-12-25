package com.cyk666.vibemusic

// 搜索框配色（2026-12-25）：让 OutlinedTextField 吃主题 token 而不是 M3 默认紫边，
// 聚焦时描边变暖金、容器抬亮到 surfaceHigh。

import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable

@Composable
internal fun searchFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = UiAccent,
    unfocusedBorderColor = UiOutline,
    focusedContainerColor = AppSurfaceHigh,
    unfocusedContainerColor = UiSurface,
    cursorColor = UiAccent,
    focusedTextColor = UiInk,
    unfocusedTextColor = UiInk,
    focusedPlaceholderColor = UiMuted,
    unfocusedPlaceholderColor = UiMuted,
    focusedLeadingIconColor = UiAccent,
    unfocusedLeadingIconColor = UiMuted,
    focusedTrailingIconColor = UiMuted,
    unfocusedTrailingIconColor = UiMuted
)
