package com.cyk666.vibemusic

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionAccessPolicyTest {
    private val app = "com.cyk666.vibemusic"

    @Test
    fun ownPackage_alwaysAllowedEvenIfNotMarkedTrusted() {
        assertTrue(canConnectSessionController(app, app, isTrusted = false))
    }

    @Test
    fun trustedController_allowed() {
        assertTrue(canConnectSessionController("com.android.car", app, isTrusted = true))
    }

    @Test
    fun systemUiFallback_allowed() {
        assertTrue(canConnectSessionController("com.android.systemui", app, isTrusted = false))
    }

    @Test
    fun untrustedThirdParty_rejected() {
        assertFalse(canConnectSessionController("evil.example.app", app, isTrusted = false))
        assertFalse(canConnectSessionController(null, app, isTrusted = false))
        assertFalse(canConnectSessionController("", app, isTrusted = false))
    }
}
