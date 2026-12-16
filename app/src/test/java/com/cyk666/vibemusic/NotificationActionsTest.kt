package com.cyk666.vibemusic

import android.content.Context
import android.os.Looper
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
}
