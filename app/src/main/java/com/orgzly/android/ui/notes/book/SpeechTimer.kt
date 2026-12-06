package com.orgzly.android.ui.notes.book

import android.os.SystemClock
import android.provider.Settings
import android.widget.TextView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.orgzly.R

internal class SpeechTimer(private val display: TextView, bookId: Long) : DefaultLifecycleObserver {
    private val context = display.context
    private val preferences = context.getSharedPreferences("speech_timers", android.content.Context.MODE_PRIVATE)
    private val key = bookId.toString()
    private val bootCount = Settings.Global.getInt(context.contentResolver, "boot_count", -1)
    private var state = SpeechTimerState(
        preferences.getLong("$key.elapsed", 0),
        preferences.getLong("$key.start", -1).takeIf {
            it in 0..SystemClock.elapsedRealtime() &&
                preferences.getInt("$key.boot", -1) == bootCount
        }
    )
    private var visible = false
    private var dialog: androidx.appcompat.app.AlertDialog? = null
    private val tick = Runnable { render() }

    init {
        display.setOnClickListener {
            if (state.startedAt == null && state.accumulated == 0L &&
                !preferences.getBoolean("$key.paused", false)) {
                update(state.resume(SystemClock.elapsedRealtime()))
            }
        }
        display.setOnLongClickListener {
            showControls()
            true
        }
        render()
    }

    override fun onStart(owner: LifecycleOwner) {
        visible = true
        render()
    }

    override fun onStop(owner: LifecycleOwner) {
        visible = false
        display.removeCallbacks(tick)
        dialog?.dismiss()
    }

    private fun update(next: SpeechTimerState, paused: Boolean = false) {
        state = next
        preferences.edit()
            .putLong("$key.elapsed", next.accumulated)
            .putLong("$key.start", next.startedAt ?: -1)
            .putInt("$key.boot", bootCount)
            .putBoolean("$key.paused", paused)
            .apply()
        render()
    }

    private fun render() {
        display.removeCallbacks(tick)
        val elapsed = state.elapsed(SystemClock.elapsedRealtime())
        val text = SpeechTimerState.format(elapsed)
        display.text = text
        display.contentDescription = context.getString(R.string.speech_timer_description, text)
        if (visible && state.startedAt != null) display.postDelayed(tick, 1000 - elapsed % 1000)
    }

    private fun showControls() {
        val actions = buildList {
            if (state.startedAt != null) {
                add(R.string.speech_pause to { update(state.pause(SystemClock.elapsedRealtime()), paused = true) })
            } else {
                add(R.string.speech_resume to { update(state.resume(SystemClock.elapsedRealtime())) })
            }
            add(R.string.speech_reset to { confirmReset() })
        }
        dialog = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.speech_timer)
            .setItems(actions.map { context.getString(it.first) }.toTypedArray()) { _, index ->
                actions[index].second()
            }
            .show()
    }

    private fun confirmReset() {
        dialog = MaterialAlertDialogBuilder(context)
            .setMessage(R.string.speech_confirm_reset)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.speech_reset) { _, _ -> update(SpeechTimerState()) }
            .show()
    }
}
