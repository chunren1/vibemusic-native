package com.cyk666.vibemusic

import android.os.Bundle
import android.os.Looper
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class NotificationCommandWiringTest {
    @Test
    fun controllerSeesAndCanSendAddedCustomCommands() {
        val ctx = RuntimeEnvironment.getApplication()
        val player = ExoPlayer.Builder(ctx).build()
        var received: String? = null
        val callback = object : MediaLibraryService.MediaLibrarySession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val base = super.onConnect(session, controller)
                val cmds = base.availableSessionCommands.buildUpon()
                    .add(SessionCommand("TEST_CUSTOM", Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(cmds)
                    .setAvailablePlayerCommands(base.availablePlayerCommands)
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                received = customCommand.customAction
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
        }
        val session = MediaLibraryService.MediaLibrarySession.Builder(ctx, player, callback).build()
        val future = MediaController.Builder(ctx, session.token).buildAsync()
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (!future.isDone && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        val controller = future.get(5, TimeUnit.SECONDS)
        val has = controller.availableSessionCommands.commands.any {
            it.customAction == "TEST_CUSTOM"
        }
        assertTrue("custom command missing from controller", has)
        val resultFuture = controller.sendCustomCommand(
            SessionCommand("TEST_CUSTOM", Bundle.EMPTY), Bundle.EMPTY
        )
        val deadline2 = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (!resultFuture.isDone && System.nanoTime() < deadline2) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertEquals(SessionResult.RESULT_SUCCESS, resultFuture.get(5, TimeUnit.SECONDS).resultCode)
        assertEquals("TEST_CUSTOM", received)
        controller.release()
        session.release()
        player.release()
    }
}
