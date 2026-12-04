package com.cyk666.vibemusic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

@Composable
fun DiscoverRetryRow(message: String, onRetry: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "加载失败：$message",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(8.dp))
        OutlinedButton(
            onClick = onRetry,
            modifier = Modifier.heightIn(min = 44.dp)
        ) {
            Text("重试")
        }
    }
}

@Composable
fun RecommendImportDialog(
    playlist: RecommendPlaylist,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    FormDialog(
        title = "导入歌单",
        confirmText = "导入",
        onConfirm = onConfirm,
        onDismiss = onDismiss
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = coverModelOrDefault(playlist.picUrl),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                error = painterResource(R.drawable.cover_default),
                fallback = painterResource(R.drawable.cover_default),
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(Radius.sm))
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name.ifBlank { "(untitled)" },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "网易云 · ID ${playlist.id.ifBlank { "?" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (playlist.copywriter.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = playlist.copywriter,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// HomeTabLabel 已删除（2026-12-04）：它唯一的调用点是首页顶部那个 onClick 为空的
// 「乐库」假 tab —— 只有一个 tab 却做成 tab 样式，用户点了没反应会以为坏了。
// 删掉调用点后它成为死代码，一并移除。

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    modifier: Modifier = Modifier,
    dailySongs: List<Song>,
    dailyReason: String,
    dailyLoading: Boolean,
    dailyError: String?,
    onRetryDaily: () -> Unit,
    onRefreshDaily: () -> Unit,
    onPlayDaily: (Int) -> Unit,
    guessSongs: List<Song>,
    guessLoading: Boolean,
    guessError: String?,
    onRetryGuess: () -> Unit,
    onPlayGuess: (Int) -> Unit,
    /** 偶遇心动单曲（独立数据源，2026-12-04 起不再复用 dailySongs）。 */
    encounterSongs: List<Song> = emptyList(),
    encounterLoading: Boolean = false,
    encounterError: String? = null,
    onRetryEncounter: () -> Unit = {},
    onPlayEncounter: (Int) -> Unit = {},
    hotPlaylists: List<RecommendPlaylist>,
    hotLoading: Boolean,
    hotError: String?,
    onRetryHot: () -> Unit,
    onPlaylistTap: (RecommendPlaylist) -> Unit,
    refreshing: Boolean,
    onPullRefresh: () -> Unit,
    favIds: Set<String> = emptySet(),
    downloadingKeys: Set<String> = emptySet(),
    downloadedKeys: Set<String> = emptySet(),
    onToggleFav: (Song) -> Unit = {},
    onAddToPlaylist: (Song) -> Unit = {},
    onDownload: (Song) -> Unit = {},
    onGoSearch: () -> Unit = {},
    onOpenHistory: () -> Unit = {}
) {
    var cardSheetFor by remember { mutableStateOf<Song?>(null) }
    // No-cover-no-HOME, enforced at the render site (not just the current
    // Activity call site): coverless tracks/playlists never render in Daily /
    // 新歌速递 / Encounter / Treasure rows no matter which caller supplies
    // the lists. Search/detail/queue keep their placeholder path and are
    // untouched by these gated lists. Filtering is idempotent, so an
    // already-gated caller list yields identical content + indices.
    val dailyGated = remember(dailySongs) { homeVisibleSongs(dailySongs) }
    val guessGated = remember(guessSongs) { homeVisibleSongs(guessSongs) }
    val encounterGated = remember(encounterSongs) { homeVisibleSongs(encounterSongs) }
    val hotGated = remember(hotPlaylists) { homeVisiblePlaylists(hotPlaylists) }
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onPullRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            item(key = "home-top") {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "发现音乐",
                        style = AppType.PageTitle,
                        color = UiInk,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onOpenHistory, modifier = Modifier.size(48.dp)) {
                        AppIcon(AppIconKind.HISTORY, UiMuted)
                    }
                }
                Spacer(Modifier.height(4.dp))
                // 2026-12-04：删掉「乐库」假 tab（onClick 是空实现，只有一个 tab 却做成
                // tab 样式，用户点了没反应会以为坏了），搜索框独占一行。
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        // 高度 44dp、半径 22dp = 全圆角胶囊；用 pill 而非 xl（24dp）
                        // 才不会在圆角上露出一小段直边。
                        .clip(RoundedCornerShape(Radius.pill))
                        .background(UiSurface)
                        .clickable(onClick = onGoSearch)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon(AppIconKind.SEARCH, UiMuted, size = 20.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "搜索歌曲 / 歌手",
                        style = AppType.Artist,
                        color = UiMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
            item(key = "daily-head") {
                HomeSectionHeader(
                    title = "每日推荐",
                    enSubtitle = "DAILY",
                    enColor = UiAccent,
                    actionLabel = "换一批",
                    actionBusy = dailyLoading && dailyGated.isNotEmpty(),
                    onAction = onRefreshDaily
                )
                if (dailyReason.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = dailyReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            when {
                dailyLoading && dailyGated.isEmpty() -> item(key = "daily-loading") {
                    SearchSkeleton()
                }
                dailyGated.isNotEmpty() -> item(key = "daily-list") {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(
                            dailyGated,
                            key = { index, s -> songRowKey(index, s, "daily") }
                        ) { index, song ->
                            val back = dailyGated.getOrNull(index + 1)?.coverUrl.orEmpty()
                            HomeSongCard(
                                song = song,
                                backCoverUrl = back,
                                enLabel = "DAILY SONGS",
                                enColor = UiAccent,
                                onPlay = { onPlayDaily(index) },
                                onOverflow = { cardSheetFor = song }
                            )
                        }
                    }
                }
                dailyError != null -> item(key = "daily-error") {
                    DiscoverRetryRow(message = dailyError, onRetry = onRetryDaily)
                }
                else -> item(key = "daily-empty") {
                    Text(
                        text = "暂无推荐，点击换一批试试",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item(key = "guess-head") {
                Spacer(Modifier.height(24.dp))
                HomeSectionHeader(
                    title = "新歌速递",
                    enSubtitle = "NEW",
                    enColor = UiAccentSoft
                )
                Spacer(Modifier.height(8.dp))
            }
            when {
                guessLoading && guessGated.isEmpty() -> item(key = "guess-loading") {
                    SearchSkeleton()
                }
                guessGated.isNotEmpty() -> item(key = "guess-list") {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(
                            guessGated,
                            key = { index, s -> songRowKey(index, s, "guess") }
                        ) { index, song ->
                            val back = guessGated.getOrNull(index + 1)?.coverUrl.orEmpty()
                            HomeSongCard(
                                song = song,
                                backCoverUrl = back,
                                enLabel = "NEW SONGS",
                                enColor = UiAccentSoft,
                                onPlay = { onPlayGuess(index) },
                                onOverflow = { cardSheetFor = song }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                guessError != null -> item(key = "guess-error") {
                    DiscoverRetryRow(message = guessError, onRetry = onRetryGuess)
                }
                else -> item(key = "guess-empty") {
                    Text(
                        text = "暂无推荐，下拉刷新试试",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item(key = "encounter-head") {
                Spacer(Modifier.height(16.dp))
                HomeSectionHeader(
                    title = "偶遇心动单曲",
                    enSubtitle = "ENCOUNTER",
                    enColor = UiPink
                )
                Spacer(Modifier.height(4.dp))
            }
            // 2026-12-04：偶遇区块改用独立数据源 encounterSongs（后端 /api/recommend/encounter
            // 随机取歌 + 排除首页其他区块已展示的 sourceId）。此前它复用 dailyGated，
            // 与上方「每日推荐」显示完全相同的歌。
            when {
                encounterLoading && encounterGated.isEmpty() -> item(key = "encounter-loading") {
                    SearchSkeleton()
                }
                encounterGated.isNotEmpty() -> itemsIndexed(
                    encounterGated,
                    key = { index, s -> songRowKey(index, s, "encounter") }
                ) { index, song ->
                    EncounterRow(
                        song = song,
                        faved = song.sourceId.isNotBlank() && song.sourceId in favIds,
                        onPlay = { onPlayEncounter(index) },
                        onToggleFav = { onToggleFav(song) }
                    )
                }
                encounterError != null -> item(key = "encounter-error") {
                    DiscoverRetryRow(message = encounterError, onRetry = onRetryEncounter)
                }
                else -> item(key = "encounter-empty") {
                    Text(
                        text = "暂无推荐，下拉刷新试试",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item(key = "hot-head") {
                Spacer(Modifier.height(16.dp))
                HomeSectionHeader(
                    title = "宝藏歌单库",
                    enSubtitle = "PLAYLISTS",
                    enColor = UiGold
                )
                Spacer(Modifier.height(8.dp))
            }
            when {
                hotLoading && hotGated.isEmpty() -> item(key = "hot-loading") {
                    SearchSkeleton()
                }
                hotGated.isNotEmpty() -> {
                    hotGated.chunked(2).forEachIndexed { rowIdx, pair ->
                        item(key = "treasure-row-$rowIdx") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                pair.forEach { pl ->
                                    TreasureCell(
                                        playlist = pl,
                                        onTap = { onPlaylistTap(pl) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
                hotError != null -> item(key = "hot-error") {
                    DiscoverRetryRow(message = hotError, onRetry = onRetryHot)
                }
                else -> item(key = "hot-empty") {
                    Text(
                        text = "暂无歌单，下拉刷新试试",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
    cardSheetFor?.let { target ->
        val dlKey = offlineBaseName(target)
        val faved = target.sourceId.isNotBlank() && target.sourceId in favIds
        SongMenuSheet(
            title = target.name.ifBlank { "(untitled)" },
            actions = listOf(
                SongMenuAction("fav", if (faved) "取消收藏" else "收藏"),
                SongMenuAction(
                    "download",
                    when {
                        dlKey in downloadingKeys -> "下载中…"
                        dlKey in downloadedKeys -> "已下载"
                        else -> "下载"
                    },
                    enabled = dlKey !in downloadingKeys
                ),
                SongMenuAction("add", "加入歌单")
            ),
            onAction = { id ->
                when (id) {
                    "fav" -> onToggleFav(target)
                    "download" -> onDownload(target)
                    "add" -> onAddToPlaylist(target)
                }
                cardSheetFor = null
            },
            onDismiss = { cardSheetFor = null }
        )
    }
}
