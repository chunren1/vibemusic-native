package com.cyk666.vibemusic

import android.Manifest
import androidx.activity.compose.BackHandler
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.activity.SystemBarStyle
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.cyk666.vibemusic.MediaCache.toCachedMediaItem
import com.cyk666.vibemusic.OfflineStore.toLocalMediaItem
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

@Composable
fun FavoritesScreen(
    modifier: Modifier = Modifier,
    songs: List<Song>,
    loading: Boolean,
    error: String? = null,
    favIds: Set<String> = emptySet(),
    onPlayAt: (Int) -> Unit,
    onToggleFav: (Song) -> Unit = {},
    onAddToPlaylist: (Song) -> Unit = {}, onPlayNext: (Song) -> Unit = {},
    onRetry: () -> Unit = {},
    onBatchUnfav: (List<String>) -> Unit = {},
    onBack: () -> Unit,
    /** 当前播放键（platform:sourceId）；用于列表行的「正在播放」角标。 */
    currentPlayingKey: String? = null
) {
    var sheetFor by remember { mutableStateOf<Song?>(null) }
    var selecting by remember { mutableStateOf(false) }
    var checkedIds by remember { mutableStateOf(emptySet<String>()) }
    fun exitSelection() {
        selecting = false
        checkedIds = emptySet()
    }
    // 与下载页 / 我的歌单 / 歌单详情同一套：系统返回键先退多选
    BackHandler(enabled = selecting) { exitSelection() }
    LaunchedEffect(songs.size) {
        if (shouldExitSelection(selecting, songs.size)) exitSelection()
    }
    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BackNavButton(label = "我的", onClick = onBack)
            Text(
                text = "我的收藏",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            if (songs.isNotEmpty() && !selecting) {
                Text(
                    text = "${songs.size} 首",
                    style = MaterialTheme.typography.bodySmall,
                    color = GrayMuted
                )
            }
        }
        if (selecting) {
            val ids = songs.map { it.sourceId }
            SelectionToolbar(
                count = checkedIds.size,
                allSelected = allSelected(ids, checkedIds),
                actionLabel = "取消收藏",
                onCancel = ::exitSelection,
                onToggleAll = { checkedIds = toggleAllSelected(ids, checkedIds) },
                onAction = {
                    val picked = checkedIds.toList()
                    exitSelection()
                    onBatchUnfav(picked)
                }
            )
        }
        Spacer(Modifier.height(4.dp))
        // 失败 ≠ 空：断网时若落进 empty 分支，用户会以为收藏被清空了
        when (selectListState(loading = loading, error = error, isEmpty = songs.isEmpty())) {
            ListState.LOADING -> {
                SearchSkeleton()
                return
            }
            ListState.ERROR -> {
                DiscoverRetryRow(message = error.orEmpty(), onRetry = onRetry)
                return
            }
            ListState.EMPTY -> {
                Spacer(Modifier.height(16.dp))
                Text("还没有收藏，去搜一首点❤吧")
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onRetry) {
                    Text("刷新")
                }
                return
            }
            ListState.CONTENT -> Unit
        }
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            itemsIndexed(songs, key = { idx, s -> s.sourceId + s.platform + idx }) { index, song ->
                SelectableSongRow(
                    model = buildSongRowModel(song),
                    meta = if (song.durationSec > 0) {
                        formatDuration(song.durationSec)
                    } else {
                        null
                    },
                    checked = song.sourceId in checkedIds,
                    selecting = selecting,
                    onClick = {
                        if (selecting) checkedIds = toggleSelected(checkedIds, song.sourceId)
                        else onPlayAt(index)
                    },
                    onLongClick = {
                        selecting = true
                        checkedIds = toggleSelected(checkedIds, song.sourceId)
                    },
                    onOverflow = { sheetFor = song },
                    playing = isRowPlaying(playKey(song), currentPlayingKey)
                )
            }
        }
    }
    sheetFor?.let { target ->
        val faved = target.sourceId.isNotBlank() && target.sourceId in favIds
        SongMenuSheet(
            title = target.name.ifBlank { "(untitled)" },
            actions = listOf(
                SongMenuAction("fav", if (faved) "取消收藏" else "收藏"),
                SongMenuAction("add", "加入歌单"), SongMenuAction("play_next", "下一首播放")
            ),
            onAction = { id ->
                when (id) {
                    "fav" -> onToggleFav(target)
                    "add" -> onAddToPlaylist(target)
                    "play_next" -> onPlayNext(target)
                }; sheetFor = null
            },
            onDismiss = { sheetFor = null }
        )
    }
}
