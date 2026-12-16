package com.cyk666.vibemusic

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.TextButton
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
import androidx.compose.runtime.saveable.rememberSaveable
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


/** 通知栏「词」/未登录点♡ 拉起 App 时的 extra：直接打开播放页歌词视图。 */
const val EXTRA_OPEN_LYRICS = "open_lyrics"

class MainActivity : ComponentActivity() {

    /** 通知栏请求「打开歌词」的计数器（Compose 在 composition 里消费）。 */
    private val openLyricsTick = androidx.compose.runtime.mutableIntStateOf(0)

    /**
     * 外部音频 intent（微信「用其他应用打开」/「分享到」）→ 一次性交接给 Compose。
     * 这里只解析 URI；元信息读取是阻塞 I/O，放到 buildMediaItems 的 IO 线程。
     * 播放仍走既有 MediaController，不新增播放入口、不碰通知/媒体按钮路径。
     */
    private fun handleLocalAudioIntent(intent: Intent?) {
        val uris = LocalAudioIntent.urisFrom(intent)
        if (uris.isNotEmpty()) LocalAudioIntent.submit(uris)
    }

    /** 通知栏点「词」：清掉 extra 并让界面切到播放页歌词视图。 */
    private fun handleLyricsIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_LYRICS, false) == true) {
            try {
                intent.removeExtra(EXTRA_OPEN_LYRICS)
            } catch (_: Exception) {
            }
            openLyricsTick.intValue += 1
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLocalAudioIntent(intent)
        handleLyricsIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 冷启动打点：Activity 入口（appCreate 在 VibeApp.onCreate 已记）
        StartupTrace.mark("activityCreate")
        // 只在「首次创建」时取 intent：进程被杀后从最近任务回来，系统会拿**原来那个**
        // VIEW intent 重新创建 Activity，于是微信那条一次性 content:// 授权早就失效，
        // 又被当成新请求重播一次 → 每次进 App 都弹「这个音频文件播放失败」。
        // onNewIntent 覆盖真正的「又来一个新分享」。
        if (savedInstanceState == null) handleLocalAudioIntent(intent)
        handleLyricsIntent(intent)
        // Edge-to-edge with a single theme background behind the status
        // bar: transparent bars + dark icons so no translucent band shows.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.dark(
                android.graphics.Color.TRANSPARENT
            )
        )
        StartupTrace.mark("contentSet")
        // 首帧打点：用 Choreographer 的下一帧回调（UI 线程），不再往 decorView 挂
        // OnDrawListener。2026-12-15 线上反馈更新后"看到启动图就闪退"，优先摘掉
        // 这个最可疑的启动路径钩子，打点本身全部 try/catch 兜底。
        try {
            android.view.Choreographer.getInstance().postFrameCallback {
                try {
                    StartupTrace.mark("firstFrame")
                    StartupTrace.dumpIfReady(this@MainActivity, "firstFrame")
                } catch (_: Throwable) {
                }
            }
        } catch (_: Throwable) {
        }
        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val snackbar = remember { SnackbarHostState() }
            // Transient top announcements (mode switch first); errors keep the
            // bottom Snackbar. Generation-guarded so a re-announce restarts
            // the 1.5s timer instead of being cut off by the previous one.
            var topToast by remember { mutableStateOf<String?>(null) }
            var topToastGen by remember { mutableIntStateOf(0) }
            fun announceTop(message: String) {
                topToast = message
                topToastGen += 1
            }
            LaunchedEffect(topToastGen) {
                if (topToastGen == 0) return@LaunchedEffect
                val gen = topToastGen
                delay(TOP_TOAST_DISMISS_MS)
                if (topToastGen == gen) topToast = null
            }
            // 换源提示：服务端在音频流响应头里说明"实际在放哪一首"，
            // 数据源层捕获后从这里弹出，避免"听到的是另一版、界面还写着原曲"。
            PlayNoticeEffect { announceTop(it) }
            // Media3 posts playback state to a notification; on SDK 33+ that needs
            // a runtime grant, requested once on launch.
            val notifPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { }
            LaunchedEffect("notif-permission") {
                if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    try {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:188")
                    }
                }
            }
            var controller by remember { mutableStateOf<MediaController?>(null) }
            // Long-background reconnect generation: bumped on ON_START when the
            // bound controller is missing or its binder died (service killed by
            // the OS / MIUI battery saver). The controller effect keys on it
            // and rebuilds; timeline recovery stays on ensureTimeline from the
            // QueueStore snapshot — never on session callbacks (see
            // PlaybackService NOTEs: materializers reverted twice).
            var controllerGen by remember { mutableIntStateOf(0) }
            // 旋转/进程重建后留在原页（UI-5）：设置里可选「跟随系统」方向，那时
            // Activity 会被重建，普通 remember 一律回首页。编码规则见 Screen.kt。
            var screen by rememberSaveable(stateSaver = ScreenSaver) {
                mutableStateOf<Screen>(Screen.Discover)
            }
            // 通知栏「词」拉起：切到播放页（PlayerScreen 自己再切歌词视图）
            LaunchedEffect(openLyricsTick.intValue) {
                if (openLyricsTick.intValue > 0) screen = Screen.Player
            }
            // 登录返回目标：从哪个页面被引导去登录，成功/取消后就回哪里。
            // 旧实现固定跳 Mine，从助手页点「去登录」的用户登录完会被丢到「我的」。
            var loginReturnTo by rememberSaveable(stateSaver = ScreenSaver) {
                mutableStateOf<Screen>(Screen.Mine)
            }
            fun goLogin() {
                // 先记住来处，再进登录页。来处规则见 [loginReturnTarget]。
                loginReturnTo = loginReturnTarget(screen)
                screen = Screen.Login
            }

            // 系统返回键：二级页面回上一级，而不是直接退出 App。
            // 单 Activity + 手写导航没有返回栈，不拦的话 Settings/History/Favorites/
            // Playlists/PlaylistDetail/Queue/Offline/Login 里按返回会直接 finish。
            // 5 个 tab 不在此拦截——按返回退出 App 是符合预期的。
            // Phase 10: where the user came from before entering Player, so
            // swipe-down-close returns to the previous tab (default Search).
            var playerOrigin by remember { mutableStateOf<Screen>(Screen.Search) }
            // 歌单详情的来源：从「我的」内的歌单卡片直接点开，还是从歌单管理页点开。
            // 返回键与页面左上返回都回这里，而不是写死管理页。
            var playlistOrigin by remember { mutableStateOf<Screen>(Screen.Playlists) }
            // 返回目标由 mainBackTarget 统一决定（纯函数，见 Screen.kt）：
            // 播放页回来源页而不是退出 App；歌单详情回进入时的那一页。
            val backTarget = mainBackTarget(screen, playerOrigin, playlistOrigin, loginReturnTo)
            BackHandler(enabled = backTarget != null) {
                backTarget?.let { screen = it }
            }
            // Blank on launch: no auto-search (see shouldAutoSearchOnLaunch);
            // the empty state shows history chips + hotwords + 猜你喜欢.
            var query by remember { mutableStateOf("") }
            var results by remember { mutableStateOf<List<Song>>(emptyList()) }
            var total by remember { mutableIntStateOf(0) }
            var loading by remember { mutableStateOf(false) }
            var searched by remember { mutableStateOf(false) }
            // Phase 10: last search failure for the error row (null = no error).
            var searchError by remember { mutableStateOf<String?>(null) }
            var searchJob by remember { mutableStateOf<Job?>(null) }
            var searchGen by remember { mutableIntStateOf(0) }
            val searchResultCache = remember { SearchResultCache() }
            // 500ms debounce auto-search job (cancelled + superseded on each keystroke).
            var debounceJob by remember { mutableStateOf<Job?>(null) }
            // Query text that produced `results` (generation-guarded); 联想 live
            // suggestions only use results while the input still equals this.
            var liveQuery by remember { mutableStateOf("") }
            // 联想 overlay visibility flag: SELECT dismisses it at once,
            // only an explicit search-button press re-shows it; keystrokes
            // (debounce auto-search) never touch it (see
            // reduceSuggestOverlayVisible + SuggestOverlayEvent).
            var suggestVisible by remember { mutableStateOf(true) }
            var searchHistory by remember { mutableStateOf<List<String>>(emptyList()) }
            var searchSort by remember { mutableStateOf(SearchSort.RELEVANCE) }
            var artistFilter by remember { mutableStateOf<String?>(null) }
            var searchGuessSongs by remember { mutableStateOf(listOf<Song>()) }
            var searchGuessLoading by remember { mutableStateOf(false) }
            var searchGuessError by remember { mutableStateOf<String?>(null) }
            // 空结果回退建议（后端下发，换词即清）与云端热搜（拉取失败沿用本地表）
            var searchSuggested by remember { mutableStateOf<String?>(null) }
            var cloudHotwords by remember { mutableStateOf(SEARCH_HOTWORDS) }
            var queue by remember { mutableStateOf<List<Song>>(emptyList()) }
            var currentIndex by remember { mutableIntStateOf(0) }
            // Raw controller timeline (durations unknown); durations resolve from
            // `queue` at row-build time via resolveQueueRowDisplay.
            var timelineSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
            var isPlaying by remember { mutableStateOf(false) }
            var positionMs by remember { mutableLongStateOf(0L) }
            var durationMs by remember { mutableLongStateOf(0L) }

            // C5 第 1 片：playMode 搬进 PlayModeState（对外只读，改动只走 cycle/restore）。
            val playModeState = remember { PlayModeState() }
            // ---- on-device auto-cache (ExoPlayer CacheDataSource): replay/airplane
            // serves from cache; cacheTick forces badge/size refresh after a wipe.
            var cacheTick by remember { mutableIntStateOf(0) }
            var cacheSizeLabel by remember { mutableStateOf("计算中…") }
            // Phase 10: downloads dir usage for the Settings storage row.
            var downloadsSizeLabel by remember { mutableStateOf("计算中…") }
            var cacheBytes by remember { mutableLongStateOf(0L) }
            var downloadBytes by remember { mutableLongStateOf(0L) }
            // ---- user-driven offline downloads (filesDir/offline, never evicted) ----
            var downloadingIds by remember { mutableStateOf(setOf<String>()) }
            var downloadedTick by remember { mutableIntStateOf(0) }
            var downloadedKeys by remember { mutableStateOf(setOf<String>()) }
            var offlineItems by remember { mutableStateOf(listOf<OfflineMeta>()) }
            var offlineLoading by remember { mutableStateOf(false) }
            var offlineCount by remember { mutableIntStateOf(0) }
            // 每首落盘字节（key = playKey）与合计：只在这里（IO 线程）读盘，
            // OfflineScreen 只收结果 —— 分层红线，界面不碰磁盘。
            var offlineSizes by remember { mutableStateOf(mapOf<String, Long>()) }
            var offlineTotalBytes by remember { mutableLongStateOf(0L) }
            var lastCountedKey by remember { mutableStateOf<String?>(null) }
            // Validate-before-delete strikes: per-song consecutive local-failure
            // count keyed by playKey; a local file is deleted only on strike 2.
            // Cleared when the local file plays fine, or when the file is
            // (re)downloaded or removed. redownloadedKeys bounds poison-delete
            // recovery to one background re-fetch per song (also the in-flight
            // guard); both are session memory and vanish on process death.
            var localFailCounts by remember { mutableStateOf(mapOf<String, Int>()) }
            var redownloadedKeys by remember { mutableStateOf(setOf<String>()) }
            // Throttled position persistence: at most one write per 10s.
            var lastSavedMs by remember { mutableLongStateOf(0L) }
            // One-shot: Player next/prev transport seeks resolve their target
            // index async, so the saved-position restore runs on the next
            // MEDIA_ITEM_TRANSITION instead of guessing the index up front.

            // ---- auth state ----
            var currentUser by remember { mutableStateOf<LoggedInUser?>(null) }
            var authChecked by remember { mutableStateOf(false) }
            var loginBusy by remember { mutableStateOf(false) }
            var loginInitialRegister by remember { mutableStateOf(false) }
            // 服务端 register-config 的镜像：只有 true 时注册页才显示邀请码输入框。
            var inviteCodeRequired by remember { mutableStateOf(false) }
            // Settings 登录诊断 row: code + timestamps from "playback".
            var authDiagCode by remember { mutableStateOf("") }
            var authDiagTimeMs by remember { mutableLongStateOf(0L) }
            var positionSaveTimeMs by remember { mutableLongStateOf(0L) }
            LaunchedEffect(screen) {
                if (screen is Screen.Settings) {
                    try {
                        val (code, ts) = QueueStore.loadAuthDiag(context)
                        authDiagCode = code
                        authDiagTimeMs = ts
                        positionSaveTimeMs = QueueStore.loadLastPositionSaveTs(context)
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:293")
                    }
                }
            }

            // ---- Phase 8: favorites + history ----
            var favIds by remember { mutableStateOf(setOf<String>()) }
            // 同步给 PlaybackService：通知栏 ♡ 图标实心/空心跟随收藏状态
            LaunchedEffect(favIds, currentUser) {
                if (currentUser != null) FavState.setIds(favIds) else FavState.clear()
            }
            var favBusy by remember { mutableStateOf(setOf<String>()) }
            var favSongs by remember { mutableStateOf(listOf<Song>()) }
            var favLoading by remember { mutableStateOf(false) }
            // 失败 ≠ 空（UI-1）：没有这个状态时，断网会把「我的收藏」渲染成
            // 「还没有收藏」，用户会以为收藏被清空了。
            var favError by remember { mutableStateOf<String?>(null) }
            var historyItems by remember { mutableStateOf(listOf<VibeApi.HistoryItem>()) }
            var historyLoading by remember { mutableStateOf(false) }
            var historyError by remember { mutableStateOf<String?>(null) }
            var lastReportedKey by remember { mutableStateOf<String?>(null) }
            var uploadTarget by remember { mutableStateOf<String?>(null) }

            // ---- mine state ----
            var playlists by remember { mutableStateOf<List<Playlist>>(emptyList()) }
            var playlistsLoading by remember { mutableStateOf(false) }
            var playlistsError by remember { mutableStateOf<String?>(null) }
            var selectedPlaylist by remember { mutableStateOf<Playlist?>(null) }
            var playlistSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
            var songsLoading by remember { mutableStateOf(false) }
            var playlistSongsError by remember { mutableStateOf<String?>(null) }
            // Which playlist id playlistSongs was loaded for: a refresh that
            // still holds the previous playlist's list must not render EMPTY.
            var songsLoadedFor by remember { mutableStateOf<String?>(null) }
            // Same Job-cancel + generation guards as runSearch: fast playlist
            // switching must not land stale songs into the new selection.
            var songsJob by remember { mutableStateOf<Job?>(null) }
            var songsGen by remember { mutableIntStateOf(0) }
            // Unimported treasure view: raw recommend id behind the transient
            // recommend:xxx detail (drives the detail [加入我的歌单] button;
            // null on normal Mine details so the button stays hidden).
            // 必须一起存盘：恢复出的 PlaylistDetail 靠它区分「推荐详情」与「自建歌单」，
            // 丢了会把 recommend:xxx 当歌单 id 请求（必然 404）。
            var recommendImportId by rememberSaveable { mutableStateOf<String?>(null) }
            // Playback generation: bumped on every playAt / queueSeekTo /
            // queueRemoveAt so a stale async seek (slow IO landing after a
            // rapid double-tap) can never hit the new song. Same idiom as
            // songsGen + isStalePlaylistSongs above (see isStalePlayGen).
            var playGen by remember { mutableIntStateOf(0) }

            // ---- discover state (2026-09-17: banner section removed — design
            // moved on; SWR = memory + disk seed, TTLs in HotspotCache.kt) ----
            var dailySongs by remember { mutableStateOf(listOf<Song>()) }
            var dailyReason by remember { mutableStateOf("") }
            var dailyLoading by remember { mutableStateOf(false) }
            // daily / guess 是否已经跑完一轮（成功或失败）：偶遇的加载要等它们落地，
            // 才能拿「已展示的 sourceId」去重（见下方的偶遇启动 LaunchedEffect）。
            var dailySettled by remember { mutableStateOf(false) }
            var guessSettled by remember { mutableStateOf(false) }
            var dailyError by remember { mutableStateOf<String?>(null) }
            var guessSongs by remember { mutableStateOf(listOf<Song>()) }
            var guessLoading by remember { mutableStateOf(false) }
            var guessError by remember { mutableStateOf<String?>(null) }
            // 偶遇心动单曲（2026-12-04 独立数据源）：此前复用 dailySongs，与「每日推荐」
            // 显示完全相同的歌。改为后端 /api/recommend/encounter 随机取歌 + 排除
            // 首页其他区块已展示的 sourceId。
            var encounterSongs by remember { mutableStateOf(listOf<Song>()) }
            var encounterLoading by remember { mutableStateOf(false) }
            var encounterError by remember { mutableStateOf<String?>(null) }
            var hotPlaylists by remember { mutableStateOf(listOf<RecommendPlaylist>()) }
            var hotLoading by remember { mutableStateOf(false) }
            var hotError by remember { mutableStateOf<String?>(null) }
            var discoverLastLoaded by remember { mutableLongStateOf(0L) }
            var discoverRefreshing by remember { mutableStateOf(false) }
            var discoverInitialErrorShown by remember { mutableStateOf(false) }
            // Track A SWR: per-section last-loaded timestamps (memory only).
            // Discover sections 30-min TTL, Mine playlists 5-min TTL.
            var dailyLastLoaded by remember { mutableLongStateOf(0L) }
            var guessLastLoaded by remember { mutableLongStateOf(0L) }
            var hotLastLoaded by remember { mutableLongStateOf(0L) }
            var playlistsLastLoaded by remember { mutableLongStateOf(0L) }

            // ---- self-update state (dialog only when a newer release is found) ----
            fun showError(reason: String) {
                scope.launch { snackbar.showSnackbar(reason) }
            }

            val updater = remember {
                UpdateCoordinator(context, scope) { reason -> showError(reason) }
            }
            // AI 助手（POST /api/assistant/chat）：状态在 AssistantState.kt 自持，
            // deviceId 用来隔离游客的对话记忆与限流桶（后端缺省会落到公共 anon）。
            val assistant = remember {
                AssistantState(
                    deviceId = AssistantDevice.ensure(context),
                    onWriteAction = {
                        // AI 建/加歌单属于「外部写入」，界面自己感知不到：
                        // 清零加载时间戳，下次进歌单页立即重拉，不再等 5 分钟 TTL 自然过期
                        playlistsLastLoaded = 0L
                    },
                    // AI 收藏/取消收藏后局部更新收藏态，收藏页/歌曲卡立即正确
                    onFavoriteAction = { sid, faved -> if (sid.isNotBlank()) favIds = if (faved) favIds + sid else favIds - sid }
                )
            }
            AssistantNoticeEffect(assistant) { showError(it) }
            val appTheme = rememberAppTheme(context)
            var orientationMode by remember { mutableStateOf(OrientationMode.LOCK_PORTRAIT) }
            fun applyOrientationMode(mode: OrientationMode) {
                requestedOrientation = if (mode == OrientationMode.FOLLOW_SYSTEM) {
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
            }
            fun setOrientationMode(mode: OrientationMode) {
                orientationMode = mode
                applyOrientationMode(mode)
                scope.launch {
                    try {
                        QueueStore.saveOrientationMode(context, mode)
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:384")
                    }
                }
            }
            LaunchedEffect("orientation-mode") {
                val loaded = try {
                    QueueStore.loadOrientationMode(context)
                } catch (_: Exception) {
                    OrientationMode.LOCK_PORTRAIT
                }
                orientationMode = loaded
                applyOrientationMode(loaded)
            }
            LaunchedEffect(Unit) { updater.loadChannel() }
            // ---- 后台保活状态（vivo 实测：暂停后 2-3 分钟进程被清 → 通知栏播放键"点了没反应"；
            // 根因是 Media3 暂停必退前台（框架硬编码），系统白名单是现实解，见设置页"后台保活"）----
            var keepAliveIgnoring by remember { mutableStateOf(true) }
            var notificationsEnabled by remember { mutableStateOf(true) }
            fun refreshKeepAlive() {
                // C5-lite：系统状态读取搬到 SystemSettings.kt（纯系统调用，可单测）。
                val state = readKeepAliveState(context)
                keepAliveIgnoring = state.batteryExempt
                notificationsEnabled = state.notificationsEnabled
            }
            fun openNotificationSettings() {
                launchNotificationSettings(context)
            }
            fun openBatterySettings() {
                startFirstAvailable(context, batteryOptIntents(context, keepAliveIgnoring))
            }
            LaunchedEffect("keep-alive") { refreshKeepAlive() }

            var appVersionName by remember { mutableStateOf("") }
            LaunchedEffect("app-version") {
                appVersionName = try {
                    @Suppress("DEPRECATION")
                    context.packageManager
                        .getPackageInfo(context.packageName, 0)
                        .versionName.orEmpty()
                } catch (_: Exception) {
                    ""
                }
            }

            // ---- sleep timer (activity-level: survives song change + screen switch) ----
            var sleepMinutes by remember { mutableIntStateOf(0) }
            var sleepLeftSec by remember { mutableLongStateOf(0L) }
            // Absolute expiry backing the countdown: persisted, so process
            // death restores the true remaining time instead of a full window.
            var sleepDeadlineMs by remember { mutableLongStateOf(0L) }
            var showSleepDialog by remember { mutableStateOf(false) }
            fun setSleep(min: Int) {
                val m = min.coerceAtLeast(0)
                val deadline = computeSleepDeadlineMs(System.currentTimeMillis(), m)
                sleepMinutes = m
                sleepDeadlineMs = deadline
                scope.launch {
                    try {
                        QueueStore.saveSleepMinutes(context, m)
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:498")
                    }
                    try {
                        QueueStore.saveSleepDeadline(context, deadline)
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:503")
                    }
                }
            }
            val sleepLabel = if (sleepMinutes <= 0) "睡眠定时：关闭"
            else "睡眠定时：${sleepMinutes}分钟 (剩 ${formatDuration(sleepLeftSec.toInt())})"

            // ---- lyrics cache (activity-level, memory only, per sourceId) ----
            var lyricStates by remember { mutableStateOf(mapOf<String, LyricUiState>()) }
            val activeSong = queue.getOrNull(currentIndex)
            // Lyrics batch: per-song manual karaoke offset (persisted, keyed
            // by playKey like positions) + one-tap source-switch busy flag.
            var lyricOffsets by remember { mutableStateOf(mapOf<String, Long>()) }
            var lyricSwitching by remember { mutableStateOf(false) }
            val activeLyricKey = activeSong?.let(::playKey).orEmpty()
            LaunchedEffect(activeSong?.sourceId) {
                val id = activeSong?.sourceId
                if (id.isNullOrBlank()) return@LaunchedEffect
                if (lyricStates.containsKey(id)) return@LaunchedEffect
                lyricStates = lyricStates + (id to LyricUiState.Loading)
                lyricStates = try {
                    lyricStates + (id to LyricUiState.Ok(VibeApi.lyric(id)))
                } catch (_: Exception) {
                    lyricStates + (id to LyricUiState.Failed)
                }
            }
            LaunchedEffect(activeLyricKey) {
                if (activeLyricKey.isBlank()) return@LaunchedEffect
                if (lyricOffsets.containsKey(activeLyricKey)) return@LaunchedEffect
                lyricOffsets = try {
                    lyricOffsets + (activeLyricKey to QueueStore.loadLyricOffset(context, activeLyricKey))
                } catch (_: Exception) {
                    lyricOffsets
                }
            }
            LaunchedEffect(sleepDeadlineMs) {
                val left = sleepRemainingSec(sleepDeadlineMs, System.currentTimeMillis())
                if (sleepDeadlineMs <= 0L || left <= 0L) {
                    sleepLeftSec = 0L
                    return@LaunchedEffect
                }
                sleepLeftSec = left
                while (sleepLeftSec > 0) {
                    delay(1000)
                    sleepLeftSec--
                }
                try {
                    controller?.pause()
                } catch (_: Exception) {
                    SilentFail.note("MainActivity.onCreate:552")
                }
                // Clearing via setSleep writes zeros to both persisted keys,
                // so a relaunch never resurrects the timer.
                setSleep(0)
                scope.launch { snackbar.showSnackbar("已按定时暂停") }
            }


            fun recordAuthDiag(code: String) {
                scope.launch {
                    try {
                        QueueStore.saveAuthDiag(context, code)
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:569")
                    }
                }
            }

            // Lyrics batch: drop the failed/cached entry so the sourceId-keyed
            // LaunchedEffect above refetches (retry for LOAD_FAILED).
            fun retryLyric() {
                val id = activeSong?.sourceId
                if (id.isNullOrBlank()) return
                lyricStates = lyricStates - id
            }

            // Lyrics batch: manual karaoke offset — memory map first (UI snaps
            // instantly), DataStore persist behind (survives process death).
            fun onLyricOffsetChange(offsetMs: Long) {
                val song = queue.getOrNull(currentIndex) ?: return
                if (song.sourceId.isBlank()) return
                val key = playKey(song)
                val v = clampLyricOffset(offsetMs)
                lyricOffsets = lyricOffsets + (key to v)
                scope.launch {
                    try {
                        QueueStore.saveLyricOffset(context, key, v)
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:594")
                    }
                }
            }

            /**
             * 写搜索历史（显式搜索 / 从搜索结果点歌时才调用）。
             * 2026-10-27：自动联想搜索（debounce）**不写历史** —— 以前「输入第三停顿
             * 500ms」也算一次搜索，于是历史里堆出「第三」「第三人称」两条。
             */
            fun recordSearchKeyword(kw: String) {
                val k = kw.trim()
                if (k.isEmpty()) return
                scope.launch {
                    try {
                        searchHistory = SearchStore.addHistory(context, k)
                        SearchHistorySync.schedulePush(scope, searchHistory)
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.recordSearchKeyword")
                    }
                }
            }

            /**
             * 一键清空搜索历史：本地 DataStore + 云端副本一起清。
             *
             * 只清本地是不够的 —— 下次冷启动 `pullAndMerge` 会把云端的旧关键词拉回来。
             */
            fun clearSearchHistory() {
                scope.launch {
                    try {
                        SearchStore.clearHistory(context)
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.clearSearchHistory")
                    }
                    searchHistory = emptyList()
                    SearchHistorySync.clearCloud(scope)
                    showError("已清空搜索历史")
                }
            }

            fun runSearch(
                keyword: String,
                platform: String? = null,
                recordHistory: Boolean = true
            ) {
                val kw = keyword.trim()
                if (kw.isEmpty()) {
                    showError("请输入搜索关键词")
                    return
                }
                searchJob?.cancel()
                searchGen += 1
                val gen = searchGen
                // 分源重查走独立缓存键，不污染全源结果
                val cacheKey = if (platform == null) kw else "$kw@$platform"
                val cached = searchResultCache.get(cacheKey)
                if (cached != null) {
                    results = cached.songs
                    total = cached.total
                    searched = true
                    searchError = null
                    searchSuggested = null
                    loading = false
                    liveQuery = kw
                    artistFilter = null
                    if (recordHistory) recordSearchKeyword(kw)
                    return
                }
                loading = true
                searchError = null
                searchSuggested = null
                searchJob = scope.launch {
                    try {
                        val r = VibeApi.search(kw, platform = platform)
                        if (isStaleSearchResult(gen, searchGen)) return@launch
                        searchResultCache.put(cacheKey, r.list, r.total)
                        results = r.list
                        total = r.total
                        searched = true
                        searchError = null
                        searchSuggested = r.suggestedKeyword
                        liveQuery = kw
                        artistFilter = null
                        if (recordHistory) recordSearchKeyword(kw)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (isStaleSearchResult(gen, searchGen)) return@launch
                        searchError = friendlyNetworkMessage(e)
                        searchSuggested = null
                        // A failed attempt still counts as searched: the result
                        // branch owns the error UI, otherwise a first-search
                        // failure renders a blank screen with no retry.
                        searched = true
                        showError(diagnosableError("搜索失败", e))
                    } finally {
                        if (!isStaleSearchResult(gen, searchGen)) loading = false
                    }
                }
            }

            // 联想 debounce: auto-search 500ms after the last keystroke, reusing
            // the same Job-cancel + generation-counter guards as manual search.
            // Blank input never fires; the IME Search action fires immediately.
            // ⚠ 自动搜索**不写历史**（recordHistory = false）：只有按搜索键 / 点联想 /
            // 点历史 / 点热词 / 从结果里点歌才算"一次搜索"。
            fun scheduleSearchDebounce(text: String) {
                debounceJob?.cancel()
                if (text.isBlank()) return
                val snapshot = text
                debounceJob = scope.launch {
                    delay(500)
                    runSearch(snapshot, recordHistory = false)
                    debounceJob = null
                }
            }

            fun loadSearchGuess() {
                if (searchGuessLoading) return
                searchGuessLoading = true
                searchGuessError = null
                scope.launch {
                    try {
                        searchGuessSongs = VibeApi.randomSongs(6)
                        searchGuessError = null
                    } catch (e: Exception) {
                        searchGuessError = friendlyNetworkMessage(e)
                    } finally {
                        searchGuessLoading = false
                    }
                }
            }

            fun restorePosition(target: Song, gen: Int = playGen) {
                if (target.sourceId.isBlank()) return
                scope.launch(Dispatchers.IO) {
                    val saved = try {
                        QueueStore.loadPosition(context, playKey(target))
                    } catch (_: Exception) {
                        0L
                    }
                    if (saved <= 0L) return@launch
                    if (isStalePlayGen(gen, playGen)) return@launch
                    withContext(Dispatchers.Main) {
                        if (isStalePlayGen(gen, playGen)) return@withContext
                        val cc = controller ?: return@withContext
                        if (!isRestoreTargetCurrent(queue, currentIndex, target)) return@withContext
                        val dur = try {
                            cc.duration.takeIf { it != C.TIME_UNSET && it > 0 }
                                ?: (target.durationSec * 1000L)
                        } catch (_: Exception) {
                            target.durationSec * 1000L
                        }
                        val start = resolveMaterializePosition(saved, dur)
                        if (start > 0L) {
                            try {
                                cc.seekTo(start)
                            } catch (_: Exception) {
                                SilentFail.note("MainActivity.onCreate:723")
                            }
                        }
                    }
                }
            }

            fun playAt(list: List<Song>, index: Int) {
                val c = controller
                if (c == null) {
                    showError("播放器连接中，请稍候")
                    return
                }
                if (list.isEmpty()) {
                    showError("列表是空的，先搜一首吧")
                    return
                }
                val safeIndex = index.coerceIn(list.indices)
                val target = list[safeIndex]
                val online = isNetworkAvailable(context)
                playGen += 1
                val gen = playGen
                // Review item 5: gate + timeline items precomputed off-main
                // from one availability snapshot (no new network hops — pure
                // local disk/cache pass); transport applies back on main.
                scope.launch {
                    val avail = withContext(Dispatchers.IO) {
                        try {
                            buildOfflineAvailability(context, list)
                        } catch (_: Exception) {
                            OfflineAvailability()
                        }
                    }
                    if (isStalePlayGen(gen, playGen)) return@launch
                    if (!avail.isGatePlayable(target, online)) {
                        showError("无网络且未缓存")
                        return@launch
                    }
                    val items = withContext(Dispatchers.IO) {
                        list.map { it.toPlayMediaItem(context, avail) }
                    }
                    if (isStalePlayGen(gen, playGen)) return@launch
                    // PB-8：playGen 不覆盖 controller 重绑。息屏很久回前台时
                    // DisposableEffect 会 release 旧 controller 并新建（controllerGen += 1），
                    // playGen 却不变 —— 拿已 release 的实例调 setMediaItems 会抛
                    // IllegalStateException，用户看到"播放失败"。落地前确认还是同一个。
                    if (c !== controller) return@launch
                    try {
                        queue = list
                        timelineSongs = list
                        currentIndex = safeIndex
                        playerOrigin = if (screen is Screen.Player) playerOrigin else screen
                        c.setMediaItems(
                            items,
                            currentIndex,
                            0L
                        )
                        c.prepare()
                        c.play()
                        screen = Screen.Player
                        cacheTick += 1
                        // 2026-11-06 用户报：点歌单/搜索结果里的歌会从上次的播放点
                        // 续播（尤其被中途切走的歌，下次点开直接跳到断点）。
                        // 显式点选表达的是「我要听这首」，一律 0:00 起播；
                        // 续上次播放点只保留给冷启动恢复（ensureTimeline 的 restoreSaved）。
                        val snapshot = queue
                        val snapshotIndex = currentIndex
                        scope.launch {
                            try {
                                QueueStore.saveQueue(context, snapshot, snapshotIndex)
                            } catch (_: Exception) {
                                SilentFail.note("MainActivity.onCreate:786")
                            }
                        }
                    } catch (e: Exception) {
                        showError(diagnosableError("播放失败", e))
                    }
                }
            }

            fun persistQueue() {
                val snapshot = queue
                val snapshotIndex = currentIndex
                scope.launch {
                    try {
                        QueueStore.saveQueue(context, snapshot, snapshotIndex)
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:802")
                    }
                }
            }

            // Search-result tap: enqueue ONLY the tapped song right after the
            // current index (existing queue intact) and start it. Same
            // playGen + gate + availability-snapshot idiom as playAt, so
            // stale async landings and restore-position guards keep working.
            fun playSingleFromSearch(song: Song) {
                val c = controller
                if (c == null) {
                    showError("播放器连接中，请稍候")
                    return
                }
                // R4-A1 gate-before-clear: the search UI snapshot is captured
                // at tap time but only cleared on the path that will actually
                // start playback (gate passed + gen fresh). Tapping an
                // unplayable result offline returns below with the whole
                // snapshot intact, so Back lands on a restorable search page.
                // History chips + hotwords come from persisted stores and stay
                // either way.
                val searchSnapshot = SearchViewState(
                    query = query,
                    results = results,
                    total = total,
                    searched = searched,
                    liveQuery = liveQuery,
                    artistFilter = artistFilter,
                    suggestVisible = suggestVisible,
                    error = searchError
                )
                val online = isNetworkAvailable(context)
                playGen += 1
                val gen = playGen
                scope.launch {
                    // Pure placement first: the availability snapshot below
                    // covers the full NEW queue, so every timeline item
                    // resolves from one consistent pass (review item 5).
                    val placed = enqueueSingleAfterCurrent(queue, currentIndex, song)
                    val avail = withContext(Dispatchers.IO) {
                        try {
                            buildOfflineAvailability(context, placed.queue)
                        } catch (_: Exception) {
                            OfflineAvailability()
                        }
                    }
                    val stale = isStalePlayGen(gen, playGen)
                    val playable = avail.isGatePlayable(song, online)
                    // Pure gate-before-clear verdict under the same guards:
                    // only a fresh + playable tap may clear the snapshot.
                    val nextSearch = searchStateAfterPlayTap(
                        searchSnapshot,
                        gatePlayable = playable,
                        isStale = stale
                    )
                    if (stale) return@launch
                    if (!playable) {
                        showError("无网络且未缓存")
                        return@launch
                    }
                    // 「搜到了并点开听」= 最强意图信号。自动搜索不写历史，但这条要记，
                    // 否则"打完字直接点歌"的搜索会从历史里消失（2026-10-27 方案 A 配套）。
                    recordSearchKeyword(searchSnapshot.liveQuery)
                    val items = withContext(Dispatchers.IO) {
                        placed.queue.map { it.toPlayMediaItem(context, avail) }
                    }
                    if (isStalePlayGen(gen, playGen)) return@launch
                    query = nextSearch.query
                    results = nextSearch.results
                    total = nextSearch.total
                    searched = nextSearch.searched
                    liveQuery = nextSearch.liveQuery
                    artistFilter = nextSearch.artistFilter
                    suggestVisible = nextSearch.suggestVisible
                    searchError = nextSearch.error
                    debounceJob?.cancel()
                    try {
                        queue = placed.queue
                        timelineSongs = placed.queue
                        currentIndex = placed.index
                        playerOrigin = if (screen is Screen.Player) playerOrigin else screen
                        c.setMediaItems(
                            items,
                            currentIndex,
                            0L
                        )
                        c.prepare()
                        c.play()
                        screen = Screen.Player
                        cacheTick += 1
                        // 同上：搜索里点一首 = 从头听，不续旧进度。
                        persistQueue()
                    } catch (e: Exception) {
                        showError(diagnosableError("播放失败", e))
                    }
                }
            }

            // Lyrics batch: one-tap switch to the same song on another source
            // (netease/qq/kugou lyric coverage differs). Declared after
            // playSingleFromSearch (local funs resolve in order) and reuses
            // that search-tap path, so queue placement + gates stay identical.
            fun switchLyricSource() {
                val song = queue.getOrNull(currentIndex) ?: return
                if (lyricSwitching) return
                scope.launch {
                    lyricSwitching = true
                    try {
                        val kw = listOf(song.name, song.artist)
                            .filter { it.isNotBlank() }.joinToString(" ")
                        if (kw.isBlank()) {
                            showError("歌名未知，无法换源")
                            return@launch
                        }
                        val res = VibeApi.search(kw, 1, 20)
                        val alt = pickAlternateSource(res.list, song)
                        if (alt == null) showError("没找到这首歌的其他版本")
                        else playSingleFromSearch(alt)
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        showError(diagnosableError("换源失败", e))
                    } finally {
                        lyricSwitching = false
                    }
                }
            }

            fun persistPosition(force: Boolean = false, positionOverride: Long? = null) {
                val song = queue.getOrNull(currentIndex) ?: return
                if (song.sourceId.isBlank()) return
                val pos = positionOverride ?: try {
                    controller?.currentPosition ?: positionMs
                } catch (_: Exception) {
                    positionMs
                }
                if (pos <= 0L) return
                // CODE-7：两端都是内存值（lastSavedMs 不落盘、不跨进程），
                // 用 elapsedRealtime —— 用户改系统时间不会让节流失真。
                val now = android.os.SystemClock.elapsedRealtime()
                if (!force && !shouldSavePositionTick(now, lastSavedMs)) return
                lastSavedMs = now
                val key = playKey(song)
                scope.launch {
                    try {
                        QueueStore.savePosition(context, key, pos)
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:944")
                    }
                }
            }

            // Cold-start lazy materialization: the Activity queue (restored from
            // DataStore) is the source of truth; a fresh service player after
            // process death has an empty timeline. Fill it on demand so
            // Play/Next/Prev/seek/queue-tap recover audibly. Returns true when
            // the timeline was (re)built — caller then proceeds with its own
            // play/seek action. Saved position restores async via
            // restorePosition; callers that seek explicitly pass restoreSaved=false
            // to avoid a stale async seek overwriting their target.
            // Suspend: the MediaItem list is precomputed off-main from one
            // availability snapshot (review item 5); controller calls stay on
            // main. Callers must launch (see togglePlayPause/queueSeekTo).
            suspend fun ensureTimeline(
                c: MediaController,
                restoreSaved: Boolean = true,
                gen: Int = playGen
            ): Boolean {
                val count = try {
                    c.mediaItemCount
                } catch (_: Exception) {
                    0
                }
                if (!needsMaterialize(count, queue.size)) return false
                if (queue.isEmpty()) return false
                return try {
                    val idx = currentIndex.coerceIn(queue.indices)
                    val snapshot = queue
                    val items = withContext(Dispatchers.IO) {
                        val avail = try {
                            buildOfflineAvailability(context, snapshot)
                        } catch (_: Exception) {
                            OfflineAvailability()
                        }
                        snapshot.map { it.toPlayMediaItem(context, avail) }
                    }
                    // PB-8：IO hop 期间 controller 可能已被 release/重绑。
                    if (c !== controller) return false
                    c.setMediaItems(items, idx, 0L)
                    c.prepare()
                    if (restoreSaved) queue.getOrNull(idx)?.let { restorePosition(it, gen) }
                    true
                } catch (_: Exception) {
                    false
                }
            }

            fun togglePlayPause() {
                val c = controller
                if (c == null) {
                    showError("播放器连接中，请稍候")
                    return
                }
                scope.launch {
                    try {
                        ensureTimeline(c)
                        if (c.playbackState == Player.STATE_IDLE) c.prepare()
                        // 播完（ENDED）后 playWhenReady 仍是 true，play() 零变化 → 先归位。
                        if (needsRewindBeforePlay(c.playbackState)) c.seekToDefaultPosition()
                        if (c.isPlaying) c.pause() else c.play()
                    } catch (e: Exception) {
                        showError(diagnosableError("播放失败", e))
                    }
                }
            }

            /**
             * 自愈落地：把 [idx] 位置的本地项换成同一首的在线流并续播。
             *
             * [idx] / [expectedMediaId] 抓自错误回调，中间隔着 `isAudioFileIntact`
             * 的 IO hop —— 期间用户可能切了歌或删了该项。陈旧 idx 的后果（PB-5）：
             * (a) 把**别人**的位置替换成本曲 → 本曲重复、被点那首消失；
             * (b) 删项后 idx 越界 → 原来的 `setMediaItem` 兜底把整条时间线压缩成 1 首。
             * 所以落地前必须复核身份，不匹配就什么都不做（错误已经由 PlaybackService
             * 的跳歌/停手路径兜住，这里不是唯一出口）。
             */
            fun swapToStreamAndPlay(idx: Int, song: Song, expectedMediaId: String) {
                try {
                    val cc = controller ?: return
                    val nowIdx = try {
                        cc.currentMediaItemIndex
                    } catch (_: Exception) {
                        -1
                    }
                    val nowId = try {
                        cc.currentMediaItem?.mediaId.orEmpty()
                    } catch (_: Exception) {
                        ""
                    }
                    if (nowIdx != idx || nowId != expectedMediaId) {
                        // 可观察信号：跨 IO 间隙被用户操作打断，不是错误。
                        SilentFail.note("MainActivity.swapToStreamAndPlay:stale")
                        return
                    }
                    cc.replaceMediaItem(idx, song.toCachedMediaItem())
                    cc.prepare()
                    // 自愈是错误驱动的，不许把用户这几百毫秒里按下的暂停撤销。
                    if (playerWantsPlay(cc)) cc.play()
                } catch (_: Exception) {
                    SilentFail.note("MainActivity.onCreate:1020")
                }
            }

            fun redownloadSong(song: Song) {
                if (song.sourceId.isBlank()) return
                val key = playKey(song)
                if (key in redownloadedKeys) return
                if (!isNetworkAvailable(context)) return
                redownloadedKeys = redownloadedKeys + key
                scope.launch(Dispatchers.IO) {
                    val already = try {
                        OfflineStore.isDownloaded(context, song)
                    } catch (_: Exception) {
                        false
                    }
                    if (already) return@launch
                    try {
                        // CODE-3：下载核心只有一份（OfflineStore.downloadToStore）。
                        val ok = OfflineStore.downloadToStore(context, song)
                        withContext(Dispatchers.Main) {
                            if (ok) {
                                downloadedTick += 1
                                if (key in localFailCounts) {
                                    localFailCounts = localFailCounts - key
                                }
                                showError("已重新下载「${song.name}」")
                            } else {
                                showError(DOWNLOAD_SAVE_FAILED_MESSAGE)
                            }
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            showError(diagnosableError(DOWNLOAD_FAILED_PREFIX, e))
                        }
                    }
                }
            }

            fun cyclePlayMode() {
                try {
                    // 顺序与旧实现一致：先同步 controller，成功后才改状态（失败则模式不变）。
                    val next = playModeState.cycle { rs ->
                        controller?.let { c ->
                            c.repeatMode = rs.repeatMode
                            c.shuffleModeEnabled = rs.shuffleOn
                        }
                    }
                    scope.launch {
                        try {
                            val rs = next.toRepeatShuffle()
                            QueueStore.savePlayMode(context, rs.repeatMode, rs.shuffleOn)
                        } catch (_: Exception) {
                            SilentFail.note("MainActivity.onCreate:1079")
                        }
                    }
                } catch (e: Exception) {
                    showError(diagnosableError("切换模式失败", e))
                }
            }

            fun syncQueueFromController() {
                val c = controller ?: return
                try {
                    if (c.mediaItemCount == 0) {
                        queue = emptyList()
                        timelineSongs = emptyList()
                        currentIndex = 0
                        return
                    }
                    val tl = (0 until c.mediaItemCount).map {
                        songFromMediaItem(c.getMediaItemAt(it))
                    }
                    timelineSongs = tl
                    queue = mergeQueueDurations(queue, tl)
                    currentIndex = c.currentMediaItemIndex.coerceIn(0, c.mediaItemCount - 1)
                } catch (_: Exception) {
                    SilentFail.note("MainActivity.onCreate:1103")
                }
            }

            fun queueSeekTo(index: Int, skipPlayableCheck: Boolean = false) {
                val c = controller
                if (c == null) {
                    showError("播放器连接中，请稍候")
                    return
                }
                playGen += 1
                val gen = playGen
                scope.launch {
                    try {
                        ensureTimeline(c, restoreSaved = false, gen = gen)
                        if (c.mediaItemCount == 0) return@launch
                        val safeIndex = index.coerceIn(0, c.mediaItemCount - 1)
                        val target = queue.getOrNull(safeIndex)
                        if (!skipPlayableCheck && target != null) {
                            // Single-song gate off-main (review item 5).
                            val online = isNetworkAvailable(context)
                            val playable = withContext(Dispatchers.IO) {
                                try {
                                    buildOfflineAvailability(context, listOf(target))
                                        .isGatePlayable(target, online)
                                } catch (_: Exception) {
                                    online
                                }
                            }
                            if (isStalePlayGen(gen, playGen)) return@launch
                            if (!playable) {
                                showError("无网络且未缓存")
                                return@launch
                            }
                        }
                        if (isStalePlayGen(gen, playGen)) return@launch
                        // 0L = 从头开始。队列页点某一首与点歌单同义（2026-11-06
                        // 用户报"切回旧歌按旧进度播"），不再续上次播放点；这里
                        // 原来会 selectSeekRestoreTarget(...)?.let { restorePosition(...) }。
                        c.seekTo(safeIndex, 0L)
                        if (c.playbackState == Player.STATE_IDLE) c.prepare()
                        c.play()
                        currentIndex = safeIndex
                    } catch (e: Exception) {
                        showError(diagnosableError("切歌失败", e))
                    }
                }
            }

            fun queueRemoveAt(index: Int) {
                val c = controller
                if (c == null) {
                    showError("播放器连接中，请稍候")
                    return
                }
                // Invalidate any in-flight playAt / restorePosition seek: the
                // timeline it would land on no longer exists.
                playGen += 1
                scope.launch {
                    try {
                        ensureTimeline(c, restoreSaved = false)
                        val count = c.mediaItemCount
                        // 守卫必须在 materialize **之后**判：进程被杀后 countNow=0 而
                        // queue.size=1，原来的前置判断整条短路 → 唯一一首被删掉、队列空转。
                        if (count <= 1) {
                            showError("至少保留一首")
                            return@launch
                        }
                    val removedIdx = index.coerceIn(0, count - 1)
                    val curBefore = c.currentMediaItemIndex
                    val wasCurrent = removedPlayingItem(removedIdx, curBefore)
                    c.removeMediaItem(removedIdx)
                    syncQueueFromController()
                    if (wasCurrent && c.mediaItemCount > 0) {
                        // Fix: removing the playing item idled silently. Advance to the
                        // item that slid into the slot (the next song) and keep playing.
                        val nextIdx = nextIndexAfterRemove(count, removedIdx, curBefore)
                            .coerceIn(0, c.mediaItemCount - 1)
                        c.seekTo(nextIdx, 0L)
                        if (c.playbackState == Player.STATE_IDLE) c.prepare()
                        c.play()
                        currentIndex = c.currentMediaItemIndex
                    }
                    persistQueue()
                } catch (e: Exception) {
                    showError(diagnosableError("删除失败", e))
                    syncQueueFromController()
                }
                }
            }

            fun queueClearKeepCurrent() {
                val c = controller
                if (c == null) {
                    showError("播放器连接中，请稍候")
                    return
                }
                val countBefore = try {
                    c.mediaItemCount
                } catch (_: Exception) {
                    0
                }
                if (!needsMaterialize(countBefore, queue.size) && countBefore <= 1) {
                    showError("至少保留一首")
                    return
                }
                scope.launch {
                    try {
                        ensureTimeline(c, restoreSaved = false)
                        val count = try {
                            c.mediaItemCount
                        } catch (_: Exception) {
                            0
                        }
                        if (count <= 1) {
                            showError("至少保留一首")
                            return@launch
                        }
                        val cur = c.currentMediaItemIndex.coerceIn(0, count - 1)
                        if (cur < count - 1) c.removeMediaItems(cur + 1, count)
                        if (cur > 0) c.removeMediaItems(0, cur)
                        syncQueueFromController()
                        persistQueue()
                        showError("已清空，仅保留当前播放")
                    } catch (e: Exception) {
                        showError(diagnosableError("清空失败", e))
                        syncQueueFromController()
                    }
                }
            }

            fun clearMediaCache() {
                // Pause first so no new spans are written mid-eviction; the
                // pipeline itself stays intact (MediaCache.clear never releases
                // the live instance), so no rebuild or auto-resume is needed.
                try {
                    controller?.pause()
                } catch (_: Exception) {
                    SilentFail.note("MainActivity.onCreate:1245")
                }
                scope.launch(Dispatchers.IO) {
                    val ok = try {
                        MediaCache.clear(context)
                    } catch (_: Exception) {
                        false
                    }
                    // Page caches go too: a user-initiated clear must not leave
                    // hotspot payloads to resurface on the next cold start.
                    try {
                        HotspotStore.clear(context)
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:1258")
                    }
                    cacheTick += 1
                    withContext(Dispatchers.Main) {
                        if (ok) showError("已清理缓存")
                        else showError("清理失败，请重试")
                    }
                }
            }

            fun downloadSong(song: Song, silent: Boolean) {
                val key = offlineBaseName(song)
                if (key in downloadingIds) return
                if (!silent) downloadingIds = downloadingIds + key
                scope.launch(Dispatchers.IO) {
                    try {
                        if (OfflineStore.isDownloaded(context, song)) {
                            withContext(Dispatchers.Main) {
                                downloadingIds = downloadingIds - key
                                if (!silent) showError("已下载")
                            }
                            return@launch
                        }
                        // CODE-3：下载核心只有一份（OfflineStore.downloadToStore）。
                        val ok = OfflineStore.downloadToStore(context, song)
                        withContext(Dispatchers.Main) {
                            downloadingIds = downloadingIds - key
                            if (ok) {
                                downloadedTick += 1
                                val healedKey = playKey(song)
                                if (healedKey in localFailCounts) {
                                    localFailCounts = localFailCounts - healedKey
                                }
                                if (healedKey in redownloadedKeys) {
                                    redownloadedKeys = redownloadedKeys - healedKey
                                }
                                showError(
                                    if (silent) "常听歌曲已自动离线「${song.name}」"
                                    else "已下载，可离线播放"
                                )
                            } else if (!silent) {
                                showError(DOWNLOAD_SAVE_FAILED_MESSAGE)
                            }
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            downloadingIds = downloadingIds - key
                            if (!silent) {
                                showError(diagnosableError(DOWNLOAD_FAILED_PREFIX, e))
                            }
                        }
                    }
                }
            }

            fun maybeCountPlay(song: Song?) {
                // CODE-4：曲库身份 + "同一首只记一次"都走共享判据
                // （librarySongOrNull / VibeApi.shouldRecordOnce），
                // 不再和 maybeReportPlay 各写一遍同样的三条 if。
                val counted = librarySongOrNull(song) ?: return
                val key = playKey(counted)
                if (!VibeApi.shouldRecordOnce(key, lastCountedKey)) return
                lastCountedKey = key
                scope.launch(Dispatchers.IO) {
                    val count = try {
                        QueueStore.incrementPlayCount(context, key)
                    } catch (_: Exception) {
                        0
                    }
                    if (!shouldAutoSave(count)) return@launch
                    if (!isNetworkAvailable(context)) return@launch
                    val already = try {
                        OfflineStore.isDownloaded(context, counted)
                    } catch (_: Exception) {
                        false
                    }
                    if (already) return@launch
                    try {
                        // CODE-3：下载核心只有一份（OfflineStore.downloadToStore）。
                        if (OfflineStore.downloadToStore(context, counted)) {
                            withContext(Dispatchers.Main) {
                                downloadedTick += 1
                                showError("常听歌曲已自动离线「${counted.name}」")
                            }
                        }
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:1352")
                    }
                }
            }

            fun deleteOffline(meta: OfflineMeta) {
                scope.launch(Dispatchers.IO) {
                    val ok = try {
                        OfflineStore.delete(context, meta)
                    } catch (_: Exception) {
                        false
                    }
                    withContext(Dispatchers.Main) {
                        if (ok) {
                            downloadedTick += 1
                            val goneKey = playKey(meta.platform, meta.sourceId)
                            if (goneKey in localFailCounts) {
                                localFailCounts = localFailCounts - goneKey
                            }
                            if (goneKey in redownloadedKeys) {
                                redownloadedKeys = redownloadedKeys - goneKey
                            }
                            showError("已删除本地《${meta.name}》")
                        } else {
                            showError("删除失败")
                        }
                    }
                }
            }

            /**
             * 批量删除（多选 / 全部清除）。一次 IO 批量删，成功后**只弹一次**提示，
             * 只做一次 UI 刷新 —— 不再循环调 [deleteOffline]（那会每首弹一次 toast、
             * 每首触发一轮列表刷新）。单曲删除仍走 [deleteOffline]，行为不变。
             */
            fun deleteOfflineMany(metas: List<OfflineMeta>) {
                if (metas.isEmpty()) return
                scope.launch(Dispatchers.IO) {
                    var removed = 0
                    for (m in metas) {
                        val ok = try {
                            OfflineStore.delete(context, m)
                        } catch (_: Exception) {
                            false
                        }
                        if (ok) removed++
                    }
                    withContext(Dispatchers.Main) {
                        if (removed == 0) {
                            showError("删除失败")
                            return@withContext
                        }
                        downloadedTick += 1
                        val goneKeys = metas.map { playKey(it.platform, it.sourceId) }.toSet()
                        localFailCounts = localFailCounts - goneKeys
                        redownloadedKeys = redownloadedKeys - goneKeys
                        showError(
                            if (removed == metas.size) {
                                "已删除 $removed 首"
                            } else {
                                "已删除 $removed 首，${metas.size - removed} 首失败"
                            }
                        )
                    }
                }
            }

            /**
             * 会话终结的统一收尾（CODE-REVIEW-2026-10-28 SEC-1 + SEC-2）。
             *
             * 1) 同步关续期闸 + 清内存 CookieJar：否则在飞请求 401 后会拿残留的
             *    `VIBE_REFRESH` 续期成功、把新 token 写回磁盘 —— "退出登录"在下次
             *    冷启动时被静默撤销。
             * 2) 清本地凭据。
             * 3) 清本地搜索历史：这是"这个人查过什么"，不能随设备留给下一个账号
             *    （云端副本仍在服务端，同账号重登 pullAndMerge 会拉回来）。
             *
             * 所有"凭据已死"的路径都必须走这里，否则同一个泄漏会在别的分支复活。
             */
            suspend fun endLocalSession() {
                VibeApi.endSession()
                try {
                    AuthStore.clear(context)
                } catch (_: Exception) {
                    SilentFail.note("MainActivity.endLocalSession")
                }
                try {
                    SearchStore.clearHistory(context)
                } catch (_: Exception) {
                    SilentFail.note("MainActivity.endLocalSession.searchHistory")
                }
                searchHistory = emptyList()
                // 会话结束时列表也一起清了，失败态必须跟着清：否则换账号登录后
                // 会在空列表上继续显示上一个人的「加载失败」。
                favError = null
                historyError = null
                playlistsError = null
            }

            fun loadPlaylists(background: Boolean = false) {
                if (playlistsLoading) return
                if (currentUser == null) return
                if (!background) playlistsLoading = true
                scope.launch {
                    try {
                        playlists = VibeApi.myPlaylists()
                        playlistsError = null
                        playlistsLastLoaded = System.currentTimeMillis()
                        // 空 userId = 乐观恢复的临时态（/api/auth/me 还没回来），
                        // 不能用它当缓存键，否则会写出一条 uid 为空的脏记录。
                        currentUser?.userId?.takeIf { it.isNotBlank() }?.let { uid ->
                            HotspotStore.write(context, "playlists", encodePlaylists(uid, playlists))
                        }
                    } catch (e: AuthException) {
                        showError(e.message ?: "密码错/登录过期，请重登")
                        endLocalSession()
                        currentUser = null
                        playlists = emptyList()
                    } catch (e: Exception) {
                        // Background refresh failures stay silent when stale
                        // content keeps showing; foreground loads surface them
                        // with a diagnosable message (no silent failure).
                        // error 状态无条件记：有内容时 selectListState 返回 CONTENT，
                        // 失败行不会抢屏；只有列表真的空时才显示它。
                        playlistsError = friendlyNetworkMessage(e)
                        if (!background) {
                            showError(diagnosableError("歌单加载失败", e))
                        }
                    } finally {
                        if (!background) playlistsLoading = false
                    }
                }
            }

            fun loadSongs(pl: Playlist) {
                selectedPlaylist = pl
                playlistSongs = emptyList()
                songsLoading = true
                playlistSongsError = null
                songsJob?.cancel()
                songsGen += 1
                val gen = songsGen
                val plId = pl.id
                songsJob = scope.launch {
                    try {
                        val songs = VibeApi.playlistSongs(pl.id)
                        if (isStalePlaylistSongs(gen, songsGen, selectedPlaylist?.id, plId)) return@launch
                        playlistSongs = songs
                        songsLoadedFor = plId
                        playlistSongsError = null
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: AuthException) {
                        if (isStalePlaylistSongs(gen, songsGen, selectedPlaylist?.id, plId)) return@launch
                        showError(e.message ?: "密码错/登录过期，请重登")
                        endLocalSession()
                        currentUser = null
                    } catch (e: Exception) {
                        if (isStalePlaylistSongs(gen, songsGen, selectedPlaylist?.id, plId)) return@launch
                        playlistSongsError = diagnosableError("歌曲加载失败", e)
                        showError(diagnosableError("歌曲加载失败", e))
                    } finally {
                        if (!isStalePlaylistSongs(gen, songsGen, selectedPlaylist?.id, plId)) songsLoading = false
                    }
                }
            }

            // Recommend-source detail: PUBLIC detail path (guest OK server-side).
            // loadSongs above stays the self-playlist path (Mine lists only) —
            // the transient recommend:xxx id is never sent to it.
            fun loadRecommendSongs(recommendId: String, transient: Playlist) {
                selectedPlaylist = transient
                playlistSongs = emptyList()
                songsLoading = true
                playlistSongsError = null
                songsJob?.cancel()
                songsGen += 1
                val gen = songsGen
                val plId = transient.id
                songsJob = scope.launch {
                    try {
                        val songs = VibeApi.recommendDetailSongs("netease", recommendId)
                        if (isStalePlaylistSongs(gen, songsGen, selectedPlaylist?.id, plId)) return@launch
                        playlistSongs = songs
                        songsLoadedFor = plId
                        playlistSongsError = null
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: AuthException) {
                        if (isStalePlaylistSongs(gen, songsGen, selectedPlaylist?.id, plId)) return@launch
                        showError(e.message ?: "密码错/登录过期，请重登")
                        endLocalSession()
                        currentUser = null
                    } catch (e: Exception) {
                        if (isStalePlaylistSongs(gen, songsGen, selectedPlaylist?.id, plId)) return@launch
                        playlistSongsError = diagnosableError("歌曲加载失败", e)
                        showError(diagnosableError("歌曲加载失败", e))
                    } finally {
                        if (!isStalePlaylistSongs(gen, songsGen, selectedPlaylist?.id, plId)) songsLoading = false
                    }
                }
            }

            // ---- discover loaders (memory only; one Snackbar max on first load) ----
            fun noteDiscoverInitialFailure(e: Exception) {
                if (!discoverInitialErrorShown) {
                    discoverInitialErrorShown = true
                    showError(diagnosableError("发现页加载失败", e))
                }
            }

            fun loadDaily(
                refresh: Boolean = false,
                markLoading: Boolean = true,
                background: Boolean = false,
                onDone: () -> Unit = {}
            ) {
                if (markLoading) dailyLoading = true
                if (!background) dailyError = null
                scope.launch {
                    try {
                        val r = VibeApi.personalized(refresh)
                        dailySongs = r.songs
                        dailyReason = r.reason
                        dailyError = null
                        dailyLastLoaded = System.currentTimeMillis()
                        HotspotStore.write(context, "daily", encodeDaily(dailyReason, dailySongs))
                    } catch (e: Exception) {
                        if (!background) {
                            dailyError = friendlyNetworkMessage(e)
                            noteDiscoverInitialFailure(e)
                        }
                    } finally {
                        dailyLoading = false
                        dailySettled = true
                        onDone()
                    }
                }
            }

            fun loadGuess(
                markLoading: Boolean = true,
                background: Boolean = false,
                onDone: () -> Unit = {}
            ) {
                if (markLoading) guessLoading = true
                if (!background) guessError = null
                scope.launch {
                    try {
                        guessSongs = VibeApi.randomSongs(8)
                        guessError = null
                        guessLastLoaded = System.currentTimeMillis()
                        HotspotStore.write(context, "guess", songsToJson(guessSongs))
                    } catch (e: Exception) {
                        if (!background) {
                            guessError = friendlyNetworkMessage(e)
                            noteDiscoverInitialFailure(e)
                        }
                    } finally {
                        guessLoading = false
                        guessSettled = true
                        onDone()
                    }
                }
            }

            fun loadHot(
                markLoading: Boolean = true,
                background: Boolean = false,
                onDone: () -> Unit = {}
            ) {
                if (markLoading) hotLoading = true
                if (!background) hotError = null
                scope.launch {
                    try {
                        hotPlaylists = VibeApi.recommendPlaylists()
                        hotError = null
                        hotLastLoaded = System.currentTimeMillis()
                        HotspotStore.write(context, "hot", encodeRecommendPlaylists(hotPlaylists))
                    } catch (e: Exception) {
                        if (!background) {
                            hotError = friendlyNetworkMessage(e)
                            noteDiscoverInitialFailure(e)
                        }
                    } finally {
                        hotLoading = false
                        onDone()
                    }
                }
            }

            /**
             * 偶遇心动单曲：必须在 daily/guess 之后加载——要把它们已展示的 sourceId
             * 传给后端排除，否则首页会重复。
             *
             * @param excludeIds 首页其他区块已展示的 sourceId（调用方从当前 state 收集）
             */
            fun loadEncounter(
                excludeIds: Collection<String>,
                markLoading: Boolean = true,
                onDone: () -> Unit = {}
            ) {
                if (markLoading) encounterLoading = true
                encounterError = null
                scope.launch {
                    try {
                        encounterSongs = VibeApi.encounter(excludeIds).songs
                        encounterError = null
                    } catch (e: Exception) {
                        encounterError = friendlyNetworkMessage(e)
                    } finally {
                        encounterLoading = false
                        onDone()
                    }
                }
            }

            fun loadDiscover(isPullRefresh: Boolean = false) {
                val silent = isPullRefresh
                if (silent) discoverRefreshing = true
                var pending = 3
                fun oneDone() {
                    pending -= 1
                    if (pending > 0) return
                    if (silent) discoverRefreshing = false
                    if (dailySongs.isNotEmpty() ||
                        guessSongs.isNotEmpty() || hotPlaylists.isNotEmpty()
                    ) {
                        discoverLastLoaded = System.currentTimeMillis()
                    }
                    // 偶遇必须等 daily/guess 都回来再发（要拿它们已展示的 sourceId 去
                    // 后端排除），所以串行在 oneDone 的收尾里，不与前三个并发。
                    loadEncounter(
                        excludeIds = (dailySongs + guessSongs).map { it.sourceId },
                        markLoading = !silent
                    )
                }
                loadDaily(markLoading = !silent) { oneDone() }
                loadGuess(markLoading = !silent) { oneDone() }
                loadHot(markLoading = !silent) { oneDone() }
            }

            fun handleAuthLost(msg: String?, clearTokens: Boolean = true) {
                showError(msg ?: "密码错/登录过期，请重登")
                if (!clearTokens) return
                // 凭据已死：关闸 + 清凭据 + 清本地搜索历史（同一个收尾，别再分叉）。
                // endSession 必须**同步**先跑：放进 scope.launch 会留一个窗口，让这一瞬
                // 在飞的 401 用残留 cookie 续期成功。endLocalSession 内部再调一次是幂等的。
                VibeApi.endSession()
                scope.launch {
                    endLocalSession()
                    try {
                        QueueStore.saveAuthDiag(context, "ME_401_INVALID")
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:1615")
                    }
                }
                currentUser = null
                playlists = emptyList()
                favIds = emptySet()
                favSongs = emptyList()
                historyItems = emptyList()
                lastReportedKey = null
            }

            // 统一 API 动作的三段 catch 梯子（原本 17 处各抄一遍，见 ApiActionRunner）。
            // 不加 remember：它只持有两个回调、无自身状态，重建成本为零；用 remember
            // 反而会把首次组合的 showError / handleAuthLost 闭包固定住。
            val api = ApiActionRunner(
                scope = scope,
                onAuthLost = { msg, clearTokens -> handleAuthLost(msg, clearTokens) },
                onError = { showError(it) }
            )

            fun loadFavIds() {
                if (currentUser == null) return
                // 收藏 ID 只是角标依据：失败不打扰用户，只留诊断点（与旧行为一致）。
                api.launch("收藏 ID 加载失败", onFailure = { SilentFail.note("MainActivity.onCreate:1636") }) {
                    favIds = VibeApi.favIds()
                }
            }

            fun loadHistory() {
                if (currentUser == null) return
                if (historyLoading) return
                historyLoading = true
                api.launch(
                    "历史加载失败",
                    onFinally = { historyLoading = false },
                    onFailure = {
                        // 记进状态：断网时列表为空 + 有 error → 显示「加载失败/重试」，
                        // 而不是「还没有播放记录」（UI-1）。
                        historyError = friendlyNetworkMessage(it)
                        showError(diagnosableError("历史加载失败", it))
                    }
                ) {
                    historyItems = VibeApi.history(20)
                    historyError = null
                }
            }

            fun toggleFav(song: Song) {
                if (currentUser == null) {
                    goLogin()
                    return
                }
                if (song.sourceId.isBlank()) return
                if (song.sourceId in favBusy) return
                favBusy = favBusy + song.sourceId
                api.launch("收藏失败", onFinally = { favBusy = favBusy - song.sourceId }) {
                    val faved = VibeApi.toggleFavorite(song, VibeApi.newRequestId())
                    favIds = if (faved) favIds + song.sourceId else favIds - song.sourceId
                    favSongs = if (faved) {
                        if (favSongs.any { it.sourceId == song.sourceId }) favSongs
                        else favSongs + song
                    } else {
                        favSongs.filterNot { it.sourceId == song.sourceId }
                    }
                }
            }

            /** 批量取消收藏：后端一次删完，本地只做增量剔除，不整表重拉。 */
            fun removeFavBatch(sourceIds: List<String>) {
                if (currentUser == null) return goLogin()
                if (sourceIds.isEmpty()) return
                api.launch("批量取消收藏失败") {
                    val n = VibeApi.removeFavBatch(sourceIds)
                    val removed = sourceIds.toSet()
                    favIds = favIds - removed
                    favSongs = favSongs.filterNot { it.sourceId in removed }
                    showError(if (n > 0) "已取消收藏 $n 首" else "没有可取消的收藏")
                }
            }

            fun loadFavorites() {
                if (currentUser == null) return
                if (favLoading) return
                favLoading = true
                api.launch(
                    "收藏加载失败",
                    onFinally = { favLoading = false },
                    onFailure = {
                        favError = friendlyNetworkMessage(it)
                        showError(diagnosableError("收藏加载失败", it))
                    }
                ) {
                    favSongs = VibeApi.favList(200)
                    favError = null
                }
            }

            fun maybeReportPlay(song: Song?) {
                // CODE-4：曲库身份判据与计数共用（外部导入文件不是曲库歌曲：
                // 上报会把 content:// 路径写进「最近播放」）。
                val reported = librarySongOrNull(song) ?: return
                if (currentUser == null) return
                val key = playKey(reported)
                if (!VibeApi.shouldReportPlay(true, key, lastReportedKey)) return
                lastReportedKey = key
                scope.launch(Dispatchers.IO) {
                    try {
                        VibeApi.reportPlay(reported)
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:1719")
                    }
                    try {
                        withContext(Dispatchers.Main) {
                            if (currentUser != null) loadHistory()
                        }
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:1726")
                    }
                }
            }

            var pendingAddSong by remember { mutableStateOf<Song?>(null) }
            // 「其他版本」弹层：原版没有可播资源时用户主动打开（状态与请求在 AlternativesHost 内）
            var altSheetSong by remember { mutableStateOf<Song?>(null) }
            // 相似歌曲弹层（A1）：非空时显示 SimilarHost
            var similarSheetSong by remember { mutableStateOf<Song?>(null) }
            var addBusy by remember { mutableStateOf(false) }

            fun openAddSheet(song: Song) {
                if (currentUser == null) {
                    goLogin()
                    return
                }
                if (playlists.isEmpty() && !playlistsLoading) loadPlaylists()
                pendingAddSong = song
            }

            fun createPlaylistAction(name: String, description: String) {
                if (currentUser == null) {
                    goLogin()
                    return
                }
                api.launch("新建歌单失败") {
                    val r = VibeApi.createPlaylist(name, description)
                    showError(if (r.duplicate) "歌单已存在，已打开现有歌单" else "新建歌单成功")
                    loadPlaylists()
                }
            }

            fun renamePlaylistAction(pl: Playlist, name: String) {
                if (currentUser == null) {
                    goLogin()
                    return
                }
                api.launch("重命名失败") {
                    VibeApi.updatePlaylist(pl.id, name = name)
                    showError("重命名成功")
                    loadPlaylists()
                }
            }

            fun updateDescAction(pl: Playlist, description: String) {
                if (currentUser == null) {
                    goLogin()
                    return
                }
                api.launch("更新简介失败") {
                    VibeApi.updatePlaylist(pl.id, description = description)
                    showError("简介更新成功")
                    loadPlaylists()
                }
            }

            fun deletePlaylistAction(pl: Playlist) {
                if (currentUser == null) {
                    goLogin()
                    return
                }
                api.launch("删除失败") {
                    VibeApi.deletePlaylist(pl.id)
                    if (selectedPlaylist?.id == pl.id) {
                        selectedPlaylist = null
                        playlistSongs = emptyList()
                        playlistSongsError = null
                        if (screen is Screen.PlaylistDetail) screen = Screen.Mine
                    }
                    showError("已删除「${pl.name}」")
                    loadPlaylists()
                }
            }

            fun batchDeleteAction(ids: List<String>) {
                if (currentUser == null) {
                    goLogin()
                    return
                }
                if (ids.isEmpty()) return
                api.launch("批量删除失败") {
                    val n = VibeApi.deletePlaylists(ids)
                    if (selectedPlaylist?.id in ids) {
                        selectedPlaylist = null
                        playlistSongs = emptyList()
                        playlistSongsError = null
                        if (screen is Screen.PlaylistDetail) screen = Screen.Mine
                    }
                    showError("已删除 $n 个歌单")
                    loadPlaylists()
                }
            }

            fun movePlaylistAction(pl: Playlist, dir: Int) {
                if (currentUser == null) {
                    goLogin()
                    return
                }
                val idx = playlists.indexOfFirst { it.id == pl.id }
                val swap = idx + dir
                if (idx < 0 || swap !in playlists.indices) return
                val swapped = playlists.toMutableList().apply {
                    val tmp = this[idx]
                    this[idx] = this[swap]
                    this[swap] = tmp
                }
                playlists = swapped
                scope.launch {
                    try {
                        VibeApi.reorderPlaylists(swapped.map { it.id })
                    } catch (e: NetworkAuthException) {
                        handleAuthLost(e.message, clearTokens = false)
                        loadPlaylists()
                    } catch (e: AuthException) {
                        handleAuthLost(e.message)
                        loadPlaylists()
                    } catch (e: Exception) {
                        showError(diagnosableError("移动失败", e))
                        loadPlaylists()
                    }
                }
            }

            fun removeSongAction(song: Song) {
                val pl = selectedPlaylist
                if (currentUser == null) {
                    goLogin()
                    return
                }
                if (pl == null) return
                api.launch("删除歌曲失败") {
                    VibeApi.removeSongFromPlaylist(pl.id, song.sourceId)
                    showError("已从歌单删除《${song.name}》")
                    loadSongs(pl)
                    loadPlaylists()
                }
            }

            /**
             * 批量移除（歌单详情多选「移除」/ 清空歌单）。后端没有批量端点，只能循环调
             * remove-song；整批包在**一个** api.launch 里 —— 一次鉴权处理、一条提示。
             * 每首单独 try/catch 统计，避免一首失败就中断整批。
             */
            fun removeSongsAction(songs: List<Song>) {
                if (currentUser == null) {
                    goLogin()
                    return
                }
                val pl = selectedPlaylist ?: return
                // 唯一键是 (playlist_id, source_id)：重复的 sourceId 会被算成两次成功
                val targets = dedupeBySourceId(songs)
                if (targets.isEmpty()) return
                api.launch("移除歌曲失败") {
                    var ok = 0
                    var fail = 0
                    for (song in targets) {
                        try {
                            VibeApi.removeSongFromPlaylist(pl.id, song.sourceId)
                            ok++
                        } catch (e: Exception) {
                            // 鉴权失败 / 协程取消不能记成「这一首失败」：前者要交给
                            // 统一处理（清会话、回登录），后者必须原样抛出（结构化作废）。
                            if (e is CancellationException || e is AuthException ||
                                e is NetworkAuthException
                            ) {
                                throw e
                            }
                            fail++
                        }
                    }
                    showError(
                        if (fail == 0) "已从歌单移除 $ok 首" else "已移除 $ok 首，$fail 首失败"
                    )
                    // 部分成功也必须刷新，否则界面与后端不一致
                    loadSongs(pl)
                    loadPlaylists()
                }
            }

            fun importAction(source: String, id: String) {
                if (currentUser == null) {
                    goLogin()
                    return
                }
                api.launch("导入失败") {
                    val r = VibeApi.importPlaylist(source, id)
                    showError("成功导入${r.imported}/${r.total}首「${r.name}」")
                    loadPlaylists()
                }
            }

            // Treasure-cell tap: open the existing detail screen on a
            // transient (unimported) model — NO auto-import. Its 播放全部
            // row (playAt over the loaded list) syncs ALL songs into the
            // queue and starts playback without importing. Importing is an
            // explicit [加入我的歌单] tap on the detail page
            // (joinRecommendAsMine) or the detail overflow's 导入外部歌单
            // (importAction) — importPlaylist stays the single entry point.
            fun openRecommendPlaylist(pl: RecommendPlaylist) {
                if (currentUser == null) {
                    goLogin()
                    return
                }
                recommendImportId = pl.id
                val transient = recommendToPlaylist(pl)
                loadRecommendSongs(pl.id, transient)
                // 首页「推荐歌单」进来的详情，返回回首页，而不是落进我的歌单管理页。
                playlistOrigin = Screen.Discover
                screen = Screen.PlaylistDetail(transient)
            }

            // On-demand import for the unimported treasure detail: imports,
            // then lands on the real Mine detail (same selectOpenedRecommend
            // pick as the old import-then-open path).
            fun joinRecommendAsMine(recommendId: String, fallbackName: String) {
                if (currentUser == null) {
                    goLogin()
                    return
                }
                api.launch("导入失败") {
                    val before = playlists.map { it.id }.toSet()
                    val r = VibeApi.importPlaylist("netease", recommendId)
                    showError("成功导入${r.imported}/${r.total}首「${r.name}」")
                    try {
                        playlists = VibeApi.myPlaylists()
                        playlistsLastLoaded = System.currentTimeMillis()
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:1964")
                    }
                    val opened = selectOpenedRecommend(
                        before,
                        playlists,
                        r.name,
                        fallbackName
                    )
                    if (opened != null) {
                        recommendImportId = null
                        loadSongs(opened)
                        // 由「加入我的歌单」导入后落到的是我的歌单，返回回「我的」。
                        playlistOrigin = Screen.Mine
                        screen = Screen.PlaylistDetail(opened)
                    } else {
                        recommendImportId = null
                        loadPlaylists()
                        screen = Screen.Mine
                    }
                }
            }

            fun sharePlaylistText(text: String) {
                // C5-lite：分享面板拼装搬到 SystemSettings.kt；失败文案保持"分享失败"。
                shareText(context, text)?.let { showError(diagnosableError("分享失败", it)) }
            }


            fun addSongAction(pl: Playlist, song: Song) {
                if (currentUser == null) {
                    goLogin()
                    return
                }
                if (addBusy) return
                addBusy = true
                api.launch("加入歌单失败", onFinally = { addBusy = false }) {
                    val added = VibeApi.addSongToPlaylist(pl.id, song)
                    showError(
                        if (added) "已加入「${pl.name}」"
                        else "《${song.name}》已在「${pl.name}」中"
                    )
                    pendingAddSong = null
                    loadPlaylists()
                }
            }

            fun createAndAddAction(name: String, song: Song) {
                if (currentUser == null) {
                    goLogin()
                    return
                }
                if (addBusy) return
                addBusy = true
                api.launch("新建并加入失败", onFinally = { addBusy = false }) {
                    val r = VibeApi.createPlaylist(name, "")
                    val added = VibeApi.addSongToPlaylist(r.id, song)
                    showError(
                        if (added) "已新建「${r.name}」并加入"
                        else "《${song.name}》已在「${r.name}」中"
                    )
                    pendingAddSong = null
                    loadPlaylists()
                }
            }

            fun doLogin(username: String, password: String) {
                if (loginBusy) return
                if (username.isBlank() || password.isBlank()) {
                    showError("请输入用户名和密码")
                    return
                }
                loginBusy = true
                scope.launch {
                    try {
                        val r = VibeApi.login(username.trim(), password)
                        AuthStore.save(context, r.token, r.user.username, r.user.nickname, r.refreshToken)
                        currentUser = r.user
                        selectedPlaylist = null
                        playlistSongs = emptyList()
                        playlistSongsError = null
                        // 回被踢出去的那一页，而不是无条件跳「我的」
                        screen = loginReturnTo
                        loadPlaylists()
                        loadFavIds()
                        loadHistory()
                        try {
                            SearchHistorySync.pullAndMerge(context)?.let { searchHistory = it }
                        } catch (_: Exception) {
                            SilentFail.note("MainActivity.onCreate:2186")
                        }
                    } catch (e: AuthException) {
                        showError(e.message ?: "密码错/登录过期，请重登")
                    } catch (e: Exception) {
                        showError(diagnosableError("登录失败", e))
                    } finally {
                        loginBusy = false
                    }
                }
            }

            /** 进注册模式时问一次服务端要不要邀请码；失败按「不需要」处理（VibeApi 已兜底）。 */
            fun loadRegisterConfig() {
                api.launch("注册配置加载失败") { inviteCodeRequired = VibeApi.fetchRegisterConfig() }
            }

            fun doRegister(username: String, password: String, nickname: String, inviteCode: String) {
                if (loginBusy) return
                val invalid = RegisterRules.submitError(username, password, inviteCode, inviteCodeRequired)
                if (invalid != null) {
                    showError(invalid)
                    return
                }
                loginBusy = true
                scope.launch {
                    try {
                        val r = VibeApi.register(
                            username.trim(),
                            password,
                            nickname.trim().ifBlank { null },
                            inviteCode.trim().ifBlank { null }
                        )
                        AuthStore.save(context, r.token, r.user.username, r.user.nickname, r.refreshToken)
                        currentUser = r.user
                        selectedPlaylist = null
                        playlistSongs = emptyList()
                        playlistSongsError = null
                        screen = loginReturnTo
                        showError("注册成功，已自动登录")
                        loadPlaylists()
                        loadFavIds()
                        loadHistory()
                        try {
                            SearchHistorySync.pullAndMerge(context)?.let { searchHistory = it }
                        } catch (_: Exception) {
                            SilentFail.note("MainActivity.onCreate:2229")
                        }
                    } catch (e: AuthException) {
                        showError(e.message ?: "密码错/登录过期，请重登")
                    } catch (e: Exception) {
                        showError(diagnosableError("注册失败", e))
                    } finally {
                        loginBusy = false
                    }
                }
            }

            fun doChangePassword(oldPassword: String, newPassword: String) {
                if (currentUser == null) {
                    goLogin()
                    return
                }
                if (newPassword.length < 8) {
                    showError("新密码至少8位")
                    return
                }
                api.launch("改密失败") {
                    VibeApi.changePassword(oldPassword, newPassword)
                    showError("密码修改成功")
                }
            }

            fun doUpdateProfile(nickname: String?, gender: String?, birthday: String?) {
                if (currentUser == null) {
                    goLogin()
                    return
                }
                api.launch("改资料失败") {
                    currentUser = VibeApi.updateProfile(nickname, gender, birthday)
                    try {
                        // 只改昵称一个键：load()+save() 整体回写会覆盖期间轮转的 token。
                        AuthStore.updateNickname(context, currentUser?.nickname.orEmpty())
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:2282")
                    }
                    showError("资料已更新")
                }
            }

            fun doUploadImage(bytes: ByteArray, filename: String, mime: String, bg: Boolean) {
                if (currentUser == null) {
                    goLogin()
                    return
                }
                scope.launch(Dispatchers.IO) {
                    try {
                        val res = if (bg) {
                            VibeApi.uploadBgImage(bytes, filename, mime)
                        } else {
                            VibeApi.uploadAvatar(bytes, filename, mime)
                        }
                        val refreshed = try {
                            VibeApi.me()
                        } catch (_: Exception) {
                            res.user
                        }
                        withContext(Dispatchers.Main) {
                            if (refreshed != null) currentUser = refreshed
                            showError(if (bg) "背景已更新" else "头像已更新")
                        }
                    } catch (e: NetworkAuthException) {
                        withContext(Dispatchers.Main) {
                            handleAuthLost(e.message, clearTokens = false)
                        }
                    } catch (e: AuthException) {
                        withContext(Dispatchers.Main) {
                            handleAuthLost(e.message)
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            showError(diagnosableError("上传失败", e))
                        }
                    }
                }
            }

            fun doRemoveHistory(sourceIds: List<String>, clearAll: Boolean) {
                if (currentUser == null) {
                    goLogin()
                    return
                }
                if (sourceIds.isEmpty()) return
                api.launch("删除历史失败") {
                    VibeApi.removeHistory(sourceIds)
                    historyItems = historyItems.filterNot { it.song.sourceId in sourceIds.toSet() }
                    showError(if (clearAll) "已清空播放历史" else "已删除")
                }
            }

            fun doLogout() {
                // 同步先关会话闸（清 CookieJar + 置"已登出"），再走网络登出。
                // 顺序反了就会给在飞请求留窗口：它 401 后用残留的 VIBE_REFRESH
                // 续期成功、把新 token 写回磁盘，下次冷启动静默登回原账号。
                VibeApi.endSession()
                scope.launch {
                    try {
                        VibeApi.logoutBestEffort()
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:2358")
                    }
                    try {
                        AuthStore.clear(context)
                    } catch (e: Exception) {
                        showError(diagnosableError("退出失败", e))
                        return@launch
                    }
                    // 搜索历史是"这个人查过什么"，不能留给下一个账号：
                    // 云端副本仍在服务端，同账号下次登录 pullAndMerge 会拉回来。
                    try {
                        SearchStore.clearHistory(context)
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.doLogout.searchHistory")
                    }
                    searchHistory = emptyList()
                    recordAuthDiag("USER_LOGOUT")
                    currentUser = null
                    playlists = emptyList()
                    selectedPlaylist = null
                    playlistSongs = emptyList()
                    playlistSongsError = null
                    favIds = emptySet()
                    favBusy = emptySet()
                    favSongs = emptyList()
                    historyItems = emptyList()
                    lastReportedKey = null
                    loginInitialRegister = false
                    goLogin()
                }
            }

            val photoPicker = rememberLauncherForActivityResult(
                ActivityResultContracts.GetContent()
            ) { uri: Uri? ->
                val target = uploadTarget
                uploadTarget = null
                if (uri == null || target == null) return@rememberLauncherForActivityResult
                scope.launch(Dispatchers.IO) {
                    try {
                        val cr = context.contentResolver
                        val mime = try {
                            cr.getType(uri)
                        } catch (_: Exception) {
                            null
                        }.orEmpty().ifBlank { "image/jpeg" }
                        val bytes = cr.openInputStream(uri)?.use { it.readBytes() }
                            ?: throw RuntimeException("无法读取图片")
                        if (bytes.size > 2 * 1024 * 1024) {
                            throw RuntimeException("图片不能超过 2MB")
                        }
                        val ext = when {
                            mime.contains("png") -> "png"
                            mime.contains("webp") -> "webp"
                            mime.contains("gif") -> "gif"
                            else -> "jpg"
                        }
                        withContext(Dispatchers.Main) {
                            doUploadImage(bytes, "upload.$ext", mime, bg = target == "bg")
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            showError(diagnosableError("读取图片失败", e))
                        }
                    }
                }
            }

            DisposableEffect(context, controllerGen) {
                val builtGen = controllerGen
                val sessionToken = SessionToken(
                    context,
                    ComponentName(context, PlaybackService::class.java)
                )
                val future = MediaController.Builder(context, sessionToken).buildAsync()
                val listener = object : Player.Listener {
                    override fun onIsPlayingChanged(playing: Boolean) {
                        isPlaying = playing
                        if (playing) {
                            try {
                                if (controller?.currentMediaItem?.mediaId.orEmpty()
                                        .startsWith("local:")
                                ) {
                                    val s = try {
                                        controller?.currentMediaItem?.let {
                                            songFromMediaItem(it)
                                        }
                                    } catch (_: Exception) {
                                        null
                                    }
                                    if (s != null && s.sourceId.isNotBlank()) {
                                        val k = playKey(s)
                                        if (k in localFailCounts) {
                                            localFailCounts = localFailCounts - k
                                        }
                                    }
                                }
                            } catch (_: Exception) {
                                SilentFail.note("MainActivity.onCreate:2448")
                            }
                        } else {
                            persistPosition(force = true)
                        }
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        val c = controller ?: return
                        // 纯观察：AUTO 切轨时上一首若明显没放到结尾（提前 EOF / 静默截断，
                        // 没有任何 onPlayerError），记一条。用于区分"出错被跳"（error:…@pos/dur）
                        // 与"上游把流截断当正常结束"。positionMs/durationMs 此刻仍是上一首的值。
                        // 提前 EOF 观察 + 坏本地副本自愈（细节见 AudioIntegrity.kt）
                        observeEarlyAutoAndMaybePurge(
                            context, scope, reason, positionMs, durationMs
                        ) { queue.getOrNull(currentIndex) }
                        if (queue.isEmpty() && c.mediaItemCount > 0) {
                            val rebuilt =
                                (0 until c.mediaItemCount).map { songFromMediaItem(c.getMediaItemAt(it)) }
                            timelineSongs = rebuilt
                            if (rebuilt.isNotEmpty()) {
                                queue = rebuilt
                                currentIndex = c.currentMediaItemIndex.coerceIn(rebuilt.indices)
                            } else {
                                currentIndex = c.currentMediaItemIndex
                            }
                        } else {
                            currentIndex = c.currentMediaItemIndex
                        }
                        positionMs = c.currentPosition
                        durationMs = c.duration.takeIf { it != C.TIME_UNSET } ?: 0L
                        // 手动 ⏭/⏮ 一律从 0:00 开始：这里原来会 `restorePosition(queue[currentIndex])`
                        // 把目标曲上次的播放点续上（队尾回绕时就是"又播回以前那首歌、还从
                        // 上次的位置接着播"）。2026-11-06 起口径统一：「续上次播放点」只属于
                        // **冷启动恢复**；手动切歌、点歌单、点队列、换源一律从 0 开始。
                        // 外部音频（content:// 一次性授权）不落盘：下次启动已无读权限，
                        // 存下来只会让「恢复上次队列」点播必失败。跳过保存时，磁盘上
                        // 保留的仍是用户原来的歌单，重启后还能回到那个歌单。
                        val externalNow = LocalAudioIntent.isExternal(c.currentMediaItem?.mediaId)
                        if (queue.isNotEmpty() && !externalNow) {
                            val snapshot = queue
                            val snapshotIndex = currentIndex
                            scope.launch {
                                try {
                                    QueueStore.saveQueue(context, snapshot, snapshotIndex)
                                } catch (_: Exception) {
                                    SilentFail.note("MainActivity.onCreate:2483")
                                }
                            }
                        }
                        if (c.playbackState == Player.STATE_READY || c.isPlaying) {
                            try {
                                // CODE-1：这里原来是 `c.currentMediaItem!!` —— 队列空
                                // （服务端被系统重建、时间线还没物化）时 NPE 被外层
                                // catch 吞掉，播放计数与上报静默丢失。取不到就跳过。
                                val started = queue.getOrNull(currentIndex)
                                    ?: c.currentMediaItem?.let { songFromMediaItem(it) }
                                maybeCountPlay(started)
                                maybeReportPlay(started)
                            } catch (_: Exception) {
                                SilentFail.note("MainActivity.onCreate:2494")
                            }
                        }
                    }

                    override fun onPlaybackStateChanged(state: Int) {
                        if (state != Player.STATE_READY) return
                        val c = controller ?: return
                        try {
                            val started = queue.getOrNull(c.currentMediaItemIndex)
                                ?: c.currentMediaItem?.let { songFromMediaItem(it) }
                            maybeCountPlay(started)
                            maybeReportPlay(started)
                        } catch (_: Exception) {
                            SilentFail.note("MainActivity.onCreate:2508")
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        val c = controller
                        val mediaId = try {
                            c?.currentMediaItem?.mediaId.orEmpty()
                        } catch (_: Exception) {
                            ""
                        }
                        val online = isNetworkAvailable(context)
                        if (LocalAudioIntent.isExternal(mediaId)) {
                            // 外部导入文件（微信「用其他应用打开」）：没有可回退的流地址，
                            // 也不归离线自愈管 —— 别去删用户的文件，也别拿文件 URI 去拼流地址。
                            showError("这个音频文件播放失败（可能已移动或没有读取权限）")
                            return
                        }
                        when (localErrorDecision(mediaId, online)) {
                            LocalErrorAction.DELETE_AND_STREAM -> {
                                val song = try {
                                    c?.currentMediaItem?.let { songFromMediaItem(it) }
                                } catch (_: Exception) {
                                    null
                                }
                                if (song == null || song.sourceId.isBlank()) {
                                    val hasNext = try {
                                        c?.hasNextMediaItem() == true
                                    } catch (_: Exception) {
                                        false
                                    }
                                    showError(
                                        skipErrorToast(
                                            null,
                                            error.errorCodeName,
                                            inferSkipOutcome(PlaybackService.lastSkipOutcome, hasNext)
                                        )
                                    )
                                    return
                                }
                                val key = playKey(song)
                                val fails = (localFailCounts[key] ?: 0) + 1
                                // 这里曾有第三个状态：fails 越线后只弹"联网后重新下载"
                                // 就 return —— 不删、不转在线、不重下，而文案承诺的事
                                // 从未发生（PB-2）。越线判定已下移到 healAction（探针
                                // 不可信 → 强制删），这里不再有"什么都不做"的分支。
                                val idx = try {
                                    c?.currentMediaItemIndex ?: 0
                                } catch (_: Exception) {
                                    0
                                }
                                // Review item 5: intact-file probe off-main.
                                scope.launch {
                                    val fileValid = withContext(Dispatchers.IO) {
                                        try {
                                            OfflineStore.isAudioFileIntact(context, song)
                                        } catch (_: Exception) {
                                            false
                                        }
                                    }
                                    when (healAction(fileValid, fails, online)) {
                                    HealAction.KEEP_STREAM_ONCE -> {
                                        localFailCounts = localFailCounts + (key to fails)
                                        swapToStreamAndPlay(idx, song, mediaId)
                                        showError(
                                            if (fileValid) "本次在线播放"
                                            else "本地播放异常，已转在线；下次还坏再删"
                                        )
                                    }
                                    HealAction.DELETE_AND_STREAM -> {
                                        // 文件马上被删：计数属于旧文件，清掉。
                                        // 重下若又是个坏文件，会重新攒满一轮预算，
                                        // 而不是"第一次失败就立刻再删"。
                                        localFailCounts = localFailCounts - key
                                        scope.launch(Dispatchers.IO) {
                                            try {
                                                OfflineStore.delete(
                                                    context,
                                                    OfflineMeta.of(song, 0L)
                                                )
                                            } catch (_: Exception) {
                                                SilentFail.note("MainActivity.onCreate:2580")
                                            }
                                            withContext(Dispatchers.Main) {
                                                downloadedTick += 1
                                                swapToStreamAndPlay(idx, song, mediaId)
                                                redownloadSong(song)
                                            }
                                        }
                                        showError("本地文件已损坏已删除，转在线播放")
                                    }
                                    HealAction.ERROR_MESSAGE -> {
                                        // 防御分支：healAction 只在 online 时被调用，
                                        // 正常不可达（离线 local 已在上面 ERROR_MESSAGE
                                        // 分支返回）。保留只为穷尽 when，文案不承诺重下。
                                        showError("本地文件已损坏，无法播放")
                                    }
                                }
                                }
                            }
                            LocalErrorAction.ERROR_MESSAGE -> {
                                // 离线：前进由 PlaybackService 单属主负责（PB-1），
                                // Activity 只报告。文案不再承诺"联网后重新下载"
                                // （离线时没人会去重下），只陈述当下事实。
                                showError("本地文件已损坏，离线无法播放")
                            }
                            LocalErrorAction.SKIP -> {
                                // Single owner: PlaybackService already jumps to
                                // the next offline-playable item (or stops) on
                                // IO — the Activity only reports, never seeks
                                // or stops here, or the queue burns twice.
                                // Target recomputed off-main from one snapshot
                                // purely to pick the toast (zero main-thread I/O).
                                if (c != null && !isNetworkAvailable(context)) {
                                    val q = queue
                                    val from = try {
                                        c.currentMediaItemIndex
                                    } catch (_: Exception) {
                                        currentIndex
                                    }
                                    val repeatAll = try {
                                        c.repeatMode == Player.REPEAT_MODE_ALL
                                    } catch (_: Exception) {
                                        playModeState.repeatsAll()
                                    }
                                    scope.launch {
                                        val target = withContext(Dispatchers.IO) {
                                            try {
                                                val avail = buildOfflineAvailability(context, q)
                                                selectNextOfflineIndex(
                                                    q,
                                                    from,
                                                    isPlayable = { idx ->
                                                        q.getOrNull(idx)?.let {
                                                            avail.isOfflinePlayable(it)
                                                        } ?: false
                                                    },
                                                    repeatAll = repeatAll
                                                )
                                            } catch (_: Exception) {
                                                -1
                                            }
                                        }
                                        if (target < 0) {
                                            showError("离线可播已播完")
                                        }
                                    }
                                    return
                                }
                                val title = try {
                                    c?.currentMediaItem?.mediaMetadata?.title
                                } catch (_: Exception) {
                                    null
                                }
                                val hasNext = try {
                                    c?.hasNextMediaItem() == true
                                } catch (_: Exception) {
                                    false
                                }
                                val reported = PlaybackService.lastSkipOutcome
                                val errorName = error.errorCodeName
                                val titleText = title?.toString()
                                val probeSong = queue.getOrNull(currentIndex)
                                scope.launch {
                                    // Offline + partial cache: CacheDataSource served cached bytes then
                                    // hit a hole the unreachable upstream couldn't fill (probe off-main).
                                    val partialOffline = withContext(Dispatchers.IO) {
                                        try {
                                            !online &&
                                                probeSong != null &&
                                                MediaCache.cachedBytes(
                                                    context,
                                                    probeSong.streamUrl()
                                                ) > 0
                                        } catch (_: Exception) {
                                            false
                                        }
                                    }
                                    if (partialOffline) {
                                        showError("该歌曲未缓存完整，请联网后完整播一次")
                                    } else {
                                        // Toast follows the service's actual outcome (same-track
                                        // retry may still succeed; queue-end/melt-down stops):
                                        // fall back to hasNext only when the service never
                                        // recorded one for this error.
                                        showError(
                                            skipErrorToast(
                                                titleText,
                                                errorName,
                                                inferSkipOutcome(reported, hasNext)
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                future.addListener(
                    {
                        try {
                            val c = future.get()
                            if (builtGen != controllerGen) {
                                try {
                                    c.release()
                                } catch (_: Exception) {
                                    SilentFail.note("MainActivity.onCreate:2700")
                                }
                                return@addListener
                            }
                            c.addListener(listener)
                            isPlaying = c.isPlaying
                            if (queue.isEmpty() && c.mediaItemCount > 0) {
                                val rebuilt =
                                    (0 until c.mediaItemCount).map { songFromMediaItem(c.getMediaItemAt(it)) }
                                timelineSongs = rebuilt
                                if (rebuilt.isNotEmpty()) {
                                    queue = rebuilt
                                    currentIndex = c.currentMediaItemIndex.coerceIn(rebuilt.indices)
                                } else {
                                    currentIndex = c.currentMediaItemIndex
                                }
                            } else {
                                currentIndex = c.currentMediaItemIndex
                            }
                            controller = c
                            scope.launch {
                                try {
                                    val rs = QueueStore.loadPlayMode(context)
                                    try {
                                        c.repeatMode = rs.repeatMode
                                        c.shuffleModeEnabled = rs.shuffleOn
                                    } catch (_: Exception) {
                                        SilentFail.note("MainActivity.onCreate:2727")
                                    }
                                    playModeState.restore(rs)
                                } catch (_: Exception) {
                                    SilentFail.note("MainActivity.onCreate:2731")
                                }
                            }
                        } catch (e: Exception) {
                            if (builtGen != controllerGen) return@addListener
                            showError(
                                controllerFailureMessage(
                                    e.message ?: e.javaClass.simpleName
                                )
                            )
                        }
                    },
                    MoreExecutors.directExecutor()
                )
                onDispose {
                    try {
                        persistPosition(force = true)
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:2749")
                    }
                    if (future.isDone) {
                        try {
                            future.get().let {
                                it.removeListener(listener)
                                it.release()
                            }
                        } catch (_: Exception) {
                            SilentFail.note("MainActivity.onCreate:2758")
                        }
                    } else {
                        future.cancel(true)
                    }
                }
            }

            // Foreground reconnect: after 30+ min background the bound
            // controller may point at a dead session (binder died with the
            // service process) while non-null, so every button silently
            // no-ops. Probe cheaply on ON_START; on failure release + bump
            // the generation so the effect above rebinds to the live
            // session. Audible recovery after rebind is ensureTimeline's job
            // (QueueStore snapshot), called by every transport entry point.
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val obs = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_START) {
                        // 用户可能刚从系统设置页回来（改了白名单/自启动）→ 重新读状态
                        refreshKeepAlive()
                        // 焦点被拒提示（round6 专项）：有一轮"被其他应用占用焦点"的
                        // 自动补试正在进行且当前仍未出声 → 提示一次，消除"点了没反应"
                        // 的困惑。服务端补试阶梯（见 nextFocusRetryIndex，≈10 分钟窗口）
                        // 会继续自动接上；期间用户任意时刻再点播放键会即时重置为新一轮。
                        if (PlaybackService.focusRetryActive) {
                            val focusSilent = try {
                                controller?.isPlaying != true
                            } catch (_: Exception) {
                                true
                            }
                            if (focusSilent) {
                                showError("播放被其他应用占用音频，正在自动重试…")
                            }
                        }
                        val c = controller
                        val probeFailed = if (c == null) false
                        else try {
                            c.playbackState
                            c.mediaItemCount
                            false
                        } catch (_: Exception) {
                            true
                        }
                        if (shouldReconnectController(c == null, probeFailed)) {
                            try {
                                c?.release()
                            } catch (_: Exception) {
                                SilentFail.note("MainActivity.onCreate:2806")
                            }
                            controller = null
                            controllerGen += 1
                        }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(obs)
                onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
            }

            LaunchedEffect(Unit) {
                VibeApi.init(context)
                try {
                    val now = System.currentTimeMillis()
                    val deadline = try {
                        QueueStore.loadSleepDeadline(context)
                    } catch (_: Exception) {
                        0L
                    }
                    val legacy = try {
                        QueueStore.loadSleepMinutes(context)
                    } catch (_: Exception) {
                        0
                    }
                    val restored = resolveSleepRestore(deadline, legacy, now)
                    if (restored.deadlineMs <= 0L) {
                        sleepMinutes = 0
                        sleepDeadlineMs = 0L
                        sleepLeftSec = 0L
                    } else if (deadline > now) {
                        sleepMinutes = restored.minutes
                        sleepDeadlineMs = restored.deadlineMs
                        sleepLeftSec = restored.leftSec
                    } else {
                        // Legacy minutes with no live deadline: restart one
                        // fresh full-length window and persist deadline form.
                        setSleep(restored.minutes)
                        sleepLeftSec = restored.leftSec
                    }
                } catch (_: Exception) {
                    SilentFail.note("MainActivity.onCreate:2847")
                }
                try {
                    searchSort = SearchStore.loadSort(context)
                } catch (_: Exception) {
                    SilentFail.note("MainActivity.onCreate:2852")
                }
                try {
                    searchHistory = SearchStore.loadHistory(context)
                } catch (_: Exception) {
                    SilentFail.note("MainActivity.onCreate:2857")
                }
                // 热搜云端同步：失败沿用本地 SEARCH_HOTWORDS，不打断启动
                scope.launch {
                    try {
                        val remote = VibeApi.hotwords()
                        if (remote.isNotEmpty()) cloudHotwords = remote
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:2865")
                    }
                }
                // 恢复态重跑上一次查询：不是用户搜索，不写历史（否则每次冷启动都往云端推一遍）
                if (shouldAutoSearchOnLaunch(query)) runSearch(query, recordHistory = false)
                loadSearchGuess()
                // Self-update: once per cold start + 24h throttle; silent unless newer.
                updater.checkOnLaunch()
                // Restore last queue (no autoplay: user taps to play).
                try {
                    val (saved, savedIndex) = QueueStore.loadQueue(context)
                    if (queue.isEmpty() && saved.isNotEmpty()) {
                        val c = controller
                        if (c == null || c.mediaItemCount == 0) {
                            queue = saved
                            currentIndex = savedIndex.coerceIn(saved.indices)
                        }
                    }
                } catch (_: Exception) {
                    SilentFail.note("MainActivity.onCreate:2923")
                }
                // Token restore + validate via /api/auth/me.
                // First-run gate: blank token + never launched -> Login screen
                // (guest stays an explicit 先逛逛 choice, not the default).
                try {
                    val snap = AuthStore.load(context)
                    val launchedBefore = try {
                        QueueStore.loadHasLaunchedBefore(context)
                    } catch (_: Exception) {
                        false
                    }
                    when (decideStartRoute(snap.token.isBlank(), launchedBefore)) {
                        StartRoute.LOGIN -> goLogin()
                        StartRoute.SEARCH_GUEST -> screen = Screen.Discover
                        StartRoute.RESTORE -> Unit
                    }
                    if (snap.token.isBlank()) {
                        recordAuthDiag("NO_TOKEN")
                    } else {
                        // 本地先亮：有 token 就按缓存昵称立即把登录态显示出来，
                        // /api/auth/me 只做后台校正。冷启动最慢的一段是 me() 的
                        // 公网往返（线上实测 0.2~1.4s，弱网更久），让用户先看到
                        // 自己，比等校验回来再从「未登录」跳变好得多。
                        // 若 token 其实已失效，下面的 ME_401_INVALID 会立刻纠正。
                        if (snap.nickname.isNotBlank()) {
                            currentUser = LoggedInUser("", snap.username, snap.nickname, "")
                        }
                        var restored: LoggedInUser? = null
                        var settledError: Exception? = null
                        var invalidCredential = false
                        var retried = false
                        while (true) {
                            try {
                                restored = VibeApi.me()
                                settledError = null
                                break
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: AuthException) {
                                invalidCredential = true
                                settledError = e
                                break
                            } catch (e: Exception) {
                                settledError = e
                                val networkFail = e is NetworkAuthException ||
                                    mapAuthFailureToCode(e) == "ME_NETWORK"
                                if (!retried && networkFail) {
                                    retried = true
                                    try {
                                        // 1.5s 足够覆盖「刚解锁/刚切网」的抖动；
                                        // 原来的 3s 让失败路径白等一轮，用户感知更差。
                                        delay(1500)
                                    } catch (ce: CancellationException) {
                                        throw ce
                                    }
                                    continue
                                }
                                break
                            }
                        }
                        when {
                            invalidCredential -> {
                                endLocalSession()
                                currentUser = null
                                showError(
                                    settledError?.message ?: "密码错/登录过期，请重登"
                                )
                                recordAuthDiag("ME_401_INVALID")
                            }
                            settledError == null -> {
                                if (restored != null) {
                                    currentUser = restored
                                    loadFavIds()
                                    loadHistory()
                                    try {
                                        SearchHistorySync.pullAndMerge(context)?.let { searchHistory = it }
                                    } catch (_: Exception) {
                                        SilentFail.note("MainActivity.onCreate:2995")
                                    }
                                    recordAuthDiag("OK")
                                } else {
                                    // Guest-null: transient guest response, keep stored
                                    // token; only 401/AuthException owns clearing.
                                    currentUser = null
                                    recordAuthDiag("ME_GUEST")
                                }
                            }
                            else -> {
                                // Network or server issue: keep token, stay guest for now.
                                currentUser = null
                                showError(diagnosableError("登录态恢复失败", settledError))
                                recordAuthDiag(mapAuthFailureToCode(settledError))
                            }
                        }
                    }
                    try {
                        QueueStore.saveHasLaunchedBefore(context)
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:3019")
                    }
                } catch (e: Exception) {
                    showError(diagnosableError("登录态恢复失败", e))
                    recordAuthDiag("RESTORE_EXCEPTION:" + e.javaClass.simpleName)
                } finally {
                    authChecked = true
                }
            }

            // Startup download audit (legacy poison from the pre-1.0.9 era still
            // sits on devices): once on launch, IO dispatcher, silent unless
            // findings. Never touches the rolling cache.
            LaunchedEffect("startup-download-audit") {
                val removed = withContext(Dispatchers.IO) {
                    try {
                        OfflineStore.auditInvalid(context)
                    } catch (_: Exception) {
                        0
                    }
                }
                if (removed > 0) {
                    downloadedTick += 1
                    showError("清理${removed}个无效下载文件")
                }
            }

            // Cold-start disk seed (2026-09-17): when in-memory state is empty
            // (process death / Activity recreation), pull the last payload off
            // disk so the SWR checks below see a cache hit instead of forcing a
            // blocking reload. Disk ts becomes lastLoaded — the existing TTL
            // logic stays the single freshness authority.
            suspend fun seedHotspot(key: String, apply: (Long, String) -> Unit) {
                val cached = HotspotStore.read(context, key) ?: return
                apply(cached.first, cached.second)
            }

            // Auto-load playlists when entering Mine while logged in.
            // Track A SWR: empty → blocking load (skeleton); fresh → show
            // instantly, no reload; stale → show cached + silent refresh.
            LaunchedEffect(screen, currentUser, authChecked) {
                if ((screen is Screen.Mine || screen is Screen.Playlists) &&
                    currentUser != null && !playlistsLoading) {
                    if (playlists.isEmpty()) {
                        val uid = currentUser?.userId
                        if (!uid.isNullOrBlank()) {
                            seedHotspot("playlists") { ts, p ->
                                decodePlaylists(p, uid)?.takeIf { it.isNotEmpty() }?.let {
                                    playlists = it
                                    playlistsLastLoaded = ts
                                }
                            }
                        }
                    }
                    if (needsBlockingLoad(playlists.isNotEmpty())) {
                        loadPlaylists()
                    } else if (
                        shouldBackgroundRefresh(
                            true,
                            playlistsLastLoaded,
                            hotspotTtlMs(HotspotSection.PLAYLISTS),
                            System.currentTimeMillis()
                        )
                    ) {
                        loadPlaylists(background = true)
                    }
                }
                if (screen is Screen.Mine && currentUser != null && historyItems.isEmpty() && !historyLoading) {
                    loadHistory()
                }
                if (screen is Screen.History && currentUser != null && historyItems.isEmpty() && !historyLoading) {
                    loadHistory()
                }
                if (screen is Screen.Favorites && currentUser != null && favSongs.isEmpty() && !favLoading) {
                    loadFavorites()
                }
                // 旋转/进程重建后 screen 被恢复成 PlaylistDetail，但内存里的
                // playlistSongs 已清空（songsLoadedFor 也一起失效）—— 不补拉就会停在
                // 「上次的内容已过期」态。只在真的缺数据时拉一次：正常点进歌单时
                // 点击处已经 loadSongs（songsLoading 同步置 true），这里不会重复请求。
                val restoredDetail = screen as? Screen.PlaylistDetail
                if (restoredDetail != null && currentUser != null &&
                    songsLoadedFor != restoredDetail.playlist.id && !songsLoading
                ) {
                    val rid = recommendImportId
                    if (isRecommendDetail(restoredDetail.playlist, rid)) {
                        loadRecommendSongs(rid.orEmpty(), restoredDetail.playlist)
                    } else {
                        loadSongs(restoredDetail.playlist)
                    }
                }
            }

            // Discover SWR on tab visit: per-section TTLs (30 min). Fresh cache
            // shows instantly; stale cache shows immediately + refreshes
            // silently (no reload flash); skeleton only when nothing cached.
            // One section helper keeps the four branches identical.
            fun swrSection(
                hasCached: Boolean,
                lastLoaded: Long,
                section: HotspotSection,
                busy: Boolean,
                load: (Boolean, Boolean) -> Unit
            ) {
                if (busy) return
                if (needsBlockingLoad(hasCached)) {
                    load(true, false)
                } else if (
                    shouldBackgroundRefresh(
                        true,
                        lastLoaded,
                        hotspotTtlMs(section),
                        System.currentTimeMillis()
                    )
                ) {
                    load(false, true)
                }
            }
            // 冷启动打点：首页四区块首次拿到内容的时刻（纯观察，不改任何行为）
            LaunchedEffect(
                dailySongs.isNotEmpty(), guessSongs.isNotEmpty(),
                hotPlaylists.isNotEmpty(), encounterSongs.isNotEmpty()
            ) {
                if (dailySongs.isNotEmpty()) StartupTrace.mark("daily")
                if (guessSongs.isNotEmpty()) StartupTrace.mark("guess")
                if (hotPlaylists.isNotEmpty()) StartupTrace.mark("hot")
                if (encounterSongs.isNotEmpty()) StartupTrace.mark("encounter")
                StartupTrace.dumpWhenSectionsReady(context)
            }

            LaunchedEffect(screen) {
                if (screen is Screen.Discover && !discoverRefreshing) {
                    if (dailySongs.isEmpty()) {
                        seedHotspot("daily") { ts, p ->
                            decodeDaily(p)?.let { (reason, songs) ->
                                if (songs.isNotEmpty()) {
                                    dailySongs = songs
                                    if (dailyReason.isBlank()) dailyReason = reason
                                    dailyLastLoaded = ts
                                }
                            }
                            // 缓存也算"落地"：缓存新鲜时下面的 swrSection 不会发请求，
                            // settled 若一直 false，「偶遇」的启动加载就永远不会触发
                            //（2026-12-15 用户实测：每次打开都没有，只有下拉刷新才出现）。
                            dailySettled = true
                        }
                    }
                    if (guessSongs.isEmpty()) {
                        seedHotspot("guess") { ts, p ->
                            songsFromJson(p)?.takeIf { it.isNotEmpty() }?.let {
                                guessSongs = it
                                guessLastLoaded = ts
                            }
                            guessSettled = true
                        }
                    }
                    if (hotPlaylists.isEmpty()) {
                        seedHotspot("hot") { ts, p ->
                            decodeRecommendPlaylists(p)?.takeIf { it.isNotEmpty() }?.let {
                                hotPlaylists = it
                                hotLastLoaded = ts
                            }
                        }
                    }
                    swrSection(
                        dailySongs.isNotEmpty(), dailyLastLoaded,
                        HotspotSection.DAILY, dailyLoading
                    ) { mark, bg -> loadDaily(markLoading = mark, background = bg) }
                    swrSection(
                        guessSongs.isNotEmpty(), guessLastLoaded,
                        HotspotSection.GUESS, guessLoading
                    ) { mark, bg -> loadGuess(mark, bg) }
                    swrSection(
                        hotPlaylists.isNotEmpty(), hotLastLoaded,
                        HotspotSection.HOT, hotLoading
                    ) { mark, bg -> loadHot(mark, bg) }
                    // 偶遇与上面三路并发：排除列表只用此刻已知的 daily/guess ids
                    // （通常是缓存 seed）。等它们落地再串行会把首屏拖到最坏 4.9s。
                    if (shouldLoadEncounterOnEnter(encounterSongs.isNotEmpty(), encounterLoading)) {
                        loadEncounter(
                            excludeIds = (dailySongs + guessSongs).map { it.sourceId },
                            markLoading = true
                        )
                    }
                }
            }

            // 首次无缓存时偶遇先不带排除发出；daily/guess 落地后若与它们重复，
            // 静默重拉一次（带排除列表）把重复换掉。缓存命中时 ids 一开始就有，不会重叠。
            LaunchedEffect(dailySettled, guessSettled) {
                if (!dailySettled || !guessSettled) return@LaunchedEffect
                val others = (dailySongs + guessSongs).map { it.sourceId }
                if (shouldReloadEncounter(
                        encounterSongs.map { it.sourceId }, others, encounterLoading
                    )
                ) {
                    loadEncounter(excludeIds = others, markLoading = false)
                }
            }

            LaunchedEffect(screen, cacheTick) {
                if (screen is Screen.Mine || screen is Screen.Settings) {
                    val bytes = withContext(Dispatchers.IO) {
                        try {
                            MediaCache.sizeBytes(context)
                        } catch (_: Exception) {
                            0L
                        }
                    }
                    cacheBytes = bytes
                    cacheSizeLabel = formatStorageMb(bytes)
                    val dl = withContext(Dispatchers.IO) {
                        try {
                            dirAudioBytes(OfflineStore.dir(context))
                        } catch (_: Exception) {
                            0L
                        }
                    }
                    downloadBytes = dl
                    downloadsSizeLabel = formatStorageMb(dl)
                }
            }

            LaunchedEffect(results, playlistSongs, downloadedTick) {
                downloadedKeys = withContext(Dispatchers.IO) {
                    try {
                        (results + playlistSongs)
                            .filter { OfflineStore.isDownloaded(context, it) }
                            .map { offlineBaseName(it) }
                            .toSet()
                    } catch (_: Exception) {
                        emptySet()
                    }
                }
            }

            LaunchedEffect(screen, downloadedTick) {
                if (screen is Screen.Mine || screen is Screen.Offline) {
                    offlineLoading = true
                    val items = withContext(Dispatchers.IO) {
                        try {
                            OfflineStore.listDownloads(context)
                        } catch (_: Exception) {
                            emptyList()
                        }
                    }
                    // 文件大小同一次 IO 里读完，UI 线程不再碰 File。
                    val sizes = withContext(Dispatchers.IO) {
                        try {
                            items.associate {
                                playKey(it.platform, it.sourceId) to
                                    OfflineStore.audioFile(context, it.toSong())
                                        .length().coerceAtLeast(0L)
                            }
                        } catch (_: Exception) {
                            emptyMap()
                        }
                    }
                    offlineItems = items
                    offlineCount = items.size
                    offlineSizes = sizes
                    offlineTotalBytes = sumOfflineBytes(sizes)
                    offlineLoading = false
                }
            }

            fun pollPosition() {
                controller?.let { c ->
                    try {
                        positionMs = c.currentPosition
                        durationMs = c.duration.takeIf { it != C.TIME_UNSET } ?: 0L
                        if (c.isPlaying) persistPosition()
                    } catch (_: Exception) {
                        SilentFail.note("MainActivity.onCreate:3225")
                    }
                }
            }

            val positionLifecycle = LocalLifecycleOwner.current.lifecycle
            LaunchedEffect(controller) {
                // RESUMED-gated: the composition stays alive while the app
                // is backgrounded, so a bare while(true) would keep polling
                // the controller off-screen. repeatOnLifecycle stops the
                // loop on pause and re-runs (refresh once) on return.
                // Runs on EVERY tab (not just Player/Queue): the mini bar
                // progress reads this same positionMs/durationMs pair, so
                // gating it to Player/Queue left the bar stale everywhere
                // else. PlayerScreen keeps reading the identical source.
                positionLifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    pollPosition()
                    while (true) {
                        delay(500)
                        pollPosition()
                    }
                }
            }

            // 外部音频「打开即播」：controller 就绪后取走一次性交接的 URI。
            // keyed on controller —— 冷启动时 intent 早于 controller 就绪，
            // StateFlow 会保留最后一次提交，等这里首次收集时拿到。
            LaunchedEffect(controller) {
                val c = controller ?: return@LaunchedEffect
                LocalAudioIntent.pending.collect { uris ->
                    if (uris.isNullOrEmpty()) return@collect
                    LocalAudioIntent.consume()
                    val items = withContext(Dispatchers.IO) {
                        LocalAudioIntent.buildMediaItems(context, uris)
                    }
                    if (items.isEmpty()) {
                        showError("读不到这个音频文件（可能没有访问权限）")
                        return@collect
                    }
                    try {
                        c.setMediaItems(items, 0, 0L)
                        // UI 必须跟着 controller 走。以前这里只换 ExoPlayer 的时间线，
                        // Activity 的 queue/currentIndex 还是上一个歌单：播放页于是显示
                        // 歌单第 1 首的封面/标题，而实际在播的是这个文件 —— 用户看到的是
                        // 「这首歌 0:00/0:00 + 文件播放失败」，完全对不上号。
                        val songs = items.map { songFromMediaItem(it) }
                        queue = songs
                        timelineSongs = songs
                        currentIndex = 0
                        positionMs = 0L
                        durationMs = 0L
                        c.prepare()
                        c.play()
                    } catch (e: Exception) {
                        SilentFail.note("MainActivity.localAudio: ${e.javaClass.simpleName}")
                        showError("这个音频文件播放失败")
                    }
                }
            }

            // 底栏 4 项（首页/搜索/助手/我的）。2026-12-04 去掉了「播放」tab：
            // 播放页是全屏浮层，入口是迷你播放条，不占 tab 位。
            // -1 = 底栏隐藏：播放页（全屏）与队列页（它有自己的返回头）不该再露出底栏。
            val selectedTab: Int = when (screen) {
                is Screen.Discover -> 0
                is Screen.Search -> 1
                is Screen.Assistant -> 2
                is Screen.Player, is Screen.Queue -> -1
                is Screen.Mine, is Screen.Login, is Screen.Offline, is Screen.History,
                is Screen.Favorites, is Screen.Settings, is Screen.Playlists,
                is Screen.PlaylistDetail -> 3
            }

            // HOME cover gate: coverless tracks/playlists never render on
            // HOME rows. Search/playlist pages keep their placeholder path
            // and must NOT use these lists.
            val dailyVisible = remember(dailySongs) { homeVisibleSongs(dailySongs) }
            val guessVisible = remember(guessSongs) { homeVisibleSongs(guessSongs) }
            val encounterVisible = remember(encounterSongs) { homeVisibleSongs(encounterSongs) }
            val hotVisible = remember(hotPlaylists) { homeVisiblePlaylists(hotPlaylists) }
            // 当前播放键（platform:sourceId），所有列表页的「正在播放」指示共用。
            // 单点定义，避免每个调用处各拼一次字符串导致口径漂移（空 platform 的兜底
            // 只在 playKey 里做过一次）。
            val currentPlayingKey = queue.getOrNull(currentIndex)?.let { playKey(it) }

            // typography 一并挂上：M3 组件（AlertDialog/Button/TextField）默认也吃
            // AppType 的语义字阶，而不是 Roboto 默认值。必须用具名参数——第二个位置
            // 参数是 Shapes。压成一行以守住体量棘轮。
            MaterialTheme(colorScheme = appColorScheme(appTheme.value), typography = appTypography) {
                Scaffold(
                    containerColor = AppBg,
                    snackbarHost = { SnackbarHost(snackbar) },
                    bottomBar = {
                        // 播放页是全屏浮层、队列页有自己的返回头：这两页不露出底栏
                        // （selectedTab == -1）。其余页面底栏常驻，迷你条在其上方。
                        if (selectedTab >= 0) {
                            Column {
                                if (queue.isNotEmpty()) {
                                    MiniPlayerBar(
                                        song = queue.getOrNull(currentIndex),
                                        isPlaying = isPlaying,
                                        onTap = {
                                            playerOrigin =
                                                if (screen is Screen.Player) playerOrigin else screen
                                            screen = Screen.Player
                                        },
                                        onPlayPause = { togglePlayPause() },
                                        positionMs = positionMs,
                                        durationMs = durationMs,
                                        onOpenQueue = { screen = Screen.Queue }
                                    )
                                }
                                AppBottomBar(selectedTab) { screen = it }
                            }
                        }
                    }
                ) { innerPadding ->
                    Surface(modifier = Modifier.fillMaxSize(), color = AppBg) {
                        Box(modifier = Modifier.fillMaxSize()) {
                        // Track B4: 150ms crossfade on tab content (GPU alpha only).
                        Crossfade(
                            targetState = screen,
                            animationSpec = tween(TAB_CROSSFADE_MS),
                            label = "tabSwitch"
                        ) { s ->
                            when (s) {
                            is Screen.Assistant -> AssistantScreen(
                                modifier = Modifier.padding(innerPadding),
                                state = assistant,
                                onSend = { assistant.send(scope, it) },
                                onClear = { assistant.clear(scope) },
                                onPlaySongs = { songs, idx -> playAt(songs, idx) },
                                loggedIn = currentUser != null,
                                onLogin = { goLogin() }
                            )

                            is Screen.Discover -> DiscoverScreen(
                                modifier = Modifier.padding(innerPadding),
                                dailySongs = dailyVisible,
                                dailyReason = dailyReason,
                                dailyLoading = dailyLoading,
                                dailyError = dailyError,
                                onRetryDaily = { loadDaily() },
                                onRefreshDaily = { loadDaily(refresh = true) },
                                onPlayDaily = { idx ->
                                    if (dailyVisible.isNotEmpty()) {
                                        playAt(dailyVisible, idx.coerceIn(dailyVisible.indices))
                                    }
                                },
                                guessSongs = guessVisible,
                                guessLoading = guessLoading,
                                guessError = guessError,
                                onRetryGuess = { loadGuess() },
                                onPlayGuess = { idx ->
                                    if (guessVisible.isNotEmpty()) {
                                        playAt(guessVisible, idx.coerceIn(guessVisible.indices))
                                    }
                                },
                                // 偶遇心动单曲（独立数据源）：门控后的可见列表与首页其他
                                // 区块一致，避免无封面曲目进首页。
                                encounterSongs = encounterVisible,
                                encounterLoading = encounterLoading,
                                encounterError = encounterError,
                                onRetryEncounter = {
                                    loadEncounter((dailySongs + guessSongs).map { it.sourceId })
                                },
                                onPlayEncounter = { idx ->
                                    if (encounterVisible.isNotEmpty()) {
                                        playAt(encounterVisible, idx.coerceIn(encounterVisible.indices))
                                    }
                                },
                                hotPlaylists = hotVisible,
                                hotLoading = hotLoading,
                                hotError = hotError,
                                onRetryHot = { loadHot() },
                                onPlaylistTap = { pl ->
                                    openRecommendPlaylist(pl)
                                },
                                refreshing = discoverRefreshing,
                                onPullRefresh = { loadDiscover(isPullRefresh = true) },
                                favIds = favIds,
                                downloadingKeys = downloadingIds,
                                downloadedKeys = downloadedKeys,
                                onToggleFav = ::toggleFav,
                                onAddToPlaylist = ::openAddSheet,
                                onDownload = { song -> downloadSong(song, false) },
                                onGoSearch = { screen = Screen.Search },
                                onOpenHistory = { screen = Screen.History }
                            )

                            is Screen.Search -> SearchScreen(
                                modifier = Modifier.padding(innerPadding),
                                query = query,
                                onQueryChange = {
                                    query = it
                                    scheduleSearchDebounce(it)
                                },
                                onSearch = {
                                    debounceJob?.cancel()
                                    suggestVisible = reduceSuggestOverlayVisible(
                                        suggestVisible,
                                        SuggestOverlayEvent.SEARCH_PRESS
                                    )
                                    runSearch(query)
                                },
                                loading = loading,
                                searched = searched,
                                results = results,
                                total = total,
                                searchError = searchError,
                                onRetrySearch = {
                                    debounceJob?.cancel()
                                    if (query.trim().isNotEmpty()) runSearch(query)
                                },
                                onPlayAt = ::playAt,
                                onPlaySingle = ::playSingleFromSearch,
                                artistFilter = artistFilter,
                                onArtistFilterChange = { artistFilter = it },
                                sort = searchSort,
                                onSortChange = { s ->
                                    searchSort = s
                                    scope.launch {
                                        try {
                                            SearchStore.saveSort(context, s)
                                        } catch (_: Exception) {
                                            SilentFail.note("MainActivity.onCreate:3424")
                                        }
                                    }
                                },
                                history = searchHistory,
                                onClearHistory = ::clearSearchHistory,
                                guessSongs = searchGuessSongs,
                                guessLoading = searchGuessLoading,
                                guessError = searchGuessError,
                                onRetryGuess = { loadSearchGuess() },
                                onPlayGuessAt = ::playAt,
                                onHistorySelect = { h ->
                                    debounceJob?.cancel()
                                    suggestVisible = reduceSuggestOverlayVisible(
                                        suggestVisible,
                                        SuggestOverlayEvent.SELECT
                                    )
                                    query = h
                                    runSearch(h)
                                },
                                onHistoryDelete = { h ->
                                    scope.launch {
                                        try {
                                            searchHistory = SearchStore.removeHistory(context, h)
                                            SearchHistorySync.schedulePush(scope, searchHistory)
                                        } catch (_: Exception) {
                                            SilentFail.note("MainActivity.onCreate:3449")
                                        }
                                    }
                                },
                                onAddToPlaylist = ::openAddSheet,
                                onDownload = { song -> downloadSong(song, false) },
                                downloadingKeys = downloadingIds,
                                downloadedKeys = downloadedKeys,
                                favIds = favIds,
                                onToggleFav = ::toggleFav,
                                suggestedKeyword = searchSuggested,
                                onSuggestionSearch = { s ->
                                    debounceJob?.cancel()
                                    suggestVisible = reduceSuggestOverlayVisible(
                                        suggestVisible,
                                        SuggestOverlayEvent.SELECT
                                    )
                                    query = s
                                    runSearch(s)
                                },
                                onPlatformSearch = { code ->
                                    debounceJob?.cancel()
                                    if (query.trim().isNotEmpty()) runSearch(query, code)
                                },
                                hotwords = cloudHotwords,
                                currentPlayingKey = currentPlayingKey,
                                suggestions = run {
                                    val built = buildSuggestions(
                                        searchHistory,
                                        cloudHotwords,
                                        if (query.trim().isNotBlank() &&
                                            query.trim() == liveQuery
                                        ) {
                                            results
                                        } else {
                                            emptyList()
                                        },
                                        query
                                    )
                                    if (shouldShowSuggestOverlay(suggestVisible, built.isNotEmpty())) {
                                        built
                                    } else {
                                        emptyList()
                                    }
                                },
                                onSuggestionSelect = { s ->
                                    debounceJob?.cancel()
                                    suggestVisible = reduceSuggestOverlayVisible(
                                        suggestVisible,
                                        SuggestOverlayEvent.SELECT
                                    )
                                    query = s.text
                                    runSearch(s.text)
                                }
                            )

                            is Screen.Player -> PlayerScreen(
                                // 播放页自己拥有整块屏幕：背景全出血，四边 inset 由页面内部
                                // 用 statusBarsPadding / navigationBarsPadding 让位。
                                // 曾经在这里用 padding 收掉底栏高度，但模糊层按父容器尺寸铺、
                                // 28px 高斯模糊会向外扩散，加上系统栏透明，底部就露出一条封面色带。
                                modifier = Modifier.fillMaxSize(),
                                queue = queue,
                                currentIndex = currentIndex,
                                isPlaying = isPlaying,
                                positionMs = positionMs,
                                durationMs = durationMs,
                                lyricState = lyricStates[activeSong?.sourceId],
                                lyricOffsetMs = lyricOffsets[activeLyricKey] ?: 0L,
                                onLyricOffsetChange = { onLyricOffsetChange(it) },
                                onSwitchLyricSource = { switchLyricSource() },
                                lyricSwitching = lyricSwitching,
                                onRetryLyric = { retryLyric() },
                                sleepLabel = sleepLabel,
                                onSleepClick = { showSleepDialog = true },
                                onPlayPause = {
                                    togglePlayPause()
                                },
                                onNext = {
                                    val c = controller
                                    if (c == null) {
                                        showError("播放器连接中，请稍候")
                                    } else {
                                        scope.launch {
                                            try {
                                                val materialized = ensureTimeline(c, restoreSaved = false)
                                            if (c.playbackState == Player.STATE_IDLE) c.prepare()
                                            // 单曲循环下播放器的 next/prev 会原地重开本曲（PB-6），按下标走。
                                            val jump = manualSkipTarget(playModeState.mode, c.mediaItemCount, c.currentMediaItemIndex, true)
                                            if (jump >= 0) {
                                                c.seekTo(jump, 0L)
                                            } else when (nextBoundaryAction(playModeState.mode, c.hasNextMediaItem())) {
                                                BoundaryAction.ADVANCE -> {
                                                    c.seekToNextMediaItem()
                                                }
                                                BoundaryAction.WRAP_TO_FIRST -> {
                                                    if (c.mediaItemCount > 0) {
                                                        c.seekTo(0, 0L)
                                                        // 回首不是"故障"，给一句话免得听感像乱跳。
                                                        showError("已回到第一首")
                                                    }
                                                }
                                                BoundaryAction.STAY ->
                                                    showError("单曲循环：已是最后一首")
                                                else -> {}
                                            }
                                            if (materialized) c.play()
                                        } catch (e: Exception) {
                                            showError(diagnosableError("切歌失败", e))
                                        }
                                        }
                                    }
                                },
                                onPrev = {
                                    val c = controller
                                    if (c == null) {
                                        showError("播放器连接中，请稍候")
                                    } else {
                                        scope.launch {
                                            try {
                                                val materialized = ensureTimeline(c, restoreSaved = false)
                                            if (c.playbackState == Player.STATE_IDLE) c.prepare()
                                            // 单曲循环下播放器的 next/prev 会原地重开本曲（PB-6），按下标走。
                                            val jump = manualSkipTarget(playModeState.mode, c.mediaItemCount, c.currentMediaItemIndex, false)
                                            if (jump >= 0) {
                                                c.seekTo(jump, 0L)
                                            } else when (prevBoundaryAction(playModeState.mode, c.hasPreviousMediaItem())) {
                                                BoundaryAction.ADVANCE -> {
                                                    c.seekToPreviousMediaItem()
                                                }
                                                BoundaryAction.WRAP_TO_LAST -> {
                                                    val last = c.mediaItemCount - 1
                                                    if (last >= 0) {
                                                        c.seekTo(last, 0L)
                                                        showError("已回到最后一首")
                                                    }
                                                }
                                                BoundaryAction.STAY ->
                                                    showError("单曲循环：已是第一首")
                                                else -> {}
                                            }
                                            if (materialized) c.play()
                                        } catch (e: Exception) {
                                            showError(diagnosableError("切歌失败", e))
                                        }
                                        }
                                    }
                                },
                                onSeek = { targetMs ->
                                    // 乐观置位：松手后立刻读 500ms 轮询的旧值会先弹回再跳。
                                    positionMs = targetMs.coerceAtLeast(0L)
                                    scope.launch {
                                        try {
                                            val c = controller
                                            if (c == null) {
                                                showError("播放器连接中，请稍候")
                                            } else {
                                                ensureTimeline(c, restoreSaved = false)
                                                c.seekTo(targetMs)
                                                // Persist the seek target immediately: the
                                                // controller position trails an async seek, and a
                                                // process kill between now and the next tick would
                                                // otherwise restore the pre-seek spot.
                                                persistPosition(force = true, positionOverride = targetMs)
                                            }
                                        } catch (e: Exception) {
                                            showError(diagnosableError("进度跳转失败", e))
                                        }
                                    }
                                },
                                onClose = {
                                    screen =
                                        if (playerOrigin is Screen.Player) Screen.Search
                                        else playerOrigin
                                },
                                onAddCurrentToPlaylist = {
                                    queue.getOrNull(currentIndex)?.let(::openAddSheet)
                                },
                                onFindAlternatives = {
                                    altSheetSong = queue.getOrNull(currentIndex)
                                },
                                onFindSimilar = {
                                    similarSheetSong = queue.getOrNull(currentIndex)
                                },
                                onOpenQueue = { screen = Screen.Queue },
                                playMode = playModeState.mode,
                                onCycleMode = ::cyclePlayMode,
                                onDownloadCurrent = {
                                    queue.getOrNull(currentIndex)?.let { downloadSong(it, false) }
                                },
                                downloadingCurrent = queue.getOrNull(currentIndex)?.let {
                                    offlineBaseName(it) in downloadingIds
                                } ?: false,
                                downloadedCurrent = queue.getOrNull(currentIndex)?.let {
                                    offlineBaseName(it) in downloadedKeys
                                } ?: false,
                                isFav = queue.getOrNull(currentIndex)?.let {
                                    it.sourceId.isNotBlank() && it.sourceId in favIds
                                } ?: false,
                                onToggleFav = {
                                    queue.getOrNull(currentIndex)?.let(::toggleFav)
                                },
                                sleepActive = sleepMinutes > 0,
                                audioSessionId = PlaybackService.lastAudioSessionId,
                                openLyricsTick = openLyricsTick.intValue,
                                onOpenSearch = { screen = Screen.Search }
                            )

                            is Screen.Queue -> QueueScreen(
                                modifier = Modifier.padding(innerPadding),
                                rows = buildQueueRowDisplays(
                                    queue,
                                    resolveQueueTimeline(queue, timelineSongs),
                                    currentIndex,
                                    positionMs,
                                    durationMs
                                ),
                                modeLabel = playModeState.mode.label,
                                onPlayAt = ::queueSeekTo,
                                onRemove = ::queueRemoveAt,
                                onClear = ::queueClearKeepCurrent,
                                onBack = { screen = Screen.Player },
                                onGoSearch = { screen = Screen.Search },
                                favIds = favIds,
                                onToggleFav = ::toggleFav,
                                onAddToPlaylist = ::openAddSheet
                            )

                            is Screen.Login -> LoginScreen(
                                modifier = Modifier.padding(innerPadding),
                                busy = loginBusy,
                                initialRegister = loginInitialRegister,
                                inviteCodeRequired = inviteCodeRequired,
                                onLogin = ::doLogin,
                                onRegister = ::doRegister,
                                onRegisterModeEntered = ::loadRegisterConfig,
                                onBrowseAsGuest = { screen = Screen.Discover },
                                onBack = { screen = loginReturnTo }
                            )

                            is Screen.Mine -> MineScreen(
                                modifier = Modifier.padding(innerPadding),
                                user = currentUser,
                                authChecked = authChecked,
                                playlists = playlists,
                                playlistsLoading = playlistsLoading,
                                playlistsError = playlistsError,
                                onLoginClick = {
                                    loginInitialRegister = false
                                    goLogin()
                                },
                                onRegisterClick = {
                                    loginInitialRegister = true
                                    goLogin()
                                },
                                onRetryPlaylists = { loadPlaylists() },
                                onSelectPlaylist = { pl ->
                                    recommendImportId = null
                                    loadSongs(pl)
                                    playlistOrigin = Screen.Mine
                                    screen = Screen.PlaylistDetail(pl)
                                },
                                onCreatePlaylist = ::createPlaylistAction,
                                onRenamePlaylist = ::renamePlaylistAction,
                                onUpdateDescription = ::updateDescAction,
                                onDeletePlaylist = ::deletePlaylistAction,
                                onBatchDelete = ::batchDeleteAction,
                                onMovePlaylist = ::movePlaylistAction,
                                onImportPlaylist = ::importAction,
                                offlineCount = offlineCount,
                                onOpenOffline = { screen = Screen.Offline },
                                historyCount = historyItems.size,
                                onOpenHistory = { screen = Screen.History },
                                favCount = favIds.size,
                                onOpenFavorites = {
                                    if (currentUser == null) {
                                        loginInitialRegister = false
                                        goLogin()
                                    } else {
                                        screen = Screen.Favorites
                                    }
                                },
                                onGoSearch = { screen = Screen.Search },
                                onBrowse = { screen = Screen.Discover },
                                onOpenSettings = { screen = Screen.Settings },
                                onOpenPlaylists = {
                                    screen = Screen.Playlists
                                },
                            )

                            is Screen.Playlists -> PlaylistsScreen(
                                modifier = Modifier.padding(innerPadding),
                                playlists = playlists,
                                playlistsLoading = playlistsLoading,
                                error = playlistsError,
                                onBack = { screen = Screen.Mine },
                                onSelectPlaylist = { pl ->
                                    recommendImportId = null
                                    loadSongs(pl)
                                    playlistOrigin = Screen.Playlists
                                    screen = Screen.PlaylistDetail(pl)
                                },
                                onCreatePlaylist = ::createPlaylistAction,
                                onRenamePlaylist = ::renamePlaylistAction,
                                onUpdateDescription = ::updateDescAction,
                                onDeletePlaylist = ::deletePlaylistAction,
                                onBatchDelete = ::batchDeleteAction,
                                onMovePlaylist = ::movePlaylistAction,
                                onImportPlaylist = ::importAction,
                                onRetryPlaylists = { loadPlaylists() },
                                onGoSearch = { screen = Screen.Search }
                            )

                            is Screen.PlaylistDetail -> PlaylistDetailScreen(
                                modifier = Modifier.padding(innerPadding),
                                playlist = s.playlist,
                                songs = playlistSongs,
                                songsLoading = songsLoading,
                                songsError = playlistSongsError,
                                songsFresh = songsLoadedFor == s.playlist.id,
                                onRetry = {
                                    val cur = s.playlist
                                    val rid = recommendImportId
                                    if (isRecommendDetail(cur, rid)) loadRecommendSongs(rid.orEmpty(), cur)
                                    else loadSongs(cur)
                                },
                                onBack = { screen = playlistOrigin },
                                onGoSearch = { screen = Screen.Search },
                                onPlayAll = {
                                    if (playlistSongs.isNotEmpty()) playAt(playlistSongs, 0)
                                },
                                onPlaySong = { idx -> playAt(playlistSongs, idx) },
                                currentPlayingKey = currentPlayingKey,
                                favIds = favIds,
                                downloadingKeys = downloadingIds,
                                downloadedKeys = downloadedKeys,
                                onToggleFav = ::toggleFav,
                                onAddToPlaylist = ::openAddSheet,
                                onDownload = { song -> downloadSong(song, false) },
                                onRemoveSong = ::removeSongAction,
                                onRemoveSongs = ::removeSongsAction,
                                onShare = ::sharePlaylistText,
                                onRenamePlaylist = ::renamePlaylistAction,
                                onUpdateDescription = ::updateDescAction,
                                onDeletePlaylist = ::deletePlaylistAction,
                                onImportPlaylist = ::importAction,
                                onJoinMine = if (isRecommendDetail(s.playlist, recommendImportId)) {
                                    val rid = recommendImportId.orEmpty()
                                    val fallback = s.playlist.name
                                    { joinRecommendAsMine(rid, fallback) }
                                } else {
                                    null
                                }
                            )

                            is Screen.History -> HistoryScreen(
                                modifier = Modifier.padding(innerPadding),
                                items = historyItems,
                                loading = historyLoading,
                                error = historyError,
                                favIds = favIds,
                                onPlayAt = { idx ->
                                    val songs = historyItems.map { it.song }
                                    if (songs.isNotEmpty()) playAt(songs, idx.coerceIn(songs.indices))
                                },
                                onToggleFav = ::toggleFav,
                                onAddToPlaylist = ::openAddSheet,
                                onBatchRemove = { ids -> doRemoveHistory(ids, clearAll = false) },
                                onDeleteOne = { item ->
                                    doRemoveHistory(listOf(item.song.sourceId), clearAll = false)
                                },
                                onClearAll = {
                                    doRemoveHistory(historyItems.map { it.song.sourceId }, clearAll = true)
                                },
                                onRetry = { loadHistory() },
                                onBack = { screen = Screen.Mine },
                                currentPlayingKey = currentPlayingKey
                            )

                            is Screen.Favorites -> FavoritesScreen(
                                modifier = Modifier.padding(innerPadding),
                                songs = favSongs,
                                loading = favLoading,
                                error = favError,
                                favIds = favIds,
                                onPlayAt = { idx ->
                                    if (favSongs.isNotEmpty()) playAt(favSongs, idx.coerceIn(favSongs.indices))
                                },
                                onToggleFav = ::toggleFav,
                                onAddToPlaylist = ::openAddSheet,
                                onRetry = { loadFavorites() },
                                onBatchUnfav = ::removeFavBatch,
                                onBack = { screen = Screen.Mine },
                                currentPlayingKey = currentPlayingKey
                            )

                            is Screen.Settings -> SettingsScreen(
                                modifier = Modifier.padding(innerPadding),
                                user = currentUser,
                                cacheSizeLabel = cacheSizeLabel,
                                storageLabel = storageTotalLabel(cacheBytes, downloadBytes),
                                versionLabel = formatVersionLabel(appVersionName),
                                checkingUpdate = updater.manualChecking,
                                onCheckUpdate = { updater.checkManual(appVersionName) },
                                orientationMode = orientationMode,
                                onSelectOrientation = ::setOrientationMode,
                                theme = appTheme.value,
                                onSelectTheme = appTheme.set,
                                onClearCache = ::clearMediaCache,
                                onBack = { screen = Screen.Mine },
                                keepAliveIgnoring = keepAliveIgnoring,
                                onOpenBatterySettings = ::openBatterySettings,
                                notificationsEnabled = notificationsEnabled,
                                oemGuide = remember {
                                    try {
                                        oemGuideFor(Build.MANUFACTURER.orEmpty())
                                    } catch (_: Exception) {
                                        KEEP_ALIVE_VENDOR_HINT
                                    }
                                },
                                onOpenNotificationSettings = ::openNotificationSettings,
                                playDiagLine = playDiagLabel(
                                    PlayDiag.lastCode(context),
                                    PlayDiag.lastTs(context)
                                ),
                                playDiagCode = PlayDiag.lastCode(context),
                                recentDiagLine = recentDiagLabel(PlayDiag.ringRaw(context), 5),
                                onLoginClick = {
                                    loginInitialRegister = false
                                    goLogin()
                                },
                                onLogout = ::doLogout,
                                onChangePassword = ::doChangePassword,
                                onUpdateProfile = ::doUpdateProfile,
                                onPickAvatar = {
                                    uploadTarget = "avatar"
                                    try {
                                        photoPicker.launch("image/*")
                                    } catch (e: Exception) {
                                        uploadTarget = null
                                        showError(diagnosableError("打开相册失败", e))
                                    }
                                },
                                onPickBg = {
                                    uploadTarget = "bg"
                                    try {
                                        photoPicker.launch("image/*")
                                    } catch (e: Exception) {
                                        uploadTarget = null
                                        showError(diagnosableError("打开相册失败", e))
                                    }
                                },
                                authDiagCode = authDiagCode,
                                authDiagTimeMs = authDiagTimeMs,
                                positionSaveTimeMs = positionSaveTimeMs
                            )

                            is Screen.Offline -> OfflineScreen(
                                modifier = Modifier.padding(innerPadding),
                                items = offlineItems,
                                sizes = offlineSizes,
                                totalBytes = offlineTotalBytes,
                                loading = offlineLoading,
                                onPlayAt = { idx ->
                                    val songs = offlineItems.map { it.toSong() }
                                    if (songs.isNotEmpty()) playAt(songs, idx.coerceIn(songs.indices))
                                },
                                onDelete = ::deleteOffline,
                                onDeleteMany = ::deleteOfflineMany,
                                onBack = { screen = Screen.Mine },
                                onGoSearch = { screen = Screen.Search },
                                currentPlayingKey = currentPlayingKey
                            )
                            }
                        }
                            TopToast(
                                message = topToast,
                                modifier = Modifier.align(Alignment.TopCenter)
                            )
                        }
                    }
                    if (showSleepDialog) {
                        SleepTimerDialog(
                            current = sleepMinutes,
                            onConfirm = { min ->
                                showSleepDialog = false
                                setSleep(min)
                            },
                            onInvalid = { showError("请输入 5~180 分钟") },
                            onDismiss = { showSleepDialog = false }
                        )
                    }
                    altSheetSong?.let { target ->
                        AlternativesHost(
                            original = target,
                            onDismiss = { altSheetSong = null },
                            onPlay = { c ->
                                altSheetSong = null
                                playAt(listOf(c.toSong()), 0)
                                showError("正在播放其他版本：" + c.artists.ifBlank { c.platform })
                            }
                        )
                    }
                    similarSheetSong?.let { target ->
                        SimilarHost(
                            song = target,
                            onDismiss = { similarSheetSong = null },
                            onPlay = { list, idx ->
                                similarSheetSong = null
                                playAt(list, idx)
                            }
                        )
                    }
                    pendingAddSong?.let { target ->
                        AddToPlaylistSheet(
                            song = target,
                            playlists = playlists,
                            busy = addBusy,
                            onPick = { pl -> addSongAction(pl, target) },
                            onCreateAndAdd = { name -> createAndAddAction(name, target) },
                            onDismiss = { if (!addBusy) pendingAddSong = null }
                        )
                    }
                    updater.release?.let { rel ->
                        UpdateDialog(
                            release = rel,
                            busy = updater.busy,
                            onUpdate = { updater.download(rel) },
                            onLater = { updater.dismiss() }
                        )
                    }
                }
            }
        }
    }
}
