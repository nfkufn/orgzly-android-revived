package com.orgzly.android.ui.notes.book

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechTimerStateTest {
    @Test
    fun keepsElapsedTimeWithoutTicksAndIgnoresRepeatedStart() {
        val running = SpeechTimerState().resume(1_000)
        assertEquals(running, running.resume(6_000))
        assertEquals(120_000L, running.elapsed(121_000))
        val paused = running.pause(121_000)
        assertEquals(120_000L, paused.elapsed(250_000))
        assertEquals(125_000L, paused.resume(250_000).elapsed(255_000))
        assertEquals(0L, SpeechTimerState().elapsed(255_000))
    }

    @Test
    fun switchesToHoursAtTheHourBoundary() {
        assertEquals("00:00", SpeechTimerState.format(0))
        assertEquals("59:59", SpeechTimerState.format(3_599_999))
        assertEquals("1:00:00", SpeechTimerState.format(3_600_000))
    }
}
