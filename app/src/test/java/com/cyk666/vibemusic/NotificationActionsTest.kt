package com.cyk666.vibemusic

import android.content.Context
import android.os.Looper
import androidx.media3.common.Player
import androidx.media3.session.CommandButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.atomic.AtomicReference

/** 通知栏 ♡ 点击链路的线程与按钮回归（2026-12-16）。 */
@RunWith(RobolectricTestRunner::class)
class NotificationActionsTest {

    @Test
    fun refreshFav_fromBackgroundThread_marshalsPlayerAccessToMain() {
        val app: Context = RuntimeEnvironment.getApplication()
        val mainThread = Looper.getMainLooper().thread
        val seenThread = AtomicReference<Thread?>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val actions = NotificationActions(
                context = app,
                scope = scope,
                currentPlayer = {
                    seenThread.set(Thread.currentThread())
                    null
                },
                session = { null }
            )
            val worker = Thread { actions.refreshFav() }
            worker.start()
            worker.join()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(mainThread, seenThread.get())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun buttons_carryCustomSessionCommands() {
        val app: Context = RuntimeEnvironment.getApplication()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        try {
            val actions = NotificationActions(
                context = app,
                scope = scope,
                currentPlayer = { null },
                session = { null }
            )
            val buttons = actions.buttons(faved = false)
            assertEquals(2, buttons.size)
            assertEquals(CMD_NOTIF_FAV, buttons[0].sessionCommand?.customAction)
            assertEquals(CMD_NOTIF_LYRICS, buttons[1].sessionCommand?.customAction)
            assertEquals(
                androidx.media3.session.SessionCommand.COMMAND_CODE_CUSTOM,
                buttons[0].sessionCommand?.commandCode
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun reorder_putsFavLeftAndLyricsRight_withTransportInMiddle() {
        val app: Context = RuntimeEnvironment.getApplication()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        try {
            val actions = NotificationActions(
                context = app,
                scope = scope,
                currentPlayer = { null },
                session = { null }
            )
            val prev = CommandButton.Builder(CommandButton.ICON_PREVIOUS)
                .setPlayerCommand(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                .setDisplayName("上一首")
                .build()
            val play = CommandButton.Builder(CommandButton.ICON_PLAY)
                .setPlayerCommand(Player.COMMAND_PLAY_PAUSE)
                .setDisplayName("播放")
                .build()
            val next = CommandButton.Builder(CommandButton.ICON_NEXT)
                .setPlayerCommand(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                .setDisplayName("下一首")
                .build()
            val custom = actions.buttons(faved = false)
            val ordered = reorderNotificationButtons(listOf(prev, play, next, custom[0], custom[1]))
            assertEquals(5, ordered.size)
            assertEquals(CMD_NOTIF_FAV, ordered[0].sessionCommand?.customAction)
            assertEquals(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM, ordered[1].playerCommand)
            assertEquals(Player.COMMAND_PLAY_PAUSE, ordered[2].playerCommand)
            assertEquals(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM, ordered[3].playerCommand)
            assertEquals(CMD_NOTIF_LYRICS, ordered[4].sessionCommand?.customAction)
        } finally {
            scope.cancel()
        }
    }
}
