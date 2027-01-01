package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.catalog.CoverFinder
import io.github.scooper4711.chroniclekeeper.record.catalog.Covers
import io.github.scooper4711.chroniclekeeper.record.catalog.PublishedAdventure
import io.github.scooper4711.chroniclekeeper.record.catalog.StubSearch
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.ProgressCalculator
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import io.github.scooper4711.chroniclekeeper.record.sheets.PendingSheetMatcher
import io.github.scooper4711.chroniclekeeper.record.wealth.LedgerGroup
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.record.wealth.WealthLedger
import io.github.scooper4711.chroniclekeeper.record.wealth.purchaseCount
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.launch

/**
 * What the user does with a chronicle sheet whose session doesn't arrive as expected (R1.14, R1.15): deleting it,
 * attaching it to another adventure and moving it to another character; and the name its adventure gets.
 */
class UnreportedSheetRemovalTest : UnreportedStoreTesting() {
    private fun account() = AccountBox(listOf(SessionFactory.session()))

    private fun rope() = Purchase(id = "rope", name = "Rope", unitPrice = 50, boughtAfter = key)

    @Test
    fun deletingASheetRemovesEverythingItGaveAndLeavesItsPurchases() = storeTest { scope ->
        val library = library()
        val store = scope.store(account(), library)
        add(UnreportedFactory.reading(), store)
        val unreported = sheet(store)
        store.update(hero) { settings ->
            settings.withOverride(SessionOverride(track = Track.Slow), unreported)
                .let { it.copy(wealth = it.wealth.add(rope())) }
        }
        assertEquals(1, record(hero, store).settings.wealth.purchaseCount(key))
        store.deleteUnreportedSheet(unreported, hero)
        val record = record(hero, store)
        assertEquals(1, record.sessions.size)
        assertTrue(record.settings.wealth.sheetReadings.isEmpty())
        assertTrue(record.settings.wealth.earned.isEmpty())
        assertTrue(record.settings.overrides.isEmpty())
        assertTrue(store.chronicleFiles.value.isEmpty())
        assertFalse(library.hasFile(assertNotNull(library.pendingSheet("123456-2001/a"))))
        val last = assertNotNull(WealthLedger(record).groups.lastOrNull())
        assertEquals(LedgerGroup.Place.Unlisted, last.place)
        assertEquals(1, last.lines.size)
    }

    @Test
    fun aReportedSessionsSheetIsNotDeletedThatWay() = storeTest { scope ->
        val store = scope.store(account())
        val listed = SessionFactory.session()
        store.keep(UnreportedFactory.reading(code = "6-04"), listed, hero)
        store.deleteUnreportedSheet(listed, hero)
        assertNotNull(store.sheetReading(listed, hero))
    }

    /**
     * Instead of deleting it, the user attaches the sheet to an adventure paizo.com lists: only the character's
     * reported adventures without a sheet are offered.
     */
    @Test
    fun aSheetCanBeAttachedToAReportedAdventureWithoutOne() = storeTest { scope ->
        val account = account()
        account.report(listOf(reported))
        val library = library()
        val store = scope.store(account, library)
        store.keep(UnreportedFactory.reading(code = "6-04"), SessionFactory.session(), hero)
        add(UnreportedFactory.reading(code = "6-50"), store)
        val unreported = sheet(store)
        store.update(hero) { it.copy(wealth = it.wealth.add(rope())) }
        val offered = store.sessionsWithoutSheet(record(hero, store))
        assertEquals(listOf(reported), offered.map { it.session })

        store.attach(PendingSheetMatcher.Match(sheet = unreported, from = hero, session = reported, to = hero))
        val record = record(hero, store)
        assertEquals(0, record.unreportedCount)
        assertEquals("6-50", record.settings.wealth.sheetReadings["777#2"]?.code)
        assertEquals("777#2", record.settings.wealth.purchases["rope"]?.boughtAfter)
        assertEquals(library.file(hero, reported), store.chronicleFiles.value[reported.id])
        assertTrue(store.sessionsWithoutSheet(record).isEmpty())
    }

    @Test
    fun aSheetReportedForAnotherCharacterMovesOnlyWhenTheUserSaysSo() = storeTest { scope ->
        val account = account()
        val library = library()
        val store = scope.store(account, library)
        add(UnreportedFactory.reading(eventCode = "9999"), store)
        store.update(hero) { it.copy(wealth = it.wealth.add(rope())) }
        val friends = UnreportedFactory.friendsSession("#6-05: Sample Scenario 5", eventCode = "9999")
        account.report(listOf(friends))
        store.refresh()

        val unreported = sheet(store)
        val match = assertNotNull(store.sessionElsewhere(unreported, record(hero, store)))
        assertEquals(1, record(hero, store).unreportedCount)
        assertEquals(friend, match.to)

        store.attach(match)
        val mine = record(hero, store)
        val theirs = record(friend, store)
        assertEquals(0, mine.unreportedCount)
        assertTrue(mine.settings.wealth.sheetReadings.isEmpty())
        assertTrue(mine.settings.wealth.earned.isEmpty())
        // The hero's purchase was made with the hero's gold: it stays in that ledger, in its last group.
        assertEquals(key, mine.settings.wealth.purchases["rope"]?.boughtAfter)
        assertEquals(4.0, theirs.settings.wealth.sheetReadings["9999#2"]?.xp)
        assertEquals(mapOf("9999#2" to 1_400L), theirs.settings.wealth.earned)
        assertEquals(mapOf(friends.id to library.file(friend, friends)), store.chronicleFiles.value)
    }

    /** Moving it is one save: no save has its gold under both characters or under neither (chronicle-keeper#215). */
    @Test
    fun noSaveHoldsHalfOfAMoveToAnotherCharacter() = storeTest { scope ->
        val account = account()
        val recording = SaveRecordingRepository()
        val store = scope.store(account, repository = recording)
        add(UnreportedFactory.reading(eventCode = "9999"), store)
        account.report(listOf(UnreportedFactory.friendsSession("#6-05: Sample Scenario 5", eventCode = "9999")))
        store.refresh()
        val match = assertNotNull(store.sessionElsewhere(sheet(store), record(hero, store)))
        recording.forget()
        store.attach(match)
        val saves = recording.savedSettings
        assertTrue(saves.isNotEmpty())
        for (saved in saves) {
            val atHero = saved[hero]?.wealth?.earned?.isEmpty() == false
            val atFriend = saved[friend]?.wealth?.earned?.get("9999#2") != null
            assertNotEquals(atHero, atFriend, "the gold is under both or neither")
        }
    }

    @Test
    fun keepingWaitingClearsTheOfferToMoveASheet() = storeTest { scope ->
        val account = account()
        val store = scope.store(account)
        add(UnreportedFactory.reading(eventCode = "9999"), store)
        account.report(listOf(UnreportedFactory.friendsSession("#6-05: Sample Scenario 5", eventCode = "9999")))
        store.refresh()
        val unreported = sheet(store)
        val match = assertNotNull(store.sessionElsewhere(unreported, record(hero, store)))
        store.clearWarning(match.id, unreported, hero)
        assertNull(store.sessionElsewhere(unreported, record(hero, store)))
        assertEquals(1, record(hero, store).unreportedCount)
        assertNull(store.sessionElsewhere(SessionFactory.session(), record(hero, store)))
    }

    // The adventure's name

    private val sample5: PublishedAdventure =
        Covers.published("#6-05: Sample Scenario 5", cover = Covers.enough).copy(levelRange = LevelRange(1, 4))

    @Test
    fun theCatalogGivesTheAdventuresNameLevelsAndCover() = storeTest { scope ->
        val store = scope.store(account())
        val search = StubSearch(listOf(sample5))
        store.useCoverFinder(CoverFinder(search))
        add(UnreportedFactory.reading(), store)
        store.waitForNames()
        val named = sheet(store)
        assertTrue("6-05" in search.questions)
        val progress = ProgressCalculator(named.campaign).progress(named, CharacterSettings())
        assertEquals("#6-05: Sample Scenario 5 (1\u20134)", progress.titleWithLevels)
        assertEquals(Covers.enough, store.cover(named))
        assertEquals("#6-05: Sample Scenario 5", store.settings(hero).wealth.sheetReadings[key]?.title)
    }

    @Test
    fun aSheetGivenAnotherNumberLosesTheNameLookedUpForTheFirst() = storeTest { scope ->
        val store = scope.store(account())
        store.useCoverFinder(CoverFinder(StubSearch(listOf(sample5))))
        add(UnreportedFactory.reading(), store)
        store.waitForNames()
        store.keep(UnreportedFactory.reading(code = "6-06"), sheet(store), hero)
        store.waitForNames()
        assertEquals("#6-06", sheet(store).adventure.title)
        store.keep(UnreportedFactory.reading(code = "6-06") { it.copy(xp = 2.0) }, sheet(store), hero)
        assertEquals("#6-06", sheet(store).adventure.title)
    }

    @Test
    fun aCatalogThatCantBeReachedLeavesTheNumber() = storeTest { scope ->
        val store = scope.store(account())
        store.useCoverFinder(CoverFinder(StubSearch(failure = IOException("offline"))))
        add(UnreportedFactory.reading(), store)
        store.waitForNames()
        assertEquals("#6-05", sheet(store).adventure.title)
        assertNull(store.namingPass)
    }

    @Test
    fun signingOutStopsTheLookup() = storeTest { scope ->
        val store = scope.store(account())
        val held = HeldSearch()
        val waiting = scope.launch { store.useCoverFinder(CoverFinder(held)) }
        testScheduler.runCurrent()
        add(UnreportedFactory.reading(), store)
        store.signOut()
        held.release()
        waiting.join()
        store.waitForNames()
        assertNull(store.settings(hero).wealth.sheetReadings[key]?.title)
    }
}
