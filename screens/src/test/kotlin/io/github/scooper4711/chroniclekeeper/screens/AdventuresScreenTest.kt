package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import org.junit.jupiter.api.io.TempDir

/** The adventures table on the demo account's first character, and what a choice in a row's track menu does. */
class AdventuresScreenTest {
    @TempDir
    lateinit var base: File

    private val valeria = "123456-2001"

    private fun TestScope.demo(lane: CoroutineScope): ScreenFixture {
        val screens = ScreenFixture(lane, base)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        screens.browser.select(valeria)
        testScheduler.advanceUntilIdle()
        return screens
    }

    private fun ScreenFixture.firstRow(): AdventureRowState {
        val page = assertNotNull(browser.characterPage.page.value)
        return page.adventures.rows(AdventureSort.Date).first()
    }

    private fun ScreenFixture.choose(row: AdventureRowState, track: Track?) {
        browser.characterPage.setTrackOverride(row.characterId, row.sessionId, track)
    }

    @Test
    fun thePageHoldsTheCharactersSessionsNewestFirst() = storeTest { lane ->
        val screens = demo(lane)
        val page = assertNotNull(screens.browser.characterPage.page.value)
        assertEquals("Adventures (7)", page.adventures.title)
        assertEquals(7, page.adventures.rows(AdventureSort.Date).size)
        assertEquals("#6-20: The Severed Stars (7\u201310)", screens.firstRow().title)
    }

    @Test
    fun choosingATrackKeepsItAtOnceAndMarksTheMenu() = storeTest { lane ->
        val screens = demo(lane)
        val row = screens.firstRow()
        screens.choose(row, Track.Slow)
        testScheduler.advanceUntilIdle()
        val changed = screens.firstRow()
        assertEquals(listOf(false, false, true), changed.track.choices.map { it.isChecked })
        assertEquals("Slow \u2022", changed.track.label)
        val kept = screens.session.store.value.settings(valeria).overrideFor(sessionOf(screens, row))
        assertEquals(Track.Slow, kept?.track)
    }

    @Test
    fun workItOutTakesTheChoiceBackToNone() = storeTest { lane ->
        val screens = demo(lane)
        val row = screens.firstRow()
        screens.choose(row, Track.Slow)
        testScheduler.advanceUntilIdle()
        screens.choose(row, null)
        testScheduler.advanceUntilIdle()
        val back = screens.firstRow()
        assertEquals(listOf(true, false, false), back.track.choices.map { it.isChecked })
        assertEquals(row.track.label, back.track.label)
    }

    @Test
    fun aSessionOrCharacterTheStoreDoesNotHaveChangesNothing() = storeTest { lane ->
        val screens = demo(lane)
        val before = screens.session.store.value.settings(valeria)
        screens.browser.characterPage.setTrackOverride(valeria, "no such session", Track.Slow)
        screens.browser.characterPage.setTrackOverride("123456-2999", screens.firstRow().sessionId, Track.Slow)
        testScheduler.advanceUntilIdle()
        assertEquals(before, screens.session.store.value.settings(valeria))
    }

    private fun sessionOf(screens: ScreenFixture, row: AdventureRowState) =
        screens.session.store.value.roster.value.characters.first { it.id == row.characterId }
            .sessions.first { it.id == row.sessionId }.session
}
