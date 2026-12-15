package com.cyk666.vibemusic

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Phase 9: Discover tab data layer.
 *
 * Backend contracts (read-only, confirmed from controller/DTO source):
 * - GET /api/songs/banner → data [{coverUrl, playCount, name, desc}] (no id; display-only)
 * - GET /api/recommend/personalized?refresh= → data RecommendResult {songs, greeting, reason, type}
 * - GET /api/songs/random?count=8 → data [SongDTO...] {sourceId,name,artist,album,coverUrl,duration,platform}
 * - GET /api/playlists/recommend → data [{id,name,coverUrl,desc,count,source}]
 *   (controller remaps the cached {picUrl,copywriter,playCount} shape before
 *   returning — parse BOTH key variants defensively).
 *
 * Covers load directly via https URLs with Coil (direct CDN works in-app today;
 * GET /api/image-proxy?url= exists as fallback but is NOT used unless a load fails).
 * Payloads use SWR (memory + disk seed since 2026-09-17); TTLs in HotspotCache.kt.
 */

/** GET /api/recommend/personalized result (guest OK, auth-aware server-side). */
data class PersonalizedResult(
    val songs: List<Song>,
    val reason: String = "",
    val greeting: String = "",
    val type: String = ""
)

/** GET /api/playlists/recommend item (tap → import confirm, source=netease). */
data class RecommendPlaylist(
    val id: String,
    val name: String,
    val picUrl: String,
    val copywriter: String = "",
    val playCount: Long = 0L
)

/** Pure: GET /api/recommend/personalized path (refresh=true bypasses server cache). */
fun buildPersonalizedPath(refresh: Boolean): String =
    "api/recommend/personalized?refresh=$refresh"

/** Pure: GET /api/songs/random path. */
fun buildRandomPath(count: Int): String =
    "api/songs/random?count=" + count.coerceAtLeast(1)

/**
 * Pure: GET /api/recommend/encounter path（偶遇心动单曲）。
 *
 * 2026-12-04 新增。首页「偶遇心动单曲」原本与「每日推荐」共用 personalized，
 * 两个区块显示完全相同的歌。后端新增此端点：随机取歌 + 排除调用方指定的 sourceId，
 * App 把首页其他区块已展示的 sourceId 传上去。
 *
 * 排除列表为空时不带 exclude 参数（保持 URL 干净）；id 逐个 URL 编码，
 * 避免 sourceId 里的特殊字符破坏 query。
 */
fun buildEncounterPath(excludeIds: Collection<String>): String {
    val ids = excludeIds.filter { it.isNotBlank() }.distinct().take(ENCOUNTER_EXCLUDE_MAX)
    if (ids.isEmpty()) return "api/recommend/encounter"
    val encoded = ids.joinToString("&") { "exclude=" + java.net.URLEncoder.encode(it, "UTF-8") }
    return "api/recommend/encounter?$encoded"
}

/** 后端 exclude 上限 100（防被当批量拉黑接口滥用），客户端同口径截断。 */
const val ENCOUNTER_EXCLUDE_MAX = 100

/**
 * Pure cover gate: a HOME track renders only when it has a cover URL.
 * Applied ONLY to HOME rows (Daily/Encounter/Treasure + 新歌速递);
 * search/playlist pages keep their default-note placeholder path and
 * must NOT use this filter.
 */
fun hasCover(song: Song): Boolean = hasCoverUrl(song.coverUrl)

/**
 * 纯函数：进入首页时是否立刻并发请求「偶遇心动单曲」。
 *
 * <p>2026-12-15 性能改造：旧流程等 daily/guess 都"落地"才发偶遇请求，首屏最坏
 * 3.5s + 1.4s ≈ 4.9s。现在立刻并发，排除列表只用此刻已知的缓存 ids；首次无缓存
 * 可能重复，由 [shouldReloadEncounter] 在 daily/guess 回来后补一次静默重拉。</p>
 */
fun shouldLoadEncounterOnEnter(hasSongs: Boolean, loading: Boolean): Boolean =
    !hasSongs && !loading

/** 纯函数：偶遇结果与 daily/guess 有重叠（空/空白 id 不算）。 */
fun encounterOverlaps(encounterIds: Collection<String>, otherIds: Collection<String>): Boolean =
    encounterIds.any { it.isNotBlank() && it in otherIds }

/**
 * 纯函数：daily/guess 落地后是否需要静默重拉偶遇。
 * 仅在「已有偶遇结果、与其它区块重叠、当前不在请求中」时为 true。
 */
fun shouldReloadEncounter(
    encounterIds: Collection<String>,
    otherIds: Collection<String>,
    loading: Boolean
): Boolean = !loading && encounterIds.isNotEmpty() &&
    encounterIds.any { it.isNotBlank() } &&
    encounterOverlaps(encounterIds, otherIds)

/** Pure: HOME-visible tracks = cover-gated, order preserved. */
fun homeVisibleSongs(songs: List<Song>): List<Song> = songs.filter(::hasCover)

/** Pure: a HOME treasure cell renders only when it has a cover URL. */
fun hasPlaylistCover(playlist: RecommendPlaylist): Boolean = playlist.picUrl.isNotBlank()

/** Pure: HOME-visible treasure playlists = cover-gated, order preserved. */
fun homeVisiblePlaylists(playlists: List<RecommendPlaylist>): List<RecommendPlaylist> =
    playlists.filter(::hasPlaylistCover)

/**
 * Pure: after importing a treasure playlist, pick the detail page to open.
 * The freshly-imported server playlist (id not seen before) wins; when the
 * import created nothing new (already imported), fall back to a name match
 * so the tap still lands on the detail page instead of nowhere.
 */
fun selectOpenedRecommend(
    beforeIds: Set<String>,
    after: List<Playlist>,
    importName: String,
    recommendName: String
): Playlist? =
    after.firstOrNull { it.id !in beforeIds }
        ?: after.firstOrNull { it.name == importName && importName.isNotBlank() }
        ?: after.firstOrNull { it.name == recommendName }

/**
 * Pure: transient detail id for a treasure playlist that has NOT been
 * imported. The "recommend:" prefix keeps it distinct from real server
 * playlist ids so the detail screen can tell an unimported treasure view
 * apart from a Mine list entry.
 */
fun recommendDetailId(recommendId: String): String = "recommend:$recommendId"

/**
 * Pure: display-only detail model for a treasure tap — name/cover/desc come
 * from the recommend payload, songCount stays 0 until loadSongs resolves it
 * from the loaded list. No import happens here; importing is an explicit
 * [加入我的歌单] tap on the detail page.
 */
fun recommendToPlaylist(pl: RecommendPlaylist): Playlist = Playlist(
    id = recommendDetailId(pl.id),
    name = pl.name,
    coverUrl = pl.picUrl,
    songCount = 0,
    description = pl.copywriter,
    creator = ""
)

/** Pure: true when this detail page is an unimported treasure view. */
fun isRecommendDetail(playlist: Playlist, recommendId: String?): Boolean =
    recommendId != null && playlist.id == recommendDetailId(recommendId)

/** Pure: compact play-count copy (125000 → "12.5万"). */
fun formatPlayCount(count: Long): String {
    if (count < 0) return "0"
    if (count < 10_000) return count.toString()
    if (count < 100_000_000) {
        val s = "%.1f".format(Locale.US, count / 10_000.0).trimEnd('0').trimEnd('.')
        return s + "万"
    }
    val s = "%.1f".format(Locale.US, count / 100_000_000.0).trimEnd('0').trimEnd('.')
    return s + "亿"
}

private fun checkDiscoverEnvelope(root: JSONObject, what: String): JSONObject {
    val code = root.optInt("code", -1)
    if (code == 401) throw AuthException("密码错/登录过期，请重登")
    if (code != 200) {
        throw RuntimeException(
            "$what failed: code=$code ${root.optString("message", "unknown error")}"
        )
    }
    return root
}

private fun optLongFlexible(o: JSONObject, vararg keys: String): Long {
    for (k in keys) {
        if (!o.has(k) || o.isNull(k)) continue
        when (val v = o.opt(k)) {
            is Number -> return v.toLong()
            is String -> v.toLongOrNull()?.let { return it }
            else -> {}
        }
    }
    return 0L
}

private fun discoverId(o: JSONObject): String {
    if (!o.has("id") || o.isNull("id")) return ""
    val v = o.opt("id")?.toString().orEmpty()
    return if (v.isBlank() || v == "null") "" else v
}

/**
 * Pure: first non-blank text across [keys], with JSON null and the literal
 * "null" string both mapping to "" (org.json may surface an explicit null
 * as the four characters "null", which must never reach the UI).
 */
private fun cleanDiscoverText(o: JSONObject, vararg keys: String): String {
    for (k in keys) {
        if (!o.has(k) || o.isNull(k)) continue
        val v = o.opt(k)?.toString().orEmpty().trim()
        if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
    }
    return ""
}

/**
 * Pure: parse GET /api/recommend/personalized defensively.
 * Missing reason/greeting/type → ""; missing songs → empty list (never throws
 * for absent optionals; throws only on non-200 envelope / absent data).
 */
fun parsePersonalized(json: String): PersonalizedResult {
    val root = JSONObject(json)
    checkDiscoverEnvelope(root, "Personalized")
    val data = root.optJSONObject("data")
    if (data == null) {
        // Tolerate a bare-array data shape (song list without reason).
        val arr = root.optJSONArray("data")
            ?: throw RuntimeException("Personalized: missing data")
        return PersonalizedResult(songs = arr.toDiscoverSongs())
    }
    val songsArr = data.optJSONArray("songs")
        ?: data.optJSONArray("list")
        ?: JSONArray()
    return PersonalizedResult(
        songs = songsArr.toDiscoverSongs(),
        reason = cleanDiscoverText(data, "reason"),
        greeting = cleanDiscoverText(data, "greeting"),
        type = cleanDiscoverText(data, "type")
    )
}

private fun JSONArray.toDiscoverSongs(): List<Song> {
    val out = ArrayList<Song>(length())
    for (i in 0 until length()) {
        val o = optJSONObject(i) ?: continue
        // SongDTO shape ≈ playlist-song shape (name/artist/album/coverUrl/
        // duration/platform); reuse the same defensive mapping: missing
        // duration → 0, missing platform → "netease" (streamUrl requires it).
        out.add(VibeApi.parsePlaylistSong(o))
    }
    return out
}

/** Pure: parse GET /api/songs/random (SongDTO list → Song, same defaults as above). */
fun parseRandomSongs(json: String): List<Song> {
    val root = JSONObject(json)
    checkDiscoverEnvelope(root, "Random")
    val arr: JSONArray = root.optJSONArray("data")
        ?: root.optJSONObject("data")?.optJSONArray("list")
        ?: JSONArray()
    return arr.toDiscoverSongs()
}

/**
 * Pure: parse GET /api/playlists/recommend, accepting both the returned
 * {coverUrl,desc,count} keys and the cached {picUrl,copywriter,playCount} keys.
 * Missing copywriter → "".
 */
fun parseRecommendPlaylists(json: String): List<RecommendPlaylist> {
    val root = JSONObject(json)
    checkDiscoverEnvelope(root, "Recommend playlists")
    val arr: JSONArray = root.optJSONArray("data")
        ?: root.optJSONObject("data")?.optJSONArray("list")
        ?: JSONArray()
    val out = ArrayList<RecommendPlaylist>(arr.length())
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        out.add(
            RecommendPlaylist(
                id = discoverId(o),
                name = cleanDiscoverText(o, "name"),
                picUrl = cleanDiscoverText(o, "picUrl", "coverUrl"),
                copywriter = cleanDiscoverText(o, "copywriter", "desc"),
                playCount = optLongFlexible(o, "playCount", "count")
            )
        )
    }
    return out
}
