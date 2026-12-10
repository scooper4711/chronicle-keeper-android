package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.store.deleteUnreportedSheet
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import org.junit.jupiter.api.io.TempDir

/** A session's page in the detail pane, on the demo account: opening it, closing it, and what it follows. */
class SessionPageScreenTest {
    @TempDir
    lateinit var base: File

    private val valeria = "123456-2001"
    private val pip = "123456-2002"

    private fun TestScope.demo(lane: CoroutineScope, selected: String? = valeria): ScreenFixture {
        val screens = ScreenFixture(lane, base)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        screens.browser.select(selected)
        testScheduler.advanceUntilIdle()
        return screens
    }

    private val ScreenFixture.characters
        get() = browser.characterPage

    private fun ScreenFixture.rows(): List<AdventureRowState> =
        assertNotNull(characters.page.value).adventures.rows(AdventureSort.Date)

    private fun ScreenFixture.details(): SessionDetailState =
        assertIs<SessionPageState.Details>(assertNotNull(characters.sessionPage.value)).session

    @Test
    fun noSessionIsOpenUntilOneIsChosen() = storeTest { lane ->
        val screens = demo(lane)
        assertNull(screens.characters.sessionPage.value)
    }

    @Test
    fun openingASessionShowsItsPageAndClosingGoesBack() = storeTest { lane ->
        val screens = demo(lane)
        val row = screens.rows().first()
        screens.characters.openSession(row.sessionId)
        testScheduler.advanceUntilIdle()
        val detail = screens.details()
        assertEquals(row.sessionId, detail.sessionId)
        assertEquals(valeria, detail.characterId)
        assertEquals("#6-20: The Severed Stars", detail.title)
        assertEquals("To: ${assertNotNull(screens.characters.page.value).name}", detail.header.recipient)
        screens.characters.closeSession()
        testScheduler.advanceUntilIdle()
        assertNull(screens.characters.sessionPage.value)
        assertEquals(valeria, assertNotNull(screens.characters.page.value).id)
    }

    @Test
    fun aSessionOpensOnlyWhileACharacterIsShown() = storeTest { lane ->
        val screens = demo(lane, selected = null)
        screens.characters.openSession("any")
        testScheduler.advanceUntilIdle()
        assertNull(screens.characters.sessionPage.value)
        screens.browser.select(valeria)
        testScheduler.advanceUntilIdle()
        assertNull(screens.characters.sessionPage.value)
    }

    @Test
    fun theOpenPageFollowsATrackChange() = storeTest { lane ->
        val screens = demo(lane)
        val row = screens.rows().first()
        screens.characters.openSession(row.sessionId)
        testScheduler.advanceUntilIdle()
        assertFalse(screens.details().row.track.label.endsWith("\u2022"))
        screens.characters.setTrackOverride(valeria, row.sessionId, Track.Slow)
        testScheduler.advanceUntilIdle()
        val detail = screens.details()
        assertEquals("Slow \u2022", detail.row.track.label)
        val fact = detail.facts.first { it.kind == SessionFactKind.Track }
        assertEquals(FactValue.TrackChoice(detail.row.track), fact.value)
        assertEquals("You set this track.", fact.note)
    }

    @Test
    fun choosingAnotherCharacterClosesThePageAndComingBackDoesNotReopenIt() = storeTest { lane ->
        val screens = demo(lane)
        screens.characters.openSession(screens.rows().first().sessionId)
        testScheduler.advanceUntilIdle()
        screens.browser.select(pip)
        testScheduler.advanceUntilIdle()
        assertNull(screens.characters.sessionPage.value)
        screens.browser.select(valeria)
        testScheduler.advanceUntilIdle()
        assertNull(screens.characters.sessionPage.value)
    }

    @Test
    fun showingNoCharacterClosesThePage() = storeTest { lane ->
        val screens = demo(lane)
        screens.characters.openSession(screens.rows().first().sessionId)
        testScheduler.advanceUntilIdle()
        screens.browser.select(null)
        testScheduler.advanceUntilIdle()
        assertNull(screens.characters.sessionPage.value)
    }

    @Test
    fun aSessionThePageNoLongerHasIsNotFound() = storeTest { lane ->
        val screens = demo(lane)
        screens.characters.openSession("no such session")
        testScheduler.advanceUntilIdle()
        assertEquals(SessionPageState.NotFound, screens.characters.sessionPage.value)
    }

    @Test
    fun anUnreportedSheetThatIsDeletedClosesThePageByItself() = storeTest { lane ->
        val screens = demo(lane, selected = pip)
        val unreported = screens.rows().first { !it.isReported }
        screens.characters.openSession(unreported.sessionId)
        testScheduler.advanceUntilIdle()
        assertNotNull(screens.details().unreportedBanner)
        val store = screens.session.store.value
        val record = store.roster.value.characters.first { it.id == pip }
        store.deleteUnreportedSheet(record.sessions.first { !it.isReported }.session, pip)
        testScheduler.advanceUntilIdle()
        assertNull(screens.characters.sessionPage.value)
        assertEquals(pip, assertNotNull(screens.characters.page.value).id)
    }

    @Test
    fun aReplayCoversARepeatAndRemovingItUncoversIt() = storeTest { lane ->
        val screens = demo(lane, selected = pip)
        val repeat = screens.rows().first { RowBadge.Repeat in it.badges }
        screens.characters.openSession(repeat.sessionId)
        testScheduler.advanceUntilIdle()
        assertEquals(false, screens.details().duplicate?.isReplayed)
        screens.characters.useReplay(pip, repeat.sessionId)
        testScheduler.advanceUntilIdle()
        assertEquals(true, screens.details().duplicate?.isReplayed)
        assertEquals(listOf(RowBadge.Replay), screens.details().row.badges)
        screens.characters.removeReplay(pip, repeat.sessionId)
        testScheduler.advanceUntilIdle()
        assertEquals(false, screens.details().duplicate?.isReplayed)
        assertTrue(RowBadge.Repeat in screens.details().row.badges)
    }

    @Test
    fun aReplayForASessionTheStoreDoesNotHaveChangesNothing() = storeTest { lane ->
        val screens = demo(lane, selected = pip)
        val before = screens.session.store.value.settings(pip)
        screens.characters.useReplay(pip, "no such session")
        screens.characters.removeReplay("123456-2999", screens.rows().first().sessionId)
        testScheduler.advanceUntilIdle()
        assertEquals(before, screens.session.store.value.settings(pip))
    }
}
