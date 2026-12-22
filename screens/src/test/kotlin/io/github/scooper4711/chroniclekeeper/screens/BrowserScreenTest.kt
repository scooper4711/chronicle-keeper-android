package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import io.github.scooper4711.chroniclekeeper.record.store.accountStub
import io.github.scooper4711.chroniclekeeper.record.store.refresh
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/** The browser: the sidebar, the selection and the detail, and the store it follows. */
class BrowserScreenTest {
    @TempDir
    lateinit var base: File

    @Test
    fun theDemoSidebarIsTheRosterRowForRow() = storeTest { lane ->
        val screens = ScreenFixture(lane, base)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        val store = screens.session.store.value
        val roster = store.roster.value
        val sidebar = screens.browser.sidebar.value
        assertEquals(roster.campaigns, sidebar.sections.map { it.campaign })
        assertEquals(roster.campaigns.map { it.displayName }, sidebar.sections.map { it.name })
        for (section in sidebar.sections) {
            val records = roster.characters(section.campaign)
            assertEquals(records.map { it.id }, section.rows.map { it.id }, section.name)
            for ((row, record) in section.rows.zip(records)) assertRowShows(record, store, row)
        }
        assertEquals(DemoAccount.snapshot().characters.size, sidebar.sections.sumOf { it.rows.size })
        assertEquals(emptyList(), sidebar.unmatched)
    }

    @Test
    fun theDemoRowsShowTheirNotes() = storeTest { lane ->
        val screens = ScreenFixture(lane, base)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        val rows = screens.browser.sidebar.value.sections.flatMap { it.rows }.associateBy { it.id }
        val first = assertNotNull(rows["123456-2001"])
        assertEquals("Lv 1 \u00B7 11/12 XP", first.levelText)
        assertEquals("There are 3 free rewards you're eligible for", first.claimable)
        assertNull(first.unreported)
        val second = assertNotNull(rows["123456-2002"])
        assertEquals("Includes 1 session paizo.com doesn't have yet", second.unreported)
        assertTrue(assertNotNull(second.claimable).startsWith("There's a "))
        assertNull(assertNotNull(rows["123456-2003"]).claimable)
        // Three words and one: the first two words' letters, and the one word's.
        assertEquals(2, assertNotNull(rows["123456-702"]).initials.length)
        assertEquals("Z", assertNotNull(rows["123456-701"]).initials)
    }

    @Test
    fun theNotMatchedSectionListsWhatMatchedNoCharacter() = storeTest { lane ->
        val demo = DemoAccount.snapshot()
        val account = demo.copy(characters = demo.characters.take(1))
        val store = CharacterStore(InMemoryCharacterRepository(), lane, { account })
        store.refresh()
        val roster = store.roster.value
        assertTrue(roster.unmatchedSessions.isNotEmpty())
        assertTrue(roster.unmatchedBoons.isNotEmpty())
        val expected = listOf(BrowserText.unmatchedSessions(roster.unmatchedSessions.size)) +
            roster.unmatchedBoons.map(BrowserText::unmatchedBoon)
        assertEquals(expected, SidebarState.of(roster, emptyMap(), null).unmatched)
    }

    @Test
    fun onlyUnmatchedBoonsLeaveOutTheSessionsLine() = storeTest { lane ->
        val demo = DemoAccount.snapshot()
        val account = demo.copy(characters = demo.characters.take(1), sessions = emptyList())
        val store = CharacterStore(InMemoryCharacterRepository(), lane, { account })
        store.refresh()
        val roster = store.roster.value
        val expected = roster.unmatchedBoons.map(BrowserText::unmatchedBoon)
        assertTrue(expected.isNotEmpty())
        assertEquals(expected, SidebarState.of(roster, emptyMap(), null).unmatched)
    }

    @Test
    fun selectingACharacterShowsIt() = storeTest { lane ->
        val screens = ScreenFixture(lane, base)
        testScheduler.advanceUntilIdle()
        assertEquals(DetailState.Empty(BrowserText.NO_CHARACTERS), screens.browser.detail.value)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        assertEquals(DetailState.Empty(BrowserText.PICK_A_CHARACTER), screens.browser.detail.value)
        screens.browser.select("123456-2002")
        testScheduler.advanceUntilIdle()
        assertEquals(DetailState.Character("123456-2002"), screens.browser.detail.value)
        assertEquals("123456-2002", screens.browser.sidebar.value.selected)
        screens.browser.select("123456-2999")
        testScheduler.advanceUntilIdle()
        assertEquals(DetailState.Empty(BrowserText.PICK_A_CHARACTER), screens.browser.detail.value)
    }

    @Test
    fun theFirstStoreKeepsTheSelectionAndAnotherClearsIt() = storeTest { lane ->
        val screens = ScreenFixture(lane, base, ScreenFixture.Setup(selected = "123456-2002"))
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        assertEquals(DetailState.Character("123456-2002"), screens.browser.detail.value)
        screens.app.leaveDemo()
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        assertEquals(DetailState.Empty(BrowserText.PICK_A_CHARACTER), screens.browser.detail.value)
        assertNull(screens.browser.sidebar.value.selected)
    }

    @Test
    fun aRestoredDemoShowsTheCharacterCarriedIntoIt() = storeTest { lane ->
        val screens = ScreenFixture(lane, base)
        screens.app.restoreDemo("123456-2002")
        testScheduler.advanceUntilIdle()
        assertTrue(screens.browser.isDemo.value)
        assertEquals(DetailState.Character("123456-2002"), screens.browser.detail.value)
    }

    @Test
    fun aRestoredDemoKeepsItsCharacterAfterTheAccountWasShown() = storeTest { lane ->
        val screens = ScreenFixture(lane, base, signedInSetup())
        testScheduler.advanceUntilIdle()
        screens.app.restoreDemo("123456-2002")
        testScheduler.advanceUntilIdle()
        assertEquals(DetailState.Character("123456-2002"), screens.browser.detail.value)
        assertEquals("123456-2002", screens.browser.sidebar.value.selected)
    }

    @Test
    fun theCarriedCharacterIsKeptOnlyOnce() = storeTest { lane ->
        val screens = ScreenFixture(lane, base)
        screens.app.restoreDemo("123456-2002")
        testScheduler.advanceUntilIdle()
        screens.app.leaveDemo()
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        assertNull(screens.browser.sidebar.value.selected)
    }

    @Test
    fun theAccountShownDoesNotTakeTheCharacterCarriedIntoTheDemo() = storeTest { lane ->
        val screens = ScreenFixture(lane, base, signedInSetup())
        screens.app.restoreDemo(null)
        testScheduler.advanceUntilIdle()
        assertNull(screens.browser.sidebar.value.selected)
        assertEquals(DetailState.Empty(BrowserText.PICK_A_CHARACTER), screens.browser.detail.value)
    }

    @Test
    fun theStoreChangingUnderTheBrowserChangesEveryFlow() = storeTest { lane ->
        val screens = ScreenFixture(lane, base, signedInSetup())
        testScheduler.advanceUntilIdle()
        val own = shownNow(screens)
        // The fixtures' account has 9 characters and a card.
        assertEquals(9, own.sidebar.sections.sumOf { it.rows.size })
        assertTrue(own.toolbar.hasCard)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        val demo = shownNow(screens)
        assertEquals(DemoAccount.snapshot().characters.size, demo.sidebar.sections.sumOf { it.rows.size })
        assertEquals(StatusLine.Read(assertNotNull(screens.session.store.value.lastRefresh.value)), demo.status)
        assertTrue(demo.isDemo)
        assertEquals(AccountMenuItem.LeaveDemo, demo.accountMenu)
        assertTrue(own.sidebar != demo.sidebar)
        // The demo has no ID card to show.
        assertEquals(own.toolbar.copy(hasCard = false), demo.toolbar)
        screens.app.leaveDemo()
        testScheduler.advanceUntilIdle()
        assertEquals(own, shownNow(screens))
    }

    @Test
    fun aStoreNeverReadIsRefreshedOnce() = storeTest { lane ->
        val stub = accountStub()
        val screens = ScreenFixture(lane, base, signedInSetup(stub))
        testScheduler.advanceUntilIdle()
        val reads = stub.sentRequests.count { "myAccount/player" in it.url }
        assertTrue(reads > 0)
        assertNotNull(screens.session.liveStore.lastRefresh.value)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        screens.app.leaveDemo()
        screens.browser.select("123456-2001")
        testScheduler.advanceUntilIdle()
        assertEquals(reads, stub.sentRequests.count { "myAccount/player" in it.url })
    }

    @Test
    fun canRefreshOnlyWithAnAccountAndNoRefreshUnderWay() = storeTest { lane ->
        val holding = HoldingHttpClient(accountStub(), "myAccount/player")
        holding.hold()
        val screens = ScreenFixture(lane, base, signedInSetup(holding))
        testScheduler.advanceUntilIdle()
        val reading = ToolbarState(canRefresh = false, hasCard = false, canFindPlayers = true)
        assertEquals(reading, screens.browser.toolbar.value)
        holding.release()
        testScheduler.advanceUntilIdle()
        assertTrue(screens.browser.toolbar.value.canRefresh)
        screens.app.signOut()
        testScheduler.advanceUntilIdle()
        assertEquals(ToolbarState(), screens.browser.toolbar.value)
    }

    @Test
    fun refreshingSignedOutAsksNobody() = storeTest { lane ->
        val stub = accountStub()
        val screens = ScreenFixture(lane, base, ScreenFixture.Setup(http = stub))
        screens.browser.refresh()
        testScheduler.advanceUntilIdle()
        assertEquals(emptyList(), stub.sentRequests)
        assertFalse(screens.browser.isDemo.value)
    }

    private fun assertRowShows(record: CharacterRecord, store: CharacterStore, row: CharacterRowState) {
        val rewards = store.claimableRewards.value[record.id].orEmpty()
        val expected = CharacterRowState(
            id = record.id,
            name = record.name,
            initials = BrowserText.initials(record.name),
            campaign = record.campaign,
            portraitFileName = record.settings.portraitFileName,
            levelText = BrowserText.levelLine(record.level),
            progress = record.level.fractionIntoLevel,
            nextLevel = record.level.level + 1,
            claimable = if (rewards.isEmpty()) null else ClaimText.summary(rewards),
            unreported = if (record.unreportedCount == 0) null else "Includes ${record.unreportedCount} session" +
                (if (record.unreportedCount == 1) "" else "s") + " paizo.com doesn't have yet"
        )
        assertEquals(expected, row, record.id)
    }

    /** Every flow of the browser at once. */
    private data class Shown(
        val sidebar: SidebarState,
        val detail: DetailState,
        val status: StatusLine,
        val toolbar: ToolbarState,
        val isDemo: Boolean,
        val accountMenu: AccountMenuItem
    )

    private fun shownNow(screens: ScreenFixture) = with(screens.browser) {
        Shown(sidebar.value, detail.value, status.value, toolbar.value, isDemo.value, accountMenu.value)
    }
}
