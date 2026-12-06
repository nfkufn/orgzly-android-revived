package com.orgzly.android.util

import android.text.SpannableStringBuilder
import com.orgzly.android.data.mappers.OrgMapper
import com.orgzly.android.ui.note.NotePayload
import com.orgzly.android.ui.notes.SpeechStyle
import com.orgzly.android.ui.views.style.SpeechHighlight
import com.orgzly.org.OrgProperties
import com.orgzly.org.parser.OrgParser
import com.orgzly.org.parser.OrgParserWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SpeechFormattingTest {
    @Test
    fun highlightsCanBeToggledIndependentlyAndFollowEdits() {
        val text = SpannableStringBuilder("одно два три")
        SpeechHighlight.toggle(text, 0, 4)
        SpeechHighlight.toggle(text, 9, 12)
        text.insert(0, "0 ")
        assertEquals("2:6 11:14", SpeechHighlight.encode(text))
        SpeechHighlight.toggle(text, 3, 5)
        assertEquals("2:3 5:6 11:14", SpeechHighlight.encode(text))
        assertEquals("0 одно два три", text.toString())
    }

    @Test
    fun highlightOverLinkLabelSurvivesOrgRendering() {
        val text = SpannableStringBuilder("См. [[https://example.org][Иоанна 3:16]]")
        val verseStart = text.indexOf("Иоанна")
        SpeechHighlight.add(text, verseStart, verseStart + "Иоанна".length)
        val rendered = OrgFormatter.parse(text)
        assertEquals("См. Иоанна 3:16", rendered.toString())
        assertEquals("4:10", SpeechHighlight.encode(rendered))
    }

    @Test
    fun orgRoundTripKeepsHeadingHierarchyTextAndLocalProperties() {
        val writer = OrgParserWriter()
        val title = "Исходный *тезис*"
        val body = "Текст [[https://example.org][ссылка]]\nВторая строка"
        val properties = OrgProperties().apply {
            put(SpeechStyle.TYPE, "verse")
            put(SpeechStyle.DIMMED, "t")
            put(SpeechStyle.TITLE_MARKS, "0:8 10:15")
            put(SpeechStyle.CONTENT_MARKS, "0:5")
        }
        val parent = NotePayload(title = title, content = body, properties = properties)
        val child = NotePayload(title = "Дочерний тезис")
        val text = writer.whiteSpacedHead(OrgMapper.toOrgHead(parent), 1, false) +
            writer.whiteSpacedHead(OrgMapper.toOrgHead(child), 2, false)
        val result = OrgParser.Builder().setInput(text).build().parse().headsInList
        assertEquals(2, result.size)
        assertEquals(title, result[0].head.title)
        assertEquals(body, result[0].head.content)
        assertEquals(
            properties.all.associate { it.name to it.value },
            result[0].head.properties.all.associate { it.name to it.value }
        )
        assertEquals("Дочерний тезис", result[1].head.title)
        assertFalse(result[1].head.properties.all.any { it.name == SpeechStyle.DIMMED })
        assertEquals(text, writer.whiteSpacedHead(result[0].head, 1, false) +
            writer.whiteSpacedHead(result[1].head, 2, false))
    }
}
