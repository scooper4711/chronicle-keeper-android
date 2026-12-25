package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedSheet
import io.github.scooper4711.chroniclekeeper.record.storage.SavedFormat
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming
import io.github.scooper4711.chroniclekeeper.record.wealth.SheetTransfer
import io.github.scooper4711.chroniclekeeper.record.wealth.adopt
import io.github.scooper4711.chroniclekeeper.record.wealth.creditTiming
import io.github.scooper4711.chroniclekeeper.record.wealth.file
import io.github.scooper4711.chroniclekeeper.record.wealth.reportedSessionKeys
import io.github.scooper4711.chroniclekeeper.record.wealth.setCreditTiming
import io.github.scooper4711.chroniclekeeper.record.wealth.takeSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * When a credit given to a 1st-level character below its adventure's range applies (R2.13): a pregen's Chronicle at
 * once unless the player holds it, GM credit held unless the player applies it at once. Ported from the Swift's
 * `CreditTimingTests`; its merge test and its test of a device on the released version have `left-out` rows.
 */
class CreditTimingTest {
    private val pathfinder = ProgressCalculator(Campaign.Pathfinder2)

    private fun adventure(day: Int, levels: String, isGameMaster: Boolean = false): PlayedSession =
        SessionFactory.session(
            title = "#6-${10 + day}: A Scenario",
            summary = "A Pathfinder Society Scenario designed for $levels characters",
            points = SessionPoints(
                achievementPoints = 4.0, gmCredits = if (isGameMaster) 1.0 else 0.0, campaign = Campaign.Pathfinder2
            ),
            date = SessionFactory.defaultDate.plusSeconds(day * 86_400L), sessionNumber = day
        )

    private fun gmCredit(day: Int = 1): PlayedSession = adventure(day, LEVELS_3_6, isGameMaster = true)

    private fun progress(session: PlayedSession, history: List<SessionProgress>): SessionProgress =
        assertNotNull(history.firstOrNull { it.session.id == session.id })

    private fun CharacterSettings.choosing(timing: CreditTiming, session: PlayedSession): CharacterSettings =
        copy(wealth = wealth.setCreditTiming(timing, session.keyWithinCharacter))

    @Test
    fun gmCreditForAFirstLevelCharacterIsHeldByDefault() {
        val credit = gmCredit()
        val held = progress(credit, pathfinder.history(listOf(credit), CharacterSettings()))
        assertEquals(CreditTiming.Held, held.creditTiming)
        assertTrue(held.wasHeld && held.waitsForLevel == 3 && held.totalXP == 0.0)
        assertEquals(3, held.goldLevel)
    }

    @Test
    fun gmCreditAppliedAtOnceCountsNowWithFirstLevelGold() {
        val credit = gmCredit()
        val settings = CharacterSettings().choosing(CreditTiming.AtOnce, credit)
        val applied = progress(credit, pathfinder.history(listOf(credit), settings))
        assertEquals(CreditTiming.AtOnce, applied.creditTiming)
        assertTrue(!applied.wasHeld && applied.waitsForLevel == null)
        assertTrue(applied.levelWhenPlayed == 1 && applied.goldLevel == 1 && applied.totalXP == 4.0)
    }

    @Test
    fun aPregenGivenToAFirstLevelCharacterCanBeHeld() {
        val pregen = adventure(1, LEVELS_3_6)
        var settings = CharacterSettings(
            wealth = CharacterWealth(pregenLevels = mapOf(pregen.keyWithinCharacter to 5))
        )
        val atOnce = progress(pregen, pathfinder.history(listOf(pregen), settings))
        assertTrue(atOnce.creditTiming == CreditTiming.AtOnce && !atOnce.wasHeld)
        settings = settings.choosing(CreditTiming.Held, pregen)
        val held = progress(pregen, pathfinder.history(listOf(pregen), settings))
        assertTrue(held.creditTiming == CreditTiming.Held && held.waitsForLevel == 5)
    }

    /**
     * Applied at once, the GM credit's XP takes the character to level 2 sooner, which releases a Chronicle held for
     * level 2 that would otherwise still wait.
     */
    @Test
    fun applyingOneAtOnceReleasesAnotherHeldCreditSooner() {
        val credit = gmCredit(1)
        val waiting = adventure(2, "2nd- through 5th-level")
        val played = adventure(3, "1st- through 4th-level")
        var settings = CharacterSettings().withOverride(SessionOverride(xp = 8.0), played)
        val sessions = listOf(credit, waiting, played)
        assertEquals(2, progress(waiting, pathfinder.history(sessions, settings)).waitsForLevel)
        settings = settings.choosing(CreditTiming.AtOnce, credit)
        val history = pathfinder.history(sessions, settings)
        val released = progress(waiting, history)
        val afterPlayed = progress(played, history).applyOrder
        assertTrue(released.waitsForLevel == null && released.applyOrder > afterPlayed)
        assertEquals(16.0, released.totalXP)
    }

    @Test
    fun aChoiceThatDoesntQualifyCountsAsNoneAndStaysInTheFile() {
        val played = adventure(1, LEVELS_3_6)
        val settings = CharacterSettings().choosing(CreditTiming.AtOnce, played)
        val held = progress(played, pathfinder.history(listOf(played), settings))
        assertTrue(held.wasHeld && held.waitsForLevel == 3)
        val firstEdition = ProgressCalculator(Campaign.Pathfinder1)
        assertFalse(firstEdition.progress(gmCredit(), CharacterSettings()).isPregenCredit)
        assertEquals("atOnce", settings.wealth.creditTimings[played.keyWithinCharacter])
    }

    /**
     * Through the saved text, as the app reads and writes the ledger: "later" reads as no choice and is written back
     * as it was. The Swift's compact JSON is read for the values; a ledger in Android's own form is written back
     * byte for byte.
     */
    @Test
    fun aValueALaterVersionAddsReadsAsNoChoiceAndIsKept() {
        val json = """{"earned":{},"purchases":{},"creditTimings":{"a":"later","b":"atOnce"}}"""
        val wealth = SavedFormat.json.decodeFromString(CharacterWealth.serializer(), json)
        assertTrue(wealth.creditTiming("a") == null && wealth.creditTiming("b") == CreditTiming.AtOnce)
        val text = SavedFormat.json.encodeToString(CharacterWealth.serializer(), wealth)
        val written = SavedFormat.json.decodeFromString(CharacterWealth.serializer(), text)
        assertEquals(mapOf("a" to "later", "b" to "atOnce"), written.creditTimings)
        assertEquals(LATER_LEDGER, text)
        val again = SavedFormat.json.decodeFromString(CharacterWealth.serializer(), LATER_LEDGER)
        assertEquals(LATER_LEDGER, SavedFormat.json.encodeToString(CharacterWealth.serializer(), again))
    }

    @Test
    fun aChoiceEqualToTheDefaultIsKept() {
        val wealth = CharacterWealth().setCreditTiming(CreditTiming.Held, "gm")
        val text = SavedFormat.json.encodeToString(CharacterWealth.serializer(), wealth)
        val written = SavedFormat.json.decodeFromString(CharacterWealth.serializer(), text)
        assertEquals(mapOf("gm" to "held"), written.creditTimings)
    }

    @Test
    fun aMovedSessionTakesItsChoiceAlong() {
        val settings = CharacterSettings(wealth = CharacterWealth().setCreditTiming(CreditTiming.AtOnce, "1234#7"))
        assertEquals(setOf("1234#7"), settings.reportedSessionKeys)
        val taken = settings.takeSession("1234#7")
        val transfer = assertNotNull(taken.transfer)
        assertTrue(taken.settings.wealth.creditTimings.isEmpty())
        val session = SessionFactory.session(title = "#6-05: Sample Scenario 5", sessionNumber = 2)
        val filed = taken.settings.file(transfer, session)
        assertEquals(mapOf(session.keyWithinCharacter to "atOnce"), filed.wealth.creditTimings)
    }

    // The port's own

    /** Held, GM credit gets the gold of the level it applies at, not 1st level's nor the adventure's lowest. */
    @Test
    fun aHeldGmCreditGetsTheGoldOfTheLevelItAppliesAt() {
        val credit = gmCredit(1)
        val catchUp = adventure(2, "1st- through 4th-level")
        val settings = CharacterSettings().withOverride(SessionOverride(xp = 36.0), catchUp)
        val held = progress(credit, pathfinder.history(listOf(credit, catchUp), settings))
        assertTrue(held.wasHeld && held.waitsForLevel == null)
        assertEquals(4, held.creditLevel)
        assertEquals(4, held.goldLevel)
    }

    /** Only a 1st-level character may apply it at once: above that, the choice is kept but the credit waits. */
    @Test
    fun aChoiceToApplyAtOnceAboveFirstLevelStillWaits() {
        val first = adventure(1, "1st- through 4th-level")
        val credit = gmCredit(2)
        val settings = CharacterSettings().withOverride(SessionOverride(xp = 12.0), first)
            .choosing(CreditTiming.AtOnce, credit)
        val held = progress(credit, pathfinder.history(listOf(first, credit), settings))
        assertEquals(CreditTiming.AtOnce, held.creditTiming)
        assertTrue(held.wasHeld && held.waitsForLevel == 3 && held.levelWhenPlayed == 2)
    }

    @Test
    fun anUnknownRangeOffersNoTiming() {
        val special = SessionFactory.session(
            title = "A Special Event", summary = "",
            points = SessionPoints(achievementPoints = 4.0, gmCredits = 1.0, campaign = Campaign.Pathfinder2)
        )
        assertFalse(pathfinder.progress(special, CharacterSettings()).isPregenCredit)
        assertTrue(pathfinder.progress(gmCredit(), CharacterSettings()).isPregenCredit)
        assertFalse(pathfinder.progress(adventure(1, LEVELS_3_6), CharacterSettings()).isPregenCredit)
    }

    @Test
    fun aTimingReadsOnlyTheValuesThisVersionKnows() {
        assertEquals(CreditTiming.AtOnce, CreditTiming.of("atOnce"))
        assertEquals(CreditTiming.Held, CreditTiming.of("held"))
        assertEquals(CreditTiming.WhenPlayed, CreditTiming.of("whenPlayed"))
        assertNull(CreditTiming.of("later"))
        val changed = CharacterWealth()
            .setCreditTiming(CreditTiming.AtOnce, "a")
            .setCreditTiming(CreditTiming.Held, "a")
        assertEquals(CreditTiming.Held, changed.creditTiming("a"))
        assertNull(changed.creditTiming("b"))
    }

    @Test
    fun anUnreportedSheetTakesItsTimingToItsSession() {
        val sheetKey = UnreportedSheet.key("a")
        val settings = CharacterSettings(
            wealth = CharacterWealth(
                sheetReadings = mapOf(sheetKey to UnreportedFactory.reading()),
                creditTimings = mapOf(sheetKey to "held")
            )
        )
        val session = SessionFactory.session(title = "#6-05: Sample Scenario 5", sessionNumber = 2)
        val adopted = settings.adopt(sheetKey, session, pendingFile = "")
        assertEquals(mapOf(session.keyWithinCharacter to "held"), adopted.wealth.creditTimings)
    }

    @Test
    fun filingKeepsTheSessionsOwnTiming() {
        val session = SessionFactory.session(title = "#6-05: Sample Scenario 5", sessionNumber = 2)
        val own = CharacterSettings(
            wealth = CharacterWealth(creditTimings = mapOf(session.keyWithinCharacter to "held"))
        )
        val filed = own.file(SheetTransfer(creditTiming = "atOnce"), session)
        assertEquals(mapOf(session.keyWithinCharacter to "held"), filed.wealth.creditTimings)
    }

    private companion object {
        const val LEVELS_3_6 = "3rd- through 6th-level"

        val LATER_LEDGER = """
            {
                "earned": {},
                "purchases": {},
                "sheetReadings": {},
                "replays": {},
                "creditTimings": {
                    "a": "later",
                    "b": "atOnce"
                }
            }
        """.trimIndent()
    }
}
