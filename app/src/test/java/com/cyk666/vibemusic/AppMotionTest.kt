package com.cyk666.vibemusic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppMotionTest {

    @Test
    fun staggerDelay_rampsAndCaps() {
        assertEquals(0, staggerDelayMs(-3))
        assertEquals(0, staggerDelayMs(0))
        assertEquals(Motion.STAGGER_STEP_MS, staggerDelayMs(1))
        assertEquals(Motion.STAGGER_STEP_MS * 2, staggerDelayMs(2))
        assertEquals(Motion.STAGGER_STEP_MS * Motion.STAGGER_MAX_STEPS, staggerDelayMs(99))
    }

    @Test
    fun motionDurations_areOrdered() {
        assertTrue(Motion.FAST_MS < Motion.BASE_MS)
        assertTrue(Motion.BASE_MS < Motion.SLOW_MS)
    }
}
