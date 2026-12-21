package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateFactory
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Tests of the Swift suites `DuplicateWealthTests` and `UnreportedSessionTests` that need the ledger or the access
 * options, so they wait here for the wealth package. They keep their Swift names.
 */
class LedgerOfOtherSuitesTest {
    private val record = DuplicateFactory.record(
        listOf(
            DuplicateFactory.session("#6-08: Sample Wheels", day = 1),
            DuplicateFactory.session("#6-08: Sample Wheels", day = 2, isGameMaster = true)
        )
    )

    private val LedgerGroup.Place.isRepeat: Boolean
        get() = this is LedgerGroup.Place.Session && !progress.counts

    // DuplicateWealthTests

    @Test
    fun theLedgerShowsADuplicatesGoldWithoutCountingIt() {
        val keys = record.sessions.map { it.session.keyWithinCharacter }
        val settings = CharacterSettings(wealth = CharacterWealth(earned = keys.associateWith { 1_000L }))
        val ledger = WealthLedger(DuplicateFactory.record(record.sessions.map { it.session }, settings))
        val repeated = assertNotNull(ledger.groups.firstOrNull { it.place.isRepeat })
        assertEquals(LedgerLine.Entry.NotCounted(1_000), repeated.lines[0].entry)
        assertTrue(repeated.lines[0].amount == 0L && repeated.lines[0].id == "earned")
        assertEquals(1_500L + 1_000L, ledger.balance)
    }

    @Test
    fun aDuplicateWithoutGoldIsntMissingAny() {
        assertEquals(1, WealthLedger(record).adventuresWithoutGold)
    }

    @Test
    fun aDuplicatesSheetGivesNoAccess() {
        val roster = CharacterRoster(listOf(UnreportedFactory.summary()), record.sessions.map { it.session })
        val buyer = roster.characters[0]
        val options = AccessLinkOptions(roster, buyer, AccessLink.Kind.Chronicle).groups
        assertEquals(1, options.flatMap { it.options }.size)
        val index = AccessLinkIndex(roster.characters)
        val repeated = assertNotNull(buyer.sessions.firstOrNull { !it.counts })
        val first = assertNotNull(buyer.sessions.firstOrNull { it.counts })
        assertFalse(index.isCounted(AccessLink(repeated.session, buyer)))
        assertTrue(index.isCounted(AccessLink(first.session, buyer)))
    }

    // UnreportedSessionTests

    @Test
    fun itsGoldAndThePurchasesAfterItAreInTheLedger() {
        val sheets = UnreportedFactory.settings(mapOf("a" to UnreportedFactory.reading()))
        val wealth = sheets.wealth.copy(earned = mapOf("unreported/a" to 1_400L))
            .add(Purchase(name = "Rope", unitPrice = 50, boughtAfter = "unreported/a"))
        val roster = CharacterRoster(
            UnreportedFactory.characters, listOf(SessionFactory.session()),
            mapOf(UnreportedFactory.HERO to sheets.copy(wealth = wealth))
        )
        val ledger = WealthLedger(roster.characters[0])
        val group = ledger.groups.last()
        assertEquals("unreported/a", group.id)
        assertEquals(listOf(1_400L, 0L, -50L), group.lines.map { it.amount })
        assertEquals(1_500L + 1_400L - 50L, ledger.balance)
        assertEquals(1, ledger.adventuresWithoutGold)
    }

    @Test
    fun aRepeatsGroupIsLockedAndOthersAreNot() {
        val ledger = WealthLedger(record)
        val locked = ledger.groups.filter { it.isLocked }
        assertEquals(1, locked.size)
        assertFalse(ledger.groups[0].isLocked)
        assertFalse(ledger.groups[1].isLocked)
        assertTrue(ledger.groups.last().isLocked)
    }
}
