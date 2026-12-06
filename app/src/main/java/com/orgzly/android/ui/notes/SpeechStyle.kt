package com.orgzly.android.ui.notes

import android.content.Context
import com.orgzly.R
import com.orgzly.android.prefs.AppPreferences

object SpeechStyle {
    const val TYPE = "ORGZLY_SPEECH_TYPE"
    const val DIMMED = "ORGZLY_SPEECH_DIMMED"
    const val TITLE_MARKS = "ORGZLY_SPEECH_TITLE_MARKS"
    const val CONTENT_MARKS = "ORGZLY_SPEECH_CONTENT_MARKS"

    val properties = setOf(TYPE, DIMMED, TITLE_MARKS, CONTENT_MARKS)

    enum class Kind(val value: String, val label: Int, val size: Int) {
        OUTLINE("outline", R.string.speech_outline, 19),
        THOUGHT("thought", R.string.speech_thought, 15),
        VERSE("verse", R.string.speech_verse, 15);

        fun textSize(context: Context): Float {
            val scale = when (AppPreferences.fontSize(context)) {
                context.getString(R.string.pref_value_font_size_small) -> 0.85f
                context.getString(R.string.pref_value_font_size_large) -> 1.15f
                else -> 1f
            }
            return size * scale
        }

        companion object {
            fun from(value: String?) = entries.firstOrNull { it.value == value } ?: OUTLINE
        }
    }
}
