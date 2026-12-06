package com.orgzly.android.ui.views.style

import android.graphics.Color
import android.text.Spannable
import android.text.Spanned
import android.text.TextPaint
import android.text.style.CharacterStyle
import android.text.style.UpdateAppearance

class SpeechHighlight : CharacterStyle(), UpdateAppearance {
    override fun updateDrawState(paint: TextPaint) {
        paint.bgColor = Color.rgb(255, 227, 107)
        paint.color = Color.BLACK
    }

    companion object {
        fun apply(text: Spannable, encoded: String?) {
            encoded.orEmpty().split(' ').forEach { range ->
                val start = range.substringBefore(':').toIntOrNull() ?: return@forEach
                val end = range.substringAfter(':').toIntOrNull() ?: return@forEach
                add(text, start, end)
            }
        }

        fun encode(text: Spanned, normalized: String = text.toString()): String {
            // The note editor can trim its title before saving.
            val offset = if (normalized.isEmpty()) 0 else
                text.toString().replace('\n', ' ').indexOf(normalized).coerceAtLeast(0)
            return text.getSpans(0, text.length, SpeechHighlight::class.java)
                .mapNotNull { span ->
                    val start = (text.getSpanStart(span) - offset).coerceIn(0, normalized.length)
                    val end = (text.getSpanEnd(span) - offset).coerceIn(0, normalized.length)
                    if (start < end) start to end else null
                }
                .sortedBy { it.first }
                .joinToString(" ") { (start, end) -> "$start:$end" }
        }

        fun toggle(text: Spannable, start: Int, end: Int) {
            if (start !in 0 until end || end > text.length) return
            val overlapping = text.getSpans(start, end, SpeechHighlight::class.java)
                .filter { text.getSpanStart(it) < end && text.getSpanEnd(it) > start }
                .sortedBy { text.getSpanStart(it) }
            val coveredUntil = overlapping.fold(start) { covered, span ->
                if (text.getSpanStart(span) <= covered) maxOf(covered, text.getSpanEnd(span)) else covered
            }
            if (coveredUntil >= end) {
                for (span in overlapping) {
                    val oldStart = text.getSpanStart(span)
                    val oldEnd = text.getSpanEnd(span)
                    text.removeSpan(span)
                    add(text, oldStart, start)
                    add(text, end, oldEnd)
                }
            } else {
                val newStart = minOf(start, overlapping.minOfOrNull { text.getSpanStart(it) } ?: start)
                val newEnd = maxOf(end, overlapping.maxOfOrNull { text.getSpanEnd(it) } ?: end)
                overlapping.forEach(text::removeSpan)
                add(text, newStart, newEnd)
            }
        }

        fun add(text: Spannable, start: Int, end: Int) {
            if (start in 0 until end && end <= text.length) {
                text.setSpan(SpeechHighlight(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    }
}
