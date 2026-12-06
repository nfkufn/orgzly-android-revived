package com.orgzly.android.ui.notes.book

import java.util.Locale

internal data class SpeechTimerState(val accumulated: Long = 0, val startedAt: Long? = null) {
    fun elapsed(now: Long): Long = accumulated + (startedAt?.let { (now - it).coerceAtLeast(0) } ?: 0)
    fun resume(now: Long): SpeechTimerState = if (startedAt == null) copy(startedAt = now) else this
    fun pause(now: Long): SpeechTimerState = SpeechTimerState(elapsed(now))

    companion object {
        fun format(milliseconds: Long): String {
            val seconds = milliseconds / 1000
            return if (seconds < 3600) {
                String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60)
            } else {
                String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
            }
        }
    }
}
