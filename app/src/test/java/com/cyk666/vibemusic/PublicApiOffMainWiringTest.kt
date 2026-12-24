package com.cyk666.vibemusic

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 线程纪律守卫：返回解析数据的公共 suspend 接口必须把「取数 + 解析」整体包进 offMain，
 * 调用方在主线程（LaunchedEffect / rememberCoroutineScope）调用时才不会在恢复后于主线程解析 JSON。
 */
class PublicApiOffMainWiringTest {
    private fun sourceFile(rel: String): File {
        val a = File("src/main/java/$rel")
        if (a.isFile) return a
        val b = File("app/src/main/java/$rel")
        check(b.isFile) { "找不到源码文件: $rel（cwd=${System.getProperty("user.dir")}）" }
        return b
    }

    /** 把注释与字符串字面量替换为空格（保留换行与索引），避免括号/花括号计数被干扰。 */
    private fun maskNonCode(src: String): String {
        val out = src.toCharArray()
        var i = 0
        var state = 0 // 0 code, 1 line comment, 2 block comment, 3 string, 4 raw string
        while (i < src.length) {
            when (state) {
                0 -> when {
                    src.startsWith("//", i) -> { state = 1; out[i] = ' '; out[i + 1] = ' '; i += 2; continue }
                    src.startsWith("/*", i) -> { state = 2; out[i] = ' '; out[i + 1] = ' '; i += 2; continue }
                    src.startsWith("\"\"\"", i) -> { state = 4; repeat(3) { out[i + it] = ' ' }; i += 3; continue }
                    src[i] == '"' -> { state = 3; out[i] = ' '; i++; continue }
                    else -> i++
                }
                1 -> {
                    if (src[i] == '\n') state = 0 else out[i] = ' '
                    i++
                }
                2 -> {
                    if (src.startsWith("*/", i)) { out[i] = ' '; out[i + 1] = ' '; i += 2; state = 0 } else {
                        if (src[i] != '\n') out[i] = ' '
                        i++
                    }
                }
                3 -> {
                    out[i] = ' '
                    if (src[i] == '\\' && i + 1 < src.length) { out[i + 1] = ' '; i += 2 } else {
                        if (src[i] == '"') state = 0
                        i++
                    }
                }
                else -> {
                    if (src.startsWith("\"\"\"", i)) { repeat(3) { out[i + it] = ' ' }; i += 3; state = 0 } else {
                        if (src[i] != '\n') out[i] = ' '
                        i++
                    }
                }
            }
        }
        return String(out)
    }

    private fun assertOffMainWrapped(rel: String, names: List<String>) {
        val masked = maskNonCode(sourceFile(rel).readText())
        for (name in names) {
            val m = Regex("""fun\s+(?:[\w.]+\.)?$name\s*\(""").find(masked)
            assertTrue("$rel 中找不到 $name", m != null)
            var i = m!!.range.last // 指向参数列表左括号
            var depth = 0
            while (i < masked.length) {
                when (masked[i]) {
                    '(' -> depth++
                    ')' -> { depth--; if (depth == 0) break }
                }
                i++
            }
            val after = masked.substring(i + 1, minOf(masked.length, i + 200)).trimStart()
            val ok = Regex("""^(:[^={]+)?(=\s*offMain\s*\{|\{\s*offMain\s*\{)""").containsMatchIn(after)
            assertTrue(
                "$rel#$name 应以 offMain 包裹「取数+解析」（当前开头: ${after.take(40)}）",
                ok
            )
        }
    }

    @Test
    fun vibeApiPublicSuspendApis_parseInsideOffMain() {
        assertOffMainWrapped(
            "com/cyk666/vibemusic/VibeApi.kt",
            listOf(
                "search", "hotwords", "me", "myPlaylists", "lyric", "playlistSongs",
                "createPlaylist", "deletePlaylist", "deletePlaylists", "updatePlaylist",
                "reorderPlaylists", "addSongToPlaylist", "removeSongFromPlaylist",
                "importPlaylist", "personalized", "randomSongs", "encounter",
                "recommendPlaylists", "recommendDetailSongs", "fetchRegisterConfig",
                "changePassword", "updateProfile", "toggleFavorite", "favIds", "favList",
                "removeFavBatch", "history", "removeHistory", "pullSearchHistory",
                "pushSearchHistory", "clearSearchHistory"
            )
        )
    }

    @Test
    fun assistantAndExtensionApis_parseInsideOffMain() {
        assertOffMainWrapped(
            "com/cyk666/vibemusic/AssistantApi.kt",
            listOf("assistantChat", "assistantHistory", "clearAssistantHistory")
        )
        assertOffMainWrapped("com/cyk666/vibemusic/Similar.kt", listOf("fetchSimilar"))
        assertOffMainWrapped("com/cyk666/vibemusic/Alternatives.kt", listOf("fetchAlternatives"))
    }

    @Test
    fun mainActivitySeedHotspot_usesOffMainDecodeHelper() {
        val text = sourceFile("com/cyk666/vibemusic/MainActivity.kt").readText()
        assertTrue(text.contains("readHotspotDecoded(context, key, decode)"))
    }
}
