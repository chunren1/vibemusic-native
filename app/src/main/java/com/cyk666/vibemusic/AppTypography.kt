package com.cyk666.vibemusic

// 排版系统（2026-12-04）。
//
// 为什么需要：全项目零 `Typography(` —— 完全吃 Material3 默认字阶（Roboto）。
// 三个实测问题：
//   ① 中文没有指定字体：系统默认，各 ROM 观感不一（Web 端反而指定了 HarmonyOS Sans /
//      PingFang SC），而中文界面里字重/字距对「专不专业」的观感影响比英文大得多。
//   ② 层级靠 `fontWeight.Bold` 硬加（9 处），字阶本身没承担层级：同一个「页面大标题」
//      在不同页面分别是 titleLarge / titleMedium / titleSmall。
//   ③ 语义混用：titleLarge 的 8 个调用点里塞了 4 种语义（页面大标题、歌单名、
//      播放页歌名、三连数字），titleSmall 也混了区块标题与多选计数。
//
// 做法：定义**语义化**字阶（PageTitle / SectionTitle / SongTitle / Artist / Meta…），
// 每个语义把「字号 + 字重 + 行高 + 字距」一次定死，调用处只写语义名。
// 改视觉只改这一个文件；新增语义必须在这里加，不许在调用处写 fontSize/fontWeight。

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 中文字体栈。
 *
 * 不打包字体文件（AGENTS.md 冻结依赖，且中文字体包动辄 5–10MB）：
 * 用系统自带的中文黑体，按「厂商定制 → 通用」的顺序回退。
 * `FontFamily.SansSerif` 是最后一档兜底，保证任何 ROM 都有字可显示。
 *
 * 注：Compose 的 FontFamily 不支持 CSS 式的多字体 fallback 列表，这里用
 * [FontFamily.Default]（各 ROM 会自行选中文黑体），仅把字重与字距统一起来。
 */
private val CjkSans = FontFamily.SansSerif

/**
 * 语义字阶。每个值都是「字号 + 行高 + 字重 + 字距」的整体，调用处不要覆盖其中任何一项。
 *
 * 档位依据实测用量聚类（不是凭空设计）：
 *   bodySmall 62 处 → [Meta]；titleMedium 23 处 → [SectionTitle]；
 *   bodyMedium 19 处 → [SongTitle]；titleLarge 8 处 → [PageTitle] / [Display]。
 */
object AppType {

    /** 页面大标题：首页「我的」、登录页标题、助手空态主张。22sp / Bold。 */
    val PageTitle = TextStyle(
        fontFamily = CjkSans,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.sp
    )

    /**
     * 展示型大数字：我的页「喜欢/最近/本地」三连计数、播放页歌名。
     * 20sp / Bold。比 [PageTitle] 略小但更紧，用于「数字/歌名」这类需要被一眼扫到的内容。
     */
    val Display = TextStyle(
        fontFamily = CjkSans,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.sp
    )

    /** 区块标题：「每日推荐」「自建歌单」「播放全部」。16sp / SemiBold。 */
    val SectionTitle = TextStyle(
        fontFamily = CjkSans,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp
    )

    /** 列表主文字：歌名、歌单名、设置项标题。15sp / Medium。 */
    val SongTitle = TextStyle(
        fontFamily = CjkSans,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.1.sp
    )

    /** 正文：对话框正文、助手气泡、输入框。14sp / Normal，行高放宽到 21sp 便于中文阅读。 */
    val Body = TextStyle(
        fontFamily = CjkSans,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.1.sp
    )

    /** 辅助文字：歌手名、副标题、说明文案。13sp / Normal。 */
    val Artist = TextStyle(
        fontFamily = CjkSans,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.1.sp
    )

    /** 最小辅助：时长、徽章、计数角标、标签。12sp / Normal。 */
    val Meta = TextStyle(
        fontFamily = CjkSans,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.2.sp
    )

    /** 强调型小标签：「全部播放」「去登录」这类可点的小字。12sp / SemiBold。 */
    val Label = TextStyle(
        fontFamily = CjkSans,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp
    )

    /** 歌词行：16sp / Medium，行高 24sp。激活行与非激活行共用同一字阶（行高恒定防抖动）。 */
    val Lyric = TextStyle(
        fontFamily = CjkSans,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp
    )
}

/**
 * Material3 的 Typography 映射：让 M3 组件（AlertDialog / Button / TextField 等）
 * 默认也吃同一套字阶，而不是 Roboto 默认值。
 *
 * 只映射本项目实际用到的档位；display* / headline* 保持 M3 默认（项目里没人用）。
 */
internal val appTypography = Typography(
    titleLarge = AppType.PageTitle,
    titleMedium = AppType.SectionTitle,
    titleSmall = AppType.SongTitle,
    bodyLarge = AppType.SongTitle,
    bodyMedium = AppType.Body,
    bodySmall = AppType.Artist,
    labelLarge = AppType.SongTitle,
    labelMedium = AppType.Label,
    labelSmall = AppType.Meta
)
