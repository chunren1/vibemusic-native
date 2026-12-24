package com.cyk666.vibemusic

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import com.google.common.collect.ImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** 通知自定义命令 action（收藏 / 歌词）。 */
const val CMD_NOTIF_FAV = "com.cyk666.vibemusic.NOTIF_FAV"
const val CMD_NOTIF_LYRICS = "com.cyk666.vibemusic.NOTIF_LYRICS"

/**
 * 网易云同款排版（2026-12-16）：
 * 副标题 = "歌手 - 专辑"；缺专辑时回退 Media3 默认（只显示歌手）。
 */
@OptIn(UnstableApi::class)
class VibeNotificationProvider(context: Context) : DefaultMediaNotificationProvider(context) {
    override fun getNotificationContentText(mediaMetadata: MediaMetadata): CharSequence? {
        val artist = mediaMetadata.artist?.toString()?.trim().orEmpty()
        val album = mediaMetadata.albumTitle?.toString()?.trim().orEmpty()
        if (artist.isNotEmpty() && album.isNotEmpty() && album != artist) {
            return "$artist - $album"
        }
        return super.getNotificationContentText(mediaMetadata)
    }

    /**
     * 网易云同款按钮排布：收藏 ♡ 最左，上一首/播放/下一首居中，歌词在最右。
     * Media3 默认把自定义按钮追加在标准播放键之后（上一首/播放/下一首/♡/词），
     * 这里只重排显示顺序，不改变按钮命令与紧凑视图 slot 映射。
     */
    override fun getMediaButtons(
        session: MediaSession,
        playerCommands: Player.Commands,
        mediaButtonPreferences: ImmutableList<CommandButton>,
        showPauseButton: Boolean
    ): ImmutableList<CommandButton> {
        val base = super.getMediaButtons(session, playerCommands, mediaButtonPreferences, showPauseButton)
        return ImmutableList.copyOf(reorderNotificationButtons(base))
    }
}

/**
 * 纯函数：把 [base] 里 Media3 默认顺序（上一首/播放/下一首/自定义...）重排为
 * 收藏最左、播放控制居中、歌词最右；其他自定义按钮保持在播放键之后。
 */
internal fun reorderNotificationButtons(base: List<CommandButton>): List<CommandButton> {
    val fav = base.firstOrNull { it.sessionCommand?.customAction == CMD_NOTIF_FAV }
    val lyrics = base.firstOrNull { it.sessionCommand?.customAction == CMD_NOTIF_LYRICS }
    if (fav == null && lyrics == null) return base
    val middle = base.filter {
        val action = it.sessionCommand?.customAction
        action != CMD_NOTIF_FAV && action != CMD_NOTIF_LYRICS
    }
    val out = ArrayList<CommandButton>(base.size)
    if (fav != null) out.add(fav)
    out.addAll(middle)
    if (lyrics != null) out.add(lyrics)
    return out
}

/**
 * 通知栏自定义按钮的行为（收藏 ♡ / 歌词 词），从 PlaybackService 抽出来，
 * 避免把天线文件撑爆体量守卫（2026-12-16）。
 */
@OptIn(UnstableApi::class)
class NotificationActions(
    private val context: Context,
    private val scope: CoroutineScope,
    private val currentPlayer: () -> ExoPlayer?,
    private val session: () -> MediaSession?,
    private val ensureToken: suspend (Context) -> String = { ctx ->
        if (AuthToken.token.isBlank()) AuthStore.load(ctx)
        AuthToken.token
    },
    private val toggleFavorite: suspend (Song, String) -> Boolean = { song, requestId ->
        VibeApi.toggleFavorite(song, requestId)
    }
) {
    /** 通知栏心形当前显示的状态（避免重复 setCustomLayout）。 */
    private var favShown: Boolean = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val favBusy = java.util.concurrent.atomic.AtomicBoolean(false)

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else mainHandler.post(block)
    }

    /**
     * 初始化：下发初始按钮布局（未收藏心形），并尝试拉一次收藏集。
     * 订阅 FavState：App 侧或通知栏任何一处改了收藏，心形都跟着刷新。
     */
    fun init() {
        try {
            VibeApi.init(context)
            applyButtons(false)
            prefetchFavIdsIfNeeded()
            refreshFav()
            scope.launch {
                FavState.idsFlow.collect { refreshFav() }
            }
        } catch (_: Exception) {
            SilentFail.note("NotificationActions.init")
        }
    }

    /**
     * 下发按钮到通知。
     * Media3 1.9 的通知动作来自 setMediaButtonPreferences（setCustomLayout 已只是遗留通道，
     * 1.9 的 MediaNotificationManager 只读 mediaButtonPreferences）——两者都设，兼顾旧端。
     */
    private fun applyButtons(faved: Boolean) {
        val list = buttons(faved)
        try {
            session()?.setMediaButtonPreferences(list)
        } catch (_: Exception) {
        }
        try {
            session()?.setCustomLayout(list)
        } catch (_: Exception) {
        }
    }

    /** 通知栏自定义按钮：心形（空心/实心）+ 「词」歌词。 */
    fun buttons(faved: Boolean): List<CommandButton> = listOf(
        // 注意：CommandButton.Builder(int) 的参数是 @Icon 常量，不是 drawable 资源 id；
        // 传资源 id 会被当成非法 icon（iconResId=0），远端绑定序列化时抛异常 →
        // controller 连接被拒（2026-12-16 3.2.13 无法播放 / Session rejected）。
        // 自定义图标必须用 setCustomIconResId。
        CommandButton.Builder()
            .setCustomIconResId(if (faved) R.drawable.ic_notif_fav_on else R.drawable.ic_notif_fav)
            .setSessionCommand(SessionCommand(CMD_NOTIF_FAV, android.os.Bundle.EMPTY))
            .setDisplayName(if (faved) "取消收藏" else "收藏")
            .build(),
        CommandButton.Builder()
            .setCustomIconResId(R.drawable.ic_notif_lyric)
            .setSessionCommand(SessionCommand(CMD_NOTIF_LYRICS, android.os.Bundle.EMPTY))
            .setDisplayName("歌词")
            .build()
    )

    /**
     * 当前歌曲的收藏状态变化时刷新通知按钮（只在状态真的变了才下发）。
     *
     * 必须切回主线程：ExoPlayer/MediaSession 的非主线程访问会抛
     * "Player is accessed on the wrong thread"，之前从 IO 协程调用时被
     * catch 吞掉，表现就是点了通知栏 ♡ 心形纹丝不动（2026-12-16 修复）。
     */
    fun refreshFav() {
        onMain {
            val id = try {
                currentPlayer()?.currentMediaItem?.mediaId
            } catch (_: Exception) {
                null
            } ?: return@onMain
            val faved = id in FavState.ids
            if (faved == favShown) return@onMain
            favShown = faved
            try {
                applyButtons(faved)
            } catch (_: Exception) {
                SilentFail.note("NotificationActions.refreshFav")
            }
        }
    }

    /** 已登录且本地还没有收藏集时，拉一次 favIds 用于心形状态。 */
    private fun prefetchFavIdsIfNeeded() {
        if (FavState.ids.isNotEmpty()) return
        scope.launch {
            try {
                // 进程可能被通知栏/媒体按钮单独拉起（没走过 MainActivity），
                // 此时内存里的 AuthToken 是空的，先从 DataStore 恢复一次。
                val token = ensureToken(context)
                if (token.isBlank()) return@launch
                FavState.setIds(VibeApi.favIds())
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    /** 通知栏 ♡ 点击：切换收藏（逻辑与 App 内收藏一致；未登录则拉起 App）。 */
    fun handleFav() {
        val item = try {
            currentPlayer()?.currentMediaItem
        } catch (_: Exception) {
            null
        } ?: return
        val sourceId = item.mediaId ?: return
        val meta = item.mediaMetadata
        val song = Song(
            sourceId = sourceId,
            name = meta.title?.toString().orEmpty(),
            artist = meta.artist?.toString().orEmpty(),
            album = meta.albumTitle?.toString().orEmpty(),
            coverUrl = meta.extras?.getString("coverUrl")
                ?: meta.artworkUri?.toString().orEmpty(),
            durationSec = meta.extras?.getInt("durationSec") ?: 0,
            platform = meta.extras?.getString("platform").orEmpty()
        )
        if (!favBusy.compareAndSet(false, true)) return
        PlayDiag.observe(context, "notif-fav-click")
        scope.launch {
            try {
                val token = try {
                    ensureToken(context)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    ""
                }
                if (token.isBlank()) {
                    onMain {
                        Toast.makeText(context, "请先登录后再收藏", Toast.LENGTH_SHORT).show()
                    }
                    openApp(withLyrics = false)
                    return@launch
                }
                val faved = toggleFavorite(song, VibeApi.newRequestId())
                FavState.update(sourceId, faved)
                PlayDiag.observe(context, "notif-fav-ok:" + faved)
                refreshFav()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                PlayDiag.observe(context, "notif-fav-fail:" + e.javaClass.simpleName)
                onMain {
                    Toast.makeText(context, "收藏失败，请稍后重试", Toast.LENGTH_SHORT).show()
                }
            } finally {
                favBusy.set(false)
            }
        }
    }

    /** 通知栏「词」点击 / 未登录点 ♡：拉起 App（可指定直接进歌词视图）。 */
    fun openApp(withLyrics: Boolean) {
        onMain {
            try {
                val intent = Intent(context, MainActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                    )
                    if (withLyrics) putExtra(EXTRA_OPEN_LYRICS, true)
                }
                context.startActivity(intent)
            } catch (_: Exception) {
                SilentFail.note("NotificationActions.openApp")
            }
        }
    }
}
