package com.cyk666.vibemusic

import androidx.activity.ComponentActivity
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StableCallbackTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun rememberStableCallback_keepsIdentityButCallsLatestLambda() {
        var tag by mutableStateOf("first")
        var captured: (() -> Unit)? = null
        val seen = ArrayList<String>()
        compose.setContent {
            val cb = rememberStableCallback { seen.add(tag) }
            captured = cb
        }
        compose.waitForIdle()
        val firstRef = captured
        tag = "second"
        compose.waitForIdle()
        val secondRef = captured
        assertSame(firstRef, secondRef)
        secondRef!!.invoke()
        assertEquals(listOf("second"), seen)
    }

    @Test
    fun originScreens_surviveRememberSaveableStateRestoration() {
        val restoration = StateRestorationTester(compose)
        val customPlaylist = Screen.PlaylistDetail(
            Playlist(id = "p9", name = "歌单9", coverUrl = "", songCount = 3)
        )
        restoration.setContent {
            var playerOrigin by rememberSaveable(stateSaver = ScreenSaver) {
                mutableStateOf<Screen>(Screen.Search)
            }
            var playlistOrigin by rememberSaveable(stateSaver = ScreenSaver) {
                mutableStateOf<Screen>(Screen.Playlists)
            }
            Button(
                onClick = { playerOrigin = customPlaylist; playlistOrigin = Screen.Mine },
                modifier = Modifier.testTag("change")
            ) { Text("change") }
            Text(playerOrigin.toString(), modifier = Modifier.testTag("playerOrigin"))
            Text(playlistOrigin.toString(), modifier = Modifier.testTag("playlistOrigin"))
        }
        compose.onNodeWithTag("change").performClick()
        compose.onNodeWithTag("playerOrigin").assertTextEquals(customPlaylist.toString())
        compose.onNodeWithTag("playlistOrigin").assertTextEquals(Screen.Mine.toString())

        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("playerOrigin").assertTextEquals(customPlaylist.toString())
        compose.onNodeWithTag("playlistOrigin").assertTextEquals(Screen.Mine.toString())
    }
}
