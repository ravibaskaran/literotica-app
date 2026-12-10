package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioScreenTest {
    @Test
    fun formatsProgressAsMinutesAndSeconds() {
        assertEquals("0:00", formatAudioTime(0))
        assertEquals("12:48", formatAudioTime(768_000))
        assertEquals("1:00", formatAudioTime(60_000))
        assertEquals("0:00", formatAudioTime(-1))
    }

    @Test fun sleepTimerDistinguishesNoTimerClockDeadlineAndEndOfTrack() {
        assertFalse(fixtureSleepExpired(0, 10_000, false, 20_000, 60_000))
        assertFalse(fixtureSleepExpired(10_001, 10_000, false, 20_000, 60_000))
        assertTrue(fixtureSleepExpired(10_000, 10_000, false, 20_000, 60_000))
        assertFalse(fixtureSleepExpired(0, 10_000, true, 59_999, 60_000))
        assertTrue(fixtureSleepExpired(0, 10_000, true, 60_000, 60_000))
    }
}
