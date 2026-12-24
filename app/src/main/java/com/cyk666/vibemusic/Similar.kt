package com.cyk666.vibemusic

import java.net.URLEncoder

/**
 * 相似歌曲（2026-12-15 A1）。
 *
 * 后端 GET /api/recommend/similar：同歌手优先 + 歌名补位，排除种子自身。
 * 两个纯/薄函数：路径拼装（可单测）+ 拉取（复用 personalized 的解析器）。
 */
fun buildSimilarPath(
    name: String,
    artist: String,
    sourceId: String? = null,
    limit: Int = 12
): String {
    val enc = { s: String -> URLEncoder.encode(s, "UTF-8") }
    val parts = mutableListOf(
        "name=" + enc(name),
        "artist=" + enc(artist),
        "limit=" + limit.coerceIn(1, 30)
    )
    if (!sourceId.isNullOrBlank()) parts.add("sourceId=" + enc(sourceId))
    return "api/recommend/similar?" + parts.joinToString("&")
}

/** 拉取相似歌曲；网络/解析失败直接抛给调用方（由宿主界面展示错误）。 */
suspend fun fetchSimilar(song: Song, limit: Int = 12): List<Song> = offMain {
    val body = VibeApi.rawGet(buildSimilarPath(song.name, song.artist, song.sourceId, limit))
    parsePersonalized(body).songs
}
