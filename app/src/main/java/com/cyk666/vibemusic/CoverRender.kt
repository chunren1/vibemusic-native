package com.cyk666.vibemusic

// 封面渲染规则（2026-12-04 从 UiAtoms.kt 的「2b. CoverImage」整块搬出，纯搬运零行为变更）。
//
// 搬出的原因：UiAtoms.kt 已经装了 12 个互不相干的概念区（shimmer / 图标 / 封面 /
// 列表行 / 菜单 / 卡片 / 对话框 / 睡眠 / 收藏 / 区块头 / toast），纯 LOC 顶在体量棘轮上。
// 而「封面 URL 归一化 + 统一渲染规则」本身是一个完整概念：2026-09-17 的封面事故
// （B站相对路径与后端 "null" 字面量直接进 Coil）就是它收的口，测试也单独钉在
// CoverUrlTest.kt —— 概念边界本来就清楚，不该和列表行/对话框挤在一个文件里。
//
// internal/public 可见性一律不变：同模块调用方无需改动。

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest

/**
 * Pure: absolute image URL for a backend path. Blank / literal "null" (the
 * backend's String.valueOf(null) legacy) → "". Relative paths (e.g. the
 * image-proxy cover for B站/酷狗 sources) get the API base prepended;
 * absolute http(s) URLs pass through unchanged (idempotent).
 */
fun absImgUrl(path: String): String {
    val t = path.trim()
    if (t.isBlank() || t == "null") return ""
    if (t.startsWith("http://") || t.startsWith("https://")) return t
    return VibeApi.BASE_URL.trimEnd('/') + (if (t.startsWith("/")) t else "/$t")
}

/**
 * Pure: Coil model for a cover URL — null when nothing loadable. Every cover
 * render point (home gate, CoverImage, player backdrop/vinyl, artworkUri)
 * funnels through this so relative proxy paths and "null" strings never
 * reach Coil raw (2026-09-17 cover incident).
 */
fun coverModel(coverUrl: String): String? = absImgUrl(coverUrl).ifBlank { null }

/**
 * Pure: Coil model with built-in default cover — blank/unloadable URL falls
 * back to the bundled default artwork instead of null, so inline AsyncImage
 * call sites never render a gray hole. Prefer this over [coverModel] for any
 * direct AsyncImage usage; [CoverImage]/[EntryRow] already route here.
 */
fun coverModelOrDefault(coverUrl: String): Any =
    absImgUrl(coverUrl).ifBlank { null } ?: R.drawable.cover_default

/**
 * Pure gate: only positively-loadable cover URLs count as "has cover".
 * Blank / "null" / non-http garbage is rejected; relative proxy paths count
 * (absImgUrl resolves them) — so the home gate never hides a playable cover.
 */
fun hasCoverUrl(coverUrl: String): Boolean = absImgUrl(coverUrl).isNotBlank()

/**
 * Shared cover atom: non-blank URL → Coil cover; blank → the bundled default
 * artwork, never an empty hole. All non-HOME cover paths go through here;
 * HOME rows stay behind the cover gate (homeVisibleSongs/homeVisiblePlaylists).
 *
 * `placeholder` + `crossfade` 与 PlayerBackdrop / VinylCover 口径统一：列表滚动时
 * 封面是「淡入」而不是「跳出来」。占位用主题表面色而非默认封面——默认封面是用户
 * 指定的个人素材，拿它当加载态会在每一行都闪一下。
 */
@Composable
fun CoverImage(
    coverUrl: String,
    size: Dp,
    cornerDp: Dp = 12.dp,
    iconSize: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    var failed by remember(coverUrl) { mutableStateOf(false) }
    val ctx = LocalContext.current
    val request = remember(coverUrl, failed, ctx) {
        ImageRequest.Builder(ctx)
            .data(if (failed) R.drawable.cover_default else coverModelOrDefault(coverUrl))
            .crossfade(COVER_CROSSFADE_MS)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        placeholder = ColorPainter(UiSurface),
        // 用 onError 而非 onState：带 placeholder 的那个 AsyncImage 重载没有 onState 参数
        // （它拆成了 onLoading/onSuccess/onError），两个重载互斥。
        onError = { failed = true },
        modifier = modifier.size(size).clip(RoundedCornerShape(cornerDp))
    )
}
