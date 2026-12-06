package com.orgzly.android.espresso

import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.longClick
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.appbar.MaterialToolbar
import com.orgzly.R
import com.orgzly.android.OrgzlyTest
import com.orgzly.android.espresso.util.EspressoUtils.onBook
import com.orgzly.android.espresso.util.EspressoUtils.onNotesInBook
import com.orgzly.android.espresso.util.EspressoUtils.onPreface
import com.orgzly.android.espresso.util.EspressoUtils.recyclerViewItemCount
import com.orgzly.android.espresso.util.EspressoUtils.replaceTextCloseKeyboard
import com.orgzly.android.espresso.util.EspressoUtils.onNoteInBook
import com.orgzly.android.ui.main.MainActivity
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
            Existing preface

            * Existing parent
            ** Existing child
            * Last note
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
    fun afterwordAppearsAfterAllNotesAndSurvivesReopening() {
        onNoteInBook(3, R.id.item_head_title_view).check(matches(withText("Last note")))
        onNotesInBook().check(matches(recyclerViewItemCount(4)))
        clickToolbarAction(R.id.books_options_menu_book_afterword, R.string.edit_book_afterword)
        onView(withId(R.id.fragment_book_preface_content)).perform(click())
        onView(withId(R.id.fragment_book_preface_content_edit))
            .perform(*replaceTextCloseKeyboard("Итоги\n\n* Текст послесловия"))
        onView(withId(R.id.done)).perform(click())

        onNoteInBook(3, R.id.item_head_title_view).check(matches(withText("Last note")))
        onNoteInBook(4, R.id.item_preface_text_view)
            .check(matches(withText("Итоги\n\n* Текст послесловия")))

        scenario.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        onBook(0).perform(click())
        onPreface(R.id.item_preface_text_view).check(matches(withText("Existing preface")))
        onNoteInBook(4, R.id.item_preface_text_view)
            .check(matches(withText("Итоги\n\n* Текст послесловия")))
        onView(withId(R.id.item_afterword)).perform(click())

        onView(withId(R.id.fragment_book_preface_content)).perform(click())
        onView(withId(R.id.fragment_book_preface_content_edit))
            .perform(*replaceTextCloseKeyboard("Updated afterword"))
        onView(withId(R.id.done)).perform(click())

        onNoteInBook(4, R.id.item_preface_text_view).check(matches(withText("Updated afterword")))
        onView(withId(R.id.item_afterword)).perform(click())
        clickToolbarAction(R.id.delete, R.string.delete)
        onNoteInBook(3, R.id.item_head_title_view).check(matches(withText("Last note")))
        onNotesInBook().check(matches(recyclerViewItemCount(4)))
    }

    private fun clickToolbarAction(id: Int, title: Int) {
        scenario.onActivity { activity ->
            val toolbar = activity.findViewById<MaterialToolbar>(R.id.top_toolbar)
            val item = checkNotNull(toolbar.menu.findItem(id)) {
                "The active toolbar does not contain ${activity.getString(title)}"
            }
            assertTrue(item.isVisible)
            assertEquals(activity.getString(title), item.title.toString())
            assertTrue("The active toolbar must open its overflow menu", toolbar.showOverflowMenu())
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

    private fun shell(command: String) {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).use {
            it.readBytes()
        }
    }
}
