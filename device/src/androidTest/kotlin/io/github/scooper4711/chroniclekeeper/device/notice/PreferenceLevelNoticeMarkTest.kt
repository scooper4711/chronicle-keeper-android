package io.github.scooper4711.chroniclekeeper.device.notice

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The mark in the app's preferences: unset at first, kept for the next launch, and another type is unset. */
@RunWith(AndroidJUnit4::class)
class PreferenceLevelNoticeMarkTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferences = context.getSharedPreferences(PreferenceLevelNoticeMark.FILE, Context.MODE_PRIVATE)

    @Before
    @After
    fun forget() {
        preferences.edit().clear().commit()
    }

    @Test
    fun itIsReadBackByTheNextOne() {
        assertFalse(PreferenceLevelNoticeMark(context).isSet)
        PreferenceLevelNoticeMark(context).set()
        assertTrue(PreferenceLevelNoticeMark(context).isSet)
    }

    @Test
    fun aValueOfAnotherTypeIsUnsetAndCanBeSet() {
        preferences.edit().putString(PreferenceLevelNoticeMark.KEY, "true").commit()
        val mark = PreferenceLevelNoticeMark(context)
        assertFalse(mark.isSet)
        mark.set()
        assertTrue(mark.isSet)
    }
}
