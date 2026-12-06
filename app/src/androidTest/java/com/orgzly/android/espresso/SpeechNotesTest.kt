package com.orgzly.android.espresso

import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.TypedValue
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.longClick
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.appbar.MaterialToolbar
import com.orgzly.R
import com.orgzly.android.OrgzlyTest
import com.orgzly.android.espresso.util.EspressoUtils.onBook
import com.orgzly.android.espresso.util.EspressoUtils.onNoteInBook
import com.orgzly.android.ui.main.MainActivity
import com.orgzly.android.ui.views.style.SpeechHighlight
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SpeechNotesTest : OrgzlyTest() {
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    override fun setUp() {
        super.setUp()
        context.getSharedPreferences("speech_timers", 0).edit().clear().commit()
        testUtils.setupBook(
            "Speech",
            """
            * Outline point
            :PROPERTIES:
            :ORGZLY_SPEECH_DIMMED: t
            :END:
            ** My thought
            :PROPERTIES:
            :ORGZLY_SPEECH_TYPE: thought
            :END:
            *** Bible verse
            :PROPERTIES:
            :ORGZLY_SPEECH_TYPE: verse
            :ORGZLY_SPEECH_TITLE_MARKS: 0:5
            :END:
            * Next section
            """.trimIndent()
        )
        scenario = ActivityScenario.launch(MainActivity::class.java)
        onBook(0).perform(click())
    }

    @After
    override fun tearDown() {
        if (::scenario.isInitialized) scenario.close()
        super.tearDown()
    }

    @Test
    fun timerContinuesWhenStoppedAndWhenScreenSleeps() {
        val timer = onView(withId(R.id.speech_timer))
        timer.check(matches(withText("00:00")))
        timer.perform(click(), click())

        val beforeBackground = elapsedSeconds()
        scenario.moveToState(Lifecycle.State.CREATED)
        SystemClock.sleep(1_200)
        scenario.moveToState(Lifecycle.State.RESUMED)
        assertTrue(elapsedSeconds() > beforeBackground)

        val beforeSleep = elapsedSeconds()
        try {
            shell("input keyevent KEYCODE_SLEEP")
            SystemClock.sleep(1_200)
        } finally {
            shell("input keyevent KEYCODE_WAKEUP")
            shell("wm dismiss-keyguard")
        }
        assertTrue(elapsedSeconds() > beforeSleep)

        timer.perform(longClick())
        onView(withText(R.string.speech_pause)).perform(click())
        val pausedAt = elapsedSeconds()
        SystemClock.sleep(1_100)
        assertEquals(pausedAt, elapsedSeconds())

        timer.perform(longClick())
        onView(withText(R.string.speech_resume)).perform(click())
        SystemClock.sleep(1_100)
        assertTrue(elapsedSeconds() > pausedAt)

        timer.perform(longClick())
        onView(withText(R.string.speech_reset)).perform(click())
        onView(withText(android.R.string.cancel)).perform(click())
        assertTrue(elapsedSeconds() > 0)

        timer.perform(longClick())
        onView(withText(R.string.speech_reset)).perform(click())
        onView(withText(R.string.speech_reset)).perform(click())
        timer.check(matches(withText("00:00")))
    }

    @Test
    fun localStyleSurvivesFoldingAThreeLevelOutline() {
        assertAlpha(1, 0.45f)
        assertAlpha(2, 1f)
        assertAlpha(3, 1f)
        assertTextSize(1, 19)
        assertTextSize(2, 15)
        assertTextSize(3, 15)
        onNoteInBook(3, R.id.item_head_title_view).check { view, error ->
            if (error != null) throw error
            val verse = view as TextView
            assertTrue(verse.typeface.isItalic)
            assertEquals("0:5", SpeechHighlight.encode(verse.text as android.text.Spanned))
        }
        val parentFold = onNoteInBook(1, R.id.item_head_fold_button)
        parentFold.perform(click())
        onNoteInBook(2, R.id.item_head_title_view).check(matches(withText("Next section")))
        parentFold.perform(click())
        onNoteInBook(3, R.id.item_head_title_view).check(matches(isDisplayed()))
        assertAlpha(3, 1f)
        onView(withId(R.id.speech_timer)).check(matches(isDisplayed()))
    }

    @Test
    fun dimAndUndimOnlyTheSelectedNote() {
        onNoteInBook(1).perform(longClick())
        clickDimAction(R.string.speech_undim)
        assertAlpha(1, 1f)

        onNoteInBook(2).perform(longClick())
        clickDimAction(R.string.speech_dim)
        assertAlpha(1, 1f)
        assertAlpha(2, 0.45f)
        assertAlpha(3, 1f)
    }

    private fun clickDimAction(title: Int) {
        scenario.onActivity { activity ->
            val toolbar = activity.findViewById<MaterialToolbar>(R.id.top_toolbar)
            val action = checkNotNull(toolbar.menu.findItem(R.id.speech_toggle_dim)) {
                "The notebook toolbar did not enter note selection mode"
            }
            assertTrue("The dimming action must be visible for one selected note", action.isVisible)
            assertEquals(activity.getString(title), action.title.toString())
            assertTrue("The notebook toolbar must open its overflow menu", toolbar.showOverflowMenu())
        }
        onView(withText(title)).perform(click())
    }

    private fun elapsedSeconds(): Int {
        var elapsed = 0
        onView(withId(R.id.speech_timer)).check { view, error ->
            if (error != null) throw error
            elapsed = (view as TextView).text.split(':').fold(0) { total, value -> total * 60 + value.toInt() }
        }
        return elapsed
    }

    private fun assertAlpha(position: Int, expected: Float) {
        onNoteInBook(position, R.id.item_head_title).check { view, error ->
            if (error != null) throw error
            assertEquals(expected, requireNotNull(view).alpha, 0.01f)
        }
    }

    private fun assertTextSize(position: Int, sizeSp: Int) {
        onNoteInBook(position, R.id.item_head_title_view).check { view, error ->
            if (error != null) throw error
            val text = view as TextView
            val px = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, sizeSp.toFloat(), text.resources.displayMetrics
            )
            assertEquals(px, text.textSize, 0.5f)
        }
    }

    private fun shell(command: String) {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).use {
            it.readBytes()
        }
    }
}
