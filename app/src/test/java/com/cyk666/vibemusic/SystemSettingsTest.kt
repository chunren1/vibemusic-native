package com.cyk666.vibemusic

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class SystemSettingsTest {
    @Test
    fun shareText_buildsChooserWithFixedTitle() {
        val activity = Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        assertNull(shareText(activity, "https://vibe.cyk666.top/p/1"))
        val started = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, started?.action)
        assertEquals("分享歌单", started?.getCharSequenceExtra(Intent.EXTRA_TITLE)?.toString())
        val inner = started?.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        assertEquals(Intent.ACTION_SEND, inner?.action)
        assertEquals("text/plain", inner?.type)
        assertEquals("https://vibe.cyk666.top/p/1", inner?.getStringExtra(Intent.EXTRA_TEXT))
    }
}
